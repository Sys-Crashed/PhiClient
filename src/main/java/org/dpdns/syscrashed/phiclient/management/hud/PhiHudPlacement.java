package org.dpdns.syscrashed.phiclient.management.hud;

/**
 * Immutable normalized placement of one editable HUD element (package
 * {@code org.dpdns.syscrashed.phiclient.management.hud}).
 *
 * <p>{@code centerX} and {@code centerY} are normalized viewport coordinates in {@code [0, 1]},
 * and {@code scale} is clamped by the editor to {@code [0.5, 2.0]}. Width and height are never
 * stored: rendering measures the element's intrinsic size, applies the scale and clamps the
 * resulting rectangle into the current viewport.</p>
 */
public final class PhiHudPlacement {

    /** Minimum normalized horizontal or vertical center. */
    public static final float MIN_CENTER = 0.0F;

    /** Maximum normalized horizontal or vertical center. */
    public static final float MAX_CENTER = 1.0F;

    /** Minimum HUD scale. */
    public static final float MIN_SCALE = 0.5F;

    /** Maximum HUD scale. */
    public static final float MAX_SCALE = 2.0F;

    /** Default HUD scale. */
    public static final float DEFAULT_SCALE = 1.0F;

    private final float defaultCenterX;
    private final float defaultCenterY;
    private final float centerX;
    private final float centerY;
    private final float scale;

    /**
     * Creates a placement at its defaults and scale {@code 1.0}.
     *
     * @param defaultCenterX the default normalized horizontal center.
     * @param defaultCenterY the default normalized vertical center.
     */
    public PhiHudPlacement(float defaultCenterX, float defaultCenterY) {
        if (!isValidCenter(defaultCenterX) || !isValidCenter(defaultCenterY)) {
            throw new IllegalArgumentException("Default HUD center must be normalized: "
                    + defaultCenterX + ", " + defaultCenterY);
        }
        this.defaultCenterX = defaultCenterX;
        this.defaultCenterY = defaultCenterY;
        this.centerX = defaultCenterX;
        this.centerY = defaultCenterY;
        this.scale = DEFAULT_SCALE;
    }

    private PhiHudPlacement(float defaultCenterX, float defaultCenterY,
            float centerX, float centerY, float scale) {
        this.defaultCenterX = defaultCenterX;
        this.defaultCenterY = defaultCenterY;
        this.centerX = centerX;
        this.centerY = centerY;
        this.scale = scale;
    }

    /**
     * @return the default normalized horizontal center.
     */
    public float getDefaultCenterX() {
        return this.defaultCenterX;
    }

    /**
     * @return the default normalized vertical center.
     */
    public float getDefaultCenterY() {
        return this.defaultCenterY;
    }

    /**
     * @return the current normalized horizontal center.
     */
    public float getCenterX() {
        return this.centerX;
    }

    /**
     * @return the current normalized vertical center.
     */
    public float getCenterY() {
        return this.centerY;
    }

    /**
     * @return the current scale.
     */
    public float getScale() {
        return this.scale;
    }

    /**
     * Creates a copy with a new normalized center.
     *
     * @param centerX the new normalized horizontal center.
     * @param centerY the new normalized vertical center.
     * @return the updated placement.
     */
    public PhiHudPlacement withCenter(float centerX, float centerY) {
        if (!isValidCenter(centerX) || !isValidCenter(centerY)) {
            throw new IllegalArgumentException("HUD center must be normalized: " + centerX + ", " + centerY);
        }
        if (Float.compare(this.centerX, centerX) == 0 && Float.compare(this.centerY, centerY) == 0) {
            return this;
        }
        return new PhiHudPlacement(this.defaultCenterX, this.defaultCenterY, centerX, centerY, this.scale);
    }

    /**
     * Creates a copy with a new scale.
     *
     * @param scale the new scale.
     * @return the updated placement.
     */
    public PhiHudPlacement withScale(float scale) {
        if (!isValidScale(scale)) {
            throw new IllegalArgumentException("HUD scale must be in [" + MIN_SCALE + ", " + MAX_SCALE
                    + "]: " + scale);
        }
        if (Float.compare(this.scale, scale) == 0) {
            return this;
        }
        return new PhiHudPlacement(this.defaultCenterX, this.defaultCenterY, this.centerX, this.centerY, scale);
    }

    /**
     * @return a placement reset to its module-defined defaults.
     */
    public PhiHudPlacement reset() {
        return new PhiHudPlacement(this.defaultCenterX, this.defaultCenterY);
    }

    /**
     * Computes the top-left corner and scaled size for the current viewport. The result is clamped
     * so the element stays inside the viewport without overwriting the normalized center.
     *
     * @param viewportWidth  the current GUI-scaled viewport width.
     * @param viewportHeight the current GUI-scaled viewport height.
     * @param intrinsicWidth  the measured width at scale {@code 1.0}.
     * @param intrinsicHeight the measured height at scale {@code 1.0}.
     * @return the clamped local layout for this frame.
     */
    public Layout layout(float viewportWidth, float viewportHeight,
            float intrinsicWidth, float intrinsicHeight) {
        return layout(viewportWidth, viewportHeight, intrinsicWidth, intrinsicHeight, 1.0F);
    }

    /**
     * Computes the top-left corner and scaled size for the current viewport. The viewport scale is
     * applied uniformly to both axes before the user's placement scale, so the HUD keeps its aspect
     * ratio while following the window width.
     *
     * @param viewportWidth  the current GUI-scaled viewport width.
     * @param viewportHeight the current GUI-scaled viewport height.
     * @param intrinsicWidth  the measured width at scale {@code 1.0}.
     * @param intrinsicHeight the measured height at scale {@code 1.0}.
     * @param viewportScale   the uniform window-width-derived scale factor.
     * @return the clamped local layout for this frame.
     */
    public Layout layout(float viewportWidth, float viewportHeight,
            float intrinsicWidth, float intrinsicHeight, float viewportScale) {
        float safeViewportWidth = nonNegative(viewportWidth);
        float safeViewportHeight = nonNegative(viewportHeight);
        float effectiveScale = this.scale * nonNegative(viewportScale);
        float width = nonNegative(intrinsicWidth) * effectiveScale;
        float height = nonNegative(intrinsicHeight) * effectiveScale;

        float maxX = Math.max(0.0F, safeViewportWidth - width);
        float maxY = Math.max(0.0F, safeViewportHeight - height);
        float preferredX = this.centerX * safeViewportWidth - width * 0.5F;
        float preferredY = this.centerY * safeViewportHeight - height * 0.5F;

        float x = Math.max(0.0F, Math.min(maxX, preferredX));
        float y = Math.max(0.0F, Math.min(maxY, preferredY));
        return new Layout(x, y, width, height, effectiveScale);
    }

    /**
     * @param value the normalized center candidate.
     * @return true when the value is finite and in {@code [0, 1]}.
     */
    public static boolean isValidCenter(float value) {
        return isFinite(value) && value >= MIN_CENTER && value <= MAX_CENTER;
    }

    /**
     * @param value the scale candidate.
     * @return true when the value is finite and in {@code [0.5, 2.0]}.
     */
    public static boolean isValidScale(float value) {
        return isFinite(value) && value >= MIN_SCALE && value <= MAX_SCALE;
    }

    private static float nonNegative(float value) {
        return isFinite(value) && value > 0.0F ? value : 0.0F;
    }

    private static boolean isFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PhiHudPlacement)) {
            return false;
        }
        PhiHudPlacement placement = (PhiHudPlacement) other;
        return Float.compare(this.defaultCenterX, placement.defaultCenterX) == 0
                && Float.compare(this.defaultCenterY, placement.defaultCenterY) == 0
                && Float.compare(this.centerX, placement.centerX) == 0
                && Float.compare(this.centerY, placement.centerY) == 0
                && Float.compare(this.scale, placement.scale) == 0;
    }

    @Override
    public int hashCode() {
        int result = Float.floatToIntBits(this.defaultCenterX);
        result = 31 * result + Float.floatToIntBits(this.defaultCenterY);
        result = 31 * result + Float.floatToIntBits(this.centerX);
        result = 31 * result + Float.floatToIntBits(this.centerY);
        result = 31 * result + Float.floatToIntBits(this.scale);
        return result;
    }

    /**
     * One frame's scaled bounds in the GUI-scaled viewport coordinate system.
     */
    public static final class Layout {

        private final float x;
        private final float y;
        private final float width;
        private final float height;
        private final float scale;

        private Layout(float x, float y, float width, float height, float scale) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.scale = scale;
        }

        /**
         * @return the clamped left coordinate.
         */
        public float getX() {
            return this.x;
        }

        /**
         * @return the clamped top coordinate.
         */
        public float getY() {
            return this.y;
        }

        /**
         * @return the scaled width.
         */
        public float getWidth() {
            return this.width;
        }

        /**
         * @return the scaled height.
         */
        public float getHeight() {
            return this.height;
        }

        /**
         * @return the placement scale.
         */
        public float getScale() {
            return this.scale;
        }
    }
}
