package dev.midnightcoder.shared.net;

import java.util.Arrays;
import java.util.List;

/**
 * What the client may send the server.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public sealed interface ClientPacket {
    int MAX_BUILD_BYTES = 64;
    /** Generous limits for the wire; the server checks the real rules for names and passwords. */
    int MAX_USERNAME_BYTES = 64;
    int MAX_PASSWORD_BYTES = 256;
    /** A saved game, compressed; it must fit in one packet. */
    int MAX_SAVE_BYTES = 64 * 1024;

    /** The first packet on every connection: which protocol, and which build of the client, is talking. */
    record Handshake(int protocolVersion, String clientBuild) implements ClientPacket {
    }

    /** Sent when the client has had nothing else to say for a while, so the server knows it's still there. */
    record Heartbeat() implements ClientPacket {
    }

    /** The checksums of the client's cache tables, so the server can send the ones that differ from its own. */
    record CacheCheck(List<TableChecksum> tables) implements ClientPacket {
        public CacheCheck {
            tables = List.copyOf(tables);
        }
    }

    /** The client's checksums after writing the tables it was sent, for the server to confirm. */
    record CacheVerified(List<TableChecksum> tables) implements ClientPacket {
        public CacheVerified {
            tables = List.copyOf(tables);
        }
    }

    /** Creates an account and logs straight in to it. */
    record Register(String username, String password) implements ClientPacket {
        // A record's own toString would print the password wherever the packet is logged.
        @Override
        public String toString() {
            return "Register[username=%s]".formatted(username);
        }
    }

    record Login(String username, String password) implements ClientPacket {
        @Override
        public String toString() {
            return "Login[username=%s]".formatted(username);
        }
    }

    /**
     * The player's saved game, compressed, for the server to keep with the account. The game still plays on the
     * client for now, so it sends its save whenever it saves.
     */
    record SaveGame(byte[] data) implements ClientPacket {
        @Override
        public boolean equals(Object other) {
            return other instanceof SaveGame(var otherData) && Arrays.equals(data, otherData);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(data);
        }

        @Override
        public String toString() {
            return "SaveGame[%d bytes]".formatted(data.length);
        }
    }

    /** Leaves the game for the login screen, keeping the connection. */
    record Logout() implements ClientPacket {
    }

    PacketRegistry<ClientPacket> REGISTRY = new PacketRegistry<>(
        new PacketCodec<>(1, Handshake.class,
            (packet, out) -> {
                out.writeInt(packet.protocolVersion());
                Bytes.writeString(out, packet.clientBuild(), MAX_BUILD_BYTES);
            },
            in -> new Handshake(in.readInt(), Bytes.readString(in, MAX_BUILD_BYTES))),
        PacketCodec.empty(2, Heartbeat.class, new Heartbeat()),
        new PacketCodec<>(3, CacheCheck.class,
            (packet, out) -> TableChecksum.writeAll(out, packet.tables()),
            in -> new CacheCheck(TableChecksum.readAll(in))),
        new PacketCodec<>(4, CacheVerified.class,
            (packet, out) -> TableChecksum.writeAll(out, packet.tables()),
            in -> new CacheVerified(TableChecksum.readAll(in))),
        new PacketCodec<>(5, Register.class,
            (packet, out) -> {
                Bytes.writeString(out, packet.username(), MAX_USERNAME_BYTES);
                Bytes.writeString(out, packet.password(), MAX_PASSWORD_BYTES);
            },
            in -> new Register(Bytes.readString(in, MAX_USERNAME_BYTES), Bytes.readString(in, MAX_PASSWORD_BYTES))),
        new PacketCodec<>(6, Login.class,
            (packet, out) -> {
                Bytes.writeString(out, packet.username(), MAX_USERNAME_BYTES);
                Bytes.writeString(out, packet.password(), MAX_PASSWORD_BYTES);
            },
            in -> new Login(Bytes.readString(in, MAX_USERNAME_BYTES), Bytes.readString(in, MAX_PASSWORD_BYTES))),
        new PacketCodec<>(7, SaveGame.class,
            (packet, out) -> Bytes.writeBytes(out, packet.data(), MAX_SAVE_BYTES),
            in -> new SaveGame(Bytes.readBytes(in, MAX_SAVE_BYTES))),
        PacketCodec.empty(8, Logout.class, new Logout())
    );
}
