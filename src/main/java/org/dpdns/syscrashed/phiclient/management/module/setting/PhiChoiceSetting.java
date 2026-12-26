package org.dpdns.syscrashed.phiclient.management.module.setting;

import java.util.Locale;

/**
 * Enum-backed finite choice setting (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.setting}).
 *
 * <p>Option identifiers are the lower-case enum constant names, giving configuration files and
 * Profiles stable, human-readable values without exposing enum ordinals.</p>
 *
 * @param <E> the enum value type.
 */
public final class PhiChoiceSetting<E extends Enum<E>> extends PhiSetting<E> {

    private final E[] options;

    /**
     * Creates a choice setting.
     *
     * @param key          the stable setting key.
     * @param valueType    the enum class that declares the allowed options.
     * @param defaultValue the default option.
     */
    public PhiChoiceSetting(String key, Class<E> valueType, E defaultValue) {
        super(key, requireDefault(valueType, defaultValue));
        this.options = valueType.getEnumConstants().clone();
    }

    /**
     * @return the allowed options in declaration order.
     */
    public E[] getOptions() {
        return this.options.clone();
    }

    /**
     * @param option one of the declared options.
     * @return the stable lower-case configuration identifier.
     */
    public String getOptionId(E option) {
        if (option == null) {
            throw new IllegalArgumentException("Choice option must not be null.");
        }
        return encodeValue(option);
    }

    /**
     * Returns the option preceding the current value with wraparound.
     *
     * @return the previous option.
     */
    public E previous() {
        int index = indexOf(getValue());
        return this.options[(index - 1 + this.options.length) % this.options.length];
    }

    /**
     * Returns the option following the current value with wraparound.
     *
     * @return the next option.
     */
    public E next() {
        int index = indexOf(getValue());
        return this.options[(index + 1) % this.options.length];
    }

    @Override
    protected E decodeValue(String encodedValue) {
        if (encodedValue == null) {
            return null;
        }
        String normalized = encodedValue.trim();
        for (E option : this.options) {
            if (encodeValue(option).equalsIgnoreCase(normalized)) {
                return option;
            }
        }
        return null;
    }

    @Override
    protected String encodeValue(E value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    @Override
    protected boolean isValidValue(E candidate) {
        return indexOf(candidate) >= 0;
    }

    private int indexOf(E candidate) {
        if (candidate == null) {
            return -1;
        }
        for (int index = 0; index < this.options.length; index++) {
            if (this.options[index] == candidate) {
                return index;
            }
        }
        return -1;
    }

    private static <E extends Enum<E>> E requireDefault(Class<E> valueType, E defaultValue) {
        if (valueType == null || !valueType.isEnum()) {
            throw new IllegalArgumentException("Choice setting type must be an enum.");
        }
        E[] constants = valueType.getEnumConstants();
        if (constants == null || constants.length == 0) {
            throw new IllegalArgumentException("Choice setting enum must declare options.");
        }
        if (defaultValue == null) {
            throw new IllegalArgumentException("Choice setting default must not be null.");
        }
        for (E option : constants) {
            if (option == defaultValue) {
                return defaultValue;
            }
        }
        throw new IllegalArgumentException("Choice setting default is not declared by its enum.");
    }
}
