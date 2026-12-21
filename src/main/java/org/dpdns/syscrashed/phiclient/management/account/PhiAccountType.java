package org.dpdns.syscrashed.phiclient.management.account;

/**
 * The type of an account of the title screen (package
 * {@code org.dpdns.syscrashed.phiclient.management.account}).
 *
 * <p>Offline accounts use the legacy {@code "0"} session token, while {@link #MICROSOFT} accounts
 * are backed by a separately verified Microsoft/Minecraft session and a platform credential.</p>
 */
public enum PhiAccountType {

    /** A legacy offline account: name only, no token, no Mojang session server validation. */
    OFFLINE("offline"),

    /** A Microsoft (premium) account backed by verified credentials. */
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
