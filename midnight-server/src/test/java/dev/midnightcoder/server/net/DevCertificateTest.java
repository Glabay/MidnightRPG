package dev.midnightcoder.server.net;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for the development certificate's names.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Development certificate")
class DevCertificateTest {
    /** The kinds of name in a certificate's subject alternative names. */
    private static final int DNS = 2;
    private static final int IP = 7;

    @TempDir
    Path folder;

    @Test
    @DisplayName("covers localhost, and each extra host as an address or a name")
    void names() throws Exception {
        DevCertificate.write(folder, List.of("203.0.113.7", "game.example.test"));
        X509Certificate certificate;
        try (var in = Files.newInputStream(folder.resolve(DevCertificate.CERTIFICATE_FILE))) {
            certificate = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
        }
        assertEquals(List.of(List.of(DNS, "localhost"), List.of(IP, "127.0.0.1"), List.of(IP, "203.0.113.7"),
                List.of(DNS, "game.example.test")),
            certificate.getSubjectAlternativeNames().stream().map(name -> List.copyOf(name)).toList());
    }
}
