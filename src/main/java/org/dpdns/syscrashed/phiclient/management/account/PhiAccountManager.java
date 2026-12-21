package org.dpdns.syscrashed.phiclient.management.account;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

import org.dpdns.syscrashed.phiclient.PhiLifecycle;
import org.dpdns.syscrashed.phiclient.injection.interfaces.IMixinMinecraft;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.platform.credentials.PhiCredentialStore;
import org.dpdns.syscrashed.phiclient.platform.credentials.PhiWindowsCredentialStore;
import org.dpdns.syscrashed.phiclient.utils.IoUtils;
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
        MICROSOFT_RESTORING,
        MICROSOFT_READY,
        MICROSOFT_TEMPORARY_FAILURE,
        MICROSOFT_RELOGIN_REQUIRED
    }

    private static final String CONFIG_FILE = "accounts.properties";
    private static final String KEY_VERSION = "version";
    private static final String KEY_COUNT = "count";
    private static final String KEY_CURRENT = "current";
    private static final String KEY_APPLIED = "applied";
    private static final String KEY_ID = "id.";
    private static final String KEY_NAME = "name.";
    private static final String KEY_UUID = "uuid.";
    private static final String KEY_TYPE = "type.";

    private static final Pattern NAME_PATTERN =
            Pattern.compile("[A-Za-z0-9_\\u4e00-\\u9fa5]{1,31}");

    private final File configFile;
    private final PhiCredentialStore credentialStore;
    private final List<PhiAccount> accounts = new ArrayList<PhiAccount>();
    private final List<PhiAccount> accountView = Collections.unmodifiableList(this.accounts);

    private PhiAccount current;
    private boolean applied;
    private SessionState sessionState = SessionState.OFFLINE_READY;
    private String configErrorKey;
    private boolean configWritable = true;
    private boolean credentialPersistenceDegraded;
    private boolean initialized;

    /**
     * Creates the production manager using the standard files and Windows Credential Manager.
     */
    public PhiAccountManager() {
        this(PhiPaths.configFile(CONFIG_FILE), new PhiWindowsCredentialStore());
    }

    /**
     * Creates a manager with explicit files, primarily for isolated checks.
     *
     * @param configFile      public account properties file.
     * @param credentialStore platform secret store.
     */
    public PhiAccountManager(File configFile, PhiCredentialStore credentialStore) {
        if (configFile == null || credentialStore == null) {
            throw new IllegalArgumentException("Account manager dependencies must not be null.");
        }
        this.configFile = configFile.getAbsoluteFile();
        this.credentialStore = credentialStore;
    }

    @Override
    public void init() {
        if (this.initialized) {
            return;
        }
        this.initialized = true;

        int loadedVersion = load();
        if (loadedVersion == 1 && this.configWritable) {
            writeCandidate(this.accounts, this.current, this.applied);
        }

        if (this.applied && this.current != null) {
            if (this.current.type() == PhiAccountType.OFFLINE) {
                applyOfflineSession(this.current);
                this.sessionState = SessionState.OFFLINE_READY;
            } else {
                // M1 does not start network restoration yet. The account stays visible and cannot
                // silently reuse an offline token.
                this.sessionState = SessionState.MICROSOFT_RELOGIN_REQUIRED;
            }
        }
    }

    @Override
    public void shutdown() {
        // Persistence is immediate; the game owns the session field.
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

    /** @return backward-compatible alias used by existing title-screen code. */
    public boolean isOfflineApplied() {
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
                || this.sessionState == SessionState.MICROSOFT_READY;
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

        List<PhiAccount> candidateAccounts = new ArrayList<PhiAccount>(this.accounts);
        PhiAccount candidate = findIn(candidateAccounts, account.accountId());
        if (candidate == null || !writeCandidate(candidateAccounts, candidate, true)) {
            this.configErrorKey = ERROR_CONFIG_WRITE;
            return;
        }

        this.current = candidate;
        this.applied = true;
        if (candidate.type() == PhiAccountType.OFFLINE) {
            applyOfflineSession(candidate);
            this.sessionState = SessionState.OFFLINE_READY;
        } else {
            this.sessionState = SessionState.MICROSOFT_RELOGIN_REQUIRED;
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
        applyOfflineSession(account);
        this.sessionState = SessionState.OFFLINE_READY;
        return null;
    }

    /**
     * Deletes a non-current account. Microsoft credentials are removed before the public record.
     *
     * @param account account in this manager's list.
     * @return true when deleted.
     */
    public boolean delete(PhiAccount account) {
        if (account == null || !this.accounts.contains(account)
                || account.equals(this.current)) {
            return false;
        }

        if (account.type() == PhiAccountType.MICROSOFT
                && !this.credentialStore.delete(account.accountId())) {
            return false;
        }

        List<PhiAccount> candidateAccounts = new ArrayList<PhiAccount>(this.accounts);
        candidateAccounts.remove(account);
        if (!writeCandidate(candidateAccounts, this.current, this.applied)) {
            this.configErrorKey = ERROR_CONFIG_WRITE;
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

    private Session applyOfflineSession(PhiAccount account) {
        try {
            Minecraft minecraft = Minecraft.getMinecraft();
            Session session = new Session(account.name(), account.uuid(), "0", "mojang");
            ((IMixinMinecraft) (Object) minecraft).setSession(session);
            return session;
        } catch (Throwable throwable) {
            PhiLogger.error("PhiAccountManager - cannot apply offline session for "
                    + account.name());
            return null;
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

        Properties properties = new Properties();
        Reader reader = null;
        try {
            reader = new InputStreamReader(new FileInputStream(this.configFile),
                    StandardCharsets.UTF_8);
            properties.load(reader);
        } catch (IOException exception) {
            PhiLogger.warn("PhiAccountManager - cannot read accounts.properties");
            this.configErrorKey = ERROR_CONFIG_WRITE;
            return -1;
        } catch (IllegalArgumentException exception) {
            PhiLogger.warn("PhiAccountManager - malformed accounts.properties");
            this.configErrorKey = ERROR_CONFIG_WRITE;
            return -1;
        } finally {
            IoUtils.closeQuietly(reader);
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

        Path target = this.configFile.toPath();
        Path parent = target.getParent();
        Path temporary = null;
        try {
            if (parent != null) {
                Files.createDirectories(parent);
                temporary = Files.createTempFile(parent, this.configFile.getName() + ".",
                        ".tmp");
            } else {
                temporary = Files.createTempFile(this.configFile.getName() + ".", ".tmp");
            }
            java.io.Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8);
            try {
                properties.store(writer, "PhiClient public accounts - no credentials");
            } finally {
                writer.close();
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            temporary = null;
            this.configErrorKey = null;
            return true;
        } catch (IOException exception) {
            PhiLogger.error("PhiAccountManager - cannot write accounts.properties");
            return false;
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // Keep the previous file intact.
                }
            }
        }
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
            return Math.max(0, count);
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
}
