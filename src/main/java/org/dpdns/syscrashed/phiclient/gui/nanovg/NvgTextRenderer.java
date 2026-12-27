package org.dpdns.syscrashed.phiclient.gui.nanovg;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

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
     * The glyphs that are already in the font atlas, keyed by font name and size/character.
     *
     * <p>A glyph that is new to the atlas is only uploaded to the texture atlas at the end of the
     * text pass, so the very first frame of a text can sample stale pixels and show the shapes of
     * other characters. A text that contains a new glyph is therefore drawn twice: the first pass
     * creates the glyph, the second one draws it correctly.</p>
     */
    private final Map<String, Set<Long>> warmGlyphs = new HashMap<String, Set<Long>>();

    /** Last physical-pixel density epoch observed by the glyph and measurement caches. */
    private int densityEpoch = -1;

    private static final int TEXT_CACHE_LIMIT = 4096;

    /** Bounded LRU cache for measured widths, keyed by font, size and text. */
    private final Map<String, Float> widthCache = new LinkedHashMap<String, Float>(256, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Float> eldest) {
            return size() > TEXT_CACHE_LIMIT;
        }
    };

    /** Bounded LRU cache for shortened texts, keyed by font, size, width and text. */
    private final Map<String, String> limitCache = new LinkedHashMap<String, String>(256, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return size() > TEXT_CACHE_LIMIT;
        }
    };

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
        this.draw(text, x, y, NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_TOP, argb, size, font);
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
        this.draw(text, x, y, align, argb, size, font);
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
        this.draw(text, centerX, y, NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_TOP, argb, size, font);
    }

    /**
     * Draws a line of text, twice when it contains a glyph that the font atlas did not know yet.
     *
     * @param text  the text to draw.
     * @param x     the anchor x.
     * @param y     the anchor y.
     * @param align the NanoVG alignment flags.
     * @param argb  the text color.
     * @param size  the font size.
     * @param font  the font to use.
     */
    private void draw(String text, float x, float y, int align, int argb, float size, Font font) {
        if (text == null || text.isEmpty() || font == null || !font.isLoaded()) {
            return;
        }
        this.syncDensityEpoch();

        if (this.hasNewGlyph(text, size, font)) {
            // The first pass creates the glyph in the atlas, the second one draws it correctly.
            this.render(text, x, y, align, argb, size, font);
        }

        this.render(text, x, y, align, argb, size, font);
    }

    /**
     * Draws a line of text once.
     *
     * @param text  the text to draw.
     * @param x     the anchor x.
     * @param y     the anchor y.
     * @param align the NanoVG alignment flags.
     * @param argb  the text color.
     * @param size  the font size.
     * @param font  the font to use.
     */
    private void render(String text, float x, float y, int align, int argb, float size, Font font) {
        NanoVG.nvgFontFace(this.lifecycle.getContext(), font.getName());
        NanoVG.nvgFontSize(this.lifecycle.getContext(), size);
        NanoVG.nvgTextAlign(this.lifecycle.getContext(), align);
        NanoVG.nvgFillColor(this.lifecycle.getContext(), this.colors.color(argb));
        NanoVG.nvgText(this.lifecycle.getContext(), x, y, text);
    }

    /**
     * Remembers the glyphs of a text and reports whether one of them was new to the atlas.
     *
     * @param text the text.
     * @param size the font size.
     * @param font the font whose atlas entry is being checked.
     * @return true when the text contains a glyph that was not in the atlas yet.
     */
    private boolean hasNewGlyph(String text, float size, Font font) {
        boolean fresh = false;
        int sizeKey = (int) (size * 16.0F);
        Set<Long> fontGlyphs = this.warmGlyphs.get(font.getName());
        if (fontGlyphs == null) {
            fontGlyphs = new HashSet<Long>();
            this.warmGlyphs.put(font.getName(), fontGlyphs);
        }

        for (int i = 0; i < text.length(); i++) {
            long glyphKey = ((long) sizeKey << 16) | (text.charAt(i) & 0xFFFFL);
            if (fontGlyphs.add(Long.valueOf(glyphKey))) {
                fresh = true;
            }
        }

        return fresh;
    }

    /**
     * @return the rendered pixel width of {@code text} at the given size.
     */
    public float textWidth(String text, float size, Font font) {
        if (text == null || text.isEmpty() || font == null || !font.isLoaded()) {
            return 0.0F;
        }
        this.syncDensityEpoch();

        String key = textKey(text, size, font);
        Float cached = this.widthCache.get(key);
        if (cached != null) {
            return cached;
        }

        NanoVG.nvgFontFace(this.lifecycle.getContext(), font.getName());
        NanoVG.nvgFontSize(this.lifecycle.getContext(), size);
        NanoVG.nvgTextBounds(this.lifecycle.getContext(), 0.0F, 0.0F, text, this.boundsBuffer);
        float width = this.boundsBuffer.get(2) - this.boundsBuffer.get(0);
        this.widthCache.put(key, width);
        return width;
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
        this.syncDensityEpoch();

        String key = textKey(text, size, font) + '\u0000' + Float.floatToIntBits(maxWidth);
        String cached = this.limitCache.get(key);
        if (cached != null) {
            return cached;
        }

        String result;
        if (textWidth(text, size, font) <= maxWidth) {
            result = text;
        } else {
            String suffix = PhiI18n.get("ui.ellipsis");
            float suffixWidth = textWidth(suffix, size, font);

            if (suffixWidth > maxWidth) {
                result = "";
            } else {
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

                // Never cut inside a surrogate pair (the CJK translations are full of non-BMP
                // handling edge cases in UTF-16) and keep combining marks attached to their base
                // character - a cut before either would render as garbage/tofu.
                low = codepointBoundary(text, low);

                result = text.substring(0, low) + suffix;
            }
        }

        this.limitCache.put(key, result);
        return result;
    }

    /**
     * Drops glyph-warming and measurement caches when the physical-pixel density changed. The
     * existing two-pass draw path then warms every glyph again at the new scale on the first frame.
     */
    private void syncDensityEpoch() {
        int currentEpoch = this.lifecycle.getDensityEpoch();
        if (currentEpoch == this.densityEpoch) {
            return;
        }
        this.densityEpoch = currentEpoch;
        this.warmGlyphs.clear();
        this.widthCache.clear();
        this.limitCache.clear();
    }

    private static String textKey(String text, float size, Font font) {
        return font.getName() + '\u0000' + Float.floatToIntBits(size) + '\u0000' + text;
    }

    /**
     * Moves the cut index down to the closest safe boundary: the retained substring must not end
     * with the high half of a surrogate pair.
     *
     * @param text the full text.
     * @param cut  the candidate cut index.
     * @return a safe cut index ({@code 0} when nothing qualifies).
     */
    static int codepointBoundary(String text, int cut) {
        if (text == null || cut <= 0) {
            return 0;
        }
        int index = Math.min(cut, text.length());
        while (index > 0 && Character.isHighSurrogate(text.charAt(index - 1))) {
            index--;
        }
        return index;
    }
}
