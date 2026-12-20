package org.dpdns.syscrashed.phiclient.management.profile;

/**
 * Result of a non-apply Profile library action (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile}).
 */
public final class PhiProfileOperationResult {

    /** Outcome category. */
    public enum Status {
        SUCCESS,
        CANCELLED,
        FAILED
    }

    private final Status status;
    private final PhiProfileError error;
    private final PhiProfileDocument document;

    private PhiProfileOperationResult(Status status, PhiProfileError error,
                                      PhiProfileDocument document) {
        this.status = status;
        this.error = error;
        this.document = document;
    }

    /** @return a successful result. */
    public static PhiProfileOperationResult success() {
        return new PhiProfileOperationResult(Status.SUCCESS, null, null);
    }

    /**
     * @param document the created, renamed or exported document.
     * @return a successful result carrying the document.
     */
    public static PhiProfileOperationResult success(PhiProfileDocument document) {
        return new PhiProfileOperationResult(Status.SUCCESS, null, document);
    }

    /** @return a user-cancelled result. */
    public static PhiProfileOperationResult cancelled() {
        return new PhiProfileOperationResult(Status.CANCELLED,
                PhiProfileError.CANCELLED, null);
    }

    /**
     * @param error the stable failure.
     * @return a failed result.
     */
    public static PhiProfileOperationResult failure(PhiProfileError error) {
        return new PhiProfileOperationResult(Status.FAILED,
                error != null ? error : PhiProfileError.WRITE_FAILED, null);
    }

    /** @return outcome category. */
    public Status getStatus() {
        return this.status;
    }

    /** @return true when the operation succeeded. */
    public boolean isSuccess() {
        return this.status == Status.SUCCESS;
    }

    /** @return cancellation flag. */
    public boolean isCancelled() {
        return this.status == Status.CANCELLED;
    }

    /** @return stable failure, or {@code null}. */
    public PhiProfileError getError() {
        return this.error;
    }

    /** @return created/renamed/exported document, or {@code null}. */
    public PhiProfileDocument getDocument() {
        return this.document;
    }
}
