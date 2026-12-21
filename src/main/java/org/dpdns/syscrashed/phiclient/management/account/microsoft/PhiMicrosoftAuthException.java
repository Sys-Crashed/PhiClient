package org.dpdns.syscrashed.phiclient.management.account.microsoft;

/**
 * Internal checked authentication failure carrying only a stable error and optional Xbox error code
 * (package {@code org.dpdns.syscrashed.phiclient.management.account.microsoft}).
 */
public final class PhiMicrosoftAuthException extends Exception {

    private final PhiMicrosoftAuthError error;
    private final long xerrCode;

    /**
     * @param error stable failure.
     */
    public PhiMicrosoftAuthException(PhiMicrosoftAuthError error) {
        this(error, 0L);
    }

    /**
     * @param error    stable failure.
     * @param xerrCode Xbox XErr code, or zero.
     */
    public PhiMicrosoftAuthException(PhiMicrosoftAuthError error, long xerrCode) {
        super(error != null ? error.name() : PhiMicrosoftAuthError.INVALID_RESPONSE.name());
        this.error = error != null ? error : PhiMicrosoftAuthError.INVALID_RESPONSE;
        this.xerrCode = xerrCode;
    }

    /** @return stable failure. */
    public PhiMicrosoftAuthError getError() {
        return this.error;
    }

    /** @return Xbox XErr code, or zero. */
    public long getXerrCode() {
        return this.xerrCode;
    }
}
