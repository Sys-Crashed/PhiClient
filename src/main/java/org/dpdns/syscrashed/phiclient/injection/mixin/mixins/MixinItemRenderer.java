package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.module.impl.OldAnimationsModule;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;

/**
 * First-person old-animation hooks on {@link ItemRenderer} (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>The class preserves exact vanilla behavior while Old Animations is disabled. When enabled it
 * restores the legacy swing input for block-hit rendering, the flat-item first-person transform
 * and the reduced re-equip animation for stack-data-only changes.</p>
 */
@Mixin(ItemRenderer.class)
public abstract class MixinItemRenderer {

    @Shadow
    @Final
    private Minecraft mc;

    @Shadow
    private ItemStack itemToRender;

    @Shadow
    private float prevEquippedProgress;

    @Shadow
    private float equippedProgress;

    @Shadow
    private int equippedItemSlot;

    /**
     * Replaces the zero swing input used by item-use poses with the live player swing progress.
     *
     * @param original     the vanilla zero constant.
     * @param partialTicks the frame interpolation factor.
     * @return the legacy swing input or the original constant.
     */
    @ModifyConstant(
            method = "renderItemInFirstPerson",
            constant = @Constant(floatValue = 0.0F)
    )
    private float phi$oldBlockHitSwing(float original, float partialTicks) {
        OldAnimationsModule module = OldAnimationsModule.getActive();
        AbstractClientPlayer player = this.mc.thePlayer;
        if (module != null && module.isBlockHit() && player != null) {
            return player.getSwingProgress(partialTicks);
        }
        return original;
    }

    /**
     * Restores the legacy first-person pose for flat held items.
     *
     * @param renderer the vanilla item renderer.
     * @param entity   the player holding the item.
     * @param stack    the held stack.
     * @param transform the requested camera transform.
     */
    @Redirect(
            method = "renderItemInFirstPerson",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItem("
                            + "Lnet/minecraft/entity/EntityLivingBase;"
                            + "Lnet/minecraft/item/ItemStack;"
                            + "Lnet/minecraft/client/renderer/block/model/"
                            + "ItemCameraTransforms$TransformType;)V"
            )
    )
    private void phi$renderOldFlatItem(ItemRenderer renderer, EntityLivingBase entity,
            ItemStack stack, ItemCameraTransforms.TransformType transform) {
        OldAnimationsModule module = OldAnimationsModule.getActive();
        if (module != null && module.isRod() && stack != null
                && !this.mc.getRenderItem().shouldRenderItemIn3D(stack)) {
            if (stack.getItem().shouldRotateAroundWhenRendering()) {
                GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
            }
            GlStateManager.translate(0.58800083F, 0.06999986F, -0.77000016F);
            GlStateManager.scale(1.5F, 1.5F, 1.5F);
            GlStateManager.rotate(50.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(335.0F, 0.0F, 0.0F, 1.0F);
            GlStateManager.translate(-0.9375F, -0.0625F, 0.0F);
            GlStateManager.scale(-2.0F, 2.0F, -2.0F);
            GlStateManager.scale(0.5F, 0.5F, 0.5F);
            renderer.renderItem(entity, stack, ItemCameraTransforms.TransformType.NONE);
            return;
        }
        renderer.renderItem(entity, stack, ItemCameraTransforms.TransformType.FIRST_PERSON);
    }

    /**
     * Replaces vanilla's item-switch animation with the legacy item/meta comparison.
     *
     * @param ci the cancellation callback.
     */
    @Inject(method = "updateEquippedItem", at = @At("HEAD"), cancellable = true)
    private void phi$updateOldEquippedItem(CallbackInfo ci) {
        OldAnimationsModule module = OldAnimationsModule.getActive();
        EntityPlayerSP player = this.mc.thePlayer;
        if (module == null || !module.isItemSwitch() || player == null) {
            return;
        }

        this.prevEquippedProgress = this.equippedProgress;
        ItemStack current = player.inventory.getCurrentItem();
        boolean keepCurrent = this.equippedItemSlot == player.inventory.currentItem
                && current == this.itemToRender;

        if (this.itemToRender == null && current == null) {
            keepCurrent = true;
        }

        if (current != null && this.itemToRender != null && current != this.itemToRender
                && current.getItem() == this.itemToRender.getItem()
                && current.getItemDamage() == this.itemToRender.getItemDamage()) {
            this.itemToRender = current;
            keepCurrent = true;
        }

        float target = keepCurrent ? 1.0F : 0.0F;
        float delta = MathHelper.clamp_float(target - this.equippedProgress, -0.4F, 0.4F);
        this.equippedProgress += delta;

        if (this.equippedProgress < 0.1F) {
            this.itemToRender = current;
            this.equippedItemSlot = player.inventory.currentItem;
        }
        ci.cancel();
    }
}
