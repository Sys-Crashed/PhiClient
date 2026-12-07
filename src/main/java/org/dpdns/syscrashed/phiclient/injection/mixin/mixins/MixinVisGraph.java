package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import java.util.Queue;
import java.util.Set;

import org.dpdns.syscrashed.phiclient.injection.interfaces.IMixinVisGraph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.util.EnumFacing;

/**
 * Limits the flood-fill of the visibility query (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>{@code RenderGlobal} only needs to know whether a render chunk is visible from the current
 * side; collecting every face of a large connected cave is wasted work. When the per-instance flag
 * is set, the scan ends as soon as more than one face has been found - the result already proves
 * that the chunk is visible. Chunk compilation uses its own {@code VisGraph} without the flag, so
 * its full face data is unchanged.</p>
 *
 * <p>The stop condition is implemented by redirecting the queue's loop check instead of capturing
 * local variables, which keeps the injection stable across obfuscation and OptiFine builds.</p>
 */
@Mixin(VisGraph.class)
public abstract class MixinVisGraph implements IMixinVisGraph {

    /** Per-instance flag set only by the {@code RenderGlobal} visibility query. */
    @Unique
    private boolean phi$limitScan;

    /** Set once the current scan has collected enough faces to stop. */
    @Unique
    private boolean phi$stopScan;

    /**
     * Clears the stop flag for a new scan.
     *
     * @param faceIndex the face index the scan starts from.
     * @param cir       the return callback.
     */
    @Inject(method = "func_178604_a", at = @At("HEAD"))
    private void phi$resetStopFlag(int faceIndex, CallbackInfoReturnable<Set<EnumFacing>> cir) {
        this.phi$stopScan = false;
    }

    /**
     * Records that the current node already exposes more than one face.
     *
     * @param faceIndex the face index being expanded.
     * @param visible   the faces collected so far.
     * @param ci        the callback.
     */
    @Inject(method = "func_178610_a", at = @At("TAIL"))
    private void phi$markStop(int faceIndex, Set<EnumFacing> visible, CallbackInfo ci) {
        if (this.phi$limitScan && visible.size() > 1) {
            this.phi$stopScan = true;
        }
    }

    /**
     * Ends the flood-fill loop once the stop flag is set.
     *
     * <p>The redirected call is the loop condition {@code !queue.isEmpty()}, so reporting the queue
     * as empty is what terminates the scan.</p>
     *
     * @param queue the pending face queue.
     * @return true when the loop must stop.
     */
    @Redirect(
            method = "func_178604_a",
            at = @At(value = "INVOKE", target = "Ljava/util/Queue;isEmpty()Z"))
    private boolean phi$stopScanWhenReady(Queue<Integer> queue) {
        if (this.phi$limitScan && this.phi$stopScan) {
            return true;
        }
        return queue.isEmpty();
    }

    @Override
    public void setLimitScan(boolean limitScan) {
        this.phi$limitScan = limitScan;
    }
}
