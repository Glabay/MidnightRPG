/**
 * What both the client and the server need: game rules such as walking and pathfinding, and the network protocol
 * between them. Headless, with no window or toolkit.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
module dev.midnightcoder.shared {
    requires transitive io.netty.buffer;
    requires transitive io.netty.codec;
    requires transitive io.netty.transport;

    exports dev.midnightcoder.shared.world;
    exports dev.midnightcoder.shared.net;
}
