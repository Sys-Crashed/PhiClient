package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.gui.render.PhiVanillaGuiTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiLockIconButton;

/**
 * Restores the vanilla difficulty-lock icons under incomplete resource packs (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>Vanilla assigns all six lock-button sprites to fixed slots in
 * {@code textures/gui/widgets.png}. Resource packs copied from older sheets often leave those
 * slots blank or white, turning the button into a white square. Immediately after the vanilla
 * texture binding, this hook binds the unmodified 1.8.9 sheet from the game classpath when it is
 * available; the button's own hover, enabled and lock-state logic remains vanilla.</p>
 */
@Mixin(GuiLockIconButton.class)
public abstract class MixinGuiLockIconButton {

    /**
     * Replaces the widget texture binding used by the lock button with the vanilla fallback.
     *
     * @param mc       the Minecraft instance.
     * @param mouseX   the pointer x.
     * @param mouseY   the pointer y.
     * @param callback the injection callback.
     */
    @Inject(
            method = "drawButton",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/texture/TextureManager;bindTexture"
                            + "(Lnet/minecraft/util/ResourceLocation;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void phi$bindVanillaWidgetsForLockIcons(Minecraft mc, int mouseX, int mouseY,
            CallbackInfo callback) {
        if (mc != null) {
            PhiVanillaGuiTextures.bindVanillaWidgets(mc.getTextureManager());
        }
    }
}
