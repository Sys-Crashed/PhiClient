package org.dpdns.syscrashed.phiclient.i18n;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.utils.IoUtils;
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
        Reader reader = null;
        try {
            Properties properties = new Properties();
            reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8);
            properties.load(reader);
            String id = properties.getProperty(LANGUAGE_KEY);
            return PhiLanguage.fromId(id);
        } catch (Exception e) {
            PhiLogger.warn("PhiI18n - failed to read language config, falling back to en_US");
            return PhiLanguage.EN_US;
        } finally {
            IoUtils.closeQuietly(reader);
        }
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

        Path target = file.toPath();
        Path parent = target.getParent();
        Path temporary = null;
        try {
            if (parent != null) {
                Files.createDirectories(parent);
                temporary = Files.createTempFile(parent, file.getName() + ".", ".tmp");
            } else {
                temporary = Files.createTempFile(file.getName() + ".", ".tmp");
            }

            Properties properties = new Properties();
            properties.setProperty(LANGUAGE_KEY, language.getId());
            Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8);
            try {
                properties.store(writer, "PhiClient language selection");
            } finally {
                IoUtils.closeQuietly(writer);
            }

            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                PhiLogger.warn("PhiI18n - atomic replace is not supported for "
                        + file.getName() + "; falling back to a standard move");
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            temporary = null;
            return true;
        } catch (IOException e) {
            PhiLogger.warn("PhiI18n - failed to save language config");
            return false;
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // Best effort cleanup; the previous language file remains intact.
                }
            }
        }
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
