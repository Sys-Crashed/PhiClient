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
 * <p><b>Theme transition:</b> the two variants share the 300ms theme transition of the window. While
 * it runs, the old variant fades out and the new one fades in, eased by {@link #transitionEase(float)};
 * both of them also breathe by three percent around the center of the mark (the old one grows, the new
 * one settles). No scissors and no global alpha are involved, so the drawing state of the caller is
 * left untouched.</p>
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
 *   <li>{@link #transitionEase(float)} - the smoothstep easing of the theme transition.</li>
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
     * Draws the brand mark as a centered, upright square.
     *
     * <p>Outside of a theme change only the variant of the active theme is drawn. While the theme
     * changes, the old and the new variant are cross faded with an eased alpha and a three percent
     * scale breath around the center of the mark.</p>
     *
     * @param nvg     the NanoVG drawing context.
     * @param centerX the x of the center of the square (see the class contract).
     * @param top     the top y of the square.
     * @param size    the edge length of the square (already scaled by the UI scale).
     * @return true if the mark was drawn, false while the bitmap is not available yet.
     */
    public boolean draw(NanoVGManager nvg, float centerX, float top, float size) {
        if (!PhiTheme.isTransitioning()) {
            return drawVariant(nvg, getImage(nvg, PhiTheme.isLight()), centerX, top, size, 1.0F, 1.0F);
        }

        // The theme is changing: the old variant fades out and the new one fades in, with a very
        // small scale breath around the center of the mark. The progress is the same one the window
        // uses for its diagonal wipe, so both motions end together.
        float t = transitionEase(PhiTheme.transition());
        boolean fromLight = PhiTheme.previous() == PhiTheme.LIGHT;

        int oldImage = getImage(nvg, fromLight);
        int newImage = getImage(nvg, !fromLight);

        // If one variant is not decoded yet, the other one is shown without any animation - the mark
        // must never disappear during a theme change.
        if (oldImage == 0 || newImage == 0) {
            int fallback = oldImage != 0 ? oldImage : newImage;
            return drawVariant(nvg, fallback, centerX, top, size, 1.0F, 1.0F);
        }

        drawVariant(nvg, oldImage, centerX, top, size, 1.0F - t, 1.0F + 0.03F * t);
        drawVariant(nvg, newImage, centerX, top, size, t, 0.97F + 0.03F * t);

        return true;
    }

    /**
     * Draws one variant of the mark.
     *
     * @param nvg     the NanoVG drawing context.
     * @param image   the NanoVG image handle (0 is ignored).
     * @param centerX the x of the center of the mark.
     * @param top     the top y of the unscaled mark.
     * @param size    the edge length of the unscaled mark.
     * @param alpha   the alpha of the variant.
     * @param scale   the scale of the variant (the mark keeps its center).
     * @return true if the variant was drawn.
     */
    private boolean drawVariant(NanoVGManager nvg, int image, float centerX, float top, float size,
                                float alpha, float scale) {
        if (image == 0 || alpha <= 0.001F) {
            return false;
        }

        // The breath is expressed by the target rectangle instead of a NanoVG transform, so no state
        // of the caller is changed: the mark stays an upright square that is centered on the axis of
        // the band.
        float targetSize = size * scale;
        float centerY = top + size * 0.5F;

        nvg.drawImage(image, centerX - targetSize * 0.5F, centerY - targetSize * 0.5F,
                targetSize, targetSize, alpha);

        return true;
    }

    /**
     * Eases the progress of the theme transition (smoothstep).
     *
     * @param progress the progress of the transition (0 = the old theme, 1 = the new one).
     * @return the eased progress, clamped to [0, 1].
     */
    public static float transitionEase(float progress) {
        float t = Math.max(0.0F, Math.min(1.0F, progress));
        return t * t * (3.0F - 2.0F * t);
    }
}
