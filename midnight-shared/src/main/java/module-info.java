/**
 * What both the client and the server need: game rules such as walking, pathfinding, items and the containers that
 * hold them, and the network protocol
 * between them. Headless, with no window or toolkit.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
module dev.midnightcoder.shared {
    requires transitive dev.midnightcoder.cache;
    requires transitive io.netty.buffer;
    requires transitive io.netty.codec;
    requires transitive io.netty.transport;

    exports dev.midnightcoder.shared.world;
    exports dev.midnightcoder.shared.net;
    exports dev.midnightcoder.shared.item;
    exports dev.midnightcoder.shared.inventory;
    exports dev.midnightcoder.shared.inventory.container;
    exports dev.midnightcoder.shared.skill;
    exports dev.midnightcoder.shared.combat;
    exports dev.midnightcoder.shared.drop;
}
