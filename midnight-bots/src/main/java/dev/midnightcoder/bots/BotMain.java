package dev.midnightcoder.bots;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Logs a number of bots in to a running server and walks them around, reporting how they get on every ten seconds
 * until stopped. The first argument is how many bots, 10 if none is given. The password comes from the
 * {@value BotSettings#PASSWORD_VARIABLE} environment variable. The server's limits on connections and login attempts
 * per address must allow that many from this machine.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class BotMain {
    private static final Logger log = LoggerFactory.getLogger(BotMain.class);
    private static final int DEFAULT_COUNT = 10;

    private BotMain() {
    }

    static void main(String[] args) throws Exception {
        var count = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_COUNT;
        var settings = BotSettings.load(
            Path.of(System.getProperty("midnight.client.config", "config/client.properties")),
            Path.of(System.getProperty("midnight.bots.cache", "midnight_cache/cache.db")),
            count, System.getenv(BotSettings.PASSWORD_VARIABLE));
        var swarm = new BotSwarm(settings);
        var reports = Executors.newSingleThreadScheduledExecutor(task -> Thread.ofPlatform().daemon().unstarted(task));
        Runtime.getRuntime().addShutdownHook(Thread.ofPlatform().unstarted(() -> {
            reports.shutdownNow();
            swarm.close();
            log.info("Stopped: {}", swarm.stats().summary());
        }));
        swarm.start();
        reports.scheduleAtFixedRate(() -> log.info(swarm.stats().summary()), 10, 10, TimeUnit.SECONDS);
    }
}
