package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.module.impl.OldAnimationsModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;

/**
 * Third-person old-animation pose hooks on {@link LayerHeldItem} (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>The hooks move the legacy sneak offset to the arm-root position and add the 1.7 blocking
 * pose only while the module and its matching switches are active.</p>
 */
@Mixin(LayerHeldItem.class)
public class MixinLayerHeldItem {

    /**
     * Applies the legacy sneak offset before the biped arm is transformed.
     *
     * @param entity        the rendered living entity.
     * @param limbSwing     vanilla limb-swing progress.
     * @param limbDistance  vanilla limb-swing amount.
     * @param partialTicks  frame interpolation factor.
     * @param ageInTicks    entity age.
     * @param headYaw       head yaw.
     * @param headPitch     head pitch.
     * @param scale         model scale.
     * @param ci            callback info.
     */
    @Inject(
            method = "doRenderLayer",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/ModelBiped;postRenderArm(F)V",
                    shift = At.Shift.BEFORE
            )
    )
    private void phi$applyOldSneakRoot(EntityLivingBase entity, float limbSwing,
            float limbDistance, float partialTicks, float ageInTicks, float headYaw,
            float headPitch, float scale, CallbackInfo ci) {
        OldAnimationsModule module = OldAnimationsModule.getActive();
        if (module != null && module.isSneak() && entity.isSneaking()) {
            GlStateManager.translate(0.0F, 0.203125F, 0.0F);
        }
    }

    /**
     * Applies the old held-item pose before vanilla's flat-block transform.
     *
     * @param entity        the rendered living entity.
     * @param limbSwing     vanilla limb-swing progress.
     * @param limbDistance  vanilla limb-swing amount.
     * @param partialTicks  frame interpolation factor.
     * @param ageInTicks    entity age.
     * @param headYaw       head yaw.
     * @param headPitch     head pitch.
     * @param scale         model scale.
     * @param ci            callback info.
     */
    @Inject(
            method = "doRenderLayer",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/item/ItemStack;getItem()Lnet/minecraft/item/Item;",
                    shift = At.Shift.AFTER
            )
    )
    private void phi$applyOldHeldItemPose(EntityLivingBase entity, float limbSwing,
            float limbDistance, float partialTicks, float ageInTicks, float headYaw,
            float headPitch, float scale, CallbackInfo ci) {
        OldAnimationsModule module = OldAnimationsModule.getActive();
        if (module == null) {
            return;
        }

        if (!module.isSneak() && entity.isSneaking()) {
            GlStateManager.translate(0.0F, 0.203125F, 0.0F);
        }

        if (module.isBlockHit() && entity instanceof AbstractClientPlayer
                && ((AbstractClientPlayer) entity).getItemInUseCount() > 0) {
            ItemStack held = entity.getHeldItem();
            if (held != null && held.getItemUseAction() == EnumAction.BLOCK) {
                GlStateManager.translate(0.05F, 0.0F, -0.1F);
                GlStateManager.rotate(-50.0F, 0.0F, 1.0F, 0.0F);
                GlStateManager.rotate(-10.0F, 1.0F, 0.0F, 0.0F);
                GlStateManager.rotate(-60.0F, 0.0F, 0.0F, 1.0F);
            }
        }
    }

    /**
     * Suppresses vanilla's late sneak translation when the module owns that offset itself.
     *
     * @param original the vanilla sneak-offset constant.
     * @return zero while the module is active, otherwise the original constant.
     */
    @ModifyConstant(
            method = "doRenderLayer",
            constant = @Constant(floatValue = 0.203125F)
    )
    private float phi$skipVanillaSneakOffset(float original) {
        return OldAnimationsModule.getActive() != null ? 0.0F : original;
    }
}
