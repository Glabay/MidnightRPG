package dev.midnightcoder.shared.net;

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

    /** The client speaks this server's protocol; the connection moves on to checking the cache. */
    record HandshakeAccepted() implements ServerPacket {
    }

    /** The client can't talk to this server, for a reason to show the player; the server then closes the connection. */
    record HandshakeRejected(int serverVersion, String reason) implements ServerPacket {
    }

    /** Sent when the server has had nothing else to say for a while, so the client knows it's still there. */
    record Heartbeat() implements ServerPacket {
    }

    /** The server is closing the connection, for a reason to show the player. */
    record Disconnect(String reason) implements ServerPacket {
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
            in -> new Disconnect(Bytes.readString(in, MAX_REASON_BYTES)))
    );
}
