package org.dpdns.syscrashed.phiclient.management.account.microsoft;

/**
 * Immutable UI-safe authentication snapshot (package
 * {@code org.dpdns.syscrashed.phiclient.management.account.microsoft}).
 *
 * <p>The snapshot may contain the displayed user code and verification URI, but never the device
 * code, access token, refresh token, authorization header or response body.</p>
 */
public final class PhiMicrosoftAuthState {

    /** User-visible authentication stage. */
    public enum Phase {
        IDLE,
        RESTORING,
        REQUESTING_CODE,
        WAITING_FOR_USER,
        EXCHANGING_XBOX,
        EXCHANGING_XSTS,
        EXCHANGING_MINECRAFT,
        VERIFYING_ENTITLEMENT,
        LOADING_PROFILE,
        SUCCEEDED,
        FAILED,
        CANCELLED
    }

    private final long attemptId;
    private final Phase phase;
    private final String userCode;
    private final String verificationUri;
    private final PhiMicrosoftAuthError error;
    private final long xerrCode;
    private final boolean retryable;

    private PhiMicrosoftAuthState(long attemptId, Phase phase, String userCode,
                                  String verificationUri, PhiMicrosoftAuthError error,
                                  long xerrCode, boolean retryable) {
        this.attemptId = attemptId;
        this.phase = phase;
        this.userCode = userCode;
        this.verificationUri = verificationUri;
        this.error = error;
        this.xerrCode = xerrCode;
        this.retryable = retryable;
    }

    /** @return idle state. */
    public static PhiMicrosoftAuthState idle() {
        return new PhiMicrosoftAuthState(0L, Phase.IDLE, null, null, null, 0L, false);
    }

    /**
     * @param attemptId attempt id.
     * @param phase     stage.
     * @return a non-waiting state.
     */
    public static PhiMicrosoftAuthState phase(long attemptId, Phase phase) {
        return new PhiMicrosoftAuthState(attemptId, phase, null, null, null, 0L, false);
    }

    /**
     * @param attemptId      attempt id.
     * @param userCode       Microsoft user code.
     * @param verificationUri official device-login URI.
     * @return waiting state.
     */
    public static PhiMicrosoftAuthState waiting(long attemptId, String userCode,
                                                 String verificationUri) {
        return new PhiMicrosoftAuthState(attemptId, Phase.WAITING_FOR_USER, userCode,
                verificationUri, null, 0L, false);
    }

    /**
     * @param attemptId attempt id.
     * @param error     stable failure.
     * @param xerrCode  Xbox error code, or zero.
     * @param retryable whether the user may retry.
     * @return failed state.
     */
    public static PhiMicrosoftAuthState failed(long attemptId, PhiMicrosoftAuthError error,
                                                long xerrCode, boolean retryable) {
        return new PhiMicrosoftAuthState(attemptId, Phase.FAILED, null, null, error,
                xerrCode, retryable);
    }

    /** @return attempt id. */
    public long getAttemptId() {
        return this.attemptId;
    }

    /** @return current stage. */
    public Phase getPhase() {
        return this.phase;
    }

    /** @return one-time user code while waiting, otherwise {@code null}. */
    public String getUserCode() {
        return this.userCode;
    }

    /** @return allowlisted verification URI while waiting, otherwise {@code null}. */
    public String getVerificationUri() {
        return this.verificationUri;
    }

    /** @return stable failure, or {@code null}. */
    public PhiMicrosoftAuthError getError() {
        return this.error;
    }

    /** @return Xbox error code, or zero. */
    public long getXerrCode() {
        return this.xerrCode;
    }

    /** @return whether the user may retry. */
    public boolean isRetryable() {
        return this.retryable;
    }
}
