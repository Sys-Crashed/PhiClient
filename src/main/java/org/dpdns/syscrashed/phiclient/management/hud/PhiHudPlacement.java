package org.dpdns.syscrashed.phiclient.management.hud;

/**
 * Immutable normalized placement of one editable HUD element (package
 * {@code org.dpdns.syscrashed.phiclient.management.hud}).
 *
 * <p>The HUD is pinned by one horizontal gravity ({@link PhiHudAnchorX}) and one vertical gravity
 * ({@link PhiHudAnchorY}) at a normalized viewport position. Content growth expands away from the
 * pinned edge: left/top anchors grow right/down, right/bottom anchors grow left/up, and center
 * anchors grow symmetrically. Existing center-only placements remain exact {@code CENTER/CENTER}
 * placements, so old configuration files keep their original behavior.</p>
 */
public final class PhiHudPlacement {

    /** Minimum normalized anchor position. */
    public static final float MIN_POSITION = 0.0F;

    /** Maximum normalized anchor position. */
    public static final float MAX_POSITION = 1.0F;

    /** Legacy alias retained for API clarity. */
    public static final float MIN_CENTER = MIN_POSITION;

    /** Legacy alias retained for API clarity. */
    public static final float MAX_CENTER = MAX_POSITION;

    /** Minimum HUD scale. */
    public static final float MIN_SCALE = 0.5F;

    /** Maximum HUD scale. */
    public static final float MAX_SCALE = 2.0F;

    /** Default HUD scale. */
    public static final float DEFAULT_SCALE = 1.0F;

    private final PhiHudAnchorX defaultAnchorX;
    private final PhiHudAnchorY defaultAnchorY;
    private final float defaultAnchorXPosition;
    private final float defaultAnchorYPosition;
    private final PhiHudAnchorX anchorX;
    private final PhiHudAnchorY anchorY;
    private final float anchorXPosition;
    private final float anchorYPosition;
    private final float scale;

    /**
     * Creates a centered placement at its catalog defaults and scale {@code 1.0}.
     *
     * @param defaultPositionX the default normalized horizontal anchor position.
     * @param defaultPositionY the default normalized vertical anchor position.
     */
    public PhiHudPlacement(float defaultPositionX, float defaultPositionY) {
        this(PhiHudAnchorX.CENTER, PhiHudAnchorY.CENTER, defaultPositionX, defaultPositionY);
    }

    /**
     * Creates a placement at its catalog defaults and scale {@code 1.0}.
     *
     * @param defaultAnchorX        default horizontal gravity.
     * @param defaultAnchorY        default vertical gravity.
     * @param defaultAnchorXPosition default normalized horizontal anchor position.
     * @param defaultAnchorYPosition default normalized vertical anchor position.
     */
    public PhiHudPlacement(PhiHudAnchorX defaultAnchorX, PhiHudAnchorY defaultAnchorY,
            float defaultAnchorXPosition, float defaultAnchorYPosition) {
        if (defaultAnchorX == null || defaultAnchorY == null
                || !isValidPosition(defaultAnchorXPosition)
                || !isValidPosition(defaultAnchorYPosition)) {
            throw new IllegalArgumentException("Default HUD anchor must be normalized.");
        }
        this.defaultAnchorX = defaultAnchorX;
        this.defaultAnchorY = defaultAnchorY;
        this.defaultAnchorXPosition = defaultAnchorXPosition;
        this.defaultAnchorYPosition = defaultAnchorYPosition;
        this.anchorX = defaultAnchorX;
        this.anchorY = defaultAnchorY;
        this.anchorXPosition = defaultAnchorXPosition;
        this.anchorYPosition = defaultAnchorYPosition;
        this.scale = DEFAULT_SCALE;
    }

    private PhiHudPlacement(PhiHudPlacement defaults, PhiHudAnchorX anchorX,
            PhiHudAnchorY anchorY, float anchorXPosition, float anchorYPosition, float scale) {
        this.defaultAnchorX = defaults.defaultAnchorX;
        this.defaultAnchorY = defaults.defaultAnchorY;
        this.defaultAnchorXPosition = defaults.defaultAnchorXPosition;
        this.defaultAnchorYPosition = defaults.defaultAnchorYPosition;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.anchorXPosition = anchorXPosition;
        this.anchorYPosition = anchorYPosition;
        this.scale = scale;
    }

    /** @return the default horizontal gravity. */
    public PhiHudAnchorX getDefaultAnchorX() {
        return this.defaultAnchorX;
    }

    /** @return the default vertical gravity. */
    public PhiHudAnchorY getDefaultAnchorY() {
        return this.defaultAnchorY;
    }

    /** @return the default normalized horizontal anchor position. */
    public float getDefaultAnchorXPosition() {
        return this.defaultAnchorXPosition;
    }

    /** @return the default normalized vertical anchor position. */
    public float getDefaultAnchorYPosition() {
        return this.defaultAnchorYPosition;
    }

    /** @return the active horizontal gravity. */
    public PhiHudAnchorX getAnchorX() {
        return this.anchorX;
    }

    /** @return the active vertical gravity. */
    public PhiHudAnchorY getAnchorY() {
        return this.anchorY;
    }

    /** @return the normalized horizontal anchor position. */
    public float getAnchorXPosition() {
        return this.anchorXPosition;
    }

    /** @return the normalized vertical anchor position. */
    public float getAnchorYPosition() {
        return this.anchorYPosition;
    }

    /** @return the user scale. */
    public float getScale() {
        return this.scale;
    }

    /**
     * Updates the normalized anchor position without changing gravity or scale.
     *
     * @param anchorXPosition normalized horizontal anchor position.
     * @param anchorYPosition normalized vertical anchor position.
     * @return the updated placement.
     */
    public PhiHudPlacement withAnchorPosition(float anchorXPosition, float anchorYPosition) {
        if (!isValidPosition(anchorXPosition) || !isValidPosition(anchorYPosition)) {
            throw new IllegalArgumentException("HUD anchor position must be normalized: "
                    + anchorXPosition + ", " + anchorYPosition);
        }
        if (Float.compare(this.anchorXPosition, anchorXPosition) == 0
                && Float.compare(this.anchorYPosition, anchorYPosition) == 0) {
            return this;
        }
        return new PhiHudPlacement(this, this.anchorX, this.anchorY,
                anchorXPosition, anchorYPosition, this.scale);
    }

    /**
     * Updates horizontal and vertical gravity without changing the normalized anchor position.
     *
     * @param anchorX new horizontal gravity.
     * @param anchorY new vertical gravity.
     * @return the updated placement.
     */
    public PhiHudPlacement withAnchor(PhiHudAnchorX anchorX, PhiHudAnchorY anchorY) {
        if (anchorX == null || anchorY == null) {
            throw new IllegalArgumentException("HUD anchors must not be null.");
        }
        if (this.anchorX == anchorX && this.anchorY == anchorY) {
            return this;
        }
        return new PhiHudPlacement(this, anchorX, anchorY,
                this.anchorXPosition, this.anchorYPosition, this.scale);
    }

    /**
     * Updates gravity and normalized anchor position together.
     *
     * @param anchorX         new horizontal gravity.
     * @param anchorY         new vertical gravity.
     * @param anchorXPosition normalized horizontal anchor position.
     * @param anchorYPosition normalized vertical anchor position.
     * @return the updated placement.
     */
    public PhiHudPlacement withAnchor(PhiHudAnchorX anchorX, PhiHudAnchorY anchorY,
            float anchorXPosition, float anchorYPosition) {
        if (anchorX == null || anchorY == null
                || !isValidPosition(anchorXPosition) || !isValidPosition(anchorYPosition)) {
            throw new IllegalArgumentException("Invalid HUD anchor.");
        }
        if (this.anchorX == anchorX && this.anchorY == anchorY
                && Float.compare(this.anchorXPosition, anchorXPosition) == 0
                && Float.compare(this.anchorYPosition, anchorYPosition) == 0) {
            return this;
        }
        return new PhiHudPlacement(this, anchorX, anchorY,
                anchorXPosition, anchorYPosition, this.scale);
    }

    /**
     * Updates the user scale without changing gravity or anchor position.
     *
     * @param scale user scale in {@code [0.5, 2.0]}.
     * @return the updated placement.
     */
    public PhiHudPlacement withScale(float scale) {
        if (!isValidScale(scale)) {
            throw new IllegalArgumentException("HUD scale must be in [" + MIN_SCALE + ", "
                    + MAX_SCALE + "]: " + scale);
        }
        if (Float.compare(this.scale, scale) == 0) {
            return this;
        }
        return new PhiHudPlacement(this, this.anchorX, this.anchorY,
                this.anchorXPosition, this.anchorYPosition, scale);
    }

    /** @return a placement reset to its catalog defaults. */
    public PhiHudPlacement reset() {
        return new PhiHudPlacement(this.defaultAnchorX, this.defaultAnchorY,
                this.defaultAnchorXPosition, this.defaultAnchorYPosition);
    }

    /**
     * Computes the top-left corner and scaled size for the current viewport using unit viewport
     * scale.
     *
     * @param viewportWidth  current GUI-scaled viewport width.
     * @param viewportHeight current GUI-scaled viewport height.
     * @param intrinsicWidth  measured width at scale {@code 1.0}.
     * @param intrinsicHeight measured height at scale {@code 1.0}.
     * @return the clamped layout for this frame.
     */
    public Layout layout(float viewportWidth, float viewportHeight,
            float intrinsicWidth, float intrinsicHeight) {
        return layout(viewportWidth, viewportHeight, intrinsicWidth, intrinsicHeight, 1.0F);
    }

    /**
     * Computes the top-left corner and scaled size for the current viewport. The viewport scale is
     * applied uniformly to both axes before the user's placement scale. The pinned edge or center
     * stays fixed as the measured size changes, unless viewport clamping requires the rectangle to
     * move inside the visible frame.
     *
     * @param viewportWidth  current GUI-scaled viewport width.
     * @param viewportHeight current GUI-scaled viewport height.
     * @param intrinsicWidth  measured width at scale {@code 1.0}.
     * @param intrinsicHeight measured height at scale {@code 1.0}.
     * @param viewportScale   uniform window-width-derived scale factor.
     * @return the clamped layout for this frame.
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
        float preferredX = this.anchorXPosition * safeViewportWidth
                - width * this.anchorX.getFactor();
        float preferredY = this.anchorYPosition * safeViewportHeight
                - height * this.anchorY.getFactor();

        float x = Math.max(0.0F, Math.min(maxX, preferredX));
        float y = Math.max(0.0F, Math.min(maxY, preferredY));
        return new Layout(x, y, width, height, effectiveScale);
    }

    /**
     * @param value normalized anchor position candidate.
     * @return true when the value is finite and in {@code [0, 1]}.
     */
    public static boolean isValidPosition(float value) {
        return isFinite(value) && value >= MIN_POSITION && value <= MAX_POSITION;
    }

    /**
     * Legacy name for {@link #isValidPosition(float)}.
     *
     * @param value normalized anchor position candidate.
     * @return true when the value is valid.
     */
    public static boolean isValidCenter(float value) {
        return isValidPosition(value);
    }

    /**
     * @param value scale candidate.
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
        return this.defaultAnchorX == placement.defaultAnchorX
                && this.defaultAnchorY == placement.defaultAnchorY
                && Float.compare(this.defaultAnchorXPosition,
                placement.defaultAnchorXPosition) == 0
                && Float.compare(this.defaultAnchorYPosition,
                placement.defaultAnchorYPosition) == 0
                && this.anchorX == placement.anchorX
                && this.anchorY == placement.anchorY
                && Float.compare(this.anchorXPosition, placement.anchorXPosition) == 0
                && Float.compare(this.anchorYPosition, placement.anchorYPosition) == 0
                && Float.compare(this.scale, placement.scale) == 0;
    }

    @Override
    public int hashCode() {
        int result = this.defaultAnchorX.hashCode();
        result = 31 * result + this.defaultAnchorY.hashCode();
        result = 31 * result + Float.floatToIntBits(this.defaultAnchorXPosition);
        result = 31 * result + Float.floatToIntBits(this.defaultAnchorYPosition);
        result = 31 * result + this.anchorX.hashCode();
        result = 31 * result + this.anchorY.hashCode();
        result = 31 * result + Float.floatToIntBits(this.anchorXPosition);
        result = 31 * result + Float.floatToIntBits(this.anchorYPosition);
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

        /** @return the clamped left coordinate. */
        public float getX() {
            return this.x;
        }

        /** @return the clamped top coordinate. */
        public float getY() {
            return this.y;
        }

        /** @return the scaled width. */
        public float getWidth() {
            return this.width;
        }

        /** @return the scaled height. */
        public float getHeight() {
            return this.height;
        }

        /** @return the effective viewport and user scale. */
        public float getScale() {
            return this.scale;
        }
    }
}
