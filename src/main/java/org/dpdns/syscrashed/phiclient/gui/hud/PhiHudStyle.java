package org.dpdns.syscrashed.phiclient.gui.hud;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudShape;
import org.lwjgl.nanovg.NanoVG;

/**
 * Shared visual metrics and drawing helpers for built-in HUD elements (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>Every HUD surface uses a flat translucent fill, a soft black halo, and no outline, gradient
 * or blur. The fill is black in the dark theme and white in the light theme. Text panels use the
 * global parallelogram shape; KeyStroke uses axis-aligned rectangles. The Settings page can
 * disable rounded corners globally, in which case every HUD corner radius becomes zero. All
 * geometry is expressed at user scale {@code 1.0} and multiplied by the placement scale at draw
 * time.</p>
 */
final class PhiHudStyle {

    private static final int DARK_SURFACE = 0x66000000;
    private static final int LIGHT_SURFACE = 0xB3FFFFFF;
    private static final float PRESS_HIGHLIGHT_ALPHA = 120.0F / 255.0F;
    private static final int[] SHADOW_COLORS = {
            0x04000000, 0x06000000, 0x0A000000, 0x14000000
    };
    private static final float[] PANEL_SHADOW_WIDTHS = {
            4.8F, 3.6F, 2.4F, 1.2F
    };
    private static final float[] KEY_SHADOW_WIDTHS = {
            6.0F, 4.5F, 3.0F, 1.5F
    };

    static final float PANEL_HEIGHT = 33.0F;
    static final float FONT_SIZE = 14.4F;
    static final float PANEL_PADDING_X = 9.6F;
    static final float PANEL_CORNER_RADIUS = 7.2F;
    static final float PANEL_ICON_SIZE = 16.6F;
    static final float PANEL_ICON_GAP = 6.4F;
    /** Optical correction so the icon aligns with the visual centre of the text line. */
    private static final float PANEL_ICON_OFFSET_Y = 1.0F;

    static final float KEY_GAP = 6.0F;
    static final float KEY_HEIGHT = 42.0F;
    static final float KEY_MIN_WIDTH = 42.0F;
    static final float KEY_PADDING_X = 12.0F;
    static final float KEY_CORNER_RADIUS = 9.0F;
    static final float SPACE_HEIGHT = 33.0F;
    static final float KEY_FONT_SIZE = 18.0F;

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
        return panelWidth(nvg, text, false);
    }

    /**
     * Computes the intrinsic width of a skewed text panel, optionally reserving space for a
     * left-side module icon.
     *
     * @param nvg      the active NanoVG facade.
     * @param text     the text shown inside the panel.
     * @param showIcon whether the left-side icon is shown.
     * @return the intrinsic panel width at scale {@code 1.0}.
     */
    static float panelWidth(NanoVGManager nvg, String text, boolean showIcon) {
        return panelWidthForTextWidth(nvg.textWidth(text, FONT_SIZE, Fonts.REGULAR), showIcon);
    }

    /**
     * Computes the panel width from a pre-measured text width.
     *
     * @param textWidth the measured text width at {@link #FONT_SIZE}.
     * @return the intrinsic bounding width at scale {@code 1.0}.
     */
    static float panelWidthForTextWidth(float textWidth) {
        return panelWidthForTextWidth(textWidth, false);
    }

    /**
     * Computes the panel width from a pre-measured text width and icon visibility.
     *
     * @param textWidth the measured text width at {@link #FONT_SIZE}.
     * @param showIcon  whether the left-side icon is shown.
     * @return the intrinsic bounding width at scale {@code 1.0}.
     */
    static float panelWidthForTextWidth(float textWidth, boolean showIcon) {
        float skewOverhang = PhiSkew.offset(PANEL_HEIGHT);
        float iconWidth = showIcon ? PANEL_ICON_SIZE + PANEL_ICON_GAP : 0.0F;
        return PANEL_PADDING_X * 2.0F + Math.max(0.0F, textWidth) + iconWidth
                + skewOverhang * 2.0F;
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
        drawTextPanel(nvg, x, y, width, height, scale, context, text, null);
    }

    /**
     * Draws a skewed text panel with an optional module icon on the left side.
     *
     * @param nvg     the active NanoVG facade.
     * @param x       the left coordinate of the bounding rectangle.
     * @param y       the top coordinate.
     * @param width   the scaled bounding width, including the skew overhang.
     * @param height  the scaled height.
     * @param scale   the placement scale.
     * @param context the shared presentation context.
     * @param text    the text to draw.
     * @param icon    the optional module icon.
     */
    static void drawTextPanel(NanoVGManager nvg, float x, float y, float width, float height,
            float scale, PhiHudRenderContext context, String text, PhiIcons icon) {
        float shapeWidth = Math.max(1.0F, width - PhiSkew.offset(height));
        float radius = cornerRadius(context, PANEL_CORNER_RADIUS * scale,
                Math.min(shapeWidth, height) * 0.5F);
        drawSurface(nvg, PhiHudShape.SKEWED, x, y, shapeWidth, height, radius, scale,
                PANEL_SHADOW_WIDTHS);

        float contentLeft = PhiSkew.contentLeft(x, height, PANEL_PADDING_X * scale);
        float textX = contentLeft;
        if (icon != null) {
            float iconSize = PANEL_ICON_SIZE * scale;
            float iconCenterY = y + height * 0.5F + PANEL_ICON_OFFSET_Y * scale;
            icon.draw(nvg, contentLeft + iconSize * 0.5F, iconCenterY, iconSize, textColor());
            textX += (PANEL_ICON_SIZE + PANEL_ICON_GAP) * scale;
        }
        float fontSize = FONT_SIZE * scale;
        float textY = y + (height - fontSize) * 0.5F;
        nvg.drawText(text, textX, textY, textColor(), fontSize, Fonts.REGULAR);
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
     * @param label         the bound key label; an empty string hides the label.
     * @param pressProgress the animated press progress in {@code [0, 1]}.
     */
    static void drawKey(NanoVGManager nvg, float x, float y, float width, float height,
            float scale, PhiHudRenderContext context, String label, float pressProgress) {
        float radius = cornerRadius(context, KEY_CORNER_RADIUS * scale,
                Math.min(width, height) * 0.5F);
        drawSurface(nvg, PhiHudShape.RECTANGLE, x, y, width, height, radius, scale,
                KEY_SHADOW_WIDTHS);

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

        if (label != null && !label.isEmpty()) {
            float fontSize = KEY_FONT_SIZE * scale;
            float textY = y + (height - fontSize) * 0.5F;
            nvg.drawTextAligned(label, x + width * 0.5F, textY,
                    NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_TOP,
                    textColor(), fontSize, Fonts.REGULAR);
        }
    }

    private static float cornerRadius(PhiHudRenderContext context, float scaledRadius,
            float maximumRadius) {
        if (context != null && !context.areCornersRounded()) {
            return 0.0F;
        }
        return Math.min(scaledRadius, maximumRadius);
    }

    private static void drawSurface(NanoVGManager nvg, PhiHudShape shape, float x, float y,
            float width, float height, float radius, float scale, float[] shadowWidths) {
        drawShadow(nvg, shape, x, y, width, height, radius, scale, shadowWidths);
        int tint = surfaceColor();
        if (shape == PhiHudShape.RECTANGLE) {
            nvg.drawRoundedRect(x, y, width, height, radius, tint);
        } else {
            nvg.drawSkewRect(x, y, width, height, radius, tint);
        }
    }

    private static void drawShadow(NanoVGManager nvg, PhiHudShape shape, float x, float y,
            float width, float height, float radius, float scale, float[] shadowWidths) {
        if (shape == PhiHudShape.SKEWED) {
            NvgScope.pushShape(nvg, x, y, height);
            try {
                drawShadowOutlines(nvg, 0.0F, 0.0F, width, height, radius, scale,
                        shadowWidths);
            } finally {
                NvgScope.pop(nvg);
            }
            return;
        }
        drawShadowOutlines(nvg, x, y, width, height, radius, scale, shadowWidths);
    }

    private static void drawShadowOutlines(NanoVGManager nvg, float x, float y, float width,
            float height, float radius, float scale, float[] shadowWidths) {
        boolean rounded = radius > 0.0F;
        for (int index = 0; index < SHADOW_COLORS.length; index++) {
            float extension = shadowWidths[index] * scale;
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
