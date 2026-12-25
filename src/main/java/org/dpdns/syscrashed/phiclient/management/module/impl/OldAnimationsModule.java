package org.dpdns.syscrashed.phiclient.management.module.impl;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiBooleanSetting;

/**
 * Built-in 1.7-style animation compatibility module definition (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.impl}).
 *
 * <p>The module owns independent Boolean switches for the visible legacy animation components.
 * Mixins query the enabled module instance through {@link #getActive()} and fall back to exact
 * vanilla behavior whenever the module or one of its switches is disabled.</p>
 */
public final class OldAnimationsModule extends PhiModule {

    /** Stable module identifier. */
    public static final String ID = "old-animations";

    /** Setting key controlling first-person swing and third-person blocking poses. */
    public static final String SETTING_BLOCK_HIT = "blockHit";

    /** Setting key controlling the old continuous block-hitting interaction. */
    public static final String SETTING_PUSHING = "pushing";

    /** Setting key controlling repeated block-hit particles while blocking. */
    public static final String SETTING_PUSHING_PARTICLES = "pushingParticles";

    /** Setting key controlling the legacy sneak eye-height and held-item behavior. */
    public static final String SETTING_SNEAK = "sneak";

    /** Setting key controlling the legacy health-bar damage blinking. */
    public static final String SETTING_HEALTH = "health";

    /** Setting key controlling the legacy armor hurt-flash brightness. */
    public static final String SETTING_ARMOR_DAMAGE = "armorDamage";

    /** Setting key controlling item-switch behavior when only stack data changes. */
    public static final String SETTING_ITEM_SWITCH = "itemSwitch";

    /** Setting key controlling the legacy flat held-item first-person pose. */
    public static final String SETTING_ROD = "rod";

    private final PhiBooleanSetting blockHit;
    private final PhiBooleanSetting pushing;
    private final PhiBooleanSetting pushingParticles;
    private final PhiBooleanSetting sneak;
    private final PhiBooleanSetting health;
    private final PhiBooleanSetting armorDamage;
    private final PhiBooleanSetting itemSwitch;
    private final PhiBooleanSetting rod;

    /**
     * Creates the Old Animations module with the same default switch selection as the reference
     * implementation.
     */
    public OldAnimationsModule() {
        super(ID, PhiModuleCategory.RENDER);
        this.blockHit = addSetting(new PhiBooleanSetting(SETTING_BLOCK_HIT, true));
        this.pushing = addSetting(new PhiBooleanSetting(SETTING_PUSHING, true));
        this.pushingParticles = addSetting(new PhiBooleanSetting(SETTING_PUSHING_PARTICLES, true));
        this.sneak = addSetting(new PhiBooleanSetting(SETTING_SNEAK, true));
        this.health = addSetting(new PhiBooleanSetting(SETTING_HEALTH, true));
        this.armorDamage = addSetting(new PhiBooleanSetting(SETTING_ARMOR_DAMAGE, false));
        this.itemSwitch = addSetting(new PhiBooleanSetting(SETTING_ITEM_SWITCH, false));
        this.rod = addSetting(new PhiBooleanSetting(SETTING_ROD, false));
    }

    /**
     * @return the enabled module instance, or {@code null} while it is unavailable or disabled.
     */
    public static OldAnimationsModule getActive() {
        PhiModule module = PhiClient.getInstance().getModuleManager().getModule(ID);
        if (module instanceof OldAnimationsModule && module.isEnabled()) {
            return (OldAnimationsModule) module;
        }
        return null;
    }

    /** @return whether legacy block-hit animation and interaction are enabled. */
    public boolean isBlockHit() {
        return this.blockHit.getValue().booleanValue();
    }

    /** @return whether continuous pushing interaction is enabled. */
    public boolean isPushing() {
        return this.pushing.getValue().booleanValue();
    }

    /** @return whether repeated pushing particles are enabled. */
    public boolean isPushingParticles() {
        return this.pushingParticles.getValue().booleanValue();
    }

    /** @return whether legacy sneak behavior is enabled. */
    public boolean isSneak() {
        return this.sneak.getValue().booleanValue();
    }

    /** @return whether legacy health-bar blinking is enabled. */
    public boolean isHealth() {
        return this.health.getValue().booleanValue();
    }

    /** @return whether legacy armor hurt-flash brightness is enabled. */
    public boolean isArmorDamage() {
        return this.armorDamage.getValue().booleanValue();
    }

    /** @return whether stack-data-only item updates suppress the re-equip animation. */
    public boolean isItemSwitch() {
        return this.itemSwitch.getValue().booleanValue();
    }

    /** @return whether flat first-person items use the legacy held pose. */
    public boolean isRod() {
        return this.rod.getValue().booleanValue();
    }
}
