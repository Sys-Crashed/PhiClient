package org.dpdns.syscrashed.phiclient.management.render;

/**
 * Pure transient state for camera zoom (package
 * {@code org.dpdns.syscrashed.phiclient.management.render}).
 *
 * <p>The state owns the held factor, wheel bounds, frame-time transition curve and temporary
 * smooth-camera ownership. Time is injected into animation updates so the behavior is
 * deterministic in checks and independent of the real render rate.</p>
 */
public final class ZoomState {

    /** Minimum wheel-adjusted FOV multiplier. */
    public static final float MIN_FACTOR = 0.06F;

    /** Maximum wheel-adjusted FOV multiplier. */
    public static final float MAX_FACTOR = 0.98F;

    /** Multiplier change applied by one wheel event. */
    public static final float SCROLL_STEP = 0.03F;

    /** Maximum animation speed accepted by the transition curve. */
    public static final float MAX_ANIMATION_SPEED = 28.0F;

    /** Difference below which the transition settles on its target. */
    public static final float SNAP_DISTANCE = 0.03F;

    private boolean active;
    private float currentFactor = 1.0F;
    private float animationValue;
    private long lastUpdateNanos;
    private boolean smoothCameraCaptured;
    private boolean previousSmoothCamera;

    /**
     * Creates state using the standard zero-origin animation start and current wall time.
     */
    public ZoomState() {
        this(0.0F, System.nanoTime());
    }

    /**
     * Creates state with explicit animation and clock origins.
     *
     * @param initialAnimation the initial animated FOV multiplier.
     * @param nowNanos          the initial animation timestamp.
     */
    public ZoomState(float initialAnimation, long nowNanos) {
        this.animationValue = isFinite(initialAnimation) ? initialAnimation : 1.0F;
        this.lastUpdateNanos = nowNanos;
    }

    /**
     * Begins a held-zoom session at the reciprocal of the configured divisor.
     *
     * @param divisor the configured zoom factor.
     * @return true when an inactive state entered zoom.
     */
    public boolean beginForDivisor(float divisor) {
        if (this.active) {
            return false;
        }
        float safeDivisor = isFinite(divisor) && divisor > 0.0F ? divisor : 1.0F;
        this.active = true;
        // A zoom may only narrow FOV. Clamp defensively so an invalid divisor cannot push the
        // projection past 180 degrees and flip both screen axes.
        this.currentFactor = clamp(1.0F / safeDivisor, MIN_FACTOR, 1.0F);
        return true;
    }

    /**
     * Ends the held-zoom session and immediately restores the base multiplier target.
     *
     * @return true when an active state was released.
     */
    public boolean release() {
        if (!this.active) {
            return false;
        }
        this.active = false;
        this.currentFactor = 1.0F;
        return true;
    }

    /**
     * Applies one raw wheel value while zoom is active.
     *
     * @param wheel the raw LWJGL wheel delta.
     * @return true when the multiplier changed.
     */
    public boolean scroll(int wheel) {
        if (!this.active || wheel == 0) {
            return false;
        }
        float previous = this.currentFactor;
        if (wheel < 0) {
            this.currentFactor = Math.min(MAX_FACTOR, this.currentFactor + SCROLL_STEP);
        } else {
            this.currentFactor = Math.max(MIN_FACTOR, this.currentFactor - SCROLL_STEP);
        }
        return Float.compare(previous, this.currentFactor) != 0;
    }

    /**
     * Replaces the active multiplier, for example after the factor setting changes.
     *
     * @param factor the new FOV multiplier.
     * @return true when the active multiplier changed.
     */
    public boolean setCurrentFactor(float factor) {
        if (!this.active || !isFinite(factor)) {
            return false;
        }
        float clamped = clamp(factor, MIN_FACTOR, MAX_FACTOR);
        if (Float.compare(this.currentFactor, clamped) == 0) {
            return false;
        }
        this.currentFactor = clamped;
        return true;
    }

    /**
     * Advances the animated multiplier toward the current target.
     *
     * @param smoothZoom whether animation is enabled.
     * @param speed      the configured smooth transition speed.
     * @param nowNanos   the current monotonic timestamp.
     */
    public void updateAnimation(boolean smoothZoom, float speed, long nowNanos) {
        if (!smoothZoom) {
            this.animationValue = this.currentFactor;
            this.lastUpdateNanos = nowNanos;
            return;
        }

        double deltaMs = nowNanos >= this.lastUpdateNanos
                ? (nowNanos - this.lastUpdateNanos) / 1000000.0D : 0.0D;
        this.lastUpdateNanos = nowNanos;
        float clampedSpeed = isFinite(speed)
                ? clamp(speed, 0.0F, MAX_ANIMATION_SPEED) : 0.0F;
        double deltaValue = 0.0D;
        if (clampedSpeed != 0.0F) {
            deltaValue = Math.abs(this.currentFactor - this.animationValue) * 0.35D
                    / (10.0D / (double) clampedSpeed);
        }
        this.animationValue = calculateCompensation(this.currentFactor,
                this.animationValue, deltaValue, deltaMs);
    }

    /**
     * Computes one frame of the reference compensation curve.
     *
     * @param target  the desired multiplier.
     * @param current the current multiplier.
     * @param speed   the frame-scaled compensation speed.
     * @param deltaMs elapsed milliseconds, including fractional sub-millisecond time.
     * @return the compensated multiplier, never crossing the target.
     */
    public static float calculateCompensation(float target, float current, double speed,
                                              double deltaMs) {
        if (!isFinite(target) || !isFinite(current) || !isFinite(speed) || speed <= 0.0D) {
            return current;
        }

        double delta = Math.max(0.0D, deltaMs);
        double add = delta * (speed / 50.0D);
        float difference = current - target;
        if (difference > speed) {
            if (current - add > target) {
                current -= (float) add;
            } else {
                current = target;
            }
        } else if (difference < -speed) {
            if (current + add < target) {
                current += (float) add;
            } else {
                current = target;
            }
        } else if (Math.abs(current - target) < SNAP_DISTANCE) {
            current = target;
        }
        return current;
    }

    /**
     * @return the active or released FOV target multiplier.
     */
    public float getCurrentFactor() {
        return this.currentFactor;
    }

    /**
     * @return the animated FOV multiplier.
     */
    public float getAnimationValue() {
        return this.animationValue;
    }

    /**
     * @param smoothZoom whether smooth zoom is enabled.
     * @return the multiplier to apply to the vanilla FOV result.
     */
    public float getFovMultiplier(boolean smoothZoom) {
        float multiplier = smoothZoom ? this.animationValue : this.currentFactor;
        return isFinite(multiplier) ? multiplier : 1.0F;
    }

    /**
     * Reports whether a rendered FOV change widens the view and can expose chunks that were
     * absent from the previous visible render list.
     *
     * @param previous previous rendered FOV multiplier.
     * @param current  current rendered FOV multiplier.
     * @return true when the view widened by a meaningful amount.
     */
    public static boolean widensView(float previous, float current) {
        return isFinite(previous) && isFinite(current) && current > previous + 0.00001F;
    }

    /** @return true while the binding is held. */
    public boolean isActive() {
        return this.active;
    }

    /**
     * Captures the player's current smooth-camera value once for the active zoom session.
     *
     * @param currentValue the value in GameSettings before the temporary override.
     * @return true when a new value was captured.
     */
    public boolean captureSmoothCamera(boolean currentValue) {
        if (this.smoothCameraCaptured) {
            return false;
        }
        this.smoothCameraCaptured = true;
        this.previousSmoothCamera = currentValue;
        return true;
    }

    /** @return true when a smooth-camera value is waiting to be restored. */
    public boolean hasSmoothCameraOverride() {
        return this.smoothCameraCaptured;
    }

    /**
     * @return the player's smooth-camera value captured before the temporary override.
     */
    public boolean getPreviousSmoothCamera() {
        return this.previousSmoothCamera;
    }

    /** Clears temporary smooth-camera ownership after restoring the saved value. */
    public void clearSmoothCameraOverride() {
        this.smoothCameraCaptured = false;
    }

    /**
     * Restores every transient value to its disabled state.
     *
     * @param nowNanos the animation timestamp used after the reset.
     */
    public void reset(long nowNanos) {
        this.active = false;
        this.currentFactor = 1.0F;
        this.animationValue = 1.0F;
        this.lastUpdateNanos = nowNanos;
        this.smoothCameraCaptured = false;
        this.previousSmoothCamera = false;
    }

    private static boolean isFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static float clamp(float value, float minimum, float maximum) {
        return value < minimum ? minimum : (value > maximum ? maximum : value);
    }
}
