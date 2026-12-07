package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import java.util.Queue;
import java.util.Set;

import org.dpdns.syscrashed.phiclient.injection.interfaces.IMixinVisGraph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.util.EnumFacing;

/**
 * Limits the flood-fill of the visibility query (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>{@code RenderGlobal} only needs to know whether a render chunk is visible from the current
 * side; collecting every face of a large connected cave is wasted work. When the per-instance flag
 * is set, the scan returns as soon as more than one face has been found - the result already proves
 * that the chunk is visible. Chunk compilation uses its own {@code VisGraph} without the flag, so
 * its full face data is unchanged.</p>
 */
@Mixin(VisGraph.class)
public abstract class MixinVisGraph implements IMixinVisGraph {

    /** Per-instance flag set only by the {@code RenderGlobal} visibility query. */
    @Unique
    private boolean phi$limitScan;

    /**
     * Stops the scan once the graph has collected more than one visible face.
     *
     * @param faceIndex the face index the scan started from.
     * @param cir       the return callback.
     * @param visible   the faces collected so far.
     * @param queue     the pending face queue.
     * @param current   the face currently being expanded.
     */
    @Inject(
            method = "func_178604_a",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/chunk/VisGraph;func_178610_a(ILjava/util/Set;)V",
                    shift = At.Shift.AFTER),
            locals = LocalCapture.CAPTURE_FAILSOFT,
            cancellable = true)
    private void phi$limitScan(int faceIndex, CallbackInfoReturnable<Set<EnumFacing>> cir,
            Set<EnumFacing> visible, Queue<Integer> queue, int current) {
        if (this.phi$limitScan && visible.size() > 1) {
            cir.setReturnValue(visible);
        }
    }

    @Override
    public void setLimitScan(boolean limitScan) {
        this.phi$limitScan = limitScan;
    }
}
