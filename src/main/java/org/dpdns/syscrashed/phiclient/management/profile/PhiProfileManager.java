package org.dpdns.syscrashed.phiclient.management.profile;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.PhiLifecycle;
import org.dpdns.syscrashed.phiclient.i18n.PhiLanguageConfig;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticManager;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;
import org.dpdns.syscrashed.phiclient.management.profile.section.PhiProfileCosmeticsSection;
import org.dpdns.syscrashed.phiclient.management.profile.section.PhiProfileModulesSection;
import org.dpdns.syscrashed.phiclient.management.profile.section.PhiProfileSettingsSection;
import org.dpdns.syscrashed.phiclient.management.settings.PhiUserSettings;
import org.dpdns.syscrashed.phiclient.utils.PhiConfigIO;
import org.dpdns.syscrashed.phiclient.utils.IoUtils;
import org.dpdns.syscrashed.phiclient.utils.PhiPaths;

/**
 * Owns the named Profile library, asynchronous scans/imports and transactional application
 * (package {@code org.dpdns.syscrashed.phiclient.management.profile}).
 *
 * <p>The manager never becomes a second authority for theme, language, module, HUD or cosmetic
 * values. Each Profile section reads and applies through the existing semantic owners.
 * Configuration files are atomically replaced and backed up only for the duration of one
 * client-thread transaction, so a failed apply restores both runtime state and persisted
 * configuration.</p>
 */
public final class PhiProfileManager implements PhiLifecycle {

    /** Status of a loaded Profile relative to the current client snapshot. */
    public enum ProfileStatus {
        NONE,
        ACTIVE,
        MODIFIED
    }

    /**
     * One invalid file discovered while scanning the Profile library.
     */
    public static final class LibraryIssue {

        private final String fileName;
        private final PhiProfileError error;

        private LibraryIssue(String fileName, PhiProfileError error) {
            this.fileName = fileName;
            this.error = error;
        }

        /** @return file name only, never a full local path. */
        public String getFileName() {
            return this.fileName;
        }

        /** @return stable validation error. */
        public PhiProfileError getError() {
            return this.error;
        }
    }

    private static final String LOG_PREFIX = "[Profiles] ";
    private static final String PROFILE_SUFFIX = ".phiprofile";
    private static final String METADATA_FILE = "profiles.properties";
    private static final String KEY_SCHEMA_VERSION = "schemaVersion";
    private static final String KEY_ACTIVE = "activeProfileId";
    private static final int METADATA_SCHEMA_VERSION = 1;

    private enum OperationKind {
        NONE,
        SCAN,
        IMPORT
    }

    private final PhiUserSettings userSettings;
    private final PhiModuleManager moduleManager;
    private final PhiCosmeticManager cosmeticManager;
    private final PhiProfileSettingsSection settingsSection;
    private final PhiProfileModulesSection modulesSection;
    private final PhiProfileCosmeticsSection cosmeticsSection;
    private final PhiProfileCodec codec;
    private final File profilesDir;
    private final File metadataFile;
    private final File languageConfigFile;
    private final ExecutorService worker;

    private volatile long generation;
    private volatile boolean shuttingDown;
    private volatile BackgroundCompletion completion;

    private boolean initialized;
    private boolean operationRunning;
    private OperationKind operationKind = OperationKind.NONE;
    private String activeId;
    private List<PhiProfileDocument> profiles = Collections.emptyList();
    private Map<String, List<String>> profileNotes = Collections.emptyMap();
    private List<LibraryIssue> libraryIssues = Collections.emptyList();
    private PhiProfilePlan pendingImportPlan;
    private PhiProfileError pendingImportError;

    /**
     * Creates the production Profile manager backed by the standard client folders.
     *
     * @param userSettings authoritative settings facade.
     * @param moduleManager authoritative module/HUD manager.
     * @param cosmeticManager authoritative cosmetic manager.
     */
    public PhiProfileManager(PhiUserSettings userSettings, PhiModuleManager moduleManager,
                             PhiCosmeticManager cosmeticManager) {
        this(userSettings, moduleManager, cosmeticManager, PhiPaths.profilesDir(),
                PhiPaths.configFile(METADATA_FILE), PhiLanguageConfig.getConfigFile(),
                new PhiProfileCodec());
    }

    /**
     * Creates a Profile manager with explicit files, primarily for isolated checks.
     *
     * @param userSettings       settings facade.
     * @param moduleManager      module manager.
     * @param cosmeticManager    cosmetic manager.
     * @param profilesDir        Profile library directory.
     * @param metadataFile       active-id metadata file.
     * @param languageConfigFile language config file used for transaction rollback.
     * @param codec              strict Profile codec.
     */
    public PhiProfileManager(PhiUserSettings userSettings, PhiModuleManager moduleManager,
                             PhiCosmeticManager cosmeticManager, File profilesDir,
                             File metadataFile, File languageConfigFile,
                             PhiProfileCodec codec) {
        if (userSettings == null || moduleManager == null || cosmeticManager == null
                || profilesDir == null || metadataFile == null || languageConfigFile == null
                || codec == null) {
            throw new IllegalArgumentException("Profile manager dependencies must not be null.");
        }
        this.userSettings = userSettings;
        this.moduleManager = moduleManager;
        this.cosmeticManager = cosmeticManager;
        this.settingsSection = new PhiProfileSettingsSection(userSettings);
        this.modulesSection = new PhiProfileModulesSection(moduleManager);
        this.cosmeticsSection = new PhiProfileCosmeticsSection(cosmeticManager);
        this.codec = codec;
        this.profilesDir = profilesDir.getAbsoluteFile();
        this.metadataFile = metadataFile.getAbsoluteFile();
        this.languageConfigFile = languageConfigFile.getAbsoluteFile();
        this.worker = Executors.newSingleThreadExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "PhiProfileWorker");
                thread.setDaemon(true);
                return thread;
            }
        });
    }

    @Override
    public void init() {
        if (this.initialized) {
            return;
        }
        this.initialized = true;
        this.activeId = loadMetadata();
        PhiLogger.info(LOG_PREFIX + "initialized with active profile "
                + (this.activeId != null ? this.activeId : "none") + ".");
    }

    @Override
    public void shutdown() {
        if (!this.initialized) {
            return;
        }
        this.initialized = false;
        this.shuttingDown = true;
        this.generation++;
        this.operationRunning = false;
        this.operationKind = OperationKind.NONE;
        this.worker.shutdownNow();
    }

    /** @return immutable cached Profile documents sorted by display name and id. */
    public List<PhiProfileDocument> profiles() {
        return this.profiles;
    }

    /** @return invalid files found by the last library scan. */
    public List<LibraryIssue> libraryIssues() {
        return this.libraryIssues;
    }

    /** @return currently active Profile id, or {@code null}. */
    public String activeProfileId() {
        return this.activeId;
    }

    /** @return true while a background scan or import is running. */
    public boolean isBusy() {
        return this.operationRunning;
    }

    /**
     * @param profileId stable Profile id.
     * @return the cached document, or {@code null}.
     */
    public PhiProfileDocument findProfile(String profileId) {
        if (profileId == null) {
            return null;
        }
        for (PhiProfileDocument profile : this.profiles) {
            if (profile.getManifest().getProfileId().equals(profileId)) {
                return profile;
            }
        }
        return null;
    }

    /**
     * Computes Active/Modified against the live authoritative snapshot. Callers throttle this from
     * the Profile page; the manager does not read any file here.
     *
     * @param profileId stable Profile id.
     * @return current relationship of the Profile to the live snapshot.
     */
    public ProfileStatus statusOf(String profileId) {
        if (profileId == null || this.activeId == null || !this.activeId.equals(profileId)) {
            return ProfileStatus.NONE;
        }
        PhiProfileDocument profile = findProfile(profileId);
        if (profile == null) {
            return ProfileStatus.NONE;
        }
        return profile.getSnapshot().equals(captureCurrentSnapshot())
                ? ProfileStatus.ACTIVE : ProfileStatus.MODIFIED;
    }

    /**
     * Computes the status of every loaded Profile from one live snapshot. This keeps periodic list
     * refreshes linear in Profile count without capturing the global settings/module state once per
     * row.
     *
     * @return current statuses keyed by Profile id.
     */
    public Map<String, ProfileStatus> statuses() {
        Map<String, ProfileStatus> result = new LinkedHashMap<String, ProfileStatus>();
        PhiProfileSnapshot current = captureCurrentSnapshot();
        for (PhiProfileDocument profile : this.profiles) {
            String id = profile.getManifest().getProfileId();
            ProfileStatus status = ProfileStatus.NONE;
            if (this.activeId != null && this.activeId.equals(id)) {
                status = profile.getSnapshot().equals(current)
                        ? ProfileStatus.ACTIVE : ProfileStatus.MODIFIED;
            }
            result.put(id, status);
        }
        return result;
    }

    /**
     * Starts a background scan of the Profile directory.
     *
     * @return true when the scan was started.
     */
    public boolean startLibraryRefresh() {
        if (!this.initialized || this.shuttingDown || this.operationRunning) {
            return false;
        }
        final long jobGeneration = beginOperation(OperationKind.SCAN);
        final PhiProfileSchema schema = this.captureSchema();
        try {
            this.worker.execute(new Runnable() {
                @Override
                public void run() {
                    scanLibrary(jobGeneration, schema);
                }
            });
            return true;
        } catch (RuntimeException exception) {
            clearOperation(jobGeneration);
            return false;
        }
    }

    /**
     * Starts validating an external Profile file on the background worker.
     *
     * @param source the selected file.
     * @return success when validation started, otherwise an operation failure.
     */
    public PhiProfileOperationResult startImport(File source) {
        if (!this.initialized || this.shuttingDown || this.operationRunning) {
            return PhiProfileOperationResult.failure(PhiProfileError.OPERATION_BUSY);
        }
        if (source == null || !source.isFile()) {
            return PhiProfileOperationResult.failure(PhiProfileError.NOT_FOUND);
        }

        final long jobGeneration = beginOperation(OperationKind.IMPORT);
        final PhiProfileSchema schema = this.captureSchema();
        final PhiProfileSnapshot base = captureCurrentSnapshot();
        final File sourceFile = source.getAbsoluteFile();
        this.pendingImportPlan = null;
        this.pendingImportError = null;

        try {
            this.worker.execute(new Runnable() {
                @Override
                public void run() {
                    validateImport(jobGeneration, schema, base, sourceFile);
                }
            });
            return PhiProfileOperationResult.success();
        } catch (RuntimeException exception) {
            clearOperation(jobGeneration);
            return PhiProfileOperationResult.failure(PhiProfileError.WRITE_FAILED);
        }
    }

    /**
     * Cancels the current import. Late worker results are discarded by their generation.
     */
    public void cancelImport() {
        if (this.operationKind == OperationKind.IMPORT) {
            this.generation++;
            this.operationRunning = false;
            this.operationKind = OperationKind.NONE;
            this.completion = null;
            this.pendingImportPlan = null;
            this.pendingImportError = null;
        }
    }

    /**
     * Installs a completed background result. Must be called on the client thread from the Profile
     * page's draw/poll path.
     */
    public void pollBackground() {
        BackgroundCompletion result = this.completion;
        if (!this.operationRunning || result == null
                || result.generation != this.generation) {
            return;
        }

        this.completion = null;
        this.operationRunning = false;
        this.operationKind = OperationKind.NONE;

        if (result.kind == OperationKind.SCAN) {
            this.profiles = Collections.unmodifiableList(
                    new ArrayList<PhiProfileDocument>(result.profiles));
            this.profileNotes = result.notes != null
                    ? result.notes : Collections.<String, List<String>>emptyMap();
            this.libraryIssues = Collections.unmodifiableList(
                    new ArrayList<LibraryIssue>(result.issues));
            if (this.activeId != null && findProfile(this.activeId) == null) {
                this.activeId = null;
                saveMetadata();
            }
            return;
        }

        if (result.kind == OperationKind.IMPORT) {
            this.pendingImportError = result.error;
            this.pendingImportPlan = result.importPlan;
        }
    }

    /** @return a newly completed import plan, or {@code null}. */
    public PhiProfilePlan takeImportPlan() {
        PhiProfilePlan plan = this.pendingImportPlan;
        this.pendingImportPlan = null;
        return plan;
    }

    /** @return a newly completed import error, or {@code null}. */
    public PhiProfileError takeImportError() {
        PhiProfileError error = this.pendingImportError;
        this.pendingImportError = null;
        return error;
    }

    /**
     * Creates and persists a Profile from the current complete settings/module/HUD snapshot.
     *
     * @param name        display name.
     * @param description optional description.
     * @return operation result carrying the created document.
     */
    public PhiProfileOperationResult createProfile(String name, String description) {
        if (this.operationRunning) {
            return PhiProfileOperationResult.failure(PhiProfileError.OPERATION_BUSY);
        }
        try {
            String normalizedName = PhiProfileManifest.normalizeName(name);
            if (hasDuplicateName(normalizedName, null)) {
                return PhiProfileOperationResult.failure(PhiProfileError.DUPLICATE_NAME);
            }
            PhiProfileManifest manifest = PhiProfileManifest.create(name, description,
                    PhiClient.VERSION, PhiClient.VERSION);
            PhiProfileDocument document =
                    new PhiProfileDocument(manifest, captureCurrentSnapshot());
            byte[] encoded = this.codec.encodeBytes(document);
            File target = profileFile(manifest.getProfileId());
            PhiProfileDocument stored = decodeStored(target, encoded,
                    new ArrayList<String>());
            if (!writeAtomic(target, encoded)) {
                return PhiProfileOperationResult.failure(PhiProfileError.WRITE_FAILED);
            }

            String previousActive = this.activeId;
            this.activeId = manifest.getProfileId();
            if (!saveMetadata()) {
                this.activeId = previousActive;
                deleteQuietly(target);
                return PhiProfileOperationResult.failure(PhiProfileError.WRITE_FAILED);
            }

            insertOrReplace(stored, Collections.<String>emptyList());
            return PhiProfileOperationResult.success(stored);
        } catch (PhiProfileException exception) {
            return PhiProfileOperationResult.failure(exception.getError());
        }
    }

    /**
     * Renames a local Profile and updates its description without changing its id or snapshot.
     *
     * @param profileId   stable Profile id.
     * @param name        new display name.
     * @param description new optional description.
     * @return operation result carrying the renamed document.
     */
    public PhiProfileOperationResult renameProfile(String profileId, String name,
                                                    String description) {
        if (this.operationRunning) {
            return PhiProfileOperationResult.failure(PhiProfileError.OPERATION_BUSY);
        }
        PhiProfileDocument existing = findProfile(profileId);
        if (existing == null) {
            return PhiProfileOperationResult.failure(PhiProfileError.NOT_FOUND);
        }
        try {
            String normalizedName = PhiProfileManifest.normalizeName(name);
            if (hasDuplicateName(normalizedName, profileId)) {
                return PhiProfileOperationResult.failure(PhiProfileError.DUPLICATE_NAME);
            }
            PhiProfileManifest renamed = existing.getManifest()
                    .withNameAndDescription(name, description);
            renamed = requireCosmeticsMinimumVersion(renamed);
            PhiProfileDocument candidate =
                    new PhiProfileDocument(renamed, existing.getSnapshot());
            byte[] encoded = this.codec.encodeBytes(candidate);
            File target = profileFile(profileId);
            PhiProfileDocument stored = decodeStored(target, encoded,
                    notesFor(profileId));
            if (!writeAtomic(target, encoded)) {
                return PhiProfileOperationResult.failure(PhiProfileError.WRITE_FAILED);
            }
            insertOrReplace(stored, notesFor(profileId));
            return PhiProfileOperationResult.success(stored);
        } catch (PhiProfileException exception) {
            return PhiProfileOperationResult.failure(exception.getError());
        }
    }

    /**
     * Deletes one non-special library file. Current live settings are never changed.
     *
     * @param profileId stable Profile id.
     * @return operation result.
     */
    public PhiProfileOperationResult deleteProfile(String profileId) {
        if (this.operationRunning) {
            return PhiProfileOperationResult.failure(PhiProfileError.OPERATION_BUSY);
        }
        PhiProfileDocument existing = findProfile(profileId);
        if (existing == null) {
            return PhiProfileOperationResult.failure(PhiProfileError.NOT_FOUND);
        }

        File target;
        try {
            target = profileFile(profileId);
        } catch (PhiProfileException exception) {
            return PhiProfileOperationResult.failure(exception.getError());
        }
        FileBackup targetBackup = FileBackup.capture(target);
        FileBackup metadataBackup = FileBackup.capture(this.metadataFile);
        if (!targetBackup.isValid() || !metadataBackup.isValid()) {
            return PhiProfileOperationResult.failure(PhiProfileError.WRITE_FAILED);
        }
        String previousActive = this.activeId;
        try {
            Files.deleteIfExists(target.toPath());
        } catch (IOException exception) {
            return PhiProfileOperationResult.failure(PhiProfileError.DELETE_FAILED);
        }

        if (profileId.equals(this.activeId)) {
            this.activeId = null;
            if (!saveMetadata()) {
                this.activeId = previousActive;
                targetBackup.restore();
                metadataBackup.restore();
                return PhiProfileOperationResult.failure(PhiProfileError.WRITE_FAILED);
            }
        }

        removeCached(profileId);
        return PhiProfileOperationResult.success();
    }

    /**
     * Encodes and atomically writes one cached Profile to a user-selected export target.
     *
     * @param profileId stable Profile id.
     * @param target    destination chosen by the user.
     * @return operation result carrying the exported document.
     */
    public PhiProfileOperationResult exportProfile(String profileId, File target) {
        if (target == null) {
            return PhiProfileOperationResult.cancelled();
        }
        PhiProfileDocument document = findProfile(profileId);
        if (document == null) {
            return PhiProfileOperationResult.failure(PhiProfileError.NOT_FOUND);
        }
        try {
            document = requireCosmeticsMinimumVersion(document);
            byte[] encoded = this.codec.encodeBytes(document);
            if (!writeAtomic(target, encoded)) {
                return PhiProfileOperationResult.failure(PhiProfileError.WRITE_FAILED);
            }
            return PhiProfileOperationResult.success(document);
        } catch (PhiProfileException exception) {
            return PhiProfileOperationResult.failure(exception.getError());
        }
    }

    /**
     * Builds a complete apply plan and semantic diff for a cached local Profile.
     *
     * @param profileId stable Profile id.
     * @return the apply plan.
     * @throws PhiProfileException when the Profile does not exist or no longer resolves.
     */
    public PhiProfilePlan prepareApply(String profileId) throws PhiProfileException {
        PhiProfileDocument document = findProfile(profileId);
        if (document == null) {
            throw new PhiProfileException(PhiProfileError.NOT_FOUND);
        }
        PhiProfileSnapshot current = captureCurrentSnapshot();
        List<String> preserved = preservedModules(current, document.getSnapshot());
        List<String> notes = notesFor(profileId);
        PhiProfileSnapshot candidate = resolve(current, document.getSnapshot());
        return new PhiProfilePlan(false, null, document, current, candidate,
                PhiProfileDiff.between(current, candidate, this.captureSchema()),
                ignoredItems(notes), preserved, notes);
    }

    /**
     * Applies one previously prepared local or imported plan on the client thread.
     *
     * @param plan the confirmed plan.
     * @return detailed apply/rollback result.
     */
    public PhiProfileApplicationResult apply(PhiProfilePlan plan) {
        if (!this.initialized || this.shuttingDown || this.operationRunning) {
            return PhiProfileApplicationResult.failure(PhiProfileError.OPERATION_BUSY, false);
        }
        if (plan == null || !isCompleteAgainstCurrent(plan.getCandidate(), plan.getBase())) {
            return PhiProfileApplicationResult.failure(PhiProfileError.INVALID_FORMAT, false);
        }

        String targetId = plan.getDocument().getManifest().getProfileId();
        if (plan.isImportOperation()
                && hasDuplicateName(plan.getDocument().getManifest().getName(), targetId)) {
            return PhiProfileApplicationResult.failure(PhiProfileError.DUPLICATE_NAME, false);
        }

        PhiProfileSnapshot before = captureCurrentSnapshot();
        File profileTarget;
        try {
            profileTarget = profileFile(targetId);
        } catch (PhiProfileException exception) {
            return PhiProfileApplicationResult.failure(exception.getError(), false);
        }
        List<FileBackup> backups = new ArrayList<FileBackup>();
        backups.add(FileBackup.capture(this.userSettings.getThemeConfigFile()));
        backups.add(FileBackup.capture(this.languageConfigFile));
        backups.add(FileBackup.capture(this.moduleManager.getConfigFile()));
        backups.add(FileBackup.capture(this.cosmeticManager.getConfigFile()));
        backups.add(FileBackup.capture(this.metadataFile));
        if (plan.isImportOperation()) {
            backups.add(FileBackup.capture(profileTarget));
        }
        if (!allBackupsValid(backups)) {
            return PhiProfileApplicationResult.failure(PhiProfileError.WRITE_FAILED, false);
        }

        String previousActive = this.activeId;
        PhiProfileDocument storedImport = null;

        try {
            PhiProfileError runtimeError = applyRuntime(plan.getCandidate());
            if (runtimeError != null) {
                boolean restored = restoreRuntimeChecked(before);
                return PhiProfileApplicationResult.failure(
                        restored ? runtimeError
                                : PhiProfileError.ROLLBACK_FAILED, !restored);
            }

            PhiProfileSnapshot after = captureCurrentSnapshot();
            if (!after.equals(plan.getCandidate())) {
                boolean restored = restoreRuntimeChecked(before);
                return PhiProfileApplicationResult.failure(
                        restored ? PhiProfileError.INVALID_MODULE
                                : PhiProfileError.ROLLBACK_FAILED, !restored);
            }

            boolean persisted = true;
            if (plan.getCandidate().getSettings().getTheme()
                    != before.getSettings().getTheme()) {
                persisted = this.settingsSection.persistTheme();
            }
            if (persisted && plan.getCandidate().getSettings().getLanguage()
                    != before.getSettings().getLanguage()) {
                persisted = this.settingsSection.persistLanguage();
            }
            if (persisted && (!plan.getCandidate().getModules().equals(before.getModules())
                    || plan.getCandidate().getSettings().isHudRoundedCorners()
                    != before.getSettings().isHudRoundedCorners())) {
                persisted = this.modulesSection.persist();
            }
            if (persisted && !plan.getCandidate().getCosmetics()
                    .equals(before.getCosmetics())) {
                persisted = this.cosmeticsSection.persist();
            }

            if (persisted && plan.isImportOperation()) {
                PhiProfileDocument resolved = requireCosmeticsMinimumVersion(
                        plan.getDocument().withSnapshot(plan.getCandidate()));
                byte[] bytes = this.codec.encodeBytes(resolved);
                persisted = writeAtomic(profileTarget, bytes);
                if (persisted) {
                    storedImport = decodeStored(profileTarget, bytes,
                            Collections.<String>emptyList());
                }
            }

            if (persisted) {
                this.activeId = targetId;
                persisted = saveMetadata();
            }

            if (!persisted) {
                this.activeId = previousActive;
                boolean runtimeRestored = restoreRuntimeChecked(before);
                boolean filesRestored = restoreFiles(backups);
                boolean rollbackOk = runtimeRestored && filesRestored;
                return PhiProfileApplicationResult.failure(
                        rollbackOk ? PhiProfileError.WRITE_FAILED
                                : PhiProfileError.ROLLBACK_FAILED, !rollbackOk);
            }

            if (storedImport != null) {
                insertOrReplace(storedImport, Collections.<String>emptyList());
            }
            return PhiProfileApplicationResult.success(plan);
        } catch (PhiProfileException exception) {
            this.activeId = previousActive;
            boolean runtimeRestored = restoreRuntimeChecked(before);
            boolean filesRestored = restoreFiles(backups);
            boolean rollbackOk = runtimeRestored && filesRestored;
            return PhiProfileApplicationResult.failure(
                    rollbackOk ? exception.getError() : PhiProfileError.ROLLBACK_FAILED,
                    !rollbackOk);
        } catch (RuntimeException exception) {
            this.activeId = previousActive;
            boolean runtimeRestored = restoreRuntimeChecked(before);
            boolean filesRestored = restoreFiles(backups);
            boolean rollbackOk = runtimeRestored && filesRestored;
            PhiLogger.error(LOG_PREFIX + "profile apply failed", exception);
            return PhiProfileApplicationResult.failure(
                    rollbackOk ? PhiProfileError.WRITE_FAILED
                            : PhiProfileError.ROLLBACK_FAILED, !rollbackOk);
        }
    }

    private long beginOperation(OperationKind kind) {
        this.operationRunning = true;
        this.operationKind = kind;
        this.completion = null;
        return ++this.generation;
    }

    private void clearOperation(long jobGeneration) {
        if (this.generation == jobGeneration) {
            this.operationRunning = false;
            this.operationKind = OperationKind.NONE;
        }
    }

    private void scanLibrary(long jobGeneration, PhiProfileSchema schema) {
        List<PhiProfileDocument> scanned = new ArrayList<PhiProfileDocument>();
        Map<String, List<String>> notes = new LinkedHashMap<String, List<String>>();
        List<LibraryIssue> issues = new ArrayList<LibraryIssue>();

        File[] files = this.profilesDir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (!file.isFile() || !file.getName().endsWith(PROFILE_SUFFIX)) {
                    continue;
                }
                try {
                    byte[] bytes = readBounded(file, PhiProfileCodec.MAX_FILE_BYTES);
                    List<String> fileNotes = new ArrayList<String>();
                    PhiProfileDocument document = this.codec.decode(bytes, schema, fileNotes);
                    String expectedName =
                            document.getManifest().getProfileId() + PROFILE_SUFFIX;
                    if (!file.getName().equals(expectedName)) {
                        throw new PhiProfileException(PhiProfileError.INVALID_PROFILE_ID);
                    }
                    scanned.add(document);
                    notes.put(document.getManifest().getProfileId(),
                            Collections.unmodifiableList(fileNotes));
                } catch (PhiProfileException exception) {
                    issues.add(new LibraryIssue(file.getName(), exception.getError()));
                }
            }
        }

        Collections.sort(scanned, new Comparator<PhiProfileDocument>() {
            @Override
            public int compare(PhiProfileDocument left, PhiProfileDocument right) {
                int byName = left.getManifest().getName().toLowerCase(Locale.ROOT)
                        .compareTo(right.getManifest().getName().toLowerCase(Locale.ROOT));
                return byName != 0 ? byName : left.getManifest().getProfileId()
                        .compareTo(right.getManifest().getProfileId());
            }
        });
        publish(new BackgroundCompletion(jobGeneration, OperationKind.SCAN, scanned, notes,
                issues, null, null));
    }

    private void validateImport(long jobGeneration, PhiProfileSchema schema,
                                PhiProfileSnapshot base, File source) {
        try {
            byte[] bytes = readBounded(source, PhiProfileCodec.MAX_FILE_BYTES);
            List<String> notes = new ArrayList<String>();
            PhiProfileDocument document = this.codec.decode(bytes, schema, notes);
            PhiProfileSnapshot candidate = resolve(base, document.getSnapshot());
            List<String> preserved = preservedModules(base, document.getSnapshot());
            PhiProfilePlan plan = new PhiProfilePlan(true, source, document, base, candidate,
                    PhiProfileDiff.between(base, candidate, schema), ignoredItems(notes),
                    preserved, notes);
            publish(new BackgroundCompletion(jobGeneration, OperationKind.IMPORT, null, null,
                    null, plan, null));
        } catch (PhiProfileException exception) {
            publish(new BackgroundCompletion(jobGeneration, OperationKind.IMPORT, null, null,
                    null, null, exception.getError()));
        } catch (RuntimeException exception) {
            publish(new BackgroundCompletion(jobGeneration, OperationKind.IMPORT, null, null,
                    null, null, PhiProfileError.INVALID_FORMAT));
        }
    }

    private void publish(BackgroundCompletion result) {
        if (!this.shuttingDown && this.generation == result.generation) {
            this.completion = result;
        }
    }

    private PhiProfileSchema captureSchema() {
        return PhiProfileSchema.capture(this.moduleManager,
                this.cosmeticManager.getCatalog());
    }

    private static PhiProfileDocument requireCosmeticsMinimumVersion(PhiProfileDocument document)
            throws PhiProfileException {
        PhiProfileManifest manifest = requireCosmeticsMinimumVersion(document.getManifest());
        return manifest == document.getManifest() ? document
                : new PhiProfileDocument(manifest, document.getSnapshot());
    }

    private static PhiProfileManifest requireCosmeticsMinimumVersion(PhiProfileManifest manifest)
            throws PhiProfileException {
        if (PhiProfileManifest.compareVersions(manifest.getMinimumClientVersion(),
                PhiProfileCodec.COSMETICS_MINIMUM_CLIENT_VERSION) >= 0) {
            return manifest;
        }
        return manifest.withMinimumClientVersion(
                PhiProfileCodec.COSMETICS_MINIMUM_CLIENT_VERSION);
    }

    private PhiProfileSnapshot captureCurrentSnapshot() {
        return new PhiProfileSnapshot(this.settingsSection.capture(),
                this.modulesSection.capture(), this.cosmeticsSection.capture());
    }

    private PhiProfileSnapshot resolve(PhiProfileSnapshot base, PhiProfileSnapshot profile) {
        Map<String, PhiProfileSnapshot.ModuleState> modules =
                new LinkedHashMap<String, PhiProfileSnapshot.ModuleState>();
        for (Map.Entry<String, PhiProfileSnapshot.ModuleState> entry
                : base.getModules().entrySet()) {
            PhiProfileSnapshot.ModuleState override = profile.getModule(entry.getKey());
            modules.put(entry.getKey(), override != null ? override : entry.getValue());
        }
        return new PhiProfileSnapshot(profile.getSettings(), modules, profile.getCosmetics());
    }

    private static List<String> preservedModules(PhiProfileSnapshot base,
                                                  PhiProfileSnapshot profile) {
        List<String> preserved = new ArrayList<String>();
        for (String moduleId : base.getModules().keySet()) {
            if (profile.getModule(moduleId) == null) {
                preserved.add(moduleId);
            }
        }
        return preserved;
    }

    private static List<String> ignoredItems(List<String> notes) {
        List<String> ignored = new ArrayList<String>();
        for (String note : notes) {
            if (note.startsWith("unknown_") || note.startsWith("ignored_")) {
                ignored.add(note);
            }
        }
        return ignored;
    }

    private boolean isCompleteAgainstCurrent(PhiProfileSnapshot candidate,
                                             PhiProfileSnapshot base) {
        if (candidate == null || base == null) {
            return false;
        }
        PhiProfileSnapshot current = captureCurrentSnapshot();
        if (!base.equals(current)) {
            return false;
        }
        if (!candidate.getModules().keySet().equals(current.getModules().keySet())) {
            return false;
        }
        for (Map.Entry<String, PhiProfileSnapshot.ModuleState> entry
                : candidate.getModules().entrySet()) {
            PhiProfileSnapshot.ModuleState state = entry.getValue();
            PhiProfileSnapshot.ModuleState currentState = current.getModule(entry.getKey());
            if (state == null || !state.getSettings().keySet()
                    .equals(currentState.getSettings().keySet())) {
                return false;
            }
        }
        return true;
    }

    private PhiProfileError applyRuntime(PhiProfileSnapshot target) {
        if (!this.settingsSection.apply(target.getSettings(), true, true)) {
            return PhiProfileError.INVALID_SETTINGS;
        }
        if (!this.modulesSection.apply(target.getModules())) {
            return PhiProfileError.INVALID_MODULE;
        }
        if (!this.cosmeticsSection.apply(target.getCosmetics())) {
            return PhiProfileError.INVALID_COSMETICS;
        }
        return null;
    }

    private void restoreRuntime(PhiProfileSnapshot before) {
        this.settingsSection.apply(before.getSettings(), false, true);
        this.modulesSection.apply(before.getModules());
        this.cosmeticsSection.apply(before.getCosmetics());
    }

    private boolean restoreRuntimeChecked(PhiProfileSnapshot before) {
        try {
            restoreRuntime(before);
            return captureCurrentSnapshot().equals(before);
        } catch (RuntimeException exception) {
            PhiLogger.error(LOG_PREFIX + "runtime rollback failed", exception);
            return false;
        }
    }

    private static boolean restoreFiles(List<FileBackup> backups) {
        boolean restored = true;
        for (FileBackup backup : backups) {
            if (!backup.restore()) {
                restored = false;
            }
        }
        return restored;
    }

    private static boolean allBackupsValid(List<FileBackup> backups) {
        for (FileBackup backup : backups) {
            if (!backup.isValid()) {
                return false;
            }
        }
        return true;
    }

    private PhiProfileDocument decodeStored(File file, byte[] bytes, List<String> notes)
            throws PhiProfileException {
        PhiProfileSchema schema = this.captureSchema();
        PhiProfileDocument document = this.codec.decode(bytes, schema, notes);
        if (!file.getName().equals(document.getManifest().getProfileId() + PROFILE_SUFFIX)) {
            throw new PhiProfileException(PhiProfileError.INVALID_PROFILE_ID);
        }
        return document;
    }

    private void insertOrReplace(PhiProfileDocument document, List<String> notes) {
        List<PhiProfileDocument> updated = new ArrayList<PhiProfileDocument>(this.profiles);
        boolean replaced = false;
        for (int index = 0; index < updated.size(); index++) {
            if (updated.get(index).getManifest().getProfileId()
                    .equals(document.getManifest().getProfileId())) {
                updated.set(index, document);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            updated.add(document);
        }
        Collections.sort(updated, new Comparator<PhiProfileDocument>() {
            @Override
            public int compare(PhiProfileDocument left, PhiProfileDocument right) {
                int byName = left.getManifest().getName().toLowerCase(Locale.ROOT)
                        .compareTo(right.getManifest().getName().toLowerCase(Locale.ROOT));
                return byName != 0 ? byName : left.getManifest().getProfileId()
                        .compareTo(right.getManifest().getProfileId());
            }
        });
        this.profiles = Collections.unmodifiableList(updated);
        Map<String, List<String>> updatedNotes =
                new LinkedHashMap<String, List<String>>(this.profileNotes);
        updatedNotes.put(document.getManifest().getProfileId(),
                Collections.unmodifiableList(new ArrayList<String>(notes)));
        this.profileNotes = Collections.unmodifiableMap(updatedNotes);
    }

    private void removeCached(String profileId) {
        List<PhiProfileDocument> updated = new ArrayList<PhiProfileDocument>(this.profiles);
        for (int index = updated.size() - 1; index >= 0; index--) {
            if (updated.get(index).getManifest().getProfileId().equals(profileId)) {
                updated.remove(index);
            }
        }
        this.profiles = Collections.unmodifiableList(updated);
        Map<String, List<String>> updatedNotes =
                new LinkedHashMap<String, List<String>>(this.profileNotes);
        updatedNotes.remove(profileId);
        this.profileNotes = Collections.unmodifiableMap(updatedNotes);
    }

    private List<String> notesFor(String profileId) {
        List<String> notes = this.profileNotes.get(profileId);
        return notes != null ? notes : Collections.<String>emptyList();
    }

    private boolean hasDuplicateName(String name, String allowedProfileId) {
        String normalized = name != null ? name.toLowerCase(Locale.ROOT) : "";
        for (PhiProfileDocument profile : this.profiles) {
            if (allowedProfileId != null
                    && allowedProfileId.equals(profile.getManifest().getProfileId())) {
                continue;
            }
            if (profile.getManifest().getName().toLowerCase(Locale.ROOT).equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    private File profileFile(String profileId) throws PhiProfileException {
        PhiProfileManifest.canonicalProfileId(profileId);
        return new File(this.profilesDir, profileId + PROFILE_SUFFIX);
    }

    private String loadMetadata() {
        if (!this.metadataFile.isFile()) {
            return null;
        }
        try {
            Properties properties = PhiConfigIO.readPropertiesOrNull(this.metadataFile,
                    LOG_PREFIX);
            if (properties == null) {
                return null;
            }
            String rawId = properties.getProperty(KEY_ACTIVE);
            if (rawId == null || rawId.trim().isEmpty()) {
                return null;
            }
            return PhiProfileManifest.canonicalProfileId(rawId.trim());
        } catch (Exception exception) {
            PhiLogger.warn(LOG_PREFIX + "could not read profiles.properties; active id reset");
            return null;
        }
    }

    private boolean saveMetadata() {
        StringBuilder builder = new StringBuilder();
        builder.append("# PhiClient profile metadata\n");
        builder.append("schemaVersion=").append(METADATA_SCHEMA_VERSION).append('\n');
        if (this.activeId != null) {
            builder.append("activeProfileId=").append(this.activeId).append('\n');
        }
        return writeAtomic(this.metadataFile,
                builder.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] readBounded(File file, int limit) throws PhiProfileException {
        long length = file.length();
        if (length > limit) {
            throw new PhiProfileException(PhiProfileError.FILE_TOO_LARGE);
        }
        InputStream input = null;
        try {
            input = Files.newInputStream(file.toPath());
            java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream(
                    Math.min(Math.max(32, (int) Math.min(length, 8192L)), 8192));
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) >= 0) {
                if (read == 0) {
                    continue;
                }
                total += read;
                if (total > limit) {
                    throw new PhiProfileException(PhiProfileError.FILE_TOO_LARGE);
                }
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        } catch (PhiProfileException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new PhiProfileException(PhiProfileError.INVALID_FORMAT);
        } catch (OutOfMemoryError error) {
            throw new PhiProfileException(PhiProfileError.FILE_TOO_LARGE);
        } finally {
            IoUtils.closeQuietly(input);
        }
    }

    private static boolean writeAtomic(File target, byte[] bytes) {
        return PhiConfigIO.writeBytesAtomic(target, bytes, LOG_PREFIX);
    }

    private static void deleteQuietly(File file) {
        if (file != null) {
            try {
                Files.deleteIfExists(file.toPath());
            } catch (IOException ignored) {
                // Best effort cleanup after a failed metadata commit.
            }
        }
    }

    /**
     * Immutable result published by the background worker.
     */
    private static final class BackgroundCompletion {

        private final long generation;
        private final OperationKind kind;
        private final List<PhiProfileDocument> profiles;
        private final Map<String, List<String>> notes;
        private final List<LibraryIssue> issues;
        private final PhiProfilePlan importPlan;
        private final PhiProfileError error;

        private BackgroundCompletion(long generation, OperationKind kind,
                                     List<PhiProfileDocument> profiles,
                                     Map<String, List<String>> notes,
                                     List<LibraryIssue> issues,
                                     PhiProfilePlan importPlan, PhiProfileError error) {
            this.generation = generation;
            this.kind = kind;
            this.profiles = profiles;
            this.notes = notes;
            this.issues = issues;
            this.importPlan = importPlan;
            this.error = error;
        }
    }

    /**
     * In-memory byte backup used to compensate a partially committed multi-file transaction.
     */
    private static final class FileBackup {

        private final File file;
        private final boolean existed;
        private final byte[] bytes;
        private final boolean valid;

        private FileBackup(File file, boolean existed, byte[] bytes, boolean valid) {
            this.file = file;
            this.existed = existed;
            this.bytes = bytes;
            this.valid = valid;
        }

        private static FileBackup capture(File file) {
            try {
                if (file != null && file.isFile()) {
                    return new FileBackup(file.getAbsoluteFile(), true,
                            Files.readAllBytes(file.toPath()), true);
                }
                return new FileBackup(file != null ? file.getAbsoluteFile() : null,
                        false, null, file != null);
            } catch (IOException exception) {
                return new FileBackup(file != null ? file.getAbsoluteFile() : null,
                        false, null, false);
            }
        }

        private boolean isValid() {
            return this.valid;
        }

        private boolean restore() {
            if (!this.valid || this.file == null) {
                return false;
            }
            if (this.existed) {
                return writeAtomic(this.file, this.bytes);
            }
            try {
                Files.deleteIfExists(this.file.toPath());
                return true;
            } catch (IOException exception) {
                return false;
            }
        }
    }
}
