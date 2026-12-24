package org.dpdns.syscrashed.phiclient.management.module.impl;

import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiBooleanSetting;

/**
 * Built-in Server IP display module definition (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.impl}).
 *
 * <p>The module owns the stable setting used by the Server IP HUD renderer. The renderer reads the
 * active connection from the platform game-state boundary on demand, so no world or server object
 * is retained in module state, configuration or Profile data.</p>
 */
public final class ServerIpModule extends PhiModule {

    /** Stable module identifier. */
    public static final String ID = "server-ip";

    /** Setting key controlling the module icon on the left side of the HUD panel. */
    public static final String SETTING_SHOW_ICON = "showIcon";

    private final PhiBooleanSetting showIcon;

    /**
     * Creates the Server IP module with its default settings.
     */
    public ServerIpModule() {
        super(ID, PhiModuleCategory.HUD);
        this.showIcon = addSetting(new PhiBooleanSetting(SETTING_SHOW_ICON, true));
    }

    /**
     * @return whether the module icon should appear on the left side of the HUD panel.
     */
    public boolean isShowIcon() {
        return this.showIcon.getValue().booleanValue();
    }
}
