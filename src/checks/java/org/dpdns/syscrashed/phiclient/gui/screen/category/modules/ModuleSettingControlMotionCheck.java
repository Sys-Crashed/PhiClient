package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

/**
 * Pure geometry checks for the animated module setting controls
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 */
public final class ModuleSettingControlMotionCheck {

    private ModuleSettingControlMotionCheck() {
    }

    /**
     * Verifies the numeric slider's Soar-style geometry and value-label slide.
     *
     * @return true when track, thumb and value-label movement match the documented design.
     */
    public static boolean sliderMetricsMatchDesign() {
        return close(ModuleNumberSettingRow.trackHeight(1.0F), 4.0F)
                && close(ModuleNumberSettingRow.trackHeight(2.0F), 8.0F)
                && close(ModuleNumberSettingRow.thumbDiameter(1.0F), 8.0F)
                && close(ModuleNumberSettingRow.thumbDiameter(2.0F), 16.0F)
                && close(ModuleNumberSettingRow.valueRise(1.0F, 0.0F), 0.0F)
                && close(ModuleNumberSettingRow.valueRise(1.0F, 1.0F), 2.0F);
    }

    /**
     * Verifies that the circular thumb is inset symmetrically within the full track.
     *
     * @return true when the thumb center follows a monotonic inset travel.
     */
    public static boolean sliderTravelMatchesDesign() {
        float trackX = 100.0F;
        float trackWidth = 80.0F;
        float start = ModuleNumberSettingRow.thumbCenterX(trackX, trackWidth, 1.0F, 0.0F);
        float middle = ModuleNumberSettingRow.thumbCenterX(trackX, trackWidth, 1.0F, 0.5F);
        float end = ModuleNumberSettingRow.thumbCenterX(trackX, trackWidth, 1.0F, 1.0F);
        return close(start, 104.0F) && close(middle, 140.0F) && close(end, 176.0F)
                && close(ModuleNumberSettingRow.thumbX(trackX, trackWidth, 1.0F, 1.0F), 172.0F);
    }

    /**
     * Verifies that the accent fill grows monotonically beneath the circular thumb.
     *
     * @return true when fill edges stay bounded and increase with the slider ratio.
     */
    public static boolean sliderFillMatchesDesign() {
        float atZero = ModuleNumberSettingRow.fillWidth(100.0F, 80.0F, 1.0F, 0.0F);
        float halfway = ModuleNumberSettingRow.fillWidth(100.0F, 80.0F, 1.0F, 0.5F);
        float atOne = ModuleNumberSettingRow.fillWidth(100.0F, 80.0F, 1.0F, 1.0F);
        return close(atZero, 4.0F) && halfway > atZero && atOne > halfway
                && atOne < 80.0F && close(halfway, 40.0F);
    }

    /**
     * Verifies the selector label's Soar-style direction, travel and alpha endpoints.
     *
     * @return true when left/right changes enter from opposite sides and settle at center.
     */
    public static boolean choiceLabelMatchesDesign() {
        return close(ModuleChoiceSettingRow.labelOffsetX(1, 0.0F, 1.0F), 22.0F)
                && close(ModuleChoiceSettingRow.labelOffsetX(-1, 0.0F, 1.0F), -22.0F)
                && close(ModuleChoiceSettingRow.labelOffsetX(1, 1.0F, 1.0F), 0.0F)
                && close(ModuleChoiceSettingRow.labelOffsetX(-1, 1.0F, 1.0F), 0.0F)
                && close(ModuleChoiceSettingRow.labelAlpha(0.0F), 0.0F)
                && close(ModuleChoiceSettingRow.labelAlpha(1.0F), 1.0F)
                && ModuleChoiceSettingRow.directionForOptionChange(1, 0) == 1
                && ModuleChoiceSettingRow.directionForOptionChange(0, 1) == -1;
    }

    /**
     * Verifies the selector arrow's rest and focused displacement.
     *
     * @return true when arrows stay fixed at rest and move outward by 1.5 design pixels.
     */
    public static boolean choiceArrowFeedbackMatchesDesign() {
        float halfway = ModuleChoiceSettingRow.arrowTravel(1.0F, 0.5F);
        return close(ModuleChoiceSettingRow.arrowTravel(1.0F, 0.0F), 0.0F)
                && close(ModuleChoiceSettingRow.arrowTravel(1.0F, 1.0F), 1.5F)
                && halfway > 0.0F && halfway < 1.5F;
    }

    private static boolean close(float actual, float expected) {
        return Math.abs(actual - expected) < 0.0001F;
    }

}
