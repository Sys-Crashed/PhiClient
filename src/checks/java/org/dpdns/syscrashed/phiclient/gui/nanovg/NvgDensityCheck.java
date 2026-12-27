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
                double scaledWidth = (double) displayWidth / factor;
                double scaledHeight = (double) displayHeight / factor;
                int guiWidth = (int) Math.ceil(scaledWidth);
                float contentScale = NvgContextLifecycle.contentScaleFor(
                        displayWidth, displayHeight, scaledWidth, scaledHeight);
                if (Math.abs(contentScale - factor) > 0.0001F) {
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
