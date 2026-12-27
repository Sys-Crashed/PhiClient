package org.dpdns.syscrashed.phiclient.management.cosmetic;

import java.util.Objects;

/**
 * Immutable settings for the bundled face mask cosmetic (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>The vertical offset is measured in model pixels: negative values move the mask upward and
 * positive values move it downward.</p>
 */
public final class PhiFaceMaskSettings {

    /** Minimum allowed vertical offset in model pixels. */
    public static final float MIN_VERTICAL_OFFSET = -2.0F;

    /** Maximum allowed vertical offset in model pixels. */
    public static final float MAX_VERTICAL_OFFSET = 2.0F;

    /** Default vertical offset in model pixels. */
    public static final float DEFAULT_VERTICAL_OFFSET = 0.0F;

    /** UI and persistence step for vertical movement. */
    public static final float VERTICAL_OFFSET_STEP = 0.5F;

    private static final PhiFaceMaskSettings DEFAULTS =
            new PhiFaceMaskSettings(PhiMaskColor.WHITE, DEFAULT_VERTICAL_OFFSET);

    private final PhiMaskColor color;
    private final float verticalOffset;

    /**
     * @param color mask color.
     * @param verticalOffset model-pixel offset, negative upward and positive downward.
     */
    public PhiFaceMaskSettings(PhiMaskColor color, float verticalOffset) {
        if (color == null) {
            throw new IllegalArgumentException("Mask color must not be null.");
        }
        if (Float.isNaN(verticalOffset) || Float.isInfinite(verticalOffset)
                || verticalOffset < MIN_VERTICAL_OFFSET
                || verticalOffset > MAX_VERTICAL_OFFSET) {
            throw new IllegalArgumentException("Mask vertical offset is outside the supported range.");
        }
        this.color = color;
        this.verticalOffset = verticalOffset;
    }

    /** @return the default white mask at zero offset. */
    public static PhiFaceMaskSettings defaults() {
        return DEFAULTS;
    }

    /** @return the active mask color. */
    public PhiMaskColor getColor() {
        return this.color;
    }

    /** @return the vertical offset in model pixels. */
    public float getVerticalOffset() {
        return this.verticalOffset;
    }

    /**
     * @param color requested mask color.
     * @return a copy with the requested color.
     */
    public PhiFaceMaskSettings withColor(PhiMaskColor color) {
        return this.color == color ? this : new PhiFaceMaskSettings(color, this.verticalOffset);
    }

    /**
     * @param verticalOffset requested vertical offset in model pixels.
     * @return a copy with the requested offset.
     */
    public PhiFaceMaskSettings withVerticalOffset(float verticalOffset) {
        return Float.compare(this.verticalOffset, verticalOffset) == 0
                ? this : new PhiFaceMaskSettings(this.color, verticalOffset);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PhiFaceMaskSettings)) {
            return false;
        }
        PhiFaceMaskSettings settings = (PhiFaceMaskSettings) other;
        return this.color == settings.color
                && Float.compare(this.verticalOffset, settings.verticalOffset) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.color, Float.valueOf(this.verticalOffset));
    }
}
