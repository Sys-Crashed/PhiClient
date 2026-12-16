package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.event.impl.EventRenderOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.GuiIngame;

/**
 * Game-overlay render notification (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>Injects once at the end of {@link GuiIngame#renderGameOverlay(float)} and dispatches
 * {@link EventRenderOverlay}. The vanilla overlay is left untouched; listeners decide whether any
 * additional HUD should be drawn.</p>
 */
@Mixin(GuiIngame.class)
public abstract class MixinGuiIngame {

    /**
     * Dispatches the overlay event after the vanilla HUD has finished drawing.
     *
     * @param partialTicks the render interpolation factor.
     * @param callbackInfo the injection callback.
     */
    @Inject(method = "renderGameOverlay", at = @At("TAIL"))
    private void phi$renderOverlay(float partialTicks, CallbackInfo callbackInfo) {
        new EventRenderOverlay(partialTicks).call();
    }
}
