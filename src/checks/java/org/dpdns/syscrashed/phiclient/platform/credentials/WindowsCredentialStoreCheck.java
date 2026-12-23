package org.dpdns.syscrashed.phiclient.platform.credentials;

import java.util.Locale;
import java.util.UUID;

/**
 * Cross-instance persistence checks for Windows Credential Manager (package
 * {@code org.dpdns.syscrashed.phiclient.platform.credentials}).
 */
public final class WindowsCredentialStoreCheck {

    private WindowsCredentialStoreCheck() {
    }

    /**
     * Verifies that a native write is visible to a fresh store instance and can be deleted.
     *
     * @return true on non-Windows platforms or when the round-trip succeeds.
     */
    public static boolean run() {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            return true;
        }

        String accountId = "phi-check-" + UUID.randomUUID().toString();
        String token = "cross-instance-credential-check";
        PhiWindowsCredentialStore writer = new PhiWindowsCredentialStore();
        if (!writer.isPersistent()) {
            return false;
        }

        try {
            if (writer.store(accountId, token) != PhiCredentialStore.StoreStatus.PERSISTED) {
                return false;
            }

            PhiWindowsCredentialStore reader = new PhiWindowsCredentialStore();
            PhiCredentialStore.LoadResult loaded = reader.load(accountId);
            if (loaded.getStatus() != PhiCredentialStore.LoadStatus.FOUND
                    || !token.equals(loaded.getRefreshToken())) {
                return false;
            }
            if (!reader.delete(accountId)) {
                return false;
            }

            PhiWindowsCredentialStore verifier = new PhiWindowsCredentialStore();
            return verifier.load(accountId).getStatus()
                    == PhiCredentialStore.LoadStatus.MISSING;
        } finally {
            new PhiWindowsCredentialStore().delete(accountId);
        }
    }
}
