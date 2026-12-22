package org.dpdns.syscrashed.phiclient.gui.util;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;

/**
 * Shared entrance and exit motion for modal overlays
 * (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 *
 * <p>Ordinary modals scale from 94 to 100 percent, rise by 38 design pixels and fade with
 * ease-out cubic timing. When one modal replaces another, the outgoing modal travels left while
 * the incoming modal travels from the right toward its rest position at the same time, both with
 * ease-out cubic timing.</p>
 */
public final class PhiOverlayMotion {

    /** Horizontal travel of a modal replacement transition in design pixels. */
    private static final float REPLACEMENT_SHIFT = 32.0F;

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

    /**
     * Draws the outgoing modal during a modal-to-modal replacement: OutCubic to the left with
     * opacity falling to zero.
     *
     * @param nvg          NanoVG drawing context.
     * @param overlay      outgoing overlay component.
     * @param visibility   linear visibility in {@code [0, 1]}.
     * @param partialTicks render interpolation factor.
     * @param uiScale      design scale factor.
     */
    public static void drawReplacementExit(NanoVGManager nvg, PhiComponent overlay,
                                           float visibility, float partialTicks, float uiScale) {
        float value = Math.max(0.0F, Math.min(1.0F, visibility));
        float gone = EntranceAnimation.easeOutCubic(1.0F - value);
        drawShifted(nvg, overlay, -REPLACEMENT_SHIFT * uiScale * gone, 1.0F - gone,
                -1, -1, partialTicks);
    }

    /**
     * Draws the incoming replacement modal: OutCubic from the right back to its rest position with
     * opacity rising to one.
     *
     * @param nvg          NanoVG drawing context.
     * @param overlay      incoming overlay component.
     * @param visibility   linear visibility in {@code [0, 1]}.
     * @param mouseX       pointer x.
     * @param mouseY       pointer y.
     * @param partialTicks render interpolation factor.
     * @param uiScale      design scale factor.
     */
    public static void drawReplacementEntrance(NanoVGManager nvg, PhiComponent overlay,
                                               float visibility, int mouseX, int mouseY,
                                               float partialTicks, float uiScale) {
        float value = Math.max(0.0F, Math.min(1.0F, visibility));
        float shown = EntranceAnimation.easeOutCubic(value);
        boolean settled = value >= 1.0F;
        drawShifted(nvg, overlay, REPLACEMENT_SHIFT * uiScale * (1.0F - shown), shown,
                settled ? mouseX : -1, settled ? mouseY : -1, partialTicks);
    }

    private static void drawShifted(NanoVGManager nvg, PhiComponent overlay, float offsetX,
                                    float alpha, int mouseX, int mouseY, float partialTicks) {
        nvg.save();
        nvg.translate(offsetX, 0.0F);
        nvg.setGlobalAlpha(alpha);
        overlay.draw(nvg, mouseX, mouseY, partialTicks);
        nvg.restore();
        nvg.resetGlobalAlpha();
    }
}
