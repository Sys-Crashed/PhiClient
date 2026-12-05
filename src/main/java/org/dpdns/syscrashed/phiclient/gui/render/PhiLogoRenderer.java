package org.dpdns.syscrashed.phiclient.gui.render;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;

/**
 * Renders the brand mark of the client at the top of the navigation band
 * (package {@code org.dpdns.syscrashed.phiclient.gui.render}).
 *
 * <p>The mark is a plain 512x512 RGBA bitmap with a transparent background; it exists in two
 * mirrored variants:</p>
 * <ul>
 *   <li>{@link #LOGO_LIGHT_RESOURCE} - left half white, right half black. Used while the
 *       <b>light</b> theme is active (the black half pops against the bright band).</li>
 *   <li>{@link #LOGO_DARK_RESOURCE} - left half black, right half white. Used while the
 *       <b>dark</b> theme is active.</li>
 * </ul>
 *
 * <p>Both are read from the class path and decoded into NanoVG images of their own - like the SVG
 * icons of the interface - because the resource manager of Minecraft 1.8.9 only knows the
 * {@code minecraft} domain and would never deliver a texture of ours. The colors of the PNGs are
 * kept as they are: no tint, no re-encoding.</p>
 *
 * <p>Like the player portrait, the mark is drawn into an <b>axis aligned square that is not
 * sheared</b>: the diamond outline and the glow of the logo must not be distorted by the
 * parallelogram of the global shape.</p>
 *
 * <p><b>Animation hook (for the theme switch):</b> {@link #draw(NanoVGManager, float, float, float)}
 * currently swaps the variant instantly. A smooth transition between the two variants is designed
 * separately - the pieces it needs are:</p>
 * <ul>
 *   <li>{@link #getImage(NanoVGManager, boolean)} - both image handles (they are cached by path).</li>
 *   <li>{@link PhiTheme#isTransitioning()} / {@link PhiTheme#transition()} - whether a theme change
 *       is running and its progress (0 = the old theme, 1 = the new one).</li>
 *   <li>{@link PhiTheme#previous()} / {@link PhiTheme#active()} - the palette the change comes from
 *       and goes to; the direction is {@code PhiTheme.previous() == PhiTheme.LIGHT}.</li>
 *   <li>The window itself is wiped diagonally during a theme change, so a diagonal wipe or a
 *       cross fade of the mark would follow the same motion.</li>
 * </ul>
 *
 * <p><b>The mark is purely decorative:</b> it is not part of the hit testing, it has no hover, no
 * click and no tooltip, and it never changes the selected page.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #getLightImage(NanoVGManager)} / {@link #getDarkImage(NanoVGManager)} - the two
 *       variants.</li>
 *   <li>{@link #getImage(NanoVGManager, boolean)} - the variant of one theme.</li>
 *   <li>{@link #draw(NanoVGManager, float, float, float)} - draws the mark of the active theme as a
 *       centered, upright square; returns false while the bitmap is not available yet.</li>
 * </ul>
 */
public final class PhiLogoRenderer {

    /** The class path location of the mark of the light theme (left half white, right half black). */
    public static final String LOGO_LIGHT_RESOURCE = "/assets/phiclient/images/phi_logo.png";

    /** The class path location of the mark of the dark theme (left half black, right half white). */
    public static final String LOGO_DARK_RESOURCE = "/assets/phiclient/images/phi_logo_dark.png";

    /**
     * @param nvg the NanoVG drawing context.
     * @return the NanoVG image of the mark of the light theme (0 while it is not decoded yet).
     */
    public int getLightImage(NanoVGManager nvg) {
        return nvg.getRasterImage(LOGO_LIGHT_RESOURCE);
    }

    /**
     * @param nvg the NanoVG drawing context.
     * @return the NanoVG image of the mark of the dark theme (0 while it is not decoded yet).
     */
    public int getDarkImage(NanoVGManager nvg) {
        return nvg.getRasterImage(LOGO_DARK_RESOURCE);
    }

    /**
     * @param nvg        the NanoVG drawing context.
     * @param lightTheme true for the variant of the light theme.
     * @return the NanoVG image of the mark of the given theme (0 while it is not decoded yet).
     */
    public int getImage(NanoVGManager nvg, boolean lightTheme) {
        return lightTheme ? getLightImage(nvg) : getDarkImage(nvg);
    }

    /**
     * Draws the brand mark of the active theme as a centered, upright square.
     *
     * <p>The variant is currently swapped instantly when the theme changes - the smooth transition
     * between the two variants is designed separately (see the class comment for the hook).</p>
     *
     * @param nvg     the NanoVG drawing context.
     * @param centerX the x of the center of the square (see the class contract).
     * @param top     the top y of the square.
     * @param size    the edge length of the square (already scaled by the UI scale).
     * @return true if the mark was drawn, false while the bitmap is not available yet.
     */
    public boolean draw(NanoVGManager nvg, float centerX, float top, float size) {
        int image = getImage(nvg, PhiTheme.isLight());
        if (image == 0) {
            return false;
        }

        // A plain square that is not sheared - like the portrait of the player.
        nvg.drawImage(image, centerX - size * 0.5F, top, size, size, 1.0F);

        return true;
    }
}
