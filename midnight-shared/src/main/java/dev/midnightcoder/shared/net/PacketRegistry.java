package dev.midnightcoder.shared.net;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.CorruptedFrameException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The packets one side may send, by opcode. Reading a frame with an unknown opcode, or with bytes left over after
 * its packet, fails, so a peer can't slip in data the other side would ignore.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class PacketRegistry<T> {
    private final Map<Integer, PacketCodec<? extends T>> byOpcode = new HashMap<>();
    private final Map<Class<?>, PacketCodec<? extends T>> byType = new HashMap<>();

    @SafeVarargs
    public PacketRegistry(PacketCodec<? extends T>... codecs) {
        for (var codec : List.of(codecs)) {
            if (byOpcode.put(codec.opcode(), codec) != null) {
                throw new IllegalArgumentException("Opcode %d is used twice".formatted(codec.opcode()));
            }
            if (byType.put(codec.type(), codec) != null) {
                throw new IllegalArgumentException(codec.type().getSimpleName() + " is registered twice");
            }
        }
    }

    public void encode(T packet, ByteBuf out) {
        var codec = byType.get(packet.getClass());
        if (codec == null) {
            throw new IllegalArgumentException(packet.getClass().getSimpleName() + " has no codec");
        }
        out.writeByte(codec.opcode());
        codec.write(packet, out);
    }

    public T decode(ByteBuf in) {
        var opcode = in.readUnsignedByte();
        var codec = byOpcode.get((int) opcode);
        if (codec == null) {
            throw new CorruptedFrameException("Unknown opcode " + opcode);
        }
        T packet = codec.decoder().apply(in);
        if (in.isReadable()) {
            throw new CorruptedFrameException("%d bytes left over after %s"
                .formatted(in.readableBytes(), codec.type().getSimpleName()));
        }
        return packet;
    }
}
