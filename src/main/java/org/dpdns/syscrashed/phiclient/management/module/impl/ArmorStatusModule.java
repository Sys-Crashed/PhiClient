package org.dpdns.syscrashed.phiclient.management.module.impl;

import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiBooleanSetting;

/**
 * Built-in armor status display module definition (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.impl}).
 *
 * <p>The module owns the stable settings used by the GUI-GL armor HUD: slot direction and optional
 * vanilla durability bars. Its renderer reads the live player inventory on demand and never stores
 * world or player objects in persisted state.</p>
 */
public final class ArmorStatusModule extends PhiModule {

    /** Stable module identifier. */
    public static final String ID = "armor-status";

    /** Setting key controlling vertical slot layout. */
    public static final String SETTING_VERTICAL = "vertical";

    /** Setting key controlling vanilla durability bar rendering. */
    public static final String SETTING_SHOW_DURABILITY = "showDurability";

    private final PhiBooleanSetting vertical;
    private final PhiBooleanSetting showDurability;

    /**
     * Creates the armor status module with its default settings.
     */
    public ArmorStatusModule() {
        super(ID, PhiModuleCategory.HUD);
        this.vertical = addSetting(new PhiBooleanSetting(SETTING_VERTICAL, false));
        this.showDurability = addSetting(new PhiBooleanSetting(SETTING_SHOW_DURABILITY, false));
    }

    /**
     * @return whether armor slots are stacked vertically.
     */
    public boolean isVertical() {
        return this.vertical.getValue().booleanValue();
    }

    /**
     * @return whether vanilla durability bars are rendered under damaged armor.
     */
    public boolean isShowDurability() {
        return this.showDurability.getValue().booleanValue();
    }
}
