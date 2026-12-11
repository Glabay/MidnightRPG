package dev.midnightcoder.shared.world;

/**
 * Builds collision maps from text for tests: {@code #} is a wall, {@code T} an object, anything else open ground.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
final class MapFixture {
    private MapFixture() {
    }

    static CollisionMap parse(String... rows) {
        var map = new CollisionMap(rows[0].length(), rows.length);
        for (var y = 0; y < rows.length; y++) {
            for (var x = 0; x < rows[y].length(); x++) {
                switch (rows[y].charAt(x)) {
                    case '#' -> map.setGroundBlocked(x, y, true);
                    case 'T' -> map.addObject(x, y, 1);
                    default -> {
                    }
                }
            }
        }
        return map;
    }
}
