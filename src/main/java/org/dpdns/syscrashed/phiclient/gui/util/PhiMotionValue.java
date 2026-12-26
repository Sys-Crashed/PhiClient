package org.dpdns.syscrashed.phiclient.gui.util;

/**
 * Frame-rate independent scalar smoothing for small interface transitions (package
 * {@code org.dpdns.syscrashed.phiclient.gui.util}).
 *
 * <p>The value follows a target in {@code [0, 1]} with the same response family as SoarClient's
 * {@code SimpleAnimation}: speed 16 is used for key-press and module-control feedback and speed 14
 * for HUD editor selection feedback. Discrete targets snap small remaining differences, while
 * continuous targets preserve the easing curve for small slider steps. Exponential interpolation
 * keeps the visual response consistent across frame rates without allocating temporary objects in
 * the draw path.</p>
 */
public final class PhiMotionValue {

    private static final float REFERENCE_SPEED = 16.0F;
    private static final float REFERENCE_TIME_CONSTANT_MS = 80.0F;
    private static final float MAX_SPEED = 28.0F;
    private static final float SNAP_THRESHOLD = 0.03F;

    private float value;
    private long lastUpdateMs;

    /**
     * Creates a value starting at zero.
     */
    public PhiMotionValue() {
        this(0.0F, System.currentTimeMillis());
    }

    /**
     * Creates a value starting at an explicit normalized position.
     *
     * @param initialValue the initial value, clamped into {@code [0, 1]}.
     */
    public PhiMotionValue(float initialValue) {
        this(initialValue, System.currentTimeMillis());
    }

    /**
     * Creates a value with an explicit starting time.
     *
     * @param initialValue the initial value, clamped into {@code [0, 1]}.
     * @param nowMs        the current time in milliseconds.
     */
    PhiMotionValue(float initialValue, long nowMs) {
        this.value = clamp01(initialValue);
        this.lastUpdateMs = nowMs;
    }

    /**
     * Advances the value towards a target using the current time.
     *
     * @param target the target in {@code [0, 1]}.
     * @param speed  the Soar-style speed; values are clamped to {@code [0, 28]}.
     * @return the updated value.
     */
    public float update(float target, float speed) {
        return update(target, speed, System.currentTimeMillis());
    }

    /**
     * Advances the value towards a target using an explicit frame time.
     *
     * @param target the target in {@code [0, 1]}.
     * @param speed  the Soar-style speed; values are clamped to {@code [0, 28]}.
     * @param nowMs  the current time in milliseconds.
     * @return the updated value.
     */
    public float update(float target, float speed, long nowMs) {
        return advance(target, speed, nowMs, true);
    }

    /**
     * Advances a continuous value towards a target using the current time.
     *
     * <p>Unlike {@link #update(float, float)}, this method does not snap small remaining
     * differences to the target. Continuous controls such as sliders use it so a small step does
     * not bypass easing.</p>
     *
     * @param target the target in {@code [0, 1]}.
     * @param speed  the Soar-style speed; values are clamped to {@code [0, 28]}.
     * @return the updated value.
     */
    public float updateContinuous(float target, float speed) {
        return updateContinuous(target, speed, System.currentTimeMillis());
    }

    /**
     * Advances a continuous value towards a target using an explicit frame time.
     *
     * @param target the target in {@code [0, 1]}.
     * @param speed  the Soar-style speed; values are clamped to {@code [0, 28]}.
     * @param nowMs  the current time in milliseconds.
     * @return the updated value.
     */
    public float updateContinuous(float target, float speed, long nowMs) {
        return advance(target, speed, nowMs, false);
    }

    /**
     * Immediately positions the value without animating towards a target.
     *
     * @param value the new value, clamped into {@code [0, 1]}.
     */
    public void setValue(float value) {
        this.value = clamp01(value);
        this.lastUpdateMs = System.currentTimeMillis();
    }

    private float advance(float target, float speed, long nowMs, boolean snapToTarget) {
        if (nowMs <= this.lastUpdateMs) {
            return this.value;
        }

        long deltaMs = nowMs - this.lastUpdateMs;
        this.lastUpdateMs = nowMs;
        if (speed <= 0.0F || Float.isNaN(speed) || Float.isInfinite(speed)
                || Float.isNaN(target) || Float.isInfinite(target)) {
            return this.value;
        }

        float clampedSpeed = Math.min(speed, MAX_SPEED);
        float timeConstantMs = REFERENCE_TIME_CONSTANT_MS * REFERENCE_SPEED / clampedSpeed;
        float blend = 1.0F - (float) Math.exp(-deltaMs / timeConstantMs);
        float normalizedTarget = clamp01(target);
        this.value += (normalizedTarget - this.value) * blend;

        if (snapToTarget && Math.abs(normalizedTarget - this.value) < SNAP_THRESHOLD) {
            this.value = normalizedTarget;
        }
        return this.value;
    }

    /**
     * @return the current value in {@code [0, 1]}.
     */
    public float getValue() {
        return this.value;
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
