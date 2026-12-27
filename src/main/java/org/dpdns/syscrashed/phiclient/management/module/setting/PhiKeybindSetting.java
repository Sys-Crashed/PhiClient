package org.dpdns.syscrashed.phiclient.management.module.setting;

import org.lwjgl.input.Keyboard;

import net.minecraft.client.Minecraft;

/**
 * Keyboard-key module setting (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.setting}).
 *
 * <p>Values are stable LWJGL key codes encoded as decimal integers. {@link #UNBOUND} represents
 * an explicitly unbound action, while negative, out-of-range, unknown and reserved keys are
 * rejected. The setting only observes input while a world is active and no screen is open.</p>
 */
public final class PhiKeybindSetting extends PhiSetting<Integer> {

    /** Value representing an intentionally unbound action. */
    public static final int UNBOUND = Keyboard.KEY_NONE;

    /** Default Zoom binding. */
    public static final int DEFAULT_KEY = Keyboard.KEY_C;

    /**
     * Creates a keybind setting.
     *
     * @param key          the stable setting key.
     * @param defaultValue the default LWJGL key code.
     */
    public PhiKeybindSetting(String key, int defaultValue) {
        super(key, Integer.valueOf(requireDefault(defaultValue)));
    }

    /**
     * @return the current LWJGL key code.
     */
    public int getKeyCode() {
        return getValue().intValue();
    }

    /**
     * @return true when the bound key is currently held in gameplay input context.
     */
    public boolean isKeyDown() {
        Minecraft minecraft = Minecraft.getMinecraft();
        int keyCode = getKeyCode();
        return minecraft != null
                && minecraft.theWorld != null
                && minecraft.currentScreen == null
                && keyCode != UNBOUND
                && Keyboard.isCreated()
                && Keyboard.isKeyDown(keyCode);
    }

    /**
     * Resolves the stable LWJGL display name for a key code.
     *
     * @param keyCode an LWJGL key code.
     * @return the key name, or an empty string for an unbound or invalid key code.
     */
    public static String keyNameFor(int keyCode) {
        if (!isRecognizedKeyCode(keyCode) || keyCode == UNBOUND) {
            return "";
        }
        String name = Keyboard.getKeyName(keyCode);
        return name != null ? name : "";
    }

    /**
     * @param keyCode an LWJGL key code.
     * @return true when the key can be stored and captured by a module setting.
     */
    public static boolean isBindableKeyCode(int keyCode) {
        return isRecognizedKeyCode(keyCode) && !isReservedKeyCode(keyCode);
    }

    /**
     * @param keyCode an LWJGL key code.
     * @return true when the key is owned by the Hub or binding UI and cannot be stored.
     */
    public static boolean isReservedKeyCode(int keyCode) {
        return keyCode == Keyboard.KEY_RSHIFT;
    }

    private static boolean isRecognizedKeyCode(int keyCode) {
        if (keyCode == UNBOUND) {
            return true;
        }
        return keyCode > 0
                && keyCode < Keyboard.KEYBOARD_SIZE
                && Keyboard.getKeyName(keyCode) != null;
    }

    @Override
    protected Integer decodeValue(String encodedValue) {
        if (encodedValue == null) {
            return null;
        }
        try {
            int keyCode = Integer.parseInt(encodedValue.trim());
            return isBindableKeyCode(keyCode) ? Integer.valueOf(keyCode) : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    @Override
    protected String encodeValue(Integer value) {
        return Integer.toString(value.intValue());
    }

    @Override
    protected boolean isValidValue(Integer candidate) {
        return candidate != null && isBindableKeyCode(candidate.intValue());
    }

    private static int requireDefault(int keyCode) {
        if (!isBindableKeyCode(keyCode)) {
            throw new IllegalArgumentException("Keybind default must be a bindable key code: "
                    + keyCode);
        }
        return keyCode;
    }
}
