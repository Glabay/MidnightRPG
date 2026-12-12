package dev.midnightcoder.rpg.save;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Packs the save file to send to the server, and unpacks the one the server sends back.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class SaveFiles {
    /** The largest a save may unpack to; a real one is tens of kilobytes. */
    static final int MAX_UNPACKED_BYTES = 8 * 1024 * 1024;

    private SaveFiles() {
    }

    public static byte[] pack(Path file) throws IOException {
        var deflater = new Deflater(Deflater.BEST_COMPRESSION);
        try {
            deflater.setInput(Files.readAllBytes(file));
            deflater.finish();
            var out = new ByteArrayOutputStream();
            var buffer = new byte[8192];
            while (!deflater.finished()) {
                out.write(buffer, 0, deflater.deflate(buffer));
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }

    /** Writes the unpacked save over the file, whole or not at all. */
    public static void unpack(byte[] packed, Path file) throws IOException {
        var inflater = new Inflater();
        try {
            inflater.setInput(packed);
            var out = new ByteArrayOutputStream();
            var buffer = new byte[8192];
            while (!inflater.finished()) {
                var read = inflater.inflate(buffer);
                if (read == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                    throw new IOException("The save from the server is cut short");
                }
                out.write(buffer, 0, read);
                if (out.size() > MAX_UNPACKED_BYTES) {
                    throw new IOException("The save from the server is too large");
                }
            }
            var parent = file.toAbsolutePath().getParent();
            Files.createDirectories(parent);
            var partial = Files.createTempFile(parent, "save", ".part");
            try {
                Files.write(partial, out.toByteArray());
                Files.move(partial, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(partial);
            }
        } catch (DataFormatException e) {
            throw new IOException("The save from the server isn't readable", e);
        } finally {
            inflater.end();
        }
    }
}
