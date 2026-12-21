package org.dpdns.syscrashed.phiclient.platform.credentials;

import java.util.HashMap;
import java.util.Map;

/**
 * Process-local credential store used for deterministic checks and as the non-persistent fallback
 * (package {@code org.dpdns.syscrashed.phiclient.platform.credentials}).
 */
public final class PhiMemoryCredentialStore implements PhiCredentialStore {

    private final Map<String, String> values = new HashMap<String, String>();

    @Override
    public synchronized LoadResult load(String accountId) {
        if (!isValidAccountId(accountId)) {
            return LoadResult.empty(LoadStatus.ERROR);
        }
        String token = this.values.get(accountId);
        return token != null ? LoadResult.found(token) : LoadResult.empty(LoadStatus.MISSING);
    }

    @Override
    public synchronized StoreStatus store(String accountId, String refreshToken) {
        if (!isValidAccountId(accountId) || !isValidToken(refreshToken)) {
            return StoreStatus.FAILED;
        }
        this.values.put(accountId, refreshToken);
        return StoreStatus.MEMORY_ONLY;
    }

    @Override
    public synchronized boolean delete(String accountId) {
        if (!isValidAccountId(accountId)) {
            return false;
        }
        this.values.remove(accountId);
        return true;
    }

    @Override
    public boolean isPersistent() {
        return false;
    }

    private static boolean isValidAccountId(String accountId) {
        return accountId != null && !accountId.isEmpty() && accountId.length() <= 96;
    }

    private static boolean isValidToken(String token) {
        return token != null && !token.isEmpty() && token.length() <= 4096;
    }
}
