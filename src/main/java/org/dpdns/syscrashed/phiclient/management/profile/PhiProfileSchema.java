package org.dpdns.syscrashed.phiclient.management.profile;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticCatalog;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticDefinition;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorX;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorY;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudCatalog;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting;

/**
 * Immutable definition of every known Profile module and setting (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile}).
 *
 * <p>The schema is captured on the client thread before background decode. It contains only stable
 * definitions and pure codecs, so validation can run off-thread without reading a mutable
 * manager.</p>
 */
public final class PhiProfileSchema {

    /**
     * One known module definition.
     */
    public static final class ModuleDefinition {

        private final String id;
        private final boolean defaultEnabled;
        private final Map<String, PhiSetting<?>> settings;
        private final PhiHudCatalog.Entry hud;

        private ModuleDefinition(String id, boolean defaultEnabled,
                                 Map<String, PhiSetting<?>> settings, PhiHudCatalog.Entry hud) {
            this.id = id;
            this.defaultEnabled = defaultEnabled;
            this.settings = Collections.unmodifiableMap(
                    new LinkedHashMap<String, PhiSetting<?>>(settings));
            this.hud = hud;
        }

        /** @return stable module id. */
        public String getId() {
            return this.id;
        }

        /** @return declared Profile default for a missing enabled field. */
        public boolean isDefaultEnabled() {
            return this.defaultEnabled;
        }

        /** @return known settings keyed by stable setting id. */
        public Map<String, PhiSetting<?>> getSettings() {
            return this.settings;
        }

        /** @return true when the module owns an editable HUD element. */
        public boolean hasHud() {
            return this.hud != null;
        }

        /** @return default normalized horizontal anchor position when the module has a HUD. */
        public float getDefaultCenterX() {
            return this.hud != null ? this.hud.getDefaultCenterX() : 0.0F;
        }

        /** @return default normalized vertical anchor position when the module has a HUD. */
        public float getDefaultCenterY() {
            return this.hud != null ? this.hud.getDefaultCenterY() : 0.0F;
        }

        /** @return default horizontal HUD gravity when the module has a HUD. */
        public PhiHudAnchorX getDefaultAnchorX() {
            return this.hud != null ? this.hud.getDefaultAnchorX() : null;
        }

        /** @return default vertical HUD gravity when the module has a HUD. */
        public PhiHudAnchorY getDefaultAnchorY() {
            return this.hud != null ? this.hud.getDefaultAnchorY() : null;
        }

        /** @return Profile default scale. */
        public float getDefaultScale() {
            return 1.0F;
        }
    }

    private final Map<String, ModuleDefinition> modules;
    private final Set<String> cosmeticIds;

    private PhiProfileSchema(Map<String, ModuleDefinition> modules, Set<String> cosmeticIds) {
        this.modules = Collections.unmodifiableMap(
                new LinkedHashMap<String, ModuleDefinition>(modules));
        this.cosmeticIds = Collections.unmodifiableSet(
                new LinkedHashSet<String>(cosmeticIds));
    }

    /**
     * Captures the current known module definitions from the authoritative module manager.
     *
     * @param manager the module manager.
     * @return an immutable schema.
     */
    public static PhiProfileSchema capture(PhiModuleManager manager) {
        return capture(manager, PhiCosmeticCatalog.builtIn());
    }

    /**
     * Captures the current known module definitions and stable cosmetic identifiers on the client
     * thread so background decoding never reads a mutable manager.
     *
     * @param manager          the module manager.
     * @param cosmeticCatalog  the immutable cosmetic catalog.
     * @return an immutable schema.
     */
    public static PhiProfileSchema capture(PhiModuleManager manager,
                                           PhiCosmeticCatalog cosmeticCatalog) {
        if (manager == null) {
            throw new IllegalArgumentException("Module manager must not be null.");
        }
        if (cosmeticCatalog == null) {
            throw new IllegalArgumentException("Cosmetic catalog must not be null.");
        }
        Map<String, ModuleDefinition> modules =
                new LinkedHashMap<String, ModuleDefinition>();
        for (PhiModule module : manager.getModules()) {
            Map<String, PhiSetting<?>> settings =
                    new LinkedHashMap<String, PhiSetting<?>>();
            for (PhiSetting<?> setting : module.getSettings()) {
                settings.put(setting.getKey(), setting);
            }
            modules.put(module.getId(), new ModuleDefinition(module.getId(), false, settings,
                    PhiHudCatalog.findByModuleId(module.getId())));
        }
        Set<String> cosmeticIds = new LinkedHashSet<String>();
        for (PhiCosmeticDefinition definition : cosmeticCatalog.getDefinitions()) {
            if (definition != null) {
                cosmeticIds.add(definition.getId());
            }
        }
        return new PhiProfileSchema(modules, cosmeticIds);
    }

    /** @return known module definitions keyed by stable id. */
    public Map<String, ModuleDefinition> getModules() {
        return this.modules;
    }

    /** @return known stable cosmetic identifiers captured on the client thread. */
    public Set<String> getCosmeticIds() {
        return this.cosmeticIds;
    }

    /**
     * @param moduleId stable module id.
     * @return the definition, or {@code null} when unknown.
     */
    public ModuleDefinition getModule(String moduleId) {
        return moduleId != null ? this.modules.get(moduleId) : null;
    }
}
