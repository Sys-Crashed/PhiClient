package org.dpdns.syscrashed.phiclient.management.profile.section;

import org.dpdns.syscrashed.phiclient.management.settings.PhiUserSettings;

/**
 * Semantic Profile adapter for theme, language and HUD corners (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile.section}).
 */
public final class PhiProfileSettingsSection {

    private final PhiUserSettings settings;

    /**
     * @param settings the authoritative semantic settings facade.
     */
    public PhiProfileSettingsSection(PhiUserSettings settings) {
        if (settings == null) {
            throw new IllegalArgumentException("User settings must not be null.");
        }
        this.settings = settings;
    }

    /** @return the current complete Settings snapshot. */
    public PhiUserSettings.Snapshot capture() {
        return this.settings.snapshot();
    }

    /**
     * Applies a Settings snapshot without writing any file.
     *
     * @param target          the target snapshot.
     * @param animateTheme    whether a theme change should play the normal transition.
     * @param notifyLanguage  whether registered language listeners should rebuild the UI.
     * @return true when all values are in effect.
     */
    public boolean apply(PhiUserSettings.Snapshot target, boolean animateTheme,
                         boolean notifyLanguage) {
        if (target == null) {
            return false;
        }
        return this.settings.applyTheme(target.getTheme(), animateTheme)
                && this.settings.applyLanguage(target.getLanguage(), notifyLanguage)
                && this.settings.applyHudRoundedCorners(target.isHudRoundedCorners());
    }

    /**
     * Persists theme and language through their authoritative stores.
     *
     * @return true when both files were replaced.
     */
    public boolean persist() {
        return this.settings.persistTheme() && this.settings.persistLanguage();
    }

    /** @return true when the active theme was persisted. */
    public boolean persistTheme() {
        return this.settings.persistTheme();
    }

    /** @return true when the active language was persisted. */
    public boolean persistLanguage() {
        return this.settings.persistLanguage();
    }
}
