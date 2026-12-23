package org.dpdns.syscrashed.phiclient.gui.util;

import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Font;

/**
 * Width-aware line wrapping for compact UI labels and modal text
 * (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 *
 * <p>Latin runs stay together as words, while CJK text is wrapped at code-point boundaries. A
 * compact set of CJK line-start and line-end prohibitions keeps closing punctuation and small kana
 * off the start of a line and opening punctuation off the end. A word wider than the column is
 * split only as a last resort. Explicit line breaks are preserved.</p>
 */
public final class PhiTextWrap {

    /** Opening brackets and quotes that must stay with the following content. */
    private static final String OPENING_PUNCTUATION =
            "([{‘“〈《「『【〔〖〘〚（［｛｟";

    /** Closing punctuation and Japanese small kana that must stay on the previous line. */
    private static final String CLOSING_PUNCTUATION =
            "!%),.:;?]}—―’”‥…、。々〆〉》」』】〕〗〙〛〜"
                    + "ぁぃぅぇぉっゃゅょゎゝゞァィゥェォッャュョヮヵヶ・ーヽヾ"
                    + "！），．：；？］｝～｠";

    /** A whitespace separator between content tokens. */
    private static final int TOKEN_SPACE = 0;

    /** An opening bracket or quote that must stay with the following content. */
    private static final int TOKEN_OPENING = 1;

    /** A closing punctuation mark or small kana that must stay with the preceding content. */
    private static final int TOKEN_CLOSING = 2;

    /** A word or a single CJK code point that offers a line-break opportunity. */
    private static final int TOKEN_TEXT = 3;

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

        List<Token> tokens = tokenize(paragraph);
        List<Cluster> clusters = cluster(tokens);
        StringBuilder line = new StringBuilder();
        boolean pendingSpace = false;

        for (Cluster cluster : clusters) {
            if (cluster.space) {
                if (line.length() > 0) {
                    pendingSpace = true;
                }
                continue;
            }

            String text = cluster.text.toString();
            if (line.length() > 0) {
                String candidate = line.toString() + (pendingSpace ? " " : "") + text;
                if (widthMeasure.measure(candidate) <= maxWidth) {
                    if (pendingSpace) {
                        line.append(' ');
                    }
                    line.append(text);
                    pendingSpace = false;
                    continue;
                } else {
                    addTrimmed(lines, line.toString());
                    line.setLength(0);
                    pendingSpace = false;
                }
            }

            appendCluster(lines, line, text, maxWidth, widthMeasure);
        }
        if (line.length() > 0) {
            addTrimmed(lines, line.toString());
        }
    }

    private static List<Token> tokenize(String paragraph) {
        List<Token> tokens = new ArrayList<Token>();
        int index = 0;
        while (index < paragraph.length()) {
            int codePoint = paragraph.codePointAt(index);
            int charCount = Character.charCount(codePoint);

            if (Character.isWhitespace(codePoint)) {
                while (index < paragraph.length()) {
                    int whitespace = paragraph.codePointAt(index);
                    if (!Character.isWhitespace(whitespace)) {
                        break;
                    }
                    index += Character.charCount(whitespace);
                }
                tokens.add(new Token(TOKEN_SPACE, " "));
                continue;
            }

            if (isCjkRelated(codePoint)) {
                if (isOpeningPunctuation(codePoint)) {
                    tokens.add(new Token(TOKEN_OPENING,
                            paragraph.substring(index, index + charCount)));
                } else if (isClosingPunctuation(codePoint)) {
                    tokens.add(new Token(TOKEN_CLOSING,
                            paragraph.substring(index, index + charCount)));
                } else {
                    tokens.add(new Token(TOKEN_TEXT,
                            paragraph.substring(index, index + charCount)));
                }
                index += charCount;
                continue;
            }

            int runStart = index;
            index += charCount;
            while (index < paragraph.length()) {
                int next = paragraph.codePointAt(index);
                if (Character.isWhitespace(next) || isCjkRelated(next)) {
                    break;
                }
                index += Character.charCount(next);
            }
            appendNonCjkRun(tokens, paragraph.substring(runStart, index));
        }
        return tokens;
    }

    private static void appendNonCjkRun(List<Token> tokens, String run) {
        boolean punctuationOnly = true;
        int index = 0;
        while (index < run.length()) {
            int codePoint = run.codePointAt(index);
            if (!isOpeningPunctuation(codePoint) && !isClosingPunctuation(codePoint)) {
                punctuationOnly = false;
                break;
            }
            index += Character.charCount(codePoint);
        }

        if (!punctuationOnly) {
            tokens.add(new Token(TOKEN_TEXT, run));
            return;
        }

        index = 0;
        while (index < run.length()) {
            int codePoint = run.codePointAt(index);
            int charCount = Character.charCount(codePoint);
            int type = isOpeningPunctuation(codePoint) ? TOKEN_OPENING : TOKEN_CLOSING;
            tokens.add(new Token(type, run.substring(index, index + charCount)));
            index += charCount;
        }
    }

    private static List<Cluster> cluster(List<Token> tokens) {
        List<Cluster> clusters = new ArrayList<Cluster>();
        StringBuilder pendingOpening = new StringBuilder();

        for (Token token : tokens) {
            if (token.type == TOKEN_SPACE) {
                if (pendingOpening.length() > 0) {
                    if (pendingOpening.charAt(pendingOpening.length() - 1) != ' ') {
                        pendingOpening.append(' ');
                    }
                } else if (!clusters.isEmpty() && !clusters.get(clusters.size() - 1).space) {
                    clusters.add(new Cluster(" ", true));
                }
                continue;
            }

            if (token.type == TOKEN_OPENING) {
                pendingOpening.append(token.text);
                continue;
            }

            if (token.type == TOKEN_CLOSING) {
                if (pendingOpening.length() > 0) {
                    pendingOpening.append(token.text);
                    clusters.add(new Cluster(pendingOpening.toString(), false));
                    pendingOpening.setLength(0);
                } else if (!clusters.isEmpty()) {
                    int lastIndex = clusters.size() - 1;
                    if (clusters.get(lastIndex).space && lastIndex > 0) {
                        clusters.remove(lastIndex);
                        lastIndex--;
                    }
                    if (clusters.get(lastIndex).space) {
                        clusters.add(new Cluster(token.text, false));
                    } else {
                        clusters.get(lastIndex).text.append(token.text);
                    }
                } else {
                    clusters.add(new Cluster(token.text, false));
                }
                continue;
            }

            if (pendingOpening.length() > 0) {
                pendingOpening.append(token.text);
                clusters.add(new Cluster(pendingOpening.toString(), false));
                pendingOpening.setLength(0);
            } else {
                clusters.add(new Cluster(token.text, false));
            }
        }

        if (pendingOpening.length() > 0) {
            clusters.add(new Cluster(pendingOpening.toString(), false));
        }
        return clusters;
    }

    private static void appendCluster(List<String> lines, StringBuilder line, String text,
                                      float maxWidth, WidthMeasure widthMeasure) {
        if (widthMeasure.measure(text) <= maxWidth) {
            line.append(text);
            return;
        }

        List<String> chunks = splitOversizedCluster(text, maxWidth, widthMeasure);
        for (int i = 0; i < chunks.size() - 1; i++) {
            addTrimmed(lines, chunks.get(i));
        }
        if (!chunks.isEmpty()) {
            line.append(chunks.get(chunks.size() - 1));
        }
    }

    private static List<String> splitOversizedCluster(String text, float maxWidth,
                                                      WidthMeasure widthMeasure) {
        List<String> chunks = new ArrayList<String>();
        StringBuilder chunk = new StringBuilder();
        int index = 0;

        while (index < text.length()) {
            int codePoint = text.codePointAt(index);
            int charCount = Character.charCount(codePoint);
            String glyph = text.substring(index, index + charCount);

            if (chunk.length() == 0) {
                chunk.append(glyph);
                index += charCount;
                continue;
            }

            String candidate = chunk.toString() + glyph;
            if (widthMeasure.measure(candidate) <= maxWidth) {
                chunk.append(glyph);
                index += charCount;
                continue;
            }

            int moveStart = previousCodePointStart(chunk, chunk.length());
            int previousCodePoint = chunk.codePointAt(moveStart);

            if (isClosingPunctuation(codePoint) || isCombiningMark(codePoint)) {
                if (moveStart > 0) {
                    String moved = chunk.substring(moveStart);
                    chunk.setLength(moveStart);
                    chunks.add(chunk.toString());
                    chunk.setLength(0);
                    chunk.append(moved);
                }
                chunk.append(glyph);
            } else if (isOpeningPunctuation(previousCodePoint) && moveStart > 0) {
                String moved = chunk.substring(moveStart);
                chunk.setLength(moveStart);
                chunks.add(chunk.toString());
                chunk.setLength(0);
                chunk.append(moved).append(glyph);
            } else if (isOpeningPunctuation(previousCodePoint)) {
                chunk.append(glyph);
            } else {
                chunks.add(chunk.toString());
                chunk.setLength(0);
                chunk.append(glyph);
            }
            index += charCount;
        }

        if (chunk.length() > 0) {
            chunks.add(chunk.toString());
        }
        return chunks;
    }

    private static int previousCodePointStart(CharSequence text, int end) {
        if (end <= 0) {
            return 0;
        }
        int start = end - 1;
        if (Character.isLowSurrogate(text.charAt(start))
                && start > 0
                && Character.isHighSurrogate(text.charAt(start - 1))) {
            start--;
        }
        return start;
    }

    private static boolean isCjkRelated(int codePoint) {
        return (codePoint >= 0x2E80 && codePoint <= 0xA4CF)
                || (codePoint >= 0xAC00 && codePoint <= 0xD7AF)
                || (codePoint >= 0xF900 && codePoint <= 0xFAFF)
                || (codePoint >= 0xFF00 && codePoint <= 0xFFEF)
                || (codePoint >= 0x20000 && codePoint <= 0x2FA1F);
    }

    private static boolean isOpeningPunctuation(int codePoint) {
        return OPENING_PUNCTUATION.indexOf(codePoint) >= 0;
    }

    private static boolean isClosingPunctuation(int codePoint) {
        return CLOSING_PUNCTUATION.indexOf(codePoint) >= 0;
    }

    private static boolean isCombiningMark(int codePoint) {
        int type = Character.getType(codePoint);
        return type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK;
    }

    private static void addTrimmed(List<String> lines, String line) {
        String trimmed = line.trim();
        if (!trimmed.isEmpty()) {
            lines.add(trimmed);
        }
    }

    /**
     * One lexical unit before line-start and line-end constraints are applied.
     */
    private static final class Token {

        private final int type;
        private final String text;

        private Token(int type, String text) {
            this.type = type;
            this.text = text;
        }
    }

    /**
     * An inseparable run of text joined with its adjacent prohibited punctuation.
     */
    private static final class Cluster {

        private final StringBuilder text;
        private final boolean space;

        private Cluster(String text, boolean space) {
            this.text = new StringBuilder(text);
            this.space = space;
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
