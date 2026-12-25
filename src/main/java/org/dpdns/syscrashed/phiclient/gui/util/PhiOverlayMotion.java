package org.dpdns.syscrashed.phiclient.gui.util;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;

/**
 * Shared entrance and exit motion for modal overlays
 * (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 *
 * <p>Ordinary modals scale from 94 to 100 percent, rise by 38 design pixels and fade with
 * ease-out cubic timing. Replacement pairs move simultaneously in opposite horizontal directions
 * with ease-out cubic timing. Their opacity windows are staggered so the outgoing dialog clears
 * before the incoming dialog becomes prominent, avoiding a translucent double exposure while
 * keeping the motion concurrent.</p>
 */
public final class PhiOverlayMotion {

    /** Duration of a replacement dialog handoff in milliseconds. */
    public static final float REPLACEMENT_DURATION_MS = 260.0F;

    /** Horizontal travel of a modal replacement transition in design pixels. */
    private static final float REPLACEMENT_SHIFT = 32.0F;

    /** Portion of the replacement timeline used to fade the outgoing dialog out. */
    private static final float REPLACEMENT_EXIT_FADE_PORTION = 0.40F;

    /** Portion of the replacement timeline before the incoming dialog begins fading in. */
    private static final float REPLACEMENT_ENTRANCE_FADE_START = 0.18F;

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
     * Draws the outgoing modal during a modal-to-modal replacement: ease-out cubic travel to the
     * left with a staged fade that completes before the incoming dialog becomes opaque.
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
        float motion = EntranceAnimation.easeOutCubic(progress);
        float fadeProgress = Math.min(1.0F, progress / REPLACEMENT_EXIT_FADE_PORTION);
        float alpha = 1.0F - EntranceAnimation.easeOutCubic(fadeProgress);
        if (alpha <= 0.001F) {
            return;
        }
        drawTransformed(nvg, overlay, -REPLACEMENT_SHIFT * uiScale * motion,
                0.0F, 1.0F, alpha, -1, -1, partialTicks);
    }

    /**
     * Draws the incoming replacement modal: ease-out cubic travel from the right to its rest
     * position, fading in only after the outgoing dialog has mostly cleared.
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
        float value = clamp01(visibility);
        float alpha = replacementEntranceAlpha(value);
        if (alpha <= 0.001F) {
            return;
        }
        boolean settled = value >= 1.0F;
        drawTransformed(nvg, overlay,
                replacementEntranceOffsetX(value, uiScale),
                0.0F, 1.0F, alpha,
                settled ? mouseX : -1, settled ? mouseY : -1, partialTicks);
    }

    /**
     * Computes the horizontal offset of an incoming replacement dialog.
     *
     * @param progress linear animation progress in {@code [0, 1]}.
     * @param uiScale  design scale factor.
     * @return the positive offset from the dialog's rest position.
     */
    public static float replacementEntranceOffsetX(float progress, float uiScale) {
        float value = clamp01(progress);
        float motion = EntranceAnimation.easeOutCubic(value);
        return REPLACEMENT_SHIFT * uiScale * (1.0F - motion);
    }

    /**
     * Computes the staggered opacity of an incoming replacement dialog.
     *
     * @param progress linear animation progress in {@code [0, 1]}.
     * @return the alpha in {@code [0, 1]}.
     */
    public static float replacementEntranceAlpha(float progress) {
        float value = clamp01(progress);
        float fadeProgress = Math.max(0.0F,
                (value - REPLACEMENT_ENTRANCE_FADE_START)
                        / (1.0F - REPLACEMENT_ENTRANCE_FADE_START));
        return EntranceAnimation.easeOutCubic(Math.min(1.0F, fadeProgress));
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

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

}
