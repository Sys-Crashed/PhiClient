package org.dpdns.syscrashed.phiclient.management.cosmetic;

import java.util.Objects;

/**
 * Immutable settings for the bundled sunglasses cosmetic (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 */
public final class PhiSunglassesSettings {

    private static final PhiSunglassesSettings DEFAULTS =
            new PhiSunglassesSettings(PhiSunglassesLensColor.BLUE);

    private final PhiSunglassesLensColor lensColor;

    /**
     * @param lensColor lens color.
     */
    public PhiSunglassesSettings(PhiSunglassesLensColor lensColor) {
        if (lensColor == null) {
            throw new IllegalArgumentException("Sunglasses lens color must not be null.");
        }
        this.lensColor = lensColor;
    }

    /** @return the default blue-lens settings. */
    public static PhiSunglassesSettings defaults() {
        return DEFAULTS;
    }

    /** @return the active lens color. */
    public PhiSunglassesLensColor getLensColor() {
        return this.lensColor;
    }

    /**
     * @param lensColor requested lens color.
     * @return a copy with the requested lens color.
     */
    public PhiSunglassesSettings withLensColor(PhiSunglassesLensColor lensColor) {
        return this.lensColor == lensColor
                ? this : new PhiSunglassesSettings(lensColor);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PhiSunglassesSettings)) {
            return false;
        }
        return this.lensColor == ((PhiSunglassesSettings) other).lensColor;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.lensColor);
    }
}
