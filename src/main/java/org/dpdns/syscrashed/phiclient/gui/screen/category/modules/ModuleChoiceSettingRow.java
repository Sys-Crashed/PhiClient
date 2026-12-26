package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiChoiceSetting;
import org.lwjgl.nanovg.NanoVG;

/**
 * Enum choice setting row with a compact left/right selector (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The control mirrors SoarClient's module combo box: arrows on both ends cycle through the
 * declared options with wraparound, while the centered label shows the localized active option.</p>
 *
 * @param <E> the enum value type.
 */
public final class ModuleChoiceSettingRow<E extends Enum<E>> extends ModuleSettingRow {

    private static final float CONTROL_WIDTH = 126.0F;
    private static final float CONTROL_HEIGHT = 26.0F;
    private static final float ARROW_ZONE = 24.0F;
    private static final float INNER_PADDING = 5.0F;

    private final PhiChoiceSetting<E> setting;

    /**
     * Creates a choice setting row.
     *
     * @param module       the owning module.
     * @param setting      the choice setting displayed by this row.
     * @param uiScale      the design scale factor.
     * @param cornerRadius the scaled row corner radius.
     */
    public ModuleChoiceSettingRow(PhiModule module, PhiChoiceSetting<E> setting, float uiScale,
                                  float cornerRadius) {
        super(module, setting, uiScale, cornerRadius);
        this.setting = setting;
    }

    @Override
    public void syncState() {
        // The control reads the authoritative enum value directly.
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
        int background = PhiTheme.mix(PhiTheme.level4(), PhiTheme.level5(),
                getHoverProgress() * 0.55F);
        nvg.drawSkewRect(controlX, controlY, drawWidth, controlHeight, radius, background);

        float innerLeft = innerLeft();
        float innerRight = innerRight();
        float centerY = controlY + controlHeight * 0.5F;
        float arrowSize = 14.0F * this.uiScale;
        float arrowY = centerY - arrowSize * 0.5F;
        float arrowZone = ARROW_ZONE * this.uiScale;
        nvg.drawTextCentered("<", innerLeft + arrowZone * 0.5F, arrowY,
                PhiTheme.accent(), arrowSize, Fonts.REGULAR);
        nvg.drawTextCentered(">", innerRight - arrowZone * 0.5F, arrowY,
                PhiTheme.accent(), arrowSize, Fonts.REGULAR);

        E current = this.setting.getValue();
        String label = PhiI18n.get("setting." + moduleId() + "." + this.setting.getKey()
                + ".option." + this.setting.getOptionId(current));
        float labelSize = 12.0F * this.uiScale;
        float labelY = centerY - labelSize * 0.5F;
        float labelWidth = Math.max(0.0F, innerRight - innerLeft - arrowZone * 2.0F);
        FittedText.drawAligned(nvg, label, (innerLeft + innerRight) * 0.5F, labelY,
                labelWidth, NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_TOP,
                PhiTheme.textPrimary(), labelSize, Fonts.REGULAR);
    }

    @Override
    protected void handleClick(int mouseX, int mouseY) {
        float controlY = controlY();
        float controlHeight = CONTROL_HEIGHT * this.uiScale;
        if (mouseY < controlY || mouseY > controlY + controlHeight) {
            return;
        }

        float innerLeft = innerLeft();
        float innerRight = innerRight();
        float arrowZone = ARROW_ZONE * this.uiScale;
        if (mouseX >= innerLeft && mouseX <= innerLeft + arrowZone) {
            requestValue(this.setting.getOptionId(this.setting.previous()));
        } else if (mouseX >= innerRight - arrowZone && mouseX <= innerRight) {
            requestValue(this.setting.getOptionId(this.setting.next()));
        }
    }

    private float controlX() {
        return contentRight() - CONTROL_WIDTH * this.uiScale;
    }

    private float controlY() {
        return this.y + (this.height - CONTROL_HEIGHT * this.uiScale) * 0.5F;
    }

    private float drawWidth() {
        float controlHeight = CONTROL_HEIGHT * this.uiScale;
        return CONTROL_WIDTH * this.uiScale - PhiSkew.offset(controlHeight);
    }

    private float innerLeft() {
        float controlHeight = CONTROL_HEIGHT * this.uiScale;
        return PhiSkew.contentLeft(controlX(), controlHeight, INNER_PADDING * this.uiScale);
    }

    private float innerRight() {
        return PhiSkew.contentRight(controlX(), drawWidth(), INNER_PADDING * this.uiScale);
    }
}
