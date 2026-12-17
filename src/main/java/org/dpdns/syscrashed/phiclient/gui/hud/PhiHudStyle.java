package org.dpdns.syscrashed.phiclient.gui.hud;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudShape;
import org.lwjgl.nanovg.NanoVG;

/**
 * Shared visual metrics and drawing helpers for built-in HUD elements (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>Every HUD surface follows the same black/white glass language: a blurred snapshot of the
 * current frame is masked to the element's shape, then a translucent black tint is used in the
 * dark theme and a translucent white tint in the light theme. FPS and CPS use the global rounded
 * parallelogram shape; KeyStroke uses axis-aligned rounded rectangles. All geometry is expressed
 * at scale {@code 1.0} and multiplied by the placement scale at draw time.</p>
 */
final class PhiHudStyle {

    /** Blur radius used for the single per-frame HUD glass snapshot. */
    static final float GLASS_BLUR_RADIUS = 10.0F;

    private static final int DARK_GLASS_TINT = 0x99000000;
    private static final int LIGHT_GLASS_TINT = 0xA6FFFFFF;
    private static final int DARK_GLASS_FALLBACK = 0xE6000000;
    private static final int LIGHT_GLASS_FALLBACK = 0xE6FFFFFF;
    private static final int DARK_INVERTED_SURFACE = 0xF2F5F7FA;
    private static final int LIGHT_INVERTED_SURFACE = 0xF2111318;
    private static final int DARK_INVERTED_TEXT = 0xFF111318;
    private static final int LIGHT_INVERTED_TEXT = 0xFFF5F7FA;

    static final float FONT_SIZE = 12.0F;
    static final float PANEL_HEIGHT = 24.0F;
    static final float PANEL_PADDING_X = 10.0F;
    static final float PANEL_CORNER_RADIUS = 8.0F;

    static final float KEY_GAP = 4.0F;
    static final float KEY_HEIGHT = 26.0F;
    static final float KEY_MIN_WIDTH = 26.0F;
    static final float KEY_PADDING_X = 7.0F;
    static final float KEY_CORNER_RADIUS = 7.0F;
    static final float SPACE_HEIGHT = 18.0F;
    static final float KEY_FONT_SIZE = 11.0F;

    private PhiHudStyle() {
    }

    /**
     * Computes the intrinsic width of a skewed text panel, including the skew overhang required
     * for the axis-aligned bounding box used by placement and clamping.
     *
     * @param nvg  the active NanoVG facade.
     * @param text the text shown inside the panel.
     * @return the intrinsic panel width at scale {@code 1.0}.
     */
    static float panelWidth(NanoVGManager nvg, String text) {
        return panelWidthForTextWidth(nvg.textWidth(text, FONT_SIZE, Fonts.REGULAR));
    }

    /**
     * Computes the panel width from a pre-measured text width.
     *
     * @param textWidth the measured text width at {@link #FONT_SIZE}.
     * @return the intrinsic bounding width at scale {@code 1.0}.
     */
    static float panelWidthForTextWidth(float textWidth) {
        float skewOverhang = PhiSkew.offset(PANEL_HEIGHT);
        return PANEL_PADDING_X * 2.0F + Math.max(0.0F, textWidth) + skewOverhang * 2.0F;
    }

    /**
     * Draws a skewed text panel with the theme-aware glass background.
     *
     * @param nvg     the active NanoVG facade.
     * @param x       the left coordinate of the bounding rectangle.
     * @param y       the top coordinate.
     * @param width   the scaled bounding width, including the skew overhang.
     * @param height  the scaled height.
     * @param scale   the placement scale.
     * @param context the shared blur/preview context.
     * @param text    the text to draw.
     */
    static void drawTextPanel(NanoVGManager nvg, float x, float y, float width, float height,
            float scale, PhiHudRenderContext context, String text) {
        float shapeWidth = Math.max(1.0F, width - PhiSkew.offset(height));
        float radius = Math.min(PANEL_CORNER_RADIUS * scale, Math.min(shapeWidth, height) * 0.5F);
        drawGlassSurface(nvg, PhiHudShape.SKEWED, x, y, shapeWidth, height, radius, context);

        float contentLeft = PhiSkew.contentLeft(x, height, PANEL_PADDING_X * scale);
        float fontSize = FONT_SIZE * scale;
        float textY = y + (height - fontSize) * 0.5F;
        nvg.drawText(text, contentLeft, textY, textColor(), fontSize, Fonts.REGULAR);
    }

    /**
     * Draws one KeyStroke key with the theme-aware glass background and pressed inversion.
     *
     * @param nvg     the active NanoVG facade.
     * @param x       the left coordinate.
     * @param y       the top coordinate.
     * @param width   the scaled width.
     * @param height  the scaled height.
     * @param scale   the placement scale.
     * @param context the shared blur/preview context.
     * @param label   the bound key label.
     * @param pressed whether the key is visibly pressed.
     */
    static void drawKey(NanoVGManager nvg, float x, float y, float width, float height,
            float scale, PhiHudRenderContext context, String label, boolean pressed) {
        float radius = Math.min(KEY_CORNER_RADIUS * scale, Math.min(width, height) * 0.5F);
        drawGlassSurface(nvg, PhiHudShape.RECTANGLE, x, y, width, height, radius, context);

        if (pressed) {
            nvg.drawRoundedRect(x, y, width, height, radius, invertedSurfaceColor());
        }

        int color = pressed ? invertedTextColor() : textColor();
        float fontSize = KEY_FONT_SIZE * scale;
        float textY = y + (height - fontSize) * 0.5F;
        nvg.drawTextAligned(label, x + width * 0.5F, textY,
                NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_TOP,
                color, fontSize, Fonts.REGULAR);
    }

    private static void drawGlassSurface(NanoVGManager nvg, PhiHudShape shape, float x, float y,
            float width, float height, float radius, PhiHudRenderContext context) {
        boolean hasBlur = context != null && context.hasBlur();
        if (hasBlur) {
            int blurImage = context.getBlurImage();
            if (shape == PhiHudShape.RECTANGLE) {
                nvg.drawImageRegion(blurImage, x, y, width, height, radius,
                        x, y, width, height, context.getViewportWidth(),
                        context.getViewportHeight(), 1.0F);
            } else {
                nvg.drawSkewImage(blurImage, x, y, width, height, radius,
                        context.getViewportWidth(), context.getViewportHeight(), 1.0F);
            }
        }

        int tint = glassTint(hasBlur);
        if (shape == PhiHudShape.RECTANGLE) {
            nvg.drawRoundedRect(x, y, width, height, radius, tint);
        } else {
            nvg.drawSkewRect(x, y, width, height, radius, tint);
        }
    }

    static int textColor() {
        return PhiTheme.textPrimary();
    }

    static int glassTint(boolean hasBlur) {
        int dark = hasBlur ? DARK_GLASS_TINT : DARK_GLASS_FALLBACK;
        int light = hasBlur ? LIGHT_GLASS_TINT : LIGHT_GLASS_FALLBACK;
        return themedColor(dark, light);
    }

    static int invertedSurfaceColor() {
        return themedColor(DARK_INVERTED_SURFACE, LIGHT_INVERTED_SURFACE);
    }

    static int invertedTextColor() {
        return themedColor(DARK_INVERTED_TEXT, LIGHT_INVERTED_TEXT);
    }

    /**
     * Resolves the active black/white theme color, interpolating together with the global theme
     * transition.
     */
    private static int themedColor(int darkColor, int lightColor) {
        int from = PhiTheme.previous() == PhiTheme.DARK ? darkColor : lightColor;
        int to = PhiTheme.active() == PhiTheme.DARK ? darkColor : lightColor;
        return PhiTheme.isTransitioning() ? PhiTheme.mix(from, to, PhiTheme.transition()) : to;
    }
}
