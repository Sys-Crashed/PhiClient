package org.dpdns.syscrashed.phiclient.management.cosmetic;

import java.util.Objects;

/**
 * Immutable settings for the built-in headphone cosmetic (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 */
public final class PhiHeadphoneSettings {

    private static final PhiHeadphoneSettings DEFAULTS = new PhiHeadphoneSettings(
            PhiCosmeticColorScheme.DEFAULT, true);

    private final PhiCosmeticColorScheme colorScheme;
    private final boolean microphoneEnabled;

    /**
     * @param colorScheme layered color scheme.
     * @param microphoneEnabled whether the attachable microphone is rendered.
     */
    public PhiHeadphoneSettings(PhiCosmeticColorScheme colorScheme, boolean microphoneEnabled) {
        if (colorScheme == null) {
            throw new IllegalArgumentException("Headphone color scheme must not be null.");
        }
        this.colorScheme = colorScheme;
        this.microphoneEnabled = microphoneEnabled;
    }

    /** @return the default headphone settings. */
    public static PhiHeadphoneSettings defaults() {
        return DEFAULTS;
    }

    /** @return the active layered color scheme. */
    public PhiCosmeticColorScheme getColorScheme() {
        return this.colorScheme;
    }

    /** @return true when the microphone parts are rendered. */
    public boolean isMicrophoneEnabled() {
        return this.microphoneEnabled;
    }

    /**
     * @param scheme the requested color scheme.
     * @return a copy with the new color scheme.
     */
    public PhiHeadphoneSettings withColorScheme(PhiCosmeticColorScheme scheme) {
        return new PhiHeadphoneSettings(scheme, this.microphoneEnabled);
    }

    /**
     * @param enabled whether the microphone is rendered.
     * @return a copy with the new microphone state.
     */
    public PhiHeadphoneSettings withMicrophoneEnabled(boolean enabled) {
        return new PhiHeadphoneSettings(this.colorScheme, enabled);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PhiHeadphoneSettings)) {
            return false;
        }
        PhiHeadphoneSettings settings = (PhiHeadphoneSettings) other;
        return this.colorScheme == settings.colorScheme
                && this.microphoneEnabled == settings.microphoneEnabled;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.colorScheme, Boolean.valueOf(this.microphoneEnabled));
    }
}
