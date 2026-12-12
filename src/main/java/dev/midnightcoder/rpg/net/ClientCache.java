package dev.midnightcoder.rpg.net;

import dev.midnightcoder.cache.CacheManifest;
import dev.midnightcoder.cache.CacheTableCodec;
import dev.midnightcoder.cache.CacheTables;
import dev.midnightcoder.shared.net.TableChecksum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The game's cache file, as the server checks and updates it. An update is written into a copy, in one transaction,
 * and only replaces the cache once the server has confirmed it, so a failed or cut-off update leaves the cache as
 * it was. All file work runs on the cache's own thread; the game thread only starts it and collects the results.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ClientCache implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(ClientCache.class);

    private final Path file;
    private final Path copy;
    private final ExecutorService thread =
        Executors.newSingleThreadExecutor(task -> Thread.ofPlatform().name("cache").daemon().unstarted(task));
    /** The copy being written; touched only on the cache's thread. */
    private Connection update;

    public ClientCache(Path file) {
        this.file = file;
        this.copy = file.resolveSibling(file.getFileName() + ".update");
    }

    public boolean exists() {
        return Files.isRegularFile(file);
    }

    /** @return the checksums of the tables the server sends; none when there's no cache yet */
    public CompletableFuture<List<TableChecksum>> checksums() {
        return CompletableFuture.supplyAsync(() -> checksumsOf(file), thread);
    }

    /** Starts a copy of the cache to write the server's tables into. */
    public CompletableFuture<Void> startUpdate() {
        return CompletableFuture.runAsync(() -> {
            try {
                closeUpdate();
                if (exists()) {
                    Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
                } else {
                    Files.deleteIfExists(copy);
                }
                update = DriverManager.getConnection("jdbc:sqlite:" + copy.toAbsolutePath());
                update.setAutoCommit(false);
            } catch (IOException | SQLException e) {
                throw new CacheUpdateException("Couldn't start the cache update", e);
            }
        }, thread);
    }

    /** Replaces one table in the copy with the server's. */
    public CompletableFuture<Void> write(String table, byte[] encoded) {
        return CompletableFuture.runAsync(() -> {
            try {
                CacheTableCodec.write(requireUpdate(), table, encoded);
            } catch (IOException | SQLException e) {
                throw new CacheUpdateException("Couldn't write table " + table, e);
            }
        }, thread);
    }

    /** Drops the tables, commits the copy and returns its checksums, for the server to confirm. */
    public CompletableFuture<List<TableChecksum>> finishUpdate(List<String> drop) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                var connection = requireUpdate();
                for (var table : drop) {
                    CacheTableCodec.drop(connection, table);
                }
                connection.commit();
                closeUpdate();
            } catch (SQLException e) {
                throw new CacheUpdateException("Couldn't finish the cache update", e);
            }
            return checksumsOf(copy);
        }, thread);
    }

    /** Puts the finished copy in place of the cache, once the server has confirmed it. */
    public CompletableFuture<Void> install() {
        return CompletableFuture.runAsync(() -> {
            try {
                Files.move(copy, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                throw new CacheUpdateException("Couldn't put the updated cache in place", e);
            }
        }, thread);
    }

    /** Throws away an unfinished or unconfirmed copy; the cache stays as it was. */
    public CompletableFuture<Void> abandon() {
        return CompletableFuture.runAsync(() -> {
            try {
                if (update != null) {
                    update.rollback();
                }
                closeUpdate();
                Files.deleteIfExists(copy);
            } catch (IOException | SQLException e) {
                log.warn("Couldn't throw away the unfinished cache update at {}", copy, e);
            }
        }, thread);
    }

    @Override
    public void close() {
        abandon().join();
        thread.shutdown();
    }

    private Connection requireUpdate() {
        if (update == null) {
            throw new IllegalStateException("No cache update has been started");
        }
        return update;
    }

    private void closeUpdate() throws SQLException {
        if (update != null) {
            update.close();
            update = null;
        }
    }

    private static List<TableChecksum> checksumsOf(Path cache) {
        try {
            return CacheManifest.compute(cache).without(CacheTables.SERVER_ONLY).tables().entrySet().stream()
                .map(entry -> new TableChecksum(entry.getKey(), entry.getValue().crc(), entry.getValue().rows()))
                .toList();
        } catch (SQLException e) {
            throw new CacheUpdateException("Couldn't read the cache at " + cache, e);
        }
    }

    /** Something went wrong reading or writing the cache file. */
    public static final class CacheUpdateException extends RuntimeException {
        CacheUpdateException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
