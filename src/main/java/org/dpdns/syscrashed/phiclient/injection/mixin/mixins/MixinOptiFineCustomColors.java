package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.event.impl.EventGamma;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

/**
 * OptiFine custom-lightmap compatibility hook (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>When custom colors are active, OptiFine updates the lightmap before the vanilla calculation
 * and skips the normal gamma read. While a listener raises gamma above the vanilla maximum, this
 * hook declines the custom update so OptiFine's transformed {@code EntityRenderer} falls through
 * to the standard calculation, where {@code MixinEntityRendererGamma} applies the override. The
 * mixin is pseudo-targeted and is skipped harmlessly when OptiFine is absent.</p>
 */
@Pseudo
@Mixin(targets = "net.optifine.CustomColors", remap = false)
public abstract class MixinOptiFineCustomColors {

    /**
     * Lets fullbright fall back to the standard lightmap path.
     *
     * @param world          the current world.
     * @param partialTicks   the render interpolation factor.
     * @param colors         the destination lightmap colors.
     * @param nightVision    whether night vision is active.
     * @param sunBrightness  the current sun brightness.
     * @param callback       the original method's return callback.
     */
    @Inject(method = "updateLightmap", at = @At("HEAD"), cancellable = true, remap = false)
    private static void phi$bypassForFullbright(World world, float partialTicks, int[] colors,
            boolean nightVision, float sunBrightness, CallbackInfoReturnable<Boolean> callback) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.gameSettings == null) {
            return;
        }

        float original = minecraft.gameSettings.gammaSetting;
        EventGamma event = new EventGamma(original);
        event.call();
        float result = event.getGamma();
        if (result > 1.0F && !Float.isInfinite(result)) {
            callback.setReturnValue(Boolean.FALSE);
        }
    }
}
