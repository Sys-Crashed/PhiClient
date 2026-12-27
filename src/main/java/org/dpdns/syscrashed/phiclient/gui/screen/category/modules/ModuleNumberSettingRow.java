package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import java.util.Locale;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.PhiMotionValue;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiNumberSetting;
import org.lwjgl.input.Mouse;

/**
 * Bounded numeric setting row with a compact slider control (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>Dragging updates a local preview; the value is committed through
 * {@code PhiModuleManager} once on release, avoiding a disk write for every pointer pixel. The
 * committed value is snapped to the setting's declared step.</p>
 *
 * <p>The control follows SoarClient's compact slider structure: a rounded track, gradient fill,
 * circular gradient thumb and a value label that fades and slides above the thumb while hovered or
 * dragged. The fill and thumb follow the preview with shared frame-time motion. These effects are
 * visual only and never participate in step snapping or persistence.</p>
 */
public final class ModuleNumberSettingRow extends ModuleSettingRow {

    private static final float CONTROL_WIDTH = 126.0F;
    private static final float TRACK_HEIGHT = 4.0F;
    private static final float THUMB_DIAMETER = 8.0F;
    private static final float HIT_PADDING = 6.0F;
    private static final float MOTION_SPEED = 16.0F;
    private static final float VALUE_FONT_SIZE = 9.0F;
    private static final float VALUE_BASE_RISE = 11.0F;
    private static final float VALUE_SLIDE = 2.0F;
    private static final float GRADIENT_END_MIX = 0.32F;

    private final PhiNumberSetting setting;
    private final PhiMotionValue displayedRatio;
    private final PhiMotionValue emphasis = new PhiMotionValue();
    private float previewValue;
    private boolean dragging;

    /**
     * Creates a numeric setting row.
     *
     * @param module       the owning module.
     * @param setting      the numeric setting displayed by this row.
     * @param uiScale      the design scale factor.
     * @param cornerRadius the scaled row corner radius.
     */
    public ModuleNumberSettingRow(PhiModule module, PhiNumberSetting setting, float uiScale,
                                  float cornerRadius) {
        super(module, setting, uiScale, cornerRadius);
        this.setting = setting;
        this.previewValue = setting.getFloatValue();
        this.displayedRatio = new PhiMotionValue(ratioFor(this.previewValue));
    }

    /**
     * Creates a numeric setting row outside the module registry.
     *
     * @param settingNamespace localization namespace.
     * @param setting          the numeric setting displayed by this row.
     * @param uiScale          the design scale factor.
     * @param cornerRadius     the scaled row corner radius.
     */
    public ModuleNumberSettingRow(String settingNamespace, PhiNumberSetting setting,
                                  float uiScale, float cornerRadius) {
        super(settingNamespace, setting, uiScale, cornerRadius);
        this.setting = setting;
        this.previewValue = setting.getFloatValue();
        this.displayedRatio = new PhiMotionValue(ratioFor(this.previewValue));
    }

    @Override
    public void syncState() {
        if (this.dragging) {
            if (!Mouse.isButtonDown(0)) {
                commitPreview();
            }
            return;
        }
        this.previewValue = this.setting.getFloatValue();
    }

    @Override
    public void finishInteraction() {
        if (this.dragging) {
            commitPreview();
        }
    }

    @Override
    protected float textRightFor(float contentRight) {
        return contentRight - CONTROL_WIDTH * this.uiScale - TEXT_GAP * this.uiScale;
    }

    @Override
    protected void drawControl(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.dragging && Mouse.isButtonDown(0)) {
            this.previewValue = valueForMouse(mouseX);
        }

        float trackX = trackX();
        float trackWidth = trackWidth();
        boolean active = this.dragging || isOverTrack(mouseX, mouseY);
        float activeAmount = this.emphasis.update(active ? 1.0F : 0.0F, MOTION_SPEED);
        float trackHeight = trackHeight(this.uiScale);
        float trackY = this.y + (this.height - trackHeight) * 0.5F;
        float ratio = this.displayedRatio.updateContinuous(ratioFor(this.previewValue),
                MOTION_SPEED);

        float feedback = Math.max(getHoverProgress(), activeAmount);
        int trackColor = PhiTheme.mix(PhiTheme.level4(), PhiTheme.level5(),
                feedback * 0.55F);
        float trackRadius = trackHeight * 0.5F;
        nvg.drawRoundedRect(trackX, trackY, trackWidth, trackHeight, trackRadius, trackColor);

        float fillWidth = fillWidth(trackX, trackWidth, this.uiScale, ratio);
        int gradientStart = PhiTheme.accent();
        int gradientEnd = PhiTheme.mix(gradientStart, PhiTheme.level5(), GRADIENT_END_MIX);
        if (fillWidth > 0.01F) {
            nvg.drawGradientRoundedRect(trackX, trackY, fillWidth, trackHeight, trackRadius,
                    gradientStart, gradientEnd);
        }

        float handleDiameter = thumbDiameter(this.uiScale);
        float handleCenterX = thumbCenterX(trackX, trackWidth, this.uiScale, ratio);
        float handleX = thumbX(trackX, trackWidth, this.uiScale, ratio);
        float handleY = this.y + (this.height - handleDiameter) * 0.5F;
        nvg.drawGradientRoundedRect(handleX, handleY, handleDiameter, handleDiameter,
                handleDiameter * 0.5F, gradientStart, gradientEnd);

        String value = formatValue(this.setting, this.previewValue);
        float valueSize = VALUE_FONT_SIZE * this.uiScale;
        float valueY = trackY - VALUE_BASE_RISE * this.uiScale
                - valueRise(this.uiScale, activeAmount);
        nvg.drawTextCentered(value, handleCenterX, valueY,
                PhiTheme.withAlpha(PhiTheme.textPrimary(), activeAmount),
                valueSize, Fonts.REGULAR);
    }

    @Override
    protected void handleClick(int mouseX, int mouseY) {
        if (!isOverTrack(mouseX, mouseY)) {
            return;
        }

        this.dragging = true;
        this.previewValue = valueForMouse(mouseX);
    }

    @Override
    protected void handleRelease(int mouseX, int mouseY) {
        if (this.dragging) {
            commitPreview();
        }
    }

    private void commitPreview() {
        this.dragging = false;
        float requested = this.setting.snap(this.previewValue);
        float previous = this.setting.getFloatValue();
        if (Math.abs(requested - previous) > 0.0001F) {
            requestValue(Float.toString(requested));
        }
        this.previewValue = this.setting.getFloatValue();
    }

    private float valueForMouse(int mouseX) {
        float trackX = trackX();
        float trackWidth = trackWidth();
        float inset = Math.min(trackWidth * 0.5F,
                thumbDiameter(this.uiScale) * 0.5F);
        float travel = Math.max(1.0F, trackWidth - inset * 2.0F);
        float firstCenter = trackX + inset;
        float ratio = clamp((mouseX - firstCenter) / travel, 0.0F, 1.0F);
        float raw = this.setting.getMinimum()
                + ratio * (this.setting.getMaximum() - this.setting.getMinimum());
        return this.setting.snap(raw);
    }

    private float trackX() {
        return contentRight() - CONTROL_WIDTH * this.uiScale;
    }

    private float trackWidth() {
        return Math.max(4.0F, CONTROL_WIDTH * this.uiScale);
    }

    private boolean isOverTrack(float mouseX, float mouseY) {
        float trackWidth = trackWidth();
        float hitPadding = HIT_PADDING * this.uiScale;
        float halfHeight = Math.max(trackHeight(this.uiScale) * 0.5F,
                thumbDiameter(this.uiScale) * 0.5F) + hitPadding;
        float centerY = this.y + this.height * 0.5F;
        float trackX = trackX();
        return mouseX >= trackX - hitPadding
                && mouseX <= trackX + trackWidth + hitPadding
                && mouseY >= centerY - halfHeight
                && mouseY <= centerY + halfHeight;
    }

    private float ratioFor(float value) {
        float ratio = (value - this.setting.getMinimum())
                / (this.setting.getMaximum() - this.setting.getMinimum());
        return clamp(ratio, 0.0F, 1.0F);
    }

    static float trackHeight(float uiScale) {
        return TRACK_HEIGHT * uiScale;
    }

    static float thumbDiameter(float uiScale) {
        return THUMB_DIAMETER * uiScale;
    }

    static float thumbCenterX(float trackX, float trackWidth, float uiScale, float ratio) {
        float inset = Math.min(trackWidth * 0.5F, thumbDiameter(uiScale) * 0.5F);
        float travel = Math.max(0.0F, trackWidth - inset * 2.0F);
        return trackX + inset + travel * clamp(ratio, 0.0F, 1.0F);
    }

    static float thumbX(float trackX, float trackWidth, float uiScale, float ratio) {
        return thumbCenterX(trackX, trackWidth, uiScale, ratio) - thumbDiameter(uiScale) * 0.5F;
    }

    static float fillWidth(float trackX, float trackWidth, float uiScale, float ratio) {
        return clamp(thumbCenterX(trackX, trackWidth, uiScale, ratio) - trackX,
                0.0F, trackWidth);
    }

    static float valueRise(float uiScale, float emphasis) {
        float feedback = clamp(emphasis, 0.0F, 1.0F);
        return VALUE_SLIDE * uiScale * feedback;
    }

    private static float clamp(float value, float minimum, float maximum) {
        return value < minimum ? minimum : (value > maximum ? maximum : value);
    }

    static String formatValue(PhiNumberSetting setting, float value) {
        if (isWholeNumberSetting(setting)) {
            return Integer.toString(Math.round(value));
        }
        return String.format(Locale.ROOT, "%.2f", value);
    }

    static boolean isWholeNumberSetting(PhiNumberSetting setting) {
        return setting != null
                && Math.abs(setting.getStep() - 1.0F) < 0.0001F
                && isWhole(setting.getMinimum())
                && isWhole(setting.getMaximum());
    }

    private static boolean isWhole(float value) {
        return Math.abs(value - Math.rint(value)) < 0.0001F;
    }
}
