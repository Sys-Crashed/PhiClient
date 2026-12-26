package org.dpdns.syscrashed.phiclient.gui.util;

/**
 * Deterministic checks for the shared frame-rate-independent interface motion value
 * (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 */
public final class PhiMotionValueCheck {

    private PhiMotionValueCheck() {
    }

    /**
     * Verifies that a continuous small step eases instead of snapping past the draw curve.
     *
     * @return true when the small target change remains between the start and target values.
     */
    public static boolean continuousSmallStepEases() {
        PhiMotionValue value = new PhiMotionValue(0.5F, 0L);
        float next = value.updateContinuous(0.5125F, 16.0F, 16L);
        return next > 0.5F && next < 0.5125F;
    }

    /**
     * Verifies that the discrete mode keeps its existing snap behavior for toggle-like values.
     *
     * @return true when a small discrete target difference is settled immediately.
     */
    public static boolean discreteSmallStepSnaps() {
        PhiMotionValue value = new PhiMotionValue(0.5F, 0L);
        return Math.abs(value.update(0.5125F, 16.0F, 16L) - 0.5125F) < 0.0001F;
    }

    /**
     * Verifies that a continuous target converges monotonically over several frames.
     *
     * @return true when each frame moves closer to the target without overshooting.
     */
    public static boolean continuousMotionConvergesMonotonically() {
        PhiMotionValue value = new PhiMotionValue(0.25F, 0L);
        float first = value.updateContinuous(1.0F, 16.0F, 16L);
        float second = value.updateContinuous(1.0F, 16.0F, 32L);
        float third = value.updateContinuous(1.0F, 16.0F, 64L);
        return first > 0.25F && second > first && third > second && third < 1.0F;
    }

    /**
     * Verifies that immediate positioning clamps and does not retain an old animated value.
     *
     * @return true when explicit positioning starts from the requested normalized value.
     */
    public static boolean immediatePositionClampsAndReplacesValue() {
        PhiMotionValue value = new PhiMotionValue(0.75F, 0L);
        value.setValue(0.25F);
        boolean low = Math.abs(value.getValue() - 0.25F) < 0.0001F;
        value.setValue(2.0F);
        return low && Math.abs(value.getValue() - 1.0F) < 0.0001F;
    }
}
