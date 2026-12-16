package org.dpdns.syscrashed.phiclient.management.module.impl;

import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiBooleanSetting;

/**
 * Built-in CPS display module definition (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.impl}).
 *
 * <p>Checkpoint C1 registers the module and its persisted setting; click observation and HUD
 * rendering are connected in later checkpoints.</p>
 */
public final class CpsModule extends PhiModule {

    /** Stable module identifier. */
    public static final String ID = "cps";

    /** Setting key controlling right-click inclusion. */
    public static final String SETTING_SHOW_RIGHT_CLICK = "showRightClick";

    private final PhiBooleanSetting showRightClick;

    /**
     * Creates the CPS module with its default settings.
     */
    public CpsModule() {
        super(ID, PhiModuleCategory.HUD);
        this.showRightClick = addSetting(new PhiBooleanSetting(SETTING_SHOW_RIGHT_CLICK, true));
    }

    /**
     * @return whether right clicks are included in the CPS count.
     */
    public boolean isShowRightClick() {
        return this.showRightClick.getValue().booleanValue();
    }
}
