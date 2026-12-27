package org.dpdns.syscrashed.phiclient.management.cosmetic;

import java.util.Objects;

/**
 * Immutable settings for the bundled Santa hat cosmetic (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 */
public final class PhiSantaHatSettings {

    private static final PhiSantaHatSettings DEFAULTS = new PhiSantaHatSettings(true);

    private final boolean tilted;

    /**
     * @param tilted whether the segmented crown uses its authored droop angles.
     */
    public PhiSantaHatSettings(boolean tilted) {
        this.tilted = tilted;
    }

    /** @return the default, tilted Santa hat settings. */
    public static PhiSantaHatSettings defaults() {
        return DEFAULTS;
    }

    /** @return true when the authored skewed crown is enabled. */
    public boolean isTilted() {
        return this.tilted;
    }

    /**
     * @param tilted whether the crown should be skewed.
     * @return a copy with the requested tilt state.
     */
    public PhiSantaHatSettings withTilted(boolean tilted) {
        return this.tilted == tilted ? this : new PhiSantaHatSettings(tilted);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PhiSantaHatSettings)) {
            return false;
        }
        return this.tilted == ((PhiSantaHatSettings) other).tilted;
    }

    @Override
    public int hashCode() {
        return Objects.hash(Boolean.valueOf(this.tilted));
    }
}
