package org.dpdns.syscrashed.phiclient.gui.component;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.platform.win32.Win32ImeBridge;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.SkewedRect;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.TextInputState;
import org.lwjgl.input.Keyboard;

/**
 * A text input field of the PhiClient interface
 * (package {@code org.dpdns.syscrashed.phiclient.gui.component}).
 *
 * <p>The field follows the global parallelogram shape and carries no outline: the focus state is
 * expressed by a brighter background and accent colored text, the resting state by the default level
 * and the placeholder in the secondary text color. Used as the search box of the music page and as
 * the name input of the playlist overlay.</p>
 *
 * <p>Editing follows a normal single line field: printable characters are inserted at the caret,
 * backspace and delete remove around it, the arrow keys, home and end move it and a click places it.
 * When the text is wider than the field, the content scrolls horizontally instead of cutting the
 * tail with an ellipsis, so the caret and the text on both sides of it stay readable. Return or a
 * click outside releases the focus. Every change is pushed to the {@link ChangeListener}, so the
 * owner can filter its list live.</p>
 */
public class PhiSearchField extends PhiComponent {

    /** Receives the new text after every edit. */
    public interface ChangeListener {

        /**
         * @param text the current text of the field.
         */
        void onChanged(String text);
    }

    /** Receives the text when the editing ends (return key or loss of focus). */
    public interface SubmitListener {

        /**
         * @param text the text of the field at the moment the editing ended.
         */
        void onSubmit(String text);
    }

    private float uiScale;

    private final TextInputState input = new TextInputState();

    private String placeholder = "";

    private ChangeListener listener;

    private SubmitListener submitListener;

    private boolean focused;

    private boolean showIcon = true;

    private float focusAmount;

    /**
     * The x of a click that has not been turned into a caret position yet (NaN when there is none).
     * The text geometry is only known while drawing, so the mapping waits for the next frame.
     */
    private float pendingCaretX = Float.NaN;

    private long lastFrame = System.currentTimeMillis();

    /**
     * @param x       the left x of the bounding box.
     * @param y       the top y of the bounding box.
     * @param width   the width of the bounding box.
     * @param height  the height of the bounding box.
     * @param uiScale the design scale factor of the interface.
     */
    public PhiSearchField(float x, float y, float width, float height, float uiScale) {
        super(x, y, width, height);
        this.uiScale = uiScale;
    }

    /**
     * Updates the bounds and design scale after the hub geometry changed while preserving the
     * current text, caret and focus.
     *
     * @param x       the left x of the bounding box.
     * @param y       the top y of the bounding box.
     * @param width   the width of the bounding box.
     * @param height  the height of the bounding box.
     * @param uiScale the design scale factor.
     */
    public void configure(float x, float y, float width, float height, float uiScale) {
        setX(x);
        setY(y);
        setWidth(width);
        setHeight(height);
        this.uiScale = uiScale;
    }

    /**
     * @param placeholder the text shown while the field is empty.
     */
    public void setPlaceholder(String placeholder) {
        this.placeholder = placeholder != null ? placeholder : "";
    }

    /**
     * Shows or hides the search icon. A field that is used as a plain name input has no icon.
     *
     * @param showIcon whether the search icon is drawn.
     */
    public void setShowIcon(boolean showIcon) {
        this.showIcon = showIcon;
    }

    /**
     * @param fontSize the body font size of the field.
     * @return the horizontal text inset shared by live fields and their transition snapshots.
     */
    public static float textPadding(float fontSize) {
        return Math.max(0.0F, fontSize) * 0.9F;
    }

    /**
     * @param listener the change callback.
     */
    public void setChangeListener(ChangeListener listener) {
        this.listener = listener;
    }

    /**
     * @param listener the callback for the finished editing.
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
     * Replaces the text without notifying the listener (programmatic reset).
     *
     * @param value the new text.
     */
    public void setText(String value) {
        this.input.setText(value);
    }

    /**
     * Releases the focus (used when an overlay closes).
     */
    public void blur() {
        this.focused = false;
        this.pendingCaretX = Float.NaN;
        Win32ImeBridge.setCaretGuiPosition(-1, -1);
    }

    /**
     * Gives this field keyboard focus and places the caret after the current text.
     */
    public void focus() {
        this.focused = true;
        this.pendingCaretX = Float.NaN;
        this.input.moveEnd();
    }

    /**
     * @return true when this field currently owns keyboard input.
     */
    public boolean isFocused() {
        return this.focused;
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return;
        }

        boolean inside = isInside(mouseX, mouseY);
        boolean wasFocused = this.focused;
        this.focused = inside;

        if (inside) {
            // The caret is placed on the next frame, where the text geometry is known.
            this.pendingCaretX = mouseX;
        } else {
            this.pendingCaretX = Float.NaN;
        }

        if (wasFocused && !inside) {
            // The editing ended by clicking somewhere else: the text is confirmed.
            notifySubmit();
        }
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        if (!this.focused) {
            return;
        }

        // A key press is newer than a queued click, so the click must not move the caret later.
        this.pendingCaretX = Float.NaN;

        if (keyCode == Keyboard.KEY_RETURN) {
            blur();
            notifySubmit();
            return;
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            blur();
            return;
        }

        if (keyCode == Keyboard.KEY_BACK) {
            if (this.input.backspace()) {
                notifyChanged();
            }
            return;
        }

        if (keyCode == Keyboard.KEY_DELETE) {
            if (this.input.delete()) {
                notifyChanged();
            }
            return;
        }

        if (keyCode == Keyboard.KEY_LEFT) {
            this.input.moveLeft();
            return;
        }

        if (keyCode == Keyboard.KEY_RIGHT) {
            this.input.moveRight();
            return;
        }

        if (keyCode == Keyboard.KEY_HOME) {
            this.input.moveHome();
            return;
        }

        if (keyCode == Keyboard.KEY_END) {
            this.input.moveEnd();
            return;
        }

        // Only printable characters (the CJK input arrives through the IME of the OS).
        if (typedChar >= 32 && typedChar != 127) {
            this.input.insert(typedChar);
            notifyChanged();
        }
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        updateHover(mouseX, mouseY);

        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;
        this.focusAmount = this.focused
                ? Math.min(1.0F, this.focusAmount + deltaMs / 140.0F)
                : Math.max(0.0F, this.focusAmount - deltaMs / 200.0F);

        float radius = PhiMetrics.NAV_ITEM_RADIUS * this.uiScale;
        float feedback = Math.max(this.focusAmount, getHoverProgress());
        int background = PhiTheme.mix(PhiTheme.level3(), PhiTheme.level4(), feedback);

        nvg.drawSkewRect(this.x, this.y, this.width, this.height, radius, background);

        float bodySize = PhiMetrics.FONT_BODY * this.uiScale;
        float padding = textPadding(bodySize);
        SkewedRect content = new SkewedRect(this.x, this.y, this.width, this.height, padding);
        float contentLeft = content.contentLeft();
        float contentRight = content.contentRight();

        // The search icon sits at the right end of the field (a plain name field has none).
        float iconSize = this.height * 0.52F;
        float iconX = contentRight - iconSize * 0.5F;
        float iconSpace = this.showIcon ? iconSize + padding * 0.5F : 0.0F;
        float textWidth = Math.max(0.0F, contentRight - contentLeft - iconSpace);
        float textY = this.y + (this.height - bodySize) * 0.5F;

        // The visible part of the text scrolls horizontally with the caret. The tail is never cut
        // with an ellipsis: the user can move the caret with the arrow keys and read all of it.
        TextInputState.Window window = this.input.window(
                value -> nvg.textWidth(value, bodySize, Fonts.REGULAR), textWidth);

        if (!Float.isNaN(this.pendingCaretX)) {
            this.input.setCaret(this.input.caretAt(
                    value -> nvg.textWidth(value, bodySize, Fonts.REGULAR),
                    this.pendingCaretX - contentLeft, window));
            this.pendingCaretX = Float.NaN;
            window = this.input.window(
                    value -> nvg.textWidth(value, bodySize, Fonts.REGULAR), textWidth);
        }

        if (this.input.length() == 0) {
            // The placeholder is shown only while the field is empty and unfocused. Once focused,
            // the caret is the only marker at the start, so the two can never overlap.
            if (!this.focused) {
                FittedText.draw(nvg, this.placeholder, contentLeft, textY, textWidth,
                        PhiTheme.textSecondary(), bodySize, Fonts.REGULAR);
                Win32ImeBridge.setCaretGuiPosition(-1, -1);
            } else {
                float caretX = contentLeft + 1.0F;
                float pulse = 0.5F + 0.5F * (float) Math.sin((now % 1000L) * Math.PI * 2.0D / 1000.0D);
                if (this.focusAmount > 0.001F) {
                    nvg.drawRect(caretX, textY, Math.max(1.0F, this.uiScale), bodySize,
                            PhiTheme.withAlpha(PhiTheme.accent(), this.focusAmount * (0.35F + 0.65F * pulse)));
                }
                Win32ImeBridge.setCaretGuiPosition((int) caretX, (int) (textY + bodySize));
            }
        } else {
            int color = PhiTheme.mix(PhiTheme.textPrimary(), PhiTheme.accent(), this.focusAmount);
            nvg.drawText(window.text(), contentLeft, textY, color, bodySize, Fonts.REGULAR);

            float caretX = contentLeft
                    + nvg.textWidth(window.text().substring(0, window.caret()), bodySize, Fonts.REGULAR)
                    + 1.0F;

            // A smooth caret pulse also fades out with the focus instead of blinking abruptly.
            float pulse = 0.5F + 0.5F * (float) Math.sin((now % 1000L) * Math.PI * 2.0D / 1000.0D);
            if (this.focusAmount > 0.001F) {
                nvg.drawRect(caretX, textY, Math.max(1.0F, this.uiScale), bodySize,
                        PhiTheme.withAlpha(PhiTheme.accent(), this.focusAmount * (0.35F + 0.65F * pulse)));
            }

            // Report the caret so the IME candidate window follows it; cleared when the field blurs.
            if (this.focused) {
                Win32ImeBridge.setCaretGuiPosition((int) caretX, (int) (textY + bodySize));
            } else {
                Win32ImeBridge.setCaretGuiPosition(-1, -1);
            }
        }

        if (this.showIcon) {
            PhiIcons.SEARCH.draw(nvg, iconX, this.y + this.height * 0.5F, iconSize,
                    PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.accent(), this.focusAmount));
        }
    }

    /**
     * Pushes the current text to the listener.
     */
    private void notifyChanged() {
        if (this.listener != null) {
            this.listener.onChanged(getText());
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
