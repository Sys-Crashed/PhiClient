package org.dpdns.syscrashed.phiclient.management.module.impl;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.management.event.EventTarget;
import org.dpdns.syscrashed.phiclient.management.event.impl.EventMouseScroll;
import org.dpdns.syscrashed.phiclient.management.event.impl.EventRenderFrame;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiBooleanSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiKeybindSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiNumberSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting;
import org.dpdns.syscrashed.phiclient.management.render.ZoomState;

import net.minecraft.client.Minecraft;

/**
 * Built-in camera zoom module definition (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.impl}).
 *
 * <p>The module owns the complete persisted zoom configuration and its transient runtime state.
 * While enabled and held in gameplay input, it narrows the rendered FOV, optionally adjusts the
 * multiplier with the wheel and temporarily owns the player's smooth-camera switch. Every exit
 * path restores the saved camera setting and base FOV without writing gameplay preferences.</p>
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
    private final ZoomState state = new ZoomState();
    private float lastRenderedFactor = 1.0F;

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

    /**
     * @return the enabled module instance, or {@code null} while it is unavailable or disabled.
     */
    public static ZoomModule getActive() {
        PhiModule module = PhiClient.getInstance().getModuleManager().getModule(ID);
        if (module instanceof ZoomModule && module.isEnabled()) {
            return (ZoomModule) module;
        }
        return null;
    }

    /**
     * @return the multiplier applied to the vanilla field-of-view result.
     */
    public float getFovMultiplier() {
        return this.state.getFovMultiplier(this.smoothZoom.getValue().booleanValue());
    }

    /**
     * @return the current held or released wheel-adjusted multiplier target.
     */
    public float getCurrentFactor() {
        return this.state.getCurrentFactor();
    }

    /**
     * Samples the bound key once per rendered frame and updates transient camera state.
     *
     * @param event the render-frame event.
     */
    @EventTarget
    public void onRenderFrame(EventRenderFrame event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        boolean shouldZoom = this.isEnabled() && this.keybind.isKeyDown();

        if (shouldZoom && !this.state.isActive()) {
            this.state.beginForDivisor(this.factor.getFloatValue());
            syncSmoothCamera(minecraft);
        } else if (!shouldZoom && this.state.isActive()) {
            this.state.release();
            syncSmoothCamera(minecraft);
        }

        if (this.state.isActive()) {
            syncSmoothCamera(minecraft);
        } else {
            restoreSmoothCamera(minecraft);
        }
        boolean smooth = this.smoothZoom.getValue().booleanValue();
        this.state.updateAnimation(smooth,
                this.zoomSpeed.getFloatValue(), System.nanoTime());
        float multiplier = this.state.getFovMultiplier(smooth);
        if (ZoomState.widensView(this.lastRenderedFactor, multiplier)) {
            markEntitiesDirty(minecraft);
        }
        this.lastRenderedFactor = multiplier;
    }

    /**
     * Adjusts the zoom multiplier with the wheel and cancels vanilla hotbar scrolling while the
     * module owns the gesture.
     *
     * @param event the cancellable wheel event.
     */
    @EventTarget
    public void onScroll(EventMouseScroll event) {
        if (!this.isEnabled() || !this.state.isActive()
                || !this.scroll.getValue().booleanValue()) {
            return;
        }

        event.cancel();
        this.state.scroll(event.getWheel());
    }

    @Override
    protected void onPrepare() {
        Minecraft minecraft = Minecraft.getMinecraft();
        boolean dirty = this.state.isActive()
                || Float.compare(this.state.getCurrentFactor(), 1.0F) != 0
                || Float.compare(this.lastRenderedFactor, 1.0F) != 0
                || this.state.hasSmoothCameraOverride();
        restoreSmoothCamera(minecraft);
        this.state.reset(System.nanoTime());
        this.lastRenderedFactor = 1.0F;
        if (dirty) {
            markEntitiesDirty(minecraft);
        }
    }

    @Override
    protected void onSettingChanged(PhiSetting<?> setting) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (SETTING_FACTOR.equals(setting.getKey()) && this.state.isActive()) {
            this.state.setCurrentFactor(1.0F / this.factor.getFloatValue());
        } else if (SETTING_SMOOTH_CAMERA.equals(setting.getKey())) {
            syncSmoothCamera(minecraft);
        } else if (SETTING_SMOOTH_ZOOM.equals(setting.getKey())
                || SETTING_ZOOM_SPEED.equals(setting.getKey())) {
            this.state.updateAnimation(this.smoothZoom.getValue().booleanValue(),
                    this.zoomSpeed.getFloatValue(), System.nanoTime());
        }
    }

    @Override
    protected void onCleanup() {
        Minecraft minecraft = Minecraft.getMinecraft();
        boolean dirty = this.state.isActive()
                || Float.compare(this.state.getCurrentFactor(), 1.0F) != 0
                || Float.compare(this.lastRenderedFactor, 1.0F) != 0
                || this.state.hasSmoothCameraOverride();
        restoreSmoothCamera(minecraft);
        this.state.reset(System.nanoTime());
        this.lastRenderedFactor = 1.0F;
        if (dirty) {
            markEntitiesDirty(minecraft);
        }
    }

    private void syncSmoothCamera(Minecraft minecraft) {
        if (minecraft == null || minecraft.gameSettings == null) {
            return;
        }
        if (this.state.isActive() && this.smoothCamera.getValue().booleanValue()) {
            if (!this.state.hasSmoothCameraOverride()) {
                this.state.captureSmoothCamera(minecraft.gameSettings.smoothCamera);
            }
            minecraft.gameSettings.smoothCamera = true;
        } else {
            restoreSmoothCamera(minecraft);
        }
    }

    private void restoreSmoothCamera(Minecraft minecraft) {
        if (minecraft == null || minecraft.gameSettings == null
                || !this.state.hasSmoothCameraOverride()) {
            return;
        }
        minecraft.gameSettings.smoothCamera = this.state.getPreviousSmoothCamera();
        this.state.clearSmoothCameraOverride();
    }

    private static void markEntitiesDirty(Minecraft minecraft) {
        if (minecraft != null && minecraft.renderGlobal != null) {
            minecraft.renderGlobal.setDisplayListEntitiesDirty();
        }
    }
}
