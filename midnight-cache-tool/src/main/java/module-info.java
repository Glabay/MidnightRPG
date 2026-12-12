/**
 * The standalone cache tool: JavaFX editors for viewing and changing everything in the cache.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
module dev.midnightcoder.cache.tool {
    requires dev.midnightcoder.cache;
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics;
    requires java.desktop;
    requires java.sql;
    requires java.prefs;
    requires org.slf4j;

    exports dev.midnightcoder.cache.tool;
    opens dev.midnightcoder.cache.tool to javafx.fxml;
    exports dev.midnightcoder.cache.editors;
    opens dev.midnightcoder.cache.editors to javafx.fxml;
    exports dev.midnightcoder.cache.pickers;
    opens dev.midnightcoder.cache.pickers to javafx.fxml;
}
