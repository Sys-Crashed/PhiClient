package org.dpdns.syscrashed.phiclient.management.profile.section;

import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticManager;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSelection;

/**
 * Semantic Profile adapter for the local cosmetic selection and per-cosmetic settings (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile.section}).
 */
public final class PhiProfileCosmeticsSection {

    private final PhiCosmeticManager manager;

    /**
     * @param manager the authoritative cosmetic manager.
     */
    public PhiProfileCosmeticsSection(PhiCosmeticManager manager) {
        if (manager == null) {
            throw new IllegalArgumentException("Cosmetic manager must not be null.");
        }
        this.manager = manager;
    }

    /** @return the current complete cosmetic selection snapshot. */
    public PhiCosmeticSelection capture() {
        return this.manager.getSelection();
    }

    /**
     * Applies a cosmetic selection without writing any file.
     *
     * @param target the complete target selection.
     * @return true when the runtime selection is in effect.
     */
    public boolean apply(PhiCosmeticSelection target) {
        return this.manager.applySelectionWithoutSaving(target);
    }

    /** @return true when the current runtime cosmetic selection was persisted. */
    public boolean persist() {
        return this.manager.persistSelection();
    }
}
