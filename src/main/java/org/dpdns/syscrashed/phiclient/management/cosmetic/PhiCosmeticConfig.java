package org.dpdns.syscrashed.phiclient.management.cosmetic;

import java.io.File;
import java.util.Collection;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.utils.PhiConfigIO;
import org.dpdns.syscrashed.phiclient.utils.PhiPaths;

/**
 * Schema-1 storage for the local cosmetic selection (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>The persisted file is {@code <game dir>/PhiClient/cosmetics.properties}. Missing files mean
 * "do not wear". Bad schema versions, malformed input, unknown properties, unknown slots and
 * unknown or mismatched cosmetic identifiers fall back to an empty selection with one English
 * warning. Writes use the shared atomic UTF-8 properties helper.</p>
 */
public final class PhiCosmeticConfig {

    /** Current configuration schema version. */
    public static final int CURRENT_SCHEMA_VERSION = 1;

    /** Property key holding the schema version. */
    public static final String KEY_SCHEMA_VERSION = "schemaVersion";

    /** Property key holding the head slot selection. */
    public static final String KEY_SLOT_HEAD = "slot." + PhiCosmeticSlot.HEAD.getId();

    private static final String LOG_PREFIX = "[Cosmetics] ";
    private static final String STORE_COMMENT = "PhiClient cosmetics configuration";

    private final File configFile;

    /**
     * Creates configuration access for {@code PhiClient/cosmetics.properties}.
     */
    public PhiCosmeticConfig() {
        this(PhiPaths.configFile("cosmetics.properties"));
    }

    /**
     * Creates configuration access for an explicit file.
     *
     * @param configFile the properties file.
     */
    public PhiCosmeticConfig(File configFile) {
        if (configFile == null) {
            throw new IllegalArgumentException("Cosmetic config file must not be null.");
        }
        this.configFile = configFile.getAbsoluteFile();
    }

    /** @return the absolute properties file path. */
    public File getConfigFile() {
        return this.configFile;
    }

    /**
     * Loads and validates the cosmetic selection.
     *
     * @param definitions the known definitions captured by the caller.
     * @return an immutable selection, never {@code null}.
     */
    public PhiCosmeticSelection load(Collection<PhiCosmeticDefinition> definitions) {
        if (definitions == null) {
            throw new IllegalArgumentException("Cosmetic definitions must not be null.");
        }
        if (!this.configFile.isFile()) {
            return PhiCosmeticSelection.none();
        }

        Properties properties = PhiConfigIO.readPropertiesOrNull(this.configFile, LOG_PREFIX);
        if (properties == null) {
            return PhiCosmeticSelection.none();
        }

        Set<String> names = new TreeSet<String>(properties.stringPropertyNames());
        for (String name : names) {
            if (!KEY_SCHEMA_VERSION.equals(name) && !KEY_SLOT_HEAD.equals(name)) {
                PhiLogger.warn(LOG_PREFIX + "unknown property '" + name
                        + "'; using no cosmetic.");
                return PhiCosmeticSelection.none();
            }
        }

        String rawSchema = properties.getProperty(KEY_SCHEMA_VERSION);
        if (rawSchema == null) {
            PhiLogger.warn(LOG_PREFIX + "missing schemaVersion; using no cosmetic.");
            return PhiCosmeticSelection.none();
        }
        int schemaVersion;
        try {
            schemaVersion = Integer.parseInt(rawSchema.trim());
        } catch (NumberFormatException exception) {
            PhiLogger.warn(LOG_PREFIX + "invalid schemaVersion '" + rawSchema
                    + "'; using no cosmetic.");
            return PhiCosmeticSelection.none();
        }
        if (schemaVersion != CURRENT_SCHEMA_VERSION) {
            PhiLogger.warn(LOG_PREFIX + "unsupported schemaVersion " + schemaVersion
                    + "; using no cosmetic.");
            return PhiCosmeticSelection.none();
        }

        String rawHead = properties.getProperty(KEY_SLOT_HEAD);
        if (rawHead == null) {
            return PhiCosmeticSelection.none();
        }
        String head = rawHead.trim();
        if (PhiCosmeticSelection.NONE.equals(head)) {
            return PhiCosmeticSelection.none();
        }
        if (!PhiCosmeticDefinition.isValidId(head)) {
            PhiLogger.warn(LOG_PREFIX + "invalid head selection '" + rawHead
                    + "'; using no cosmetic.");
            return PhiCosmeticSelection.none();
        }

        Set<String> knownIds = new HashSet<String>();
        for (PhiCosmeticDefinition definition : definitions) {
            if (definition != null && definition.getSlot() == PhiCosmeticSlot.HEAD) {
                knownIds.add(definition.getId());
            }
        }
        if (!knownIds.contains(head)) {
            PhiLogger.warn(LOG_PREFIX + "unknown cosmetic '" + head + "'; using no cosmetic.");
            return PhiCosmeticSelection.none();
        }

        return PhiCosmeticSelection.of(PhiCosmeticSlot.HEAD, head);
    }

    /**
     * Atomically stores the selection.
     *
     * @param selection the immutable selection snapshot.
     * @return true when the target file was replaced.
     */
    public boolean save(PhiCosmeticSelection selection) {
        if (selection == null) {
            return false;
        }
        String head = selection.getConfigValue(PhiCosmeticSlot.HEAD);
        if (!PhiCosmeticSelection.NONE.equals(head)
                && !PhiCosmeticDefinition.isValidId(head)) {
            return false;
        }

        Properties properties = new Properties();
        properties.setProperty(KEY_SCHEMA_VERSION,
                String.valueOf(CURRENT_SCHEMA_VERSION));
        properties.setProperty(KEY_SLOT_HEAD, head);
        return PhiConfigIO.saveProperties(this.configFile, properties, STORE_COMMENT,
                LOG_PREFIX);
    }
}
