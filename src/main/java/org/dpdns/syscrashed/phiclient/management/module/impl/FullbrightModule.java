package org.dpdns.syscrashed.phiclient.management.module.impl;

import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;

/**
 * Built-in Fullbright module definition (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.impl}).
 *
 * <p>Checkpoint C1 registers the module with no functional settings; the gamma read hook is added
 * in checkpoint C2.</p>
 */
public final class FullbrightModule extends PhiModule {

    /** Stable module identifier. */
    public static final String ID = "fullbright";

    /**
     * Creates the Fullbright module.
     */
    public FullbrightModule() {
        super(ID, PhiModuleCategory.PLAYER);
    }
}
