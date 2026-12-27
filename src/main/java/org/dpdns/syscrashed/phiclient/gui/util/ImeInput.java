package org.dpdns.syscrashed.phiclient.gui.util;

import org.dpdns.syscrashed.phiclient.platform.win32.Win32ImeBridge;
import org.lwjgl.opengl.Display;

import net.minecraft.client.Minecraft;

/**
 * Feeds the characters an input method editor committed into a screen of the client.
 *
 * <p>LWJGL 2 in 1.8.9 never delivers {@code WM_IME_*} messages, so CJK text committed by the input
 * method never reaches {@code Keyboard.next()} and a screen that only polls the keyboard silently
 * drops it (the vanilla 1.8.9 chat box has the same problem and needs InputFix). The text is polled
 * from Imm32 by {@link Win32ImeBridge} and handed back here, character by character, through the
 * regular key path of the screen, so the focus gate of the text fields still applies.</p>
 *
 * <p>Every screen with an editable field has to call {@link #dispatch(Minecraft, int, int, CharSink)}
 * once per frame of input handling. The focused field reports its caret through
 * {@code Win32ImeBridge#setCaretGuiPosition(int, int)} while it draws; this class converts that
 * report to screen coordinates so the candidate window of the IME follows the caret.</p>
 */
public final class ImeInput {

    private ImeInput() {
    }

    /**
     * Moves the IME composition window to the caret of the focused field and injects the committed
     * text into the screen.
     *
     * @param mc        the client, for the resolution the GUI is scaled by.
     * @param guiWidth  the width of the screen in GUI coordinates.
     * @param guiHeight the height of the screen in GUI coordinates.
     * @param sink      receives one character per committed character, in order.
     */
    public static void dispatch(Minecraft mc, int guiWidth, int guiHeight, CharSink sink) {
        if (!Display.isActive()) {
            return;
        }
        if (!Win32ImeBridge.hasCaret()) {
            return;
        }
        int caretGuiX = Win32ImeBridge.getCaretGuiX();

        // GUI coordinates scale to pixels with displayWidth / width (the screen is scaled by MC).
        double scaleX = (double) mc.displayWidth / guiWidth;
        double scaleY = (double) mc.displayHeight / guiHeight;

        Win32ImeBridge.setCaretScreenPosition(
                Display.getX() + (int) Math.round(caretGuiX * scaleX),
                Display.getY() + (int) Math.round(Win32ImeBridge.getCaretGuiY() * scaleY));

        String committed = Win32ImeBridge.pollCommittedText();

        if (committed == null || committed.isEmpty()) {
            return;
        }

        for (int i = 0; i < committed.length(); i++) {
            char c = committed.charAt(i);

            // Control characters never belong to a text field; the rest of the string is committed
            // text and is handed over unchanged so a surrogate pair arrives as its two halves.
            if (c >= 32 && c != 127) {
                sink.accept(c);
            }
        }
    }

    /** Receives one character committed by the input method. */
    @FunctionalInterface
    public interface CharSink {

        /**
         * @param c the committed character.
         */
        void accept(char c);
    }
}
