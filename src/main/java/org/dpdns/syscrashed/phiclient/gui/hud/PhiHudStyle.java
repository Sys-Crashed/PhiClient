package org.dpdns.syscrashed.phiclient.gui.hud;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudCatalog;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudShape;
import org.lwjgl.nanovg.NanoVG;

/**
 * Shared visual metrics and drawing helpers for built-in HUD elements (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>Every HUD surface follows SoarClient's Vanilla treatment adapted to PhiClient's monochrome
 * themes: a flat translucent fill, a soft black halo, and no outline, gradient or blur. The fill is
 * black in the dark theme and white in the light theme. FPS and CPS use the global parallelogram
 * shape; KeyStroke uses axis-aligned rectangles. The Settings page can disable rounded corners
 * globally, in which case every HUD corner radius becomes zero. All geometry is expressed at scale
 * {@code 1.0} and multiplied by the placement scale at draw time.</p>
 */
final class PhiHudStyle {

    private static final int DARK_SURFACE = 0x66000000;
    private static final int LIGHT_SURFACE = 0xB3FFFFFF;
    private static final float PRESS_HIGHLIGHT_ALPHA = 120.0F / 255.0F;
    private static final int[] SHADOW_COLORS = {
            0x04000000, 0x06000000, 0x0A000000, 0x14000000
    };

    static final float FONT_SIZE = 12.0F;
    static final float PANEL_HEIGHT = 28.0F;
    static final float PANEL_PADDING_X = 8.0F;
    static final float PANEL_CORNER_RADIUS = 6.0F;

    static final float KEY_GAP = 4.0F;
    /**
     * Intrinsic key height chosen so a KeyStroke key and the FPS panel render at the same height
     * when each HUD is at user scale {@code 1.0}.
     */
    static final float KEY_HEIGHT = PANEL_HEIGHT * PhiHudCatalog.FPS_BASE_SCALE
            / PhiHudCatalog.KEYSTROKE_BASE_SCALE;
    /** Minimum key width: equal to the height so single-character keys stay square. */
    static final float KEY_MIN_WIDTH = KEY_HEIGHT;
    /** Horizontal text-fit padding retained inside a square key. */
    static final float KEY_PADDING_X = 4.0F;
    static final float KEY_CORNER_RADIUS = 6.0F;
    static final float SPACE_HEIGHT = KEY_HEIGHT;
    static final float KEY_FONT_SIZE = 12.0F;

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
     * Draws a skewed text panel with the theme-aware translucent surface.
     *
     * @param nvg     the active NanoVG facade.
     * @param x       the left coordinate of the bounding rectangle.
     * @param y       the top coordinate.
     * @param width   the scaled bounding width, including the skew overhang.
     * @param height  the scaled height.
     * @param scale   the placement scale.
     * @param context the shared presentation context.
     * @param text    the text to draw.
     */
    static void drawTextPanel(NanoVGManager nvg, float x, float y, float width, float height,
            float scale, PhiHudRenderContext context, String text) {
        float shapeWidth = Math.max(1.0F, width - PhiSkew.offset(height));
        float radius = cornerRadius(context, PANEL_CORNER_RADIUS * scale,
                Math.min(shapeWidth, height) * 0.5F);
        drawSurface(nvg, PhiHudShape.SKEWED, x, y, shapeWidth, height, radius, scale);

        float contentLeft = PhiSkew.contentLeft(x, height, PANEL_PADDING_X * scale);
        float fontSize = FONT_SIZE * scale;
        float textY = y + (height - fontSize) * 0.5F;
        nvg.drawText(text, contentLeft, textY, textColor(), fontSize, Fonts.REGULAR);
    }

    /**
     * Draws one KeyStroke key with the theme-aware translucent surface and animated press
     * highlight. The highlight grows from the centre and fades with the supplied progress while
     * the surface, shadow and label remain stable.
     *
     * @param nvg     the active NanoVG facade.
     * @param x       the left coordinate.
     * @param y       the top coordinate.
     * @param width   the scaled width.
     * @param height  the scaled height.
     * @param scale   the placement scale.
     * @param context the shared presentation context.
     * @param label         the bound key label.
     * @param pressProgress the animated press progress in {@code [0, 1]}.
     */
    static void drawKey(NanoVGManager nvg, float x, float y, float width, float height,
            float scale, PhiHudRenderContext context, String label, float pressProgress) {
        float radius = cornerRadius(context, KEY_CORNER_RADIUS * scale,
                Math.min(width, height) * 0.5F);
        drawSurface(nvg, PhiHudShape.RECTANGLE, x, y, width, height, radius, scale);

        float progress = Math.max(0.0F, Math.min(1.0F, pressProgress));
        if (progress > 0.001F) {
            float highlightWidth = Math.max(1.0F, width * progress);
            float highlightHeight = Math.max(1.0F, height * progress);
            float highlightX = x + (width - highlightWidth) * 0.5F;
            float highlightY = y + (height - highlightHeight) * 0.5F;
            float highlightRadius = Math.min(radius * progress,
                    Math.min(highlightWidth, highlightHeight) * 0.5F);
            int highlightColor = PhiTheme.withAlpha(textColor(),
                    PRESS_HIGHLIGHT_ALPHA * progress);
            nvg.drawRoundedRect(highlightX, highlightY, highlightWidth, highlightHeight,
                    highlightRadius, highlightColor);
        }

        float fontSize = KEY_FONT_SIZE * scale;
        float textY = y + (height - fontSize) * 0.5F;
        nvg.drawTextAligned(label, x + width * 0.5F, textY,
                NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_TOP,
                textColor(), fontSize, Fonts.REGULAR);
    }

    private static float cornerRadius(PhiHudRenderContext context, float scaledRadius,
            float maximumRadius) {
        if (context != null && !context.areCornersRounded()) {
            return 0.0F;
        }
        return Math.min(scaledRadius, maximumRadius);
    }

    private static void drawSurface(NanoVGManager nvg, PhiHudShape shape, float x, float y,
            float width, float height, float radius, float scale) {
        drawShadow(nvg, shape, x, y, width, height, radius, scale);
        int tint = surfaceColor();
        if (shape == PhiHudShape.RECTANGLE) {
            nvg.drawRoundedRect(x, y, width, height, radius, tint);
        } else {
            nvg.drawSkewRect(x, y, width, height, radius, tint);
        }
    }

    private static void drawShadow(NanoVGManager nvg, PhiHudShape shape, float x, float y,
            float width, float height, float radius, float scale) {
        if (shape == PhiHudShape.SKEWED) {
            NvgScope.pushShape(nvg, x, y, height);
            try {
                drawShadowOutlines(nvg, 0.0F, 0.0F, width, height, radius, scale);
            } finally {
                NvgScope.pop(nvg);
            }
            return;
        }
        drawShadowOutlines(nvg, x, y, width, height, radius, scale);
    }

    private static void drawShadowOutlines(NanoVGManager nvg, float x, float y, float width,
            float height, float radius, float scale) {
        boolean rounded = radius > 0.0F;
        for (int index = 0; index < SHADOW_COLORS.length; index++) {
            float extension = (SHADOW_COLORS.length - index) * scale;
            float inset = extension * 0.5F;
            float outlineRadius = rounded ? radius + inset : 0.0F;
            nvg.drawRoundedRectOutline(x - inset, y - inset, width + extension,
                    height + extension, outlineRadius, extension, SHADOW_COLORS[index]);
        }
    }

    static int textColor() {
        return PhiTheme.textPrimary();
    }

    static int surfaceColor() {
        return themedColor(DARK_SURFACE, LIGHT_SURFACE);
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
