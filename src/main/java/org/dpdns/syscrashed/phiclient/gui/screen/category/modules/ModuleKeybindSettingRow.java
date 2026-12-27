package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiMotionValue;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiKeybindSetting;
import org.lwjgl.input.Keyboard;
import org.lwjgl.nanovg.NanoVG;

import net.minecraft.client.settings.GameSettings;

/**
 * Keyboard binding row for the module settings page (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>Clicking the right-side control enters capture mode. The next valid key is committed through
 * the owning settings view, Escape cancels without leaving the Hub, and the reserved Right-Shift
 * key reports an explicit status without changing the stored binding.</p>
 */
public final class ModuleKeybindSettingRow extends ModuleSettingRow {

    private static final float CONTROL_WIDTH = 126.0F;
    private static final float CONTROL_HEIGHT = 26.0F;
    private static final float INNER_PADDING = 8.0F;
    private static final float LABEL_SPEED = 18.0F;
    private static final float CAPTURE_MIX = 0.28F;
    private static final float HOVER_MIX = 0.55F;

    /** Result of mapping one captured key event to a row state transition. */
    enum CaptureOutcome {
        IGNORE,
        CANCEL,
        RESERVED,
        BIND
    }

    private final PhiKeybindSetting setting;
    private final PhiMotionValue captureMotion = new PhiMotionValue();
    private boolean capturing;
    private boolean reservedNotice;

    /**
     * Creates a keybind setting row.
     *
     * @param module       the owning module.
     * @param setting      the keybind setting displayed by this row.
     * @param uiScale      the design scale factor.
     * @param cornerRadius the scaled row corner radius.
     */
    public ModuleKeybindSettingRow(PhiModule module, PhiKeybindSetting setting, float uiScale,
                                   float cornerRadius) {
        super(module, setting, uiScale, cornerRadius);
        this.setting = setting;
    }

    /**
     * @return true while this row is waiting for a key.
     */
    public boolean isCapturing() {
        return this.capturing;
    }

    /**
     * Stops capture without changing the binding.
     *
     * @return true when capture was active.
     */
    public boolean cancelCapture() {
        boolean wasCapturing = this.capturing;
        this.capturing = false;
        this.reservedNotice = false;
        return wasCapturing;
    }

    /**
     * Forwards one key event while capture is active.
     *
     * @param typedChar the typed character.
     * @param keyCode   the LWJGL key code.
     * @return true when this row consumed the event.
     */
    public boolean consumeKeyTyped(char typedChar, int keyCode) {
        if (!this.capturing) {
            return false;
        }

        CaptureOutcome outcome = resolveCaptureKey(keyCode);
        if (outcome == CaptureOutcome.CANCEL) {
            cancelCapture();
        } else if (outcome == CaptureOutcome.RESERVED) {
            this.reservedNotice = true;
        } else if (outcome == CaptureOutcome.BIND) {
            this.capturing = false;
            this.reservedNotice = false;
            requestValue(Integer.toString(keyCode));
        }
        return true;
    }

    @Override
    public void syncState() {
        // The manager updates the setting before the next draw; capture state stays local.
    }

    @Override
    public void finishInteraction() {
        cancelCapture();
    }

    @Override
    protected float textRightFor(float contentRight) {
        return contentRight - CONTROL_WIDTH * this.uiScale - TEXT_GAP * this.uiScale;
    }

    @Override
    protected void drawControl(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        float controlX = controlX();
        float controlY = controlY();
        float controlHeight = CONTROL_HEIGHT * this.uiScale;
        float drawWidth = drawWidth();
        float radius = controlHeight * 0.28F;
        float captureAmount = this.captureMotion.update(this.capturing ? 1.0F : 0.0F,
                LABEL_SPEED);
        float hoverFeedback = Math.max(getHoverProgress(), captureAmount * 0.55F);
        int background = PhiTheme.mix(PhiTheme.level4(), PhiTheme.level5(),
                hoverFeedback * HOVER_MIX);
        int emphasis = this.reservedNotice ? PhiTheme.danger() : PhiTheme.accent();
        background = PhiTheme.mix(background, emphasis, captureAmount * CAPTURE_MIX);
        nvg.drawSkewRect(controlX, controlY, drawWidth, controlHeight, radius, background);

        float textSize = 12.0F * this.uiScale;
        float innerLeft = PhiSkew.contentLeft(controlX, controlHeight,
                INNER_PADDING * this.uiScale);
        float innerRight = PhiSkew.contentRight(controlX, drawWidth,
                INNER_PADDING * this.uiScale);
        float labelWidth = Math.max(0.0F, innerRight - innerLeft);
        float labelY = controlY + (controlHeight - textSize) * 0.5F;
        int labelColor = this.reservedNotice
                ? PhiTheme.danger()
                : PhiTheme.mix(PhiTheme.textPrimary(), PhiTheme.accent(), captureAmount);
        FittedText.drawAligned(nvg, displayText(), (innerLeft + innerRight) * 0.5F, labelY,
                labelWidth, NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_TOP,
                labelColor, textSize, Fonts.REGULAR);
    }

    @Override
    protected void handleClick(int mouseX, int mouseY) {
        if (!isOverControl(mouseX, mouseY)) {
            return;
        }
        if (this.capturing) {
            cancelCapture();
            return;
        }
        this.capturing = true;
        this.reservedNotice = false;
    }

    private String displayText() {
        if (this.capturing) {
            return PhiI18n.get(this.reservedNotice
                    ? "modules.settings.keybind.reserved"
                    : "modules.settings.keybind.capture");
        }

        int keyCode = this.setting.getKeyCode();
        if (keyCode == PhiKeybindSetting.UNBOUND) {
            return PhiI18n.get("hud.keystroke.unbound");
        }
        String display = GameSettings.getKeyDisplayString(keyCode);
        if (display == null || display.isEmpty()) {
            display = PhiKeybindSetting.keyNameFor(keyCode);
        }
        return display == null || display.isEmpty()
                ? PhiI18n.get("hud.keystroke.unbound") : display;
    }

    private boolean isOverControl(float mouseX, float mouseY) {
        float controlHeight = CONTROL_HEIGHT * this.uiScale;
        return mouseX >= controlX()
                && mouseX <= controlX() + drawWidth()
                && mouseY >= controlY()
                && mouseY <= controlY() + controlHeight;
    }

    private float controlX() {
        return contentRight() - CONTROL_WIDTH * this.uiScale;
    }

    private float controlY() {
        return this.y + (this.height - CONTROL_HEIGHT * this.uiScale) * 0.5F;
    }

    private float drawWidth() {
        return CONTROL_WIDTH * this.uiScale
                - PhiSkew.offset(CONTROL_HEIGHT * this.uiScale);
    }

    static CaptureOutcome resolveCaptureKey(int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            return CaptureOutcome.CANCEL;
        }
        if (keyCode == Keyboard.KEY_RSHIFT) {
            return CaptureOutcome.RESERVED;
        }
        if (keyCode == PhiKeybindSetting.UNBOUND
                || !PhiKeybindSetting.isBindableKeyCode(keyCode)) {
            return CaptureOutcome.IGNORE;
        }
        return CaptureOutcome.BIND;
    }
}
