package dev.midnightcoder.server.world;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

/**
 * What each colour in a region's map images stands for, as far as walking goes: open ground, ground nobody can walk
 * on, or an object, which blocks the tiles it stands on. A colour with no tile is no ground at all.
 * <p>
 * The colours come from the cache's tiles table, which the game reads too, to draw them; a test builds every region
 * both ways and checks they agree.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class MapColors {

    /** What a colour stands for. */
    public sealed interface Kind {
        record OpenGround() implements Kind {}

        record BlockedGround() implements Kind {}

        record Object(int objectId) implements Kind {}
    }

    private static final int OPAQUE = 0xFF000000;

    private final Map<Integer, Kind> kinds;

    MapColors(Map<Integer, Kind> kinds) {
        this.kinds = Map.copyOf(kinds);
    }

    /** Reads what every tile's colour stands for from the cache's tiles table. */
    static MapColors read(Connection connection) throws SQLException {
        var kinds = new HashMap<Integer, Kind>();
        try (
            var statement = connection.createStatement(); var row = statement.executeQuery("SELECT color_hex, layer, walkable, object_id FROM tiles")
        ) {
            while (row.next()) {
                var argb = OPAQUE | HexFormat.fromHexDigits(row.getString("color_hex")
                                                                .strip()
                                                                .substring(1));
                Kind kind = switch (row.getString("layer")) {
                    case "OBJECT" -> new Kind.Object(row.getInt("object_id"));
                    default -> row.getInt("walkable") == 1
                        ? new Kind.OpenGround()
                        : new Kind.BlockedGround();
                };
                kinds.put(argb, kind);
            }
        }
        return new MapColors(kinds);
    }

    /** @return what the colour stands for, or nothing for a colour that isn't ground or an object */
    public Optional<Kind> kindOf(int argb) {
        return Optional.ofNullable(kinds.get(argb));
    }
}
