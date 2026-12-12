package dev.midnightcoder.shared.net;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * What the server may send the client.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public sealed interface ServerPacket {
    int MAX_REASON_BYTES = 512;
    /** The most of a table one chunk carries; the frame limit leaves room for the rest of the packet. */
    int MAX_CHUNK_BYTES = 64 * 1024;

    /** The client speaks this server's protocol; the connection moves on to checking the cache. */
    record HandshakeAccepted() implements ServerPacket {
    }

    /** The client can't talk to this server, for a reason to show the player; the server then closes the connection. */
    record HandshakeRejected(int serverVersion, String reason) implements ServerPacket {
    }

    /** Sent when the server has had nothing else to say for a while, so the client knows it's still there. */
    record Heartbeat() implements ServerPacket {
    }

    /**
     * The cache tables the client is about to be sent, which replace its own, and the ones it should drop.
     *
     * @param totalBytes the size of all the chunks to come, for showing progress
     */
    record CacheUpdatePlan(List<String> replace, List<String> drop, long totalBytes) implements ServerPacket {
        public CacheUpdatePlan {
            replace = List.copyOf(replace);
            drop = List.copyOf(drop);
        }
    }

    /** The next part of one table's encoded bytes; the last part says so. Tables arrive one after another. */
    record CacheChunk(String table, boolean last, byte[] data) implements ServerPacket {

        @Override
        public boolean equals(Object other) {
            return other instanceof CacheChunk(var otherTable, var otherLast, var otherData)
                && table.equals(otherTable) && last == otherLast && Arrays.equals(data, otherData);
        }

        @Override
        public int hashCode() {
            return Objects.hash(table, last, Arrays.hashCode(data));
        }

        @Override
        public String toString() {
            return "CacheChunk[table=%s, last=%s, %d bytes]".formatted(table, last, data.length);
        }
    }

    /** The client's cache matches the server's, so it can load it and move on to logging in. */
    record CacheReady() implements ServerPacket {
    }

    /** The server is closing the connection, for a reason to show the player. */
    record Disconnect(String reason) implements ServerPacket {
    }

    /**
     * The player is logged in.
     *
     * @param username   the account's name as it was registered, which is how it's shown
     * @param newAccount whether the account was just created
     * @param save       the saved game the server keeps for the account, compressed; empty when there's none yet
     */
    record LoginAccepted(String username, boolean newAccount, byte[] save) implements ServerPacket {
        @Override
        public boolean equals(Object other) {
            return other instanceof LoginAccepted(var otherName, var otherNew, var otherSave)
                && username.equals(otherName) && newAccount == otherNew && Arrays.equals(save, otherSave);
        }

        @Override
        public int hashCode() {
            return 31 * Objects.hash(username, newAccount) + Arrays.hashCode(save);
        }

        @Override
        public String toString() {
            return "LoginAccepted[username=%s, newAccount=%s, save=%d bytes]".formatted(username, newAccount, save.length);
        }
    }

    /** The login or registration was refused, with what to tell the player. The connection stays open. */
    record LoginRefused(String reason) implements ServerPacket {
    }

    PacketRegistry<ServerPacket> REGISTRY = new PacketRegistry<>(
        PacketCodec.empty(1, HandshakeAccepted.class, new HandshakeAccepted()),
        new PacketCodec<>(2, HandshakeRejected.class,
            (packet, out) -> {
                out.writeInt(packet.serverVersion());
                Bytes.writeString(out, packet.reason(), MAX_REASON_BYTES);
            },
            in -> new HandshakeRejected(in.readInt(), Bytes.readString(in, MAX_REASON_BYTES))),
        PacketCodec.empty(3, Heartbeat.class, new Heartbeat()),
        new PacketCodec<>(4, Disconnect.class,
            (packet, out) -> Bytes.writeString(out, packet.reason(), MAX_REASON_BYTES),
            in -> new Disconnect(Bytes.readString(in, MAX_REASON_BYTES))),
        new PacketCodec<>(5, CacheUpdatePlan.class,
            (packet, out) -> {
                Bytes.writeStrings(out, packet.replace(), TableChecksum.MAX_TABLES, TableChecksum.MAX_NAME_BYTES);
                Bytes.writeStrings(out, packet.drop(), TableChecksum.MAX_TABLES, TableChecksum.MAX_NAME_BYTES);
                out.writeLong(packet.totalBytes());
            },
            in -> new CacheUpdatePlan(
                Bytes.readStrings(in, TableChecksum.MAX_TABLES, TableChecksum.MAX_NAME_BYTES),
                Bytes.readStrings(in, TableChecksum.MAX_TABLES, TableChecksum.MAX_NAME_BYTES),
                in.readLong())),
        new PacketCodec<>(6, CacheChunk.class,
            (packet, out) -> {
                Bytes.writeString(out, packet.table(), TableChecksum.MAX_NAME_BYTES);
                out.writeBoolean(packet.last());
                Bytes.writeBytes(out, packet.data(), MAX_CHUNK_BYTES);
            },
            in -> new CacheChunk(Bytes.readString(in, TableChecksum.MAX_NAME_BYTES), in.readBoolean(),
                Bytes.readBytes(in, MAX_CHUNK_BYTES))),
        PacketCodec.empty(7, CacheReady.class, new CacheReady()),
        new PacketCodec<>(8, LoginAccepted.class,
            (packet, out) -> {
                Bytes.writeString(out, packet.username(), ClientPacket.MAX_USERNAME_BYTES);
                out.writeBoolean(packet.newAccount());
                Bytes.writeBytes(out, packet.save(), ClientPacket.MAX_SAVE_BYTES);
            },
            in -> new LoginAccepted(Bytes.readString(in, ClientPacket.MAX_USERNAME_BYTES), in.readBoolean(),
                Bytes.readBytes(in, ClientPacket.MAX_SAVE_BYTES))),
        new PacketCodec<>(9, LoginRefused.class,
            (packet, out) -> Bytes.writeString(out, packet.reason(), MAX_REASON_BYTES),
            in -> new LoginRefused(Bytes.readString(in, MAX_REASON_BYTES)))
    );
}
