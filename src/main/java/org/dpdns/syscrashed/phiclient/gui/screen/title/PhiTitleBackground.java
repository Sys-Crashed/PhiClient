package org.dpdns.syscrashed.phiclient.gui.screen.title;

import java.io.File;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.utils.RasterImages;
import org.lwjgl.input.Mouse;
import org.lwjgl.system.MemoryUtil;

import net.minecraft.client.gui.ScaledResolution;

/**
 * The backdrop of the title screen: a cover-cropped image that follows the pointer with the same
 * parallax math as the SoarClient main menu
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.title}).
 *
 * <p>Stage 1 drew the built-in Phigros artwork; stage 2 makes the source switchable between the
 * built-in resource and a user image file on disk. The source is requested with {@link #setSource}
 * and committed only when the image decodes successfully: on a broken file the previous source stays
 * on screen and the failure is reported once per source. The pixel size of the active source is
 * decoded once (and recomputed on a switch) to compute the cover crop.</p>
 *
 * <p>The parallax is an exact port of Soar's {@code SimpleAnimation} at speed 16: the value moves
 * towards the raw LWJGL mouse coordinate by {@code |diff| * 0.035 * speed} per {@code 50}
 * milliseconds, with the same dead zone and snap threshold, and the drawing offset is
 * {@code value / 90} against an overscan of 21 by 20 pixels. A dark scrim is drawn over the artwork
 * so the white foreground stays readable on any image.</p>
 */
public final class PhiTitleBackground {

    /** The built-in artwork of the title screen. */
    private static final String RESOURCE = "/assets/phiclient/images/title_background.png";

    /** Horizontal overscan of the artwork (Soar draws the image wider than the window). */
    private static final float OVERSCAN_X = 21.0F;

    /** Vertical overscan of the artwork. */
    private static final float OVERSCAN_Y = 20.0F;

    /** Parallax smoothing speed (Soar's {@code setAnimation(..., 16)}). */
    private static final float SPEED = 16.0F;

    /** Divisor that converts the raw pointer coordinate into the drawing offset (Soar uses 90). */
    private static final float PARALLAX_DIVISOR = 90.0F;

    /** Soar's per-50-ms step factor: {@code |diff| * 0.35 * speed / 10}. */
    private static final float STEP_FACTOR = 0.35F / 10.0F;

    /** Soar's snap threshold in pixels. */
    private static final float SNAP = 0.03F;

    /** Scrim drawn over the artwork: rgba(8, 9, 12, 0.30). */
    private static final int SCRIM = 0x4D08090C;

    /** The requested source ({@code null} = the built-in resource). */
    private File sourceFile;

    /** The last successfully drawn source ({@code null} = the built-in resource). */
    private File activeFile;

    /** True once a source has been committed (so a broken request can fall back). */
    private boolean hasActive;

    /** Pixel size of the active source, decoded once and recomputed on a switch. */
    private int[] dimensions;

    /** The identifier of the source already reported as missing (reported once per source). */
    private String warnedSource;

    private float parallaxX;
    private float parallaxY;
    private long lastFrameMs;

    /**
     * Requests a new source; the switch is committed only once the image decodes successfully in
     * {@link #draw}. The parallax values are intentionally kept, so switching does not jump.
     *
     * @param file the image file, or {@code null} for the built-in resource.
     */
    public void setSource(File file) {
        if (sameSource(this.sourceFile, file)) {
            return;
        }

        this.sourceFile = file;
        this.warnedSource = null;
    }

    /**
     * Requests the built-in artwork.
     */
    public void resetSource() {
        setSource(null);
    }

    /**
     * Draws the backdrop and the scrim for the current frame, then advances the parallax towards
     * the raw LWJGL pointer position (Soar feeds {@code Mouse.getX()}/{@code Mouse.getY()} directly).
     *
     * @param nvg        the NanoVG drawing context.
     * @param resolution the current scaled resolution.
     */
    public void draw(NanoVGManager nvg, ScaledResolution resolution) {
        float screenWidth = resolution.getScaledWidth();
        float screenHeight = resolution.getScaledHeight();

        File requested = this.sourceFile;
        int image = loadImage(nvg, requested);

        if (image != 0) {
            boolean changed = !this.hasActive || !sameSource(this.activeFile, requested);

            this.activeFile = requested;
            this.hasActive = true;
            this.warnedSource = null;

            if (changed) {
                this.dimensions = null;
            }

            drawBackdrop(nvg, image, screenWidth, screenHeight);
        } else {
            warnOnce(sourceId(requested));

            if (this.hasActive && !sameSource(this.activeFile, requested)) {
                int fallback = loadImage(nvg, this.activeFile);

                if (fallback != 0) {
                    drawBackdrop(nvg, fallback, screenWidth, screenHeight);
                }
            }
        }

        nvg.drawRect(0.0F, 0.0F, screenWidth, screenHeight, SCRIM);
    }

    /**
     * Loads the NanoVG image handle of the given source ({@code null} = the built-in resource).
     */
    private static int loadImage(NanoVGManager nvg, File source) {
        if (source == null) {
            return nvg.getRasterImage(RESOURCE);
        }

        return nvg.getFileImage(source);
    }

    /**
     * @return the identifier used for logging and deduping a source.
     */
    private static String sourceId(File source) {
        return source == null ? RESOURCE : source.getAbsolutePath();
    }

    /**
     * @return true when the two sources point at the same artwork.
     */
    private static boolean sameSource(File left, File right) {
        if (left == null || right == null) {
            return left == right;
        }

        return left.getAbsolutePath().equals(right.getAbsolutePath());
    }

    /**
     * Draws the cover-cropped artwork with the parallax offset.
     */
    private void drawBackdrop(NanoVGManager nvg, int image, float screenWidth, float screenHeight) {
        ensureDimensions();

        int[] size = this.dimensions;

        if (size == null) {
            return;
        }

        updateParallax();

        float drawWidth = screenWidth + OVERSCAN_X;
        float drawHeight = screenHeight + OVERSCAN_Y;
        float drawX = -OVERSCAN_X + this.parallaxX / PARALLAX_DIVISOR;
        float drawY = -this.parallaxY / PARALLAX_DIVISOR;

        drawCover(nvg, image, drawX, drawY, drawWidth, drawHeight, size[0], size[1]);
    }

    /**
     * Draws the artwork with the given target rectangle, cropping the texture so it always covers
     * the rectangle (the crop is centred; the texture is never stretched).
     */
    private static void drawCover(NanoVGManager nvg, int image, float x, float y, float width, float height,
                                  int textureWidth, int textureHeight) {
        float targetAspect = width / height;
        float imageAspect = (float) textureWidth / textureHeight;

        float regionX;
        float regionY;
        float regionWidth;
        float regionHeight;

        if (imageAspect > targetAspect) {
            regionHeight = textureHeight;
            regionWidth = textureHeight * targetAspect;
            regionX = (textureWidth - regionWidth) / 2.0F;
            regionY = 0.0F;
        } else {
            regionWidth = textureWidth;
            regionHeight = textureWidth / targetAspect;
            regionX = 0.0F;
            regionY = (textureHeight - regionHeight) / 2.0F;
        }

        nvg.drawImageRegion(image, x, y, width, height, 0.0F,
                regionX, regionY, regionWidth, regionHeight, textureWidth, textureHeight, 1.0F);
    }

    /**
     * Advances both parallax values towards the raw pointer position, mirroring Soar's
     * {@code SimpleAnimation.setAnimation(Mouse.getX(), 16)} semantics exactly.
     */
    private void updateParallax() {
        long now = System.currentTimeMillis();
        long delta = this.lastFrameMs == 0L ? 0L : now - this.lastFrameMs;
        this.lastFrameMs = now;

        this.parallaxX = smooth(this.parallaxX, Mouse.getX(), delta);
        this.parallaxY = smooth(this.parallaxY, Mouse.getY(), delta);
    }

    /**
     * One smoothing step of Soar's parallax: {@code |diff| * 0.35 * speed / 10} pixels per
     * {@code 50} ms, with Soar's dead zone (within {@code speed} pixels nothing moves) and snap
     * threshold (within {@code 0.03} pixels the value lands on the target).
     */
    private static float smooth(float current, float target, long deltaMs) {
        float diff = current - target;

        if (Math.abs(diff) < SNAP) {
            return target;
        }

        if (Math.abs(diff) <= SPEED) {
            return current;
        }

        float step = Math.abs(diff) * STEP_FACTOR * SPEED;
        float add = deltaMs * step / 50.0F;

        if (diff > SPEED) {
            return Math.max(current - add, target);
        }

        return Math.min(current + add, target);
    }

    /**
     * Decodes the active source once to learn its pixel size; the decoded buffer is released
     * immediately (NanoVG keeps its own copy of the texture).
     */
    private void ensureDimensions() {
        if (this.dimensions != null) {
            return;
        }

        RasterImages.Raster raster;

        if (this.activeFile == null) {
            raster = RasterImages.loadPng(RESOURCE, PhiTitleBackground.class);
        } else {
            raster = RasterImages.loadPng(this.activeFile, RasterImages.DEFAULT_MAX_EDGE);
        }

        if (raster == null) {
            return;
        }

        try {
            this.dimensions = new int[] { raster.width, raster.height };
        } finally {
            MemoryUtil.memFree(raster.pixels);
        }
    }

    /**
     * Reports a missing source once per source identifier.
     */
    private void warnOnce(String id) {
        if (this.warnedSource != null && this.warnedSource.equals(id)) {
            return;
        }

        this.warnedSource = id;
        PhiLogger.warn("Title background missing: " + id + " (scrim-only backdrop).");
    }
}
