package org.dpdns.syscrashed.phiclient.management.account;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

import org.dpdns.syscrashed.phiclient.PhiLifecycle;
import org.dpdns.syscrashed.phiclient.gui.render.PhiLocalPlayerSkin;
import org.dpdns.syscrashed.phiclient.injection.interfaces.IMixinMinecraft;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.account.microsoft.PhiMicrosoftAuthError;
import org.dpdns.syscrashed.phiclient.management.account.microsoft.PhiMicrosoftAuthResult;
import org.dpdns.syscrashed.phiclient.management.account.microsoft.PhiMicrosoftAuthService;
import org.dpdns.syscrashed.phiclient.management.account.microsoft.PhiMicrosoftAuthState;
import org.dpdns.syscrashed.phiclient.management.account.microsoft.PhiMicrosoftIdentity;
import org.dpdns.syscrashed.phiclient.platform.credentials.PhiCredentialStore;
import org.dpdns.syscrashed.phiclient.platform.credentials.PhiWindowsCredentialStore;
import org.dpdns.syscrashed.phiclient.utils.PhiConfigIO;
import org.dpdns.syscrashed.phiclient.utils.PhiPaths;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;

/**
 * The title-screen account authority (package
 * {@code org.dpdns.syscrashed.phiclient.management.account}).
 *
 * <p>The manager owns the public schema-2 account list, current selection and offline session
 * application. Microsoft credentials are delegated to the platform
 * {@link PhiCredentialStore}; this class never reads or writes secrets in the properties file.
 * Missing or newer account files are preserved and are only replaced after an explicit user
 * mutation.</p>
 */
public final class PhiAccountManager implements PhiLifecycle {

    /** The translation key of the rejection of an empty name. */
    public static final String ERROR_NAME_EMPTY = "account.error.empty";

    /** The translation key of the rejection of a name with illegal characters or a bad length. */
    public static final String ERROR_NAME_INVALID = "account.error.invalid";

    /** The translation key of the rejection of a duplicate offline name. */
    public static final String ERROR_NAME_DUPLICATE = "account.error.duplicate";

    /** The translation key shown when the account file comes from a newer client. */
    public static final String ERROR_CONFIG_NEWER = "account.error.config_newer";

    /** The translation key shown when the account file could not be saved. */
    public static final String ERROR_CONFIG_WRITE = "account.error.config_write";

    /** The persisting schema version. */
    public static final int SCHEMA_VERSION = 2;

    /** Runtime session state of the selected account. */
    public enum SessionState {
        OFFLINE_READY,
        OFFLINE_SESSION_FAILED,
        MICROSOFT_RESTORING,
        MICROSOFT_READY,
        MICROSOFT_TEMPORARY_FAILURE,
        MICROSOFT_RELOGIN_REQUIRED
    }

    /** Narrow adapter that installs one validated session into Minecraft. */
    public interface SessionApplier {
        boolean apply(Session session);
    }

    private static final String CONFIG_FILE = "accounts.properties";
    private static final String KEY_VERSION = "version";
    private static final String KEY_COUNT = "count";
    private static final String KEY_CURRENT = "current";
    private static final String KEY_APPLIED = "applied";
    private static final String KEY_ID = "id.";

    /** Upper bound protecting startup from a forged account count. */
    private static final int MAX_ACCOUNT_COUNT = 4096;
    private static final String KEY_NAME = "name.";
    private static final String KEY_UUID = "uuid.";
    private static final String KEY_TYPE = "type.";

    private static final Pattern NAME_PATTERN =
            Pattern.compile("[A-Za-z0-9_\\u4e00-\\u9fa5]{1,31}");

    private final File configFile;
    private final PhiCredentialStore credentialStore;
    private final PhiMicrosoftAuthService authService;
    private final PhiAccountSkinCache skinCache;
    private final SessionApplier sessionApplier;
    private final List<PhiAccount> accounts = new ArrayList<PhiAccount>();
    private final List<PhiAccount> accountView = Collections.unmodifiableList(this.accounts);

    private PhiAccount current;
    private boolean applied;
    private SessionState sessionState = SessionState.OFFLINE_READY;
    private String configErrorKey;
    private boolean configWritable = true;
    private boolean credentialPersistenceDegraded;
    private PhiMicrosoftAuthError lastMicrosoftError;
    private boolean initialized;

    /**
     * Creates the production manager using the standard files.
     *
     * @param credentialStore platform secret store.
     * @param authService     background Microsoft authentication service.
     */
    public PhiAccountManager(PhiCredentialStore credentialStore,
                             PhiMicrosoftAuthService authService) {
        this(PhiPaths.configFile(CONFIG_FILE), credentialStore, authService);
    }

    /**
     * Creates a manager with explicit files, primarily for isolated checks.
     *
     * @param configFile      public account properties file.
     * @param credentialStore platform secret store.
     */
    public PhiAccountManager(File configFile, PhiCredentialStore credentialStore) {
        this(configFile, credentialStore, null);
    }

    /**
     * Creates a manager with explicit files and authentication service.
     *
     * @param configFile      public account properties file.
     * @param credentialStore platform secret store.
     * @param authService     background Microsoft authentication service, or {@code null}.
     */
    public PhiAccountManager(File configFile, PhiCredentialStore credentialStore,
                             PhiMicrosoftAuthService authService) {
        if (configFile == null || credentialStore == null) {
            throw new IllegalArgumentException("Account manager dependencies must not be null.");
        }
        this.configFile = configFile.getAbsoluteFile();
        this.credentialStore = credentialStore;
        this.authService = authService;
        this.skinCache = createSkinCache(this.configFile);
        this.sessionApplier = defaultSessionApplier();
    }

    /**
     * Creates a manager with an explicit session applier for isolated checks.
     *
     * @param configFile      public account properties file.
     * @param credentialStore platform secret store.
     * @param authService     authentication service, or {@code null}.
     * @param sessionApplier  validated session adapter.
     */
    public PhiAccountManager(File configFile, PhiCredentialStore credentialStore,
                             PhiMicrosoftAuthService authService,
                             SessionApplier sessionApplier) {
        if (configFile == null || credentialStore == null || sessionApplier == null) {
            throw new IllegalArgumentException("Account manager dependencies must not be null.");
        }
        this.configFile = configFile.getAbsoluteFile();
        this.credentialStore = credentialStore;
        this.authService = authService;
        this.skinCache = createSkinCache(this.configFile);
        this.sessionApplier = sessionApplier;
    }

    private static PhiAccountSkinCache createSkinCache(File configFile) {
        return new PhiAccountSkinCache(new File(new File(configFile.getParentFile(), "cache"),
                "account-skins"));
    }

    private static SessionApplier defaultSessionApplier() {
        return new SessionApplier() {
            @Override
            public boolean apply(Session session) {
                try {
                    Minecraft minecraft = Minecraft.getMinecraft();
                    if (minecraft == null) {
                        return false;
                    }
                    ((IMixinMinecraft) (Object) minecraft).setSession(session);
                    return true;
                } catch (Throwable throwable) {
                    PhiLogger.error("PhiAccountManager - cannot install Minecraft session");
                    return false;
                }
            }
        };
    }

    @Override
    public void init() {
        if (this.initialized) {
            return;
        }
        this.initialized = true;
        this.lastMicrosoftError = null;

        if (this.authService != null) {
            this.authService.setResultListener(new PhiMicrosoftAuthService.ResultListener() {
                @Override
                public void onMicrosoftAuthResult(PhiMicrosoftAuthResult result) {
                    PhiAccountManager.this.onMicrosoftAuthResult(result);
                }
            });
        }

        int loadedVersion = load();
        if (loadedVersion == 1 && this.configWritable) {
            writeCandidate(this.accounts, this.current, this.applied);
        }

        if (this.applied && this.current != null) {
            if (this.current.type() == PhiAccountType.OFFLINE) {
                this.sessionState = applyOfflineSession(this.current)
                        ? SessionState.OFFLINE_READY : SessionState.OFFLINE_SESSION_FAILED;
            } else {
                restoreMicrosoft(this.current);
            }
        }
    }

    @Override
    public void shutdown() {
        // Persistence is immediate; the game owns the session field.
        this.skinCache.shutdown();
    }

    /** @return accounts in stable stored order. */
    public List<PhiAccount> accounts() {
        return this.accountView;
    }

    /** @return selected account, or {@code null}. */
    public PhiAccount current() {
        return this.current;
    }

    /** @return true when the user explicitly selected an account. */
    public boolean isApplied() {
        return this.applied;
    }

    /** @return current runtime session state. */
    public SessionState sessionState() {
        return this.sessionState;
    }

    /** @return true when the title screen may enter a world or server. */
    public boolean canEnterGame() {
        if (!this.applied || this.current == null) {
            return false;
        }
        return this.current.type() == PhiAccountType.OFFLINE
                ? this.sessionState == SessionState.OFFLINE_READY
                : this.sessionState == SessionState.MICROSOFT_READY;
    }

    /** @return stable config error translation key, or {@code null}. */
    public String configErrorKey() {
        return this.configErrorKey;
    }

    /** @return true when the latest credential write was process-memory only. */
    public boolean isCredentialPersistenceDegraded() {
        return this.credentialPersistenceDegraded;
    }

    /**
     * @param accountId stable account id.
     * @return matching account, or {@code null}.
     */
    public PhiAccount findById(String accountId) {
        if (accountId == null) {
            return null;
        }
        for (PhiAccount account : this.accounts) {
            if (account.accountId().equals(accountId)) {
                return account;
            }
        }
        return null;
    }

    /**
     * @param name display name.
     * @return first matching account, or {@code null}.
     */
    public PhiAccount find(String name) {
        if (name == null) {
            return null;
        }
        for (PhiAccount account : this.accounts) {
            if (account.name().equals(name)) {
                return account;
            }
        }
        return null;
    }

    /**
     * Switches to an account. Offline accounts apply immediately; Microsoft accounts wait for the
     * full authentication flow before replacing the session.
     *
     * @param account account in this manager's list.
     */
    public void select(PhiAccount account) {
        if (account == null || !this.accounts.contains(account)
                || account.equals(this.current)) {
            return;
        }

        if (this.authService != null) {
            this.authService.cancelActive();
        }
        List<PhiAccount> candidateAccounts = new ArrayList<PhiAccount>(this.accounts);
        PhiAccount candidate = findIn(candidateAccounts, account.accountId());
        if (candidate == null || !writeCandidate(candidateAccounts, candidate, true)) {
            this.configErrorKey = ERROR_CONFIG_WRITE;
            return;
        }

        this.current = candidate;
        this.applied = true;
        if (candidate.type() == PhiAccountType.OFFLINE) {
            this.sessionState = applyOfflineSession(candidate)
                    ? SessionState.OFFLINE_READY : SessionState.OFFLINE_SESSION_FAILED;
        } else {
            restoreMicrosoft(candidate);
        }
        PhiLogger.info("PhiAccountManager - switched to " + candidate.name());
    }

    /**
     * Creates a new offline account and selects it.
     *
     * @param rawName requested player name.
     * @return {@code null} on success, otherwise a translation key.
     */
    public String create(String rawName) {
        String failure = validate(rawName);
        if (failure != null) {
            return failure;
        }

        if (this.authService != null) {
            this.authService.cancelActive();
        }
        PhiAccount account = PhiAccount.offline(rawName);
        List<PhiAccount> candidateAccounts = new ArrayList<PhiAccount>(this.accounts);
        candidateAccounts.add(account);
        if (!writeCandidate(candidateAccounts, account, true)) {
            this.configErrorKey = ERROR_CONFIG_WRITE;
            return ERROR_CONFIG_WRITE;
        }

        this.accounts.clear();
        this.accounts.addAll(candidateAccounts);
        this.current = account;
        this.applied = true;
        this.sessionState = applyOfflineSession(account)
                ? SessionState.OFFLINE_READY : SessionState.OFFLINE_SESSION_FAILED;
        return null;
    }

    /**
     * Deletes a non-current account. The public record is committed before its optional Microsoft
     * credential is removed, so a configuration write failure cannot strand the account without its
     * secret. A credential deletion failure restores both the secret and the public record.
     *
     * @param account account in this manager's list.
     * @return true when deleted.
     */
    public boolean delete(PhiAccount account) {
        if (account == null || !this.accounts.contains(account)
                || account.equals(this.current)) {
            return false;
        }

        PhiCredentialStore.LoadResult credential = null;
        if (account.type() == PhiAccountType.MICROSOFT) {
            credential = this.credentialStore.load(account.accountId());
        }

        List<PhiAccount> candidateAccounts = new ArrayList<PhiAccount>(this.accounts);
        candidateAccounts.remove(account);
        if (!writeCandidate(candidateAccounts, this.current, this.applied)) {
            this.configErrorKey = ERROR_CONFIG_WRITE;
            return false;
        }

        if (account.type() == PhiAccountType.MICROSOFT
                && !this.credentialStore.delete(account.accountId())) {
            if (credential != null
                    && credential.getStatus() == PhiCredentialStore.LoadStatus.FOUND
                    && credential.getRefreshToken() != null) {
                PhiCredentialStore.StoreStatus restored = this.credentialStore.store(
                        account.accountId(), credential.getRefreshToken());
                this.credentialPersistenceDegraded =
                        restored != PhiCredentialStore.StoreStatus.PERSISTED;
            }
            if (!writeCandidate(this.accounts, this.current, this.applied)) {
                this.configErrorKey = ERROR_CONFIG_WRITE;
                PhiLogger.error("PhiAccountManager - could not roll back the public account record "
                        + "after credential deletion failed");
            }
            return false;
        }

        this.accounts.clear();
        this.accounts.addAll(candidateAccounts);
        PhiLogger.info("PhiAccountManager - deleted " + account.name());
        return true;
    }

    /**
     * Validates an offline player name.
     *
     * @param rawName requested player name.
     * @return {@code null} when accepted, otherwise a translation key.
     */
    public String validate(String rawName) {
        if (rawName == null || rawName.isEmpty()) {
            return ERROR_NAME_EMPTY;
        }
        if (!NAME_PATTERN.matcher(rawName).matches()) {
            return ERROR_NAME_INVALID;
        }
        for (PhiAccount account : this.accounts) {
            if (account.type() == PhiAccountType.OFFLINE
                    && account.name().equals(rawName)) {
                return ERROR_NAME_DUPLICATE;
            }
        }
        return null;
    }

    /**
     * @return the platform credential store used by this manager.
     */
    public PhiCredentialStore credentialStore() {
        return this.credentialStore;
    }

    /** @return immutable interactive authentication snapshot. */
    public PhiMicrosoftAuthState microsoftAuthState() {
        return this.authService != null
                ? this.authService.snapshot() : PhiMicrosoftAuthState.idle();
    }

    /**
     * @param account account whose row icon is requested.
     * @return cached Microsoft skin head PNG, or {@code null} while it is unavailable.
     */
    public File skinHeadFile(PhiAccount account) {
        return this.skinCache.head(account);
    }

    /**
     * @param account account whose full cached skin is requested.
     * @return cached 64x64 or 64x32 skin path, or {@code null} while unresolved.
     */
    public File skinTextureFile(PhiAccount account) {
        return this.skinCache.skinTextureFile(account);
    }

    /**
     * @param account Microsoft account.
     * @return true for a flat face with rounded corners, false when a visible 3D layer is present.
     */
    public boolean isSkinHeadRounded(PhiAccount account) {
        return this.skinCache.isRoundedHead(account);
    }

    /** @return true while the authentication worker is active. */
    public boolean isMicrosoftAuthBusy() {
        return this.authService != null && this.authService.isBusy();
    }

    /** @return most recent Microsoft error, or {@code null}. */
    public PhiMicrosoftAuthError lastMicrosoftError() {
        return this.lastMicrosoftError;
    }

    /**
     * Starts adding a new/updating a Microsoft account through device-code authorization.
     *
     * @return attempt id, or {@code -1} when the service is unavailable.
     */
    public long beginMicrosoftLogin() {
        this.lastMicrosoftError = null;
        return this.authService != null
                ? this.authService.beginInteractiveLogin(null, null) : -1L;
    }

    /**
     * Starts explicit reauthentication for the current Microsoft account.
     *
     * @return attempt id, or {@code -1}.
     */
    public long beginMicrosoftReauth() {
        if (this.authService == null || this.current == null
                || this.current.type() != PhiAccountType.MICROSOFT) {
            return -1L;
        }
        this.lastMicrosoftError = null;
        return this.authService.beginInteractiveLogin(this.current.accountId(),
                this.current.uuid());
    }

    /**
     * Retries the current Microsoft account using restoration for a temporary failure or explicit
     * reauthentication after credential revocation.
     *
     * @return true when a retry started.
     */
    public boolean retryCurrentMicrosoft() {
        if (this.current == null || this.current.type() != PhiAccountType.MICROSOFT
                || this.isMicrosoftAuthBusy()) {
            return false;
        }
        if (this.sessionState == SessionState.MICROSOFT_RELOGIN_REQUIRED) {
            return this.beginMicrosoftReauth() > 0L;
        }
        if (this.sessionState == SessionState.MICROSOFT_TEMPORARY_FAILURE) {
            restoreMicrosoft(this.current);
            return this.isMicrosoftAuthBusy();
        }
        return false;
    }

    /** Cancels the current interactive/restore attempt. */
    public void cancelMicrosoftAuth() {
        if (this.authService != null) {
            this.authService.cancelActive();
        }
    }

    private void restoreMicrosoft(PhiAccount account) {
        this.lastMicrosoftError = null;
        if (account == null) {
            this.sessionState = SessionState.MICROSOFT_RELOGIN_REQUIRED;
            return;
        }
        PhiCredentialStore.LoadResult loaded = this.credentialStore.load(account.accountId());
        if (loaded.getStatus() != PhiCredentialStore.LoadStatus.FOUND
                || loaded.getRefreshToken() == null
                || loaded.getRefreshToken().isEmpty()) {
            this.sessionState = SessionState.MICROSOFT_RELOGIN_REQUIRED;
            return;
        }

        // A persisted Microsoft record has already passed verification, so the title screen must
        // not wait on the network before allowing play. Apply a local identity immediately and let
        // the online token arrive in the background.
        this.sessionState = this.applyLocalMicrosoftSession(account)
                ? SessionState.MICROSOFT_READY : SessionState.MICROSOFT_TEMPORARY_FAILURE;
        if (this.authService == null) {
            return;
        }
        this.authService.beginRestore(account.accountId(), account.name(), account.uuid(),
                loaded.getRefreshToken());
    }

    private void onMicrosoftAuthResult(PhiMicrosoftAuthResult result) {
        if (result == null) {
            return;
        }
        if (this.authService != null
                && this.authService.snapshot().getAttemptId() != result.getAttemptId()) {
            return;
        }
        if (result.getOperation() == PhiMicrosoftAuthResult.Operation.RESTORE) {
            if (result.isSuccess()) {
                completeRestore(result);
            } else {
                failRestore(result);
            }
            return;
        }

        if (result.isSuccess()) {
            completeInteractiveLogin(result);
        } else if (this.authService == null
                || this.authService.snapshot().getAttemptId() == result.getAttemptId()) {
            this.lastMicrosoftError = result.getError();
        }
    }

    private void completeInteractiveLogin(PhiMicrosoftAuthResult result) {
        PhiMicrosoftIdentity identity = result.getIdentity();
        if (identity == null) {
            this.lastMicrosoftError = PhiMicrosoftAuthError.INVALID_RESPONSE;
            return;
        }

        List<PhiAccount> candidateAccounts = new ArrayList<PhiAccount>(this.accounts);
        PhiAccount account = null;
        if (result.getTargetAccountId() != null) {
            account = findById(result.getTargetAccountId());
            if (account == null || account.type() != PhiAccountType.MICROSOFT
                    || !account.uuid().equals(identity.uuid())) {
                this.lastMicrosoftError = PhiMicrosoftAuthError.ACCOUNT_MISMATCH;
                return;
            }
            account = account.withName(identity.name());
            replaceIn(candidateAccounts, account);
        } else {
            for (PhiAccount candidate : candidateAccounts) {
                if (candidate.type() == PhiAccountType.MICROSOFT
                        && candidate.uuid().equals(identity.uuid())) {
                    account = candidate.withName(identity.name());
                    replaceIn(candidateAccounts, account);
                    break;
                }
            }
            if (account == null) {
                account = PhiAccount.microsoft(identity.name(), identity.uuid());
                candidateAccounts.add(account);
            }
        }

        if (!writeCandidate(candidateAccounts, account, true)) {
            this.lastMicrosoftError = PhiMicrosoftAuthError.ACCOUNT_WRITE_FAILED;
            this.configErrorKey = ERROR_CONFIG_WRITE;
            if (account.equals(this.current)) {
                this.sessionState = SessionState.MICROSOFT_TEMPORARY_FAILURE;
            }
            return;
        }

        PhiCredentialStore.StoreStatus stored =
                this.credentialStore.store(account.accountId(), identity.refreshToken());
        this.credentialPersistenceDegraded =
                stored != PhiCredentialStore.StoreStatus.PERSISTED;

        this.accounts.clear();
        this.accounts.addAll(candidateAccounts);
        this.current = account;
        this.applied = true;
        if (!applyMicrosoftSession(identity)) {
            this.lastMicrosoftError = PhiMicrosoftAuthError.INVALID_RESPONSE;
            this.sessionState = SessionState.MICROSOFT_TEMPORARY_FAILURE;
            return;
        }
        this.sessionState = SessionState.MICROSOFT_READY;
        this.lastMicrosoftError = null;
        if (identity.skinUrl() != null) {
            this.skinCache.remember(account, identity.skinUrl(), identity.skinHeadPng());
        }
        PhiLogger.info("PhiAccountManager - Microsoft account ready: " + account.name());
    }

    private void completeRestore(PhiMicrosoftAuthResult result) {
        if (this.current == null || !this.current.accountId()
                .equals(result.getTargetAccountId())
                || this.current.type() != PhiAccountType.MICROSOFT) {
            return;
        }
        PhiMicrosoftIdentity identity = result.getIdentity();
        if (identity == null) {
            this.lastMicrosoftError = PhiMicrosoftAuthError.INVALID_RESPONSE;
            return;
        }

        PhiCredentialStore.StoreStatus stored =
                this.credentialStore.store(this.current.accountId(), identity.refreshToken());
        this.credentialPersistenceDegraded =
                stored != PhiCredentialStore.StoreStatus.PERSISTED;

        PhiAccount account = this.current;
        List<PhiAccount> candidateAccounts = new ArrayList<PhiAccount>(this.accounts);
        if (!identity.name().equals(account.name())) {
            account = account.withName(identity.name());
            replaceIn(candidateAccounts, account);
            if (!writeCandidate(candidateAccounts, account, true)) {
                this.lastMicrosoftError = PhiMicrosoftAuthError.ACCOUNT_WRITE_FAILED;
                return;
            }
            this.accounts.clear();
            this.accounts.addAll(candidateAccounts);
            this.current = account;
        }

        if (!applyMicrosoftSession(identity)) {
            this.lastMicrosoftError = PhiMicrosoftAuthError.INVALID_RESPONSE;
            return;
        }
        this.sessionState = SessionState.MICROSOFT_READY;
        this.lastMicrosoftError = null;
        PhiLogger.info("PhiAccountManager - restored Microsoft account: " + account.name());
    }

    private void failRestore(PhiMicrosoftAuthResult result) {
        if (this.current == null || !this.current.accountId()
                .equals(result.getTargetAccountId())) {
            return;
        }
        PhiMicrosoftAuthError error = result.getError();
        this.lastMicrosoftError = error;
        if (error != null && error.shouldRevokeCredential()) {
            this.credentialStore.delete(this.current.accountId());
            this.sessionState = SessionState.MICROSOFT_RELOGIN_REQUIRED;
        } else if (this.sessionState != SessionState.MICROSOFT_READY) {
            this.sessionState = SessionState.MICROSOFT_TEMPORARY_FAILURE;
        }
    }

    private boolean applyLocalMicrosoftSession(PhiAccount account) {
        try {
            Session session = new Session(account.name(), account.uuid(), "0", "mojang");
            boolean applied = this.sessionApplier.apply(session);
            if (applied) {
                PhiLocalPlayerSkin.setTarget(java.util.UUID.fromString(account.uuid()));
            }
            return applied;
        } catch (Throwable throwable) {
            PhiLogger.error("PhiAccountManager - cannot install local Microsoft session");
            return false;
        }
    }

    private boolean applyMicrosoftSession(PhiMicrosoftIdentity identity) {
        try {
            Session session = new Session(identity.name(), identity.uuid(),
                    identity.accessToken(), "mojang");
            boolean applied = this.sessionApplier.apply(session);
            if (applied) {
                PhiLocalPlayerSkin.setTarget(java.util.UUID.fromString(identity.uuid()));
            }
            return applied;
        } catch (Throwable throwable) {
            PhiLogger.error("PhiAccountManager - cannot apply Microsoft session");
            return false;
        }
    }

    private boolean applyOfflineSession(PhiAccount account) {
        try {
            Session session = new Session(account.name(), account.uuid(), "0", "mojang");
            boolean applied = this.sessionApplier.apply(session);
            if (applied) {
                PhiLocalPlayerSkin.clear();
            }
            return applied;
        } catch (Throwable throwable) {
            PhiLogger.error("PhiAccountManager - cannot apply offline session for "
                    + account.name());
            return false;
        }
    }

    /**
     * Loads schema 1 or 2 and migrates schema 1 deterministically.
     *
     * @return loaded schema version, or -1 on failure/newer version.
     */
    private int load() {
        this.accounts.clear();
        this.current = null;
        this.applied = false;
        this.configErrorKey = null;
        this.configWritable = true;

        if (!this.configFile.isFile()) {
            return SCHEMA_VERSION;
        }

        Properties properties = PhiConfigIO.readPropertiesOrNull(this.configFile,
                "PhiAccountManager - ");
        if (properties == null) {
            this.configErrorKey = ERROR_CONFIG_WRITE;
            return -1;
        }

        int version = parseVersion(properties.getProperty(KEY_VERSION));
        if (version > SCHEMA_VERSION) {
            this.configWritable = false;
            this.configErrorKey = ERROR_CONFIG_NEWER;
            PhiLogger.warn("PhiAccountManager - accounts.properties uses schema " + version
                    + "; preserving it read-only");
            return version;
        }
        if (version < 1) {
            version = 1;
        }

        int count = parseCount(properties.getProperty(KEY_COUNT));
        Set<String> seenIds = new HashSet<String>();
        for (int index = 0; index < count; index++) {
            String name = properties.getProperty(KEY_NAME + index);
            if (name == null || name.isEmpty()) {
                continue;
            }
            String rawUuid = properties.getProperty(KEY_UUID + index);
            PhiAccountType type = PhiAccountType.fromKey(properties.getProperty(KEY_TYPE + index));
            if (type == PhiAccountType.MICROSOFT
                    && (rawUuid == null || rawUuid.trim().isEmpty())) {
                PhiLogger.warn("PhiAccountManager - skipped Microsoft account '" + name
                        + "' without a UUID");
                continue;
            }
            if (type == PhiAccountType.OFFLINE
                    && PhiAccount.canonicalUuid(rawUuid) == null) {
                rawUuid = PhiAccount.offlineUuid(name);
            }
            PhiAccount account = PhiAccount.of(name, rawUuid, type);
            if (version >= 2) {
                String storedId = properties.getProperty(KEY_ID + index);
                if (storedId != null && !storedId.trim().isEmpty()) {
                    account = new PhiAccount(storedId.trim(), account.name(),
                            account.uuid(), account.type());
                }
            }
            if (seenIds.add(account.accountId())) {
                this.accounts.add(account);
            } else {
                PhiLogger.warn("PhiAccountManager - ignored duplicate account id "
                        + account.accountId());
            }
        }

        if (version == 1 && !Boolean.parseBoolean(
                properties.getProperty(KEY_APPLIED, "false"))) {
            // Schema-1 files without confirmed user selection were legacy launcher seeds.
            this.accounts.clear();
            return 1;
        }

        String currentKey = properties.getProperty(KEY_CURRENT);
        if (version >= 2) {
            this.current = findById(currentKey);
        } else if (currentKey != null) {
            for (PhiAccount account : this.accounts) {
                if (account.name().equals(currentKey)) {
                    this.current = account;
                    break;
                }
            }
        }
        if (this.current == null && !this.accounts.isEmpty()) {
            this.current = this.accounts.get(0);
        }
        this.applied = Boolean.parseBoolean(properties.getProperty(KEY_APPLIED, "false"));
        return version;
    }

    private boolean writeCandidate(List<PhiAccount> candidateAccounts, PhiAccount candidateCurrent,
                                   boolean candidateApplied) {
        if (!this.configWritable) {
            this.configErrorKey = ERROR_CONFIG_NEWER;
            return false;
        }

        Properties properties = new Properties();
        properties.setProperty(KEY_VERSION, Integer.toString(SCHEMA_VERSION));
        properties.setProperty(KEY_COUNT, Integer.toString(candidateAccounts.size()));
        properties.setProperty(KEY_APPLIED, Boolean.toString(candidateApplied));
        if (candidateCurrent != null) {
            properties.setProperty(KEY_CURRENT, candidateCurrent.accountId());
        }

        for (int index = 0; index < candidateAccounts.size(); index++) {
            PhiAccount account = candidateAccounts.get(index);
            properties.setProperty(KEY_ID + index, account.accountId());
            properties.setProperty(KEY_NAME + index, account.name());
            properties.setProperty(KEY_UUID + index, account.uuid());
            properties.setProperty(KEY_TYPE + index, account.type().key());
        }

        if (!PhiConfigIO.saveProperties(this.configFile, properties,
                "PhiClient public accounts - no credentials", "PhiAccountManager - ")) {
            return false;
        }
        this.configErrorKey = null;
        return true;
    }

    private static int parseVersion(String raw) {
        try {
            return raw != null ? Integer.parseInt(raw.trim()) : 1;
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    private static int parseCount(String raw) {
        try {
            int count = raw != null ? Integer.parseInt(raw.trim()) : 0;
            if (count < 0) {
                return 0;
            }
            if (count > MAX_ACCOUNT_COUNT) {
                PhiLogger.warn("PhiAccountManager - invalid account count " + count
                        + "; ignoring account entries");
                return 0;
            }
            return count;
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private static PhiAccount findIn(List<PhiAccount> list, String accountId) {
        for (PhiAccount account : list) {
            if (account.accountId().equals(accountId)) {
                return account;
            }
        }
        return null;
    }

    private static void replaceIn(List<PhiAccount> list, PhiAccount replacement) {
        for (int index = 0; index < list.size(); index++) {
            if (list.get(index).accountId().equals(replacement.accountId())) {
                list.set(index, replacement);
                return;
            }
        }
    }
}
