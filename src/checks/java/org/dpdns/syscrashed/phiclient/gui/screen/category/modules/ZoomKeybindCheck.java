package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiKeybindSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiNumberSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting;
import org.lwjgl.input.Keyboard;

/**
 * Dependency-free checks for the keybind setting, integer formatting and zoom settings layout
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 */
public final class ZoomKeybindCheck {

    private static final float EPSILON = 0.05F;

    private ZoomKeybindCheck() {
    }

    /**
     * Verifies canonical key codes, invalid-value rejection, reset and capture-key routing.
     *
     * @return true when every keybind contract holds.
     */
    public static boolean keybindCodecAndCapture() {
        PhiKeybindSetting setting =
                new PhiKeybindSetting("keybind", PhiKeybindSetting.DEFAULT_KEY);
        String defaultEncoded = Integer.toString(PhiKeybindSetting.DEFAULT_KEY);
        boolean valid = defaultEncoded.equals(setting.encode())
                && "C".equals(PhiKeybindSetting.keyNameFor(Keyboard.KEY_C))
                && "B".equals(PhiKeybindSetting.keyNameFor(Keyboard.KEY_B))
                && defaultEncoded.equals(setting.normalizeEncoded(" " + defaultEncoded + " "))
                && Integer.toString(Keyboard.KEY_B).equals(
                setting.normalizeEncoded(Integer.toString(Keyboard.KEY_B)))
                && "0".equals(setting.normalizeEncoded("0"));

        boolean rejectsReserved =
                setting.normalizeEncoded(Integer.toString(Keyboard.KEY_RSHIFT)) == null;
        boolean rejectsMalformed = setting.normalizeEncoded(null) == null
                && setting.normalizeEncoded("not-a-key") == null
                && setting.normalizeEncoded("-1") == null
                && setting.normalizeEncoded(Integer.toString(Keyboard.KEYBOARD_SIZE)) == null;

        boolean applies = setting.applyEncoded(Integer.toString(Keyboard.KEY_B))
                == PhiSetting.UpdateResult.CHANGED
                && setting.getKeyCode() == Keyboard.KEY_B;
        boolean invalidLeavesValue = setting.applyEncoded("-1") == PhiSetting.UpdateResult.INVALID
                && setting.applyEncoded(Integer.toString(Keyboard.KEY_RSHIFT))
                == PhiSetting.UpdateResult.INVALID
                && setting.getKeyCode() == Keyboard.KEY_B;
        boolean resets = setting.reset() == PhiSetting.UpdateResult.CHANGED
                && setting.getKeyCode() == PhiKeybindSetting.DEFAULT_KEY;

        boolean captureRouting =
                ModuleKeybindSettingRow.resolveCaptureKey(Keyboard.KEY_ESCAPE)
                        == ModuleKeybindSettingRow.CaptureOutcome.CANCEL
                        && ModuleKeybindSettingRow.resolveCaptureKey(Keyboard.KEY_RSHIFT)
                        == ModuleKeybindSettingRow.CaptureOutcome.RESERVED
                        && ModuleKeybindSettingRow.resolveCaptureKey(PhiKeybindSetting.UNBOUND)
                        == ModuleKeybindSettingRow.CaptureOutcome.IGNORE
                        && ModuleKeybindSettingRow.resolveCaptureKey(Keyboard.KEY_C)
                        == ModuleKeybindSettingRow.CaptureOutcome.BIND;
        return valid && rejectsReserved && rejectsMalformed && applies
                && invalidLeavesValue && resets && captureRouting;
    }

    /**
     * Verifies whole step-1 settings omit decimals while fractional settings keep two decimals.
     *
     * @return true when both formatting families match the settings-page contract.
     */
    public static boolean wholeNumberFormatting() {
        PhiNumberSetting speed = new PhiNumberSetting("zoomSpeed", 14.0F, 5.0F, 20.0F, 1.0F);
        PhiNumberSetting factor = new PhiNumberSetting("factor", 4.0F, 2.0F, 15.0F, 1.0F);
        PhiNumberSetting amount = new PhiNumberSetting("amount", 0.5F, 0.1F, 0.9F, 0.01F);
        return "14".equals(ModuleNumberSettingRow.formatValue(speed, 14.0F))
                && "4".equals(ModuleNumberSettingRow.formatValue(factor, 4.0F))
                && "0.50".equals(ModuleNumberSettingRow.formatValue(amount, 0.5F))
                && ModuleNumberSettingRow.isWholeNumberSetting(speed)
                && !ModuleNumberSettingRow.isWholeNumberSetting(amount);
    }

    /**
     * Verifies that the six-setting Zoom page keeps its rows and controls aligned without overlap
     * across the supported window and GUI-scale matrix.
     *
     * @return true when every viewport accepts the settings controls.
     */
    public static boolean settingsGeometryFitsViewports() {
        int[][] viewports = {
                {1920, 1080, 2},
                {1280, 720, 2},
                {2560, 1440, 3},
                {854, 480, 1},
                {1366, 768, 2},
                {1600, 900, 2},
                {1920, 1080, 1},
                {1280, 1024, 2},
                {1024, 768, 2}
        };

        for (int[] viewport : viewports) {
            PhiHubLayout hub = new PhiHubLayout();
            hub.update(viewport[0], viewport[1], viewport[0] / viewport[2],
                    viewport[1] / viewport[2], 1000.0F);
            ModuleSettingsLayout layout = new ModuleSettingsLayout();
            layout.update(hub);
            float scale = layout.uiScale();
            float usableWidth = layout.rowWidth() - 2.0F * 14.0F * scale;
            float reservedWidth = (126.0F + 12.0F) * scale;
            float resetRight = layout.resetX() + layout.resetWidth()
                    + PhiSkew.offset(layout.resetHeight());
            float headerBottom = layout.headerY() + layout.headerHeight();

            boolean fits = layout.panelWidth() > 0.0F
                    && layout.panelHeight() > 0.0F
                    && layout.rowWidth() > 0.0F
                    && usableWidth - reservedWidth >= 40.0F * scale
                    && layout.rowHeight() >= 26.0F * scale
                    && layout.listY() >= headerBottom - EPSILON
                    && layout.listHeight() > 0.0F
                    && resetRight + 10.0F * scale <= layout.powerX() + EPSILON
                    && layout.textWidth() > 0.0F
                    && layout.listX() >= layout.contentLeftAt(layout.listY()) - EPSILON
                    && layout.listX() + layout.listWidth()
                    <= layout.contentRightAt(layout.listY()) + EPSILON;
            if (!fits) {
                return false;
            }
        }
        return true;
    }
}
