package org.dpdns.syscrashed.phiclient.gui.util;

import java.util.List;

/**
 * Package-level checks for width-aware text wrapping
 * (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 */
public final class TextWrapCheck {

    private TextWrapCheck() {
    }

    /**
     * Verifies that Latin, Chinese and Japanese text wraps instead of being truncated, that explicit
     * line breaks are preserved and that surrogate pairs remain intact.
     *
     * @return true when every wrapping invariant holds.
     */
    public static boolean run() {
        PhiTextWrap.WidthMeasure measure = new ApproximateWidth();
        String chinese = "释放 SVG 光栅化器并限制渲染、文本与图片缓存，避免原生内存持续增长";
        String japanese = "タイトル IAC とアカウント一覧に滑らかな Microsoft スキンヘッドを追加し、"
                + "外側へ広がる 3D レイヤーと 3D スキンの角丸無効化に対応";
        String english = "Moved media probes and title background scans off the client thread "
                + "with bounded timeouts";

        List<String> chineseLines = PhiTextWrap.wrap(chinese, 14.0F, measure);
        List<String> japaneseLines = PhiTextWrap.wrap(japanese, 16.0F, measure);
        List<String> englishLines = PhiTextWrap.wrap(english, 16.0F, measure);
        List<String> paragraphs = PhiTextWrap.wrap("第一行\n第二行", 20.0F, measure);
        List<String> emojiLines = PhiTextWrap.wrap("甲乙\uD83D\uDE00丙", 4.0F, measure);

        return fits(chineseLines, 14.0F, measure)
                && preservesText(chineseLines, chinese)
                && japaneseLines.size() > 3
                && fits(japaneseLines, 16.0F, measure)
                && preservesText(japaneseLines, japanese)
                && englishLines.size() > 3
                && fits(englishLines, 16.0F, measure)
                && preservesText(englishLines, english)
                && paragraphs.size() == 2
                && "第一行".equals(paragraphs.get(0))
                && "第二行".equals(paragraphs.get(1))
                && preservesText(emojiLines, "甲乙\uD83D\uDE00丙");
    }

    private static boolean fits(List<String> lines, float width, PhiTextWrap.WidthMeasure measure) {
        if (lines.isEmpty()) {
            return false;
        }

        for (String line : lines) {
            if (line.isEmpty() || line.indexOf('\u2026') >= 0
                    || measure.measure(line) > width) {
                return false;
            }
        }
        return true;
    }

    private static boolean preservesText(List<String> lines, String original) {
        StringBuilder joined = new StringBuilder();
        for (String line : lines) {
            joined.append(line);
        }
        return compact(joined.toString()).equals(compact(original));
    }

    private static String compact(String text) {
        StringBuilder result = new StringBuilder(text.length());
        int index = 0;
        while (index < text.length()) {
            int codePoint = text.codePointAt(index);
            if (!Character.isWhitespace(codePoint)) {
                result.appendCodePoint(codePoint);
            }
            index += Character.charCount(codePoint);
        }
        return result.toString();
    }

    private static final class ApproximateWidth implements PhiTextWrap.WidthMeasure {

        @Override
        public float measure(String text) {
            float width = 0.0F;
            int index = 0;
            while (index < text.length()) {
                int codePoint = text.codePointAt(index);
                width += isWide(codePoint) ? 2.0F : 1.0F;
                index += Character.charCount(codePoint);
            }
            return width;
        }

        private static boolean isWide(int codePoint) {
            return (codePoint >= 0x2E80 && codePoint <= 0x9FFF)
                    || (codePoint >= 0x3040 && codePoint <= 0x30FF)
                    || (codePoint >= 0xFF00 && codePoint <= 0xFFEF);
        }
    }
}
