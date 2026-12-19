package org.dpdns.syscrashed.phiclient.gui.icon;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;

/**
 * A drawable icon of the PhiClient interface (package {@code org.dpdns.syscrashed.phiclient.gui.icon}).
 *
 * <p>Standard icons are glyphs from the bundled icon font, so they stay crisp at every GUI scale and
 * follow the accent color of the current state. Resource-backed marks may override the drawing when
 * a brand image is not part of that font.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #draw(NanoVGManager, float, float, float, int)} - renders the icon.</li>
 *   <li>{@link #drawScaled(NanoVGManager, float, float, float, int, float)} - renders the icon
 *       with a geometry-only scale around its center.</li>
 * </ul>
 */
public interface PhiIcon {

    /**
     * Draws the icon.
     *
     * @param nvg     the NanoVG drawing context.
     * @param centerX the horizontal center of the icon.
     * @param centerY the vertical center of the icon.
     * @param size    the edge length of the (square) icon box.
     * @param color   the ARGB color to draw the icon with.
     */
    void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color);

    /**
     * Draws the icon at a fixed intrinsic size and applies the scale as a geometry transform.
     *
     * <p>Animated icon sizes must use this method instead of changing {@code size} every frame:
     * NanoVG rasterizes text glyphs per font size, so continuously changing a glyph's font size
     * re-uploads and re-snaps the atlas image and makes icon-font hover animations jitter. A fixed
     * size plus a centered scale keeps one stable rasterized glyph and produces smooth motion.</p>
     *
     * @param nvg     the NanoVG drawing context.
     * @param centerX the horizontal center of the icon.
     * @param centerY the vertical center of the icon.
     * @param size    the fixed intrinsic edge length of the icon box.
     * @param color   the ARGB color to draw the icon with.
     * @param scale   the geometric scale around the center.
     */
    default void drawScaled(NanoVGManager nvg, float centerX, float centerY, float size, int color,
                            float scale) {
        if (scale <= 0.001F) {
            return;
        }
        if (Math.abs(scale - 1.0F) <= 0.0001F) {
            draw(nvg, centerX, centerY, size, color);
            return;
        }

        nvg.save();
        nvg.translate(centerX, centerY);
        nvg.scale(scale, scale);
        nvg.translate(-centerX, -centerY);
        draw(nvg, centerX, centerY, size, color);
        nvg.restore();
    }
}
