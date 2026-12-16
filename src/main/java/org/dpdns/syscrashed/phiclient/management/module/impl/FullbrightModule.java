package org.dpdns.syscrashed.phiclient.management.module.impl;

import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.event.EventTarget;
import org.dpdns.syscrashed.phiclient.management.event.impl.EventGamma;

/**
 * Built-in Fullbright module definition (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.impl}).
 *
 * <p>While enabled, the module answers gamma-read events with a bright override. It never writes
 * the override back to {@code GameSettings}, so disabling the module restores the player's saved
 * value immediately.</p>
 */
public final class FullbrightModule extends PhiModule {

    /** Stable module identifier. */
    public static final String ID = "fullbright";

    /** Gamma value returned to the lightmap calculation while fullbright is active. */
    public static final float OVERRIDE_GAMMA = 20.0F;

    /**
     * Creates the Fullbright module.
     */
    public FullbrightModule() {
        super(ID, PhiModuleCategory.PLAYER);
    }

    /**
     * Replaces the gamma read result for the current lightmap calculation.
     *
     * @param event the writable gamma-read event.
     */
    @EventTarget
    public void onGamma(EventGamma event) {
        event.setGamma(OVERRIDE_GAMMA);
    }
}
