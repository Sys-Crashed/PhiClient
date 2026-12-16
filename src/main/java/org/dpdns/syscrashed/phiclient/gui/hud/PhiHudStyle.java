package org.dpdns.syscrashed.phiclient.gui.hud;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;

/**
 * Shared visual metrics and drawing helpers for built-in HUD elements (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>The HUD uses compact, semi-transparent dark rounded surfaces with high-contrast text and a
 * compact accent marker. All metrics are expressed at scale {@code 1.0} and multiplied by the
 * placement scale at draw time.</p>
 */
final class PhiHudStyle {

    static final int SURFACE_BACKGROUND = 0xD015171C;
    static final int TEXT_PRIMARY = 0xFFF5F7FA;
    static final int TEXT_DARK = 0xFF101317;
    static final int ACCENT = 0xFF5AD6C0;
    static final int KEY_BACKGROUND = 0xD015171C;
    static final int KEY_PRESSED_BACKGROUND = 0xFF5AD6C0;

    static final float FONT_SIZE = 12.0F;
    static final float PANEL_HEIGHT = 24.0F;
    static final float PANEL_PADDING_X = 10.0F;
    static final float PANEL_CORNER_RADIUS = 8.0F;
    static final float ACCENT_WIDTH = 3.0F;
    static final float ACCENT_HEIGHT = 12.0F;
    static final float ACCENT_GAP = 6.0F;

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
     * @param nvg  the active NanoVG facade.
     * @param text the text shown inside the panel.
     * @return the intrinsic panel width at scale {@code 1.0}.
     */
    static float panelWidth(NanoVGManager nvg, String text) {
        float textWidth = nvg.textWidth(text, FONT_SIZE, Fonts.REGULAR);
        return PANEL_PADDING_X * 2.0F + ACCENT_WIDTH + ACCENT_GAP + textWidth;
    }

    /**
     * Draws a compact text panel inside the supplied local rectangle.
     *
     * @param nvg    the active NanoVG facade.
     * @param x      the left coordinate.
     * @param y      the top coordinate.
     * @param width  the scaled width.
     * @param height the scaled height.
     * @param scale  the placement scale.
     * @param text   the text to draw.
     */
    static void drawTextPanel(NanoVGManager nvg, float x, float y, float width, float height,
            float scale, String text) {
        float radius = Math.min(PANEL_CORNER_RADIUS * scale, Math.min(width, height) * 0.5F);
        nvg.drawRoundedRect(x, y, width, height, radius, SURFACE_BACKGROUND);

        float accentWidth = ACCENT_WIDTH * scale;
        float accentHeight = ACCENT_HEIGHT * scale;
        float accentX = x + PANEL_PADDING_X * scale;
        float accentY = y + (height - accentHeight) * 0.5F;
        nvg.drawRoundedRect(accentX, accentY, accentWidth, accentHeight, accentWidth * 0.5F, ACCENT);

        float textX = accentX + (ACCENT_WIDTH + ACCENT_GAP) * scale;
        float fontSize = FONT_SIZE * scale;
        float textY = y + (height - fontSize) * 0.5F;
        nvg.drawText(text, textX, textY, TEXT_PRIMARY, fontSize, Fonts.REGULAR);
    }
}
