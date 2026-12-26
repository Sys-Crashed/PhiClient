package org.dpdns.syscrashed.phiclient.management.profile;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable manifest of one {@code .phiprofile} document (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile}).
 *
 * <p>The manifest contains only public Profile metadata. It validates names, descriptions,
 * canonical UUIDs, UTC timestamps, semantic versions and the checksum format; it never contains an
 * account, token, media path or raw configuration file name.</p>
 */
public final class PhiProfileManifest {

    /** Format identifier written into every v1 Profile. */
    public static final String FORMAT_ID = "phiclient-profile";

    /** Current Profile schema version. */
    public static final int SCHEMA_VERSION = 1;

    /** Maximum display-name length in UTF-16 code units. */
    public static final int MAX_NAME_LENGTH = 48;

    /** Maximum description length in UTF-16 code units. */
    public static final int MAX_DESCRIPTION_LENGTH = 200;

    private final String minimumClientVersion;
    private final String profileId;
    private final String name;
    private final String description;
    private final String exportedAtUtc;
    private final String exportedByClientVersion;
    private final String checksum;

    /**
     * Creates a manifest.
     *
     * @param minimumClientVersion minimum client version that may apply the Profile.
     * @param profileId            canonical lowercase UUID.
     * @param name                 validated display name.
     * @param description          validated description, empty when omitted.
     * @param exportedAtUtc        canonical UTC ISO-8601 instant.
     * @param exportedByClientVersion exporting client version.
     * @param checksum             lowercase SHA-256 hex, or empty before encoding.
     */
    public PhiProfileManifest(String minimumClientVersion, String profileId, String name,
                              String description, String exportedAtUtc,
                              String exportedByClientVersion, String checksum) {
        this.minimumClientVersion = nonNull(minimumClientVersion, "minimumClientVersion");
        this.profileId = nonNull(profileId, "profileId");
        this.name = nonNull(name, "name");
        this.description = nonNull(description, "description");
        this.exportedAtUtc = nonNull(exportedAtUtc, "exportedAtUtc");
        this.exportedByClientVersion = nonNull(exportedByClientVersion, "exportedByClientVersion");
        this.checksum = nonNull(checksum, "checksum");
    }

    /**
     * Creates a new manifest for a local Profile.
     *
     * @param name                    requested display name.
     * @param description             requested description, may be empty.
     * @param minimumClientVersion    minimum client version.
     * @param exportedByClientVersion current client version.
     * @return the manifest with a new UUID and current UTC timestamp.
     * @throws PhiProfileException when the name or description is invalid.
     */
    public static PhiProfileManifest create(String name, String description,
                                            String minimumClientVersion,
                                            String exportedByClientVersion)
            throws PhiProfileException {
        String normalizedName = normalizeName(name);
        String normalizedDescription = normalizeDescription(description);
        String timestamp = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        return new PhiProfileManifest(minimumClientVersion, UUID.randomUUID().toString(),
                normalizedName, normalizedDescription, timestamp, exportedByClientVersion, "");
    }

    /**
     * Validates and trims a Profile display name.
     *
     * @param rawName the user-entered name.
     * @return the normalized non-empty name.
     * @throws PhiProfileException when the name is invalid.
     */
    public static String normalizeName(String rawName) throws PhiProfileException {
        if (rawName == null) {
            throw new PhiProfileException(PhiProfileError.INVALID_NAME);
        }
        String trimmed = rawName.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_NAME_LENGTH
                || containsControl(trimmed)) {
            throw new PhiProfileException(PhiProfileError.INVALID_NAME);
        }
        return trimmed;
    }

    /**
     * Validates a display name already stored in a Profile file. Stored names must already be in
     * their normalized form so the checksum remains deterministic.
     *
     * @param storedName the stored name.
     * @return the validated name.
     * @throws PhiProfileException when the name is invalid.
     */
    public static String validateStoredName(String storedName) throws PhiProfileException {
        if (storedName == null || !storedName.equals(storedName.trim())) {
            throw new PhiProfileException(PhiProfileError.INVALID_NAME);
        }
        normalizeName(storedName);
        return storedName;
    }

    /**
     * Validates and trims a Profile description.
     *
     * @param rawDescription the user-entered description, may be {@code null}.
     * @return the normalized description.
     * @throws PhiProfileException when the description is invalid.
     */
    public static String normalizeDescription(String rawDescription) throws PhiProfileException {
        if (rawDescription == null) {
            return "";
        }
        String trimmed = rawDescription.trim();
        if (trimmed.length() > MAX_DESCRIPTION_LENGTH || containsControl(trimmed)) {
            throw new PhiProfileException(PhiProfileError.INVALID_DESCRIPTION);
        }
        return trimmed;
    }

    /**
     * Validates a description already stored in a Profile file.
     *
     * @param storedDescription the stored description.
     * @return the validated description.
     * @throws PhiProfileException when the description is invalid.
     */
    public static String validateStoredDescription(String storedDescription)
            throws PhiProfileException {
        if (storedDescription == null || !storedDescription.equals(storedDescription.trim())) {
            throw new PhiProfileException(PhiProfileError.INVALID_DESCRIPTION);
        }
        normalizeDescription(storedDescription);
        return storedDescription;
    }

    /**
     * Validates a canonical lowercase UUID.
     *
     * @param rawId the requested profile id.
     * @return the canonical UUID string.
     * @throws PhiProfileException when the id is not canonical.
     */
    public static String canonicalProfileId(String rawId) throws PhiProfileException {
        if (rawId == null) {
            throw new PhiProfileException(PhiProfileError.INVALID_PROFILE_ID);
        }
        try {
            UUID uuid = UUID.fromString(rawId);
            String canonical = uuid.toString();
            if (!canonical.equals(rawId)) {
                throw new PhiProfileException(PhiProfileError.INVALID_PROFILE_ID);
            }
            return canonical;
        } catch (IllegalArgumentException exception) {
            throw new PhiProfileException(PhiProfileError.INVALID_PROFILE_ID);
        }
    }

    /**
     * Validates a {@code major.minor.patch} version.
     *
     * @param version the version text.
     * @return the three numeric components.
     * @throws PhiProfileException when the text is malformed.
     */
    public static int[] parseVersion(String version) throws PhiProfileException {
        if (version == null || !version.matches("[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}")) {
            throw new PhiProfileException(PhiProfileError.INVALID_VERSION);
        }
        String[] parts = version.split("\\.");
        try {
            return new int[] {
                    Integer.parseInt(parts[0]),
                    Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2])
            };
        } catch (NumberFormatException exception) {
            throw new PhiProfileException(PhiProfileError.INVALID_VERSION);
        }
    }

    /**
     * Compares two validated semantic versions.
     *
     * @param left  the left version.
     * @param right the right version.
     * @return a negative value, zero or a positive value.
     * @throws PhiProfileException when either version is malformed.
     */
    public static int compareVersions(String left, String right) throws PhiProfileException {
        int[] a = parseVersion(left);
        int[] b = parseVersion(right);
        for (int index = 0; index < 3; index++) {
            if (a[index] != b[index]) {
                return a[index] < b[index] ? -1 : 1;
            }
        }
        return 0;
    }

    /**
     * Checks whether a canonical UTC instant text is valid.
     *
     * @param rawInstant the stored instant.
     * @return the validated instant.
     * @throws PhiProfileException when the text is not canonical.
     */
    public static String validateInstant(String rawInstant) throws PhiProfileException {
        if (rawInstant == null || rawInstant.length() > 32) {
            throw new PhiProfileException(PhiProfileError.INVALID_TIMESTAMP);
        }
        try {
            Instant parsed = Instant.parse(rawInstant);
            if (!parsed.toString().equals(rawInstant)) {
                throw new PhiProfileException(PhiProfileError.INVALID_TIMESTAMP);
            }
            return rawInstant;
        } catch (RuntimeException exception) {
            throw new PhiProfileException(PhiProfileError.INVALID_TIMESTAMP);
        }
    }

    /**
     * Validates a lowercase SHA-256 checksum string.
     *
     * @param value the checksum text.
     * @return true when it is exactly 64 lowercase hexadecimal characters.
     */
    public static boolean isChecksum(String value) {
        return value != null && value.matches("[0-9a-f]{64}");
    }

    /**
     * @return minimum compatible client version.
     */
    public String getMinimumClientVersion() {
        return this.minimumClientVersion;
    }

    /** @return canonical Profile UUID. */
    public String getProfileId() {
        return this.profileId;
    }

    /** @return validated display name. */
    public String getName() {
        return this.name;
    }

    /** @return validated description, possibly empty. */
    public String getDescription() {
        return this.description;
    }

    /** @return canonical UTC export timestamp. */
    public String getExportedAtUtc() {
        return this.exportedAtUtc;
    }

    /** @return client version that exported the Profile. */
    public String getExportedByClientVersion() {
        return this.exportedByClientVersion;
    }

    /** @return lowercase SHA-256 checksum, or empty before encoding. */
    public String getChecksum() {
        return this.checksum;
    }

    /**
     * @param name the new display name.
     * @param description the new description.
     * @return a copy with new public text and the same identity and export metadata.
     * @throws PhiProfileException when the text is invalid.
     */
    public PhiProfileManifest withNameAndDescription(String name, String description)
            throws PhiProfileException {
        return new PhiProfileManifest(this.minimumClientVersion, this.profileId,
                normalizeName(name), normalizeDescription(description), this.exportedAtUtc,
                this.exportedByClientVersion, this.checksum);
    }

    /**
     * @param value the computed checksum.
     * @return a copy carrying the checksum.
     */
    public PhiProfileManifest withChecksum(String value) {
        return new PhiProfileManifest(this.minimumClientVersion, this.profileId, this.name,
                this.description, this.exportedAtUtc, this.exportedByClientVersion, value);
    }

    /**
     * @param version replacement minimum compatible client version.
     * @return a copy with the new minimum version and the same identity and metadata.
     * @throws PhiProfileException when the version is not {@code major.minor.patch}.
     */
    public PhiProfileManifest withMinimumClientVersion(String version)
            throws PhiProfileException {
        parseVersion(version);
        return new PhiProfileManifest(version, this.profileId, this.name,
                this.description, this.exportedAtUtc, this.exportedByClientVersion, this.checksum);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PhiProfileManifest)) {
            return false;
        }
        PhiProfileManifest manifest = (PhiProfileManifest) other;
        return this.minimumClientVersion.equals(manifest.minimumClientVersion)
                && this.profileId.equals(manifest.profileId)
                && this.name.equals(manifest.name)
                && this.description.equals(manifest.description)
                && this.exportedAtUtc.equals(manifest.exportedAtUtc)
                && this.exportedByClientVersion.equals(manifest.exportedByClientVersion)
                && this.checksum.equals(manifest.checksum);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.minimumClientVersion, this.profileId, this.name,
                this.description, this.exportedAtUtc, this.exportedByClientVersion,
                this.checksum);
    }

    private static String nonNull(String value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " must not be null.");
        }
        return value;
    }

    private static boolean containsControl(String value) {
        for (int index = 0; index < value.length(); index++) {
            if (Character.isISOControl(value.charAt(index))) {
                return true;
            }
        }
        return false;
    }
}
