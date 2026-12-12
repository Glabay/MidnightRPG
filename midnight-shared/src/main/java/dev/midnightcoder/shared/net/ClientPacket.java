package dev.midnightcoder.shared.net;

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

    PacketRegistry<ClientPacket> REGISTRY = new PacketRegistry<>(
        new PacketCodec<>(1, Handshake.class,
            (packet, out) -> {
                out.writeInt(packet.protocolVersion());
                Bytes.writeString(out, packet.clientBuild(), MAX_BUILD_BYTES);
            },
            in -> new Handshake(in.readInt(), Bytes.readString(in, MAX_BUILD_BYTES))),
        PacketCodec.empty(2, Heartbeat.class, new Heartbeat())
    );
}
