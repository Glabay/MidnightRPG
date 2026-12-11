package dev.midnightcoder.rpg.content.tutorial;

import java.util.List;

/**
 * Where the player is in the tutorial. Saved with the player.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class TutorialProgress {
    private final List<TutorialZone> zones;

    private TutorialStep step = TutorialStep.values()[0];
    private boolean briefed;
    private boolean complete;

    public TutorialProgress() {
        this(TutorialZone.TUTORIAL_ISLAND);
    }

    public TutorialProgress(List<TutorialZone> zones) {
        this.zones = zones;
    }

    public TutorialStep getStep() {
        return step;
    }

    public boolean isBriefed() {
        return briefed;
    }

    public boolean isComplete() {
        return complete;
    }

    /**
     * @return true while the player still has to talk to the step's guide before starting its task
     */
    public boolean needsBriefing() {
        return !complete && step.hasGuide() && !briefed;
    }

    /**
     * Records that the player heard the guide's briefing.
     *
     * @return true when this moved the tutorial on
     */
    public boolean brief(int npcId) {
        if (!needsBriefing() || npcId != step.getGuideNpcId()) {
            return false;
        }
        briefed = true;
        if (!step.hasTask()) {
            advance();
        }
        return true;
    }

    /**
     * @return true when the event finished the current step
     */
    public boolean onEvent(TutorialEvent event) {
        if (complete || needsBriefing() || !step.isCompletedBy(event)) {
            return false;
        }
        advance();
        return true;
    }

    private void advance() {
        var next = step.next();
        if (next == null) {
            complete = true;
            return;
        }
        step = next;
        briefed = false;
    }

    /**
     * Ends the tutorial, whatever step it was on.
     */
    public void finish() {
        complete = true;
    }

    public void restore(TutorialStep step, boolean briefed, boolean complete) {
        this.step = step;
        this.briefed = briefed;
        this.complete = complete;
    }

    public boolean isLocked(TutorialZone zone) {
        return !complete && step.ordinal() < zone.openedBy().ordinal();
    }

    /**
     * @return a locked zone the move would walk into, or {@code null} when the move is allowed. Moving within or out
     * of a locked zone is always allowed, so a player is never trapped in one.
     */
    public TutorialZone lockedZoneEntered(int fromTileX, int fromTileY, int toTileX, int toTileY) {
        for (var zone : zones) {
            if (isLocked(zone) && zone.contains(toTileX, toTileY) && !zone.contains(fromTileX, fromTileY)) {
                return zone;
            }
        }
        return null;
    }

    public List<TutorialZone> getZones() {
        return zones;
    }
}
