package dev.midnightcoder.rpg.entity.mob;

import dev.midnightcoder.engine.entity.Direction;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.shared.world.StepRule;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.world.WalkingQueue;

import java.util.List;
import java.util.Optional;

/**
 * Where a mob stands and where it is walking. The tile is the truth for every rule; the drawn position slides
 * from the last tile to the current one over a game tick, so walking looks smooth.
 *
 * <p>A mob takes one step per game tick. A step starts as soon as the previous one has finished, so a long walk
 * keeps an even pace.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class TileMotion {
    private static final int STEP_UPDATES = GameTick.UPDATES_PER_TICK;

    private final WalkingQueue route = new WalkingQueue();
    private TilePoint tile;
    private TilePoint previous;
    private int updatesIntoStep = STEP_UPDATES;

    public TileMotion(TilePoint start) {
        this.tile = start;
        this.previous = start;
    }

    /** @return the tile at the drawn top-left pixel, rounded to the nearest tile */
    public static TilePoint fromPixels(int pixelX, int pixelY) {
        return new TilePoint(Math.round(pixelX / (float) Tile.TILE_SIZE), Math.round(pixelY / (float) Tile.TILE_SIZE));
    }

    public TilePoint tile() {
        return tile;
    }

    /** @return true once the last step has finished, so the mob may take another */
    public boolean isReadyToStep() {
        return updatesIntoStep >= STEP_UPDATES;
    }

    /** @return true while the mob is between two tiles */
    public boolean isMoving() {
        return !isReadyToStep();
    }

    /** @return true while there are tiles left to walk */
    public boolean hasRoute() {
        return !route.isEmpty();
    }

    public Optional<TilePoint> destination() {
        return route.destination();
    }

    /** @return the tiles left to walk after the one the mob stands on or is stepping onto */
    public List<TilePoint> route() {
        return route.remaining();
    }

    /** Replaces the walk with a new route, starting from the tile the mob stands on. */
    public void walk(List<TilePoint> tiles) {
        route.set(tiles);
    }

    /** Stops after the step already under way. */
    public void stop() {
        route.clear();
    }

    /** Puts the mob straight onto a tile, with nothing left to walk. */
    public void teleport(TilePoint destination) {
        tile = destination;
        previous = destination;
        updatesIntoStep = STEP_UPDATES;
        route.clear();
    }

    /**
     * Moves the mob on by one update, starting the next step of its route when it is ready for one. A step that is
     * no longer allowed, because something now stands in the way, ends the walk there.
     *
     * @return the way the mob faces when this update started a step
     */
    public Optional<Direction> update(StepRule rule) {
        Optional<Direction> started = Optional.empty();
        if (isReadyToStep()) {
            started = route.next().flatMap(next -> step(rule, next));
        }
        if (updatesIntoStep < STEP_UPDATES) {
            updatesIntoStep++;
        }
        return started;
    }

    private Optional<Direction> step(StepRule rule, TilePoint next) {
        if (!rule.canStep(tile.x(), tile.y(), next.x(), next.y())) {
            route.clear();
            return Optional.empty();
        }
        previous = tile;
        tile = next;
        updatesIntoStep = 0;
        return Optional.of(facing(next.x() - previous.x(), next.y() - previous.y()));
    }

    /** @return the drawn left edge, between the last tile and this one */
    public int pixelX() {
        return interpolate(previous.x(), tile.x());
    }

    /** @return the drawn top edge, between the last tile and this one */
    public int pixelY() {
        return interpolate(previous.y(), tile.y());
    }

    private int interpolate(int from, int to) {
        return (from * STEP_UPDATES + (to - from) * updatesIntoStep) * Tile.TILE_SIZE / STEP_UPDATES;
    }

    /**
     * Sprites only face four ways, so a diagonal step faces sideways.
     */
    public static Direction facing(int dx, int dy) {
        if (dx != 0) {
            return dx < 0 ? Direction.WEST : Direction.EAST;
        }
        return dy < 0 ? Direction.NORTH : Direction.SOUTH;
    }
}
