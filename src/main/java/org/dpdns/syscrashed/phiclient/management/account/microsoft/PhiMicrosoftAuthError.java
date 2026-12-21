package org.dpdns.syscrashed.phiclient.management.account.microsoft;

/**
 * Stable Microsoft authentication failures (package
 * {@code org.dpdns.syscrashed.phiclient.management.account.microsoft}).
 */
public enum PhiMicrosoftAuthError {

    NOT_CONFIGURED("microsoft.error.not_configured", false, false),
    NETWORK("microsoft.error.network", true, false),
    TIMEOUT("microsoft.error.timeout", true, false),
    TLS("microsoft.error.tls", false, false),
    HTTP("microsoft.error.http", true, false),
    INVALID_RESPONSE("microsoft.error.invalid_response", false, false),
    CANCELLED("microsoft.error.cancelled", false, false),
    DECLINED("microsoft.error.declined", false, false),
    EXPIRED("microsoft.error.expired", false, false),
    CLIENT_REJECTED("microsoft.error.client_rejected", false, false),
    INVALID_SCOPE("microsoft.error.invalid_scope", false, false),
    REFRESH_REVOKED("microsoft.error.refresh_revoked", false, true),
    XSTS_BANNED("microsoft.error.xsts_banned", false, false),
    XSTS_PARENTAL("microsoft.error.xsts_parental", false, false),
    XSTS_NO_XBOX("microsoft.error.xsts_no_xbox", false, false),
    XSTS_REGION("microsoft.error.xsts_region", false, false),
    XSTS_ADULT_VERIFICATION("microsoft.error.xsts_adult_verification", false, false),
    XSTS_CHILD_FAMILY("microsoft.error.xsts_child_family", false, false),
    XSTS_UNKNOWN("microsoft.error.xsts_unknown", false, false),
    MINECRAFT_APP_NOT_APPROVED("microsoft.error.minecraft_app_not_approved", false, false),
    MINECRAFT_AUTH_FAILED("microsoft.error.minecraft_auth_failed", true, false),
    NO_ENTITLEMENT("microsoft.error.no_entitlement", false, false),
    PROFILE_NOT_FOUND("microsoft.error.profile_not_found", false, false),
    ACCOUNT_MISMATCH("microsoft.error.account_mismatch", false, true),
    ACCOUNT_WRITE_FAILED("microsoft.error.account_write_failed", false, false);

    private final String key;
    private final boolean retryable;
    private final boolean revokeCredential;

    PhiMicrosoftAuthError(String key, boolean retryable, boolean revokeCredential) {
        this.key = key;
        this.retryable = retryable;
        this.revokeCredential = revokeCredential;
    }

    /** @return translation key. */
    public String getKey() {
        return this.key;
    }

    /** @return true when a later user retry may succeed without reauthentication. */
    public boolean isRetryable() {
        return this.retryable;
    }

    /** @return true when the stored refresh token should be removed. */
    public boolean shouldRevokeCredential() {
        return this.revokeCredential;
    }
}
