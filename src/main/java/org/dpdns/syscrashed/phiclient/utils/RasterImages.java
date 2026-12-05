package org.dpdns.syscrashed.phiclient.utils;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;

import javax.imageio.ImageIO;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.lwjgl.system.MemoryUtil;

/**
 * Decodes bitmap resources of the class path into raw RGBA buffers
 * (package {@code org.dpdns.syscrashed.phiclient.utils}).
 *
 * <p>Bitmaps are read from the class path, exactly like the fonts and the SVG icons: Minecraft's
 * {@code ResourceManager} only knows the {@code minecraft} domain, so a texture of our own would never
 * arrive through it (see {@link ResourceUtils}). The decoded pixels are handed to NanoVG as a direct
 * buffer, which uploads them into a texture of its own.</p>
 *
 * <p>The alpha of the pixels is <b>premultiplied</b> - this is the format the rasterizer of NanoSVG
 * produces for the SVG icons, so both kinds of image behave the same way inside NanoVG.</p>
 *
 * <p>Provided members:</p>
 * <ul>
 *   <li>{@link #loadPng(String, Class)} - decodes a PNG of the class path.</li>
 *   <li>{@link Raster} - the decoded edge lengths and pixels.</li>
 * </ul>
 */
public final class RasterImages {

    private RasterImages() {
    }

    /**
     * A decoded bitmap: the edge lengths and the raw RGBA pixels.
     */
    public static final class Raster {

        /** The width of the bitmap in pixels. */
        public final int width;

        /** The height of the bitmap in pixels. */
        public final int height;

        /** The raw RGBA pixels (premultiplied, four bytes per pixel, row by row from the top). */
        public final ByteBuffer pixels;

        Raster(int width, int height, ByteBuffer pixels) {
            this.width = width;
            this.height = height;
            this.pixels = pixels;
        }
    }

    /**
     * Decodes a PNG of the class path into raw RGBA pixels.
     *
     * @param path  the path of the resource, starting with {@code /}
     *              (for example {@code /assets/phiclient/images/logo.png}).
     * @param owner the class used to resolve the resource.
     * @return the decoded bitmap, or {@code null} when the resource is missing or cannot be decoded.
     */
    public static Raster loadPng(String path, Class<?> owner) {
        ByteBuffer data = ResourceUtils.classpathToByteBuffer(path, owner);
        if (data == null) {
            return null;
        }

        byte[] bytes = new byte[data.remaining()];
        data.get(bytes);

        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null) {
                PhiLogger.error("Unsupported image: " + path);
                return null;
            }

            return toRgba(image);
        } catch (IOException e) {
            PhiLogger.error("Failed to decode the image " + path, e);
            return null;
        } catch (Throwable t) {
            PhiLogger.error("Failed to decode the image " + path, t);
            return null;
        }
    }

    /**
     * Converts a decoded image into a direct buffer of premultiplied RGBA pixels.
     *
     * @param image the decoded image.
     * @return the pixels of the image.
     */
    private static Raster toRgba(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();

        ByteBuffer pixels = MemoryUtil.memAlloc(width * height * 4);
        int[] row = new int[width];

        for (int y = 0; y < height; y++) {
            image.getRGB(0, y, width, 1, row, 0, width);

            for (int x = 0; x < width; x++) {
                int argb = row[x];
                int alpha = (argb >>> 24) & 0xFF;
                int red = (argb >> 16) & 0xFF;
                int green = (argb >> 8) & 0xFF;
                int blue = argb & 0xFF;

                pixels.put((byte) ((red * alpha) / 255));
                pixels.put((byte) ((green * alpha) / 255));
                pixels.put((byte) ((blue * alpha) / 255));
                pixels.put((byte) alpha);
            }
        }

        pixels.flip();

        return new Raster(width, height, pixels);
    }
}
