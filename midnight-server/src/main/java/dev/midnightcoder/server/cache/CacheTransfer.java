package dev.midnightcoder.server.cache;

import dev.midnightcoder.shared.net.ServerPacket;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;

/**
 * The tables one client is being sent, cut into chunks, one table after another.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class CacheTransfer {
    private final ServerCache cache;
    private final Queue<String> tables;
    private String table;
    private byte[] bytes;
    private int offset;

    public CacheTransfer(ServerCache cache, List<String> tables) {
        this.cache = cache;
        this.tables = new ArrayDeque<>(tables);
    }

    /** @return the size of every chunk this transfer will send */
    public static long totalBytes(ServerCache cache, List<String> tables) {
        return tables.stream()
            .mapToLong(table -> cache.encoded(table).length)
            .sum();
    }

    public boolean hasNext() {
        return bytes != null || ! tables.isEmpty();
    }

    public ServerPacket.CacheChunk next() {
        if (bytes == null) {
            table = tables.remove();
            bytes = cache.encoded(table);
            offset = 0;
        }
        var end = Math.min(bytes.length, offset + ServerPacket.MAX_CHUNK_BYTES);
        var chunk = new ServerPacket.CacheChunk(table, end == bytes.length, Arrays.copyOfRange(bytes, offset, end));
        offset = end;
        if (chunk.last()) {
            bytes = null;
        }
        return chunk;
    }
}
