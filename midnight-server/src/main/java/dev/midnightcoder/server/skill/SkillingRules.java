package dev.midnightcoder.server.skill;

import dev.midnightcoder.server.item.ItemDefinitions;
import dev.midnightcoder.server.item.PlayerItems;
import dev.midnightcoder.server.object.ObjectRules;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * Runs each player's skilling: gathering at objects, making recipes, lighting fires and feeding them. The game asks
 * for an action; the server checks it, then runs it attempt by attempt, changing the player's items and skills and
 * the objects of the region, and shows it over the player's head. Walking away, or asking for anything else, ends
 * it. Used only on the game thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class SkillingRules<K> {
    private static final Logger log = LoggerFactory.getLogger(SkillingRules.class);
    static final String NOTHING_HAPPENS = "Nothing interesting happens.";
    static final String ADD_LOGS = "Add-logs";

    /** What skilling needs of each player. */
    public interface Players<K> {
        Optional<Presence> presence(K key);

        int level(K key, SkillType skill);

        void addExperience(K key, SkillType skill, int amount);

        Optional<PlayerItems> items(K key);

        void message(K key, String text);

        /** Tells the player's game what their skilling did, for the tutorial. */
        void done(K key, ServerPacket.SkillDone done);
    }

    private final SkillingContext<K> context;
    private final Map<K, Activity<K>> running = new HashMap<>();

    public SkillingRules(SkillingDefinitions definitions, ItemDefinitions items, ObjectRules<K> objects, Players<K> players, Random random) {
        this.context = new SkillingContext<>(players, definitions, items, objects, random);
    }

    /** Gathers at the object, or adds logs to the fire, the player chose. */
    public void objectOption(K key, ClientPacket.ObjectOption option) {
        placed(key).ifPresent(presence -> {
            var region = presence.region();
            if (! context.objects()
                .objectAt(region, option.tile())
                .equals(Optional.of(option.objectId()))) {
                log.debug("{} chose object {} at {}, which isn't there", presence.username(), option.objectId(), option.tile());
                return;
            }
            if (option.option()
                .equalsIgnoreCase(ADD_LOGS)) {
                context.objects()
                    .fire(region, option.tile())
                    .ifPresentOrElse(
                        fire -> start(key, presence, new Feeding<>(key, context, region, option.tile(), fire)), () -> context.players()
                            .message(key, NOTHING_HAPPENS)
                    );
                return;
            }
            context.definitions()
                .resource(option.objectId())
                .ifPresentOrElse(
                    resource -> start(key, presence, new Gathering<>(key, context, region, option.tile(), resource)), () -> context.players()
                        .message(key, NOTHING_HAPPENS)
                );
        });
    }

    /** Lights the logs in the backpack slot where the player stands. */
    public void light(K key, ClientPacket.Light light) {
        placed(key).ifPresent(presence -> {
            var item = context.backpack(key)
                .getItemFromSlot(light.slot());
            if (item == null || item.getId() != light.itemId()) {
                log.debug("{} asked to light item {} in slot {}, which isn't there", presence.username(), light.itemId(), light.slot());
                return;
            }
            context.definitions()
                .fireLog(light.itemId())
                .ifPresentOrElse(
                    logs -> start(key, presence, new Lighting<>(key, context, presence.region(), presence.tile(), logs)), () -> context.players()
                        .message(key, NOTHING_HAPPENS)
                );
        });
    }

    /** Makes the recipe, at the object named if it is made at one. */
    public void make(K key, ClientPacket.Make make) {
        placed(key).ifPresent(presence -> context.definitions()
            .recipe(make.recipeId())
            .ifPresentOrElse(
                recipe -> {
                    var region = presence.region();
                    var station = make.station();
                    var atStation = recipe.getStationObjectId() >= 0;
                    if (atStation != station.isPresent() || station.isPresent() && ! context.objects()
                        .objectAt(region, station.get())
                        .equals(Optional.of(recipe.getStationObjectId()))) {
                        log.debug("{} asked to make recipe {} away from where it's made", presence.username(), recipe.getId());
                        return;
                    }
                    start(key, presence, new Production<>(key, context, region, station.orElse(null), recipe));
                }, () -> log.debug("{} asked to make recipe {}, which doesn't exist", presence.username(), make.recipeId())
            ));
    }

    /** Ends whatever the player was doing, as when they walk off or start something else. */
    public void stop(K key) {
        if (running.remove(key) != null) {
            context.players()
                .presence(key)
                .ifPresent(presence -> presence.showSkilling(ServerPacket.Skilling.NONE));
        }
    }

    /** Moves every player's skilling on a tick. */
    public void tick() {
        running.entrySet()
            .removeIf(entry -> {
                var presence = placed(entry.getKey());
                if (presence.isEmpty()) {
                    return true;
                }
                if (! entry.getValue()
                    .tick(presence.get())) {
                    presence.get()
                        .showSkilling(ServerPacket.Skilling.NONE);
                    return true;
                }
                presence.get()
                    .showSkilling(entry.getValue()
                                      .shown());
                return false;
            });
    }

    private void start(K key, Presence presence, Activity<K> activity) {
        stop(key);
        if (activity.begin(presence)) {
            running.put(key, activity);
            presence.showSkilling(activity.shown());
        }
    }

    private Optional<Presence> placed(K key) {
        return context.players()
            .presence(key)
            .filter(Presence::isPlaced);
    }
}
