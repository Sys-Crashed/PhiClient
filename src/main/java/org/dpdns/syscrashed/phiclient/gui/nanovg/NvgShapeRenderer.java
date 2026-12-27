package org.dpdns.syscrashed.phiclient.gui.nanovg;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Font;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.FontManager;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.utils.RasterImages;
import org.lwjgl.BufferUtils;
import org.lwjgl.nanovg.NSVGImage;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoSVG;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.nanovg.NanoVGGL2;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.system.MemoryUtil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
/**
 * The shapes, the paths and the images of the NanoVG layer
 * (package {@code org.dpdns.syscrashed.phiclient.gui.nanovg}).
 *
 * <p>Everything that fills or strokes a path lives here, plus the image cache of the textures and
 * of the SVG resources. The paint objects are reused, so drawing does not allocate native memory
 * per frame.</p>
 */
public final class NvgShapeRenderer implements NvgScope.State {

    /** The lifecycle of the NanoVG context (it owns the handle). */
    private final NvgContextLifecycle lifecycle;

    /**
     * The flag that lets NanoVG generate mipmaps for an uploaded image
     * ({@code NVG_IMAGE_GENERATE_MIPMAPS}).
     */
    private static final int IMAGE_FLAGS_MIPMAPS = 1;

    /** The reusable color objects. */
    private final NvgColors colors;

    /** The state operations (the shape renderer draws inside the sheared system). */
    private final NvgStateScope state;

    /** Reused gradient paint (kept alive and never freed; see {@link #drawGradientRoundedRect}). */
    private NVGPaint scratchPaint;

    /** Reused paint for image patterns (kept alive and never freed, see {@link #drawImageRegion}). */
    private NVGPaint scratchImagePaint;

    /** Bound on wrappers created around live OpenGL textures (for example player skins). */
    private static final int IMAGE_CACHE_LIMIT = 64;

    /**
     * Bounded LRU of NanoVG images created from OpenGL textures, keyed by texture id and dimensions.
     */
    private final java.util.Map<String, Integer> imageCache =
            new java.util.LinkedHashMap<String, Integer>(32, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(java.util.Map.Entry<String, Integer> eldest) {
                    if (size() > IMAGE_CACHE_LIMIT) {
                        NvgShapeRenderer.this.deleteImage(eldest.getValue().intValue());
                        return true;
                    }
                    return false;
                }
            };

    /** Bounded LRU of NanoVG images rasterized from SVG resources at the current density. */
    private static final int SVG_CACHE_LIMIT = 512;
    private final java.util.Map<String, Integer> svgCache =
            new java.util.LinkedHashMap<String, Integer>(128, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(java.util.Map.Entry<String, Integer> eldest) {
                    if (size() > SVG_CACHE_LIMIT) {
                        NvgShapeRenderer.this.deleteImage(eldest.getValue().intValue());
                        return true;
                    }
                    return false;
                }
            };

    /** The NanoVG images that were decoded from bitmap resources of the class path. */
    private final java.util.Map<String, Integer> rasterCache = new java.util.HashMap<String, Integer>();

    /**
     * The images that were decoded from image files on disk, keyed by
     * {@code <absolute path>|<max edge>}. The version stamp of an entry is verified against the
     * disk at most once per {@link #FILE_CHECK_INTERVAL_NS}: a hot draw loop that shows the same
     * backdrop must not stat the file (three disk calls) in every frame.
     */
    private final java.util.Map<String, FileImage> fileImages =
            new java.util.HashMap<String, FileImage>();

    /**
     * How long a decoded file image is trusted before its version stamp is verified again, in
     * nanoseconds. A replaced or deleted file is picked up within this window.
     */
    private static final long FILE_CHECK_INTERVAL_NS = 500000000L;

    /**
     * A texture that was decoded from a file, together with the disk version it came from.
     */
    private static final class FileImage {

        /** The NanoVG image handle. */
        private final int image;

        /** The pixel size of the decoded texture ({@code {width, height}}). */
        private final int[] size;

        /** The version stamp ({@code lastModified|length}) the texture was decoded from. */
        private final String stamp;

        /** The {@link System#nanoTime()} of the last verification against the disk. */
        private long verifiedAt;

        /** Set when the file was reported as changed, so the next lookup has to verify it. */
        private boolean stale;

        /**
         * @param image      the NanoVG image handle.
         * @param size       the pixel size of the decoded texture.
         * @param stamp      the version stamp the texture was decoded from.
         * @param verifiedAt the {@link System#nanoTime()} of the verification.
         */
        private FileImage(int image, int[] size, String stamp, long verifiedAt) {
            this.image = image;
            this.size = size;
            this.stamp = stamp;
            this.verifiedAt = verifiedAt;
        }

        /**
         * @return true while the entry may be reused without touching the disk again.
         */
        private boolean isFresh() {
            return !this.stale && System.nanoTime() - this.verifiedAt < FILE_CHECK_INTERVAL_NS;
        }
    }

    /**
     * @param lifecycle the lifecycle of the NanoVG context.
     * @param colors    the reusable color objects.
     * @param state     the state operations.
     */
    public NvgShapeRenderer(NvgContextLifecycle lifecycle, NvgColors colors, NvgStateScope state) {
        this.lifecycle = lifecycle;
        this.colors = colors;
        this.state = state;
    }

    @Override
    public void save() {
        this.state.save();
    }

    @Override
    public void restore() {
        this.state.restore();
    }

    @Override
    public void translate(float x, float y) {
        this.state.translate(x, y);
    }

    @Override
    public void skewX(float degrees) {
        this.state.skewX(degrees);
    }

    /**
     * Releases the cached images. They have to be deleted before the context is destroyed.
     */
    public void dispose() {
        for (Integer image : this.imageCache.values()) {
            this.deleteImage(image);
        }
        this.imageCache.clear();

        for (Integer image : this.svgCache.values()) {
            this.deleteImage(image);
        }
        this.svgCache.clear();

        for (Integer image : this.rasterCache.values()) {
            this.deleteImage(image);
        }
        this.rasterCache.clear();

        for (FileImage image : this.fileImages.values()) {
            this.deleteImage(image.image);
        }
        this.fileImages.clear();
    }

    // ------------------------------------------------------------------ drawing


    /** Draws a filled axis-aligned rectangle. */
    public void drawRect(float x, float y, float width, float height, int argb) {
        NanoVG.nvgBeginPath(this.lifecycle.getContext());
        NanoVG.nvgRect(this.lifecycle.getContext(), x, y, width, height);
        NanoVG.nvgFillColor(this.lifecycle.getContext(), this.colors.color(argb));
        NanoVG.nvgFill(this.lifecycle.getContext());
    }

    /** Draws a filled rounded rectangle. */
    public void drawRoundedRect(float x, float y, float width, float height, float radius, int argb) {
        NanoVG.nvgBeginPath(this.lifecycle.getContext());
        NanoVG.nvgRoundedRect(this.lifecycle.getContext(), x, y, width, height, radius);
        NanoVG.nvgFillColor(this.lifecycle.getContext(), this.colors.color(argb));
        NanoVG.nvgFill(this.lifecycle.getContext());
    }

    /** Draws the outline of a rounded rectangle. */
    public void drawRoundedRectOutline(float x, float y, float width, float height, float radius, float lineWidth, int argb) {
        NanoVG.nvgBeginPath(this.lifecycle.getContext());
        NanoVG.nvgRoundedRect(this.lifecycle.getContext(), x, y, width, height, radius);
        NanoVG.nvgStrokeWidth(this.lifecycle.getContext(), lineWidth);
        NanoVG.nvgStrokeColor(this.lifecycle.getContext(), this.colors.color(argb));
        NanoVG.nvgStroke(this.lifecycle.getContext());
    }

    /** Draws a filled rounded rectangle with an individual radius for every corner. */
    public void drawRoundedRectVarying(float x, float y, float width, float height, float topLeft, float topRight, float bottomRight, float bottomLeft, int argb) {
        NanoVG.nvgBeginPath(this.lifecycle.getContext());
        NanoVG.nvgRoundedRectVarying(this.lifecycle.getContext(), x, y, width, height, topLeft, topRight, bottomRight, bottomLeft);
        NanoVG.nvgFillColor(this.lifecycle.getContext(), this.colors.color(argb));
        NanoVG.nvgFill(this.lifecycle.getContext());
    }

    /**
     * Draws a vertically-linear-gradient rounded rectangle (accent blocks / sidebar highlights).
     *
     * <p>Note: a <b>long-lived</b> {@link NVGPaint} is reused here and {@code free()} is <b>never</b> called.
     * After {@code NVGPaint.create()} it is never freed. Reason: in LWJGL 3's Struct system the native
     * memory and its mirror direct buffer share a lifetime, so a manual {@code free()} would release the
     * memory twice -&gt; Windows heap corruption ({@code 0xC0000374 / STATUS_HEAP_CORRUPTION}),
     * i.e. "the GUI crashes the game on open".</p>
     */
    public void drawGradientRoundedRect(float x, float y, float width, float height, float radius, int from, int to) {
        if (this.scratchPaint == null) {
            this.scratchPaint = NVGPaint.create();
        }

        NanoVG.nvgBeginPath(this.lifecycle.getContext());
        NanoVG.nvgRoundedRect(this.lifecycle.getContext(), x, y, width, height, radius);

        NanoVG.nvgLinearGradient(this.lifecycle.getContext(), x, y, x, y + height, this.colors.color(from), this.colors.colorAlt(to), this.scratchPaint);
        NanoVG.nvgFillPaint(this.lifecycle.getContext(), this.scratchPaint);
        NanoVG.nvgFill(this.lifecycle.getContext());
    }

    // ------------------------------------------------------------------ paths

    /** Begins a new (empty) path. */
    public void beginPath() {
        NanoVG.nvgBeginPath(this.lifecycle.getContext());
    }

    /** Appends a move-to command to the current path. */
    public void moveTo(float x, float y) {
        NanoVG.nvgMoveTo(this.lifecycle.getContext(), x, y);
    }

    /** Appends a line-to command to the current path. */
    public void lineTo(float x, float y) {
        NanoVG.nvgLineTo(this.lifecycle.getContext(), x, y);
    }

    /** Closes the current path. */
    public void closePath() {
        NanoVG.nvgClosePath(this.lifecycle.getContext());
    }

    /**
     * Appends a rounded rectangle to the current path. The rectangle is <b>not</b> filled - use it
     * together with {@link #fillPath(int)} or {@link #fillPathRadialGradient(float, float, float, int, int)}
     * to draw it.
     *
     * @param x      the left x of the rectangle.
     * @param y      the top y of the rectangle.
     * @param width  the width of the rectangle.
     * @param height the height of the rectangle.
     * @param radius the corner radius of the rectangle.
     */
    public void addRoundedRect(float x, float y, float width, float height, float radius) {
        NanoVG.nvgRoundedRect(this.lifecycle.getContext(), x, y, width, height, radius);
    }

    /**
     * Appends a rounded rectangle with an individual radius for every corner to the current path.
     * The rectangle is <b>not</b> filled - use it together with {@link #fillPath(int)} or
     * {@link #fillPathGradient(int, int, float, float, float, float)} to draw it.
     *
     * @param x           the left x of the rectangle.
     * @param y           the top y of the rectangle.
     * @param width       the width of the rectangle.
     * @param height      the height of the rectangle.
     * @param topLeft     the radius of the top left corner.
     * @param topRight    the radius of the top right corner.
     * @param bottomRight the radius of the bottom right corner.
     * @param bottomLeft  the radius of the bottom left corner.
     */
    public void addRoundedRectVarying(float x, float y, float width, float height,
                                      float topLeft, float topRight, float bottomRight, float bottomLeft) {
        NanoVG.nvgRoundedRectVarying(this.lifecycle.getContext(), x, y, width, height,
                topLeft, topRight, bottomRight, bottomLeft);
    }

    /** Appends an arc (circle segment) to the current path. */
    public void arc(float centerX, float centerY, float radius, float startAngle, float endAngle, int direction) {
        NanoVG.nvgArc(this.lifecycle.getContext(), centerX, centerY, radius, startAngle, endAngle, direction);
    }

    /** Fills the current path with a solid color. */
    public void fillPath(int argb) {
        NanoVG.nvgFillColor(this.lifecycle.getContext(), this.colors.color(argb));
        NanoVG.nvgFill(this.lifecycle.getContext());
    }

    /**
     * Fills the current path with a radial gradient. The gradient is centered on the given point: the
     * inner color is at its center, the outer color at the given radius. It is used for the hover
     * highlight, which spreads from the position of the pointer.
     *
     * @param centerX the horizontal center of the gradient.
     * @param centerY the vertical center of the gradient.
     * @param radius  the radius of the gradient.
     * @param inner   the color at the center of the gradient.
     * @param outer   the color at the radius of the gradient.
     */
    public void fillPathRadialGradient(float centerX, float centerY, float radius, int inner, int outer) {
        if (this.scratchPaint == null) {
            this.scratchPaint = NVGPaint.create();
        }

        // The trimmed NanoVG build expects the inner and the outer radius of the gradient.
        NanoVG.nvgRadialGradient(this.lifecycle.getContext(), centerX, centerY, radius, radius,
                this.colors.color(inner), this.colors.colorAlt(outer), this.scratchPaint);
        NanoVG.nvgFillPaint(this.lifecycle.getContext(), this.scratchPaint);
        NanoVG.nvgFill(this.lifecycle.getContext());
    }

    /** Fills the current path with a linear gradient (the paint is reused and never freed). */
    public void fillPathGradient(int from, int to, float x1, float y1, float x2, float y2) {
        if (this.scratchPaint == null) {
            this.scratchPaint = NVGPaint.create();
        }

        NanoVG.nvgLinearGradient(this.lifecycle.getContext(), x1, y1, x2, y2, this.colors.color(from), this.colors.colorAlt(to), this.scratchPaint);
        NanoVG.nvgFillPaint(this.lifecycle.getContext(), this.scratchPaint);
        NanoVG.nvgFill(this.lifecycle.getContext());
    }

    /** Strokes the current path with the given line width. */
    public void strokePath(int argb, float lineWidth) {
        NanoVG.nvgStrokeWidth(this.lifecycle.getContext(), lineWidth);
        NanoVG.nvgStrokeColor(this.lifecycle.getContext(), this.colors.color(argb));
        NanoVG.nvgStroke(this.lifecycle.getContext());
    }

    /** Draws a filled circle. */
    public void drawCircle(float centerX, float centerY, float radius, int argb) {
        beginPath();
        arc(centerX, centerY, radius, 0.0F, (float) (Math.PI * 2.0D), NanoVG.NVG_CW);
        fillPath(argb);
    }

    /** Draws a straight line. */
    public void drawLine(float x1, float y1, float x2, float y2, int argb, float lineWidth) {
        beginPath();
        moveTo(x1, y1);
        lineTo(x2, y2);
        strokePath(argb, lineWidth);
    }

    // ------------------------------------------------------------------ shapes

    /**
     * Draws the global shape of the interface: a parallelogram whose adjacent angles are 75 / 105
     * degrees and whose top edge is shifted to the right by {@code height / tan(75 degrees)}.
     *
     * <p>The shape is built by shearing a rounded rectangle, so the corners are rounded as well. The
     * radius is measured in the un-sheared coordinate system of the shape.</p>
     *
     * @param x      the left x of the bounding box.
     * @param y      the top y of the bounding box.
     * @param width  the width of the bounding box.
     * @param height the height of the bounding box.
     * @param radius the corner radius of the shape.
     * @param argb   the fill color.
     */
    public void drawSkewRect(float x, float y, float width, float height, float radius, int argb) {
        NvgScope.pushShape(this, x, y, height);
        drawRoundedRect(0.0F, 0.0F, width, height, radius, argb);
        NvgScope.pop(this);
    }

    /**
     * Draws the global shape of the interface filled with a vertical linear gradient.
     *
     * @param x      the left x of the bounding box.
     * @param y      the top y of the bounding box.
     * @param width  the width of the bounding box.
     * @param height the height of the bounding box.
     * @param radius the corner radius of the shape.
     * @param from   the color at the top.
     * @param to     the color at the bottom.
     */
    public void drawSkewRectGradient(float x, float y, float width, float height, float radius, int from, int to) {
        NvgScope.pushShape(this, x, y, height);
        beginPath();
        NanoVG.nvgRoundedRect(this.lifecycle.getContext(), 0.0F, 0.0F, width, height, radius);
        fillPathGradient(from, to, 0.0F, 0.0F, 0.0F, height);
        NvgScope.pop(this);
    }

    /**
     * Draws the global shape of the interface filled with a diagonal linear gradient.
     *
     * <p>The gradient runs from the upper left corner to the lower right corner of the shape. It is
     * built in the sheared coordinate system of the shape, so the two ends of the gradient follow the
     * slant of the interface instead of the axes of the screen.</p>
     *
     * @param x      the left x of the bounding box.
     * @param y      the top y of the bounding box.
     * @param width  the width of the bounding box.
     * @param height the height of the bounding box.
     * @param radius the corner radius of the shape.
     * @param from   the color at the upper left corner.
     * @param to     the color at the lower right corner.
     */
    public void drawSkewRectGradientDiagonal(float x, float y, float width, float height, float radius,
                                             int from, int to) {
        NvgScope.pushShape(this, x, y, height);
        beginPath();
        NanoVG.nvgRoundedRect(this.lifecycle.getContext(), 0.0F, 0.0F, width, height, radius);
        fillPathGradient(from, to, 0.0F, 0.0F, width, height);
        NvgScope.pop(this);
    }

    // ------------------------------------------------------------------ images

    /**
     * Creates a NanoVG image that wraps an existing OpenGL texture - this is how the skin of the
     * player is displayed (the texture of the skin is never copied, it is only referenced).
     *
     * @param glTexture the OpenGL texture id.
     * @param width     the width of the texture.
     * @param height    the height of the texture (a negative value flips the image vertically, because
     *                  OpenGL stores the textures bottom up).
     * @return the NanoVG image handle (0 on failure).
     */
    public int createImageFromHandle(int glTexture, int width, int height) {
        if (glTexture == 0) {
            return 0;
        }

        return NanoVGGL2.nvglCreateImageFromHandle(this.lifecycle.getContext(), glTexture, width, height, 0);
    }

    /**
     * Returns the NanoVG image of an OpenGL texture and creates it on the first request. The bounded
     * cache is keyed by texture id and dimensions, so a reused texture id or flipped draw cannot
     * inherit the wrong wrapper.
     *
     * @param glTexture the OpenGL texture id.
     * @param width     the width of the texture.
     * @param height    the height of the texture (negative values flip the image).
     * @return the NanoVG image handle (0 on failure).
     */
    public int getImageFromHandle(int glTexture, int width, int height) {
        if (glTexture == 0) {
            return 0;
        }

        String key = glTexture + "|" + width + "|" + height;
        Integer cached = this.imageCache.get(key);
        if (cached != null) {
            return cached;
        }

        int image = createImageFromHandle(glTexture, width, height);
        if (image != 0) {
            this.imageCache.put(key, image);
        }

        return image;
    }

    /**
     * Deletes a NanoVG image that was created by {@link #createImageFromHandle(int, int, int)}.
     *
     * @param image the image handle.
     */
    public void deleteImage(int image) {
        if (image != 0) {
            NanoVG.nvgDeleteImage(this.lifecycle.getContext(), image);
        }
    }

    /**
     * Draws an image into a rectangle.
     *
     * @param image  the NanoVG image handle.
     * @param x      the left x of the target rectangle.
     * @param y      the top y of the target rectangle.
     * @param width  the width of the target rectangle.
     * @param height the height of the target rectangle.
     * @param alpha  the alpha of the image.
     */
    public void drawImage(int image, float x, float y, float width, float height, float alpha) {
        if (image == 0 || width <= 0.0F || height <= 0.0F) {
            return;
        }

        if (this.scratchImagePaint == null) {
            this.scratchImagePaint = NVGPaint.create();
        }

        NanoVG.nvgBeginPath(this.lifecycle.getContext());
        NanoVG.nvgRect(this.lifecycle.getContext(), x, y, width, height);
        NanoVG.nvgImagePattern(this.lifecycle.getContext(), x, y, width, height, 0, image, alpha, this.scratchImagePaint);
        NanoVG.nvgFillPaint(this.lifecycle.getContext(), this.scratchImagePaint);
        NanoVG.nvgFill(this.lifecycle.getContext());
    }

    /**
     * Rasterizes an SVG resource of the class path into a NanoVG image and returns its handle.
     * The input size is expressed in logical GUI coordinates; the texture is rasterized at the
     * current physical-pixel density so its texels map one-to-one to the final screen pixels.
     * The shapes of the SVG are painted with the given color.
     *
     * @param resourcePath the absolute path of the resource (for example {@code /assets/x/y.svg}).
     * @param size         the logical GUI edge length the SVG is drawn with.
     * @param tint         the ARGB color the shapes of the SVG are painted with.
     * @return the NanoVG image handle (0 on failure).
     */
    public int getSvgImage(String resourcePath, float size, int tint) {
        // Theme and hover colors are interpolated every frame. Quantize both the baked RGB and the
        // physical texture edge so a continuous animation uses a bounded number of textures;
        // opacity is still applied at draw time.
        float contentScale = this.lifecycle.getContentScale();
        int densityEpoch = this.lifecycle.getDensityEpoch();
        int textureEdge = svgRasterEdge(size, contentScale);
        int rgb = quantizeSvgTint(tint);
        String key = svgCacheKey(resourcePath, textureEdge, densityEpoch, rgb);

        Integer cached = this.svgCache.get(key);
        if (cached != null) {
            return cached;
        }

        String svg = readResource(resourcePath);
        if (svg == null) {
            return 0;
        }

        NSVGImage parsed = NanoSVG.nsvgParse(svg, "px", 96.0F);
        if (parsed == null) {
            return 0;
        }

        float scale = textureEdge / Math.max(1.0F, Math.max(parsed.width(), parsed.height()));
        int width = Math.max(1, Math.round(parsed.width() * scale));
        int height = Math.max(1, Math.round(parsed.height() * scale));

        ByteBuffer pixels = MemoryUtil.memAlloc(width * height * 4);
        int image = 0;
        long rasterizer = 0L;

        try {
            rasterizer = NanoSVG.nsvgCreateRasterizer();
            if (rasterizer == 0L) {
                throw new IllegalStateException("NanoSVG rasterizer could not be created");
            }
            NanoSVG.nsvgRasterize(rasterizer, parsed, 0.0F, 0.0F, scale, pixels, width, height, width * 4);

            tint(pixels, width, height, rgb);

            image = NanoVG.nvgCreateImageRGBA(this.lifecycle.getContext(), width, height, 0, pixels);
        } catch (Throwable t) {
            PhiLogger.error("Failed to rasterize the SVG " + resourcePath, t);
            image = 0;
        } finally {
            if (rasterizer != 0L) {
                NanoSVG.nsvgDeleteRasterizer(rasterizer);
            }
            MemoryUtil.memFree(pixels);
            NanoSVG.nsvgDelete(parsed);
        }

        if (image != 0) {
            this.svgCache.put(key, image);
        }

        return image;
    }

    /**
     * Converts a logical GUI edge to the physical texture edge used for rasterization.
     *
     * @param logicalSize  the logical GUI edge length.
     * @param contentScale physical pixels per logical GUI coordinate.
     * @return the positive texture edge in physical pixels.
     */
    static int svgRasterEdge(float logicalSize, float contentScale) {
        if (Float.isNaN(logicalSize) || Float.isInfinite(logicalSize) || logicalSize <= 0.0F
                || Float.isNaN(contentScale) || Float.isInfinite(contentScale)
                || contentScale <= 0.0F) {
            return 1;
        }
        return Math.max(1, Math.round(logicalSize * contentScale));
    }

    /**
     * Builds an SVG cache key that includes the final texture edge and density epoch.
     *
     * @param resourcePath the SVG resource path.
     * @param textureEdge  final raster texture edge in physical pixels.
     * @param densityEpoch physical-pixel mapping epoch.
     * @param rgb          quantized RGB tint.
     * @return the cache key.
     */
    static String svgCacheKey(String resourcePath, int textureEdge, int densityEpoch, int rgb) {
        return resourcePath + "-" + textureEdge + "-" + densityEpoch + "-" + rgb;
    }

    /**
     * Quantizes the RGB channels of an interpolated icon color to a five-bit cache key. Alpha is not
     * baked into the texture and is applied by the image pattern when the icon is drawn.
     */
    private static int quantizeSvgTint(int tint) {
        int red = quantizeChannel((tint >> 16) & 0xFF);
        int green = quantizeChannel((tint >> 8) & 0xFF);
        int blue = quantizeChannel(tint & 0xFF);
        return 0xFF000000 | (red << 16) | (green << 8) | blue;
    }

    private static int quantizeChannel(int value) {
        return Math.min(255, ((value + 4) >>> 3) << 3);
    }

    /**
     * Decodes a bitmap of the class path into a NanoVG image and returns its handle. The image is
     * cached until the NanoVG context is destroyed.
     *
     * <p>The bitmap is read from the class path instead of the resource manager of Minecraft, because
     * the 1.8.9 resource manager only knows the {@code minecraft} domain. The texture is uploaded with
     * mipmaps, so the image stays sharp when it is scaled down.</p>
     *
     * @param resourcePath the absolute path of the resource (for example {@code /assets/x/y.png}).
     * @return the NanoVG image handle (0 on failure).
     */
    public int getRasterImage(String resourcePath) {
        Integer cached = this.rasterCache.get(resourcePath);
        if (cached != null) {
            return cached;
        }

        RasterImages.Raster raster = RasterImages.loadPng(resourcePath, NvgShapeRenderer.class);
        if (raster == null) {
            return 0;
        }

        int image = 0;

        try {
            image = NanoVG.nvgCreateImageRGBA(this.lifecycle.getContext(), raster.width, raster.height,
                    IMAGE_FLAGS_MIPMAPS, raster.pixels);
        } catch (Throwable t) {
            PhiLogger.error("Failed to upload the image " + resourcePath, t);
            image = 0;
        } finally {
            MemoryUtil.memFree(raster.pixels);
        }

        if (image != 0) {
            this.rasterCache.put(resourcePath, image);
        }

        return image;
    }

    /**
     * Decodes an image file of the disk into a NanoVG image and returns its handle. The image is
     * cached until the NanoVG context is destroyed, keyed by path and maximum edge. The version
     * stamp of the file is verified only once per {@link #FILE_CHECK_INTERVAL_NS}, so a file that
     * changes on disk re-uploads a new texture (and the old one is released) without a disk stat in
     * every frame.
     *
     * @param file the image file (PNG, JPEG, BMP or GIF).
     * @return the NanoVG image handle (0 on failure).
     */
    public int getFileImage(File file) {
        return getFileImage(file, RasterImages.DEFAULT_MAX_EDGE);
    }

    /**
     * Like {@link #getFileImage(File)} but decodes the file down to {@code maxEdge} pixels, which is
     * what thumbnails need: a 160x90 thumbnail would otherwise upload a full 2048-pixel texture (and
     * generate its mipmaps) for every entry the picker touches - the main reason the panel opened and
     * scrolled in visible hitches.
     *
     * @param file    the image file (PNG, JPEG, BMP or GIF).
     * @param maxEdge the largest allowed edge of the decoded texture.
     * @return the NanoVG image handle (0 on failure).
     */
    public int getFileImage(File file, int maxEdge) {
        if (file == null) {
            return 0;
        }

        int edge = Math.max(16, maxEdge);
        String key = fileImageKey(file, edge);
        FileImage cached = this.fileImages.get(key);

        if (cached != null && cached.isFresh()) {
            return cached.image;
        }

        if (!file.isFile()) {
            // The file disappeared: release its texture so the owner falls back instead of drawing
            // an image that no longer exists, and the video memory is not held by a ghost file.
            releaseEntry(key, cached);
            return 0;
        }

        String stamp = fileStamp(file);

        if (cached != null && cached.stamp.equals(stamp)) {
            cached.verifiedAt = System.nanoTime();
            cached.stale = false;
            return cached.image;
        }

        RasterImages.Raster raster = RasterImages.loadPng(file, edge);

        if (raster == null) {
            // A replaced file that cannot be decoded must not keep showing the old version.
            releaseEntry(key, cached);
            return 0;
        }

        int image = 0;

        try {
            image = NanoVG.nvgCreateImageRGBA(this.lifecycle.getContext(), raster.width, raster.height,
                    IMAGE_FLAGS_MIPMAPS, raster.pixels);
        } catch (Throwable t) {
            PhiLogger.error("Failed to upload the image " + file.getAbsolutePath(), t);
            image = 0;
        } finally {
            MemoryUtil.memFree(raster.pixels);
        }

        if (image != 0) {
            // The upload also replaces the texture of this edge, so its old handle is released and
            // the other edges of the same path drop their outdated version (see evictOtherVersions).
            releaseEntry(key, cached);
            evictOtherVersions(file.getAbsolutePath(), key, stamp);
            this.fileImages.put(key, new FileImage(image,
                    new int[] { raster.width, raster.height }, stamp, System.nanoTime()));
        }

        return image;
    }

    /**
     * Returns the pixel size of an image file that was already uploaded. The size is read from the
     * upload cache, so the file is not decoded and not stat-ed again.
     *
     * @param file the image file.
     * @return the size as {@code {width, height}}, or {@code null} when the file was not uploaded yet.
     */
    public int[] getFileImageSize(File file) {
        return getFileImageSize(file, RasterImages.DEFAULT_MAX_EDGE);
    }

    /**
     * Returns the pixel size of an image file that was already uploaded at the given maximum edge.
     *
     * @param file    the image file.
     * @param maxEdge the maximum edge the file was uploaded with.
     * @return the size as {@code {width, height}}, or {@code null} when it was not uploaded yet.
     */
    public int[] getFileImageSize(File file, int maxEdge) {
        if (file == null) {
            return null;
        }

        FileImage cached = this.fileImages.get(fileImageKey(file, Math.max(16, maxEdge)));
        return cached == null ? null : cached.size;
    }

    /**
     * Forgets the verified stamp of every texture of a file so the next lookup re-reads the disk
     * version and re-uploads the file when it was replaced. The textures themselves are kept: the
     * owner may still be drawing them in the frame the change was noticed.
     *
     * @param file the file that changed on disk.
     */
    public void invalidateFileImages(File file) {
        if (file == null) {
            return;
        }

        String prefix = file.getAbsolutePath() + "|";

        for (java.util.Map.Entry<String, FileImage> entry : this.fileImages.entrySet()) {
            if (entry.getKey().startsWith(prefix)) {
                entry.getValue().stale = true;
            }
        }
    }

    /**
     * @return the cache key of an image file at a given maximum edge.
     */
    private static String fileImageKey(File file, int maxEdge) {
        return file.getAbsolutePath() + "|" + maxEdge;
    }

    /**
     * @return the version stamp of a file ({@code lastModified|length}).
     */
    private static String fileStamp(File file) {
        return file.lastModified() + "|" + file.length();
    }

    /**
     * Releases the texture of one cache entry (the entry itself is removed by the caller when it is
     * still stored in the map).
     *
     * @param key   the key the entry is stored under.
     * @param entry the entry, or {@code null} when there is none.
     */
    private void releaseEntry(String key, FileImage entry) {
        if (entry == null) {
            return;
        }

        this.deleteImage(entry.image);
        this.fileImages.remove(key);
    }

    /**
     * Releases the cached textures of a given absolute path that belong to an older version of the
     * file. Textures of the same version are kept: the same image is uploaded at several maximum
     * edges (the backdrop at full size, every thumbnail at a small one) and they must not evict each
     * other, otherwise the handle one of the two holds would point at a released texture.
     *
     * @param absolutePath the absolute path whose outdated textures are released.
     * @param keepKey      the key that was just uploaded and must stay cached.
     * @param stamp        the version stamp of the file that was just uploaded.
     */
    private void evictOtherVersions(String absolutePath, String keepKey, String stamp) {
        String prefix = absolutePath + "|";
        java.util.Iterator<java.util.Map.Entry<String, FileImage>> iterator = this.fileImages.entrySet().iterator();

        while (iterator.hasNext()) {
            java.util.Map.Entry<String, FileImage> entry = iterator.next();
            String key = entry.getKey();

            if (key.equals(keepKey) || !key.startsWith(prefix)) {
                continue;
            }

            if (!entry.getValue().stamp.equals(stamp)) {
                this.deleteImage(entry.getValue().image);
                iterator.remove();
            }
        }
    }

    /**
     * Releases every cached texture of a file, whatever its version and maximum edge. It is called
     * when the user deletes an image from the gallery, so neither the video memory nor a dangling
     * handle survives the deletion.
     *
     * @param file the deleted file.
     */
    public void releaseFileImages(File file) {
        if (file == null) {
            return;
        }

        String prefix = file.getAbsolutePath() + "|";
        java.util.Iterator<java.util.Map.Entry<String, FileImage>> iterator = this.fileImages.entrySet().iterator();

        while (iterator.hasNext()) {
            java.util.Map.Entry<String, FileImage> entry = iterator.next();

            if (entry.getKey().startsWith(prefix)) {
                this.deleteImage(entry.getValue().image);
                iterator.remove();
            }
        }
    }

    /**
     * Reads a text resource of the class path.
     *
     * @param resourcePath the absolute path of the resource.
     * @return the content of the resource (null when it does not exist).
     */
    private String readResource(String resourcePath) {
        InputStream stream = PhiClient.class.getResourceAsStream(resourcePath);
        if (stream == null) {
            PhiLogger.error("Missing resource: " + resourcePath);
            return null;
        }

        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;

            while ((read = stream.read(buffer)) > 0) {
                output.write(buffer, 0, read);
            }

            return new String(output.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            PhiLogger.error("Failed to read the resource " + resourcePath, t);
            return null;
        } finally {
            try {
                stream.close();
            } catch (IOException ignored) {
                // Nothing to do here.
            }
        }
    }

    /**
     * Paints every visible pixel of an image with a single color.
     *
     * @param pixels the RGBA pixels of the image.
     * @param width  the width of the image.
     * @param height the height of the image.
     * @param color  the ARGB color.
     */
    private static void tint(ByteBuffer pixels, int width, int height, int color) {
        int red = (color >> 16) & 0xFF;
        int green = (color >> 8) & 0xFF;
        int blue = color & 0xFF;

        for (int i = 0; i < width * height; i++) {
            int index = i * 4;
            int alpha = pixels.get(index + 3) & 0xFF;

            if (alpha == 0) {
                continue;
            }

            pixels.put(index, (byte) red);
            pixels.put(index + 1, (byte) green);
            pixels.put(index + 2, (byte) blue);
        }
    }

    /**
     * Draws a region of an image into a rounded rectangle. The region is given in texture pixels, so
     * a single texture can be used to show several parts of it (for example the face of a skin).
     *
     * @param image         the NanoVG image handle.
     * @param x            the left x of the target rectangle.
     * @param y            the top y of the target rectangle.
     * @param width        the width of the target rectangle.
     * @param height       the height of the target rectangle.
     * @param radius       the corner radius of the target rectangle.
     * @param regionX      the left x of the region inside the texture.
     * @param regionY      the top y of the region inside the texture.
     * @param regionWidth  the width of the region inside the texture.
     * @param regionHeight the height of the region inside the texture.
     * @param textureWidth the width of the whole texture.
     * @param textureHeight the height of the whole texture.
     * @param alpha        the alpha of the image.
     */
    public void drawImageRegion(int image, float x, float y, float width, float height, float radius,
                                float regionX, float regionY, float regionWidth, float regionHeight,
                                float textureWidth, float textureHeight, float alpha) {
        if (image == 0 || width <= 0.0F || height <= 0.0F || regionWidth <= 0.0F || regionHeight <= 0.0F) {
            return;
        }

        if (this.scratchImagePaint == null) {
            this.scratchImagePaint = NVGPaint.create();
        }

        // The pattern covers the whole texture; the region is placed inside it.
        float scaleX = width / regionWidth;
        float scaleY = height / regionHeight;
        float patternX = x - regionX * scaleX;
        float patternY = y - regionY * scaleY;
        float patternWidth = textureWidth * scaleX;
        float patternHeight = textureHeight * scaleY;

        NanoVG.nvgBeginPath(this.lifecycle.getContext());
        NanoVG.nvgRoundedRect(this.lifecycle.getContext(), x, y, width, height, radius);
        NanoVG.nvgImagePattern(this.lifecycle.getContext(), patternX, patternY, patternWidth, patternHeight, 0, image, alpha,
                this.scratchImagePaint);
        NanoVG.nvgFillPaint(this.lifecycle.getContext(), this.scratchImagePaint);
        NanoVG.nvgFill(this.lifecycle.getContext());
    }
}
