package dev.midnightcoder.server.session;

import dev.midnightcoder.cache.model.SpellDefinition;
import dev.midnightcoder.server.combat.CombatRules;
import dev.midnightcoder.server.item.ItemRules;
import dev.midnightcoder.server.npc.ServerNpc;
import dev.midnightcoder.server.skill.SkillRules;
import dev.midnightcoder.server.tutorial.TutorialRules;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.combat.CombatBonuses;
import dev.midnightcoder.shared.inventory.container.Equipment;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.tutorial.TutorialEvent;

import java.util.List;
import java.util.Optional;

/**
 * What fights need of each session's player, taken from where the other rules keep it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
record SessionFighters(
    WorldRules<Session> world,
    ItemRules<Session> items,
    SkillRules<Session> skills,
    TutorialRules<Session> tutorial
) implements CombatRules.Players<Session> {

    @Override
    public Optional<Presence> presence(Session key) {
        return world.presence(key);
    }

    @Override
    public int level(Session key, SkillType skill) {
        return skills.owned(key)
            .map(owned -> owned.skills()
                .level(skill))
            .orElse(1);
    }

    @Override
    public void addExperience(Session key, SkillType skill, int amount) {
        skills.owned(key)
            .ifPresent(owned -> owned.skills()
                .addExperience(skill, amount));
    }

    @Override
    public CombatBonuses bonuses(Session key) {
        return equipment(key).map(Equipment::getBonuses)
            .orElse(CombatBonuses.NONE);
    }

    @Override
    public int worn(Session key, EquipmentSlot slot) {
        return equipment(key).map(equipment -> equipment.getEquippedItem(slot))
            .map(item -> item.getId())
            .orElse(- 1);
    }

    @Override
    public boolean useAmmunition(Session key) {
        return equipment(key).map(equipment -> equipment.consume(EquipmentSlot.QUIVER, 1))
            .orElse(false);
    }

    @Override
    public boolean useRunes(Session key, List<SpellDefinition.RuneCost> runes) {
        var backpack = items.owned(key)
            .map(owned -> owned.items()
                .backpack());
        if (backpack.isEmpty() || ! runes.stream()
            .allMatch(rune -> backpack.get()
                .contains(rune.itemId(), rune.amount()))) {
            return false;
        }
        runes.forEach(rune -> backpack.get()
            .remove(rune.itemId(), rune.amount()));
        return true;
    }

    @Override
    public void message(Session key, String text) {
        key.send(new ServerPacket.GameMessage(text));
    }

    @Override
    public void killed(Session key, ServerNpc npc) {
        items.loot(key, npc.region(), npc.npcId(), npc.tile());
        key.send(new ServerPacket.Killed(npc.npcId()));
        tutorial.onEvent(key, new TutorialEvent.Killed(npc.npcId()));
    }

    @Override
    public void died(Session key) {
        world.sendTo(key, tutorial.home(key));
        key.send(new ServerPacket.Died());
    }

    private Optional<Equipment> equipment(Session key) {
        return items.owned(key)
            .map(owned -> owned.items()
                .equipment());
    }
}
