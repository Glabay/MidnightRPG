package dev.midnightcoder.rpg.client;

import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.cache.model.SkillRecipeDefinition;
import dev.midnightcoder.rpg.content.tutorial.TutorialTarget;
import dev.midnightcoder.rpg.content.tutorial.TutorialZone;
import dev.midnightcoder.rpg.entity.combat.CombatStyle;
import dev.midnightcoder.shared.combat.CombatType;
import dev.midnightcoder.shared.skill.SkillType;

import java.util.List;

/**
 * Something the game rules tell one player's screen to show. Rules never touch the screen directly: in
 * single-player the events are applied to the HUDs straight away, and on a server they become packets.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public sealed interface ClientEvent {

    /**
     * Some slots of a container changed.
     *
     * @param size  how many slots the container has now; the bank grows and shrinks
     * @param slots the slots that changed, with what they hold now
     */
    record ContainerChanged(ContainerKind container, int size, List<SlotContents> slots) implements ClientEvent {
        public ContainerChanged {
            slots = List.copyOf(slots);
        }
    }

    /** A skill's experience changed; its level follows from it. */
    record SkillChanged(SkillType skill, int experience) implements ClientEvent {
    }

    record HealthChanged(int current, int max) implements ClientEvent {
    }

    /**
     * How the player fights now.
     *
     * @param style           the style for the weapon wielded; meaningless while autocasting
     * @param autocastSpellId the spell cast on every attack, or {@link #NO_SPELL}
     */
    record CombatSettingsChanged(CombatType type, CombatStyle style, int autocastSpellId) implements ClientEvent {
        public static final int NO_SPELL = -1;
    }

    /**
     * What the tutorial panel and the island overlay show: the step, what to do, and where.
     *
     * @param tip         extra help, or {@code null}
     * @param lockedZones the island's areas the player may not enter yet
     * @param target      what the arrow points at
     */
    record TutorialShown(int stepNumber, int stepCount, String title, String objective, String tip,
                         List<TutorialZone> lockedZones, TutorialTarget target) implements ClientEvent {
        public TutorialShown {
            lockedZones = List.copyOf(lockedZones);
        }
    }

    /** The player finished the tutorial or isn't on the island, so the tutorial panel and overlay go. */
    record TutorialHidden() implements ClientEvent {
    }

    /**
     * The player is now in this region: the screen drops everything it was showing and draws this region's
     * landscape. What is in the region follows.
     *
     * @param you the index of the player this screen belongs to
     */
    record RegionEntered(int regionId, int you) implements ClientEvent {
    }

    /** An NPC is in the region, or something about it changed. */
    record NpcShown(int index, int npcId, int x, int y, int health, int maxHealth) implements ClientEvent {
    }

    /** An NPC left the region or died. */
    record NpcHidden(int index) implements ClientEvent {
    }

    /**
     * A player is in the region, or something about them changed.
     *
     * @param skillIconItemId the item shown over their head while they train a skill, or {@link #NO_ICON}
     * @param cycleUpdates    how many updates each attempt at the skill takes
     * @param cyclesStarted   counts attempts; the progress bar restarts when it changes
     */
    record PlayerShown(int index, String username, int x, int y, int health, int maxHealth, int skillIconItemId,
                       int cycleUpdates, int cyclesStarted) implements ClientEvent {
        public static final int NO_ICON = -1;
    }

    record PlayerHidden(int index) implements ClientEvent {
    }

    /** An object stands on this tile now, replacing whatever stood there. */
    record ObjectShown(int x, int y, int objectId) implements ClientEvent {
    }

    record ObjectHidden(int x, int y) implements ClientEvent {
    }

    record GroundItemShown(int uid, int itemId, int amount, int x, int y) implements ClientEvent {
    }

    record GroundItemHidden(int uid) implements ClientEvent {
    }

    /** A line for the player's chat box, such as "You get some logs." */
    record MessageShown(String text) implements ClientEvent {
    }

    /** A short notice in the dialogue box, such as an examine text or "too far away". */
    record InfoShown(String title, List<String> lines) implements ClientEvent {
        public InfoShown {
            lines = List.copyOf(lines);
        }
    }

    /**
     * One frame of a conversation.
     *
     * @param choices the options to pick from, or empty for a frame the player clicks through
     */
    record DialogueShown(String speaker, String text, List<String> choices) implements ClientEvent {
        public DialogueShown {
            choices = List.copyOf(choices);
        }
    }

    record DialogueClosed() implements ClientEvent {
    }

    record BankOpened() implements ClientEvent {
    }

    /** The shop whose stock to show; a server will send the stock itself instead. */
    record ShopOpened(String name) implements ClientEvent {
    }

    /** The bank or shop closed, and with it any amount being asked for. */
    record WindowClosed() implements ClientEvent {
    }

    /** Asks the player to type how many, for a "-X" option. */
    record AmountRequested() implements ClientEvent {
    }

    /**
     * Offers the things the player can make here.
     *
     * @param verb what making is called here, such as "Smith" or "Fletch"
     */
    record MakeMenuShown(String verb, List<SkillRecipeDefinition> recipes) implements ClientEvent {
        public MakeMenuShown {
            recipes = List.copyOf(recipes);
        }
    }
}
