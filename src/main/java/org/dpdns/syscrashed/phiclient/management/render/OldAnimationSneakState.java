package org.dpdns.syscrashed.phiclient.management.render;

/**
 * Frame-to-frame eye-height state for the legacy sneak camera motion (package
 * {@code org.dpdns.syscrashed.phiclient.management.render}).
 *
 * <p>The legacy camera lowers immediately when sneak starts and rises halfway toward the standing
 * eye height each render update. Camera rendering interpolates between the previous and current
 * values with the frame partial tick, matching the behavior used by the reference old-animation
 * implementation while keeping the calculation independently testable.</p>
 */
public final class OldAnimationSneakState {

    private boolean initialized;
    private float previousEyeHeight;
    private float currentEyeHeight;

    /**
     * Clears the sampled camera height, for example when the render-view entity changes.
     */
    public void reset() {
        this.initialized = false;
        this.previousEyeHeight = 0.0F;
        this.currentEyeHeight = 0.0F;
    }

    /**
     * Advances the legacy sneak eye-height curve.
     *
     * @param targetEyeHeight the current render-view entity eye height.
     */
    public void sample(float targetEyeHeight) {
        if (!isFinite(targetEyeHeight)) {
            return;
        }
        if (!this.initialized) {
            this.initialized = true;
            this.previousEyeHeight = targetEyeHeight;
            this.currentEyeHeight = targetEyeHeight;
            return;
        }

        this.previousEyeHeight = this.currentEyeHeight;
        if (targetEyeHeight < this.currentEyeHeight) {
            this.currentEyeHeight = targetEyeHeight;
        } else {
            this.currentEyeHeight += (targetEyeHeight - this.currentEyeHeight) * 0.5F;
        }
    }

    /**
     * Interpolates the legacy eye height for the current frame.
     *
     * @param partialTicks the frame interpolation factor.
     * @param fallback     the vanilla eye height used before sampling.
     * @return the interpolated eye height.
     */
    public float interpolate(float partialTicks, float fallback) {
        if (!this.initialized || !isFinite(partialTicks)) {
            return fallback;
        }
        float clamped = Math.max(0.0F, Math.min(1.0F, partialTicks));
        return this.previousEyeHeight
                + (this.currentEyeHeight - this.previousEyeHeight) * clamped;
    }

    private static boolean isFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }
}
