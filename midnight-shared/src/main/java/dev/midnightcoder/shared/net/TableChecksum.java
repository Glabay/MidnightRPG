package dev.midnightcoder.shared.net;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.CorruptedFrameException;

import java.util.ArrayList;
import java.util.List;

/**
 * One cache table's checksum and row count, as the two sides compare them.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public record TableChecksum(String table, long crc, int rows) {
    public static final int MAX_TABLES = 256;
    public static final int MAX_NAME_BYTES = 64;

    static void writeAll(ByteBuf out, List<TableChecksum> tables) {
        if (tables.size() > MAX_TABLES) {
            throw new IllegalArgumentException("%d tables is over the limit of %d".formatted(tables.size(), MAX_TABLES));
        }
        out.writeShort(tables.size());
        for (var table : tables) {
            Bytes.writeString(out, table.table(), MAX_NAME_BYTES);
            out.writeLong(table.crc());
            out.writeInt(table.rows());
        }
    }

    static List<TableChecksum> readAll(ByteBuf in) {
        var count = in.readUnsignedShort();
        if (count > MAX_TABLES) {
            throw new CorruptedFrameException("%d tables is over the limit of %d".formatted(count, MAX_TABLES));
        }
        var tables = new ArrayList<TableChecksum>(count);
        for (var i = 0; i < count; i++) {
            tables.add(new TableChecksum(Bytes.readString(in, MAX_NAME_BYTES), in.readLong(), in.readInt()));
        }
        return List.copyOf(tables);
    }
}
