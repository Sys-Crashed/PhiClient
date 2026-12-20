package org.dpdns.syscrashed.phiclient.management.module.impl;

import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiBooleanSetting;

/**
 * Built-in KeyStroke display module definition (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.impl}).
 *
 * <p>The module owns the optional space-bar and unmarked settings. Its HUD renderer reads the live
 * movement and jump bindings on demand, so rebinding keys updates both labels and highlights without
 * restarting the module.</p>
 */
public final class KeyStrokeModule extends PhiModule {

    /** Stable module identifier. */
    public static final String ID = "keystroke";

    /** Setting key controlling the optional space bar row. */
    public static final String SETTING_SHOW_SPACE = "showSpace";

    /** Setting key controlling whether key labels are hidden. */
    public static final String SETTING_UNMARKED = "unmarked";

    private final PhiBooleanSetting showSpace;
    private final PhiBooleanSetting unmarked;

    /**
     * Creates the KeyStroke module with its default settings.
     */
    public KeyStrokeModule() {
        super(ID, PhiModuleCategory.HUD);
        this.showSpace = addSetting(new PhiBooleanSetting(SETTING_SHOW_SPACE, true));
        this.unmarked = addSetting(new PhiBooleanSetting(SETTING_UNMARKED, false));
    }

    /**
     * @return whether the space bar row is shown.
     */
    public boolean isShowSpace() {
        return this.showSpace.getValue().booleanValue();
    }

    /**
     * @return whether key labels are hidden while the key surfaces and highlights remain visible.
     */
    public boolean isUnmarked() {
        return this.unmarked.getValue().booleanValue();
    }
}
