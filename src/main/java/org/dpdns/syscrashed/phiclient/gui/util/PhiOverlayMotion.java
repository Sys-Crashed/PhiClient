package org.dpdns.syscrashed.phiclient.gui.util;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;

/**
 * Shared entrance and exit motion for modal overlays
 * (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 *
 * <p>The overlay scales from 94 to 100 percent, rises by 38 design pixels and fades in with
 * ease-out cubic timing. The same values drive the hub entrance, so every modal uses one motion
 * vocabulary.</p>
 */
public final class PhiOverlayMotion {

    private PhiOverlayMotion() {
    }

    /**
     * Draws an overlay with the shared entrance or exit transform.
     *
     * @param nvg          NanoVG drawing context.
     * @param overlay      overlay component.
     * @param visibility   linear visibility in {@code [0, 1]}.
     * @param mouseX       pointer x.
     * @param mouseY       pointer y.
     * @param partialTicks render interpolation factor.
     * @param uiScale      design scale factor.
     */
    public static void draw(NanoVGManager nvg, PhiComponent overlay, float visibility,
                            int mouseX, int mouseY, float partialTicks, float uiScale) {
        float value = Math.max(0.0F, Math.min(1.0F, visibility));
        float eased = EntranceAnimation.easeOutCubic(value);
        float scale = EntranceAnimation.scale(eased);
        float centerX = overlay.getX() + overlay.getWidth() * 0.5F;
        float centerY = overlay.getY() + overlay.getHeight() * 0.5F;
        float shift = EntranceAnimation.rise(eased) * uiScale;

        nvg.save();
        nvg.translate(centerX, centerY);
        nvg.scale(scale, scale);
        nvg.translate(-centerX, -centerY);
        nvg.translate(0.0F, shift);
        nvg.setGlobalAlpha(eased);

        boolean settled = value >= 1.0F;
        overlay.draw(nvg, settled ? mouseX : -1, settled ? mouseY : -1, partialTicks);
        nvg.restore();
        nvg.resetGlobalAlpha();
    }
}
