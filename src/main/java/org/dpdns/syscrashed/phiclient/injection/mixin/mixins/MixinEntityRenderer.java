package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.entity.Entity;

import org.dpdns.syscrashed.phiclient.management.event.impl.EventRenderFrame;
import org.dpdns.syscrashed.phiclient.management.module.impl.MotionBlurModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.OldAnimationsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.ZoomModule;
import org.dpdns.syscrashed.phiclient.management.perf.PhiPerfProbe;
import org.dpdns.syscrashed.phiclient.management.render.MotionBlurRenderer;
import org.dpdns.syscrashed.phiclient.management.render.OldAnimationSneakState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Measurement-only mixin onto vanilla {@link EntityRenderer}
 * (package {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>In 1.8.9 there is no {@code GameRenderer}: world drawing lives in
 * {@code EntityRenderer.renderWorld}, and the same class also draws the HUD and the current
 * {@code GuiScreen} inside {@code updateCameraAndRender}. The two boundaries below let
 * {@link PhiPerfProbe} report world time and derived GUI time without touching any render call.</p>
 *
 * <ul>
 *   <li>{@code updateCameraAndRender}: whole render section (world + HUD + screen).</li>
 *   <li>{@code renderWorld}: world-only section, subtracted from the render section to obtain GUI.</li>
 * </ul>
 */
@Mixin(EntityRenderer.class)
public class MixinEntityRenderer {

    @Unique
    private final OldAnimationSneakState phi$oldAnimationSneakState =
            new OldAnimationSneakState();

    @Unique
    private Entity phi$oldAnimationViewEntity;

    @Inject(method = "updateCameraAndRender", at = @At("HEAD"))
    private void phi$renderStart(float partialTicks, long nanoTime, CallbackInfo ci) {
        MotionBlurRenderer.get().beginFrame();
        PhiPerfProbe.get().markRenderStart();
        new EventRenderFrame().call();
    }

    @Inject(method = "updateCameraAndRender", at = @At("RETURN"))
    private void phi$renderEnd(float partialTicks, long nanoTime, CallbackInfo ci) {
        PhiPerfProbe.get().markRenderEnd();
    }

    @Inject(method = "renderWorld", at = @At("HEAD"))
    private void phi$worldStart(float partialTicks, long finishTimeNano, CallbackInfo ci) {
        PhiPerfProbe.get().markWorldStart();
    }

    @Inject(method = "renderWorld", at = @At("RETURN"))
    private void phi$worldEnd(float partialTicks, long finishTimeNano, CallbackInfo ci) {
        PhiPerfProbe.get().markWorldEnd();
    }

    /**
     * Applies Motion Blur after world and world-shader rendering but before the main framebuffer is
     * rebound for the HUD and current screen.
     *
     * @param partialTicks the current render interpolation factor.
     * @param nanoTime     the frame's render time.
     * @param ci           callback info.
     */
    @Inject(
            method = "updateCameraAndRender",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/shader/Framebuffer;bindFramebuffer(Z)V",
                    shift = At.Shift.BEFORE
            )
    )
    private void phi$applyMotionBlur(float partialTicks, long nanoTime, CallbackInfo ci) {
        MotionBlurModule module = MotionBlurModule.getActive();
        if (module != null && module.getMode() == MotionBlurModule.Mode.SHADER) {
            MotionBlurRenderer.get().render(partialTicks, module.getAmount());
        }
    }

    /**
     * Multiplies the vanilla FOV result by the active Zoom multiplier without changing the
     * player's saved FOV setting.
     *
     * @param partialTicks  the frame interpolation value.
     * @param useFOVSetting whether the vanilla calculation uses the FOV setting.
     * @param cir           the vanilla return value.
     */
    @Inject(method = "getFOVModifier", at = @At("RETURN"), cancellable = true)
    private void phi$applyZoomFov(float partialTicks, boolean useFOVSetting,
            CallbackInfoReturnable<Float> cir) {
        ZoomModule module = ZoomModule.getActive();
        if (module != null) {
            cir.setReturnValue(cir.getReturnValue().floatValue() * module.getFovMultiplier());
        }
    }

    /**
     * Samples the render-view eye height every render update so enabling the old sneak switch
     * cannot cause a one-frame camera jump.
     *
     * @param ci callback info.
     */
    @Inject(method = "updateRenderer", at = @At("HEAD"))
    private void phi$sampleOldAnimationEyeHeight(CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getMinecraft();
        Entity entity = minecraft != null ? minecraft.getRenderViewEntity() : null;
        if (entity == null) {
            this.phi$oldAnimationViewEntity = null;
            return;
        }
        if (entity != this.phi$oldAnimationViewEntity) {
            this.phi$oldAnimationViewEntity = entity;
            this.phi$oldAnimationSneakState.reset();
        }
        this.phi$oldAnimationSneakState.sample(entity.getEyeHeight());
    }

    /**
     * Uses the legacy interpolated eye height for the world camera.
     *
     * @param entity       the render-view entity.
     * @param partialTicks frame interpolation factor.
     * @return the legacy sneak eye height or the exact vanilla value.
     */
    @Redirect(
            method = "orientCamera",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/Entity;getEyeHeight()F"
            )
    )
    private float phi$oldSneakCameraEyeHeight(Entity entity, float partialTicks) {
        OldAnimationsModule module = OldAnimationsModule.getActive();
        if (module != null && module.isSneak()) {
            return this.phi$oldAnimationSneakState.interpolate(partialTicks,
                    entity.getEyeHeight());
        }
        return entity.getEyeHeight();
    }

    /**
     * Keeps the debug world-direction gizmo aligned with the legacy camera eye height.
     *
     * @param entity       the render-view entity.
     * @param partialTicks frame interpolation factor.
     * @return the legacy sneak eye height or the exact vanilla value.
     */
    @Redirect(
            method = "renderWorldDirections",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/Entity;getEyeHeight()F"
            )
    )
    private float phi$oldSneakDirectionEyeHeight(Entity entity, float partialTicks) {
        OldAnimationsModule module = OldAnimationsModule.getActive();
        if (module != null && module.isSneak()) {
            return this.phi$oldAnimationSneakState.interpolate(partialTicks,
                    entity.getEyeHeight());
        }
        return entity.getEyeHeight();
    }
}
