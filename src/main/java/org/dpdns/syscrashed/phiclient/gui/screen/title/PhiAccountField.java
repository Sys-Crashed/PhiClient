package org.dpdns.syscrashed.phiclient.gui.screen.title;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.TextInputState;
import org.dpdns.syscrashed.phiclient.platform.win32.Win32ImeBridge;
import org.lwjgl.input.Keyboard;

/**
 * The name input of the account panel of the title screen (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.title}).
 *
 * <p>The field is a plain axis aligned rectangle with a fixed pixel layout. The title screen is
 * drawn in absolute pixels, so the field never derives its size from the UI scale and it is a
 * separate class instead of a reuse of {@code PhiSearchField}: that one follows the slanted shape
 * language of the hub and scales with the window, and both are wrong for a panel that sits on the
 * title screen.</p>
 *
 * <p>Editing follows a normal single line field: printable characters are inserted at the caret
 * (a CJK name arrives through the IME of the operating system), backspace and delete remove around
 * it, the arrow keys, home and end move it and a click places it. When the name is wider than the
 * field, the content scrolls horizontally instead of cutting the tail with an ellipsis. Return
 * submits the text and escape releases the focus. The caret is reported to the IME bridge, so the
 * candidate window of the operating system follows the text; without that report a Chinese name
 * could not be typed at all.</p>
 *
 * <p>Losing the focus does <em>not</em> submit the text: only the return key and the add button
 * of the panel create an account, so a stray click in the panel never invents one.</p>
 */
public final class PhiAccountField {

    /** Receives the text after every edit. */
    public interface ChangeListener {

        /**
         * @param text the current text of the field.
         */
        void onChanged(String text);
    }

    /** Receives the text when the editing ends with the return key. */
    public interface SubmitListener {

        /**
         * @param text the text of the field at the moment of the submission.
         */
        void onSubmit(String text);
    }

    /** Corner radius of the field. */
    private static final float RADIUS = 6.0F;

    /** Size of the text of the field. */
    private static final float TEXT_SIZE = 9.5F;

    /** Distance between the edge of the field and its text. */
    private static final float PADDING = 8.0F;

    /** How long the focus takes to arrive (milliseconds). */
    private static final float FOCUS_IN = 120.0F;

    /** How long the focus takes to leave (milliseconds). */
    private static final float FOCUS_OUT = 200.0F;

    /** The left edge of the field. */
    private float x;

    /** The top edge of the field. */
    private float y;

    /** The width of the field. */
    private float width;

    /** The height of the field. */
    private float height;

    /** The text and the caret of the field. */
    private final TextInputState input = new TextInputState();

    /** The text shown while the field is empty. */
    private String placeholder = "";

    /** The change callback. */
    private ChangeListener changeListener;

    /** The submit callback. */
    private SubmitListener submitListener;

    /** Whether the field owns the keyboard. */
    private boolean focused;

    /** The focus progress (0 = released, 1 = focused). */
    private float focusAmount;

    /**
     * The x of a click that has not been turned into a caret position yet (NaN when there is none).
     * The text geometry is only known while drawing, so the mapping waits for the next frame.
     */
    private float pendingCaretX = Float.NaN;

    /**
     * The opacity the field is drawn with. The panel of the title screen fades in, so the field
     * has to fade with it instead of popping in at full opacity while the rest of the panel is
     * still transparent.
     */
    private float opacity = 1.0F;

    /** The moment of the last frame (the focus and the caret are time based). */
    private long lastFrame = System.currentTimeMillis();

    /**
     * @param x      the left edge of the field.
     * @param y      the top edge of the field.
     * @param width  the width of the field.
     * @param height the height of the field.
     */
    public PhiAccountField(float x, float y, float width, float height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /**
     * Moves the field.
     *
     * @param x      the new left edge.
     * @param y      the new top edge.
     * @param width  the new width.
     * @param height the new height.
     */
    public void setBounds(float x, float y, float width, float height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /**
     * @param placeholder the text shown while the field is empty.
     */
    public void setPlaceholder(String placeholder) {
        this.placeholder = placeholder != null ? placeholder : "";
    }

    /**
     * @param listener the change callback.
     */
    public void setChangeListener(ChangeListener listener) {
        this.changeListener = listener;
    }

    /**
     * @param listener the submit callback.
     */
    public void setSubmitListener(SubmitListener listener) {
        this.submitListener = listener;
    }

    /**
     * @return the current text.
     */
    public String getText() {
        return this.input.text();
    }

    /**
     * Replaces the text without notifying the listeners (a programmatic reset).
     *
     * @param value the new text.
     */
    public void setText(String value) {
        this.input.setText(value);
    }

    /**
     * @return whether the field owns the keyboard.
     */
    public boolean isFocused() {
        return this.focused;
    }

    /**
     * Takes the keyboard.
     */
    public void focus() {
        this.focused = true;
    }

    /**
     * Releases the keyboard. The text is kept, but it is not submitted.
     */
    public void blur() {
        this.focused = false;
        this.pendingCaretX = Float.NaN;
    }

    /**
     * @param opacity the opacity the field is drawn with (0 = invisible, 1 = opaque); the panel
     *                passes its own entrance fade here.
     */
    public void setOpacity(float opacity) {
        this.opacity = Math.max(0.0F, Math.min(1.0F, opacity));
    }

    /**
     * Resets the transient state of the field: the focus, its ramp and the time base.
     *
     * <p>The time base matters: the field is constructed together with the screen, but it is only
     * drawn once the panel is opened. Without the reset the first frame would measure the whole
     * idle time as one delta, and the focus bar would jump instead of arriving.</p>
     */
    public void reset() {
        this.focused = false;
        this.focusAmount = 0.0F;
        this.pendingCaretX = Float.NaN;
        this.lastFrame = System.currentTimeMillis();
    }

    /**
     * @param mouseX the pointer x.
     * @param mouseY the pointer y.
     * @return true when the pointer rests on the field.
     */
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= this.x && mouseX <= this.x + this.width
                && mouseY >= this.y && mouseY <= this.y + this.height;
    }

    /**
     * Handles a click: a click on the field focuses it, a click somewhere else releases it without
     * submitting the text.
     *
     * @param mouseX      the pointer x.
     * @param mouseY      the pointer y.
     * @param mouseButton the pressed mouse button.
     */
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return;
        }

        this.focused = this.contains(mouseX, mouseY);

        if (this.focused) {
            // The caret is placed on the next frame, where the text geometry is known.
            this.pendingCaretX = mouseX;
        } else {
            this.pendingCaretX = Float.NaN;
        }
    }

    /**
     * Handles a key press while the field owns the keyboard.
     *
     * @param typedChar the typed character.
     * @param keyCode   the pressed key code.
     * @return true when the field consumed the key.
     */
    public boolean keyTyped(char typedChar, int keyCode) {
        if (!this.focused) {
            return false;
        }

        // A key press is newer than a queued click, so the click must not move the caret later.
        this.pendingCaretX = Float.NaN;

        if (keyCode == Keyboard.KEY_RETURN) {
            this.focused = false;
            this.notifySubmit();
            return true;
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            this.focused = false;
            return true;
        }

        if (keyCode == Keyboard.KEY_BACK) {
            if (this.input.backspace()) {
                this.notifyChanged();
            }

            return true;
        }

        if (keyCode == Keyboard.KEY_DELETE) {
            if (this.input.delete()) {
                this.notifyChanged();
            }

            return true;
        }

        if (keyCode == Keyboard.KEY_LEFT) {
            this.input.moveLeft();
            return true;
        }

        if (keyCode == Keyboard.KEY_RIGHT) {
            this.input.moveRight();
            return true;
        }

        if (keyCode == Keyboard.KEY_HOME) {
            this.input.moveHome();
            return true;
        }

        if (keyCode == Keyboard.KEY_END) {
            this.input.moveEnd();
            return true;
        }

        // Only printable characters (the CJK input arrives through the IME of the operating system).
        if (typedChar >= 32 && typedChar != 127) {
            this.input.insert(typedChar);
            this.notifyChanged();
        }

        return true;
    }

    /**
     * Draws the field.
     *
     * @param nvg the NanoVG drawing context.
     */
    public void draw(NanoVGManager nvg) {
        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;

        this.focusAmount = this.focused
                ? Math.min(1.0F, this.focusAmount + deltaMs / FOCUS_IN)
                : Math.max(0.0F, this.focusAmount - deltaMs / FOCUS_OUT);

        // The surface is one level deeper than the panel, so the field reads as an inset area.
        // Every color carries the opacity of the panel, so the field fades in together with it.
        nvg.drawRoundedRect(this.x, this.y, this.width, this.height, RADIUS,
                PhiTheme.withAlpha(PhiTheme.level2(), 0.92F * this.opacity));

        // NanoVG aligns a text to its top edge, so the text is centred in its line by its height.
        float textX = this.x + PADDING;
        float textY = this.y + (this.height - TEXT_SIZE) * 0.5F;
        float textWidth = Math.max(0.0F, this.width - PADDING * 2.0F);

        // The visible part of the text scrolls horizontally with the caret. The tail is never cut
        // with an ellipsis: the user can move the caret with the arrow keys and read all of it.
        TextInputState.Window window = this.input.window(
                value -> nvg.textWidth(value, TEXT_SIZE, Fonts.REGULAR), textWidth);

        if (!Float.isNaN(this.pendingCaretX)) {
            this.input.setCaret(this.input.caretAt(
                    value -> nvg.textWidth(value, TEXT_SIZE, Fonts.REGULAR),
                    this.pendingCaretX - textX, window));
            this.pendingCaretX = Float.NaN;
            window = this.input.window(
                    value -> nvg.textWidth(value, TEXT_SIZE, Fonts.REGULAR), textWidth);
        }

        float caretX = textX;

        if (this.input.length() == 0) {
            // The placeholder is shown only while empty and unfocused. Once focused, the caret is
            // the only marker at the start, so the two never overlap.
            if (!this.focused) {
                FittedText.draw(nvg, this.placeholder, textX, textY, textWidth,
                        PhiTheme.withAlpha(PhiTheme.textSecondary(), this.opacity),
                        TEXT_SIZE, Fonts.REGULAR);
            }
        } else {
            nvg.drawText(window.text(), textX, textY,
                    PhiTheme.withAlpha(
                            PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), this.focusAmount),
                            this.opacity),
                    TEXT_SIZE, Fonts.REGULAR);

            caretX = textX + nvg.textWidth(window.text().substring(0, window.caret()),
                    TEXT_SIZE, Fonts.REGULAR);
        }

        if (this.focused) {
            // The caret is the only marker of the focus - a second one next to it would read as
            // two cursors. It pulses instead of blinking, and it fades in with the focus.
            float pulse = 0.5F + 0.5F * (float) Math.sin((now % 1000L) * Math.PI * 2.0D / 1000.0D);

            if (this.focusAmount > 0.001F) {
                nvg.drawRect(caretX, textY, 1.0F, TEXT_SIZE,
                        PhiTheme.withAlpha(PhiTheme.textPrimary(),
                                this.focusAmount * (0.35F + 0.65F * pulse) * this.opacity));
            }

            // The candidate window of the IME has to follow the caret.
            Win32ImeBridge.setCaretGuiPosition((int) caretX, (int) (textY + TEXT_SIZE));
        } else {
            Win32ImeBridge.setCaretGuiPosition(-1, -1);
        }
    }

    /**
     * Pushes the current text to the change listener.
     */
    private void notifyChanged() {
        if (this.changeListener != null) {
            this.changeListener.onChanged(getText());
        }
    }

    /**
     * Pushes the finished text to the submit listener.
     */
    private void notifySubmit() {
        if (this.submitListener != null) {
            this.submitListener.onSubmit(getText());
        }
    }
}
