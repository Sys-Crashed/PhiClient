package org.dpdns.syscrashed.phiclient.platform.credentials;

/**
 * Platform boundary for secret Microsoft credentials (package
 * {@code org.dpdns.syscrashed.phiclient.platform.credentials}).
 *
 * <p>The store is keyed by the public account id and contains only a refresh token and minimal
 * schema metadata. Access tokens, display names, UUIDs, email addresses and authorization headers
 * are never passed to this boundary.</p>
 */
public interface PhiCredentialStore {

    /** Outcome of loading one account credential. */
    enum LoadStatus {
        FOUND,
        MISSING,
        UNAVAILABLE,
        ERROR
    }

    /** Outcome of saving one refresh token. */
    enum StoreStatus {
        PERSISTED,
        MEMORY_ONLY,
        FAILED
    }

    /** Immutable load result; only {@link LoadStatus#FOUND} carries a token. */
    final class LoadResult {

        private final LoadStatus status;
        private final String refreshToken;

        private LoadResult(LoadStatus status, String refreshToken) {
            this.status = status;
            this.refreshToken = refreshToken;
        }

        /**
         * @param refreshToken loaded token.
         * @return a found result.
         */
        public static LoadResult found(String refreshToken) {
            return new LoadResult(LoadStatus.FOUND, refreshToken);
        }

        /**
         * @param status non-found outcome.
         * @return a result without a token.
         */
        public static LoadResult empty(LoadStatus status) {
            return new LoadResult(status, null);
        }

        /** @return outcome. */
        public LoadStatus getStatus() {
            return this.status;
        }

        /** @return refresh token, or {@code null}. */
        public String getRefreshToken() {
            return this.refreshToken;
        }
    }

    /**
     * @param accountId stable public account id.
     * @return load outcome.
     */
    LoadResult load(String accountId);

    /**
     * @param accountId    stable public account id.
     * @param refreshToken Microsoft refresh token.
     * @return store outcome.
     */
    StoreStatus store(String accountId, String refreshToken);

    /**
     * @param accountId stable public account id.
     * @return true when the secret was deleted or was already absent.
     */
    boolean delete(String accountId);

    /** @return true when saved values survive process restart. */
    boolean isPersistent();
}
