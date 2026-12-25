package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.module.impl.OldAnimationsModule;
import org.dpdns.syscrashed.phiclient.management.event.impl.EventRenderOverlay;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.profiler.Profiler;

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

    @Shadow
    @Final
    private Minecraft mc;

    @Unique
    private int phi$oldAnimationHealthBase = 16;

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

    /**
     * Records the current health texture row before vanilla draws the health hearts.
     *
     * @param profiler the vanilla profiler.
     * @param section  the section being started.
     */
    @Redirect(
            method = "renderPlayerStats",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/profiler/Profiler;endStartSection(Ljava/lang/String;)V"
            )
    )
    private void phi$recordOldAnimationHealthBase(Profiler profiler, String section) {
        profiler.endStartSection(section);
        if ("health".equals(section) && this.mc.getRenderViewEntity() instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) this.mc.getRenderViewEntity();
            int base = 16;
            if (player.isPotionActive(Potion.poison)) {
                base += 36;
            } else if (player.isPotionActive(Potion.wither)) {
                base += 72;
            }
            this.phi$oldAnimationHealthBase = base;
        }
    }

    /**
     * Suppresses the vanilla health blink layer while the old health-bar switch is enabled.
     *
     * @param gui       the target GUI.
     * @param x         texture x position.
     * @param y         texture y position.
     * @param textureX  atlas x coordinate.
     * @param textureY  atlas y coordinate.
     * @param width     drawn width.
     * @param height    drawn height.
     */
    @Redirect(
            method = "renderPlayerStats",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiIngame;drawTexturedModalRect(IIIIII)V"
            )
    )
    private void phi$drawOldAnimationHealth(GuiIngame gui, int x, int y, int textureX,
            int textureY, int width, int height) {
        OldAnimationsModule module = OldAnimationsModule.getActive();
        if (module != null && module.isHealth()
                && textureX == this.phi$oldAnimationHealthBase + 54) {
            return;
        }
        gui.drawTexturedModalRect(x, y, textureX, textureY, width, height);
    }
}
