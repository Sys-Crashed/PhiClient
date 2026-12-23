package org.dpdns.syscrashed.phiclient.gui.nanovg;

/**
 * Package-level checks for UTF-16 truncation boundaries
 * (package {@code org.dpdns.syscrashed.phiclient.gui.nanovg}).
 */
public final class TextBoundaryCheck {

    private TextBoundaryCheck() {
    }

    /**
     * Verifies existing boundaries, surrogate pairs and the end-of-string edge.
     *
     * @return true when every boundary is safe.
     */
    public static boolean run() {
        String emoji = "A\uD83D\uDE00B";
        String combining = "e\u0301x";
        return NvgTextRenderer.codepointBoundary("abc", 3) == 3
                && NvgTextRenderer.codepointBoundary(emoji, emoji.length()) == emoji.length()
                && NvgTextRenderer.codepointBoundary(emoji, 2) == 1
                && NvgTextRenderer.codepointBoundary(combining, 1) == 1
                && NvgTextRenderer.codepointBoundary(null, 2) == 0;
    }
}
