package org.dpdns.syscrashed.phiclient.management.settings;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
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
    private static final String TEMP_SUFFIX = ".tmp";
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

        Properties properties = new Properties();
        BufferedReader reader = null;
        try {
            reader = Files.newBufferedReader(this.configFile.toPath(), StandardCharsets.UTF_8);
            properties.load(reader);
        } catch (IOException exception) {
            PhiLogger.warn(LOG_PREFIX + "could not read " + this.configFile.getName()
                    + "; falling back to light: " + exception.getMessage());
            return PhiTheme.Mode.LIGHT;
        } catch (IllegalArgumentException exception) {
            PhiLogger.warn(LOG_PREFIX + "malformed " + this.configFile.getName()
                    + "; falling back to light: " + exception.getMessage());
            return PhiTheme.Mode.LIGHT;
        } finally {
            closeQuietly(reader);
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

        Path target = this.configFile.toPath();
        Path parent = target.getParent();
        Path temporary = null;
        try {
            if (parent != null) {
                Files.createDirectories(parent);
                temporary = Files.createTempFile(parent, this.configFile.getName() + ".", TEMP_SUFFIX);
            } else {
                temporary = Files.createTempFile(this.configFile.getName() + ".", TEMP_SUFFIX);
            }

            BufferedWriter writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8);
            try {
                properties.store(writer, STORE_COMMENT);
            } finally {
                writer.close();
            }

            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                PhiLogger.warn(LOG_PREFIX + "atomic replace is not supported for "
                        + this.configFile.getName() + "; falling back to a standard move.");
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            temporary = null;
            return true;
        } catch (IOException exception) {
            PhiLogger.error(LOG_PREFIX + "could not write " + this.configFile.getName()
                    + ": " + exception.getMessage());
            return false;
        } catch (RuntimeException exception) {
            PhiLogger.error(LOG_PREFIX + "could not write " + this.configFile.getName()
                    + ": " + exception.getMessage());
            return false;
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // Best effort cleanup; the original settings file remains intact.
                }
            }
        }
    }

    private Properties readExistingProperties() {
        Properties properties = new Properties();
        if (!this.configFile.isFile()) {
            return properties;
        }

        BufferedReader reader = null;
        try {
            reader = Files.newBufferedReader(this.configFile.toPath(), StandardCharsets.UTF_8);
            properties.load(reader);
        } catch (IOException exception) {
            PhiLogger.warn(LOG_PREFIX + "could not read existing " + this.configFile.getName()
                    + " before saving: " + exception.getMessage());
            return new Properties();
        } catch (IllegalArgumentException exception) {
            PhiLogger.warn(LOG_PREFIX + "malformed existing " + this.configFile.getName()
                    + " before saving: " + exception.getMessage());
            return new Properties();
        } finally {
            closeQuietly(reader);
        }
        return properties;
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

    private static void closeQuietly(BufferedReader reader) {
        if (reader != null) {
            try {
                reader.close();
            } catch (IOException ignored) {
                // Best effort.
            }
        }
    }
}
