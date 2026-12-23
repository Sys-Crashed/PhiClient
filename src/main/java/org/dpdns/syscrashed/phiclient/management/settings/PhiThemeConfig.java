package org.dpdns.syscrashed.phiclient.management.settings;

import java.io.File;
import java.util.Properties;

import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.utils.PhiConfigIO;
import org.dpdns.syscrashed.phiclient.utils.PhiPaths;

/**
 * Persists the semantic user appearance settings in
 * {@code <game dir>/PhiClient/settings.properties}
 * (package {@code org.dpdns.syscrashed.phiclient.management.settings}).
 *
 * <p>The initial schema stores {@code appearance.theme=dark|light}. Missing values keep the
 * existing light default, while malformed or unknown values log an English warning and fall back to
 * light. Writes preserve unrelated keys and use a sibling temporary file followed by an atomic
 * replace when the filesystem supports it.</p>
 */
public final class PhiThemeConfig {

    /** Current settings schema version. */
    public static final int CURRENT_SCHEMA_VERSION = 1;

    /** Property key storing the settings schema version. */
    public static final String KEY_SCHEMA_VERSION = "schemaVersion";

    /** Stable semantic key of the appearance theme. */
    public static final String KEY_THEME = "appearance.theme";

    private static final String LOG_PREFIX = "[Settings] ";
    private static final String STORE_COMMENT = "PhiClient user settings";

    private final File configFile;

    /**
     * Creates access to the default {@code PhiClient/settings.properties} file.
     */
    public PhiThemeConfig() {
        this(PhiPaths.configFile("settings.properties"));
    }

    /**
     * Creates access to an explicit settings file. Primarily useful for isolated validation.
     *
     * @param configFile the properties file.
     */
    public PhiThemeConfig(File configFile) {
        if (configFile == null) {
            throw new IllegalArgumentException("Settings config file must not be null.");
        }
        this.configFile = configFile.getAbsoluteFile();
    }

    /**
     * @return the absolute properties file path.
     */
    public File getConfigFile() {
        return this.configFile;
    }

    /**
     * Reads the persisted theme mode.
     *
     * @return the stored mode, or {@link PhiTheme.Mode#LIGHT} when the file or value is missing,
     *         unreadable, malformed or unknown.
     */
    public PhiTheme.Mode load() {
        if (!this.configFile.isFile()) {
            return PhiTheme.Mode.LIGHT;
        }

        Properties properties = PhiConfigIO.readPropertiesOrNull(this.configFile, LOG_PREFIX);
        if (properties == null) {
            return PhiTheme.Mode.LIGHT;
        }

        if (!isSupportedSchema(properties)) {
            return PhiTheme.Mode.LIGHT;
        }

        String raw = properties.getProperty(KEY_THEME);
        if (raw == null || raw.trim().isEmpty()) {
            return PhiTheme.Mode.LIGHT;
        }

        PhiTheme.Mode mode = PhiTheme.Mode.fromId(raw);
        if (mode == null) {
            PhiLogger.warn(LOG_PREFIX + "invalid " + KEY_THEME + " value '" + raw
                    + "'; falling back to light.");
            return PhiTheme.Mode.LIGHT;
        }
        return mode;
    }

    /**
     * Stores the theme mode while preserving unrelated properties.
     *
     * @param mode the mode to persist.
     * @return true when the target file was replaced.
     */
    public boolean save(PhiTheme.Mode mode) {
        if (mode == null) {
            return false;
        }

        Properties properties = readExistingProperties();
        properties.setProperty(KEY_SCHEMA_VERSION, String.valueOf(CURRENT_SCHEMA_VERSION));
        properties.setProperty(KEY_THEME, mode.getId());

        return PhiConfigIO.saveProperties(this.configFile, properties, STORE_COMMENT, LOG_PREFIX);
    }

    private Properties readExistingProperties() {
        if (!this.configFile.isFile()) {
            return new Properties();
        }

        Properties properties = PhiConfigIO.readPropertiesOrNull(this.configFile, LOG_PREFIX);
        return properties != null ? properties : new Properties();
    }

    private static boolean isSupportedSchema(Properties properties) {
        String raw = properties.getProperty(KEY_SCHEMA_VERSION);
        if (raw == null) {
            return true;
        }
        try {
            int parsed = Integer.parseInt(raw.trim());
            if (parsed == CURRENT_SCHEMA_VERSION) {
                return true;
            }
        } catch (NumberFormatException ignored) {
            // Logged below together with unsupported versions.
        }
        PhiLogger.warn(LOG_PREFIX + "unsupported or invalid " + KEY_SCHEMA_VERSION + " value '"
                + raw + "'; falling back to light.");
        return false;
    }

}
