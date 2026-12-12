package dev.midnightcoder.rpg.net;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.FileSystemAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * Where the game finds the server it connects to: the file named by the {@code midnight.client.config} property,
 * else {@code config/client.properties} beside the game, else the settings built into a beta jar, which name the
 * server and its certificate for friends trying the game.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ClientSettingsFile {
    /** Where a beta jar keeps its settings, beside the certificate they name. */
    public static final String BUILT_IN = "/beta/client.properties";
    private static final Path BESIDE_THE_GAME = Path.of("config/client.properties");

    private ClientSettingsFile() {
    }

    /** @return the settings file to connect with; one that doesn't exist leaves the game offline, saying so */
    public static Path find() {
        var named = System.getProperty("midnight.client.config");
        if (named != null) {
            return Path.of(named);
        }
        if (Files.exists(BESIDE_THE_GAME)) {
            return BESIDE_THE_GAME;
        }
        var builtIn = ClientSettingsFile.class.getResource(BUILT_IN);
        if (builtIn == null) {
            return BESIDE_THE_GAME;
        }
        try {
            return inside(builtIn.toURI());
        } catch (IOException | URISyntaxException e) {
            return BESIDE_THE_GAME;
        }
    }

    /** @return the path of a resource, opening the jar it's in so its files can be read like any other */
    static Path inside(URI resource) throws IOException {
        if (!"jar".equals(resource.getScheme())) {
            return Path.of(resource);
        }
        try {
            FileSystems.newFileSystem(resource, Map.of());
        } catch (FileSystemAlreadyExistsException alreadyOpen) {
            // Opened by an earlier call; Path.of finds it.
        }
        return Path.of(resource);
    }
}
