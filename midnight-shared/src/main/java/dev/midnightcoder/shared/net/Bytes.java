package dev.midnightcoder.shared.net;

import dev.midnightcoder.shared.world.TilePoint;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.CorruptedFrameException;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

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

    /** Writes a tile as two unsigned shorts; maps are far smaller than that. */
    public static void writeTile(ByteBuf out, TilePoint tile) {
        if (tile.x() < 0 || tile.y() < 0 || tile.x() > 0xFFFF || tile.y() > 0xFFFF) {
            throw new EncoderException("Tile %s can't be sent".formatted(tile));
        }
        out.writeShort(tile.x());
        out.writeShort(tile.y());
    }

    public static TilePoint readTile(ByteBuf in) {
        return new TilePoint(in.readUnsignedShort(), in.readUnsignedShort());
    }

    public static void writeTiles(ByteBuf out, List<TilePoint> tiles, int maxCount) {
        if (tiles.size() > maxCount) {
            throw new EncoderException("%d tiles is more than %d".formatted(tiles.size(), maxCount));
        }
        out.writeShort(tiles.size());
        tiles.forEach(tile -> writeTile(out, tile));
    }

    public static List<TilePoint> readTiles(ByteBuf in, int maxCount) {
        var count = in.readUnsignedShort();
        if (count > maxCount) {
            throw new DecoderException("%d tiles is more than %d".formatted(count, maxCount));
        }
        var tiles = new ArrayList<TilePoint>(count);
        for (var i = 0; i < count; i++) {
            tiles.add(readTile(in));
        }
        return List.copyOf(tiles);
    }

    /** Writes a list after its size, as an unsigned short, each entry as the writer puts it. */
    public static <T> void writeList(ByteBuf out, List<T> entries, int maxCount, BiConsumer<ByteBuf, T> writer) {
        if (entries.size() > maxCount) {
            throw new EncoderException("%d entries is more than %d".formatted(entries.size(), maxCount));
        }
        out.writeShort(entries.size());
        entries.forEach(entry -> writer.accept(out, entry));
    }

    public static <T> List<T> readList(ByteBuf in, int maxCount, Function<ByteBuf, T> reader) {
        var count = in.readUnsignedShort();
        if (count > maxCount) {
            throw new CorruptedFrameException("%d entries is more than %d".formatted(count, maxCount));
        }
        var entries = new ArrayList<T>(count);
        for (var i = 0; i < count; i++) {
            entries.add(reader.apply(in));
        }
        return List.copyOf(entries);
    }

    /** Writes one of an enum's constants as its position, in a byte. */
    public static void writeEnum(ByteBuf out, Enum<?> constant) {
        out.writeByte(constant.ordinal());
    }

    public static <E extends Enum<E>> E readEnum(ByteBuf in, Class<E> type) {
        var constants = type.getEnumConstants();
        var ordinal = in.readUnsignedByte();
        if (ordinal >= constants.length) {
            throw new CorruptedFrameException("%d isn't a %s".formatted(ordinal, type.getSimpleName()));
        }
        return constants[ordinal];
    }

    public static String readString(ByteBuf in, int maxBytes) {
        var length = in.readUnsignedShort();
        if (length > maxBytes || length > in.readableBytes()) {
            throw new CorruptedFrameException("Text of %d bytes is over the limit of %d".formatted(length, maxBytes));
        }
        return in.readCharSequence(length, StandardCharsets.UTF_8).toString();
    }
}
