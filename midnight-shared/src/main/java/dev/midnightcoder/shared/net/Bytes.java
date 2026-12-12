package dev.midnightcoder.shared.net;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.CorruptedFrameException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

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

    /** Writes bytes after their count, as an int. */
    public static void writeBytes(ByteBuf out, byte[] bytes, int maxBytes) {
        if (bytes.length > maxBytes) {
            throw new IllegalArgumentException("%d bytes is over the limit of %d".formatted(bytes.length, maxBytes));
        }
        out.writeInt(bytes.length);
        out.writeBytes(bytes);
    }

    public static byte[] readBytes(ByteBuf in, int maxBytes) {
        var length = in.readInt();
        if (length < 0 || length > maxBytes || length > in.readableBytes()) {
            throw new CorruptedFrameException("%d bytes is over the limit of %d".formatted(length, maxBytes));
        }
        var bytes = new byte[length];
        in.readBytes(bytes);
        return bytes;
    }

    /** Writes text lists after their size, as an unsigned short. */
    public static void writeStrings(ByteBuf out, List<String> texts, int maxCount, int maxBytes) {
        if (texts.size() > maxCount) {
            throw new IllegalArgumentException("%d entries is over the limit of %d".formatted(texts.size(), maxCount));
        }
        out.writeShort(texts.size());
        texts.forEach(text -> writeString(out, text, maxBytes));
    }

    public static List<String> readStrings(ByteBuf in, int maxCount, int maxBytes) {
        var count = in.readUnsignedShort();
        if (count > maxCount) {
            throw new CorruptedFrameException("%d entries is over the limit of %d".formatted(count, maxCount));
        }
        var texts = new ArrayList<String>(count);
        for (var i = 0; i < count; i++) {
            texts.add(readString(in, maxBytes));
        }
        return List.copyOf(texts);
    }

    public static String readString(ByteBuf in, int maxBytes) {
        var length = in.readUnsignedShort();
        if (length > maxBytes || length > in.readableBytes()) {
            throw new CorruptedFrameException("Text of %d bytes is over the limit of %d".formatted(length, maxBytes));
        }
        return in.readCharSequence(length, StandardCharsets.UTF_8).toString();
    }
}
