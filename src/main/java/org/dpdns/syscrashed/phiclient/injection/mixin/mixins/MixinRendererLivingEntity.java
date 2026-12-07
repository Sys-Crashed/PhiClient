package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.render.PhiEntityCulling;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;

/**
 * Cancels the model pass of an entity that the occlusion query reported as hidden (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>Vanilla renders the name tag from the same {@code doRender} method, so cancelling the whole
 * method would hide names too. The mixin therefore re-renders the name explicitly after the cancel;
 * {@code renderName} keeps its own team, visibility and distance checks.</p>
 */
@Mixin(RendererLivingEntity.class)
public abstract class MixinRendererLivingEntity {

    /**
     * Skips the model and layers of a hidden entity, then draws its name tag if it has one.
     *
     * @param entity       the living entity about to be rendered.
     * @param x            camera-relative X position.
     * @param y            camera-relative Y position.
     * @param z            camera-relative Z position.
     * @param yaw          entity yaw.
     * @param partialTicks partial ticks.
     * @param ci           cancellation callback.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    @Inject(method = "doRender", at = @At("HEAD"), cancellable = true)
    private void phi$cullOccluded(EntityLivingBase entity, double x, double y, double z,
            float yaw, float partialTicks, CallbackInfo ci) {
        PhiEntityCulling culling = PhiEntityCulling.get();
        if (!culling.shouldCull(entity)) {
            return;
        }

        ci.cancel();
        try {
            ((RendererLivingEntity) (Object) this).renderName(entity, x, y, z);
        } catch (Throwable ignored) {
            // A name-tag failure must not break the entity pass.
        }
    }
}
