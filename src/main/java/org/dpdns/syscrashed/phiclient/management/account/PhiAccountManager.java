package org.dpdns.syscrashed.phiclient.management.account;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.regex.Pattern;

import org.dpdns.syscrashed.phiclient.PhiLifecycle;
import org.dpdns.syscrashed.phiclient.injection.interfaces.IMixinMinecraft;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.utils.IoUtils;
import org.dpdns.syscrashed.phiclient.utils.PhiPaths;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;

/**
 * The offline account manager of the title screen (package
 * {@code org.dpdns.syscrashed.phiclient.management.account}).
 *
 * <p>This is the single authority over the client-side accounts: it holds the account list, the
 * current account, and the persisted state in {@code <game dir>/PhiClient/accounts.properties}. It
 * is mounted in {@code PhiClient.start()}, so the persisted identity is applied before the first
 * frame ever reads {@code Minecraft#getSession()}.</p>
 *
 * <p>Switching an account replaces the vanilla {@code session} field through
 * {@link IMixinMinecraft#setSession} and is persisted immediately - exactly the SoarClient model:
 * the client, not the launcher, decides who is logged in.</p>
 *
 * <p>One deliberate deviation from that model: the very first launch only <em>seeds</em> an account
 * from the launcher session (keeping its name and its UUID, so existing singleplayer playerdata
 * stays attached) and does <em>not</em> replace the session. Only after the user explicitly
 * selects an offline account in the account panel ({@code applied=true}) does every following
 * launch replace the session. A premium launcher session is therefore never silently downgraded to
 * offline just by starting the client once.</p>
 *
 * <p>Rules kept here so the UI cannot break them: the current account cannot be deleted (the list
 * is never empty), names are 1-31 characters of {@code [A-Za-z0-9_]} plus CJK ideographs, and
 * duplicate names are rejected.</p>
 */
public final class PhiAccountManager implements PhiLifecycle {

    /** The fallback name of the seeded account when the launcher passes none. */
    public static final String FALLBACK_NAME = "Player";

    /** The translation key of the rejection of an empty name. */
    public static final String ERROR_NAME_EMPTY = "account.error.empty";

    /** The translation key of the rejection of a name with illegal characters or a bad length. */
    public static final String ERROR_NAME_INVALID = "account.error.invalid";

    /** The translation key of the rejection of a name that is already taken. */
    public static final String ERROR_NAME_DUPLICATE = "account.error.duplicate";

    /** The config file name inside the client folder. */
    private static final String CONFIG_FILE = "accounts.properties";

    /** The persisted version of the config schema. */
    private static final String KEY_VERSION = "version";

    /** The persisted number of accounts. */
    private static final String KEY_COUNT = "count";

    /** The persisted name of the current account. */
    private static final String KEY_CURRENT = "current";

    /** The persisted flag that the current account was chosen by the user (and replaces the session). */
    private static final String KEY_APPLIED = "applied";

    /** The persisted per-index keys of the account list. */
    private static final String KEY_NAME = "name.";
    private static final String KEY_UUID = "uuid.";
    private static final String KEY_TYPE = "type.";

    /**
     * The accepted player names: 1-31 characters, letters, digits, underscore or CJK ideographs.
     * No spaces and no other special characters.
     */
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z0-9_\\u4e00-\\u9fa5]{1,31}");

    /** The config file that persists the account list and the current account. */
    private final File configFile;

    /** The accounts in creation order (the seed first, then the created ones). */
    private final List<PhiAccount> accounts = new ArrayList<PhiAccount>();

    /**
     * The unmodifiable view handed out by {@link #accounts()}. It is created once and follows the
     * backing list, so a frame never allocates a wrapper.
     */
    private final List<PhiAccount> accountView = Collections.unmodifiableList(this.accounts);

    /** The currently selected account (never {@code null} after {@link #init()}). */
    private PhiAccount current;

    /**
     * Whether the current account was chosen by the user and therefore replaces the launcher
     * session on every launch.
     */
    private boolean applied;

    /** Whether {@link #init()} has run. */
    private boolean initialized;

    public PhiAccountManager() {
        this.configFile = PhiPaths.configFile(CONFIG_FILE);
    }

    /**
     * Loads the persisted accounts and applies the current one when it was chosen by the user. A
     * first launch (no config file) seeds an account from the launcher session without replacing
     * the session. See the class comment for the exact rules.
     */
    @Override
    public void init() {
        if (this.initialized) {
            return;
        }

        this.initialized = true;

        if (!load()) {
            seedFromLauncher();
        } else if (this.applied) {
            applySession(this.current);
        }
    }

    /**
     * Nothing to release: every change is persisted immediately and the session field belongs to
     * the game.
     */
    @Override
    public void shutdown() {
        // Immediate persistence: no state to flush.
    }

    /**
     * @return the accounts in display order (an unmodifiable view that follows mutations).
     */
    public List<PhiAccount> accounts() {
        return this.accountView;
    }

    /**
     * @return the current account (never {@code null} after {@link #init()}).
     */
    public PhiAccount current() {
        if (this.current == null && !this.accounts.isEmpty()) {
            this.current = this.accounts.get(0);
        }

        return this.current;
    }

    /**
     * @param name a player name.
     * @return the account with that name, or {@code null} when there is none.
     */
    public PhiAccount find(String name) {
        for (PhiAccount account : this.accounts) {
            if (account.name().equals(name)) {
                return account;
            }
        }

        return null;
    }

    /**
     * @return whether the current account was chosen by the user and replaces the launcher session.
     */
    public boolean isOfflineApplied() {
        return this.applied;
    }

    /**
     * Switches to the given account: it becomes the current account, replaces the session of the
     * client immediately and the change is persisted for the next launches.
     *
     * @param account the account to select (must be one of {@link #accounts()}).
     */
    public void select(PhiAccount account) {
        if (account == null || !this.accounts.contains(account) || account.equals(this.current)) {
            return;
        }

        this.current = account;
        this.applied = true;
        applySession(account);
        write();
        PhiLogger.info("PhiAccountManager - switched to " + account.name());
    }

    /**
     * Creates a new offline account with the given name and switches to it. The name is validated
     * first; a rejected name does not change anything and returns the reason.
     *
     * @param rawName the requested player name.
     * @return {@code null} when the account was created, otherwise the translation key of the
     *         reason it was rejected (for the hint line of the account panel).
     */
    public String create(String rawName) {
        String failure = validate(rawName);

        if (failure != null) {
            return failure;
        }

        PhiAccount account = PhiAccount.offline(rawName);
        this.accounts.add(account);
        select(account);
        return null;
    }

    /**
     * Deletes the given account. The current account cannot be deleted, so the list is never empty
     * and {@link #current()} stays valid.
     *
     * @param account the account to delete.
     * @return true when the account was deleted.
     */
    public boolean delete(PhiAccount account) {
        if (account == null || !this.accounts.contains(account) || account.equals(this.current)) {
            return false;
        }

        this.accounts.remove(account);
        write();
        PhiLogger.info("PhiAccountManager - deleted " + account.name());
        return true;
    }

    /**
     * Validates a requested player name: 1-31 characters of letters, digits, underscore or CJK
     * ideographs, and not already taken (names are compared case-sensitively, like the game does).
     *
     * @param rawName the requested player name.
     * @return {@code null} when the name is accepted, otherwise the translation key of the reason
     *         it was rejected.
     */
    public String validate(String rawName) {
        if (rawName == null || rawName.isEmpty()) {
            return ERROR_NAME_EMPTY;
        }

        if (!NAME_PATTERN.matcher(rawName).matches()) {
            return ERROR_NAME_INVALID;
        }

        if (find(rawName) != null) {
            return ERROR_NAME_DUPLICATE;
        }

        return null;
    }

    /**
     * Replaces the session of the client with an offline session of the account. The token is the
     * legacy {@code "0"} (the SoarClient convention): such a session only passes offline servers
     * and singleplayer, online-mode servers reject it during the handshake - which is the point of
     * an offline account.
     *
     * @param account the account to install.
     */
    private void applySession(PhiAccount account) {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            Session session = new Session(account.name(), account.uuid(), "0", "mojang");
            ((IMixinMinecraft) (Object) mc).setSession(session);
        } catch (Throwable t) {
            PhiLogger.error("PhiAccountManager - cannot apply the session of " + account.name());
        }
    }

    /**
     * Seeds the first account from the launcher session without replacing the session (the
     * {@code applied} flag stays {@code false}). A launcher without a name gets the
     * {@link #FALLBACK_NAME}.
     */
    private void seedFromLauncher() {
        Session session = Minecraft.getMinecraft().getSession();
        String name = session.getUsername();
        PhiAccount seed;

        if (name == null || name.trim().isEmpty()) {
            seed = PhiAccount.offline(FALLBACK_NAME);
        } else {
            seed = PhiAccount.fromLauncher(session);
        }

        this.accounts.add(seed);
        this.current = seed;
        this.applied = false;
        write();
        PhiLogger.info("PhiAccountManager - seeded the launcher account " + seed.name());
    }

    /**
     * Reads the persisted accounts. Broken or empty files return {@code false}, so the caller falls
     * back to seeding.
     *
     * @return true when at least one account was read.
     */
    private boolean load() {
        if (!this.configFile.isFile()) {
            return false;
        }

        Properties properties = new Properties();
        Reader reader = null;

        try {
            reader = new InputStreamReader(new FileInputStream(this.configFile), StandardCharsets.UTF_8);
            properties.load(reader);
        } catch (IOException e) {
            PhiLogger.warn("PhiAccountManager - cannot read " + this.configFile.getName());
            return false;
        } finally {
            IoUtils.closeQuietly(reader);
        }

        int count = 0;

        try {
            count = Integer.parseInt(properties.getProperty(KEY_COUNT, "0"));
        } catch (NumberFormatException e) {
            count = 0;
        }

        if (count < 0) {
            count = 0;
        }

        this.accounts.clear();

        // Missing entries are skipped; the write on the next change compacts the indexes.
        for (int i = 0; i < count; i++) {
            String name = properties.getProperty(KEY_NAME + i);

            if (name == null || name.isEmpty()) {
                continue;
            }

            String uuid = properties.getProperty(KEY_UUID + i);

            if (uuid == null || uuid.isEmpty()) {
                uuid = PhiAccount.offlineUuid(name);
            }

            PhiAccountType type = PhiAccountType.fromKey(properties.getProperty(KEY_TYPE + i));
            this.accounts.add(new PhiAccount(name, uuid, type));
        }

        if (this.accounts.isEmpty()) {
            return false;
        }

        this.current = find(properties.getProperty(KEY_CURRENT));

        if (this.current == null) {
            this.current = this.accounts.get(0);
        }

        this.applied = Boolean.parseBoolean(properties.getProperty(KEY_APPLIED, "false"));
        return true;
    }

    /**
     * Persists the account list, the current account and the applied flag.
     */
    private void write() {
        Properties properties = new Properties();
        properties.setProperty(KEY_VERSION, "1");
        properties.setProperty(KEY_COUNT, Integer.toString(this.accounts.size()));
        properties.setProperty(KEY_APPLIED, Boolean.toString(this.applied));

        if (this.current != null) {
            properties.setProperty(KEY_CURRENT, this.current.name());
        }

        for (int i = 0; i < this.accounts.size(); i++) {
            PhiAccount account = this.accounts.get(i);
            properties.setProperty(KEY_NAME + i, account.name());
            properties.setProperty(KEY_UUID + i, account.uuid());
            properties.setProperty(KEY_TYPE + i, account.type().key());
        }

        File parent = this.configFile.getParentFile();

        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        Writer writer = null;

        try {
            writer = new OutputStreamWriter(new FileOutputStream(this.configFile), StandardCharsets.UTF_8);
            properties.store(writer, null);
        } catch (IOException e) {
            PhiLogger.error("PhiAccountManager - cannot write " + this.configFile.getName());
        } finally {
            IoUtils.closeQuietly(writer);
        }
    }
}
