package org.dpdns.syscrashed.phiclient.management.profile.section;

import java.util.LinkedHashMap;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.management.hud.PhiHudCatalog;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudPlacement;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileSchema;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileSnapshot;

/**
 * Semantic Profile adapter for module enabled states, settings and HUD placement (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile.section}).
 */
public final class PhiProfileModulesSection {

    private final PhiModuleManager manager;

    /**
     * @param manager the authoritative module manager.
     */
    public PhiProfileModulesSection(PhiModuleManager manager) {
        if (manager == null) {
            throw new IllegalArgumentException("Module manager must not be null.");
        }
        this.manager = manager;
    }

    /** @return an immutable definition schema captured on the current thread. */
    public PhiProfileSchema captureSchema() {
        return PhiProfileSchema.capture(this.manager);
    }

    /**
     * @return every known module in stable order, including enabled/settings/HUD semantics.
     */
    public Map<String, PhiProfileSnapshot.ModuleState> capture() {
        PhiModuleManager.BatchState batch = this.manager.captureBatchState();
        Map<String, PhiProfileSnapshot.ModuleState> modules =
                new LinkedHashMap<String, PhiProfileSnapshot.ModuleState>();

        for (Map.Entry<String, PhiModuleManager.BatchModuleState> entry
                : batch.getModules().entrySet()) {
            PhiHudPlacement placement = batch.getHudPlacements().get(entry.getKey());
            PhiProfileSnapshot.Placement profilePlacement = placement != null
                    ? new PhiProfileSnapshot.Placement(placement.getAnchorX(),
                    placement.getAnchorY(), placement.getAnchorXPosition(),
                    placement.getAnchorYPosition(), placement.getScale()) : null;
            modules.put(entry.getKey(), new PhiProfileSnapshot.ModuleState(
                    entry.getValue().isEnabled(), entry.getValue().getSettings(),
                    profilePlacement));
        }
        return modules;
    }

    /**
     * Applies a complete module snapshot without writing any file.
     *
     * @param modules the complete target module map.
     * @return true when every module transition and HUD placement succeeded.
     */
    public boolean apply(Map<String, PhiProfileSnapshot.ModuleState> modules) {
        if (modules == null || !modules.keySet().equals(this.manager.captureBatchState()
                .getModules().keySet())) {
            return false;
        }

        Map<String, PhiModuleManager.BatchModuleState> batchModules =
                new LinkedHashMap<String, PhiModuleManager.BatchModuleState>();
        for (Map.Entry<String, PhiProfileSnapshot.ModuleState> entry : modules.entrySet()) {
            PhiProfileSnapshot.ModuleState state = entry.getValue();
            if (state == null) {
                return false;
            }
            batchModules.put(entry.getKey(),
                    new PhiModuleManager.BatchModuleState(state.isEnabled(),
                            state.getSettings()));
        }

        Map<String, PhiHudPlacement> placements =
                new LinkedHashMap<String, PhiHudPlacement>();
        for (PhiHudCatalog.Entry entry : PhiHudCatalog.getEntries()) {
            PhiProfileSnapshot.ModuleState state = modules.get(entry.getModuleId());
            if (state != null && state.getPlacement() != null) {
                PhiHudPlacement placement = new PhiHudPlacement(
                        entry.getDefaultAnchorX(), entry.getDefaultAnchorY(),
                        entry.getDefaultCenterX(), entry.getDefaultCenterY())
                        .withAnchor(state.getPlacement().getAnchorX(),
                                state.getPlacement().getAnchorY(),
                                state.getPlacement().getAnchorXPosition(),
                                state.getPlacement().getAnchorYPosition())
                        .withScale(state.getPlacement().getScale());
                placements.put(entry.getId(), placement);
            }
        }

        return this.manager.applyBatchState(
                new PhiModuleManager.BatchState(batchModules, placements)).isSuccess();
    }

    /** @return true when the complete module/HUD state was persisted. */
    public boolean persist() {
        return this.manager.persistBatchState();
    }
}
