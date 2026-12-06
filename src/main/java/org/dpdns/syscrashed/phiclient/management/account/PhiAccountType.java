package org.dpdns.syscrashed.phiclient.management.account;

/**
 * The type of an account of the title screen (package
 * {@code org.dpdns.syscrashed.phiclient.management.account}).
 *
 * <p>Stage 3 of the title screen only supports offline accounts; {@link #MICROSOFT} is reserved for
 * the premium login of a later stage and can never be created through the current UI.</p>
 */
public enum PhiAccountType {

    /** A legacy offline account: name only, no token, no Mojang session server validation. */
    OFFLINE("offline"),

    /** A Microsoft (premium) account; reserved, not creatable yet. */
    MICROSOFT("microsoft");

    private final String key;

    PhiAccountType(String key) {
        this.key = key;
    }

    /**
     * @return the key persisted for this type.
     */
    public String key() {
        return this.key;
    }

    /**
     * Resolves a persisted key back to a type; unknown or missing keys fall back to
     * {@link #OFFLINE} so a hand-edited or older config never fails to load.
     *
     * @param key the persisted key.
     * @return the matching type.
     */
    public static PhiAccountType fromKey(String key) {
        if (key == null) {
            return OFFLINE;
        }

        for (PhiAccountType type : values()) {
            if (type.key.equals(key)) {
                return type;
            }
        }

        return OFFLINE;
    }
}
