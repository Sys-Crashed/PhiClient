package org.dpdns.syscrashed.phiclient.management.module;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.PhiLifecycle;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.event.EventManager;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorX;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorY;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudCatalog;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudPlacement;
import org.dpdns.syscrashed.phiclient.management.module.impl.ArmorStatusModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.CpsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.FpsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.FullbrightModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.KeyStrokeModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.MotionBlurModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.OldAnimationsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.PingModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.ServerIpModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.ZoomModule;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting;

/**
 * Owns module registration, configuration, setting updates and lifecycle transitions (package
 * {@code org.dpdns.syscrashed.phiclient.management.module}).
 *
 * <p>Modules are registered in stable explicit order. Enabling performs module preparation, event
 * registration and only then exposes the enabled state; disabling unregisters events, cleans up
 * transient state and always returns to disabled. Failures are isolated and rolled back.</p>
 */
public final class PhiModuleManager implements PhiLifecycle {

    private static final String LOG_PREFIX = "[Modules] ";
    private static final String KEY_MODULE_PREFIX = "module.";
    private static final String KEY_MODULE_SUFFIX = ".enabled";
    private static final String KEY_SETTING_PREFIX = "setting.";
    private static final String KEY_HUD_PREFIX = "hud.";
    private static final String KEY_HUD_CENTER_X_SUFFIX = ".centerX";
    private static final String KEY_HUD_CENTER_Y_SUFFIX = ".centerY";
    private static final String KEY_HUD_ANCHOR_X_SUFFIX = ".anchorX";
    private static final String KEY_HUD_ANCHOR_Y_SUFFIX = ".anchorY";
    private static final String KEY_HUD_SCALE_SUFFIX = ".scale";
    private static final String KEY_HUD_ROUNDED_CORNERS = "hud.roundedCorners";
    private static final int LEGACY_HUD_SCALE_SCHEMA_VERSION = 1;
    /** Schema-v1 persisted scale conversion only; never used by HUD rendering. */
    private static final float LEGACY_PANEL_SCALE_DIVISOR = 1.2F;
    /** Schema-v1 persisted scale conversion only; never used by HUD rendering. */
    private static final float LEGACY_KEYSTROKE_SCALE_DIVISOR = 1.5F;

    private final EventManager eventManager;
    private final PhiModuleConfig config;
    private final Map<String, PhiModule> modulesById = new LinkedHashMap<String, PhiModule>();
    private final List<PhiModule> orderedModules = new ArrayList<PhiModule>();
    private final Map<String, PhiHudPlacement> hudPlacements = new LinkedHashMap<String, PhiHudPlacement>();

    private PhiModuleConfig.Snapshot snapshot = new PhiModuleConfig.Snapshot();

    private boolean initialized;
    private boolean acceptingChanges;
    private boolean shuttingDown;
    private boolean hudRoundedCorners = true;

    /**
     * Immutable enabled/settings state of one module for batched Profile apply.
     */
    public static final class BatchModuleState {

        private final boolean enabled;
        private final Map<String, String> settings;

        /**
         * @param enabled  whether the module is enabled.
         * @param settings canonical encoded setting values keyed by stable setting id.
         */
        public BatchModuleState(boolean enabled, Map<String, String> settings) {
            if (settings == null) {
                throw new IllegalArgumentException("Settings map must not be null.");
            }
            this.enabled = enabled;
            this.settings = Collections.unmodifiableMap(
                    new LinkedHashMap<String, String>(settings));
        }

        /** @return whether the module is enabled. */
        public boolean isEnabled() {
            return this.enabled;
        }

        /** @return canonical encoded setting values keyed by stable setting id. */
        public Map<String, String> getSettings() {
            return this.settings;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof BatchModuleState)) {
                return false;
            }
            BatchModuleState state = (BatchModuleState) other;
            return this.enabled == state.enabled && this.settings.equals(state.settings);
        }

        @Override
        public int hashCode() {
            return 31 * Boolean.valueOf(this.enabled).hashCode() + this.settings.hashCode();
        }
    }

    /**
     * Immutable semantic snapshot of every module, setting and HUD placement. It is used by Profile
     * capture, diff and transactional apply; it never contains a raw properties file.
     */
    public static final class BatchState {

        private final Map<String, BatchModuleState> modules;
        private final Map<String, PhiHudPlacement> hudPlacements;

        /**
         * @param modules       module states keyed by stable module id.
         * @param hudPlacements normalized placements keyed by stable HUD id.
         */
        public BatchState(Map<String, BatchModuleState> modules,
                          Map<String, PhiHudPlacement> hudPlacements) {
            if (modules == null || hudPlacements == null) {
                throw new IllegalArgumentException("Batch state maps must not be null.");
            }
            this.modules = Collections.unmodifiableMap(
                    new LinkedHashMap<String, BatchModuleState>(modules));
            this.hudPlacements = Collections.unmodifiableMap(
                    new LinkedHashMap<String, PhiHudPlacement>(hudPlacements));
        }

        /** @return module states keyed by stable module id. */
        public Map<String, BatchModuleState> getModules() {
            return this.modules;
        }

        /** @return normalized HUD placements keyed by stable HUD id. */
        public Map<String, PhiHudPlacement> getHudPlacements() {
            return this.hudPlacements;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof BatchState)) {
                return false;
            }
            BatchState state = (BatchState) other;
            return this.modules.equals(state.modules)
                    && this.hudPlacements.equals(state.hudPlacements);
        }

        @Override
        public int hashCode() {
            return 31 * this.modules.hashCode() + this.hudPlacements.hashCode();
        }
    }

    /**
     * Result of applying a module batch without persistence.
     */
    public static final class BatchApplyResult {

        private final boolean success;
        private final String failedModuleId;

        private BatchApplyResult(boolean success, String failedModuleId) {
            this.success = success;
            this.failedModuleId = failedModuleId;
        }

        /** @return a successful result. */
        public static BatchApplyResult success() {
            return new BatchApplyResult(true, null);
        }

        /**
         * @param moduleId the module that failed to enable.
         * @return a failed result.
         */
        public static BatchApplyResult failure(String moduleId) {
            return new BatchApplyResult(false, moduleId);
        }

        /** @return true when the whole batch was applied. */
        public boolean isSuccess() {
            return this.success;
        }

        /** @return the module id that failed, or {@code null}. */
        public String getFailedModuleId() {
            return this.failedModuleId;
        }
    }

    /**
     * Creates a manager using {@code PhiClient/modules.properties}.
     *
     * @param eventManager the client event bus.
     */
    public PhiModuleManager(EventManager eventManager) {
        this(eventManager, new PhiModuleConfig());
    }

    /**
     * Creates a manager with an explicit configuration store.
     *
     * @param eventManager the client event bus.
     * @param config       the module configuration store.
     */
    public PhiModuleManager(EventManager eventManager, PhiModuleConfig config) {
        if (eventManager == null) {
            throw new IllegalArgumentException("Event manager must not be null.");
        }
        if (config == null) {
            throw new IllegalArgumentException("Module config must not be null.");
        }
        this.eventManager = eventManager;
        this.config = config;
        this.snapshot.setSchemaVersion(PhiModuleConfig.CURRENT_SCHEMA_VERSION);
    }

    @Override
    public void init() {
        if (this.initialized) {
            return;
        }
        this.initialized = true;

        this.snapshot = this.config.load();
        migrateHudScaleBaseline();
        registerBuiltInModules();
        registerHudPlacements();
        applyHudRoundedCorners();

        List<PhiModule> requestedEnabled = new ArrayList<PhiModule>();
        for (PhiModule module : this.orderedModules) {
            if (applySnapshot(module)) {
                requestedEnabled.add(module);
            }
        }

        for (PhiModule module : requestedEnabled) {
            if (!activate(module)) {
                this.snapshot.put(moduleEnabledKey(module), Boolean.FALSE.toString());
            }
        }

        this.acceptingChanges = true;
        int enabledCount = 0;
        for (PhiModule module : this.orderedModules) {
            if (module.isEnabled()) {
                enabledCount++;
            }
        }
        PhiLogger.info(LOG_PREFIX + "initialized with " + this.orderedModules.size()
                + " module(s), " + enabledCount + " enabled.");
    }

    @Override
    public void shutdown() {
        if (!this.initialized || this.shuttingDown) {
            return;
        }
        this.acceptingChanges = false;
        this.shuttingDown = true;

        refreshSnapshot();
        this.config.save(this.snapshot);

        for (int index = this.orderedModules.size() - 1; index >= 0; index--) {
            PhiModule module = this.orderedModules.get(index);
            if (module.isEnabled()) {
                deactivate(module);
            } else {
                try {
                    this.eventManager.unregister(module);
                } catch (Throwable failure) {
                    PhiLogger.error(LOG_PREFIX + "failed to unregister module '" + module.getId() + "'",
                            failure);
                }
                module.setEnabledState(false);
            }
        }
    }

    /**
     * Registers a module in stable insertion order. Duplicate identifiers are rejected.
     *
     * @param module the module to register.
     * @return true when the module was registered.
     */
    public boolean register(PhiModule module) {
        if (module == null || this.shuttingDown) {
            return false;
        }

        PhiModule existing = this.modulesById.get(module.getId());
        if (existing != null) {
            PhiLogger.warn(LOG_PREFIX + "duplicate module id '" + module.getId()
                    + "' rejected; keeping " + existing.getClass().getSimpleName() + ".");
            return false;
        }

        this.modulesById.put(module.getId(), module);
        this.orderedModules.add(module);

        if (this.initialized && this.acceptingChanges) {
            boolean shouldEnable = applySnapshot(module);
            if (shouldEnable && !activate(module)) {
                this.snapshot.put(moduleEnabledKey(module), Boolean.FALSE.toString());
            }
        }
        return true;
    }

    /**
     * @return the registered modules in stable insertion order.
     */
    public List<PhiModule> getModules() {
        return Collections.unmodifiableList(this.orderedModules);
    }

    /**
     * @param id the module identifier.
     * @return the registered module, or {@code null} when unknown.
     */
    public PhiModule getModule(String id) {
        return id != null ? this.modulesById.get(id) : null;
    }

    /**
     * @param hudId the stable HUD identifier from {@link PhiHudCatalog}.
     * @return the immutable current placement, or {@code null} when unknown.
     */
    public PhiHudPlacement getHudPlacement(String hudId) {
        return hudId != null ? this.hudPlacements.get(hudId) : null;
    }

    /**
     * Captures the complete module and HUD semantic state without reading any file.
     *
     * @return an immutable batch snapshot.
     */
    public BatchState captureBatchState() {
        Map<String, BatchModuleState> modules = new LinkedHashMap<String, BatchModuleState>();

        for (PhiModule module : this.orderedModules) {
            Map<String, String> settings = new LinkedHashMap<String, String>();
            for (PhiSetting<?> setting : module.getSettings()) {
                settings.put(setting.getKey(), setting.encode());
            }
            modules.put(module.getId(),
                    new BatchModuleState(module.isEnabled(), settings));
        }

        return new BatchState(modules,
                new LinkedHashMap<String, PhiHudPlacement>(this.hudPlacements));
    }

    /**
     * Applies a complete module/HUD batch without persisting it. The method validates the whole
     * target first, applies settings and transitions, and invokes setting callbacks only after the
     * state is internally consistent. Callers are responsible for restoring a prior snapshot when
     * the result is a failure, so ProfileManager can wrap the batch in a transaction.
     *
     * @param target the complete target state.
     * @return success or the module id whose activation failed.
     */
    public BatchApplyResult applyBatchState(BatchState target) {
        if (!this.acceptingChanges || !isCompleteBatchState(target)) {
            return BatchApplyResult.failure(null);
        }

        List<PendingSettingChange> changedSettings = new ArrayList<PendingSettingChange>();

        for (Map.Entry<String, BatchModuleState> entry : target.getModules().entrySet()) {
            PhiModule module = this.modulesById.get(entry.getKey());
            BatchModuleState moduleState = entry.getValue();

            for (Map.Entry<String, String> settingEntry : moduleState.getSettings().entrySet()) {
                PhiSetting<?> setting = module.getSetting(settingEntry.getKey());
                PhiSetting.UpdateResult result = setting.applyEncoded(settingEntry.getValue());
                if (result == PhiSetting.UpdateResult.CHANGED) {
                    changedSettings.add(new PendingSettingChange(module, setting));
                }
            }
        }

        for (PhiModule module : this.orderedModules) {
            BatchModuleState targetState = target.getModules().get(module.getId());
            if (module.isEnabled() && !targetState.isEnabled()) {
                deactivate(module);
            }
        }

        for (PhiModule module : this.orderedModules) {
            BatchModuleState targetState = target.getModules().get(module.getId());
            if (!module.isEnabled() && targetState.isEnabled() && !activate(module)) {
                return BatchApplyResult.failure(module.getId());
            }
        }

        for (Map.Entry<String, PhiHudPlacement> entry : target.getHudPlacements().entrySet()) {
            this.hudPlacements.put(entry.getKey(), entry.getValue());
        }

        for (PendingSettingChange change : changedSettings) {
            notifySettingChanged(change.module, change.setting);
        }

        return BatchApplyResult.success();
    }

    /**
     * Saves the current module, HUD placement and rounded-corner state in one atomic module config
     * replacement.
     *
     * @return true when the target file was replaced.
     */
    public boolean persistBatchState() {
        if (!this.acceptingChanges) {
            return false;
        }
        refreshSnapshot();
        return this.config.save(this.snapshot);
    }

    /**
     * @return the module configuration file, used by isolated Profile transaction checks.
     */
    public File getConfigFile() {
        return this.config.getConfigFile();
    }

    /**
     * Applies the rounded-corner value without persisting it for Profile transactions.
     *
     * @param roundedCorners the requested state.
     * @return true when the requested state is in effect.
     */
    public boolean applyHudRoundedCornersWithoutSaving(boolean roundedCorners) {
        if (!this.acceptingChanges) {
            return false;
        }
        this.hudRoundedCorners = roundedCorners;
        return true;
    }

    /**
     * @param moduleId   the module identifier.
     * @param settingKey the stable setting key.
     * @return the declared setting, or {@code null} when unknown.
     */
    public PhiSetting<?> getSetting(String moduleId, String settingKey) {
        PhiModule module = getModule(moduleId);
        return module != null ? module.getSetting(settingKey) : null;
    }

    /**
     * @return true after {@link #init()} has run.
     */
    public boolean isInitialized() {
        return this.initialized;
    }

    /**
     * Requests an enabled/disabled transition for a registered module.
     *
     * @param module  the registered module.
     * @param enabled the requested state.
     * @return true when the requested state is in effect.
     */
    public boolean setEnabled(PhiModule module, boolean enabled) {
        if (!this.acceptingChanges || !isRegistered(module)) {
            return false;
        }
        if (module.isEnabled() == enabled) {
            return true;
        }

        boolean previous = module.isEnabled();
        if (enabled) {
            if (!activate(module)) {
                return false;
            }
        } else {
            deactivate(module);
        }

        refreshSnapshot();
        if (!this.config.save(this.snapshot)) {
            if (previous) {
                if (!activate(module)) {
                    PhiLogger.error(LOG_PREFIX + "failed to restore enabled state of '"
                            + module.getId() + "' after a save failure");
                }
            } else {
                deactivate(module);
            }
            refreshSnapshot();
            return false;
        }
        return true;
    }

    /**
     * Updates a setting through its codec. Only a valid value that really changed triggers the
     * module callback, snapshot update and immediate save.
     *
     * @param moduleId     the module identifier.
     * @param settingKey   the setting key.
     * @param encodedValue the new encoded value.
     * @return true when the value changed and was persisted.
     */
    public boolean setSettingValue(String moduleId, String settingKey, String encodedValue) {
        if (!this.acceptingChanges) {
            return false;
        }
        PhiModule module = getModule(moduleId);
        PhiSetting<?> setting = module != null ? module.getSetting(settingKey) : null;
        if (setting == null) {
            return false;
        }

        String previous = setting.encode();
        PhiSetting.UpdateResult result;
        try {
            result = setting.applyEncoded(encodedValue);
        } catch (Throwable failure) {
            PhiLogger.error(LOG_PREFIX + "failed to decode setting '" + moduleId + "."
                    + settingKey + "'", failure);
            return false;
        }

        if (result == PhiSetting.UpdateResult.INVALID) {
            PhiLogger.warn(LOG_PREFIX + "invalid value for setting '" + moduleId + "."
                    + settingKey + "' rejected.");
            return false;
        }
        if (result != PhiSetting.UpdateResult.CHANGED) {
            return false;
        }

        notifySettingChanged(module, setting);
        refreshSnapshot();
        if (!this.config.save(this.snapshot)) {
            restoreSetting(module, setting, previous);
            refreshSnapshot();
            return false;
        }
        return true;
    }

    /**
     * Resets every functional setting of a module to its default. The module enabled state is not
     * changed.
     *
     * @param moduleId the module identifier.
     * @return true when at least one setting changed.
     */
    public boolean resetSettings(String moduleId) {
        if (!this.acceptingChanges) {
            return false;
        }
        PhiModule module = getModule(moduleId);
        if (module == null) {
            return false;
        }

        Map<String, String> previous = new LinkedHashMap<String, String>();
        for (PhiSetting<?> setting : module.getSettings()) {
            previous.put(setting.getKey(), setting.encode());
        }

        boolean changed = false;
        for (PhiSetting<?> setting : module.getSettings()) {
            PhiSetting.UpdateResult result;
            try {
                result = setting.reset();
            } catch (Throwable failure) {
                PhiLogger.error(LOG_PREFIX + "failed to reset setting '" + moduleId + "."
                        + setting.getKey() + "'", failure);
                continue;
            }
            if (result == PhiSetting.UpdateResult.CHANGED) {
                changed = true;
                notifySettingChanged(module, setting);
            }
        }

        if (changed) {
            refreshSnapshot();
            if (!this.config.save(this.snapshot)) {
                for (PhiSetting<?> setting : module.getSettings()) {
                    restoreSetting(module, setting, previous.get(setting.getKey()));
                }
                refreshSnapshot();
                return false;
            }
        }
        return changed;
    }

    /**
     * Replaces a HUD element's normalized anchor position and scale while preserving its current
     * horizontal and vertical gravity.
     *
     * @param hudId          the stable HUD identifier.
     * @param anchorXPosition the normalized horizontal anchor position in {@code [0, 1]}.
     * @param anchorYPosition the normalized vertical anchor position in {@code [0, 1]}.
     * @param scale           the scale in {@code [0.5, 2.0]}.
     * @return true when at least one placement value changed.
     */
    public boolean updateHudPlacement(String hudId, float anchorXPosition,
            float anchorYPosition, float scale) {
        PhiHudPlacement current = this.hudPlacements.get(hudId);
        if (current == null) {
            return false;
        }
        return updateHudPlacement(hudId, current.getAnchorX(), current.getAnchorY(),
                anchorXPosition, anchorYPosition, scale);
    }

    /**
     * Replaces a HUD element's gravity, normalized anchor position and scale and persists them.
     * Invalid values are rejected; callers are expected to clamp editor gestures before committing.
     *
     * @param hudId           the stable HUD identifier.
     * @param anchorX         the horizontal gravity.
     * @param anchorY         the vertical gravity.
     * @param anchorXPosition the normalized horizontal anchor position in {@code [0, 1]}.
     * @param anchorYPosition the normalized vertical anchor position in {@code [0, 1]}.
     * @param scale           the scale in {@code [0.5, 2.0]}.
     * @return true when at least one placement value changed.
     */
    public boolean updateHudPlacement(String hudId, PhiHudAnchorX anchorX, PhiHudAnchorY anchorY,
            float anchorXPosition, float anchorYPosition, float scale) {
        if (!this.acceptingChanges) {
            return false;
        }
        PhiHudPlacement current = this.hudPlacements.get(hudId);
        if (current == null
                || anchorX == null
                || anchorY == null
                || !PhiHudPlacement.isValidPosition(anchorXPosition)
                || !PhiHudPlacement.isValidPosition(anchorYPosition)
                || !PhiHudPlacement.isValidScale(scale)) {
            return false;
        }

        PhiHudPlacement updated = current.withAnchor(anchorX, anchorY, anchorXPosition,
                anchorYPosition).withScale(scale);
        if (updated.equals(current)) {
            return false;
        }

        this.hudPlacements.put(hudId, updated);
        refreshSnapshot();
        if (!this.config.save(this.snapshot)) {
            this.hudPlacements.put(hudId, current);
            refreshSnapshot();
            return false;
        }
        return true;
    }

    /**
     * Resets one HUD element to its catalog default center and scale.
     *
     * @param hudId the stable HUD identifier.
     * @return true when at least one placement value changed.
     */
    public boolean resetHudPlacement(String hudId) {
        if (!this.acceptingChanges) {
            return false;
        }
        PhiHudPlacement current = this.hudPlacements.get(hudId);
        if (current == null) {
            return false;
        }

        PhiHudPlacement updated = current.reset();
        if (updated.equals(current)) {
            return false;
        }

        this.hudPlacements.put(hudId, updated);
        refreshSnapshot();
        if (!this.config.save(this.snapshot)) {
            this.hudPlacements.put(hudId, current);
            refreshSnapshot();
            return false;
        }
        return true;
    }

    /**
     * @return true when HUD surfaces use rounded corners.
     */
    public boolean isHudRoundedCorners() {
        return this.hudRoundedCorners;
    }

    /**
     * Updates and persists the global HUD rounded-corner preference.
     *
     * @param roundedCorners whether HUD surfaces should use rounded corners.
     * @return true when the requested state is in effect.
     */
    public boolean setHudRoundedCorners(boolean roundedCorners) {
        if (!this.acceptingChanges) {
            return false;
        }
        if (this.hudRoundedCorners == roundedCorners) {
            return true;
        }

        boolean previous = this.hudRoundedCorners;
        this.hudRoundedCorners = roundedCorners;
        refreshSnapshot();
        if (!this.config.save(this.snapshot)) {
            this.hudRoundedCorners = previous;
            refreshSnapshot();
            return false;
        }
        return this.hudRoundedCorners == roundedCorners;
    }

    private void registerBuiltInModules() {
        register(new FpsModule());
        register(new CpsModule());
        register(new FullbrightModule());
        register(new KeyStrokeModule());
        register(new ServerIpModule());
        register(new PingModule());
        register(new ArmorStatusModule());
        register(new OldAnimationsModule());
        register(new MotionBlurModule());
        register(new ZoomModule());
    }

    private void restoreSetting(PhiModule module, PhiSetting<?> setting, String previous) {
        if (previous == null) {
            return;
        }
        try {
            setting.applyEncoded(previous);
            notifySettingChanged(module, setting);
        } catch (Throwable failure) {
            PhiLogger.error(LOG_PREFIX + "failed to restore setting '" + module.getId() + "."
                    + setting.getKey() + "' after a save failure", failure);
        }
    }

    /**
     * Converts schema-v1 user scales to the new baked-in HUD baselines without changing their
     * physical on-screen size.
     */
    private void migrateHudScaleBaseline() {
        if (this.snapshot.getSchemaVersion() != LEGACY_HUD_SCALE_SCHEMA_VERSION) {
            return;
        }

        for (PhiHudCatalog.Entry entry : PhiHudCatalog.getEntries()) {
            String scaleKey = hudConfigKey(entry, KEY_HUD_SCALE_SUFFIX);
            float legacyScale = decodeHudValue(this.snapshot.get(scaleKey),
                    PhiHudPlacement.DEFAULT_SCALE, PhiHudPlacement.MIN_SCALE,
                    PhiHudPlacement.MAX_SCALE, scaleKey);
            float migrated = clamp(legacyScale / legacyScaleDivisor(entry.getId()),
                    PhiHudPlacement.MIN_SCALE, PhiHudPlacement.MAX_SCALE);
            this.snapshot.put(scaleKey, Float.toString(migrated));
        }
        this.snapshot.setSchemaVersion(PhiModuleConfig.CURRENT_SCHEMA_VERSION);
        this.config.save(this.snapshot);
        PhiLogger.info(LOG_PREFIX + "migrated HUD scales to schema "
                + PhiModuleConfig.CURRENT_SCHEMA_VERSION + ".");
    }

    private static float legacyScaleDivisor(String hudId) {
        if (FpsModule.ID.equals(hudId) || CpsModule.ID.equals(hudId)) {
            return LEGACY_PANEL_SCALE_DIVISOR;
        }
        if (KeyStrokeModule.ID.equals(hudId)) {
            return LEGACY_KEYSTROKE_SCALE_DIVISOR;
        }
        return 1.0F;
    }

    private void registerHudPlacements() {
        this.hudPlacements.clear();
        for (PhiHudCatalog.Entry entry : PhiHudCatalog.getEntries()) {
            PhiHudPlacement defaults = new PhiHudPlacement(entry.getDefaultAnchorX(),
                    entry.getDefaultAnchorY(), entry.getDefaultCenterX(),
                    entry.getDefaultCenterY());
            String anchorXKey = hudConfigKey(entry, KEY_HUD_ANCHOR_X_SUFFIX);
            String anchorYKey = hudConfigKey(entry, KEY_HUD_ANCHOR_Y_SUFFIX);
            String positionXKey = hudConfigKey(entry, KEY_HUD_CENTER_X_SUFFIX);
            String positionYKey = hudConfigKey(entry, KEY_HUD_CENTER_Y_SUFFIX);
            String scaleKey = hudConfigKey(entry, KEY_HUD_SCALE_SUFFIX);

            PhiHudAnchorX anchorX = decodeHudAnchorX(this.snapshot.get(anchorXKey),
                    defaults.getDefaultAnchorX(), anchorXKey);
            PhiHudAnchorY anchorY = decodeHudAnchorY(this.snapshot.get(anchorYKey),
                    defaults.getDefaultAnchorY(), anchorYKey);
            float positionX = decodeHudValue(this.snapshot.get(positionXKey),
                    defaults.getDefaultAnchorXPosition(), PhiHudPlacement.MIN_POSITION,
                    PhiHudPlacement.MAX_POSITION, positionXKey);
            float positionY = decodeHudValue(this.snapshot.get(positionYKey),
                    defaults.getDefaultAnchorYPosition(), PhiHudPlacement.MIN_POSITION,
                    PhiHudPlacement.MAX_POSITION, positionYKey);
            float scale = decodeHudValue(this.snapshot.get(scaleKey),
                    PhiHudPlacement.DEFAULT_SCALE, PhiHudPlacement.MIN_SCALE,
                    PhiHudPlacement.MAX_SCALE, scaleKey);

            this.hudPlacements.put(entry.getId(),
                    defaults.withAnchor(anchorX, anchorY, positionX, positionY).withScale(scale));
        }
    }

    private void applyHudRoundedCorners() {
        this.hudRoundedCorners = true;
        String rawValue = this.snapshot.get(KEY_HUD_ROUNDED_CORNERS);
        if (rawValue == null) {
            return;
        }

        Boolean value = decodeBoolean(rawValue);
        if (value == null) {
            PhiLogger.warn(LOG_PREFIX + "invalid HUD value for '" + KEY_HUD_ROUNDED_CORNERS
                    + "'; using default true.");
            return;
        }
        this.hudRoundedCorners = value.booleanValue();
    }

    private boolean applySnapshot(PhiModule module) {
        for (PhiSetting<?> setting : module.getSettings()) {
            String settingKey = settingConfigKey(module, setting);
            String rawValue = this.snapshot.get(settingKey);
            if (rawValue == null) {
                continue;
            }

            PhiSetting.UpdateResult result;
            try {
                result = setting.applyEncoded(rawValue);
            } catch (Throwable failure) {
                PhiLogger.warn(LOG_PREFIX + "invalid setting '" + settingKey
                        + "'; using default: " + failure.getMessage());
                setting.reset();
                continue;
            }

            if (result == PhiSetting.UpdateResult.INVALID) {
                setting.reset();
                PhiLogger.warn(LOG_PREFIX + "invalid value for setting '" + settingKey
                        + "'; using default '" + setting.encode() + "'.");
            }
        }

        String enabledKey = moduleEnabledKey(module);
        String rawEnabled = this.snapshot.get(enabledKey);
        if (rawEnabled == null) {
            return false;
        }
        Boolean enabled = decodeBoolean(rawEnabled);
        if (enabled == null) {
            PhiLogger.warn(LOG_PREFIX + "invalid value for '" + enabledKey
                    + "'; using false.");
            return false;
        }
        return enabled.booleanValue();
    }

    private boolean activate(PhiModule module) {
        try {
            module.prepareForEnable();
            this.eventManager.register(module);
            module.setEnabledState(true);
            return true;
        } catch (Throwable failure) {
            try {
                this.eventManager.unregister(module);
            } catch (Throwable rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
            }
            try {
                module.cleanupAfterDisable();
            } catch (Throwable rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
            }
            module.setEnabledState(false);
            PhiLogger.error(LOG_PREFIX + "failed to enable module '" + module.getId() + "'", failure);
            return false;
        }
    }

    private void deactivate(PhiModule module) {
        Throwable failure = null;
        try {
            this.eventManager.unregister(module);
        } catch (Throwable unregisterFailure) {
            failure = unregisterFailure;
        }
        try {
            module.cleanupAfterDisable();
        } catch (Throwable cleanupFailure) {
            if (failure == null) {
                failure = cleanupFailure;
            } else {
                failure.addSuppressed(cleanupFailure);
            }
        } finally {
            module.setEnabledState(false);
        }

        if (failure != null) {
            PhiLogger.error(LOG_PREFIX + "failed to clean up module '" + module.getId() + "'",
                    failure);
        }
    }

    private void notifySettingChanged(PhiModule module, PhiSetting<?> setting) {
        try {
            module.notifySettingChanged(setting);
        } catch (Throwable failure) {
            PhiLogger.error(LOG_PREFIX + "setting callback failed for module '" + module.getId()
                    + "', setting '" + setting.getKey() + "'", failure);
        }
    }

    private void refreshSnapshot() {
        this.snapshot.put(PhiModuleConfig.KEY_SCHEMA_VERSION,
                String.valueOf(PhiModuleConfig.CURRENT_SCHEMA_VERSION));
        for (PhiModule module : this.orderedModules) {
            this.snapshot.put(moduleEnabledKey(module), Boolean.toString(module.isEnabled()));
            for (PhiSetting<?> setting : module.getSettings()) {
                try {
                    this.snapshot.put(settingConfigKey(module, setting), setting.encode());
                } catch (Throwable failure) {
                    PhiLogger.error(LOG_PREFIX + "failed to encode setting '" + module.getId()
                            + "." + setting.getKey() + "', keeping the previous snapshot value",
                            failure);
                }
            }
        }
        for (PhiHudCatalog.Entry entry : PhiHudCatalog.getEntries()) {
            PhiHudPlacement placement = this.hudPlacements.get(entry.getId());
            if (placement == null) {
                continue;
            }
            this.snapshot.put(hudConfigKey(entry, KEY_HUD_ANCHOR_X_SUFFIX),
                    placement.getAnchorX().getId());
            this.snapshot.put(hudConfigKey(entry, KEY_HUD_ANCHOR_Y_SUFFIX),
                    placement.getAnchorY().getId());
            this.snapshot.put(hudConfigKey(entry, KEY_HUD_CENTER_X_SUFFIX),
                    Float.toString(placement.getAnchorXPosition()));
            this.snapshot.put(hudConfigKey(entry, KEY_HUD_CENTER_Y_SUFFIX),
                    Float.toString(placement.getAnchorYPosition()));
            this.snapshot.put(hudConfigKey(entry, KEY_HUD_SCALE_SUFFIX),
                    Float.toString(placement.getScale()));
        }
        this.snapshot.put(KEY_HUD_ROUNDED_CORNERS, Boolean.toString(this.hudRoundedCorners));
    }

    private boolean isRegistered(PhiModule module) {
        return module != null && this.modulesById.get(module.getId()) == module;
    }

    private boolean isCompleteBatchState(BatchState target) {
        if (target == null
                || !target.getModules().keySet().equals(this.modulesById.keySet())
                || !target.getHudPlacements().keySet().equals(this.hudPlacements.keySet())) {
            return false;
        }

        for (Map.Entry<String, BatchModuleState> entry : target.getModules().entrySet()) {
            PhiModule module = this.modulesById.get(entry.getKey());
            if (module == null || entry.getValue() == null
                    || !entry.getValue().getSettings().keySet().equals(settingKeys(module))) {
                return false;
            }
            for (Map.Entry<String, String> settingEntry
                    : entry.getValue().getSettings().entrySet()) {
                PhiSetting<?> setting = module.getSetting(settingEntry.getKey());
                if (setting == null
                        || setting.normalizeEncoded(settingEntry.getValue()) == null) {
                    return false;
                }
            }
        }

        for (PhiHudPlacement placement : target.getHudPlacements().values()) {
            if (placement == null
                    || placement.getAnchorX() == null
                    || placement.getAnchorY() == null
                    || !PhiHudPlacement.isValidPosition(placement.getAnchorXPosition())
                    || !PhiHudPlacement.isValidPosition(placement.getAnchorYPosition())
                    || !PhiHudPlacement.isValidScale(placement.getScale())) {
                return false;
            }
        }
        return true;
    }

    private static java.util.Set<String> settingKeys(PhiModule module) {
        java.util.Set<String> keys = new java.util.LinkedHashSet<String>();
        for (PhiSetting<?> setting : module.getSettings()) {
            keys.add(setting.getKey());
        }
        return keys;
    }

    private static final class PendingSettingChange {

        private final PhiModule module;
        private final PhiSetting<?> setting;

        private PendingSettingChange(PhiModule module, PhiSetting<?> setting) {
            this.module = module;
            this.setting = setting;
        }
    }

    private static Boolean decodeBoolean(String rawValue) {
        if (rawValue == null) {
            return null;
        }
        String normalized = rawValue.trim();
        if ("true".equalsIgnoreCase(normalized)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(normalized)) {
            return Boolean.FALSE;
        }
        return null;
    }

    private static PhiHudAnchorX decodeHudAnchorX(String rawValue, PhiHudAnchorX fallback,
            String key) {
        if (rawValue == null) {
            return fallback;
        }
        PhiHudAnchorX anchor = PhiHudAnchorX.fromId(rawValue);
        if (anchor == null) {
            PhiLogger.warn(LOG_PREFIX + "invalid HUD value for '" + key
                    + "'; using default " + fallback.getId() + ".");
            return fallback;
        }
        return anchor;
    }

    private static PhiHudAnchorY decodeHudAnchorY(String rawValue, PhiHudAnchorY fallback,
            String key) {
        if (rawValue == null) {
            return fallback;
        }
        PhiHudAnchorY anchor = PhiHudAnchorY.fromId(rawValue);
        if (anchor == null) {
            PhiLogger.warn(LOG_PREFIX + "invalid HUD value for '" + key
                    + "'; using default " + fallback.getId() + ".");
            return fallback;
        }
        return anchor;
    }

    private static float clamp(float value, float minimum, float maximum) {
        return value < minimum ? minimum : (value > maximum ? maximum : value);
    }

    private static String moduleEnabledKey(PhiModule module) {
        return KEY_MODULE_PREFIX + module.getId() + KEY_MODULE_SUFFIX;
    }

    private static String settingConfigKey(PhiModule module, PhiSetting<?> setting) {
        return KEY_SETTING_PREFIX + module.getId() + "." + setting.getKey();
    }

    private static String hudConfigKey(PhiHudCatalog.Entry entry, String suffix) {
        return KEY_HUD_PREFIX + entry.getId() + suffix;
    }

    private static float decodeHudValue(String rawValue, float fallback, float minimum,
            float maximum, String key) {
        if (rawValue == null) {
            return fallback;
        }

        float parsed;
        try {
            parsed = Float.parseFloat(rawValue.trim());
        } catch (NumberFormatException exception) {
            PhiLogger.warn(LOG_PREFIX + "invalid HUD value for '" + key
                    + "'; using default " + fallback + ".");
            return fallback;
        }

        if (Float.isNaN(parsed) || Float.isInfinite(parsed) || parsed < minimum || parsed > maximum) {
            PhiLogger.warn(LOG_PREFIX + "out-of-range HUD value for '" + key
                    + "'; using default " + fallback + ".");
            return fallback;
        }
        return parsed;
    }
}
