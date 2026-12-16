package org.dpdns.syscrashed.phiclient.management.module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

import org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting;

/**
 * Base class for a registered PhiClient module (package
 * {@code org.dpdns.syscrashed.phiclient.management.module}).
 *
 * <p>A module owns its stable identity, category, ordered setting definitions and optional event
 * handlers. Its enabled state is read-only to modules and UI code; only
 * {@link PhiModuleManager} transitions it through the prepare, event-registration and cleanup
 * lifecycle.</p>
 */
public abstract class PhiModule {

    private static final Pattern ID_PATTERN = Pattern.compile("^[a-z][a-z0-9_-]*$");

    private final String id;
    private final PhiModuleCategory category;
    private final List<PhiSetting<?>> settings = new ArrayList<PhiSetting<?>>();

    private boolean enabled;

    /**
     * Creates a module definition.
     *
     * @param id       the stable lowercase ASCII module identifier.
     * @param category the stable module category.
     */
    protected PhiModule(String id, PhiModuleCategory category) {
        if (id == null || !ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException("Module id must be a stable lowercase ASCII identifier: " + id);
        }
        if (category == null) {
            throw new IllegalArgumentException("Module category must not be null: " + id);
        }
        this.id = id;
        this.category = category;
    }

    /**
     * Declares a setting owned by this module. Subclasses call this from their constructors so the
     * setting order remains explicit and deterministic.
     *
     * @param setting the setting to add.
     * @param <T>     the concrete setting type.
     * @return the added setting.
     */
    protected final <T extends PhiSetting<?>> T addSetting(T setting) {
        if (setting == null) {
            throw new IllegalArgumentException("Module setting must not be null: " + this.id);
        }
        if (getSetting(setting.getKey()) != null) {
            throw new IllegalArgumentException("Duplicate setting key '" + setting.getKey()
                    + "' in module '" + this.id + "'");
        }
        this.settings.add(setting);
        return setting;
    }

    /**
     * @return the stable module identifier.
     */
    public final String getId() {
        return this.id;
    }

    /**
     * @return the stable module category.
     */
    public final PhiModuleCategory getCategory() {
        return this.category;
    }

    /**
     * @return the i18n key for the module display name.
     */
    public final String getNameKey() {
        return "module." + this.id + ".name";
    }

    /**
     * @return the i18n key for the module description.
     */
    public final String getDescriptionKey() {
        return "module." + this.id + ".description";
    }

    /**
     * @return an unmodifiable view of settings in declaration order.
     */
    public final List<PhiSetting<?>> getSettings() {
        return Collections.unmodifiableList(this.settings);
    }

    /**
     * Looks up a declared setting by its stable key.
     *
     * @param key the setting key.
     * @return the setting, or {@code null} when the key is unknown.
     */
    public final PhiSetting<?> getSetting(String key) {
        if (key == null) {
            return null;
        }
        for (PhiSetting<?> setting : this.settings) {
            if (setting.getKey().equals(key)) {
                return setting;
            }
        }
        return null;
    }

    /**
     * @return true when the module has completed its enable transition.
     */
    public final boolean isEnabled() {
        return this.enabled;
    }

    /**
     * Called before the module is registered with the event manager. A thrown failure keeps the
     * module disabled.
     */
    protected void onPrepare() {
        // Default no-op.
    }

    /**
     * Called after the module has been unregistered from the event manager. Implementations clear
     * queues, caches and transient state here.
     */
    protected void onCleanup() {
        // Default no-op.
    }

    /**
     * Called only after a setting value really changed.
     *
     * @param setting the setting whose current value changed.
     */
    protected void onSettingChanged(PhiSetting<?> setting) {
        // Default no-op.
    }

    final void setEnabledState(boolean enabled) {
        this.enabled = enabled;
    }

    final void prepareForEnable() {
        onPrepare();
    }

    final void cleanupAfterDisable() {
        onCleanup();
    }

    final void notifySettingChanged(PhiSetting<?> setting) {
        onSettingChanged(setting);
    }
}
