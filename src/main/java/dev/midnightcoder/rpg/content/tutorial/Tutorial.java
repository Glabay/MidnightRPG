package dev.midnightcoder.rpg.content.tutorial;

import dev.midnightcoder.shared.tutorial.TutorialStep;
import dev.midnightcoder.shared.tutorial.TutorialTarget;
import dev.midnightcoder.shared.tutorial.TutorialEvent;
import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.shared.npc.NpcId;
import dev.midnightcoder.shared.world.RegionId;
import dev.midnightcoder.rpg.world.Region;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

/**
 * Runs the guided tutorial: moves each player's tutorial on as they do each task, keeps them out of the areas
 * they can't enter yet, and sends them to the mainland at the end. What is drawn for it lives in the UI.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class Tutorial {
    private static final int LOCKED_MESSAGE_UPDATES = GameTick.toUpdates(5);

    private final CacheReader cacheReader;
    private final DialogueManager dialogues;
    private final Consumer<Player> sailToMainland;
    /** Updates left before each player can be told again that an area is locked. */
    private final Map<Player, Integer> lockedMessageCooldowns = new WeakHashMap<>();
    private final Map<Player, ClientEvent> shownTo = new WeakHashMap<>();
    /** True once the server runs the tutorial: then progress only moves as the server says. */
    private boolean followsServer;

    /**
     * @param sailToMainland moves a player who finished the tutorial off the island
     */
    public Tutorial(CacheReader cacheReader, DialogueManager dialogues, Consumer<Player> sailToMainland) {
        this.cacheReader = cacheReader;
        this.dialogues = dialogues;
        this.sailToMainland = sailToMainland;
    }

    /** From now on, the server moves the tutorial on, and this only shows where it is. */
    public void followServer() {
        followsServer = true;
    }

    /** Takes the player's progress as the server has it, telling them of a new step. */
    public void follow(Player player, TutorialStep step, boolean briefed, boolean complete) {
        var progress = player.getTutorialProgress();
        var moved = progress.getStep() != step || progress.isBriefed() != briefed || progress.isComplete() != complete;
        progress.restore(step, briefed, complete);
        if (moved) {
            announceStep(player);
        }
    }

    public void onEvent(Player player, TutorialEvent event) {
        if (followsServer) {
            return;
        }
        if (player.getTutorialProgress().onEvent(event)) {
            keepProgress(player);
            announceStep(player);
        }
    }

    /**
     * Starts the guide's briefing when the player's current step is waiting on them.
     *
     * @return false when the tutorial has nothing for this NPC to say
     */
    public boolean talkTo(Player player, NPC npc) {
        var progress = player.getTutorialProgress();
        if (!progress.needsBriefing() || npc.getId() != progress.getStep().getGuideNpcId()) {
            return false;
        }
        dialogues.start(player, progress.getStep().getBriefingDialogueId(), npc);
        return true;
    }

    /**
     * What a guide says when the tutorial has nothing new for them: the player's current task.
     */
    public void remind(Player player, NPC guide) {
        var text = player.getTutorialProgress().isComplete()
            ? "You've finished the tutorial. Good luck out there!"
            : "Your task: " + objective(player);
        player.getInterfaces().showInfo(guide.getDefinition().getName(), text);
    }

    /** Run by the action at the end of a guide's briefing dialogue. */
    public void onBriefed(Player player, NPC guide) {
        if (guide != null && player.getTutorialProgress().brief(guide.getId())) {
            keepProgress(player);
            announceStep(player);
        }
    }

    /** Run by Pokey's farewell dialogue when the player chooses to leave. */
    public void leaveIsland(Player player) {
        player.getTutorialProgress().finish();
        player.sendMessage("You have completed the tutorial!");
        player.sendMessage("Pokey's boat carries you across to the mainland.");
        sailToMainland.accept(player);
        keepProgress(player);
    }

    /** Saves as soon as the tutorial moves on, so a game that crashes or is killed doesn't lose the step. */
    private static void keepProgress(Player player) {
        player.getGameServices().saveManager().saveGame(player);
    }

    /** The tutorial's zones and arrow only mean anything on the island. */
    public static boolean isOnIsland(Player player) {
        return player.getCurrentMap() instanceof Region region && region.getId() == RegionId.TUTORIAL_ISLAND;
    }

    /**
     * Tells the player, in the chat, what to do next.
     */
    public void announceStep(Player player) {
        var progress = player.getTutorialProgress();
        if (progress.isComplete()) {
            return;
        }
        player.sendMessage((progress.needsBriefing() ? "Tutorial: " : "New task: ") + objective(player));
    }

    /**
     * @return the player's current instruction, or {@code null} once their tutorial is complete
     */
    public String objective(Player player) {
        var progress = player.getTutorialProgress();
        if (progress.isComplete()) {
            return null;
        }
        var step = progress.getStep();
        return progress.needsBriefing() ? "Talk to %s.".formatted(guideName(step.getGuideNpcId())) : step.getObjective();
    }

    /**
     * @return extra help for the player's current task, or {@code null} when there is none
     */
    public String tip(Player player) {
        var progress = player.getTutorialProgress();
        return progress.isComplete() || progress.needsBriefing() ? null : progress.getStep().getTip();
    }

    /** Tells the player's screen what their tutorial panel and overlay show, when that changed since last time. */
    public void syncClient(Player player) {
        var shown = shownFor(player);
        if (!shown.equals(shownTo.get(player))) {
            shownTo.put(player, shown);
            player.getInterfaces().send(shown);
        }
    }

    private ClientEvent shownFor(Player player) {
        var progress = player.getTutorialProgress();
        if (progress.isComplete() || !isOnIsland(player)) {
            return new ClientEvent.TutorialHidden();
        }
        var step = progress.getStep();
        var target = progress.needsBriefing() ? new TutorialTarget.Npc(step.getGuideNpcId()) : step.getTarget();
        var locked = progress.getZones().stream().filter(progress::isLocked).toList();
        return new ClientEvent.TutorialShown(step.number(), TutorialStep.values().length, step.getTitle(),
            objective(player), tip(player), locked, target);
    }

    private String guideName(int npcId) {
        var name = cacheReader.getNPCDefinition(npcId)
            .orElseThrow(() -> new IllegalStateException("Tutorial guide NPC %d is missing from the cache".formatted(npcId)))
            .getName();
        return npcId == NpcId.POKEY ? name : "the " + name;
    }

    /**
     * Step rule for a player's walking: never into an area their tutorial hasn't opened yet. Pathfinding asks this
     * for many tiles, so unlike {@link #blocksEntry} it says nothing to the player.
     */
    public boolean allowsStep(Player player, int fromTileX, int fromTileY, int toTileX, int toTileY) {
        return !isOnIsland(player)
            || player.getTutorialProgress().lockedZoneEntered(fromTileX, fromTileY, toTileX, toTileY) == null;
    }

    /**
     * Checks a place the player asked to go, telling them when it is in an area the tutorial hasn't opened yet.
     */
    public boolean blocksEntry(Player player, int fromTileX, int fromTileY, int toTileX, int toTileY) {
        if (!isOnIsland(player)) {
            return false;
        }
        var zone = player.getTutorialProgress().lockedZoneEntered(fromTileX, fromTileY, toTileX, toTileY);
        if (zone != null && !lockedMessageCooldowns.containsKey(player)) {
            player.sendMessage("The %s opens up once you reach the %s lesson."
                .formatted(zone.name().toLowerCase(), zone.openedBy().getTitle().toLowerCase()));
            lockedMessageCooldowns.put(player, LOCKED_MESSAGE_UPDATES);
        }
        return zone != null;
    }

    public void update() {
        lockedMessageCooldowns.replaceAll((_, updates) -> updates - 1);
        lockedMessageCooldowns.values().removeIf(updates -> updates <= 0);
    }
}
