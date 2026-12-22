package org.dpdns.syscrashed.phiclient.gui.util;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;

/**
 * Shared entrance and exit motion for modal overlays
 * (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 *
 * <p>Ordinary modals scale from 94 to 100 percent, rise by 38 design pixels and fade with
 * ease-out cubic timing. Replacement pairs use a layered card handoff: the outgoing modal shrinks
 * slightly while drifting left and down, and the incoming modal rises from the lower right from
 * the shared 94 percent entrance scale. Their travel uses a smooth symmetric curve while their
 * complementary opacity uses ease-out cubic timing.</p>
 */
public final class PhiOverlayMotion {

    /** Horizontal travel of a modal replacement transition in design pixels. */
    private static final float REPLACEMENT_SHIFT = 38.0F;

    /** Vertical entrance travel of a replacement modal in design pixels. */
    private static final float REPLACEMENT_ENTRANCE_RISE = 18.0F;

    /** Vertical exit drift of the outgoing replacement modal in design pixels. */
    private static final float REPLACEMENT_EXIT_DROP = 6.0F;

    /** Scale reduction of the outgoing replacement modal. */
    private static final float REPLACEMENT_EXIT_SHRINK = 0.04F;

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
        float shift = EntranceAnimation.rise(eased) * uiScale;
        boolean settled = value >= 1.0F;
        drawTransformed(nvg, overlay, 0.0F, shift, scale, eased,
                settled ? mouseX : -1, settled ? mouseY : -1, partialTicks);
    }

    /**
     * Draws the outgoing modal during a modal-to-modal replacement: smoothstep travel left and
     * slightly down with a small scale reduction, plus an ease-out cubic fade to zero.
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
        float progress = 1.0F - value;
        float motion = smoothStep(progress);
        float fade = EntranceAnimation.easeOutCubic(progress);
        float scale = 1.0F - REPLACEMENT_EXIT_SHRINK * motion;
        drawTransformed(nvg, overlay, -REPLACEMENT_SHIFT * uiScale * motion,
                REPLACEMENT_EXIT_DROP * uiScale * motion, scale, 1.0F - fade,
                -1, -1, partialTicks);
    }

    /**
     * Draws the incoming replacement modal: smoothstep travel from the lower right to its rest
     * position, the shared 94-to-100 percent scale and an ease-out cubic fade to one.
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
        float motion = smoothStep(value);
        float shown = EntranceAnimation.easeOutCubic(value);
        boolean settled = value >= 1.0F;
        drawTransformed(nvg, overlay,
                REPLACEMENT_SHIFT * uiScale * (1.0F - motion),
                REPLACEMENT_ENTRANCE_RISE * uiScale * (1.0F - motion),
                EntranceAnimation.scale(motion), shown,
                settled ? mouseX : -1, settled ? mouseY : -1, partialTicks);
    }

    private static void drawTransformed(NanoVGManager nvg, PhiComponent overlay, float offsetX,
                                        float offsetY, float scale, float alpha, int mouseX,
                                        int mouseY, float partialTicks) {
        float centerX = overlay.getX() + overlay.getWidth() * 0.5F;
        float centerY = overlay.getY() + overlay.getHeight() * 0.5F;
        nvg.save();
        nvg.translate(centerX, centerY);
        nvg.scale(scale, scale);
        nvg.translate(-centerX, -centerY);
        nvg.translate(offsetX, offsetY);
        nvg.setGlobalAlpha(alpha);
        overlay.draw(nvg, mouseX, mouseY, partialTicks);
        nvg.restore();
        nvg.resetGlobalAlpha();
    }

    private static float smoothStep(float value) {
        float clamped = Math.max(0.0F, Math.min(1.0F, value));
        return clamped * clamped * (3.0F - 2.0F * clamped);
    }
}
