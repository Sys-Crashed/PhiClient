package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;

/**
 * Installs the single client cosmetic layer on player renderers (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>Both {@link RenderPlayer} constructors delegate to the two-argument constructor, so injecting
 * at its return installs exactly one layer for wide-arm and slim-arm renderers alike.</p>
 */
@Mixin(RenderPlayer.class)
public abstract class MixinRenderPlayer {

    /**
     * Appends the cosmetic layer after all vanilla layers.
     *
     * @param renderManager the render manager.
     * @param smallArms whether this renderer uses the slim-arm model.
     * @param ci the constructor callback.
     */
    @Inject(method = "<init>(Lnet/minecraft/client/renderer/entity/RenderManager;Z)V",
            at = @At("RETURN"))
    private void phi$addCosmeticLayer(RenderManager renderManager, boolean smallArms,
                                      CallbackInfo ci) {
        RenderPlayer renderer = (RenderPlayer) (Object) this;
        ((MixinRendererLivingEntityLayers) renderer)
                .phi$addLayer(new PhiCosmeticLayer(renderer));
    }
}
