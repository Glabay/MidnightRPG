package dev.midnightcoder.server.net;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.openssl.jcajce.JcaPKCS8Generator;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.util.IPAddress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Makes a self-signed certificate for localhost and its key, so the server and a client on the same machine can talk
 * over TLS during development. The client trusts this one certificate and nothing else.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class DevCertificate {
    private static final Logger log = LoggerFactory.getLogger(DevCertificate.class);
    public static final String CERTIFICATE_FILE = "dev-cert.pem";
    public static final String KEY_FILE = "dev-key.pem";
    private static final int VALID_DAYS = 365;

    private DevCertificate() {
    }

    /**
     * Writes the pair into the folder given as the first argument, unless one is already there. Any further arguments
     * are more names the certificate covers, such as the address friends connect to.
     */
    static void main(String[] args) throws GeneralSecurityException, IOException {
        if (args.length < 1) {
            throw new IllegalArgumentException("Usage: DevCertificate <folder> [host...]");
        }
        var folder = Path.of(args[0]);
        // Replacing an existing pair would lock out every client that already trusts it.
        if (Files.exists(folder.resolve(CERTIFICATE_FILE)) || Files.exists(folder.resolve(KEY_FILE))) {
            log.info("A development certificate is already in {}; delete it to make a new one", folder);
            return;
        }
        var hosts = List.of(args)
            .subList(1, args.length);
        write(folder, hosts);
        log.info(
            "Wrote a development certificate and key to {}, for localhost{}", folder, hosts.isEmpty()
                ? ""
                : " and " + String.join(", ", hosts)
        );
    }

    public static void write(Path folder) throws GeneralSecurityException, IOException {
        write(folder, List.of());
    }

    /** Writes a pair for localhost and the hosts given, each an IP address or a DNS name. */
    public static void write(Path folder, List<String> hosts) throws GeneralSecurityException, IOException {
        var generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        var keys = generator.generateKeyPair();
        var name = new X500Name("CN=localhost");
        var now = Instant.now();
        var builder = new JcaX509v3CertificateBuilder(
            name, BigInteger.valueOf(now.toEpochMilli()), Date.from(now.minus(1, ChronoUnit.DAYS)),
                                                      Date.from(now.plus(VALID_DAYS, ChronoUnit.DAYS)), name, keys.getPublic()
        );
        builder.addExtension(Extension.subjectAlternativeName, false, new GeneralNames(names(hosts)));
        X509Certificate certificate;
        try {
            var signer = new JcaContentSignerBuilder("SHA256withECDSA").build(keys.getPrivate());
            certificate = new JcaX509CertificateConverter().getCertificate(builder.build(signer));
        }
        catch (OperatorCreationException e) {
            throw new GeneralSecurityException("Can't sign the development certificate", e);
        }

        Files.createDirectories(folder);
        try (var writer = new JcaPEMWriter(Files.newBufferedWriter(folder.resolve(CERTIFICATE_FILE)))) {
            writer.writeObject(certificate);
        }
        try (var writer = new JcaPEMWriter(Files.newBufferedWriter(folder.resolve(KEY_FILE)))) {
            writer.writeObject(new JcaPKCS8Generator(keys.getPrivate(), null));
        }
    }

    private static GeneralName[] names(List<String> hosts) {
        var names = new ArrayList<GeneralName>();
        names.add(new GeneralName(GeneralName.dNSName, "localhost"));
        names.add(new GeneralName(GeneralName.iPAddress, "127.0.0.1"));
        for (var host : hosts) {
            var isAddress = IPAddress.isValid(host);
            names.add(new GeneralName(
                isAddress
                    ? GeneralName.iPAddress
                    : GeneralName.dNSName, host
            ));
        }
        return names.toArray(GeneralName[]::new);
    }
}
