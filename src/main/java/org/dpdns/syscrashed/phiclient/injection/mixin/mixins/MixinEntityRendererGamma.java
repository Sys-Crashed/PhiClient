package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.event.impl.EventGamma;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.settings.GameSettings;

/**
 * Gamma-read hook for the vanilla and OptiFine lightmap calculations (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>Both the vanilla 1.8.9 method and OptiFine's transformed {@code updateLightmap} read the
 * stored gamma directly from {@link GameSettings}. Redirecting that read lets listeners override
 * only the lightmap calculation while leaving the persisted setting untouched.</p>
 */
@Mixin(EntityRenderer.class)
public abstract class MixinEntityRendererGamma {

    /**
     * Dispatches the gamma-read event and returns its result.
     *
     * @param settings the game settings instance being read.
     * @return the original gamma, or the override supplied by a listener.
     */
    @Redirect(
            method = "updateLightmap",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/settings/GameSettings;gammaSetting:F"
            )
    )
    private float phi$overrideGamma(GameSettings settings) {
        float original = settings.gammaSetting;
        EventGamma event = new EventGamma(original);
        event.call();
        float result = event.getGamma();
        return Float.isNaN(result) || Float.isInfinite(result) ? original : result;
    }
}
