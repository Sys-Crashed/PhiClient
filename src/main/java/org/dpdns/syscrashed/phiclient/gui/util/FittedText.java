package org.dpdns.syscrashed.phiclient.gui.util;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Font;

/**
 * Draws a text that is shortened to the width of its column
 * (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 *
 * <p>Every text of the interface lives in a column whose width is derived from the slanted shape it
 * belongs to (see {@link org.dpdns.syscrashed.phiclient.gui.layout.SkewedRect}). A text that is wider
 * than its column has to be shortened, otherwise it would overlap the next column. The shortening itself
 * is implemented by {@link NanoVGManager#limitText(String, float, Font, float)}, which is an O(n)
 * truncation that does not allocate when the text fits.</p>
 *
 * <p>This helper bundles the two steps that always belong together - {@code limitText} and
 * {@code drawText} - so that a call site cannot forget the truncation, and so that the font and the
 * maximum width are passed in a single, consistent order.</p>
 */
public final class FittedText {

    private FittedText() {
    }

    /**
     * Draws a text, shortened to {@code maxWidth} if it does not fit.
     *
     * @param nvg      the NanoVG drawing context.
     * @param text     the text to draw.
     * @param x        the left x of the text.
     * @param y        the baseline y of the text.
     * @param maxWidth the maximum width of the column.
     * @param argb     the color of the text.
     * @param size     the font size.
     * @param font     the font.
     */
    public static void draw(NanoVGManager nvg, String text, float x, float y, float maxWidth,
            int argb, float size, Font font) {
        if (nvg == null || text == null || text.isEmpty()) {
            return;
        }

        nvg.drawText(nvg.limitText(text, size, font, maxWidth), x, y, argb, size, font);
    }

    /**
     * Draws an aligned text, shortened to {@code maxWidth} if it does not fit.
     *
     * @param nvg      the NanoVG drawing context.
     * @param text     the text to draw.
     * @param x        the anchor x of the text.
     * @param y        the baseline y of the text.
     * @param maxWidth the maximum width of the column.
     * @param align    the NanoVG alignment flags.
     * @param argb     the color of the text.
     * @param size     the font size.
     * @param font     the font.
     */
    public static void drawAligned(NanoVGManager nvg, String text, float x, float y, float maxWidth,
            int align, int argb, float size, Font font) {
        if (nvg == null || text == null || text.isEmpty()) {
            return;
        }

        nvg.drawTextAligned(nvg.limitText(text, size, font, maxWidth), x, y, align, argb, size, font);
    }

    /**
     * Shortens a text to {@code maxWidth}.
     *
     * @param nvg      the NanoVG drawing context.
     * @param text     the text.
     * @param size     the font size.
     * @param font     the font.
     * @param maxWidth the maximum width of the column.
     * @return the shortened text (the input itself when it already fits).
     */
    public static String limit(NanoVGManager nvg, String text, float size, Font font, float maxWidth) {
        if (nvg == null) {
            return text;
        }

        return nvg.limitText(text, size, font, maxWidth);
    }
}
