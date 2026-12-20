package org.dpdns.syscrashed.phiclient.management.settings;

import java.io.File;
import java.util.Objects;

import org.dpdns.syscrashed.phiclient.PhiLifecycle;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.i18n.PhiLanguage;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;

/**
 * Semantic facade for user-facing client preferences
 * (package {@code org.dpdns.syscrashed.phiclient.management.settings}).
 *
 * <p>This class is not a second source of truth. Theme reads and writes are persisted by
 * {@link PhiThemeConfig}, language operations delegate to {@link PhiI18n}, and HUD corner
 * operations delegate to {@link PhiModuleManager}. The immutable {@link Snapshot} provides stable
 * semantic values for the Settings UI and for the future Profile adapters.</p>
 */
public final class PhiUserSettings implements PhiLifecycle {

    private static final String LOG_PREFIX = "[Settings] ";

    /**
     * Immutable semantic view of the settings owned by their existing authorities.
     */
    public static final class Snapshot {

        private final PhiTheme.Mode theme;
        private final PhiLanguage language;
        private final boolean hudRoundedCorners;

        private Snapshot(PhiTheme.Mode theme, PhiLanguage language, boolean hudRoundedCorners) {
            this.theme = theme;
            this.language = language;
            this.hudRoundedCorners = hudRoundedCorners;
        }

        /**
         * Creates an immutable semantic settings snapshot.
         *
         * @param theme             the theme mode.
         * @param language          the interface language.
         * @param hudRoundedCorners whether HUD surfaces use rounded corners.
         * @return the snapshot.
         */
        public static Snapshot of(PhiTheme.Mode theme, PhiLanguage language,
                                  boolean hudRoundedCorners) {
            if (theme == null || language == null) {
                throw new IllegalArgumentException("Theme and language must not be null.");
            }
            return new Snapshot(theme, language, hudRoundedCorners);
        }

        /**
         * @return the active theme mode.
         */
        public PhiTheme.Mode getTheme() {
            return this.theme;
        }

        /**
         * @return the active interface language.
         */
        public PhiLanguage getLanguage() {
            return this.language;
        }

        /**
         * @return whether HUD surfaces use rounded corners.
         */
        public boolean isHudRoundedCorners() {
            return this.hudRoundedCorners;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Snapshot)) {
                return false;
            }
            Snapshot snapshot = (Snapshot) other;
            return this.hudRoundedCorners == snapshot.hudRoundedCorners
                    && this.theme == snapshot.theme
                    && this.language == snapshot.language;
        }

        @Override
        public int hashCode() {
            return Objects.hash(this.theme, this.language, Boolean.valueOf(this.hudRoundedCorners));
        }
    }

    private final PhiModuleManager moduleManager;
    private final PhiThemeConfig themeConfig;

    private boolean initialized;

    /**
     * Creates the settings facade using the default settings file.
     *
     * @param moduleManager the authoritative module and HUD preference manager.
     */
    public PhiUserSettings(PhiModuleManager moduleManager) {
        this(moduleManager, new PhiThemeConfig());
    }

    /**
     * Creates the settings facade with an explicit theme config. Primarily useful for isolated
     * validation.
     *
     * @param moduleManager the authoritative module and HUD preference manager.
     * @param themeConfig   the theme persistence store.
     */
    public PhiUserSettings(PhiModuleManager moduleManager, PhiThemeConfig themeConfig) {
        if (moduleManager == null) {
            throw new IllegalArgumentException("Module manager must not be null.");
        }
        if (themeConfig == null) {
            throw new IllegalArgumentException("Theme config must not be null.");
        }
        this.moduleManager = moduleManager;
        this.themeConfig = themeConfig;
    }

    @Override
    public void init() {
        if (this.initialized) {
            return;
        }
        this.initialized = true;

        PhiTheme.Mode mode = this.themeConfig.load();
        PhiTheme.setActiveImmediate(mode.palette());
        PhiLogger.info(LOG_PREFIX + "initialized with theme = " + mode.getId() + ".");
    }

    @Override
    public void shutdown() {
        // Theme changes are persisted immediately by setTheme; no shutdown write is needed.
    }

    /**
     * @return the active theme mode.
     */
    public PhiTheme.Mode theme() {
        return PhiTheme.activeMode();
    }

    /**
     * Persists and applies a user-requested theme. The active palette changes only after the file
     * has been replaced successfully, so a failed save cannot masquerade as a saved preference.
     *
     * @param mode the requested theme mode.
     * @return true when the requested theme is active.
     */
    public boolean setTheme(PhiTheme.Mode mode) {
        if (mode == null) {
            return false;
        }
        if (theme() == mode) {
            return true;
        }
        if (!this.themeConfig.save(mode)) {
            return false;
        }
        PhiTheme.setActive(mode.palette());
        return true;
    }

    /**
     * Applies a theme without writing the settings file. This is the controlled entry point for
     * immediate rollback or a future batched Profile apply.
     *
     * @param mode    the theme mode to apply.
     * @param animate whether to start the normal visual transition.
     * @return true when the mode was valid and applied.
     */
    public boolean applyTheme(PhiTheme.Mode mode, boolean animate) {
        if (mode == null) {
            return false;
        }
        if (animate) {
            PhiTheme.setActive(mode.palette());
        } else {
            PhiTheme.setActiveImmediate(mode.palette());
        }
        return true;
    }

    /**
     * @return the active interface language.
     */
    public PhiLanguage language() {
        return PhiI18n.current();
    }

    /**
     * Switches the interface language through its authoritative facade.
     *
     * @param language the requested language.
     */
    public void setLanguage(PhiLanguage language) {
        PhiI18n.setLanguage(language);
    }

    /**
     * Applies a language without persisting it. Profile apply uses this together with the explicit
     * persist step so a failed batch can be rolled back without half-writing the config.
     *
     * @param language        the requested language.
     * @param notifyListeners whether language listeners should rebuild the interface now.
     * @return true when the requested language is active.
     */
    public boolean applyLanguage(PhiLanguage language, boolean notifyListeners) {
        return PhiI18n.applyWithoutSaving(language, notifyListeners);
    }

    /**
     * Persists the active theme through its authoritative config store.
     *
     * @return true when the settings file was replaced.
     */
    public boolean persistTheme() {
        return this.themeConfig.save(theme());
    }

    /**
     * @return the authoritative settings file used by isolated Profile rollback checks.
     */
    public File getThemeConfigFile() {
        return this.themeConfig.getConfigFile();
    }

    /**
     * Persists the active language through its authoritative config store.
     *
     * @return true when the language file was replaced.
     */
    public boolean persistLanguage() {
        return PhiI18n.persistCurrent();
    }

    /**
     * @return whether HUD surfaces use rounded corners.
     */
    public boolean hudRoundedCorners() {
        return this.moduleManager.isHudRoundedCorners();
    }

    /**
     * Updates the HUD rounded-corner preference through its authoritative manager.
     *
     * @param roundedCorners the requested state.
     * @return true when the requested state is in effect.
     */
    public boolean setHudRoundedCorners(boolean roundedCorners) {
        return this.moduleManager.setHudRoundedCorners(roundedCorners);
    }

    /**
     * Applies the HUD rounded-corner preference without persisting it. The owning module manager
     * persists the value when a Profile transaction commits.
     *
     * @param roundedCorners the requested state.
     * @return true when the requested state is in effect.
     */
    public boolean applyHudRoundedCorners(boolean roundedCorners) {
        return this.moduleManager.applyHudRoundedCornersWithoutSaving(roundedCorners);
    }

    /**
     * @return an immutable semantic snapshot of all v0.3.0 user settings.
     */
    public Snapshot snapshot() {
        return new Snapshot(theme(), language(), hudRoundedCorners());
    }
}
