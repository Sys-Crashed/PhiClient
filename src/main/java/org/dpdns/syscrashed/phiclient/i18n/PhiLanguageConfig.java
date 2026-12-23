package org.dpdns.syscrashed.phiclient.i18n;

import java.io.File;
import java.util.Properties;

import org.dpdns.syscrashed.phiclient.utils.PhiConfigIO;
import org.dpdns.syscrashed.phiclient.utils.PhiPaths;

/**
 * Persists the selected language in {@code <game dir>/PhiClient/config.properties}
 * (package {@code org.dpdns.syscrashed.phiclient.i18n}).
 *
 * <p>The config file is a plain {@link Properties} file written and read with an explicit UTF-8
 * encoding, following the same {@code PhiClient/} game-directory convention as
 * {@code PhiMusicPlayer}. A missing, empty or corrupt file simply falls back to
 * {@link PhiLanguage#EN_US}; failures never throw, so startup can never be blocked by the config.</p>
 */
public final class PhiLanguageConfig {

    /** The property key holding the language id. */
    private static final String LANGUAGE_KEY = "language";

    private PhiLanguageConfig() {
    }

    /**
     * @return the configured language properties file.
     */
    public static File getConfigFile() {
        return resolveFile();
    }

    /**
     * Reads the persisted language from the config file.
     *
     * @return the stored language, or {@link PhiLanguage#EN_US} when the file is missing, unreadable
     *         or contains an unknown id.
     */
    public static PhiLanguage load() {
        File file = resolveFile();
        if (file == null || !file.isFile()) {
            return PhiLanguage.EN_US;
        }
        Properties properties = PhiConfigIO.readPropertiesOrNull(file, "PhiI18n - ");
        if (properties == null) {
            return PhiLanguage.EN_US;
        }
        return PhiLanguage.fromId(properties.getProperty(LANGUAGE_KEY));
    }

    /**
     * Writes the selected language to the config file, creating the parent directory if needed.
     * Failures are logged and ignored - the in-memory language is always the source of truth for
     * the running session.
     *
     * @param language the language to persist.
     */
    public static boolean save(PhiLanguage language) {
        File file = resolveFile();
        if (file == null) {
            return false;
        }
        if (language == null) {
            return false;
        }

        Properties properties = new Properties();
        properties.setProperty(LANGUAGE_KEY, language.getId());
        return PhiConfigIO.saveProperties(file, properties, "PhiClient language selection",
                "PhiI18n - ");
    }

    /**
     * Resolves the config file inside the game directory. The game directory convention lives in
     * {@link PhiPaths}, so this class no longer depends on Minecraft directly.
     *
     * @return the config file.
     */
    private static File resolveFile() {
        return PhiPaths.configFile("config.properties");
    }
}
