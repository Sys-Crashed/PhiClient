package org.dpdns.syscrashed.phiclient.management.module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.PhiLifecycle;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.event.EventManager;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudCatalog;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudPlacement;
import org.dpdns.syscrashed.phiclient.management.module.impl.CpsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.FpsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.FullbrightModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.KeyStrokeModule;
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

        if (enabled) {
            if (!activate(module)) {
                return false;
            }
        } else {
            deactivate(module);
        }

        refreshSnapshot();
        this.config.save(this.snapshot);
        return true;
    }

    /**
     * Updates a setting through its codec. Only a valid value that really changed triggers the
     * module callback, snapshot update and immediate save.
     *
     * @param moduleId     the module identifier.
     * @param settingKey   the setting key.
     * @param encodedValue the new encoded value.
     * @return true when the value changed.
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
        this.config.save(this.snapshot);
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
            this.config.save(this.snapshot);
        }
        return changed;
    }

    /**
     * Replaces a HUD element's normalized placement and persists it. Invalid values are rejected;
     * callers are expected to clamp editor gestures before committing.
     *
     * @param hudId   the stable HUD identifier.
     * @param centerX the normalized horizontal center in {@code [0, 1]}.
     * @param centerY the normalized vertical center in {@code [0, 1]}.
     * @param scale   the scale in {@code [0.5, 2.0]}.
     * @return true when at least one placement value changed.
     */
    public boolean updateHudPlacement(String hudId, float centerX, float centerY, float scale) {
        if (!this.acceptingChanges) {
            return false;
        }
        PhiHudPlacement current = this.hudPlacements.get(hudId);
        if (current == null
                || !PhiHudPlacement.isValidCenter(centerX)
                || !PhiHudPlacement.isValidCenter(centerY)
                || !PhiHudPlacement.isValidScale(scale)) {
            return false;
        }

        PhiHudPlacement updated = current.withCenter(centerX, centerY).withScale(scale);
        if (updated.equals(current)) {
            return false;
        }

        this.hudPlacements.put(hudId, updated);
        refreshSnapshot();
        this.config.save(this.snapshot);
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
        this.config.save(this.snapshot);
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
            PhiHudPlacement defaults = new PhiHudPlacement(
                    entry.getDefaultCenterX(), entry.getDefaultCenterY());
            String centerXKey = hudConfigKey(entry, KEY_HUD_CENTER_X_SUFFIX);
            String centerYKey = hudConfigKey(entry, KEY_HUD_CENTER_Y_SUFFIX);
            String scaleKey = hudConfigKey(entry, KEY_HUD_SCALE_SUFFIX);

            float centerX = decodeHudValue(this.snapshot.get(centerXKey),
                    defaults.getDefaultCenterX(), PhiHudPlacement.MIN_CENTER,
                    PhiHudPlacement.MAX_CENTER, centerXKey);
            float centerY = decodeHudValue(this.snapshot.get(centerYKey),
                    defaults.getDefaultCenterY(), PhiHudPlacement.MIN_CENTER,
                    PhiHudPlacement.MAX_CENTER, centerYKey);
            float scale = decodeHudValue(this.snapshot.get(scaleKey),
                    PhiHudPlacement.DEFAULT_SCALE, PhiHudPlacement.MIN_SCALE,
                    PhiHudPlacement.MAX_SCALE, scaleKey);

            this.hudPlacements.put(entry.getId(),
                    defaults.withCenter(centerX, centerY).withScale(scale));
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
            this.snapshot.put(hudConfigKey(entry, KEY_HUD_CENTER_X_SUFFIX),
                    Float.toString(placement.getCenterX()));
            this.snapshot.put(hudConfigKey(entry, KEY_HUD_CENTER_Y_SUFFIX),
                    Float.toString(placement.getCenterY()));
            this.snapshot.put(hudConfigKey(entry, KEY_HUD_SCALE_SUFFIX),
                    Float.toString(placement.getScale()));
        }
        this.snapshot.put(KEY_HUD_ROUNDED_CORNERS, Boolean.toString(this.hudRoundedCorners));
    }

    private boolean isRegistered(PhiModule module) {
        return module != null && this.modulesById.get(module.getId()) == module;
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
