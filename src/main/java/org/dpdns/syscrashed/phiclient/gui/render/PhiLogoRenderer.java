package org.dpdns.syscrashed.phiclient.gui.render;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.util.ResourceLocation;

/**
 * Renders the brand mark of the client at the top of the navigation band
 * (package {@code org.dpdns.syscrashed.phiclient.gui.render}).
 *
 * <p>The mark is a plain 512x512 RGBA bitmap ({@code assets/phiclient/images/phi_logo.png}, left half
 * white, right half black, transparent background). It is loaded through the Minecraft texture manager
 * and referenced directly as a NanoVG image - exactly like {@link PlayerHeadRenderer} references the
 * skin. The colors of the PNG are kept as they are: no tint, no theme variant, no re-encoding.</p>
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
 *   <li>{@code logoSize = PhiMetrics.NAV_LOGO_SIZE * uiScale} ({@code 64} design px).</li>
 *   <li>{@code logoCenterY = logoTop + logoSize * 0.5F}.</li>
 *   <li>{@code logoCenterX = layout.getBandOuterEdgeXAt(logoCenterY) + layout.getBandWidth() * 0.5F}
 *       - the square is centered on the axis of the slanted band at the height of its center.</li>
 *   <li>The first entry starts below the mark:
 *       {@code itemsTopY = logoTop + logoSize + PhiMetrics.NAV_LOGO_GAP * uiScale} ({@code 12} design px
 *       gap). The per-entry x stays {@code layout.getBandOuterEdgeXAt(top + itemHeight) + padding} -
 *       unchanged.</li>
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
 *       square; returns false while the texture is not available yet (the caller may ignore it).</li>
 * </ul>
 */
public final class PhiLogoRenderer {

    /** The location of the brand mark bitmap. */
    public static final ResourceLocation LOGO_LOCATION =
            new ResourceLocation("phiclient", "images/phi_logo.png");

    /** The edge length of the logo bitmap in pixels (it is a square). */
    public static final int LOGO_SIZE = 512;

    private final Minecraft mc = Minecraft.getMinecraft();

    /**
     * Draws the brand mark as a centered, upright square.
     *
     * @param nvg     the NanoVG drawing context.
     * @param centerX the x of the center of the square (see the class contract).
     * @param top     the top y of the square.
     * @param size    the edge length of the square (already scaled by the UI scale).
     * @return true if the mark was drawn, false while the texture is not available yet.
     */
    public boolean draw(NanoVGManager nvg, float centerX, float top, float size) {
        ITextureObject texture = this.mc.getTextureManager().getTexture(LOGO_LOCATION);
        if (texture == null) {
            return false;
        }

        int glTexture = texture.getGlTextureId();
        if (glTexture <= 0) {
            return false;
        }

        // The negative height flips the texture, because OpenGL stores the images bottom up.
        int image = nvg.getImageFromHandle(glTexture, LOGO_SIZE, -LOGO_SIZE);
        if (image == 0) {
            return false;
        }

        // A plain square that is not sheared - like the portrait of the player.
        nvg.drawImage(image, centerX - size * 0.5F, top, size, size, 1.0F);

        return true;
    }
}
