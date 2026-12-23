package org.dpdns.syscrashed.phiclient.utils;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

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

    /**
     * The default maximum edge for an image decoded from disk. A 2048 px edge keeps one 4K source
     * within roughly 16 MB of texture memory; the built-in class-path artwork is not affected.
     */
    public static final int DEFAULT_MAX_EDGE = 2048;

    /**
     * Maximum source pixel count accepted before a disk image is decoded. The 4096 x 4096 bound
     * limits peak decoding memory while still covering common 4K backgrounds.
     */
    public static final long DEFAULT_MAX_SOURCE_PIXELS = 4096L * 4096L;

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
     * Decodes an image file of the disk into raw RGBA pixels, scaling it down first when either
     * edge exceeds {@code maxEdge} (bilinear). Unlike {@link #loadPng(String, Class)}, this reads a
     * plain file so the user can bring their own background into the title screen.
     *
     * @param file    the image file (PNG, JPEG, BMP or GIF).
     * @param maxEdge the maximum edge in pixels; larger images are scaled down proportionally.
     * @return the decoded bitmap, or {@code null} when the file is missing or cannot be decoded.
     */
    public static Raster loadPng(File file, int maxEdge) {
        if (file == null || !file.isFile()) {
            return null;
        }

        ImageInputStream input = null;
        ImageReader reader = null;
        try {
            input = ImageIO.createImageInputStream(file);
            if (input == null) {
                PhiLogger.warn("Unsupported image: " + file.getAbsolutePath());
                return null;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                PhiLogger.warn("Unsupported image: " + file.getAbsolutePath());
                return null;
            }
            reader = readers.next();
            reader.setInput(input, true, true);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if (width <= 0 || height <= 0
                    || (long) width * (long) height > DEFAULT_MAX_SOURCE_PIXELS) {
                PhiLogger.warn("Refusing image with excessive dimensions " + width + "x" + height
                        + ": " + file.getAbsolutePath());
                return null;
            }

            BufferedImage image = reader.read(0);
            if (image == null) {
                PhiLogger.error("Unsupported image: " + file.getAbsolutePath());
                return null;
            }

            return toRgba(scaleDown(image, maxEdge));
        } catch (IOException e) {
            PhiLogger.error("Failed to decode the image " + file.getAbsolutePath(), e);
            return null;
        } catch (Throwable t) {
            PhiLogger.error("Failed to decode the image " + file.getAbsolutePath(), t);
            return null;
        } finally {
            if (reader != null) {
                reader.dispose();
            }
            IoUtils.closeQuietly(input);
        }
    }

    /**
     * Scales an image down proportionally so that its longest edge is at most {@code maxEdge}; the
     * original image is returned unchanged when it already fits. The pixel data is preserved in the
     * RGBA form that {@link #toRgba(BufferedImage)} expects.
     *
     * @param image   the decoded image.
     * @param maxEdge the maximum edge in pixels.
     * @return the (possibly scaled) image.
     */
    private static BufferedImage scaleDown(BufferedImage image, int maxEdge) {
        int width = image.getWidth();
        int height = image.getHeight();
        int longest = Math.max(width, height);

        if (longest <= maxEdge) {
            return image;
        }

        float factor = (float) maxEdge / (float) longest;
        int targetWidth = Math.max(1, Math.round(width * factor));
        int targetHeight = Math.max(1, Math.round(height * factor));

        BufferedImage scaled = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = scaled.createGraphics();

        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(image, 0, 0, targetWidth, targetHeight, null);
        } finally {
            graphics.dispose();
        }

        return scaled;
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
