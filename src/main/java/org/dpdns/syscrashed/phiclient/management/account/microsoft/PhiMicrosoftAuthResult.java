package org.dpdns.syscrashed.phiclient.management.account.microsoft;

/**
 * Immutable completion result delivered on the client thread (package
 * {@code org.dpdns.syscrashed.phiclient.management.account.microsoft}).
 */
public final class PhiMicrosoftAuthResult {

    /** Authentication operation that produced the result. */
    public enum Operation {
        INTERACTIVE_LOGIN,
        RESTORE
    }

    private final Operation operation;
    private final long attemptId;
    private final String targetAccountId;
    private final PhiMicrosoftIdentity identity;
    private final PhiMicrosoftAuthError error;
    private final long xerrCode;

    private PhiMicrosoftAuthResult(Operation operation, long attemptId,
                                   String targetAccountId, PhiMicrosoftIdentity identity,
                                   PhiMicrosoftAuthError error, long xerrCode) {
        this.operation = operation;
        this.attemptId = attemptId;
        this.targetAccountId = targetAccountId;
        this.identity = identity;
        this.error = error;
        this.xerrCode = xerrCode;
    }

    /**
     * @param operation       operation.
     * @param attemptId       attempt id.
     * @param targetAccountId target account id, or {@code null}.
     * @param identity        verified identity.
     * @return successful result.
     */
    public static PhiMicrosoftAuthResult success(Operation operation, long attemptId,
                                                  String targetAccountId,
                                                  PhiMicrosoftIdentity identity) {
        return new PhiMicrosoftAuthResult(operation, attemptId, targetAccountId, identity,
                null, 0L);
    }

    /**
     * @param operation       operation.
     * @param attemptId       attempt id.
     * @param targetAccountId target account id, or {@code null}.
     * @param error           stable failure.
     * @param xerrCode        Xbox error code, or zero.
     * @return failure result.
     */
    public static PhiMicrosoftAuthResult failure(Operation operation, long attemptId,
                                                  String targetAccountId,
                                                  PhiMicrosoftAuthError error, long xerrCode) {
        return new PhiMicrosoftAuthResult(operation, attemptId, targetAccountId, null,
                error, xerrCode);
    }

    /** @return operation. */
    public Operation getOperation() {
        return this.operation;
    }

    /** @return attempt id. */
    public long getAttemptId() {
        return this.attemptId;
    }

    /** @return target account id, or {@code null}. */
    public String getTargetAccountId() {
        return this.targetAccountId;
    }

    /** @return verified identity, or {@code null}. */
    public PhiMicrosoftIdentity getIdentity() {
        return this.identity;
    }

    /** @return stable failure, or {@code null}. */
    public PhiMicrosoftAuthError getError() {
        return this.error;
    }

    /** @return Xbox error code, or zero. */
    public long getXerrCode() {
        return this.xerrCode;
    }

    /** @return true when authentication succeeded. */
    public boolean isSuccess() {
        return this.error == null && this.identity != null;
    }
}
