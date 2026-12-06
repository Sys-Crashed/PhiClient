package org.dpdns.syscrashed.phiclient.gui.util;

/**
 * The editing state of a single line text field
 * (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 *
 * <p>The state owns the text, the caret and the horizontal viewport. A text field must never cut
 * the tail of its text with an ellipsis while the user is typing: the content scrolls instead, so
 * the caret always stays visible and the text on both sides of it can be read. {@link #window} is
 * the single place that decides which part of the text is shown, and {@link #caretAt} maps a click
 * back to a caret position, so every field behaves the same way.</p>
 *
 * <p>The class is deliberately independent of NanoVG: the width of a text is supplied by a
 * {@link WidthMeter}, which lets the state be checked with a plain monospace meter.</p>
 */
public final class TextInputState {

    /**
     * Measures the width of a text in the font of the field.
     */
    public interface WidthMeter {

        /**
         * @param text the text to measure.
         * @return the width of the text.
         */
        float width(String text);
    }

    /**
     * The part of the text that is visible in the field for one frame.
     */
    public static final class Window {

        private final String text;
        private final int start;
        private final int caret;

        private Window(String text, int start, int caret) {
            this.text = text;
            this.start = start;
            this.caret = caret;
        }

        /**
         * @return the visible text.
         */
        public String text() {
            return this.text;
        }

        /**
         * @return the index of the first visible character in the full text.
         */
        public int start() {
            return this.start;
        }

        /**
         * @return the index of the caret inside the visible text.
         */
        public int caret() {
            return this.caret;
        }
    }

    private final StringBuilder text = new StringBuilder();

    private int caret;

    /**
     * @return the full text.
     */
    public String text() {
        return this.text.toString();
    }

    /**
     * @return the number of characters in the text.
     */
    public int length() {
        return this.text.length();
    }

    /**
     * @return the caret position (0 = before the first character, {@link #length()} = at the end).
     */
    public int caret() {
        return this.caret;
    }

    /**
     * Replaces the text and moves the caret to its end.
     *
     * @param value the new text, may be {@code null}.
     */
    public void setText(String value) {
        this.text.setLength(0);

        if (value != null) {
            this.text.append(value);
        }

        this.caret = this.text.length();
    }

    /**
     * Inserts a character at the caret and advances the caret.
     *
     * @param character the character to insert.
     */
    public void insert(char character) {
        this.text.insert(this.caret, character);
        this.caret++;
    }

    /**
     * Deletes the character before the caret.
     *
     * @return true when a character was deleted.
     */
    public boolean backspace() {
        if (this.caret <= 0) {
            return false;
        }

        this.text.deleteCharAt(--this.caret);
        return true;
    }

    /**
     * Deletes the character at the caret.
     *
     * @return true when a character was deleted.
     */
    public boolean delete() {
        if (this.caret >= this.text.length()) {
            return false;
        }

        this.text.deleteCharAt(this.caret);
        return true;
    }

    /**
     * Moves the caret one character to the left.
     *
     * @return true when the caret moved.
     */
    public boolean moveLeft() {
        if (this.caret <= 0) {
            return false;
        }

        this.caret--;
        return true;
    }

    /**
     * Moves the caret one character to the right.
     *
     * @return true when the caret moved.
     */
    public boolean moveRight() {
        if (this.caret >= this.text.length()) {
            return false;
        }

        this.caret++;
        return true;
    }

    /**
     * Moves the caret to the start of the text.
     */
    public void moveHome() {
        this.caret = 0;
    }

    /**
     * Moves the caret to the end of the text.
     */
    public void moveEnd() {
        this.caret = this.text.length();
    }

    /**
     * Moves the caret to an absolute position, clamped to the text.
     *
     * @param index the requested caret position.
     */
    public void setCaret(int index) {
        this.caret = Math.max(0, Math.min(this.text.length(), index));
    }

    /**
     * @param meter    the meter of the current font.
     * @param maxWidth the width of the text area.
     * @return the visible part of the text for this frame.
     */
    public Window window(WidthMeter meter, float maxWidth) {
        int length = this.text.length();

        if (length == 0) {
            return new Window("", 0, 0);
        }

        if (maxWidth <= 0.0F) {
            return new Window("", this.caret, 0);
        }

        // The viewport starts as far to the left as possible while the prefix up to the caret still
        // fits. The width of a prefix grows with its start moving left, so the first fitting start
        // is found with a binary search.
        int start = 0;

        if (this.caret > 0) {
            int low = 0;
            int high = this.caret;

            while (low < high) {
                int middle = (low + high) >>> 1;

                if (meter.width(this.text.substring(middle, this.caret)) <= maxWidth) {
                    high = middle;
                } else {
                    low = middle + 1;
                }
            }

            start = low;
        }

        // Then the window is filled to the right as far as it fits, so the text after the caret is
        // still readable while the caret is not at the end.
        int end = Math.max(this.caret, start);
        int low = end;
        int high = length;

        while (low < high) {
            int middle = (low + high + 1) >>> 1;

            if (meter.width(this.text.substring(start, middle)) <= maxWidth) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }

        end = low;

        return new Window(this.text.substring(start, end), start, this.caret - start);
    }

    /**
     * @param meter  the meter of the current font.
     * @param localX the x of the click relative to the left edge of the text.
     * @param window the window that is currently drawn.
     * @return the caret position that belongs to the click.
     */
    public int caretAt(WidthMeter meter, float localX, Window window) {
        if (localX <= 0.0F) {
            return window.start();
        }

        String visible = window.text();
        float previous = 0.0F;

        for (int i = 1; i <= visible.length(); i++) {
            float width = meter.width(visible.substring(0, i));

            if (localX < (previous + width) * 0.5F) {
                return window.start() + i - 1;
            }

            previous = width;
        }

        return window.start() + visible.length();
    }
}
