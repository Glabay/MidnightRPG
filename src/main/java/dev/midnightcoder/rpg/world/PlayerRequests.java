package dev.midnightcoder.rpg.world;

import dev.midnightcoder.rpg.entity.Entity;
import dev.midnightcoder.rpg.entity.combat.CombatTimer;
import dev.midnightcoder.rpg.entity.ground.GroundItem;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.world.WalkGoal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * What a player's screen asks for when they click in the world: to walk to a tile, or to use one of the options of
 * something they clicked. The screen only knows what it was sent, so every request is checked against the world:
 * the thing must still be in the player's region and have the option asked for.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class PlayerRequests {
    private static final Logger logger = LoggerFactory.getLogger(PlayerRequests.class);

    private final GameWorld world;

    public PlayerRequests(GameWorld world) {
        this.world = world;
    }

    /** Walks the player to the tile, as far as the way and the tutorial's locked areas allow. */
    public void walkTo(Player player, TilePoint tile) {
        if (!(player.getCurrentMap() instanceof Region region) || !region.getCollisionMap().inBounds(tile.x(), tile.y())) {
            return;
        }
        var from = player.getTile();
        world.getTutorial().blocksEntry(player, from.x(), from.y(), tile.x(), tile.y());
        player.walkHere(tile);
    }

    public void save(Player player) {
        world.save();
        player.sendMessage("Your game has been saved.");
    }

    /**
     * @return whether the player may log out: not until a few seconds after their last fight
     */
    public boolean logout(Player player) {
        var combatTimer = player.getCombatTimer();
        if (combatTimer.isInCombat()) {
            player.sendMessage("You can't log out until %d seconds after combat. (%ds left)"
                .formatted(CombatTimer.COOLDOWN_SECONDS, combatTimer.secondsRemaining()));
            return false;
        }
        return true;
    }

    /**
     * Uses an option of something in the player's region. Options that do something to it walk the player over
     * first. Examining works from anywhere, and attacking closes the distance as the fight needs: right up for
     * melee, only into range for bows and spells.
     */
    public void chooseOption(Player player, EntityRef ref, String option) {
        var entity = find(player, ref).orElse(null);
        if (entity == null || optionsOf(entity).stream().noneMatch(option::equalsIgnoreCase)) {
            logger.debug("Refused option '{}' on {}", option, ref);
            return;
        }
        var goal = walkGoal(entity);
        if (goal == null || option.equalsIgnoreCase("examine") || option.equalsIgnoreCase("attack")) {
            entity.handleMenuOption(player, option);
            return;
        }
        player.interact(goal, () -> entity.handleMenuOption(player, option));
    }

    private Optional<? extends Entity> find(Player player, EntityRef ref) {
        if (!(player.getCurrentMap() instanceof Region region)) {
            return Optional.empty();
        }
        return switch (ref) {
            case EntityRef.NpcRef(var index) -> region.getEntities().stream()
                .filter(npc -> npc.getIndex() == index && !npc.isDespawned() && !npc.isDead())
                .findFirst();
            case EntityRef.ObjectRef(var x, var y) -> region.getGameObjects().stream()
                .filter(object -> object.getPosition().getX() == x && object.getPosition().getY() == y)
                .findFirst();
            case EntityRef.GroundItemRef(var uid) -> world.getGameServices().groundItemManager().getGroundItems().stream()
                .filter(item -> item.getUid() == uid && !item.isExpired())
                .findFirst();
            case EntityRef.PlayerRef(var index) -> world.getPlayersOn(region).stream()
                .filter(other -> other.getIndex() == index)
                .findFirst();
            // Other players have nothing to do yet.
            case EntityRef.OtherPlayerRef _ -> Optional.<Entity>empty();
        };
    }

    private static List<String> optionsOf(Entity entity) {
        var actions = switch (entity) {
            case NPC npc -> npc.getDefinition().getActions();
            case GameObject object -> object.getDefinition().getActions();
            case GroundItem item -> item.getItem().getDefinition().getGroundActions();
            default -> new String[0];
        };
        return actions == null ? List.of() : Arrays.stream(actions).filter(action -> action != null && !action.isBlank()).toList();
    }

    /**
     * @return where to stand to use the entity, or {@code null} when using it needs no walking
     */
    private static Supplier<WalkGoal> walkGoal(Entity entity) {
        return switch (entity) {
            case NPC npc -> () -> WalkGoal.beside(npc.getTile(), 1);
            case GameObject object -> () -> WalkGoal.beside(
                new TilePoint(object.getPosition().getX(), object.getPosition().getY()), object.getDefinition().getSize());
            case GroundItem item -> () -> WalkGoal.tile(
                new TilePoint(item.getTilePosition().getX(), item.getTilePosition().getY()));
            default -> null;
        };
    }
}
