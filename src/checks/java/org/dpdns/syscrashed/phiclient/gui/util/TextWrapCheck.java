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
     * line breaks are preserved, that Latin words stay intact and that CJK line-start and line-end
     * punctuation rules are respected.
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
                && preservesText(emojiLines, "甲乙\uD83D\uDE00丙")
                && mixedWordsStayIntact(measure)
                && avoidsForbiddenLineStarts(measure)
                && avoidsForbiddenLineEnds(measure);
    }

    private static boolean mixedWordsStayIntact(PhiTextWrap.WidthMeasure measure) {
        String text = "加固 NanoVG 裁剪与异常帧清理、字体上下文、Unicode 文本边界、"
                + "IME 焦点与原生缓冲区复用";
        String[] words = {"NanoVG", "Unicode", "IME"};
        for (int width = 10; width <= 24; width++) {
            List<String> lines = PhiTextWrap.wrap(text, width, measure);
            if (!fits(lines, width, measure) || !preservesText(lines, text)) {
                return false;
            }
            for (String word : words) {
                if (!containsWord(lines, word)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean avoidsForbiddenLineStarts(PhiTextWrap.WidthMeasure measure) {
        String chinese = "统一页面转场、将按压反馈改为连续曲线，并清理 Hub 监听器、"
                + "生命周期顺序与启动器 JVM 参数";
        String japanese = "タイトル IAC とアカウント一覧に滑らかな Microsoft スキンヘッドを追加し、"
                + "外側へ広がる 3D レイヤーと 3D スキンの角丸無効化に対応";
        for (int width = 10; width <= 24; width++) {
            if (!avoidsForbiddenStarts(PhiTextWrap.wrap(chinese, width, measure))
                    || !avoidsForbiddenStarts(PhiTextWrap.wrap(japanese, width, measure))) {
                return false;
            }
        }
        return true;
    }

    private static boolean avoidsForbiddenLineEnds(PhiTextWrap.WidthMeasure measure) {
        String text = "测试（括号）和「引用」以及《标题》文本";
        for (int width = 8; width <= 24; width++) {
            List<String> lines = PhiTextWrap.wrap(text, width, measure);
            if (!preservesText(lines, text)) {
                return false;
            }
            for (String line : lines) {
                int codePoint = line.codePointBefore(line.length());
                if ("（〔［｛〈《「『【".indexOf(codePoint) >= 0) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean avoidsForbiddenStarts(List<String> lines) {
        String forbidden = "、。，．・：；？！）〕］｝〉》」』】"
                + "ぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮヵヶー";
        for (String line : lines) {
            if (forbidden.indexOf(line.codePointAt(0)) >= 0) {
                return false;
            }
        }
        return true;
    }

    private static boolean containsWord(List<String> lines, String word) {
        for (String line : lines) {
            if (line.contains(word)) {
                return true;
            }
        }
        return false;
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
