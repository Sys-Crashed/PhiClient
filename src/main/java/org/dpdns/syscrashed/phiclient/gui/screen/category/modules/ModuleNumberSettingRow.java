package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import java.util.Locale;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiNumberSetting;
import org.lwjgl.input.Mouse;
import org.lwjgl.nanovg.NanoVG;

/**
 * Bounded numeric setting row with a compact slider control (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>Dragging updates a local preview; the value is committed through
 * {@code PhiModuleManager} once on release, avoiding a disk write for every pointer pixel. The
 * committed value is snapped to the setting's declared step.</p>
 */
public final class ModuleNumberSettingRow extends ModuleSettingRow {

    private static final float CONTROL_WIDTH = 126.0F;
    private static final float VALUE_WIDTH = 38.0F;
    private static final float CONTROL_GAP = 8.0F;
    private static final float TRACK_HEIGHT = 6.0F;
    private static final float THUMB_SIZE = 12.0F;
    private static final float HIT_PADDING = 6.0F;

    private final PhiNumberSetting setting;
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
        float trackHeight = TRACK_HEIGHT * this.uiScale;
        float trackY = trackY();
        float ratio = (this.previewValue - this.setting.getMinimum())
                / (this.setting.getMaximum() - this.setting.getMinimum());
        ratio = clamp(ratio, 0.0F, 1.0F);

        int trackColor = PhiTheme.mix(PhiTheme.level4(), PhiTheme.level5(),
                getHoverProgress() * 0.55F);
        nvg.drawRoundedRect(trackX, trackY, trackWidth, trackHeight, trackHeight * 0.5F,
                trackColor);

        float filled = trackWidth * ratio;
        if (filled > 0.0F) {
            nvg.drawRoundedRect(trackX, trackY, filled, trackHeight, trackHeight * 0.5F,
                    PhiTheme.accent());
        }

        float thumbSize = THUMB_SIZE * this.uiScale * (this.dragging ? 1.15F : 1.0F);
        float thumbX = clamp(trackX + filled, trackX, trackX + trackWidth);
        float thumbY = this.y + (this.height - thumbSize) * 0.5F;
        nvg.drawRoundedRect(thumbX - thumbSize * 0.5F, thumbY, thumbSize, thumbSize,
                thumbSize * 0.5F, PhiTheme.accent());

        String value = String.format(Locale.ROOT, "%.2f", this.previewValue);
        float valueSize = 11.5F * this.uiScale;
        float valueY = this.y + (this.height - valueSize) * 0.5F;
        FittedText.drawAligned(nvg, value, contentRight(), valueY, VALUE_WIDTH * this.uiScale,
                NanoVG.NVG_ALIGN_RIGHT | NanoVG.NVG_ALIGN_TOP, PhiTheme.textPrimary(),
                valueSize, Fonts.REGULAR);
    }

    @Override
    protected void handleClick(int mouseX, int mouseY) {
        float trackY = trackY();
        float hitPadding = HIT_PADDING * this.uiScale;
        if (mouseY < trackY - hitPadding
                || mouseY > trackY + TRACK_HEIGHT * this.uiScale + hitPadding) {
            return;
        }
        if (mouseX < trackX() - hitPadding || mouseX > trackX() + trackWidth() + hitPadding) {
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
        float ratio = clamp((mouseX - trackX()) / trackWidth(), 0.0F, 1.0F);
        float raw = this.setting.getMinimum()
                + ratio * (this.setting.getMaximum() - this.setting.getMinimum());
        return this.setting.snap(raw);
    }

    private float trackX() {
        return contentRight() - CONTROL_WIDTH * this.uiScale;
    }

    private float trackWidth() {
        return Math.max(4.0F, (CONTROL_WIDTH - VALUE_WIDTH - CONTROL_GAP) * this.uiScale);
    }

    private float trackY() {
        return this.y + (this.height - TRACK_HEIGHT * this.uiScale) * 0.5F;
    }

    private static float clamp(float value, float minimum, float maximum) {
        return value < minimum ? minimum : (value > maximum ? maximum : value);
    }
}
