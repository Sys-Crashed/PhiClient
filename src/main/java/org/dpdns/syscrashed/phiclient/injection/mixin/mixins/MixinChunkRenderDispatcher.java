package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.settings.PhiPerformanceConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;

/**
 * Paces chunk rebuilds to leave more CPU time for rendering (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>{@code ChunkRenderWorker} calls {@code getNextChunkUpdate} in a tight loop on its own thread
 * and rebuilds every dirty render chunk as fast as possible. A short pause after each update lowers
 * the rebuild burst while the player is stationary, at the cost of a slightly slower reaction while
 * moving. The switch is off by default and only active when enabled in
 * {@code performance.properties}.</p>
 */
@Mixin(ChunkRenderDispatcher.class)
public abstract class MixinChunkRenderDispatcher {

    /** Delay inserted between two chunk rebuilds when the switch is on. */
    private static final long PHI_CHUNK_UPDATE_DELAY_MS = 75L;

    /**
     * Sleeps before the worker picks up the next rebuild task.
     *
     * @param cir the return callback.
     * @throws InterruptedException when the client stops the chunk worker.
     */
    @Inject(method = "getNextChunkUpdate", at = @At("HEAD"))
    private void phi$delayChunkUpdate(CallbackInfoReturnable<ChunkCompileTaskGenerator> cir)
            throws InterruptedException {
        if (PhiPerformanceConfig.get().isChunkUpdateDelay()) {
            Thread.sleep(PHI_CHUNK_UPDATE_DELAY_MS);
        }
    }
}
