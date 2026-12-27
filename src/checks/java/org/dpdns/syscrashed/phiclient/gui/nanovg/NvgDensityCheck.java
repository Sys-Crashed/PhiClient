package org.dpdns.syscrashed.phiclient.gui.nanovg;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;

/**
 * Pure checks for the NanoVG physical-pixel density calculations
 * (package {@code org.dpdns.syscrashed.phiclient.gui.nanovg}).
 */
public final class NvgDensityCheck {

    private static final int[][] RESOLUTIONS = {
            {854, 480},
            {1280, 720},
            {1920, 1080},
            {2560, 1440}
    };

    private static final int[] GUI_SCALES = {1, 2, 3, 0};

    private static final float[] DESIGN_ICON_SIZES = {12.0F, 16.0F, 20.0F, 24.0F};

    private NvgDensityCheck() {
    }

    /**
     * Verifies that SVG texture edges match the final physical draw edges within one pixel across
     * the supported display, GUI-scale and icon-size matrix.
     *
     * @return true when every combination stays within the one-pixel rounding budget.
     */
    public static boolean iconDensityMatchesPhysicalDraw() {
        for (int[] resolution : RESOLUTIONS) {
            int displayWidth = resolution[0];
            int displayHeight = resolution[1];
            for (int guiScale : GUI_SCALES) {
                int factor = scaleFactor(displayWidth, displayHeight, guiScale, false);
                int guiWidth = (int) Math.ceil((double) displayWidth / factor);
                int guiHeight = (int) Math.ceil((double) displayHeight / factor);
                float contentScale = NvgContextLifecycle.contentScaleFor(
                        displayWidth, displayHeight, guiWidth, guiHeight);
                float expectedScale = Math.min(
                        (float) displayWidth / (float) guiWidth,
                        (float) displayHeight / (float) guiHeight);
                if (Math.abs(contentScale - expectedScale) > 0.0001F) {
                    return false;
                }

                float uiScale = PhiMetrics.uiScale(guiWidth);
                for (float designSize : DESIGN_ICON_SIZES) {
                    float logicalSize = designSize * uiScale;
                    float physicalDrawEdge = logicalSize * contentScale;
                    int textureEdge = NvgShapeRenderer.svgRasterEdge(logicalSize, contentScale);
                    if (Math.abs(textureEdge - physicalDrawEdge) > 1.0F) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * Verifies that the 2560x1440 automatic GUI scale keeps the full density through NanoVG's
     * device-pixel-ratio path instead of the transform font-scale path capped at four.
     *
     * @return true when the automatic density is greater than four and reaches the framebuffer.
     */
    public static boolean highDensityAvoidsTransformFontCap() {
        int displayWidth = 2560;
        int displayHeight = 1440;
        int factor = scaleFactor(displayWidth, displayHeight, 0, false);
        int guiWidth = (int) Math.ceil((double) displayWidth / factor);
        int guiHeight = (int) Math.ceil((double) displayHeight / factor);
        float contentScale = NvgContextLifecycle.contentScaleFor(
                displayWidth, displayHeight, guiWidth, guiHeight);
        return factor == 6 && guiWidth == 427 && guiHeight == 240
                && contentScale > 5.99F && contentScale <= 6.0F;
    }

    /**
     * Verifies that vector check and cross strokes keep a physical-pixel thickness budget instead of
     * turning the minimum logical width into a GUI-scale-dependent physical width.
     *
     * @return true when toggle and playlist checkbox strokes match one physical-pixel flooring
     *         across the resolution and GUI-scale matrix.
     */
    public static boolean vectorStrokeWidthsStayPhysical() {
        for (int[] resolution : RESOLUTIONS) {
            int displayWidth = resolution[0];
            int displayHeight = resolution[1];
            for (int guiScale : GUI_SCALES) {
                int factor = scaleFactor(displayWidth, displayHeight, guiScale, false);
                int guiWidth = (int) Math.ceil((double) displayWidth / factor);
                int guiHeight = (int) Math.ceil((double) displayHeight / factor);
                float contentScale = NvgContextLifecycle.contentScaleFor(
                        displayWidth, displayHeight, guiWidth, guiHeight);
                float uiScale = PhiMetrics.uiScale(guiWidth);

                float toggleHeight = 22.0F * uiScale;
                float trackHeight = toggleHeight * 0.88F;
                float checkPhysical = NanoVGManager.resolveStrokeWidth(
                        trackHeight * 0.60F * 0.11F, contentScale) * contentScale;
                float crossPhysical = NanoVGManager.resolveStrokeWidth(
                        trackHeight * 0.40F * 0.11F, contentScale) * contentScale;
                float expectedCheck = Math.max(1.0F,
                        trackHeight * 0.60F * 0.11F * contentScale);
                float expectedCross = Math.max(1.0F,
                        trackHeight * 0.40F * 0.11F * contentScale);
                if (Math.abs(checkPhysical - expectedCheck) > 0.0001F
                        || Math.abs(crossPhysical - expectedCross) > 0.0001F) {
                    return false;
                }

                float checkboxSize = 16.0F * uiScale;
                float checkboxLine = NanoVGManager.resolveStrokeWidth(
                        checkboxSize * 0.13F, contentScale) * contentScale;
                float checkboxOutline = NanoVGManager.resolveStrokeWidth(
                        checkboxSize * 0.10F, contentScale) * contentScale;
                if (Math.abs(checkboxLine - Math.max(1.0F,
                        checkboxSize * 0.13F * contentScale)) > 0.0001F
                        || Math.abs(checkboxOutline - Math.max(1.0F,
                        checkboxSize * 0.10F * contentScale)) > 0.0001F) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Verifies that the density epoch stays stable for an unchanged display and advances for a
     * framebuffer, GUI-scale or Unicode-mode change.
     *
     * @return true when every density transition is detected.
     */
    public static boolean densityEpochAdvances() {
        int initial = NvgContextLifecycle.nextDensityEpoch(1, false,
                -1, -1, false, -1, 1920, 1080, false, 2);
        int stable = NvgContextLifecycle.nextDensityEpoch(initial, true,
                1920, 1080, false, 2, 1920, 1080, false, 2);
        int guiScaleChanged = NvgContextLifecycle.nextDensityEpoch(stable, true,
                1920, 1080, false, 2, 1920, 1080, false, 3);
        int framebufferChanged = NvgContextLifecycle.nextDensityEpoch(guiScaleChanged, true,
                1920, 1080, false, 3, 2560, 1440, false, 3);
        int unicodeChanged = NvgContextLifecycle.nextDensityEpoch(framebufferChanged, true,
                2560, 1440, false, 3, 2560, 1440, true, 3);
        return initial == 1
                && stable == 1
                && guiScaleChanged == 2
                && framebufferChanged == 3
                && unicodeChanged == 4;
    }

    /**
     * Verifies that physical texture dimensions and the density epoch are part of SVG cache keys.
     *
     * @return true when both dimensions separate the cache entries.
     */
    public static boolean svgCacheKeysSeparateDensity() {
        String base = NvgShapeRenderer.svgCacheKey("/assets/phiclient/images/icon.svg",
                20, 1, 0xFF123456);
        String repeated = NvgShapeRenderer.svgCacheKey("/assets/phiclient/images/icon.svg",
                20, 1, 0xFF123456);
        String nextEpoch = NvgShapeRenderer.svgCacheKey("/assets/phiclient/images/icon.svg",
                20, 2, 0xFF123456);
        String nextTextureEdge = NvgShapeRenderer.svgCacheKey("/assets/phiclient/images/icon.svg",
                21, 1, 0xFF123456);
        return base.equals(repeated) && !base.equals(nextEpoch) && !base.equals(nextTextureEdge);
    }

    private static int scaleFactor(int displayWidth, int displayHeight, int requestedGuiScale,
                                   boolean unicode) {
        int requested = requestedGuiScale == 0 ? 1000 : requestedGuiScale;
        int factor = 1;
        while (factor < requested
                && displayWidth / (factor + 1) >= 320
                && displayHeight / (factor + 1) >= 240) {
            factor++;
        }
        if (unicode && factor % 2 != 0 && factor != 1) {
            factor--;
        }
        return factor;
    }
}
