package dev.midnightcoder.shared.world;

/**
 * Decides whether a mob may take one step between two neighbouring tiles.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@FunctionalInterface
public interface StepRule {

    boolean canStep(int fromX, int fromY, int toX, int toY);

    /**
     * @return a rule that allows a step only when both rules do
     */
    default StepRule and(StepRule other) {
        return (fromX, fromY, toX, toY) -> canStep(fromX, fromY, toX, toY) && other.canStep(fromX, fromY, toX, toY);
    }
}
