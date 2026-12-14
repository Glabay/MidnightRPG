package dev.midnightcoder.server.tutorial;

import dev.midnightcoder.shared.tutorial.TutorialProgress;
import dev.midnightcoder.shared.tutorial.TutorialStep;

/**
 * An account's tutorial progress, as the accounts database keeps it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record StoredTutorial(
    TutorialStep step,
    boolean briefed,
    boolean complete
) {

    public static StoredTutorial of(TutorialProgress progress) {
        return new StoredTutorial(progress.getStep(), progress.isBriefed(), progress.isComplete());
    }

    /** @return fresh progress at this point of the tutorial */
    public TutorialProgress restore() {
        var progress = new TutorialProgress();
        progress.restore(step, briefed, complete);
        return progress;
    }
}
