package dev.midnightcoder.shared.net;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.CorruptedFrameException;

import java.nio.charset.StandardCharsets;

/**
 * Field encodings the packets share.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class Bytes {

    private Bytes() {
    }

    /** Writes UTF-8 text after its length in bytes, as an unsigned short. */
    public static void writeString(ByteBuf out, String text, int maxBytes) {
        var bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > maxBytes) {
            throw new IllegalArgumentException("Text of %d bytes is over the limit of %d".formatted(bytes.length, maxBytes));
        }
        out.writeShort(bytes.length);
        out.writeBytes(bytes);
    }

    public static String readString(ByteBuf in, int maxBytes) {
        var length = in.readUnsignedShort();
        if (length > maxBytes || length > in.readableBytes()) {
            throw new CorruptedFrameException("Text of %d bytes is over the limit of %d".formatted(length, maxBytes));
        }
        return in.readCharSequence(length, StandardCharsets.UTF_8).toString();
    }
}
