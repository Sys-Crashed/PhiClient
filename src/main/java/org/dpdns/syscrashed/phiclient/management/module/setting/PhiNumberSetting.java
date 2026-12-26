package org.dpdns.syscrashed.phiclient.management.module.setting;

/**
 * Bounded floating-point module setting (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.setting}).
 *
 * <p>Values are validated on decode, encoded with {@link Float#toString(float)} for stable round
 * trips and snapped to the declared step by the UI before a user gesture is committed.</p>
 */
public final class PhiNumberSetting extends PhiSetting<Float> {

    private final float minimum;
    private final float maximum;
    private final float step;

    /**
     * Creates a bounded number setting with a 0.01 UI step.
     *
     * @param key          the stable setting key.
     * @param defaultValue the default value.
     * @param minimum      the inclusive minimum.
     * @param maximum      the inclusive maximum.
     */
    public PhiNumberSetting(String key, float defaultValue, float minimum, float maximum) {
        this(key, defaultValue, minimum, maximum, 0.01F);
    }

    /**
     * Creates a bounded number setting.
     *
     * @param key          the stable setting key.
     * @param defaultValue the default value.
     * @param minimum      the inclusive minimum.
     * @param maximum      the inclusive maximum.
     * @param step         the positive UI step.
     */
    public PhiNumberSetting(String key, float defaultValue, float minimum, float maximum,
                            float step) {
        super(key, Float.valueOf(requireDefault(defaultValue, minimum, maximum, step)));
        this.minimum = minimum;
        this.maximum = maximum;
        this.step = step;
    }

    /**
     * @return the current value as a primitive float.
     */
    public float getFloatValue() {
        return getValue().floatValue();
    }

    /**
     * @return the inclusive minimum.
     */
    public float getMinimum() {
        return this.minimum;
    }

    /**
     * @return the inclusive maximum.
     */
    public float getMaximum() {
        return this.maximum;
    }

    /**
     * @return the positive UI step.
     */
    public float getStep() {
        return this.step;
    }

    /**
     * Clamps and snaps a candidate to the configured range and step.
     *
     * @param candidate the raw candidate.
     * @return a finite, in-range, step-aligned value.
     */
    public float snap(float candidate) {
        if (!isFinite(candidate)) {
            return this.minimum;
        }
        float clamped = clamp(candidate, this.minimum, this.maximum);
        float steps = Math.round((clamped - this.minimum) / this.step);
        float snapped = this.minimum + steps * this.step;
        snapped = Math.round(snapped * 10000.0F) / 10000.0F;
        return clamp(snapped, this.minimum, this.maximum);
    }

    @Override
    protected Float decodeValue(String encodedValue) {
        if (encodedValue == null) {
            return null;
        }
        try {
            return Float.valueOf(Float.parseFloat(encodedValue.trim()));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    @Override
    protected String encodeValue(Float value) {
        return Float.toString(value.floatValue());
    }

    @Override
    protected boolean isValidValue(Float candidate) {
        if (candidate == null) {
            return false;
        }
        float value = candidate.floatValue();
        return isFinite(value) && value >= this.minimum && value <= this.maximum;
    }

    private static float requireDefault(float value, float minimum, float maximum, float step) {
        if (!isFinite(minimum) || !isFinite(maximum) || minimum >= maximum) {
            throw new IllegalArgumentException("Number setting range must be finite and increasing.");
        }
        if (!isFinite(step) || step <= 0.0F) {
            throw new IllegalArgumentException("Number setting step must be finite and positive.");
        }
        if (!isFinite(value) || value < minimum || value > maximum) {
            throw new IllegalArgumentException("Number setting default is outside its range.");
        }
        return value;
    }

    private static boolean isFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    private static float clamp(float value, float minimum, float maximum) {
        return value < minimum ? minimum : (value > maximum ? maximum : value);
    }
}
