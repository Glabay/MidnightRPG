package dev.midnightcoder.cache.regions;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;

/**
 * One of a region's maps as the colours of its pixels, one pixel to a tile.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class MapLayer {
    /** An object map's pixel with nothing on it. */
    public static final int EMPTY = 0x00000000;

    private final int width;
    private final int height;
    private final int[] pixels;

    private MapLayer(int width, int height, int[] pixels) {
        this.width = width;
        this.height = height;
        this.pixels = pixels;
    }

    /** @return a map of one colour all over */
    public static MapLayer filled(int width, int height, int argb) {
        var pixels = new int[width * height];
        Arrays.fill(pixels, argb);
        return new MapLayer(width, height, pixels);
    }

    public static MapLayer read(byte[] png) throws IOException {
        var image = png == null || png.length == 0 ? null : ImageIO.read(new ByteArrayInputStream(png));
        if (image == null) {
            throw new IOException("The map isn't a picture");
        }
        var pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        return new MapLayer(image.getWidth(), image.getHeight(), pixels);
    }

    public byte[] png() throws IOException {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, width, height, pixels, 0, width);
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public boolean contains(Cell cell) {
        return cell.x() >= 0 && cell.y() >= 0 && cell.x() < width && cell.y() < height;
    }

    public int get(Cell cell) {
        return pixels[cell.y() * width + cell.x()];
    }

    public void set(Cell cell, int argb) {
        pixels[cell.y() * width + cell.x()] = argb;
    }
}
