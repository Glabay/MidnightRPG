package dev.midnightcoder.cache;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.regex.Pattern;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Turns one cache table, its schema and every row, into compressed bytes, and writes those bytes into another
 * database as that table. The server sends tables this way, so a client's copy matches the server's row for row and
 * has the same manifest checksum.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class CacheTableCodec {
    private static final int FORMAT = 1;
    private static final byte END = 0;
    private static final byte ROW = 1;
    private static final byte NULL = 0;
    private static final byte INTEGER = 1;
    private static final byte REAL = 2;
    private static final byte TEXT = 3;
    private static final byte BLOB = 4;

    private CacheTableCodec() {
    }

    /** @return the table's schema and rows, compressed */
    public static byte[] encode(Connection connection, String table) throws SQLException, IOException {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(new DeflaterOutputStream(bytes))) {
            out.writeInt(FORMAT);
            writeText(out, createStatement(connection, table));
            try (var statement = connection.createStatement();
                 var rows = statement.executeQuery("SELECT * FROM " + quote(table))) {
                var columns = rows.getMetaData().getColumnCount();
                out.writeInt(columns);
                while (rows.next()) {
                    out.writeByte(ROW);
                    for (var column = 1; column <= columns; column++) {
                        writeValue(out, rows, column);
                    }
                }
            }
            out.writeByte(END);
        }
        return bytes.toByteArray();
    }

    /**
     * Replaces the table in the database with the encoded one. Runs inside the caller's transaction, so a failure
     * part-way leaves the database as it was once the caller rolls back.
     */
    public static void write(Connection connection, String table, byte[] encoded) throws SQLException, IOException {
        try (var in = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(encoded)))) {
            var format = in.readInt();
            if (format != FORMAT) {
                throw new IOException("Table %s is in format %d, not %d".formatted(table, format, FORMAT));
            }
            var create = readText(in);
            checkCreates(create, table);
            var columns = in.readInt();
            try (var statement = connection.createStatement()) {
                statement.execute("DROP TABLE IF EXISTS " + quote(table));
                statement.execute(create);
            }
            var placeholders = "?" + ", ?".repeat(Math.max(0, columns - 1));
            try (var insert = connection.prepareStatement("INSERT INTO " + quote(table) + " VALUES (" + placeholders + ")")) {
                for (var marker = in.readByte(); marker != END; marker = in.readByte()) {
                    if (marker != ROW) {
                        throw new IOException("Unknown row marker " + marker);
                    }
                    for (var column = 1; column <= columns; column++) {
                        readValue(in, insert, column);
                    }
                    insert.addBatch();
                }
                insert.executeBatch();
            }
            // Reading on to the end checks the compressed stream's own trailer, so cut-off bytes are caught.
            if (in.read() != -1) {
                throw new IOException("Table %s has bytes after its last row".formatted(table));
            }
        }
    }

    /** Drops a table the server no longer has. */
    public static void drop(Connection connection, String table) throws SQLException {
        try (var statement = connection.createStatement()) {
            statement.execute("DROP TABLE IF EXISTS " + quote(table));
        }
    }

    private static String createStatement(Connection connection, String table) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT sql FROM sqlite_master WHERE type = 'table' AND name = ?")) {
            statement.setString(1, table);
            try (var result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("No table named " + table);
                }
                return result.getString(1);
            }
        }
    }

    /** Only a plain CREATE TABLE for the named table may run; anything else in the bytes is refused. */
    private static void checkCreates(String create, String table) throws IOException {
        var expected = Pattern.compile("CREATE TABLE\\s+\"?" + Pattern.quote(table) + "\"?\\s*\\([^;]*\\)\\s*",
            Pattern.CASE_INSENSITIVE);
        if (!expected.matcher(create).matches()) {
            throw new IOException("The schema sent for %s isn't a CREATE TABLE for it".formatted(table));
        }
    }

    private static void writeValue(DataOutputStream out, ResultSet rows, int column) throws SQLException, IOException {
        switch (rows.getObject(column)) {
            case null -> out.writeByte(NULL);
            case Integer value -> {
                out.writeByte(INTEGER);
                out.writeLong(value);
            }
            case Long value -> {
                out.writeByte(INTEGER);
                out.writeLong(value);
            }
            case Double value -> {
                out.writeByte(REAL);
                out.writeDouble(value);
            }
            case Float value -> {
                out.writeByte(REAL);
                out.writeDouble(value);
            }
            case String value -> {
                out.writeByte(TEXT);
                writeText(out, value);
            }
            case byte[] value -> {
                out.writeByte(BLOB);
                out.writeInt(value.length);
                out.write(value);
            }
            default -> throw new SQLException("Unexpected value type in column %d: %s"
                .formatted(column, rows.getObject(column).getClass().getName()));
        }
    }

    private static void readValue(DataInputStream in, PreparedStatement insert, int column) throws SQLException, IOException {
        var tag = in.readByte();
        switch (tag) {
            case NULL -> insert.setObject(column, null);
            case INTEGER -> insert.setLong(column, in.readLong());
            case REAL -> insert.setDouble(column, in.readDouble());
            case TEXT -> insert.setString(column, readText(in));
            case BLOB -> insert.setBytes(column, readBytes(in));
            default -> throw new IOException("Unknown value type " + tag);
        }
    }

    private static void writeText(DataOutputStream out, String text) throws IOException {
        var bytes = text.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String readText(DataInputStream in) throws IOException {
        return new String(readBytes(in), StandardCharsets.UTF_8);
    }

    private static byte[] readBytes(DataInputStream in) throws IOException {
        var length = in.readInt();
        if (length < 0) {
            throw new IOException("Negative length " + length);
        }
        var bytes = new byte[length];
        in.readFully(bytes);
        return bytes;
    }

    private static String quote(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }
}
