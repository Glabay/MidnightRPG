package dev.midnightcoder.shared.net;

import io.netty.buffer.ByteBuf;

import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * How one kind of packet is written to and read from a frame, after its opcode.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public record PacketCodec<P>(int opcode, Class<P> type, BiConsumer<P, ByteBuf> encoder, Function<ByteBuf, P> decoder) {

    public PacketCodec {
        if (opcode < 0 || opcode > 255) {
            throw new IllegalArgumentException("Opcode %d doesn't fit in a byte".formatted(opcode));
        }
    }

    /** A packet with no fields. */
    public static <P> PacketCodec<P> empty(int opcode, Class<P> type, P instance) {
        return new PacketCodec<>(opcode, type, (_, _) -> { }, _ -> instance);
    }

    void write(Object packet, ByteBuf out) {
        encoder.accept(type.cast(packet), out);
    }
}
