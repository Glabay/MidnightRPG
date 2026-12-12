package dev.midnightcoder.cache;

import org.sqlite.SQLiteConfig;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.CRC32;

/**
 * A checksum of every table in a cache, for telling which tables two caches disagree on.\n *
 * <p>Each checksum covers the table's columns and its rows, in a canonical order and encoding, so it depends only
 * on the data: two caches holding the same rows match even if SQLite laid them out differently on disk. A CRC is
 * for spotting change, not for security.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public record CacheManifest(Map<String, TableChecksum> tables) {

    /** @param rows how many rows the table holds */
    public record TableChecksum(long crc, int rows) {
    }

    private static final byte NULL = 0;
    private static final byte INTEGER = 1;
    private static final byte REAL = 2;
    private static final byte TEXT = 3;
    private static final byte BLOB = 4;

    public CacheManifest {
        tables = Collections.unmodifiableMap(new TreeMap<>(tables));
    }

    /** Checksums every table of the SQLite database at {@code jdbcUrl}. */
    public static CacheManifest compute(String jdbcUrl) throws SQLException {
        try (var connection = DriverManager.getConnection(jdbcUrl)) {
            return compute(connection);
        }
    }

    /** Checksums every table of the cache file, opened read-only; a missing file has an empty manifest. */
    public static CacheManifest compute(Path file) throws SQLException {
        if (!Files.exists(file)) {
            return new CacheManifest(Map.of());
        }
        var config = new SQLiteConfig();
        config.setReadOnly(true);
        try (var connection = config.createConnection("jdbc:sqlite:" + file.toAbsolutePath())) {
            return compute(connection);
        }
    }

    public static CacheManifest compute(Connection connection) throws SQLException {
        var tables = new TreeMap<String, TableChecksum>();
        for (var table : tableNames(connection)) {
            tables.put(table, checksum(connection, table));
        }
        return new CacheManifest(tables);
    }

    /**
     * @return this manifest without the named tables, such as the ones only the server needs
     */
    public CacheManifest without(Set<String> excluded) {
        var kept = new TreeMap<>(tables);
        kept.keySet().removeAll(excluded);
        return new CacheManifest(kept);
    }

    /**
     * @return the tables that are missing from, extra in, or different in the other manifest
     */
    public Set<String> tablesDifferentFrom(CacheManifest other) {
        var names = new HashSet<>(tables.keySet());
        names.addAll(other.tables.keySet());
        names.removeIf(name -> tables.containsKey(name) && tables.get(name).equals(other.tables.get(name)));
        return Collections.unmodifiableSortedSet(new TreeSet<>(names));
    }

    private static List<String> tableNames(Connection connection) throws SQLException {
        var names = new ArrayList<String>();
        try (var statement = connection.createStatement();
             var rows = statement.executeQuery(
                 "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' ORDER BY name")) {
            while (rows.next()) {
                names.add(rows.getString(1));
            }
        }
        return names;
    }

    private static TableChecksum checksum(Connection connection, String table) throws SQLException {
        var crc = new CRC32();
        var columns = columns(connection, table, crc);
        var orderBy = new StringBuilder();
        for (var i = 1; i <= columns; i++) {
            orderBy.append(i == 1 ? "" : ", ").append(i);
        }
        var count = 0;
        try (var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT * FROM " + quote(table) + " ORDER BY " + orderBy)) {
            while (rows.next()) {
                for (var column = 1; column <= columns; column++) {
                    update(crc, rows, column);
                }
                count++;
            }
        }
        return new TableChecksum(crc.getValue(), count);
    }

    /** Adds the table's column names and declared types to the checksum, so a changed schema shows up too. */
    private static int columns(Connection connection, String table, CRC32 crc) throws SQLException {
        var count = 0;
        try (var statement = connection.createStatement();
             var info = statement.executeQuery("PRAGMA table_info(" + quote(table) + ")")) {
            while (info.next()) {
                updateText(crc, info.getString("name"));
                updateText(crc, info.getString("type"));
                count++;
            }
        }
        return count;
    }

    private static void update(CRC32 crc, ResultSet rows, int column) throws SQLException {
        switch (rows.getObject(column)) {
            case null -> crc.update(NULL);
            case Integer value -> updateLong(crc, INTEGER, value);
            case Long value -> updateLong(crc, INTEGER, value);
            case Double value -> updateLong(crc, REAL, Double.doubleToLongBits(value));
            case Float value -> updateLong(crc, REAL, Double.doubleToLongBits(value));
            case String value -> {
                crc.update(TEXT);
                updateText(crc, value);
            }
            case byte[] value -> {
                crc.update(BLOB);
                crc.update(ByteBuffer.allocate(Integer.BYTES).putInt(value.length).array());
                crc.update(value);
            }
            default -> throw new SQLException("Unexpected value type in column %d: %s"
                .formatted(column, rows.getObject(column).getClass().getName()));
        }
    }

    private static void updateLong(CRC32 crc, byte tag, long value) {
        crc.update(tag);
        crc.update(ByteBuffer.allocate(Long.BYTES).putLong(value).array());
    }

    private static void updateText(CRC32 crc, String value) {
        var bytes = (value == null ? "" : value).getBytes(StandardCharsets.UTF_8);
        crc.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
        crc.update(bytes);
    }

    private static String quote(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }
}
