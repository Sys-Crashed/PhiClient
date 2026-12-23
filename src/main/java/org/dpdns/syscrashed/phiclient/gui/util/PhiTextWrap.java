package org.dpdns.syscrashed.phiclient.gui.util;

import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Font;

/**
 * Width-aware line wrapping for compact UI labels and modal text
 * (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 *
 * <p>Latin text prefers the last whitespace boundary of a line, while CJK text without spaces falls
 * back to character boundaries. Explicit line breaks are preserved.</p>
 */
public final class PhiTextWrap {

    private PhiTextWrap() {
    }

    /**
     * Wraps text into lines that fit the requested width.
     *
     * @param nvg      NanoVG drawing context.
     * @param text     source text.
     * @param size     font size.
     * @param font     font.
     * @param maxWidth maximum line width.
     * @return wrapped lines; never {@code null}.
     */
    public static List<String> wrap(NanoVGManager nvg, String text, float size, Font font,
                                    float maxWidth) {
        if (nvg == null) {
            return new ArrayList<String>();
        }

        final float resolvedSize = size;
        final Font resolvedFont = font;
        return wrap(text, maxWidth, new WidthMeasure() {
            @Override
            public float measure(String value) {
                return nvg.textWidth(value, resolvedSize, resolvedFont);
            }
        });
    }

    /**
     * Wraps text using an explicit width function so the line-breaking logic can be checked without
     * a live NanoVG context.
     *
     * @param text       source text.
     * @param maxWidth   maximum line width.
     * @param widthMeasure function returning the measured width of a string.
     * @return wrapped lines; never {@code null}.
     */
    static List<String> wrap(String text, float maxWidth, WidthMeasure widthMeasure) {
        List<String> lines = new ArrayList<String>();
        if (text == null || text.isEmpty() || widthMeasure == null) {
            return lines;
        }

        float width = Math.max(1.0F, maxWidth);
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        String[] paragraphs = normalized.split("\n", -1);
        for (String paragraph : paragraphs) {
            wrapParagraph(lines, paragraph, widthMeasure, width);
        }
        return lines;
    }

    private static void wrapParagraph(List<String> lines, String paragraph,
                                      WidthMeasure widthMeasure, float maxWidth) {
        if (paragraph.isEmpty()) {
            lines.add("");
            return;
        }

        StringBuilder line = new StringBuilder();
        int index = 0;
        while (index < paragraph.length()) {
            int codePoint = paragraph.codePointAt(index);
            index += Character.charCount(codePoint);
            String glyph = new String(Character.toChars(codePoint));

            if (Character.isWhitespace(codePoint)) {
                if (line.length() == 0) {
                    continue;
                }
                if (widthMeasure.measure(line.toString() + " ") <= maxWidth) {
                    line.append(' ');
                } else {
                    addTrimmed(lines, line.toString());
                    line.setLength(0);
                }
                continue;
            }

            String candidate = line.toString() + glyph;
            if (line.length() > 0 && widthMeasure.measure(candidate) > maxWidth) {
                int breakIndex = line.lastIndexOf(" ");
                if (breakIndex > 0) {
                    String before = line.substring(0, breakIndex).trim();
                    String after = line.substring(breakIndex + 1).trim();
                    addTrimmed(lines, before);
                    line.setLength(0);
                    if (!after.isEmpty()) {
                        line.append(after);
                    }
                } else {
                    addTrimmed(lines, line.toString());
                    line.setLength(0);
                }
            }
            if (line.length() > 0
                    && widthMeasure.measure(line.toString() + glyph) > maxWidth) {
                addTrimmed(lines, line.toString());
                line.setLength(0);
            }
            line.append(glyph);
        }
        if (line.length() > 0) {
            addTrimmed(lines, line.toString());
        }
    }

    private static void addTrimmed(List<String> lines, String line) {
        String trimmed = line.trim();
        if (!trimmed.isEmpty()) {
            lines.add(trimmed);
        }
    }

    /**
     * Measures the display width of a candidate line.
     */
    interface WidthMeasure {

        /**
         * @param text text to measure.
         * @return the display width of the text.
         */
        float measure(String text);
    }
}
