package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;

/**
 * Invoker for the protected player-layer registry (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>{@code RenderPlayer} installs vanilla layers through the protected {@code addLayer} method
 * inherited from {@link RendererLivingEntity}. This accessor mixin exposes that exact method so
 * the cosmetic layer does not replace or reorder vanilla layers.</p>
 */
@Mixin(RendererLivingEntity.class)
public interface MixinRendererLivingEntityLayers {

    /**
     * Adds one layer to a living-entity renderer.
     *
     * @param layer the layer to append.
     * @return the vanilla {@code addLayer} result.
     */
    @Invoker("addLayer")
    boolean phi$addLayer(LayerRenderer<AbstractClientPlayer> layer);
}
