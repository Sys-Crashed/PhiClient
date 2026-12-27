package org.dpdns.syscrashed.phiclient.management.cosmetic;

import java.util.Objects;

/**
 * Immutable aggregate of every built-in cosmetic's independent settings (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 */
public final class PhiCosmeticSettings {

    private static final PhiCosmeticSettings DEFAULTS = new PhiCosmeticSettings(
            PhiHeadphoneSettings.defaults(), PhiSantaHatSettings.defaults(),
            PhiFaceMaskSettings.defaults(), PhiSunglassesSettings.defaults());

    private final PhiHeadphoneSettings headphoneSettings;
    private final PhiSantaHatSettings santaHatSettings;
    private final PhiFaceMaskSettings faceMaskSettings;
    private final PhiSunglassesSettings sunglassesSettings;

    /**
     * @param headphoneSettings headphone settings.
     * @param santaHatSettings Santa hat settings.
     * @param faceMaskSettings face mask settings.
     * @param sunglassesSettings sunglasses settings.
     */
    public PhiCosmeticSettings(PhiHeadphoneSettings headphoneSettings,
                               PhiSantaHatSettings santaHatSettings,
                               PhiFaceMaskSettings faceMaskSettings,
                               PhiSunglassesSettings sunglassesSettings) {
        if (headphoneSettings == null || santaHatSettings == null
                || faceMaskSettings == null || sunglassesSettings == null) {
            throw new IllegalArgumentException("Cosmetic settings parts must not be null.");
        }
        this.headphoneSettings = headphoneSettings;
        this.santaHatSettings = santaHatSettings;
        this.faceMaskSettings = faceMaskSettings;
        this.sunglassesSettings = sunglassesSettings;
    }

    /** @return every cosmetic at its default settings. */
    public static PhiCosmeticSettings defaults() {
        return DEFAULTS;
    }

    /** @return headphone settings. */
    public PhiHeadphoneSettings getHeadphoneSettings() {
        return this.headphoneSettings;
    }

    /** @return Santa hat settings. */
    public PhiSantaHatSettings getSantaHatSettings() {
        return this.santaHatSettings;
    }

    /** @return face mask settings. */
    public PhiFaceMaskSettings getFaceMaskSettings() {
        return this.faceMaskSettings;
    }

    /** @return sunglasses settings. */
    public PhiSunglassesSettings getSunglassesSettings() {
        return this.sunglassesSettings;
    }

    /**
     * @param settings requested headphone settings.
     * @return a copy with only headphone settings replaced.
     */
    public PhiCosmeticSettings withHeadphoneSettings(PhiHeadphoneSettings settings) {
        PhiHeadphoneSettings normalized = settings != null
                ? settings : PhiHeadphoneSettings.defaults();
        return this.headphoneSettings.equals(normalized) ? this : new PhiCosmeticSettings(
                normalized, this.santaHatSettings, this.faceMaskSettings, this.sunglassesSettings);
    }

    /**
     * @param settings requested Santa hat settings.
     * @return a copy with only Santa hat settings replaced.
     */
    public PhiCosmeticSettings withSantaHatSettings(PhiSantaHatSettings settings) {
        PhiSantaHatSettings normalized = settings != null
                ? settings : PhiSantaHatSettings.defaults();
        return this.santaHatSettings.equals(normalized) ? this : new PhiCosmeticSettings(
                this.headphoneSettings, normalized, this.faceMaskSettings,
                this.sunglassesSettings);
    }

    /**
     * @param settings requested face mask settings.
     * @return a copy with only face mask settings replaced.
     */
    public PhiCosmeticSettings withFaceMaskSettings(PhiFaceMaskSettings settings) {
        PhiFaceMaskSettings normalized = settings != null
                ? settings : PhiFaceMaskSettings.defaults();
        return this.faceMaskSettings.equals(normalized) ? this : new PhiCosmeticSettings(
                this.headphoneSettings, this.santaHatSettings, normalized,
                this.sunglassesSettings);
    }

    /**
     * @param settings requested sunglasses settings.
     * @return a copy with only sunglasses settings replaced.
     */
    public PhiCosmeticSettings withSunglassesSettings(PhiSunglassesSettings settings) {
        PhiSunglassesSettings normalized = settings != null
                ? settings : PhiSunglassesSettings.defaults();
        return this.sunglassesSettings.equals(normalized) ? this : new PhiCosmeticSettings(
                this.headphoneSettings, this.santaHatSettings, this.faceMaskSettings,
                normalized);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PhiCosmeticSettings)) {
            return false;
        }
        PhiCosmeticSettings settings = (PhiCosmeticSettings) other;
        return this.headphoneSettings.equals(settings.headphoneSettings)
                && this.santaHatSettings.equals(settings.santaHatSettings)
                && this.faceMaskSettings.equals(settings.faceMaskSettings)
                && this.sunglassesSettings.equals(settings.sunglassesSettings);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.headphoneSettings, this.santaHatSettings,
                this.faceMaskSettings, this.sunglassesSettings);
    }
}
