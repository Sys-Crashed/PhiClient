package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiMotionValue;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiChoiceSetting;
import org.lwjgl.nanovg.NanoVG;

/**
 * Enum choice setting row with a compact left/right selector (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The control mirrors SoarClient's module combo box: arrows on both ends cycle through the
 * declared options with wraparound, while the centered label shows the localized active option.
 * The incoming label slides and fades in from the direction of the clicked arrow, and each arrow
 * moves outward smoothly while focused.</p>
 *
 * @param <E> the enum value type.
 */
public final class ModuleChoiceSettingRow<E extends Enum<E>> extends ModuleSettingRow {

    private static final float CONTROL_WIDTH = 126.0F;
    private static final float CONTROL_HEIGHT = 26.0F;
    private static final float ARROW_ZONE = 24.0F;
    private static final float INNER_PADDING = 5.0F;
    private static final float LABEL_SPEED = 16.0F;
    private static final float ARROW_SPEED = 20.0F;
    private static final float LABEL_TRAVEL = 22.0F;
    private static final float ARROW_TRAVEL = 1.5F;

    private final PhiChoiceSetting<E> setting;
    private final PhiMotionValue labelMotion = new PhiMotionValue(1.0F);
    private final PhiMotionValue leftArrowMotion = new PhiMotionValue();
    private final PhiMotionValue rightArrowMotion = new PhiMotionValue();

    private int displayedOptionIndex;
    private String pendingOptionId;
    private int pendingDirection;
    private int labelDirection;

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
        this.displayedOptionIndex = setting.getValue().ordinal();
    }

    /**
     * Creates a choice row outside the module registry.
     *
     * @param settingNamespace localization namespace.
     * @param setting          the choice setting displayed by this row.
     * @param uiScale          the design scale factor.
     * @param cornerRadius     the scaled row corner radius.
     */
    public ModuleChoiceSettingRow(String settingNamespace, PhiChoiceSetting<E> setting,
                                  float uiScale, float cornerRadius) {
        super(settingNamespace, setting, uiScale, cornerRadius);
        this.setting = setting;
        this.displayedOptionIndex = setting.getValue().ordinal();
    }

    @Override
    public void syncState() {
        E current = this.setting.getValue();
        int currentIndex = current.ordinal();
        if (currentIndex == this.displayedOptionIndex) {
            clearPendingTransition();
            return;
        }

        String optionId = this.setting.getOptionId(current);
        int direction = optionId.equals(this.pendingOptionId) && this.pendingDirection != 0
                ? this.pendingDirection
                : directionForOptionChange(this.displayedOptionIndex, currentIndex);
        this.displayedOptionIndex = currentIndex;
        this.labelDirection = direction;
        this.labelMotion.setValue(0.0F);
        clearPendingTransition();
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
        boolean insideControlY = mouseY >= controlY && mouseY <= controlY + controlHeight;
        boolean leftFocused = insideControlY
                && mouseX >= innerLeft && mouseX <= innerLeft + arrowZone;
        boolean rightFocused = insideControlY
                && mouseX >= innerRight - arrowZone && mouseX <= innerRight;
        float leftFeedback = this.leftArrowMotion.update(leftFocused ? 1.0F : 0.0F,
                ARROW_SPEED);
        float rightFeedback = this.rightArrowMotion.update(rightFocused ? 1.0F : 0.0F,
                ARROW_SPEED);
        int leftArrowColor = PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.accent(),
                leftFeedback);
        int rightArrowColor = PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.accent(),
                rightFeedback);
        nvg.drawTextCentered("<", innerLeft + arrowZone * 0.5F
                        - arrowTravel(this.uiScale, leftFeedback), arrowY,
                leftArrowColor, arrowSize, Fonts.REGULAR);
        nvg.drawTextCentered(">", innerRight - arrowZone * 0.5F
                        + arrowTravel(this.uiScale, rightFeedback), arrowY,
                rightArrowColor, arrowSize, Fonts.REGULAR);

        E current = this.setting.getValue();
        String label = PhiI18n.get("setting." + moduleId() + "." + this.setting.getKey()
                + ".option." + this.setting.getOptionId(current));
        float labelSize = 12.0F * this.uiScale;
        float labelY = centerY - labelSize * 0.5F;
        float labelWidth = Math.max(0.0F, innerRight - innerLeft - arrowZone * 2.0F);
        float labelProgress = this.labelMotion.update(1.0F, LABEL_SPEED);
        float labelX = (innerLeft + innerRight) * 0.5F
                + labelOffsetX(this.labelDirection, labelProgress, this.uiScale);
        int labelColor = PhiTheme.withAlpha(PhiTheme.textPrimary(),
                labelAlpha(labelProgress));
        FittedText.drawAligned(nvg, label, labelX, labelY,
                labelWidth, NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_TOP,
                labelColor, labelSize, Fonts.REGULAR);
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
            selectOption(this.setting.previous(), 1);
        } else if (mouseX >= innerRight - arrowZone && mouseX <= innerRight) {
            selectOption(this.setting.next(), -1);
        }
    }

    private void selectOption(E option, int direction) {
        String optionId = this.setting.getOptionId(option);
        this.pendingOptionId = optionId;
        this.pendingDirection = direction;
        requestValue(optionId);
    }

    private void clearPendingTransition() {
        this.pendingOptionId = null;
        this.pendingDirection = 0;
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

    static int directionForOptionChange(int previousIndex, int nextIndex) {
        return nextIndex < previousIndex ? 1 : -1;
    }

    static float labelOffsetX(int direction, float progress, float uiScale) {
        float remaining = 1.0F - clamp(progress, 0.0F, 1.0F);
        return direction * LABEL_TRAVEL * uiScale * remaining;
    }

    static float labelAlpha(float progress) {
        return clamp(progress, 0.0F, 1.0F);
    }

    static float arrowTravel(float uiScale, float feedback) {
        return ARROW_TRAVEL * uiScale * clamp(feedback, 0.0F, 1.0F);
    }

    private static float clamp(float value, float minimum, float maximum) {
        return value < minimum ? minimum : (value > maximum ? maximum : value);
    }
}
