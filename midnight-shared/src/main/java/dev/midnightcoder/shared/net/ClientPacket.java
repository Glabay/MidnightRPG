package dev.midnightcoder.shared.net;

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
            in -> new CacheVerified(TableChecksum.readAll(in)))
    );
}
