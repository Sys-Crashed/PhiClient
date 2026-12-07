package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.injection.interfaces.IMixinVisGraph;
import org.dpdns.syscrashed.phiclient.management.render.PhiEntityCulling;
import org.dpdns.syscrashed.phiclient.management.settings.PhiPerformanceConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;

/**
 * Marks the visibility-query {@code VisGraph} of {@code RenderGlobal} (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>{@code RenderGlobal#getVisibleFacings} builds a temporary graph to decide which faces of a
 * render chunk are visible. Redirecting its {@code addBlock} call lets the graph know that it is
 * the cheap query instance, so {@link MixinVisGraph} may stop the flood-fill early. The switch
 * keeps the redirect inert when the optimization is off.</p>
 */
@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobal {

    /**
     * Marks the graph as a visibility query before its first block is added.
     *
     * @param visGraph the query graph.
     * @param pos      the block being added.
     */
    @Redirect(
            method = "getVisibleFacings",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/chunk/VisGraph;func_178606_a(Lnet/minecraft/util/BlockPos;)V"))
    private void phi$limitVisGraphScan(VisGraph visGraph, BlockPos pos) {
        if (PhiPerformanceConfig.get().isLimitVisGraphDepth()) {
            ((IMixinVisGraph) visGraph).setLimitScan(true);
        }
        visGraph.func_178606_a(pos);
    }

    /**
     * Opens the entity pass so the occlusion manager may cull living entities.
     *
     * @param viewEntity   the camera entity.
     * @param camera       the culling camera.
     * @param partialTicks partial ticks.
     * @param ci           the callback.
     */
    @Inject(method = "renderEntities", at = @At("HEAD"))
    private void phi$beginEntityCulling(Entity viewEntity, ICamera camera, float partialTicks,
            CallbackInfo ci) {
        PhiEntityCulling.get().setCullingActive(true);
    }

    /**
     * Closes the entity pass again.
     *
     * @param viewEntity   the camera entity.
     * @param camera       the culling camera.
     * @param partialTicks partial ticks.
     * @param ci           the callback.
     */
    @Inject(method = "renderEntities", at = @At("RETURN"))
    private void phi$endEntityCulling(Entity viewEntity, ICamera camera, float partialTicks,
            CallbackInfo ci) {
        PhiEntityCulling.get().setCullingActive(false);
    }
}
