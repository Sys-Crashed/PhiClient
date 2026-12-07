package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import net.minecraft.client.renderer.EntityRenderer;

import org.dpdns.syscrashed.phiclient.management.perf.PhiPerfProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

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

    @Inject(method = "updateCameraAndRender", at = @At("HEAD"))
    private void phi$renderStart(float partialTicks, long nanoTime, CallbackInfo ci) {
        PhiPerfProbe.get().markRenderStart();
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
}
