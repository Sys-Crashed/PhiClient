package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.module.impl.OldAnimationsModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.multiplayer.PlayerControllerMP;

/**
 * Old pushing-interaction hook on {@link PlayerControllerMP} (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 */
@Mixin(PlayerControllerMP.class)
public class MixinPlayerControllerMP {

    /**
     * Lets the right-click controller continue processing while the legacy pushing path owns
     * repeated block hits.
     *
     * @param cir the vanilla return callback.
     */
    @Inject(method = "getIsHittingBlock", at = @At("HEAD"), cancellable = true)
    private void phi$skipHittingBlock(CallbackInfoReturnable<Boolean> cir) {
        OldAnimationsModule module = OldAnimationsModule.getActive();
        if (module != null && module.isBlockHit() && module.isPushing()) {
            cir.setReturnValue(Boolean.FALSE);
        }
    }
}
