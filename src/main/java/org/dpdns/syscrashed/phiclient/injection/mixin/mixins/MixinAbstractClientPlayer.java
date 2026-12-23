package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import java.util.UUID;

import org.dpdns.syscrashed.phiclient.gui.render.PhiLocalPlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.util.ResourceLocation;

/**
 * Local skin override for the selected Microsoft player (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 */
@Mixin(AbstractClientPlayer.class)
public abstract class MixinAbstractClientPlayer {

    @Inject(method = "getLocationSkin", at = @At("HEAD"), cancellable = true)
    private void phi$localMicrosoftSkin(CallbackInfoReturnable<ResourceLocation> cir) {
        UUID playerUuid = ((AbstractClientPlayer) (Object) this).getGameProfile().getId();
        ResourceLocation localSkin = PhiLocalPlayerSkin.locationFor(playerUuid);
        if (localSkin != null) {
            cir.setReturnValue(localSkin);
        }
    }
}
