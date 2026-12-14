package dev.midnightcoder.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;

/**
 * Where the server listens, its TLS certificate and key, its cache and accounts, and how long it waits on clients.
 *
 * @param host        the address to listen on
 * @param port        the port to listen on; 0 picks a free one
 * @param certificate the server's certificate chain, in PEM
 * @param privateKey  the certificate's private key, in unencrypted PKCS#8 PEM
 * @param cache       the cache file, which the server only reads
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public record ServerConfig(
    String host,
    int port,
    Path certificate,
    Path privateKey,
    Path cache,
    Accounts accounts,
    Timeouts timeouts,
    Limits limits
) {

    /**
     * What one address may do, so a single machine can't take up the server. A load test from one machine raises them.
     *
     * @param connectionsPerAddress  the most connections it may have open at once
     * @param loginAttemptsPerMinute the most logins and registrations it may try in a minute
     */
    public record Limits(
        int connectionsPerAddress,
        int loginAttemptsPerMinute
    ) {}

    /**
     * @param database           the accounts database, made if it isn't there
     * @param passwordIterations how many PBKDF2 rounds a new password is hashed with
     */
    public record Accounts(
        Path database,
        int passwordIterations
    ) {}

    /**
     * @param handshake         how long a new connection has to complete the handshake
     * @param login             how long the player has to log in once the cache is ready
     * @param cacheCheck        how long the client has to send its cache checksums
     * @param cacheUpdate       how long the client has to receive and confirm a cache update
     * @param idle              how long a connection may send nothing, not even a heartbeat, before it's closed
     * @param heartbeatInterval how long the server stays quiet before sending a heartbeat
     */
    public record Timeouts(
        Duration handshake,
        Duration cacheCheck,
        Duration cacheUpdate,
        Duration login,
        Duration idle,
        Duration heartbeatInterval
    ) {}

    /**
     * Reads the configuration from a properties file. The TLS and cache paths are relative to the file's folder.
     */
    public static ServerConfig load(Path file) throws IOException {
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        }
        var folder = file.toAbsolutePath()
            .getParent();
        return new ServerConfig(
            required(properties, file, "host"), Integer.parseInt(required(properties, file, "port")),
            folder.resolve(required(properties, file, "tls.certificate")), folder.resolve(required(properties, file, "tls.privateKey")),
            folder.resolve(required(properties, file, "cache.path"))
                .normalize(), new Accounts(
            folder.resolve(required(properties, file, "accounts.path"))
                .normalize(), Integer.parseInt(required(properties, file, "password.iterations"))
        ), new Timeouts(
            seconds(properties, file, "handshake.timeoutSeconds"), seconds(properties, file, "cacheCheck.timeoutSeconds"),
            seconds(properties, file, "cacheUpdate.timeoutSeconds"), seconds(properties, file, "login.timeoutSeconds"),
            seconds(properties, file, "idle.timeoutSeconds"), seconds(properties, file, "heartbeat.intervalSeconds")
        ),
            new Limits(
                Integer.parseInt(required(properties, file, "connections.perAddress")),
                Integer.parseInt(required(properties, file, "login.attemptsPerMinute"))
            )
        );
    }

    private static String required(Properties properties, Path file, String key) {
        var value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("%s has no '%s'".formatted(file, key));
        }
        return value.strip();
    }

    private static Duration seconds(Properties properties, Path file, String key) {
        return Duration.ofSeconds(Long.parseLong(required(properties, file, key)));
    }
}
