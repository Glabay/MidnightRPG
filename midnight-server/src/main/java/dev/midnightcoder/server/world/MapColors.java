package dev.midnightcoder.server.world;

import java.util.Map;
import java.util.Optional;

/**
 * What each colour in a region's map images stands for, as far as walking goes: open ground, ground nobody can walk
 * on, or an object, which blocks the tiles it stands on. A colour not listed here is no ground at all.
 * <p>
 * The game reads the same colours through its tile registry, to draw them; a test builds every region both ways
 * and checks they agree.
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
        record OpenGround() implements Kind {
        }

        record BlockedGround() implements Kind {
        }

        record Object(int objectId) implements Kind {
        }
    }

    private static final Kind OPEN = new Kind.OpenGround();
    private static final Kind BLOCKED = new Kind.BlockedGround();

    private static final Map<Integer, Kind> KINDS = Map.ofEntries(
        // Grass, dirt, paths and floors.
        Map.entry(0xFF00FF00, OPEN),
        Map.entry(0xFF7F7F40, OPEN), Map.entry(0xFF7F7F80, OPEN), Map.entry(0xFF7F7F10, OPEN),
        Map.entry(0xFF7F7F2A, OPEN), Map.entry(0xFF7F7F3A, OPEN), Map.entry(0xFF7F7F5A, OPEN),
        Map.entry(0xFF7F7F6A, OPEN), Map.entry(0xFF7F7F7A, OPEN), Map.entry(0xFF7F7F8A, OPEN),
        Map.entry(0xFF7F7F9A, OPEN), Map.entry(0xFF7F7F0A, OPEN), Map.entry(0xFF7F7F1A, OPEN),
        Map.entry(0xFF7B8C7E, OPEN),
        Map.entry(0xFFA0A0A0, OPEN), Map.entry(0xFF7F7F00, OPEN), Map.entry(0xFF2A882A, OPEN),
        // Water and its banks.
        Map.entry(0xFF0050FF, BLOCKED), Map.entry(0xFF0060FF, BLOCKED), Map.entry(0xFF0080FF, BLOCKED),
        Map.entry(0xFF0090FF, BLOCKED), Map.entry(0xFF0070FF, BLOCKED), Map.entry(0xFF00A0FF, BLOCKED),
        Map.entry(0xFF00B0FF, BLOCKED), Map.entry(0xFF00D0FF, BLOCKED), Map.entry(0xFF0010FF, BLOCKED),
        Map.entry(0xFF0020FF, BLOCKED), Map.entry(0xFF0030FF, BLOCKED), Map.entry(0xFF0040FF, BLOCKED),
        Map.entry(0xFF0000FF, BLOCKED),
        // Stone and wooden walls.
        Map.entry(0xFF7F7F7F, BLOCKED), Map.entry(0xFF6F6F6F, BLOCKED),
        Map.entry(0xFF774500, BLOCKED), Map.entry(0xFF603800, BLOCKED),
        // Rocks.
        Map.entry(0xFFA1A1A1, object(0)), Map.entry(0xFFA2A2A2, object(1)), Map.entry(0xFFA3A3A3, object(2)),
        Map.entry(0xFFA4A4A4, object(3)), Map.entry(0xFFA5A5A5, object(4)), Map.entry(0xFFA6A6A6, object(5)),
        // Tree stumps. Orange and yellow stumps share a colour, which the game reads as yellow.
        Map.entry(0xFF4A882A, object(6)), Map.entry(0xFF9A882A, object(7)), Map.entry(0xFF5A882A, object(9)),
        Map.entry(0xFF7A882A, object(10)), Map.entry(0xFF8A882A, object(11)),
        // Bushes and trees.
        Map.entry(0xFF3A882A, object(12)), Map.entry(0xFF3A883A, object(13)),
        Map.entry(0xFF4A883A, object(14)), Map.entry(0xFF4A884A, object(15)), Map.entry(0xFF4A885A, object(16)),
        Map.entry(0xFF4A886A, object(17)),
        // Fishing spots and the things players make with.
        Map.entry(0xFF20C0FF, object(18)), Map.entry(0xFFFF6000, object(19)), Map.entry(0xFF707070, object(20)),
        Map.entry(0xFF404048, object(22)), Map.entry(0xFFC08040, object(23))
    );

    private MapColors() {
    }

    private static Kind object(int objectId) {
        return new Kind.Object(objectId);
    }

    /** @return what the colour stands for, or nothing for a colour that isn't ground or an object */
    public static Optional<Kind> kindOf(int argb) {
        return Optional.ofNullable(KINDS.get(argb));
    }
}
