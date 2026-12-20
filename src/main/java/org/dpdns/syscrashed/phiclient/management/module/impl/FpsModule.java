package org.dpdns.syscrashed.phiclient.management.module.impl;

import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiBooleanSetting;

/**
 * Built-in FPS display module definition (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.impl}).
 *
 * <p>Checkpoint C1 registers the module and its persisted setting; the HUD renderer is connected
 * in a later checkpoint.</p>
 */
public final class FpsModule extends PhiModule {

    /** Stable module identifier. */
    public static final String ID = "fps";

    /** Setting key controlling the FPS label. */
    public static final String SETTING_SHOW_LABEL = "showLabel";

    /** Setting key controlling the module icon on the left side of the HUD panel. */
    public static final String SETTING_SHOW_ICON = "showIcon";

    private final PhiBooleanSetting showLabel;
    private final PhiBooleanSetting showIcon;

    /**
     * Creates the FPS module with its default settings.
     */
    public FpsModule() {
        super(ID, PhiModuleCategory.HUD);
        this.showLabel = addSetting(new PhiBooleanSetting(SETTING_SHOW_LABEL, true));
        this.showIcon = addSetting(new PhiBooleanSetting(SETTING_SHOW_ICON, true));
    }

    /**
     * @return whether the FPS label should be shown.
     */
    public boolean isShowLabel() {
        return this.showLabel.getValue().booleanValue();
    }

    /**
     * @return whether the module icon should appear on the left side of the HUD panel.
     */
    public boolean isShowIcon() {
        return this.showIcon.getValue().booleanValue();
    }
}
