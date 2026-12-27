package org.dpdns.syscrashed.phiclient.management.module.impl;

import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiBooleanSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiKeybindSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiNumberSetting;

/**
 * Built-in camera zoom module definition (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.impl}).
 *
 * <p>The module owns the complete persisted zoom configuration. Its runtime input and camera
 * behavior are supplied by the same module instance after registration.</p>
 */
public final class ZoomModule extends PhiModule {

    /** Stable module identifier. */
    public static final String ID = "zoom";

    /** Setting key enabling wheel adjustments while zooming. */
    public static final String SETTING_SCROLL = "scroll";

    /** Setting key enabling animated factor transitions. */
    public static final String SETTING_SMOOTH_ZOOM = "smoothZoom";

    /** Setting key controlling the smooth transition speed. */
    public static final String SETTING_ZOOM_SPEED = "zoomSpeed";

    /** Setting key controlling the held zoom divisor. */
    public static final String SETTING_FACTOR = "factor";

    /** Setting key enabling temporary smooth camera movement while zooming. */
    public static final String SETTING_SMOOTH_CAMERA = "smoothCamera";

    /** Setting key storing the held zoom key. */
    public static final String SETTING_KEYBIND = "keybind";

    /** Default smooth transition speed. */
    public static final float DEFAULT_ZOOM_SPEED = 14.0F;

    /** Minimum smooth transition speed. */
    public static final float MIN_ZOOM_SPEED = 5.0F;

    /** Maximum smooth transition speed. */
    public static final float MAX_ZOOM_SPEED = 20.0F;

    /** Default held zoom divisor. */
    public static final float DEFAULT_FACTOR = 4.0F;

    /** Minimum held zoom divisor. */
    public static final float MIN_FACTOR = 2.0F;

    /** Maximum held zoom divisor. */
    public static final float MAX_FACTOR = 15.0F;

    private final PhiBooleanSetting scroll;
    private final PhiBooleanSetting smoothZoom;
    private final PhiNumberSetting zoomSpeed;
    private final PhiNumberSetting factor;
    private final PhiBooleanSetting smoothCamera;
    private final PhiKeybindSetting keybind;

    /**
     * Creates the Zoom module with the approved setting order and defaults.
     */
    public ZoomModule() {
        super(ID, PhiModuleCategory.PLAYER);
        this.scroll = addSetting(new PhiBooleanSetting(SETTING_SCROLL, false));
        this.smoothZoom = addSetting(new PhiBooleanSetting(SETTING_SMOOTH_ZOOM, false));
        this.zoomSpeed = addSetting(new PhiNumberSetting(SETTING_ZOOM_SPEED, DEFAULT_ZOOM_SPEED,
                MIN_ZOOM_SPEED, MAX_ZOOM_SPEED, 1.0F));
        this.factor = addSetting(new PhiNumberSetting(SETTING_FACTOR, DEFAULT_FACTOR,
                MIN_FACTOR, MAX_FACTOR, 1.0F));
        this.smoothCamera = addSetting(new PhiBooleanSetting(SETTING_SMOOTH_CAMERA, true));
        this.keybind = addSetting(new PhiKeybindSetting(SETTING_KEYBIND,
                PhiKeybindSetting.DEFAULT_KEY));
    }

    /** @return whether wheel adjustment is enabled while zooming. */
    public boolean isScroll() {
        return this.scroll.getValue().booleanValue();
    }

    /** @return whether zoom factor changes are animated. */
    public boolean isSmoothZoom() {
        return this.smoothZoom.getValue().booleanValue();
    }

    /** @return the smooth transition speed. */
    public float getZoomSpeed() {
        return this.zoomSpeed.getFloatValue();
    }

    /** @return the held zoom divisor. */
    public float getFactor() {
        return this.factor.getFloatValue();
    }

    /** @return whether smooth camera movement is temporarily enabled while zooming. */
    public boolean isSmoothCamera() {
        return this.smoothCamera.getValue().booleanValue();
    }

    /** @return the configured keybind setting. */
    public PhiKeybindSetting getKeybindSetting() {
        return this.keybind;
    }
}
