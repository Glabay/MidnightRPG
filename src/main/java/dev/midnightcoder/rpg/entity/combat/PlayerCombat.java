package dev.midnightcoder.rpg.entity.combat;

import dev.midnightcoder.shared.combat.CombatFormulas;
import dev.midnightcoder.shared.combat.CombatStyle;
import dev.midnightcoder.shared.combat.CombatType;
import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.cache.model.AmmunitionDefinition;
import dev.midnightcoder.cache.model.SpellDefinition;
import dev.midnightcoder.cache.model.WeaponDefinition;
import dev.midnightcoder.rpg.entity.combat.projectile.Projectile;
import dev.midnightcoder.rpg.entity.combat.projectile.ProjectileManager;
import dev.midnightcoder.rpg.entity.mob.Mob;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.rpg.world.RegionEvent;

import java.util.Optional;

/**
 * Player attacks: melee by default, ranged when wielding a ranged weapon, magic while a spell is set to autocast.
 *
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-09-05
 */
public class PlayerCombat extends Combat {
    private static final int DEFAULT_WEAPON_SPEED_TICKS = 4;

    private final Player player;
    private final CacheReader cacheReader;
    private final ProjectileManager projectiles;

    private CombatStyle meleeStyle = CombatStyle.ACCURATE;
    private CombatStyle rangedStyle = CombatStyle.RANGED_ACCURATE;
    private SpellDefinition autocastSpell;

    public PlayerCombat(Player owner, CacheReader cacheReader, ProjectileManager projectiles) {
        super(owner);
        this.player = owner;
        this.cacheReader = cacheReader;
        this.projectiles = projectiles;
    }

    public CombatType getCombatType() {
        if (autocastSpell != null) {
            return CombatType.MAGIC;
        }
        var weaponType = getWeaponDefinition()
            .map(weapon -> CombatType.fromCache(weapon.getCombatType()))
            .orElse(CombatType.MELEE);
        // Magic weapons with no spell selected are swung in melee.
        return weaponType == CombatType.MAGIC ? CombatType.MELEE : weaponType;
    }

    @Override
    public void attack(Mob target) {
        if (target == null || target.isDead() || player.isDead()) {
            reset();
            return;
        }
        if (player.serverFights().isPresent()) {
            // The server lands the player's hits once they are in reach; the game only walks them there.
            return;
        }
        switch (getCombatType()) {
            case MELEE -> attackMelee(target);
            case RANGED -> attackRanged(target);
            case MAGIC -> castSpell(target, autocastSpell);
        }
    }

    @Override
    public int calculateDamage() {
        if (target == null) {
            return 0;
        }
        var style = getStyle();
        var maxHit = strengthMaxHit(SkillType.STRENGTH, style, player.getCombatBonuses().melee());
        return rollAgainst(target, CombatType.MELEE, SkillType.ATTACK, style.getAttackBoost(), maxHit);
    }

    private void attackMelee(Mob target) {
        var damage = calculateDamage();
        awardStyleExperience(getStyle(), damage);
        deliverHit(target, damage);
    }

    private void attackRanged(Mob target) {
        var weapon = getWeaponDefinition().orElseThrow();
        var ammo = getQuiverAmmunition();
        if (weapon.isRequiresAmmo()) {
            if (ammo.isEmpty() || !player.getEquipment().consume(EquipmentSlot.QUIVER, 1)) {
                player.sendMessage("You have no ammunition left in your quiver.");
                reset();
                return;
            }
        }
        var style = getStyle();
        var strengthBonus = ammo.map(AmmunitionDefinition::getRangedStrength).orElse(0);
        var maxHit = strengthMaxHit(SkillType.RANGED, style, strengthBonus);
        var damage = rollAgainst(target, CombatType.RANGED, SkillType.RANGED, style.getAttackBoost(), maxHit);
        awardStyleExperience(style, damage);
        launchOrHit(target, ammo.map(AmmunitionDefinition::getProjectileTextureId).orElse(-1), damage);
    }

    private void castSpell(Mob target, SpellDefinition spell) {
        if (player.getSkillLevel(SkillType.MAGIC) < spell.getLevelRequired()) {
            player.sendMessage("You need a Magic level of %d to cast %s.".formatted(spell.getLevelRequired(), spell.getName()));
            reset();
            return;
        }
        var runeCosts = spell.parseRuneCosts();
        var backpack = player.getBackpack();
        if (!runeCosts.stream().allMatch(cost -> backpack.contains(cost.itemId(), cost.amount()))) {
            player.sendMessage("You do not have enough runes to cast %s.".formatted(spell.getName()));
            reset();
            return;
        }
        runeCosts.forEach(cost -> backpack.remove(cost.itemId(), cost.amount()));

        var damage = rollAgainst(target, CombatType.MAGIC, SkillType.MAGIC, 0, spell.getMaxHit());
        player.getSkillSet().getSkill(SkillType.MAGIC).addExp(CombatFormulas.magicExperience(spell.getExperience(), damage));
        player.getSkillSet().getSkill(SkillType.HITPOINTS).addExp(CombatFormulas.hitpointsExperience(damage));
        launchOrHit(target, spell.getProjectileTextureId(), damage);
    }

    private int rollAgainst(Mob target, CombatType type, SkillType attackSkill, int attackBoost, int maxHit) {
        var effectiveAttack = CombatFormulas.effectiveLevel(player.getSkillLevel(attackSkill), attackBoost);
        var attackRoll = CombatFormulas.roll(effectiveAttack, player.getCombatBonuses().attackBonus(type));
        var chance = CombatFormulas.hitChance(attackRoll, defenceRoll(target, type));
        return CombatFormulas.rollDamage(RANDOM, chance, maxHit);
    }

    private int strengthMaxHit(SkillType strengthSkill, CombatStyle style, int strengthBonus) {
        var effectiveStrength = CombatFormulas.effectiveLevel(player.getSkillLevel(strengthSkill), style.getStrengthBoost());
        return CombatFormulas.maxHit(effectiveStrength, strengthBonus);
    }

    private void awardStyleExperience(CombatStyle style, int damage) {
        var skills = style.getTrainedSkills();
        var experience = CombatFormulas.styleExperience(damage, skills.size());
        skills.forEach(skill -> player.getSkillSet().getSkill(skill).addExp(experience));
        player.getSkillSet().getSkill(SkillType.HITPOINTS).addExp(CombatFormulas.hitpointsExperience(damage));
    }

    /**
     * Projectiles carry the hit to the target; without a projectile texture the hit lands immediately.
     */
    private void launchOrHit(Mob target, int projectileTextureId, int damage) {
        if (projectileTextureId < 0) {
            deliverHit(target, damage);
            return;
        }
        projectiles.launch(new Projectile(player, target, () -> deliverHit(target, damage)));
        player.announce(new RegionEvent.ProjectileLaunched(player.ref(), target.ref(), projectileTextureId));
    }

    @Override
    public int getAttackRange() {
        return switch (getCombatType()) {
            case MAGIC -> autocastSpell.getAttackRange();
            case RANGED -> getWeaponDefinition().orElseThrow().getAttackRange() + rangedStyle.getRangeModifier();
            case MELEE -> getWeaponDefinition().map(WeaponDefinition::getAttackRange).orElse(DEFAULT_ATTACK_RANGE);
        };
    }

    @Override
    public int getAttackSpeed() {
        var weapon = player.getEquipment().getEquippedItem(EquipmentSlot.WEAPON);
        var ticks = weapon != null && weapon.getDefinition().getAtkSpeed() > 0
            ? weapon.getDefinition().getAtkSpeed()
            : DEFAULT_WEAPON_SPEED_TICKS;
        if (getCombatType() == CombatType.RANGED) {
            ticks += rangedStyle.getSpeedModifierTicks();
        }
        return GameTick.toUpdates(Math.max(1, ticks));
    }

    @Override
    public int getDefenceStyleBoost() {
        return getCombatType() == CombatType.MAGIC ? 0 : getStyle().getDefenceBoost();
    }

    private Optional<WeaponDefinition> getWeaponDefinition() {
        var weapon = player.getEquipment().getEquippedItem(EquipmentSlot.WEAPON);
        return weapon == null ? Optional.empty() : cacheReader.getWeaponDefinition(weapon.getId());
    }

    private Optional<AmmunitionDefinition> getQuiverAmmunition() {
        var quiver = player.getEquipment().getEquippedItem(EquipmentSlot.QUIVER);
        return quiver == null ? Optional.empty() : cacheReader.getAmmunitionDefinition(quiver.getId());
    }

    /**
     * The style for the weapon currently wielded; melee and ranged styles are remembered separately.
     */
    public CombatStyle getStyle() {
        return getCombatType() == CombatType.RANGED ? rangedStyle : meleeStyle;
    }

    public void setStyle(CombatStyle style) {
        switch (style.getCombatType()) {
            case RANGED -> rangedStyle = style;
            case MELEE -> meleeStyle = style;
            case MAGIC -> throw new IllegalArgumentException("Magic has no combat styles");
        }
        player.serverFights().ifPresent(fights -> fights.chooseStyle(style));
    }

    public SpellDefinition getAutocastSpell() {
        return autocastSpell;
    }

    /**
     * @param spell the spell to cast on every attack, or {@code null} to fight with the wielded weapon
     */
    public void setAutocastSpell(SpellDefinition spell) {
        this.autocastSpell = spell;
        player.serverFights().ifPresent(fights -> fights.autocast(spell == null ? -1 : spell.getId()));
    }

    /** Tells the server the styles and spell the player fights with, as when they log in. */
    public void sendSettings(ServerFights fights) {
        fights.chooseStyle(meleeStyle);
        fights.chooseStyle(rangedStyle);
        fights.autocast(autocastSpell == null ? -1 : autocastSpell.getId());
    }
}
