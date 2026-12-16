package org.dpdns.syscrashed.phiclient.management.module.setting;

/**
 * Boolean module setting used by the v0.2.1 built-in modules (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.setting}).
 */
public final class PhiBooleanSetting extends PhiSetting<Boolean> {

    /**
     * Creates a Boolean setting.
     *
     * @param key          the stable setting key.
     * @param defaultValue the default Boolean value.
     */
    public PhiBooleanSetting(String key, boolean defaultValue) {
        super(key, Boolean.valueOf(defaultValue));
    }

    @Override
    protected Boolean decodeValue(String encodedValue) {
        if (encodedValue == null) {
            return null;
        }
        String normalized = encodedValue.trim();
        if ("true".equalsIgnoreCase(normalized)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(normalized)) {
            return Boolean.FALSE;
        }
        return null;
    }

    @Override
    protected String encodeValue(Boolean value) {
        return Boolean.toString(value.booleanValue());
    }

    @Override
    protected boolean isValidValue(Boolean candidate) {
        return candidate != null;
    }
}
