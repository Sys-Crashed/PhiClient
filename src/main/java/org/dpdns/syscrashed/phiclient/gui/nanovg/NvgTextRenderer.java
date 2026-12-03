package org.dpdns.syscrashed.phiclient.gui.nanovg;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Font;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.FontManager;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.lwjgl.BufferUtils;
import org.lwjgl.nanovg.NSVGImage;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoSVG;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.nanovg.NanoVGGL2;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.system.MemoryUtil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
/**
 * The text of the NanoVG layer
 * (package {@code org.dpdns.syscrashed.phiclient.gui.nanovg}).
 *
 * <p>Drawing a text, measuring it and shortening it to a given width. The measurement uses a
 * reused bounds buffer, so no native memory is allocated per frame.</p>
 */
public final class NvgTextRenderer {

    /** The lifecycle of the NanoVG context (it owns the handle). */
    private final NvgContextLifecycle lifecycle;

    /** The reusable color objects. */
    private final NvgColors colors;

    /** Reused text bounds buffer. */
    private final java.nio.FloatBuffer boundsBuffer = BufferUtils.createFloatBuffer(4);

    /**
     * @param lifecycle the lifecycle of the NanoVG context.
     * @param colors    the reusable color objects.
     */
    public NvgTextRenderer(NvgContextLifecycle lifecycle, NvgColors colors) {
        this.lifecycle = lifecycle;
        this.colors = colors;
    }
    /**
     * Draws a line of text. The coordinate is the text's top-left corner
     * ({@code NVG_ALIGN_LEFT | NVG_ALIGN_TOP}).
     */
    public void drawText(String text, float x, float y, int argb, float size, Font font) {
        if (text == null || text.isEmpty() || font == null || !font.isLoaded()) {
            return;
        }

        NanoVG.nvgFontFace(this.lifecycle.getContext(), font.getName());
        NanoVG.nvgFontSize(this.lifecycle.getContext(), size);
        NanoVG.nvgTextAlign(this.lifecycle.getContext(), NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_TOP);
        NanoVG.nvgFillColor(this.lifecycle.getContext(), this.colors.color(argb));
        NanoVG.nvgText(this.lifecycle.getContext(), x, y, text);
    }

    /**
     * Draws a line of text with an explicit alignment.
     *
     * @param text  the text to draw.
     * @param x     the anchor x.
     * @param y     the anchor y.
     * @param align the NanoVG alignment flags (for example {@code NVG_ALIGN_CENTER | NVG_ALIGN_MIDDLE}).
     * @param argb  the text color.
     * @param size  the font size.
     * @param font  the font to use.
     */
    public void drawTextAligned(String text, float x, float y, int align, int argb, float size, Font font) {
        if (text == null || text.isEmpty() || font == null || !font.isLoaded()) {
            return;
        }

        NanoVG.nvgFontFace(this.lifecycle.getContext(), font.getName());
        NanoVG.nvgFontSize(this.lifecycle.getContext(), size);
        NanoVG.nvgTextAlign(this.lifecycle.getContext(), align);
        NanoVG.nvgFillColor(this.lifecycle.getContext(), this.colors.color(argb));
        NanoVG.nvgText(this.lifecycle.getContext(), x, y, text);
    }

    /**
     * Draws a line of text centered on the given x position.
     *
     * @param text     the text to draw.
     * @param centerX  the horizontal center of the text.
     * @param y        the top y of the text.
     * @param argb     the text color.
     * @param size     the font size.
     * @param font     the font to use.
     */
    public void drawTextCentered(String text, float centerX, float y, int argb, float size, Font font) {
        drawTextAligned(text, centerX, y, NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_TOP, argb, size, font);
    }

    /**
     * @return the rendered pixel width of {@code text} at the given size.
     */
    public float textWidth(String text, float size, Font font) {
        if (text == null || text.isEmpty() || font == null || !font.isLoaded()) {
            return 0.0F;
        }

        NanoVG.nvgFontFace(this.lifecycle.getContext(), font.getName());
        NanoVG.nvgFontSize(this.lifecycle.getContext(), size);
        NanoVG.nvgTextBounds(this.lifecycle.getContext(), 0.0F, 0.0F, text, this.boundsBuffer);
        return this.boundsBuffer.get(2) - this.boundsBuffer.get(0);
    }

    /**
     * Shortens a text so that it fits into the given width.
     *
     * <p>Every text of the interface is limited to the width of its content column, so a long title can
     * never overflow the card it belongs to. A text that does not fit is cut and an ellipsis is
     * appended - the same behaviour the Soar client uses.</p>
     *
     * @param text     the text to shorten.
     * @param size     the font size.
     * @param font     the font to measure the text with.
     * @param maxWidth the maximum width of the result.
     * @return the shortened text (empty when nothing fits).
     */
    public String limitText(String text, float size, Font font, float maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0.0F) {
            return "";
        }

        if (textWidth(text, size, font) <= maxWidth) {
            return text;
        }

        String suffix = PhiI18n.get("ui.ellipsis");
        float suffixWidth = textWidth(suffix, size, font);

        if (suffixWidth > maxWidth) {
            return "";
        }

        // Binary search for the longest prefix that still fits together with the ellipsis.
        int low = 0;
        int high = text.length();

        while (low < high) {
            int middle = (low + high + 1) >>> 1;

            if (textWidth(text.substring(0, middle), size, font) + suffixWidth <= maxWidth) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }

        // Never cut inside a surrogate pair (the CJK translations are full of non-BMP handling
        // edge cases in UTF-16) and keep combining marks attached to their base character - a cut
        // before either would render as garbage/tofu.
        low = codepointBoundary(text, low);

        return text.substring(0, low) + suffix;
    }

    /**
     * Moves the cut index down to the closest safe boundary: the substring must not end inside a
     * surrogate pair and must not start with a combining mark (which would lose its base character).
     *
     * @param text the full text.
     * @param cut  the candidate cut index.
     * @return a safe cut index ({@code 0} when nothing qualifies).
     */
    private static int codepointBoundary(String text, int cut) {
        int index = cut;
        while (index > 0) {
            char current = text.charAt(index);
            boolean lowSurrogate = Character.isLowSurrogate(current);
            boolean combining = Character.getType(current) == Character.NON_SPACING_MARK
                    || Character.getType(current) == Character.COMBINING_SPACING_MARK;
            if (!lowSurrogate && !combining) {
                break;
            }
            index--;
        }
        return index;
    }
}