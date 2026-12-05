package org.dpdns.syscrashed.phiclient.gui.render;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;

/**
 * Renders the brand mark of the client at the top of the navigation band
 * (package {@code org.dpdns.syscrashed.phiclient.gui.render}).
 *
 * <p>The mark is a plain 512x512 RGBA bitmap ({@code assets/phiclient/images/phi_logo.png}, left half
 * white, right half black, transparent background). It is read from the class path and decoded into a
 * NanoVG image of its own - like the SVG icons of the interface - because the resource manager of
 * Minecraft 1.8.9 only knows the {@code minecraft} domain and would never deliver a texture of ours.
 * The colors of the PNG are kept as they are: no tint, no theme variant, no re-encoding.</p>
 *
 * <p>Like the player portrait, the mark is drawn into an <b>axis aligned square that is not
 * sheared</b>: the diamond outline and the glow of the logo must not be distorted by the parallelogram
 * of the global shape.</p>
 *
 * <p><b>Contract of the navigation bar (the wiring of {@link #draw(NanoVGManager, float, float, float)}
 * lives in {@code PhiNavBar}, together with the rest of the UI layer):</b></p>
 * <ul>
 *   <li>{@code logoTop = layout.getHubY() + layout.getPadding()} - the mark sits directly under the top
 *       padding, the same baseline the entries used before.</li>
 *   <li>{@code logoSize = PhiMetrics.NAV_LOGO_SIZE * uiScale} (see {@code PhiMetrics}).</li>
 *   <li>{@code logoCenterY = logoTop + logoSize * 0.5F}.</li>
 *   <li>{@code logoCenterX = layout.getBandOuterEdgeXAt(logoCenterY) + layout.getBandWidth() * 0.5F}
 *       - the square is centered on the axis of the slanted band at the height of its center.</li>
 *   <li>The first entry starts below the mark:
 *       {@code itemsTopY = logoTop + logoSize + PhiMetrics.NAV_LOGO_GAP * uiScale}. The per-entry x
 *       stays {@code layout.getBandOuterEdgeXAt(top + itemHeight) + padding} - unchanged.</li>
 *   <li>{@code draw(...)} is called once at the beginning of {@code PhiNavBar.draw(...)}, before the
 *       entry loop, so the mark inherits the window scissor and the intro scale of the hub renderer
 *       automatically. No save / restore, no scissor, no state changes are needed around the call.</li>
 * </ul>
 *
 * <p><b>The mark is purely decorative:</b> it is not part of the hit testing, it has no hover, no
 * click and no tooltip, and it never changes the selected page.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #draw(NanoVGManager, float, float, float)} - draws the mark as a centered, upright
 *       square; returns false while the bitmap is not available yet (the caller may ignore it).</li>
 * </ul>
 */
public final class PhiLogoRenderer {

    /** The location of the brand mark on the class path. */
    public static final String LOGO_RESOURCE = "/assets/phiclient/images/phi_logo.png";

    /**
     * Draws the brand mark as a centered, upright square.
     *
     * @param nvg     the NanoVG drawing context.
     * @param centerX the x of the center of the square (see the class contract).
     * @param top     the top y of the square.
     * @param size    the edge length of the square (already scaled by the UI scale).
     * @return true if the mark was drawn, false while the bitmap is not available yet.
     */
    public boolean draw(NanoVGManager nvg, float centerX, float top, float size) {
        int image = nvg.getRasterImage(LOGO_RESOURCE);
        if (image == 0) {
            return false;
        }

        // A plain square that is not sheared - like the portrait of the player.
        nvg.drawImage(image, centerX - size * 0.5F, top, size, size, 1.0F);

        return true;
    }
}
