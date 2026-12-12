package dev.midnightcoder.shared.net;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.codec.EncoderException;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import io.netty.handler.codec.LengthFieldPrepender;
import io.netty.handler.codec.MessageToByteEncoder;
import io.netty.handler.codec.MessageToMessageDecoder;

import java.util.List;

/**
 * Puts packets on a connection: each is a frame of a length, an opcode and the packet's fields. Frames longer than
 * {@link Protocol#MAX_FRAME_BYTES} are refused both ways.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class PacketCodecs {

    private PacketCodecs() {
    }

    /** Adds framing and packet coding to the end of the pipeline: it reads {@code inbound} and writes {@code outbound}. */
    public static <I, O> void install(ChannelPipeline pipeline, PacketRegistry<I> inbound, PacketRegistry<O> outbound,
                                      Class<O> outboundType) {
        pipeline.addLast("frame-decoder", new LengthFieldBasedFrameDecoder(
            Protocol.MAX_FRAME_BYTES, 0, Protocol.LENGTH_FIELD_BYTES, 0, Protocol.LENGTH_FIELD_BYTES));
        pipeline.addLast("frame-encoder", new LengthFieldPrepender(Protocol.LENGTH_FIELD_BYTES));
        pipeline.addLast("packet-decoder", new Decoder<>(inbound));
        pipeline.addLast("packet-encoder", new Encoder<>(outbound, outboundType));
    }

    private static final class Decoder<T> extends MessageToMessageDecoder<ByteBuf> {
        private final PacketRegistry<T> registry;

        private Decoder(PacketRegistry<T> registry) {
            super(ByteBuf.class);
            this.registry = registry;
        }

        @Override
        protected void decode(ChannelHandlerContext context, ByteBuf frame, List<Object> out) {
            out.add(registry.decode(frame));
        }
    }

    private static final class Encoder<T> extends MessageToByteEncoder<T> {
        private final PacketRegistry<T> registry;

        private Encoder(PacketRegistry<T> registry, Class<T> type) {
            super(type);
            this.registry = registry;
        }

        @Override
        protected void encode(ChannelHandlerContext context, T packet, ByteBuf out) {
            registry.encode(packet, out);
            if (out.readableBytes() > Protocol.MAX_FRAME_BYTES) {
                throw new EncoderException("%s is %d bytes, over the frame limit"
                    .formatted(packet.getClass().getSimpleName(), out.readableBytes()));
            }
        }
    }
}
