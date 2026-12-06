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
 * and committed only when the image decodes successfully. A source that disappears while it is
 * active (the user deletes the file from the folder) or that cannot be decoded falls back to the
 * built-in artwork in the same frame instead of degrading into a black screen, and the failure is
 * reported once per source. The pixel size of the active source is decoded once (and recomputed on a
 * switch) to compute the cover crop.</p>
 *
 * <p>The parallax is an exact port of Soar's {@code SimpleAnimation} at speed 16: the value moves
 * towards the raw LWJGL mouse coordinate by {@code |diff| * 0.035 * speed} per {@code 50}
 * milliseconds, with the same dead zone and snap threshold, and the drawing offset is
 * {@code value / 90} against an overscan that is at least 21 by 20 pixels and grows with the
 * window, so the artwork always covers the screen no matter where the pointer is. A dark scrim is
 * drawn over the artwork so the white foreground stays readable on any image.</p>
 */
public final class PhiTitleBackground {

    /** The built-in artwork of the title screen. */
    private static final String RESOURCE = "/assets/phiclient/images/title_background.png";

    /**
     * Minimum horizontal overscan of the artwork (Soar draws the image wider than the window). The
     * real overscan grows with the window, because the parallax offset is derived from the raw
     * pointer coordinate and can be larger than this on big displays.
     */
    private static final float OVERSCAN_X = 21.0F;

    /** Minimum vertical overscan of the artwork. */
    private static final float OVERSCAN_Y = 20.0F;

    /** Extra pixels kept beyond the largest parallax offset, so rounding cannot expose the scrim. */
    private static final float EDGE_MARGIN = 2.0F;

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

    /** The edge the aspect ratio of a file source is probed at (only the ratio is needed). */
    private static final int SIZE_PROBE_EDGE = 256;

    /** The requested source ({@code null} = the built-in resource). */
    private File sourceFile;

    /** The source whose texture handle is cached ({@code null} = the built-in resource). */
    private File activeFile;

    /**
     * The texture handle of {@link #activeFile}. Caching it keeps the frame free of file system
     * calls (the handle used to be looked up through three stats per frame) but still lets the
     * backdrop notice that the file disappeared, so it never turns black.
     */
    private int activeImage;

    /**
     * The version stamp of {@link #activeFile} whose texture is cached in {@link #activeImage}.
     * Comparing it re-decodes an image that was replaced under the same name in the file manager.
     */
    private String activeStamp;

    /** Pixel size of the active source, decoded once and recomputed on a switch. */
    private int[] dimensions;

    /** The identifier of the source already reported as missing (reported once per source). */
    private String warnedSource;

    /** Set when the requested image was gone and the built-in artwork took over. */
    private boolean fellBackToBuiltin;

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

        int image = resolveImage(nvg);

        if (image == 0 && this.sourceFile != null) {
            // The requested image disappeared (the user deleted it from the folder) or cannot be
            // decoded: the built-in artwork takes over in the same frame, so the backdrop never
            // degrades into a black scrim.
            warnOnce(sourceId(this.sourceFile));
            this.commitBuiltin();
            this.fellBackToBuiltin = true;
            image = resolveImage(nvg);
        }

        if (image != 0) {
            drawBackdrop(nvg, image, screenWidth, screenHeight, resolution.getScaleFactor());
        }

        nvg.drawRect(0.0F, 0.0F, screenWidth, screenHeight, SCRIM);
    }

    /**
     * @return true exactly once after the requested image fell back to the built-in artwork, so the
     *         owner can reset the persisted selection.
     */
    public boolean consumeSourceFallback() {
        if (!this.fellBackToBuiltin) {
            return false;
        }

        this.fellBackToBuiltin = false;
        return true;
    }

    /**
     * Resolves the texture handle of the requested source, uploading it at most once. A file source
     * is validated against the disk before its cached handle is reused.
     *
     * @param nvg the drawing context.
     * @return the handle, or {@code 0} when the source cannot be drawn.
     */
    private int resolveImage(NanoVGManager nvg) {
        File requested = this.sourceFile;

        if (requested != null && !requested.isFile()) {
            return 0;
        }

        // The stamp is part of the identity: an image that was replaced under the same name has to
        // be uploaded again, otherwise the backdrop would keep showing the old content.
        if (this.activeImage != 0 && sameSource(this.activeFile, requested)
                && (requested == null || stampOf(requested).equals(this.activeStamp))) {
            return this.activeImage;
        }

        int image = loadImage(nvg, requested);

        if (image == 0) {
            return 0;
        }

        this.activeImage = image;
        this.activeFile = requested;
        this.activeStamp = requested == null ? null : stampOf(requested);
        this.dimensions = null;
        this.warnedSource = null;
        return image;
    }

    /**
     * @return the version stamp of a source file ({@code length|lastModified}).
     */
    private static String stampOf(File file) {
        return file.length() + "|" + file.lastModified();
    }

    /**
     * Commits the built-in artwork as the active source after the requested image vanished.
     */
    private void commitBuiltin() {
        this.sourceFile = null;
        this.activeFile = null;
        this.activeImage = 0;
        this.activeStamp = null;
        this.dimensions = null;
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
    private void drawBackdrop(NanoVGManager nvg, int image, float screenWidth, float screenHeight,
                              int scaleFactor) {
        ensureDimensions();

        int[] size = this.dimensions;

        if (size == null) {
            return;
        }

        updateParallax();

        // The parallax target is the raw pointer coordinate, so the offset grows with the display
        // in pixels while the overscan is a fixed number of scaled pixels. On a large window the
        // offset can exceed the overscan, the artwork slid past the window edge and the scrim
        // underneath showed as a black strip. The overscan therefore never drops below the largest
        // offset the display can produce.
        float overscanX = Math.max(OVERSCAN_X,
                screenWidth * scaleFactor / PARALLAX_DIVISOR + EDGE_MARGIN);
        float overscanY = Math.max(OVERSCAN_Y,
                screenHeight * scaleFactor / PARALLAX_DIVISOR + EDGE_MARGIN);

        // The artwork only slides right and up, so clamping the offset to that side keeps the two
        // edges that are not overscanned (right and bottom) covered as well.
        float offsetX = Math.max(0.0F, this.parallaxX / PARALLAX_DIVISOR);
        float offsetY = Math.min(0.0F, -this.parallaxY / PARALLAX_DIVISOR);

        float drawWidth = screenWidth + overscanX;
        float drawHeight = screenHeight + overscanY;
        float drawX = -overscanX + offsetX;
        float drawY = offsetY;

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
     * Decodes the active source once to learn its aspect ratio; the decoded buffer is released
     * immediately (NanoVG keeps its own copy of the texture). Only the aspect matters for the cover
     * crop, so the probe decodes at a small edge instead of the full texture size.
     */
    private void ensureDimensions() {
        if (this.dimensions != null) {
            return;
        }

        RasterImages.Raster raster;

        if (this.activeFile == null) {
            raster = RasterImages.loadPng(RESOURCE, PhiTitleBackground.class);
        } else {
            raster = RasterImages.loadPng(this.activeFile, SIZE_PROBE_EDGE);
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
