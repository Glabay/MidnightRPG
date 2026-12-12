package dev.midnightcoder.rpg.net;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Where the game finds the server, and the one certificate it trusts the server with.
 *
 * @param host               the server's address, which must be named in its certificate
 * @param port               the server's port
 * @param trustedCertificate the server's certificate, in PEM
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public record ClientConfig(String host, int port, Path trustedCertificate) {

    /** Reads the settings from a properties file; the certificate's path is relative to the file's folder. */
    public static ClientConfig load(Path file) throws IOException {
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        }
        return new ClientConfig(
            required(properties, file, "server.host"),
            Integer.parseInt(required(properties, file, "server.port")),
            file.toAbsolutePath().getParent().resolve(required(properties, file, "server.trustedCertificate")));
    }

    private static String required(Properties properties, Path file, String key) {
        var value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("%s has no '%s'".formatted(file, key));
        }
        return value.strip();
    }
}
