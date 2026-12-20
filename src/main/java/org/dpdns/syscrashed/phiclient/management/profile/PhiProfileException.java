package org.dpdns.syscrashed.phiclient.management.profile;

/**
 * Checked Profile validation or operation failure (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile}).
 *
 * <p>The exception carries only a stable {@link PhiProfileError}; response bodies, raw names and
 * other external text never become exception messages.</p>
 */
public final class PhiProfileException extends Exception {

    private final PhiProfileError error;

    /**
     * @param error the stable failure.
     */
    public PhiProfileException(PhiProfileError error) {
        super(error != null ? error.getKey() : PhiProfileError.INVALID_FORMAT.getKey());
        this.error = error != null ? error : PhiProfileError.INVALID_FORMAT;
    }

    /**
     * @return the stable failure.
     */
    public PhiProfileError getError() {
        return this.error;
    }
}
