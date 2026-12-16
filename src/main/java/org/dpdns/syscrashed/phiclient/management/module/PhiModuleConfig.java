package org.dpdns.syscrashed.phiclient.management.module;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.utils.IoUtils;
import org.dpdns.syscrashed.phiclient.utils.PhiPaths;

/**
 * Loads and atomically stores the versioned module configuration snapshot (package
 * {@code org.dpdns.syscrashed.phiclient.management.module}).
 *
 * <p>The file is {@code <game dir>/PhiClient/modules.properties}. A {@link Snapshot} is a reusable
 * in-memory key/value model: semantic codecs live in the module manager, while this class only
 * preserves unknown keys and performs UTF-8 file I/O. Saves write a sibling temporary file and
 * replace the target with an atomic move when supported, falling back to a standard move with an
 * English warning otherwise.</p>
 */
public final class PhiModuleConfig {

    /** Current configuration schema version. */
    public static final int CURRENT_SCHEMA_VERSION = 1;

    /** Property key storing the schema version. */
    public static final String KEY_SCHEMA_VERSION = "schemaVersion";

    private static final String LOG_PREFIX = "[Modules] ";
    private static final String TEMP_SUFFIX = ".tmp";
    private static final String STORE_COMMENT = "PhiClient modules configuration";

    private final File configFile;

    /**
     * A mutable in-memory configuration snapshot that preserves every property key, including keys
     * unknown to the current version.
     */
    public static final class Snapshot {

        private final Map<String, String> values = new LinkedHashMap<String, String>();

        /**
         * @return the stored schema version, or {@link #CURRENT_SCHEMA_VERSION} when missing or
         *         malformed.
         */
        public int getSchemaVersion() {
            String raw = this.values.get(KEY_SCHEMA_VERSION);
            if (raw == null) {
                return CURRENT_SCHEMA_VERSION;
            }
            try {
                int parsed = Integer.parseInt(raw.trim());
                return parsed > 0 ? parsed : CURRENT_SCHEMA_VERSION;
            } catch (NumberFormatException exception) {
                return CURRENT_SCHEMA_VERSION;
            }
        }

        /**
         * Stores the schema version.
         *
         * @param schemaVersion the positive schema version.
         */
        public void setSchemaVersion(int schemaVersion) {
            if (schemaVersion <= 0) {
                throw new IllegalArgumentException("Schema version must be positive: " + schemaVersion);
            }
            this.values.put(KEY_SCHEMA_VERSION, String.valueOf(schemaVersion));
        }

        /**
         * @param key the property key.
         * @return the raw value, or {@code null} when absent.
         */
        public String get(String key) {
            return key != null ? this.values.get(key) : null;
        }

        /**
         * @param key the property key.
         * @return true when the key exists.
         */
        public boolean containsKey(String key) {
            return key != null && this.values.containsKey(key);
        }

        /**
         * Stores a raw value.
         *
         * @param key   the non-empty property key.
         * @param value the raw value; {@code null} removes the key.
         */
        public void put(String key, String value) {
            if (key == null || key.trim().isEmpty()) {
                throw new IllegalArgumentException("Property key must not be empty.");
            }
            if (value == null) {
                this.values.remove(key);
            } else {
                this.values.put(key, value);
            }
        }

        /**
         * @return an unmodifiable live view of all stored properties.
         */
        public Map<String, String> asMap() {
            return Collections.unmodifiableMap(this.values);
        }

        /**
         * @return an independent copy of this snapshot.
         */
        public Snapshot copy() {
            Snapshot copy = new Snapshot();
            copy.values.putAll(this.values);
            return copy;
        }
    }

    /**
     * Creates the default configuration access for {@code PhiClient/modules.properties}.
     */
    public PhiModuleConfig() {
        this(PhiPaths.configFile("modules.properties"));
    }

    /**
     * Creates configuration access for an explicit file. Primarily useful for isolated validation
     * and future reusable profile storage.
     *
     * @param configFile the properties file.
     */
    public PhiModuleConfig(File configFile) {
        if (configFile == null) {
            throw new IllegalArgumentException("Module config file must not be null.");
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
     * Reads the configuration file into a snapshot. Missing, unreadable or syntactically corrupt
     * files yield a schema-version-1 snapshot with defaults supplied by the manager.
     *
     * @return a snapshot, never {@code null}.
     */
    public Snapshot load() {
        Snapshot snapshot = new Snapshot();
        snapshot.setSchemaVersion(CURRENT_SCHEMA_VERSION);
        if (!this.configFile.isFile()) {
            return snapshot;
        }

        Properties properties = new Properties();
        Reader reader = null;
        try {
            reader = new InputStreamReader(new FileInputStream(this.configFile), StandardCharsets.UTF_8);
            properties.load(reader);
        } catch (IOException exception) {
            PhiLogger.warn(LOG_PREFIX + "could not read " + this.configFile.getName()
                    + "; using defaults: " + exception.getMessage());
            return snapshot;
        } catch (IllegalArgumentException exception) {
            PhiLogger.warn(LOG_PREFIX + "malformed " + this.configFile.getName()
                    + "; using defaults: " + exception.getMessage());
            return snapshot;
        } finally {
            IoUtils.closeQuietly(reader);
        }

        snapshot = decode(properties);
        normalizeSchemaVersion(snapshot);
        return snapshot;
    }

    /**
     * Stores the snapshot while preserving every property key it contains. A temporary file in the
     * target directory is replaced atomically when supported; I/O failures are logged and never
     * thrown into the game loop.
     *
     * @param snapshot the snapshot to persist.
     * @return true when the target file was replaced.
     */
    public boolean save(Snapshot snapshot) {
        if (snapshot == null) {
            return false;
        }

        Snapshot stored = snapshot.copy();
        normalizeSchemaVersion(stored);
        Properties properties = encode(stored);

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
                    // Best effort cleanup; the original config file remains intact.
                }
            }
        }
    }

    private static Snapshot decode(Properties properties) {
        Snapshot snapshot = new Snapshot();
        Set<String> names = new TreeSet<String>(properties.stringPropertyNames());
        for (String name : names) {
            if (name.trim().isEmpty()) {
                PhiLogger.warn(LOG_PREFIX + "ignoring a property with an empty key.");
                continue;
            }
            snapshot.put(name, properties.getProperty(name));
        }
        return snapshot;
    }

    private static Properties encode(Snapshot snapshot) {
        Properties properties = new Properties();
        for (Map.Entry<String, String> entry : snapshot.asMap().entrySet()) {
            properties.setProperty(entry.getKey(), entry.getValue());
        }
        return properties;
    }

    private static void normalizeSchemaVersion(Snapshot snapshot) {
        String raw = snapshot.get(KEY_SCHEMA_VERSION);
        if (raw != null) {
            try {
                int parsed = Integer.parseInt(raw.trim());
                if (parsed > 0) {
                    snapshot.setSchemaVersion(parsed);
                    return;
                }
            } catch (NumberFormatException ignored) {
                // Fall through to the default and warning below.
            }
        }

        if (raw != null) {
            PhiLogger.warn(LOG_PREFIX + "invalid schemaVersion '" + raw
                    + "'; using " + CURRENT_SCHEMA_VERSION + ".");
        }
        snapshot.setSchemaVersion(CURRENT_SCHEMA_VERSION);
    }
}
