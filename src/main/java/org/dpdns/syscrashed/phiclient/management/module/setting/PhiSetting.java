package org.dpdns.syscrashed.phiclient.management.module.setting;

import java.util.regex.Pattern;

/**
 * Base class for a module-owned typed setting (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.setting}).
 *
 * <p>A setting owns its stable key, default value, current value, validation, reset behavior and
 * string codec. Mutations are routed through {@code PhiModuleManager} so callbacks and persistence
 * stay consistent; UI code reads the typed value but does not write it directly.</p>
 *
 * @param <T> the immutable setting value type.
 */
public abstract class PhiSetting<T> {

    /** Outcome of a string-decoded update or reset operation. */
    public enum UpdateResult {

        /** The encoded input could not be decoded into a valid value. */
        INVALID,

        /** The input was valid but equals the current value. */
        UNCHANGED,

        /** The current value changed. */
        CHANGED
    }

    private static final Pattern KEY_PATTERN = Pattern.compile("^[a-z][A-Za-z0-9_-]*$");

    private final String key;
    private final T defaultValue;
    private T value;

    /**
     * Creates a setting with a stable key and default value.
     *
     * @param key          the stable setting key, unique within its owning module.
     * @param defaultValue the non-null default value.
     */
    protected PhiSetting(String key, T defaultValue) {
        if (key == null || !KEY_PATTERN.matcher(key).matches()) {
            throw new IllegalArgumentException("Setting key must be a stable ASCII identifier: " + key);
        }
        if (defaultValue == null) {
            throw new IllegalArgumentException("Setting default value must not be null: " + key);
        }
        this.key = key;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    /**
     * @return the stable setting key used in configuration files.
     */
    public final String getKey() {
        return this.key;
    }

    /**
     * @return the default value.
     */
    public final T getDefaultValue() {
        return this.defaultValue;
    }

    /**
     * @return the current value.
     */
    public final T getValue() {
        return this.value;
    }

    /**
     * @return true when the current value equals the default value.
     */
    public final boolean isDefault() {
        return this.value.equals(this.defaultValue);
    }

    /**
     * Encodes the current value as a configuration string.
     *
     * @return the encoded current value.
     */
    public final String encode() {
        return encodeValue(this.value);
    }

    /**
     * Encodes the declared default value without mutating the current setting.
     *
     * @return the canonical encoded default value.
     */
    public final String getDefaultEncoded() {
        return encodeValue(this.defaultValue);
    }

    /**
     * Validates and canonicalizes an encoded candidate without mutating the setting. Profile
     * import uses this pure check before it starts a transactional apply.
     *
     * @param encodedValue the encoded candidate value.
     * @return the canonical encoded value, or {@code null} when the input is invalid.
     */
    public final String normalizeEncoded(String encodedValue) {
        T decoded = decodeValue(encodedValue);

        if (decoded == null || !isValidValue(decoded)) {
            return null;
        }

        return encodeValue(decoded);
    }

    /**
     * Decodes and applies an encoded value without triggering module callbacks or persistence.
     * Callers outside the configuration and manager layers should use
     * {@code PhiModuleManager#setSettingValue(String, String, String)}.
     *
     * @param encodedValue the encoded value.
     * @return whether the encoded value was invalid, unchanged or changed.
     */
    public final UpdateResult applyEncoded(String encodedValue) {
        T decoded = decodeValue(encodedValue);
        if (decoded == null || !isValidValue(decoded)) {
            return UpdateResult.INVALID;
        }
        if (this.value.equals(decoded)) {
            return UpdateResult.UNCHANGED;
        }
        this.value = decoded;
        return UpdateResult.CHANGED;
    }

    /**
     * Restores the default value without triggering module callbacks or persistence.
     *
     * @return {@link UpdateResult#CHANGED} when the value changed, otherwise
     *         {@link UpdateResult#UNCHANGED}.
     */
    public final UpdateResult reset() {
        if (this.value.equals(this.defaultValue)) {
            return UpdateResult.UNCHANGED;
        }
        this.value = this.defaultValue;
        return UpdateResult.CHANGED;
    }

    /**
     * Decodes a persisted string into a typed candidate value.
     *
     * @param encodedValue the persisted string.
     * @return the decoded value, or {@code null} when the input is malformed.
     */
    protected abstract T decodeValue(String encodedValue);

    /**
     * Encodes a typed value for persistence.
     *
     * @param value the non-null value.
     * @return the encoded string.
     */
    protected abstract String encodeValue(T value);

    /**
     * Validates a decoded value.
     *
     * @param candidate the decoded candidate.
     * @return true when the candidate is allowed.
     */
    protected abstract boolean isValidValue(T candidate);
}
