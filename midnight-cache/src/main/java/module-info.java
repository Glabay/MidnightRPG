/**
 * The game's data: definitions of items, NPCs, objects, maps and the rest, and the SQLite cache that holds them.
 * Plain Java, so the client, the server and the cache tool can all use it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
module dev.midnightcoder.cache {
    requires java.sql;
    requires org.slf4j;
    requires org.xerial.sqlitejdbc;

    exports dev.midnightcoder.cache;
    exports dev.midnightcoder.cache.model;
}
