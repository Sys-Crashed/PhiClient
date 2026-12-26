package org.dpdns.syscrashed.phiclient.management.module.impl;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiChoiceSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiNumberSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting;
import org.dpdns.syscrashed.phiclient.management.render.MotionBlurRenderer;

/**
 * Built-in temporal motion-blur module definition (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.impl}).
 *
 * <p>The module is a world-rendering effect rather than a HUD entry. Its enabled state owns the
 * renderer lifecycle; Mixins query {@link #getActive()} and leave the vanilla path untouched while
 * the module is unavailable or disabled.</p>
 */
public final class MotionBlurModule extends PhiModule {

    /** Stable module identifier. */
    public static final String ID = "motion-blur";

    /** Setting key selecting the accumulation implementation. */
    public static final String SETTING_TYPE = "type";

    /** Setting key controlling the previous-frame mix amount. */
    public static final String SETTING_AMOUNT = "amount";

    /** SoarClient default amount. */
    public static final float DEFAULT_AMOUNT = 0.5F;

    /** SoarClient minimum amount. */
    public static final float MIN_AMOUNT = 0.1F;

    /** SoarClient maximum amount. */
    public static final float MAX_AMOUNT = 0.9F;

    /** UI step used by the amount slider. */
    public static final float AMOUNT_STEP = 0.01F;

    /**
     * Motion-blur implementation selected by the SoarClient {@code type} setting.
     */
    public enum Mode {

        /** Legacy OpenGL accumulation-buffer afterimage mode. */
        ACCUM,

        /** SoarClient {@code ShaderGroup} post-process mode. */
        SHADER
    }

    private final PhiChoiceSetting<Mode> type;
    private final PhiNumberSetting amount;

    /**
     * Creates the Motion Blur module.
     */
    public MotionBlurModule() {
        super(ID, PhiModuleCategory.RENDER);
        this.type = addSetting(new PhiChoiceSetting<Mode>(SETTING_TYPE, Mode.class, Mode.SHADER));
        this.amount = addSetting(new PhiNumberSetting(SETTING_AMOUNT, DEFAULT_AMOUNT,
                MIN_AMOUNT, MAX_AMOUNT, AMOUNT_STEP));
    }

    /**
     * @return the enabled module instance, or {@code null} while it is unavailable or disabled.
     */
    public static MotionBlurModule getActive() {
        PhiModule module = PhiClient.getInstance().getModuleManager().getModule(ID);
        if (module instanceof MotionBlurModule && module.isEnabled()) {
            return (MotionBlurModule) module;
        }
        return null;
    }

    /**
     * @return the selected motion-blur implementation.
     */
    public Mode getMode() {
        return this.type.getValue();
    }

    /**
     * @return the previous-frame mix amount in {@code [0.1, 0.9]}.
     */
    public float getAmount() {
        return this.amount.getFloatValue();
    }

    @Override
    protected void onPrepare() {
        MotionBlurRenderer.get().reset();
    }

    @Override
    protected void onSettingChanged(PhiSetting<?> setting) {
        if (SETTING_TYPE.equals(setting.getKey())) {
            MotionBlurRenderer.get().reset();
        }
    }

    @Override
    protected void onCleanup() {
        MotionBlurRenderer.get().delete();
    }
}
