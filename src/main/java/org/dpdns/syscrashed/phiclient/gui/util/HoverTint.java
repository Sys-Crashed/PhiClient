package org.dpdns.syscrashed.phiclient.gui.util;

/**
 * The shared hover ramps of the interface
 * (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 *
 * <p>Every hover of the interface ramps toward its target instead of jumping to it: a control
 * takes 120 ms to reach the hovered state and 420 ms to leave it again, a navigation entry is a
 * little quicker (110 ms and 380 ms). The two pairs are kept apart on purpose - the navigation
 * reacts faster than a control, so mixing the numbers would change the feel of the interface.</p>
 */
public final class HoverTint {

    /** How long a control needs to reach the hovered state (milliseconds). */
    public static final float CONTROL_IN = 120.0F;

    /** How long a control needs to leave the hovered state (milliseconds). */
    public static final float CONTROL_OUT = 420.0F;

    /** How long a navigation entry needs to reach the hovered state (milliseconds). */
    public static final float NAV_IN = 110.0F;

    /** How long a navigation entry needs to leave the hovered state (milliseconds). */
    public static final float NAV_OUT = 380.0F;

    private HoverTint() {
    }

    /**
     * Moves a hover amount of a control toward its target.
     *
     * @param current the current amount.
     * @param hovered true when the element is hovered.
     * @param deltaMs the time since the last frame.
     * @return the new amount.
     */
    public static float approach(float current, boolean hovered, float deltaMs) {
        return approach(current, hovered, deltaMs, CONTROL_IN, CONTROL_OUT);
    }

    /**
     * Moves a hover amount of a navigation entry toward its target.
     *
     * @param current the current amount.
     * @param hovered true when the element is hovered.
     * @param deltaMs the time since the last frame.
     * @return the new amount.
     */
    public static float navApproach(float current, boolean hovered, float deltaMs) {
        return approach(current, hovered, deltaMs, NAV_IN, NAV_OUT);
    }

    /**
     * Moves a hover amount toward its target with the given durations.
     *
     * @param current the current amount.
     * @param hovered true when the element is hovered.
     * @param deltaMs the time since the last frame.
     * @param inMs    the duration of the way in.
     * @param outMs   the duration of the way out.
     * @return the new amount.
     */
    public static float approach(float current, boolean hovered, float deltaMs, float inMs, float outMs) {
        return hovered
                ? Math.min(1.0F, current + deltaMs / inMs)
                : Math.max(0.0F, current - deltaMs / outMs);
    }
}