package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.compat.optifine.OptiFineCompat;
import org.dpdns.syscrashed.phiclient.injection.interfaces.IMixinVisGraph;
import org.dpdns.syscrashed.phiclient.management.render.PhiEntityCulling;
import org.dpdns.syscrashed.phiclient.management.settings.PhiPerformanceConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;

/**
 * Coordinates world-render hooks on {@code RenderGlobal} (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>The existing hooks mark the temporary visibility-query graph, open and close the living-entity
 * culling pass, and keep OptiFine custom sky layers visible when the vanilla void fallback would
 * otherwise paint over their lower hemisphere. Every redirect remains inert outside its exact
 * condition, so vanilla rendering and the performance switches retain their original behavior.</p>
 */
@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobal {

    @Shadow
    private VertexBuffer sky2VBO;

    @Shadow
    private int glSkyList2;

    @Unique
    private boolean phi$keepCustomSkyVisible;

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

    /**
     * Starts the narrow custom-sky visibility scope for this sky pass.
     *
     * @param partialTicks partial ticks.
     * @param pass         the render pass.
     * @param ci           the callback.
     */
    @Inject(method = "renderSky(FI)V", at = @At("HEAD"))
    private void phi$beginCustomSkyVoidFix(float partialTicks, int pass, CallbackInfo ci) {
        this.phi$keepCustomSkyVisible = phi$shouldKeepCustomSkyVisible(partialTicks);
    }

    /**
     * Ends the custom-sky visibility scope after the sky pass.
     *
     * @param partialTicks partial ticks.
     * @param pass         the render pass.
     * @param ci           the callback.
     */
    @Inject(method = "renderSky(FI)V", at = @At("RETURN"))
    private void phi$endCustomSkyVoidFix(float partialTicks, int pass, CallbackInfo ci) {
        this.phi$keepCustomSkyVisible = false;
    }

    /**
     * Drops the vanilla black void wall pass when OptiFine has already rendered a custom lower
     * hemisphere.
     *
     * <p>In both vanilla 1.8.9 and OptiFine M5 this is the fourth Tessellator draw in
     * {@code renderSky}: sunset fan, sun, moon, then the black void walls. The tessellator is
     * finished and reset without uploading the discarded geometry.</p>
     *
     * @param tessellator the tessellator used by the sky pass.
     */
    @Redirect(
            method = "renderSky(FI)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/Tessellator;draw()V",
                    ordinal = 3))
    private void phi$skipVoidBlackWalls(Tessellator tessellator) {
        if (!this.phi$keepCustomSkyVisible) {
            tessellator.draw();
            return;
        }

        WorldRenderer worldRenderer = tessellator.getWorldRenderer();
        worldRenderer.finishDrawing();
        worldRenderer.reset();
        GlStateManager.resetColor();
    }

    /**
     * Drops the vanilla lower sky buffer after OptiFine's custom sky pass when the player is in
     * the void. The top sky buffer and star buffer remain untouched.
     *
     * @param buffer   the vertex buffer being drawn.
     * @param drawMode the OpenGL draw mode.
     */
    @Redirect(
            method = "renderSky(FI)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/vertex/VertexBuffer;drawArrays(I)V"))
    private void phi$skipVoidSkyBuffer(VertexBuffer buffer, int drawMode) {
        if (!this.phi$keepCustomSkyVisible || buffer != this.sky2VBO) {
            buffer.drawArrays(drawMode);
        }
    }

    /**
     * Drops the display-list fallback of the lower sky buffer when VBOs are disabled. The top
     * sky list and star list remain untouched.
     *
     * @param list the OpenGL display-list id.
     */
    @Redirect(
            method = "renderSky(FI)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/GlStateManager;callList(I)V"))
    private void phi$skipVoidSkyList(int list) {
        if (!this.phi$keepCustomSkyVisible || list != this.glSkyList2) {
            GlStateManager.callList(list);
        }
    }

    /**
     * Returns whether the current sky pass is below the horizon with an OptiFine custom sky that
     * would otherwise be overwritten by the vanilla void fallback geometry.
     *
     * @param partialTicks partial ticks.
     * @return true only for an OptiFine-driven overworld-like sky below the horizon.
     */
    @Unique
    private boolean phi$shouldKeepCustomSkyVisible(float partialTicks) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.thePlayer == null || minecraft.theWorld == null) {
            return false;
        }

        WorldClient world = minecraft.theWorld;
        if (world.provider == null || world.provider.getDimensionId() == 1
                || !world.provider.isSurfaceWorld()) {
            return false;
        }
        if (OptiFineCompat.isShadersEnabled()) {
            return false;
        }

        double eyeY = minecraft.thePlayer.getPositionEyes(partialTicks).yCoord;
        return eyeY < world.getHorizon() && OptiFineCompat.hasCustomSky(world);
    }
}
