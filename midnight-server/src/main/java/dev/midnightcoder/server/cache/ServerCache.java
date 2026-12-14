package dev.midnightcoder.server.cache;

import dev.midnightcoder.cache.CacheManifest;
import dev.midnightcoder.cache.CacheTableCodec;
import dev.midnightcoder.cache.CacheTables;
import dev.midnightcoder.shared.net.TableChecksum;
import org.sqlite.SQLiteConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.*;

/**
 * The cache as clients should have it: the manifest of every table but the server's own, and each of those tables
 * already encoded, so sending one is only a matter of slicing bytes. Read once, at start-up, and never written.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ServerCache {
    private final Map<String, TableChecksum> checksums;
    private final Map<String, byte[]> encoded;

    private ServerCache(Map<String, TableChecksum> checksums, Map<String, byte[]> encoded) {
        this.checksums = checksums;
        this.encoded = encoded;
    }

    public static ServerCache load(Path file) throws IOException, SQLException {
        if (! Files.isRegularFile(file)) {
            throw new NoSuchFileException(file.toString(), null, "The server's cache isn't there");
        }
        var config = new SQLiteConfig();
        config.setReadOnly(true);
        try (var connection = config.createConnection("jdbc:sqlite:" + file.toAbsolutePath())) {
            var manifest = CacheManifest.compute(connection)
                .without(CacheTables.SERVER_ONLY);
            var checksums = new TreeMap<String, TableChecksum>();
            var encoded = new HashMap<String, byte[]>();
            for (var entry : manifest.tables()
                .entrySet()) {
                var table = entry.getKey();
                checksums.put(
                    table, new TableChecksum(
                        table, entry.getValue()
                        .crc(), entry.getValue()
                            .rows()
                    )
                );
                encoded.put(table, CacheTableCodec.encode(connection, table));
            }
            return new ServerCache(checksums, encoded);
        }
    }

    /** What a client with these tables needs: which to replace and which to drop. */
    public Plan plan(List<TableChecksum> client) {
        var theirs = byName(client);
        var replace = new TreeSet<String>();
        checksums.forEach((table, checksum) -> {
            if (! checksum.equals(theirs.get(table))) {
                replace.add(table);
            }
        });
        var drop = new TreeSet<>(theirs.keySet());
        drop.removeAll(checksums.keySet());
        return new Plan(List.copyOf(replace), List.copyOf(drop));
    }

    /** @return whether a client with these tables has exactly the server's */
    public boolean matches(List<TableChecksum> client) {
        return byName(client).equals(checksums);
    }

    public byte[] encoded(String table) {
        var bytes = encoded.get(table);
        if (bytes == null) {
            throw new IllegalArgumentException("No table named " + table);
        }
        return bytes;
    }

    public List<TableChecksum> checksums() {
        return new ArrayList<>(checksums.values());
    }

    /** The server's own tables are left out of the comparison: clients neither have them nor need them. */
    private static Map<String, TableChecksum> byName(List<TableChecksum> tables) {
        var named = new TreeMap<String, TableChecksum>();
        tables.stream()
            .filter(table -> ! CacheTables.SERVER_ONLY.contains(table.table()))
            .forEach(table -> named.put(table.table(), table));
        return named;
    }

    /**
     * @param replace the tables to send whole
     * @param drop    the tables the client has that the server doesn't
     */
    public record Plan(
        List<String> replace,
        List<String> drop
    ) {

        public boolean isEmpty() {
            return replace.isEmpty() && drop.isEmpty();
        }
    }
}
