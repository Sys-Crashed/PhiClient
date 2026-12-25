package org.dpdns.syscrashed.phiclient.management.render;

/**
 * Dependency-free checks for the old-animation sneak eye-height curve (package
 * {@code org.dpdns.syscrashed.phiclient.management.render}).
 */
public final class OldAnimationStateCheck {

    private OldAnimationStateCheck() {
    }

    /**
     * Verifies immediate lowering, half-step recovery and partial-tick interpolation.
     *
     * @return true when the state follows the legacy sneak curve.
     */
    public static boolean followsLegacySneakCurve() {
        OldAnimationSneakState state = new OldAnimationSneakState();
        if (Math.abs(state.interpolate(0.5F, 1.62F) - 1.62F) > 0.0001F) {
            return false;
        }

        state.sample(1.62F);
        state.sample(1.54F);
        if (Math.abs(state.interpolate(0.0F, 1.62F) - 1.62F) > 0.0001F
                || Math.abs(state.interpolate(1.0F, 1.62F) - 1.54F) > 0.0001F) {
            return false;
        }

        state.sample(1.54F);
        if (Math.abs(state.interpolate(0.5F, 1.62F) - 1.54F) > 0.0001F) {
            return false;
        }

        state.sample(1.62F);
        if (Math.abs(state.interpolate(0.5F, 1.54F) - 1.56F) > 0.0001F) {
            return false;
        }
        state.sample(1.62F);
        if (Math.abs(state.interpolate(0.5F, 1.54F) - 1.59F) > 0.0001F) {
            return false;
        }

        state.reset();
        return Math.abs(state.interpolate(0.5F, 1.62F) - 1.62F) <= 0.0001F;
    }
}
