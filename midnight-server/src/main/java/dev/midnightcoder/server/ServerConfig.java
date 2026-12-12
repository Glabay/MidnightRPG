package dev.midnightcoder.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;

/**
 * Where the server listens, its TLS certificate and key, and how long it waits on clients.
 *
 * @param host              the address to listen on
 * @param port              the port to listen on; 0 picks a free one
 * @param certificate       the server's certificate chain, in PEM
 * @param privateKey        the certificate's private key, in unencrypted PKCS#8 PEM
 * @param handshakeTimeout  how long a new connection has to complete the handshake
 * @param idleTimeout       how long a connection may send nothing, not even a heartbeat, before it's closed
 * @param heartbeatInterval how long the server stays quiet before sending a heartbeat
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public record ServerConfig(String host, int port, Path certificate, Path privateKey,
                           Duration handshakeTimeout, Duration idleTimeout, Duration heartbeatInterval) {

    /**
     * Reads the configuration from a properties file. The TLS paths are relative to the file's folder.
     */
    public static ServerConfig load(Path file) throws IOException {
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        }
        var folder = file.toAbsolutePath().getParent();
        return new ServerConfig(
            required(properties, file, "host"),
            Integer.parseInt(required(properties, file, "port")),
            folder.resolve(required(properties, file, "tls.certificate")),
            folder.resolve(required(properties, file, "tls.privateKey")),
            seconds(properties, file, "handshake.timeoutSeconds"),
            seconds(properties, file, "idle.timeoutSeconds"),
            seconds(properties, file, "heartbeat.intervalSeconds"));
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
