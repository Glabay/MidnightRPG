package dev.midnightcoder.bots;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;

/**
 * What the bots connect to and how they behave. The server's address and certificate come from the game's own
 * settings file. The password comes from the environment, never from the code or the command line, and is never
 * shown.
 *
 * @param cache       the cache the server sends from, to prove the bots have the same data
 * @param count       how many bots log in
 * @param namePrefix  each bot is named this followed by its number
 * @param password    every bot's password, used to register it or log it in
 * @param startEvery  how long to wait between starting one bot and the next
 * @param walkEvery   how often each bot walks somewhere new
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record BotSettings(String host, int port, Path trustedCertificate, Path cache, int count, String namePrefix,
                          String password, Duration startEvery, Duration walkEvery) {
    /** The environment variable the bots' password is read from. */
    public static final String PASSWORD_VARIABLE = "MIDNIGHT_BOT_PASSWORD";

    public BotSettings {
        if (count < 1) {
            throw new IllegalArgumentException("There must be at least one bot");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Set " + PASSWORD_VARIABLE + " to the password the bots should use");
        }
    }

    /** Never shows the password. */
    @Override
    public String toString() {
        return "BotSettings[%s:%d, %d bots named %s#]".formatted(host, port, count, namePrefix);
    }

    /** Reads the server's address and certificate from the game's settings file, as the game does. */
    public static BotSettings load(Path clientConfig, Path cache, int count, String password) throws IOException {
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(clientConfig)) {
            properties.load(reader);
        }
        var folder = clientConfig.toAbsolutePath().getParent();
        return new BotSettings(required(properties, clientConfig, "server.host"),
            Integer.parseInt(required(properties, clientConfig, "server.port")),
            folder.resolve(required(properties, clientConfig, "server.trustedCertificate")), cache, count, "bot",
            password, Duration.ofMillis(200), Duration.ofSeconds(3));
    }

    /** @return the name of the bot with that number, from 1 */
    public String name(int number) {
        return namePrefix + number;
    }

    private static String required(Properties properties, Path file, String key) {
        var value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("%s has no '%s'".formatted(file, key));
        }
        return value.strip();
    }
}
