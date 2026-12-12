package dev.midnightcoder.shared.net;

/**
 * What the client and server agree on before any packet is read: the protocol version and the size limits.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class Protocol {
    /**
     * Stays at 1 while the game is in development. From the first public release it is raised whenever a packet is
     * added, removed or changed, so mismatched clients are turned away at the handshake.
     */
    public static final int VERSION = 1;
    /** Bytes in each frame's length prefix. */
    public static final int LENGTH_FIELD_BYTES = 4;
    /** Room for the largest packet, the cache chunks of about 64 KiB; a longer frame means a broken or hostile peer. */
    public static final int MAX_FRAME_BYTES = 96 * 1024;

    private Protocol() {
    }
}
