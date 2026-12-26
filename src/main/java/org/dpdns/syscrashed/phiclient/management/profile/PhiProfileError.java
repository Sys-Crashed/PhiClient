package org.dpdns.syscrashed.phiclient.management.profile;

/**
 * Stable Profile failures and their translation keys (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile}).
 *
 * <p>The management layer never stores translated UI text. Each failure maps to one key that the
 * Profile page resolves in the final active language when the operation completes.</p>
 */
public enum PhiProfileError {

    /** The selected file is not valid UTF-8. */
    INVALID_UTF8("profile.error.invalid_utf8"),

    /** The selected file exceeds the Profile size limit. */
    FILE_TOO_LARGE("profile.error.file_too_large"),

    /** The JSON document is nested deeper than the supported limit. */
    JSON_TOO_DEEP("profile.error.json_too_deep"),

    /** The JSON document contains too many nodes or members. */
    JSON_TOO_COMPLEX("profile.error.json_too_complex"),

    /** A JSON string exceeds the supported length. */
    STRING_TOO_LONG("profile.error.string_too_long"),

    /** An object repeats a key. */
    DUPLICATE_KEY("profile.error.duplicate_key"),

    /** The file is not strict JSON. */
    INVALID_JSON("profile.error.invalid_json"),

    /** The top-level Profile structure is invalid or contains an undeclared field. */
    INVALID_FORMAT("profile.error.invalid_format"),

    /** The file is not a PhiClient Profile. */
    UNSUPPORTED_FORMAT("profile.error.unsupported_format"),

    /** The file uses a newer Profile schema. */
    UNSUPPORTED_SCHEMA("profile.error.unsupported_schema"),

    /** The current client is older than the Profile minimum client version. */
    CLIENT_TOO_OLD("profile.error.client_too_old"),

    /** A semantic version value is malformed. */
    INVALID_VERSION("profile.error.invalid_version"),

    /** A profile id is not a canonical UUID. */
    INVALID_PROFILE_ID("profile.error.invalid_profile_id"),

    /** A Profile display name is empty, too long or contains control characters. */
    INVALID_NAME("profile.error.invalid_name"),

    /** A Profile description is too long or contains control characters. */
    INVALID_DESCRIPTION("profile.error.invalid_description"),

    /** A timestamp is not a canonical UTC instant. */
    INVALID_TIMESTAMP("profile.error.invalid_timestamp"),

    /** The checksum is malformed or does not match the payload. */
    INVALID_CHECKSUM("profile.error.invalid_checksum"),

    /** The settings section is missing required fields or has an invalid value. */
    INVALID_SETTINGS("profile.error.invalid_settings"),

    /** A known module or HUD value is invalid. */
    INVALID_MODULE("profile.error.invalid_module"),

    /** The cosmetics section is missing required fields or has an invalid value. */
    INVALID_COSMETICS("profile.error.invalid_cosmetics"),

    /** A Profile name is already used by another entry in the library. */
    DUPLICATE_NAME("profile.error.duplicate_name"),

    /** The requested Profile does not exist. */
    NOT_FOUND("profile.error.not_found"),

    /** Another import or scan operation is already running. */
    OPERATION_BUSY("profile.error.operation_busy"),

    /** The target file could not be written. */
    WRITE_FAILED("profile.error.write_failed"),

    /** The target file could not be deleted. */
    DELETE_FAILED("profile.error.delete_failed"),

    /** The platform file dialog is unavailable. */
    DIALOG_UNAVAILABLE("profile.error.dialog_unavailable"),

    /** Applying or saving failed and restoring the before state also failed. */
    ROLLBACK_FAILED("profile.error.rollback_failed"),

    /** A UI-only confirmation or input action was cancelled. */
    CANCELLED("profile.error.cancelled");

    private final String key;

    PhiProfileError(String key) {
        this.key = key;
    }

    /**
     * @return the stable translation key for the failure.
     */
    public String getKey() {
        return this.key;
    }
}
