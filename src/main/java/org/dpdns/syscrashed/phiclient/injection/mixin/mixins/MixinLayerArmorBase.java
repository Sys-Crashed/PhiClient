package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.module.impl.OldAnimationsModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.renderer.entity.layers.LayerArmorBase;

/**
 * Old armor damage-brightness hook on {@link LayerArmorBase} (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 */
@Mixin(LayerArmorBase.class)
public abstract class MixinLayerArmorBase {

    /**
     * Restores combined armor brightness while the old armor-damage switch is enabled.
     *
     * @param cir the vanilla return callback.
     */
    @Inject(method = "shouldCombineTextures", at = @At("HEAD"), cancellable = true)
    private void phi$oldArmorDamage(CallbackInfoReturnable<Boolean> cir) {
        OldAnimationsModule module = OldAnimationsModule.getActive();
        if (module != null && module.isArmorDamage()) {
            cir.setReturnValue(Boolean.TRUE);
        }
    }
}
