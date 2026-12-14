package dev.midnightcoder.server;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/**
 * Starts the server with the configuration in {@code config/server.properties}, or the file named by the
 * {@code midnight.server.config} system property.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ServerMain {
    private static final Logger log = LoggerFactory.getLogger(ServerMain.class);

    private ServerMain() {
    }

    static void main() throws Exception {
        var configFile = Path.of(System.getProperty("midnight.server.config", "config/server.properties"));
        var config = ServerConfig.load(configFile);
        var server = GameServer.start(config);
        Runtime.getRuntime()
            .addShutdownHook(Thread.ofPlatform()
                                 .name("shutdown")
                                 .unstarted(server::close));
        log.info("Listening on {}:{}", config.host(), server.port());
    }
}
