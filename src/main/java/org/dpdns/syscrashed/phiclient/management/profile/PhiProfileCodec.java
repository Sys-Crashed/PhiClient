package org.dpdns.syscrashed.phiclient.management.profile;

import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.i18n.PhiLanguage;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticColorScheme;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticDefinition;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSelection;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSlot;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiFaceMaskSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiHeadphoneSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiMaskColor;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiSantaHatSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiSunglassesLensColor;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiSunglassesSettings;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorX;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorY;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting;
import org.dpdns.syscrashed.phiclient.management.settings.PhiUserSettings;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

/**
 * Strict encoder and decoder of the single-file {@code .phiprofile} format (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile}).
 *
 * <p>The codec uses the Gson version already bundled with Minecraft 1.8.9, disables lenient
 * parsing and builds a bounded tree whose objects reject duplicate keys. Only declared Profile
 * fields and allowlisted module IDs are imported. The checksum is computed over the canonical
 * payload with sorted keys, so formatting and object-member order do not affect integrity, while
 * comments, trailing commas, duplicate keys and wrong types are always rejected.</p>
 */
public final class PhiProfileCodec {

    /** Maximum accepted Profile file size. */
    public static final int MAX_FILE_BYTES = 2 * 1024 * 1024;

    /** Maximum JSON nesting depth. */
    public static final int MAX_JSON_DEPTH = 12;

    /** Maximum members in one JSON object or array. */
    public static final int MAX_COLLECTION_MEMBERS = 256;

    /** Maximum nodes in one document. */
    public static final int MAX_JSON_NODES = 20000;

    /** Maximum length of one JSON string. */
    public static final int MAX_STRING_LENGTH = 4096;

    /** Minimum client version required by Profiles containing the cosmetics section. */
    public static final String COSMETICS_MINIMUM_CLIENT_VERSION = "0.5.0";

    private static final Set<String> TOP_LEVEL_KEYS = immutableSet(
            "formatId", "schemaVersion", "minimumClientVersion", "profileId", "name",
            "description", "exportedAtUtc", "exportedByClientVersion", "checksum", "sections");
    private static final Set<String> SECTION_KEYS =
            immutableSet("settings", "modules", "cosmetics");
    private static final Set<String> SETTINGS_KEYS = immutableSet(
            "appearance.theme", "language.locale", "interface.hudRoundedCorners");
    private static final Set<String> MODULE_KEYS = immutableSet("enabled", "settings", "hud");
    private static final Set<String> HUD_KEYS = immutableSet("horizontalAnchor",
            "verticalAnchor", "centerX", "centerY", "scale");
    private static final Set<String> COSMETICS_KEYS = immutableSet(
            "slot.head", "headphone.color", "headphone.microphone", "santa_hat.tilted",
            "mask.color", "mask.offset", "sunglasses.lensColor");
    private final String clientVersion;

    /**
     * Creates a codec using the running PhiClient version.
     */
    public PhiProfileCodec() {
        this(PhiClient.VERSION);
    }

    /**
     * Creates a codec with an explicit client version, primarily for isolated checks.
     *
     * @param clientVersion a {@code major.minor.patch} version.
     */
    public PhiProfileCodec(String clientVersion) {
        this.clientVersion = clientVersion != null ? clientVersion : PhiClient.VERSION;
    }

    /**
     * Encodes a document and computes its checksum.
     *
     * @param document the document to encode.
     * @return UTF-8 JSON text ending in a newline.
     * @throws PhiProfileException when the manifest or snapshot is not valid.
     */
    public String encode(PhiProfileDocument document) throws PhiProfileException {
        return encodeInternal(document, true);
    }

    /**
     * Encodes a v0.4.x-compatible Profile without the cosmetics section. This package-private
     * entry exists only to validate backward compatibility with files written before v0.5.0.
     *
     * @param document the legacy document to encode.
     * @return UTF-8 JSON text ending in a newline.
     * @throws PhiProfileException when the manifest or snapshot is not valid.
     */
    String encodeLegacy(PhiProfileDocument document) throws PhiProfileException {
        return encodeInternal(document, false);
    }

    private String encodeInternal(PhiProfileDocument document, boolean includeCosmetics)
            throws PhiProfileException {
        if (document == null) {
            throw new PhiProfileException(PhiProfileError.INVALID_FORMAT);
        }

        PhiProfileManifest manifest = document.getManifest();
        PhiProfileSnapshot snapshot = document.getSnapshot();
        PhiProfileManifest.validateStoredName(manifest.getName());
        PhiProfileManifest.validateStoredDescription(manifest.getDescription());
        PhiProfileManifest.canonicalProfileId(manifest.getProfileId());
        PhiProfileManifest.validateInstant(manifest.getExportedAtUtc());
        PhiProfileManifest.parseVersion(manifest.getMinimumClientVersion());
        PhiProfileManifest.parseVersion(manifest.getExportedByClientVersion());
        PhiProfileManifest.parseVersion(this.clientVersion);

        if (PhiProfileManifest.compareVersions(manifest.getMinimumClientVersion(),
                this.clientVersion) > 0) {
            throw new PhiProfileException(PhiProfileError.CLIENT_TOO_OLD);
        }
        if (includeCosmetics && PhiProfileManifest.compareVersions(
                manifest.getMinimumClientVersion(),
                COSMETICS_MINIMUM_CLIENT_VERSION) < 0) {
            throw new PhiProfileException(PhiProfileError.INVALID_VERSION);
        }

        Value sections = sectionsValue(snapshot, includeCosmetics);
        Value payload = Values.object();
        payload.put("formatId", Values.string(PhiProfileManifest.FORMAT_ID));
        payload.put("schemaVersion", Values.number(PhiProfileManifest.SCHEMA_VERSION));
        payload.put("minimumClientVersion",
                Values.string(manifest.getMinimumClientVersion()));
        payload.put("profileId", Values.string(manifest.getProfileId()));
        payload.put("name", Values.string(manifest.getName()));
        payload.put("description", Values.string(manifest.getDescription()));
        payload.put("exportedAtUtc", Values.string(manifest.getExportedAtUtc()));
        payload.put("exportedByClientVersion",
                Values.string(manifest.getExportedByClientVersion()));
        payload.put("sections", sections);

        String checksum = sha256(canonicalJson(payload));
        Value output = Values.object();
        output.put("formatId", payload.get("formatId"));
        output.put("schemaVersion", payload.get("schemaVersion"));
        output.put("minimumClientVersion", payload.get("minimumClientVersion"));
        output.put("profileId", payload.get("profileId"));
        output.put("name", payload.get("name"));
        output.put("description", payload.get("description"));
        output.put("exportedAtUtc", payload.get("exportedAtUtc"));
        output.put("exportedByClientVersion", payload.get("exportedByClientVersion"));
        output.put("checksum", Values.string(checksum));
        output.put("sections", sections);
        return prettyJson(output) + "\n";
    }

    /**
     * @param document the document to encode.
     * @return UTF-8 encoded bytes.
     * @throws PhiProfileException when the document is invalid.
     */
    public byte[] encodeBytes(PhiProfileDocument document) throws PhiProfileException {
        return encode(document).getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Decodes and validates one Profile file.
     *
     * @param bytes    the complete file bytes.
     * @param schema   the known module definitions captured on the client thread.
     * @param warnings receives stable note codes for ignored or defaulted fields.
     * @return the validated document.
     * @throws PhiProfileException when any structural, semantic or integrity check fails.
     */
    public PhiProfileDocument decode(byte[] bytes, PhiProfileSchema schema,
                                     List<String> warnings) throws PhiProfileException {
        if (schema == null) {
            throw new PhiProfileException(PhiProfileError.INVALID_FORMAT);
        }
        if (warnings == null) {
            warnings = new ArrayList<String>();
        }
        if (bytes == null) {
            throw new PhiProfileException(PhiProfileError.INVALID_JSON);
        }
        if (bytes.length > MAX_FILE_BYTES) {
            throw new PhiProfileException(PhiProfileError.FILE_TOO_LARGE);
        }

        String text = decodeUtf8(bytes);
        Value root = parseStrict(text);
        Map<String, Value> object = requireObject(root, PhiProfileError.INVALID_FORMAT);
        requireAllowedKeys(object, TOP_LEVEL_KEYS, PhiProfileError.INVALID_FORMAT);

        String formatId = requireString(object, "formatId", PhiProfileError.INVALID_FORMAT);
        if (!PhiProfileManifest.FORMAT_ID.equals(formatId)) {
            throw new PhiProfileException(PhiProfileError.UNSUPPORTED_FORMAT);
        }

        int schemaVersion = requireInteger(object, "schemaVersion",
                PhiProfileError.UNSUPPORTED_SCHEMA);
        if (schemaVersion != PhiProfileManifest.SCHEMA_VERSION) {
            throw new PhiProfileException(PhiProfileError.UNSUPPORTED_SCHEMA);
        }

        String minimumVersion = requireString(object, "minimumClientVersion",
                PhiProfileError.INVALID_VERSION);
        PhiProfileManifest.parseVersion(minimumVersion);
        if (PhiProfileManifest.compareVersions(minimumVersion, this.clientVersion) > 0) {
            throw new PhiProfileException(PhiProfileError.CLIENT_TOO_OLD);
        }

        String profileId = PhiProfileManifest.canonicalProfileId(
                requireString(object, "profileId", PhiProfileError.INVALID_PROFILE_ID));
        String name = PhiProfileManifest.validateStoredName(
                requireString(object, "name", PhiProfileError.INVALID_NAME));
        String description = object.containsKey("description")
                ? PhiProfileManifest.validateStoredDescription(
                requireString(object, "description", PhiProfileError.INVALID_DESCRIPTION))
                : "";
        String exportedAtUtc = PhiProfileManifest.validateInstant(
                requireString(object, "exportedAtUtc", PhiProfileError.INVALID_TIMESTAMP));
        String exportedBy = requireString(object, "exportedByClientVersion",
                PhiProfileError.INVALID_VERSION);
        PhiProfileManifest.parseVersion(exportedBy);

        String checksum = requireString(object, "checksum",
                PhiProfileError.INVALID_CHECKSUM);
        if (!PhiProfileManifest.isChecksum(checksum)) {
            throw new PhiProfileException(PhiProfileError.INVALID_CHECKSUM);
        }

        Map<String, Value> sections = requireObject(object.get("sections"),
                PhiProfileError.INVALID_FORMAT);
        requireAllowedKeys(sections, SECTION_KEYS, PhiProfileError.INVALID_FORMAT);
        boolean hasCosmetics = sections.containsKey("cosmetics");
        if (hasCosmetics && PhiProfileManifest.compareVersions(minimumVersion,
                COSMETICS_MINIMUM_CLIENT_VERSION) < 0) {
            throw new PhiProfileException(PhiProfileError.INVALID_VERSION);
        }
        PhiUserSettings.Snapshot settings = decodeSettings(sections.get("settings"));
        Map<String, PhiProfileSnapshot.ModuleState> modules =
                decodeModules(sections.get("modules"), schema, warnings);
        PhiCosmeticSelection cosmetics = hasCosmetics
                ? decodeCosmetics(sections.get("cosmetics"), schema, warnings)
                : defaultCosmetics(warnings);
        PhiProfileSnapshot snapshot = new PhiProfileSnapshot(settings, modules, cosmetics);
        PhiProfileManifest manifest = new PhiProfileManifest(minimumVersion, profileId, name,
                description, exportedAtUtc, exportedBy, checksum);

        Map<String, Value> payloadObject = new LinkedHashMap<String, Value>(object);
        payloadObject.remove("checksum");
        String actualChecksum = sha256(canonicalJson(Values.object(payloadObject)));
        if (!actualChecksum.equals(checksum)) {
            throw new PhiProfileException(PhiProfileError.INVALID_CHECKSUM);
        }

        return new PhiProfileDocument(manifest, snapshot);
    }

    private Value sectionsValue(PhiProfileSnapshot snapshot, boolean includeCosmetics)
            throws PhiProfileException {
        Value settings = Values.object();
        settings.put("appearance.theme",
                Values.string(snapshot.getSettings().getTheme().getId()));
        settings.put("language.locale",
                Values.string(snapshot.getSettings().getLanguage().getId()));
        settings.put("interface.hudRoundedCorners",
                Values.bool(snapshot.getSettings().isHudRoundedCorners()));

        Value modules = Values.object();
        TreeMap<String, PhiProfileSnapshot.ModuleState> ordered =
                new TreeMap<String, PhiProfileSnapshot.ModuleState>(snapshot.getModules());
        for (Map.Entry<String, PhiProfileSnapshot.ModuleState> moduleEntry : ordered.entrySet()) {
            String moduleId = moduleEntry.getKey();
            if (!isIdentifier(moduleId)) {
                throw new PhiProfileException(PhiProfileError.INVALID_MODULE);
            }
            PhiProfileSnapshot.ModuleState state = moduleEntry.getValue();
            if (state == null) {
                throw new PhiProfileException(PhiProfileError.INVALID_MODULE);
            }

            Value module = Values.object();
            module.put("enabled", Values.bool(state.isEnabled()));
            Value settingsObject = Values.object();
            TreeMap<String, String> orderedSettings =
                    new TreeMap<String, String>(state.getSettings());
            for (Map.Entry<String, String> setting : orderedSettings.entrySet()) {
                if (!isIdentifier(setting.getKey()) || setting.getValue() == null) {
                    throw new PhiProfileException(PhiProfileError.INVALID_MODULE);
                }
                settingsObject.put(setting.getKey(), Values.string(setting.getValue()));
            }
            module.put("settings", settingsObject);

            PhiProfileSnapshot.Placement placement = state.getPlacement();
            if (placement != null) {
                Value hud = Values.object();
                hud.put("horizontalAnchor", Values.string(placement.getAnchorX().getId()));
                hud.put("verticalAnchor", Values.string(placement.getAnchorY().getId()));
                hud.put("centerX", Values.floatNumber(placement.getAnchorXPosition()));
                hud.put("centerY", Values.floatNumber(placement.getAnchorYPosition()));
                hud.put("scale", Values.floatNumber(placement.getScale()));
                module.put("hud", hud);
            }
            modules.put(moduleId, module);
        }

        Value sections = Values.object();
        sections.put("settings", settings);
        sections.put("modules", modules);
        if (includeCosmetics) {
            PhiCosmeticSelection cosmetics = snapshot.getCosmetics();
            if (cosmetics == null) {
                throw new PhiProfileException(PhiProfileError.INVALID_COSMETICS);
            }
            PhiHeadphoneSettings headphone = cosmetics.getHeadphoneSettings();
            PhiCosmeticSettings allSettings = cosmetics.getSettings();
            Value cosmeticsObject = Values.object();
            cosmeticsObject.put("slot.head",
                    Values.string(cosmetics.getConfigValue(PhiCosmeticSlot.HEAD)));
            cosmeticsObject.put("headphone.color",
                    Values.string(headphone.getColorScheme().getId()));
            cosmeticsObject.put("headphone.microphone",
                    Values.bool(headphone.isMicrophoneEnabled()));
            cosmeticsObject.put("santa_hat.tilted",
                    Values.bool(allSettings.getSantaHatSettings().isTilted()));
            cosmeticsObject.put("mask.color",
                    Values.string(allSettings.getFaceMaskSettings().getColor().getId()));
            cosmeticsObject.put("mask.offset",
                    Values.floatNumber(allSettings.getFaceMaskSettings().getVerticalOffset()));
            cosmeticsObject.put("sunglasses.lensColor",
                    Values.string(allSettings.getSunglassesSettings().getLensColor().getId()));
            sections.put("cosmetics", cosmeticsObject);
        }
        return sections;
    }

    private static PhiUserSettings.Snapshot decodeSettings(Value settingsValue)
            throws PhiProfileException {
        Map<String, Value> settings = requireObject(settingsValue,
                PhiProfileError.INVALID_SETTINGS);
        requireAllowedKeys(settings, SETTINGS_KEYS, PhiProfileError.INVALID_SETTINGS);

        String themeId = requireString(settings, "appearance.theme",
                PhiProfileError.INVALID_SETTINGS);
        PhiTheme.Mode theme = PhiTheme.Mode.fromId(themeId);
        if (theme == null || !theme.getId().equals(themeId)) {
            throw new PhiProfileException(PhiProfileError.INVALID_SETTINGS);
        }

        String languageId = requireString(settings, "language.locale",
                PhiProfileError.INVALID_SETTINGS);
        PhiLanguage language = PhiLanguage.fromId(languageId);
        if (!language.getId().equals(languageId)) {
            throw new PhiProfileException(PhiProfileError.INVALID_SETTINGS);
        }

        boolean roundedCorners = requireBoolean(settings, "interface.hudRoundedCorners",
                PhiProfileError.INVALID_SETTINGS);
        return PhiUserSettings.Snapshot.of(theme, language, roundedCorners);
    }

    private static PhiCosmeticSelection defaultCosmetics(List<String> warnings) {
        warnings.add("default_cosmetics");
        return PhiCosmeticSelection.none();
    }

    private static PhiCosmeticSelection decodeCosmetics(Value cosmeticsValue,
                                                        PhiProfileSchema schema,
                                                        List<String> warnings)
            throws PhiProfileException {
        Map<String, Value> cosmetics = requireObject(cosmeticsValue,
                PhiProfileError.INVALID_COSMETICS);
        requireAllowedKeys(cosmetics, COSMETICS_KEYS, PhiProfileError.INVALID_COSMETICS);

        String headId = requireString(cosmetics, "slot.head",
                PhiProfileError.INVALID_COSMETICS);
        PhiCosmeticSelection selection = PhiCosmeticSelection.none();
        if (!PhiCosmeticSelection.NONE.equals(headId)) {
            if (!PhiCosmeticDefinition.isValidId(headId)) {
                throw new PhiProfileException(PhiProfileError.INVALID_COSMETICS);
            }
            if (schema.getCosmeticIds().contains(headId)) {
                selection = selection.withSelection(PhiCosmeticSlot.HEAD, headId);
            } else {
                warnings.add("unknown_cosmetic:" + sanitizeNoteId(headId));
            }
        }

        String colorId = requireString(cosmetics, "headphone.color",
                PhiProfileError.INVALID_COSMETICS);
        PhiCosmeticColorScheme color = PhiCosmeticColorScheme.fromId(colorId);
        if (color == null || !color.getId().equals(colorId)) {
            throw new PhiProfileException(PhiProfileError.INVALID_COSMETICS);
        }
        boolean microphone = requireBoolean(cosmetics, "headphone.microphone",
                PhiProfileError.INVALID_COSMETICS);
        boolean santaHatTilted = !cosmetics.containsKey("santa_hat.tilted")
                || requireBoolean(cosmetics, "santa_hat.tilted",
                PhiProfileError.INVALID_COSMETICS);

        PhiMaskColor maskColor = PhiMaskColor.WHITE;
        if (cosmetics.containsKey("mask.color")) {
            String maskColorId = requireString(cosmetics, "mask.color",
                    PhiProfileError.INVALID_COSMETICS);
            maskColor = PhiMaskColor.fromId(maskColorId);
            if (maskColor == null || !maskColor.getId().equals(maskColorId)) {
                throw new PhiProfileException(PhiProfileError.INVALID_COSMETICS);
            }
        }
        float maskOffset = PhiFaceMaskSettings.DEFAULT_VERTICAL_OFFSET;
        if (cosmetics.containsKey("mask.offset")) {
            maskOffset = requireFloat(cosmetics, "mask.offset",
                    PhiProfileError.INVALID_COSMETICS);
        }
        PhiFaceMaskSettings maskSettings;
        try {
            maskSettings = new PhiFaceMaskSettings(maskColor, maskOffset);
        } catch (IllegalArgumentException exception) {
            throw new PhiProfileException(PhiProfileError.INVALID_COSMETICS);
        }

        PhiSunglassesLensColor lensColor = PhiSunglassesLensColor.BLUE;
        if (cosmetics.containsKey("sunglasses.lensColor")) {
            String lensColorId = requireString(cosmetics, "sunglasses.lensColor",
                    PhiProfileError.INVALID_COSMETICS);
            lensColor = PhiSunglassesLensColor.fromId(lensColorId);
            if (lensColor == null || !lensColor.getId().equals(lensColorId)) {
                throw new PhiProfileException(PhiProfileError.INVALID_COSMETICS);
            }
        }
        return selection
                .withHeadphoneSettings(new PhiHeadphoneSettings(color, microphone))
                .withSantaHatSettings(new PhiSantaHatSettings(santaHatTilted))
                .withFaceMaskSettings(maskSettings)
                .withSunglassesSettings(new PhiSunglassesSettings(lensColor));
    }

    private static Map<String, PhiProfileSnapshot.ModuleState> decodeModules(
            Value modulesValue, PhiProfileSchema schema, List<String> warnings)
            throws PhiProfileException {
        Map<String, Value> modules = requireObject(modulesValue,
                PhiProfileError.INVALID_MODULE);
        Map<String, PhiProfileSnapshot.ModuleState> decoded =
                new LinkedHashMap<String, PhiProfileSnapshot.ModuleState>();

        for (Map.Entry<String, Value> moduleEntry : modules.entrySet()) {
            String moduleId = moduleEntry.getKey();
            PhiProfileSchema.ModuleDefinition definition = schema.getModule(moduleId);
            if (definition == null) {
                warnings.add("unknown_module:" + sanitizeNoteId(moduleId));
                continue;
            }

            Map<String, Value> moduleObject = requireObject(moduleEntry.getValue(),
                    PhiProfileError.INVALID_MODULE);
            requireAllowedKeys(moduleObject, MODULE_KEYS, PhiProfileError.INVALID_MODULE);

            boolean enabled = definition.isDefaultEnabled();
            if (moduleObject.containsKey("enabled")) {
                enabled = requireBoolean(moduleObject, "enabled",
                        PhiProfileError.INVALID_MODULE);
            } else {
                warnings.add("default_enabled:" + moduleId);
            }

            Map<String, String> settings = new LinkedHashMap<String, String>();
            Map<String, Value> profileSettings = moduleObject.containsKey("settings")
                    ? requireObject(moduleObject.get("settings"), PhiProfileError.INVALID_MODULE)
                    : Collections.<String, Value>emptyMap();

            if (moduleObject.containsKey("settings")) {
                for (Map.Entry<String, Value> entry : profileSettings.entrySet()) {
                    if (!definition.getSettings().containsKey(entry.getKey())) {
                        warnings.add("unknown_setting:" + moduleId + "."
                                + sanitizeNoteId(entry.getKey()));
                    }
                }
            }

            for (Map.Entry<String, PhiSetting<?>> settingEntry
                    : definition.getSettings().entrySet()) {
                String settingKey = settingEntry.getKey();
                String normalized;
                if (profileSettings.containsKey(settingKey)) {
                    String encoded = encodeScalar(profileSettings.get(settingKey));
                    normalized = encoded != null
                            ? settingEntry.getValue().normalizeEncoded(encoded) : null;
                    if (normalized == null) {
                        throw new PhiProfileException(PhiProfileError.INVALID_MODULE);
                    }
                } else {
                    normalized = settingEntry.getValue().getDefaultEncoded();
                    warnings.add("default_setting:" + moduleId + "." + settingKey);
                }
                settings.put(settingKey, normalized);
            }

            PhiProfileSnapshot.Placement placement = null;
            if (definition.hasHud()) {
                if (moduleObject.containsKey("hud")) {
                    Map<String, Value> hud = requireObject(moduleObject.get("hud"),
                            PhiProfileError.INVALID_MODULE);
                    requireAllowedKeys(hud, HUD_KEYS, PhiProfileError.INVALID_MODULE);
                    PhiHudAnchorX anchorX = definition.getDefaultAnchorX();
                    if (hud.containsKey("horizontalAnchor")) {
                        String anchorId = requireString(hud, "horizontalAnchor",
                                PhiProfileError.INVALID_MODULE);
                        anchorX = PhiHudAnchorX.fromId(anchorId);
                        if (anchorX == null || !anchorX.getId().equals(anchorId)) {
                            throw new PhiProfileException(PhiProfileError.INVALID_MODULE);
                        }
                    } else {
                        warnings.add("default_anchor_x:" + moduleId);
                    }
                    PhiHudAnchorY anchorY = definition.getDefaultAnchorY();
                    if (hud.containsKey("verticalAnchor")) {
                        String anchorId = requireString(hud, "verticalAnchor",
                                PhiProfileError.INVALID_MODULE);
                        anchorY = PhiHudAnchorY.fromId(anchorId);
                        if (anchorY == null || !anchorY.getId().equals(anchorId)) {
                            throw new PhiProfileException(PhiProfileError.INVALID_MODULE);
                        }
                    } else {
                        warnings.add("default_anchor_y:" + moduleId);
                    }
                    float anchorXPosition = optionalNumber(hud, "centerX",
                            definition.getDefaultCenterX(), moduleId + ".centerX", warnings);
                    float anchorYPosition = optionalNumber(hud, "centerY",
                            definition.getDefaultCenterY(), moduleId + ".centerY", warnings);
                    float scale = optionalNumber(hud, "scale",
                            definition.getDefaultScale(), moduleId + ".scale", warnings);
                    try {
                        placement = new PhiProfileSnapshot.Placement(anchorX, anchorY,
                                anchorXPosition, anchorYPosition, scale);
                    } catch (IllegalArgumentException exception) {
                        throw new PhiProfileException(PhiProfileError.INVALID_MODULE);
                    }
                } else {
                    placement = new PhiProfileSnapshot.Placement(
                            definition.getDefaultAnchorX(), definition.getDefaultAnchorY(),
                            definition.getDefaultCenterX(), definition.getDefaultCenterY(),
                            definition.getDefaultScale());
                    warnings.add("default_hud:" + moduleId);
                }
            } else if (moduleObject.containsKey("hud")) {
                warnings.add("ignored_hud:" + moduleId);
            }

            decoded.put(moduleId, new PhiProfileSnapshot.ModuleState(enabled, settings, placement));
        }

        return decoded;
    }

    private static float optionalNumber(Map<String, Value> object, String key, float fallback,
                                        String noteId, List<String> warnings)
            throws PhiProfileException {
        if (!object.containsKey(key)) {
            warnings.add("default_hud_field:" + noteId);
            return fallback;
        }
        Value value = object.get(key);
        if (value.kind != Kind.NUMBER || Double.isNaN(value.number)
                || Double.isInfinite(value.number)) {
            throw new PhiProfileException(PhiProfileError.INVALID_MODULE);
        }
        float converted = (float) value.number;
        if (Float.isNaN(converted) || Float.isInfinite(converted)) {
            throw new PhiProfileException(PhiProfileError.INVALID_MODULE);
        }
        return converted;
    }

    private static String encodeScalar(Value value) {
        if (value == null) {
            return null;
        }
        if (value.kind == Kind.BOOLEAN) {
            return Boolean.toString(value.bool);
        }
        if (value.kind == Kind.STRING) {
            return value.text;
        }
        if (value.kind == Kind.NUMBER) {
            return canonicalNumber(value.number);
        }
        return null;
    }

    private static Value parseStrict(String text) throws PhiProfileException {
        JsonReader reader = new JsonReader(new StringReader(text));
        reader.setLenient(false);
        try {
            ParseCounter counter = new ParseCounter();
            Value value = readValue(reader, 0, counter);
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new PhiProfileException(PhiProfileError.INVALID_JSON);
            }
            return value;
        } catch (PhiProfileException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new PhiProfileException(PhiProfileError.INVALID_JSON);
        } catch (RuntimeException exception) {
            throw new PhiProfileException(PhiProfileError.INVALID_JSON);
        } finally {
            try {
                reader.close();
            } catch (IOException ignored) {
                // StringReader close is a no-op; nothing sensitive is retained here.
            }
        }
    }

    private static Value readValue(JsonReader reader, int depth, ParseCounter counter)
            throws IOException, PhiProfileException {
        if (depth > MAX_JSON_DEPTH) {
            throw new PhiProfileException(PhiProfileError.JSON_TOO_DEEP);
        }
        if (++counter.nodes > MAX_JSON_NODES) {
            throw new PhiProfileException(PhiProfileError.JSON_TOO_COMPLEX);
        }

        JsonToken token = reader.peek();
        if (token == JsonToken.BEGIN_OBJECT) {
            reader.beginObject();
            Set<String> names = new HashSet<String>();
            Map<String, Value> object = new LinkedHashMap<String, Value>();
            int members = 0;
            while (reader.hasNext()) {
                if (++members > MAX_COLLECTION_MEMBERS) {
                    throw new PhiProfileException(PhiProfileError.JSON_TOO_COMPLEX);
                }
                String name = reader.nextName();
                if (name.length() > MAX_STRING_LENGTH) {
                    throw new PhiProfileException(PhiProfileError.STRING_TOO_LONG);
                }
                if (!names.add(name)) {
                    throw new PhiProfileException(PhiProfileError.DUPLICATE_KEY);
                }
                object.put(name, readValue(reader, depth + 1, counter));
            }
            reader.endObject();
            return Values.object(object);
        }
        if (token == JsonToken.BEGIN_ARRAY) {
            reader.beginArray();
            List<Value> array = new ArrayList<Value>();
            int members = 0;
            while (reader.hasNext()) {
                if (++members > MAX_COLLECTION_MEMBERS) {
                    throw new PhiProfileException(PhiProfileError.JSON_TOO_COMPLEX);
                }
                array.add(readValue(reader, depth + 1, counter));
            }
            reader.endArray();
            return Values.array(array);
        }
        if (token == JsonToken.STRING) {
            String text = reader.nextString();
            if (text.length() > MAX_STRING_LENGTH) {
                throw new PhiProfileException(PhiProfileError.STRING_TOO_LONG);
            }
            return Values.string(text);
        }
        if (token == JsonToken.NUMBER) {
            double number = reader.nextDouble();
            if (Double.isNaN(number) || Double.isInfinite(number)) {
                throw new PhiProfileException(PhiProfileError.INVALID_JSON);
            }
            return Values.number(number);
        }
        if (token == JsonToken.BOOLEAN) {
            return Values.bool(reader.nextBoolean());
        }
        if (token == JsonToken.NULL) {
            reader.nextNull();
            return Values.nullValue();
        }
        throw new PhiProfileException(PhiProfileError.INVALID_JSON);
    }

    private static String decodeUtf8(byte[] bytes) throws PhiProfileException {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException exception) {
            throw new PhiProfileException(PhiProfileError.INVALID_UTF8);
        }
    }

    private static Map<String, Value> requireObject(Value value, PhiProfileError error)
            throws PhiProfileException {
        if (value == null || value.kind != Kind.OBJECT) {
            throw new PhiProfileException(error);
        }
        return value.object;
    }

    private static String requireString(Map<String, Value> object, String key,
                                        PhiProfileError error) throws PhiProfileException {
        Value value = object.get(key);
        if (value == null || value.kind != Kind.STRING) {
            throw new PhiProfileException(error);
        }
        return value.text;
    }

    private static boolean requireBoolean(Map<String, Value> object, String key,
                                          PhiProfileError error) throws PhiProfileException {
        Value value = object.get(key);
        if (value == null || value.kind != Kind.BOOLEAN) {
            throw new PhiProfileException(error);
        }
        return value.bool;
    }

    private static float requireFloat(Map<String, Value> object, String key,
                                      PhiProfileError error) throws PhiProfileException {
        Value value = object.get(key);
        if (value == null || value.kind != Kind.NUMBER
                || Double.isNaN(value.number) || Double.isInfinite(value.number)) {
            throw new PhiProfileException(error);
        }
        float result = (float) value.number;
        if (Float.isNaN(result) || Float.isInfinite(result)) {
            throw new PhiProfileException(error);
        }
        return result;
    }

    private static int requireInteger(Map<String, Value> object, String key,
                                      PhiProfileError error) throws PhiProfileException {
        Value value = object.get(key);
        if (value == null || value.kind != Kind.NUMBER
                || value.number != Math.rint(value.number)
                || value.number < Integer.MIN_VALUE || value.number > Integer.MAX_VALUE) {
            throw new PhiProfileException(error);
        }
        return (int) value.number;
    }

    private static void requireAllowedKeys(Map<String, Value> object, Set<String> allowed,
                                           PhiProfileError error) throws PhiProfileException {
        for (String key : object.keySet()) {
            if (!allowed.contains(key)) {
                throw new PhiProfileException(error);
            }
        }
    }

    private static String canonicalJson(Value value) {
        StringBuilder builder = new StringBuilder(1024);
        appendCanonical(builder, value);
        return builder.toString();
    }

    private static void appendCanonical(StringBuilder builder, Value value) {
        if (value.kind == Kind.OBJECT) {
            builder.append('{');
            TreeMap<String, Value> sorted = new TreeMap<String, Value>(value.object);
            boolean first = true;
            for (Map.Entry<String, Value> entry : sorted.entrySet()) {
                if (!first) {
                    builder.append(',');
                }
                first = false;
                appendQuoted(builder, entry.getKey());
                builder.append(':');
                appendCanonical(builder, entry.getValue());
            }
            builder.append('}');
            return;
        }
        if (value.kind == Kind.ARRAY) {
            builder.append('[');
            for (int index = 0; index < value.array.size(); index++) {
                if (index > 0) {
                    builder.append(',');
                }
                appendCanonical(builder, value.array.get(index));
            }
            builder.append(']');
            return;
        }
        if (value.kind == Kind.STRING) {
            appendQuoted(builder, value.text);
            return;
        }
        if (value.kind == Kind.NUMBER) {
            builder.append(canonicalNumber(value.number));
            return;
        }
        if (value.kind == Kind.BOOLEAN) {
            builder.append(value.bool);
            return;
        }
        builder.append("null");
    }

    private static String prettyJson(Value value) {
        StringBuilder builder = new StringBuilder(2048);
        appendPretty(builder, value, 0);
        return builder.toString();
    }

    private static void appendPretty(StringBuilder builder, Value value, int indent) {
        if (value.kind == Kind.OBJECT) {
            builder.append('{');
            if (!value.object.isEmpty()) {
                builder.append('\n');
                int index = 0;
                for (Map.Entry<String, Value> entry : value.object.entrySet()) {
                    indent(builder, indent + 1);
                    appendQuoted(builder, entry.getKey());
                    builder.append(": ");
                    appendPretty(builder, entry.getValue(), indent + 1);
                    if (++index < value.object.size()) {
                        builder.append(',');
                    }
                    builder.append('\n');
                }
                indent(builder, indent);
            }
            builder.append('}');
            return;
        }
        if (value.kind == Kind.ARRAY) {
            builder.append('[');
            if (!value.array.isEmpty()) {
                builder.append('\n');
                for (int index = 0; index < value.array.size(); index++) {
                    indent(builder, indent + 1);
                    appendPretty(builder, value.array.get(index), indent + 1);
                    if (index + 1 < value.array.size()) {
                        builder.append(',');
                    }
                    builder.append('\n');
                }
                indent(builder, indent);
            }
            builder.append(']');
            return;
        }
        appendCanonical(builder, value);
    }

    private static void indent(StringBuilder builder, int level) {
        for (int index = 0; index < level; index++) {
            builder.append("  ");
        }
    }

    private static void appendQuoted(StringBuilder builder, String text) {
        builder.append('"');
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            switch (character) {
                case '"':
                    builder.append("\\\"");
                    break;
                case '\\':
                    builder.append("\\\\");
                    break;
                case '\b':
                    builder.append("\\b");
                    break;
                case '\f':
                    builder.append("\\f");
                    break;
                case '\n':
                    builder.append("\\n");
                    break;
                case '\r':
                    builder.append("\\r");
                    break;
                case '\t':
                    builder.append("\\t");
                    break;
                default:
                    if (character < 0x20 || character == 0x2028 || character == 0x2029) {
                        builder.append(String.format("\\u%04x", Integer.valueOf(character)));
                    } else {
                        builder.append(character);
                    }
                    break;
            }
        }
        builder.append('"');
    }

    private static String canonicalNumber(double value) {
        if (value == 0.0D) {
            return "0";
        }
        if (value == Math.rint(value) && Math.abs(value) <= 9007199254740992D) {
            return Long.toString((long) value);
        }
        return Double.toString(value);
    }

    private static String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte value : bytes) {
                hex.append(Character.forDigit((value >>> 4) & 0xF, 16));
                hex.append(Character.forDigit(value & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static boolean isIdentifier(String value) {
        if (value == null || value.isEmpty() || value.length() > 64) {
            return false;
        }
        if (!Character.isLowerCase(value.charAt(0))) {
            return false;
        }
        for (int index = 1; index < value.length(); index++) {
            char character = value.charAt(index);
            if (!(character >= 'a' && character <= 'z')
                    && !(character >= 'A' && character <= 'Z')
                    && !(character >= '0' && character <= '9')
                    && character != '_' && character != '-') {
                return false;
            }
        }
        return true;
    }

    private static String sanitizeNoteId(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder(Math.min(value.length(), 64));
        for (int index = 0; index < value.length() && builder.length() < 64; index++) {
            char character = value.charAt(index);
            if (character >= 0x20 && character != 0x7F) {
                builder.append(character);
            }
        }
        return builder.toString();
    }

    private static Set<String> immutableSet(String... values) {
        return Collections.unmodifiableSet(
                new HashSet<String>(Arrays.asList(values)));
    }

    private enum Kind {
        OBJECT,
        ARRAY,
        STRING,
        NUMBER,
        BOOLEAN,
        NULL
    }

    /**
     * Minimal bounded JSON tree used only while parsing one document.
     */
    private static final class Value {

        private final Kind kind;
        private final Map<String, Value> object;
        private final List<Value> array;
        private final String text;
        private final double number;
        private final boolean bool;

        private Value(Kind kind, Map<String, Value> object, List<Value> array,
                      String text, double number, boolean bool) {
            this.kind = kind;
            this.object = object;
            this.array = array;
            this.text = text;
            this.number = number;
            this.bool = bool;
        }

        private Value put(String key, Value value) {
            if (this.kind != Kind.OBJECT || this.object == null) {
                throw new IllegalStateException("JSON value is not an object.");
            }
            this.object.put(key, value);
            return this;
        }

        private Value get(String key) {
            return this.kind == Kind.OBJECT && this.object != null
                    ? this.object.get(key) : null;
        }
    }

    private static final class Values {

        private Values() {
        }

        private static Value object() {
            return new Value(Kind.OBJECT, new LinkedHashMap<String, Value>(), null,
                    null, 0.0D, false);
        }

        private static Value object(Map<String, Value> values) {
            return new Value(Kind.OBJECT, values, null, null, 0.0D, false);
        }

        private static Value array(List<Value> values) {
            return new Value(Kind.ARRAY, null, values, null, 0.0D, false);
        }

        private static Value string(String value) {
            return new Value(Kind.STRING, null, null, value, 0.0D, false);
        }

        private static Value number(double value) {
            return new Value(Kind.NUMBER, null, null, null, value, false);
        }

        private static Value floatNumber(float value) {
            return number(Double.parseDouble(Float.toString(value)));
        }

        private static Value bool(boolean value) {
            return new Value(Kind.BOOLEAN, null, null, null, 0.0D, value);
        }

        private static Value nullValue() {
            return new Value(Kind.NULL, null, null, null, 0.0D, false);
        }
    }

    private static final class ParseCounter {

        private int nodes;
    }
}
