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
 * Schema-3 storage for the local cosmetic selection and per-cosmetic settings (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>The persisted file is {@code <game dir>/PhiClient/cosmetics.properties}. Missing files mean
 * "do not wear" with default cosmetic settings. Schema 1 and schema 2 files remain readable and
 * gain defaults for newer settings; new writes use schema 3. Bad schema versions, malformed input,
 * unknown properties, unknown slots and unknown or mismatched cosmetic identifiers fall back to an
 * empty selection with one English warning. Writes use the shared atomic UTF-8 properties
 * helper.</p>
 */
public final class PhiCosmeticConfig {

    /** Current configuration schema version. */
    public static final int CURRENT_SCHEMA_VERSION = 3;

    /** Property key holding the schema version. */
    public static final String KEY_SCHEMA_VERSION = "schemaVersion";

    /** Property key holding the head slot selection. */
    public static final String KEY_SLOT_HEAD = "slot." + PhiCosmeticSlot.HEAD.getId();

    /** Property key holding the headphone color scheme. */
    public static final String KEY_HEADPHONE_COLOR = "headphone.color";

    /** Property key holding whether the headphone microphone is visible. */
    public static final String KEY_HEADPHONE_MICROPHONE = "headphone.microphone";

    /** Property key holding whether the Santa hat crown is skewed. */
    public static final String KEY_SANTA_HAT_TILTED = "santa_hat.tilted";

    /** Property key holding the face mask color. */
    public static final String KEY_MASK_COLOR = "mask.color";

    /** Property key holding the face mask vertical offset in model pixels. */
    public static final String KEY_MASK_OFFSET = "mask.offset";

    /** Property key holding the sunglasses lens color. */
    public static final String KEY_SUNGLASSES_LENS_COLOR = "sunglasses.lensColor";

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
        if (schemaVersion < 1 || schemaVersion > CURRENT_SCHEMA_VERSION) {
            PhiLogger.warn(LOG_PREFIX + "unsupported schemaVersion " + schemaVersion
                    + "; using no cosmetic.");
            return PhiCosmeticSelection.none();
        }

        Set<String> allowed = new HashSet<String>();
        allowed.add(KEY_SCHEMA_VERSION);
        allowed.add(KEY_SLOT_HEAD);
        if (schemaVersion >= 2) {
            allowed.add(KEY_HEADPHONE_COLOR);
            allowed.add(KEY_HEADPHONE_MICROPHONE);
        }
        if (schemaVersion >= 3) {
            allowed.add(KEY_SANTA_HAT_TILTED);
            allowed.add(KEY_MASK_COLOR);
            allowed.add(KEY_MASK_OFFSET);
            allowed.add(KEY_SUNGLASSES_LENS_COLOR);
        }
        Set<String> names = new TreeSet<String>(properties.stringPropertyNames());
        for (String name : names) {
            if (!allowed.contains(name)) {
                PhiLogger.warn(LOG_PREFIX + "unknown property '" + name
                        + "'; using no cosmetic.");
                return PhiCosmeticSelection.none();
            }
        }

        PhiCosmeticSelection selection = PhiCosmeticSelection.none();
        String rawHead = properties.getProperty(KEY_SLOT_HEAD);
        if (rawHead != null) {
            String head = rawHead.trim();
            if (!PhiCosmeticSelection.NONE.equals(head)) {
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
                    PhiLogger.warn(LOG_PREFIX + "unknown cosmetic '" + head
                            + "'; using no cosmetic.");
                    return PhiCosmeticSelection.none();
                }
                selection = PhiCosmeticSelection.of(PhiCosmeticSlot.HEAD, head);
            }
        }

        PhiCosmeticSettings settings = PhiCosmeticSettings.defaults();
        if (schemaVersion >= 2) {
            settings = settings.withHeadphoneSettings(loadHeadphoneSettings(properties));
        }
        if (schemaVersion >= 3) {
            settings = settings
                    .withSantaHatSettings(loadSantaHatSettings(properties))
                    .withFaceMaskSettings(loadFaceMaskSettings(properties))
                    .withSunglassesSettings(loadSunglassesSettings(properties));
        }
        return selection.withSettings(settings);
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
        PhiHeadphoneSettings settings = selection.getHeadphoneSettings();
        properties.setProperty(KEY_HEADPHONE_COLOR, settings.getColorScheme().getId());
        properties.setProperty(KEY_HEADPHONE_MICROPHONE,
                Boolean.toString(settings.isMicrophoneEnabled()));
        PhiCosmeticSettings allSettings = selection.getSettings();
        properties.setProperty(KEY_SANTA_HAT_TILTED,
                Boolean.toString(allSettings.getSantaHatSettings().isTilted()));
        PhiFaceMaskSettings mask = allSettings.getFaceMaskSettings();
        properties.setProperty(KEY_MASK_COLOR, mask.getColor().getId());
        properties.setProperty(KEY_MASK_OFFSET, Float.toString(mask.getVerticalOffset()));
        properties.setProperty(KEY_SUNGLASSES_LENS_COLOR,
                allSettings.getSunglassesSettings().getLensColor().getId());
        return PhiConfigIO.saveProperties(this.configFile, properties, STORE_COMMENT,
                LOG_PREFIX);
    }

    private static PhiSantaHatSettings loadSantaHatSettings(Properties properties) {
        String raw = properties.getProperty(KEY_SANTA_HAT_TILTED);
        if (raw == null) {
            return PhiSantaHatSettings.defaults();
        }
        String normalized = raw.trim();
        if ("true".equalsIgnoreCase(normalized)) {
            return new PhiSantaHatSettings(true);
        }
        if ("false".equalsIgnoreCase(normalized)) {
            return new PhiSantaHatSettings(false);
        }
        PhiLogger.warn(LOG_PREFIX + "invalid Santa hat tilted value '" + raw
                + "'; using default.");
        return PhiSantaHatSettings.defaults();
    }

    private static PhiFaceMaskSettings loadFaceMaskSettings(Properties properties) {
        PhiMaskColor color = PhiMaskColor.WHITE;
        String rawColor = properties.getProperty(KEY_MASK_COLOR);
        if (rawColor != null) {
            PhiMaskColor parsed = PhiMaskColor.fromId(rawColor);
            if (parsed == null) {
                PhiLogger.warn(LOG_PREFIX + "invalid face mask color '" + rawColor
                        + "'; using default.");
            } else {
                color = parsed;
            }
        }

        float offset = PhiFaceMaskSettings.DEFAULT_VERTICAL_OFFSET;
        String rawOffset = properties.getProperty(KEY_MASK_OFFSET);
        if (rawOffset != null) {
            try {
                float parsed = Float.parseFloat(rawOffset.trim());
                if (Float.isNaN(parsed) || Float.isInfinite(parsed)
                        || parsed < PhiFaceMaskSettings.MIN_VERTICAL_OFFSET
                        || parsed > PhiFaceMaskSettings.MAX_VERTICAL_OFFSET) {
                    PhiLogger.warn(LOG_PREFIX + "invalid face mask offset '" + rawOffset
                            + "'; using default.");
                } else {
                    offset = parsed;
                }
            } catch (NumberFormatException exception) {
                PhiLogger.warn(LOG_PREFIX + "invalid face mask offset '" + rawOffset
                        + "'; using default.");
            }
        }
        return new PhiFaceMaskSettings(color, offset);
    }

    private static PhiSunglassesSettings loadSunglassesSettings(Properties properties) {
        String raw = properties.getProperty(KEY_SUNGLASSES_LENS_COLOR);
        if (raw == null) {
            return PhiSunglassesSettings.defaults();
        }
        PhiSunglassesLensColor color = PhiSunglassesLensColor.fromId(raw);
        if (color == null) {
            PhiLogger.warn(LOG_PREFIX + "invalid sunglasses lens color '" + raw
                    + "'; using default.");
            return PhiSunglassesSettings.defaults();
        }
        return new PhiSunglassesSettings(color);
    }

    private static PhiHeadphoneSettings loadHeadphoneSettings(Properties properties) {
        PhiHeadphoneSettings settings = PhiHeadphoneSettings.defaults();

        String rawColor = properties.getProperty(KEY_HEADPHONE_COLOR);
        if (rawColor != null) {
            PhiCosmeticColorScheme color = PhiCosmeticColorScheme.fromId(rawColor);
            if (color == null) {
                PhiLogger.warn(LOG_PREFIX + "invalid headphone color '" + rawColor
                        + "'; using default.");
            } else {
                settings = settings.withColorScheme(color);
            }
        }

        String rawMicrophone = properties.getProperty(KEY_HEADPHONE_MICROPHONE);
        if (rawMicrophone != null) {
            String normalized = rawMicrophone.trim();
            if ("true".equalsIgnoreCase(normalized)) {
                settings = settings.withMicrophoneEnabled(true);
            } else if ("false".equalsIgnoreCase(normalized)) {
                settings = settings.withMicrophoneEnabled(false);
            } else {
                PhiLogger.warn(LOG_PREFIX + "invalid headphone microphone '" + rawMicrophone
                        + "'; using default.");
            }
        }
        return settings;
    }
}
