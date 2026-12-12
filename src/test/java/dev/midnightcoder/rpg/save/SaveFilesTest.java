package dev.midnightcoder.rpg.save;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
class SaveFilesTest {
    @TempDir
    Path folder;

    @Test
    @DisplayName("a packed save unpacks to the same bytes, and shrinks")
    void roundTrip() throws Exception {
        var bytes = new byte[65_536];
        var random = new byte[2000];
        new Random(3).nextBytes(random);
        System.arraycopy(random, 0, bytes, 0, random.length);
        var file = Files.write(folder.resolve("player.db"), bytes);
        var packed = SaveFiles.pack(file);
        assertTrue(packed.length < bytes.length / 4, "packed to " + packed.length);
        var restored = folder.resolve("saves/restored.db");
        SaveFiles.unpack(packed, restored);
        assertArrayEquals(bytes, Files.readAllBytes(restored));
    }

    @Test
    @DisplayName("a broken save from the server leaves the file as it was")
    void broken() throws Exception {
        var file = Files.write(folder.resolve("player.db"), new byte[]{1, 2, 3});
        assertThrows(IOException.class, () -> SaveFiles.unpack(new byte[]{9, 9, 9}, file));
        var packed = SaveFiles.pack(Files.write(folder.resolve("other.db"), new byte[5000]));
        assertThrows(IOException.class, () -> SaveFiles.unpack(java.util.Arrays.copyOf(packed, packed.length / 2), file));
        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(file));
    }
}
