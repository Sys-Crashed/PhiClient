package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.gui.screen.GuiPhiHub;
import org.dpdns.syscrashed.phiclient.management.perf.PhiPerfProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Times {@link GuiPhiHub#drawScreen(int, int, float)} for the opt-in GUI probe. The injection only
 * records timestamps; draw order and blur calls stay untouched.
 */
@Mixin(value = GuiPhiHub.class, remap = false)
public abstract class MixinGuiPhiHub {

    @Inject(method = {"drawScreen(IIF)V", "a(IIF)V"}, at = @At("HEAD"), remap = false, require = 0)
    private void phiclient$markGuiScreenStart(int mouseX, int mouseY, float partialTicks,
            CallbackInfo callbackInfo) {
        PhiPerfProbe.get().markGuiScreenStart();
    }

    @Inject(method = {"drawScreen(IIF)V", "a(IIF)V"}, at = @At("RETURN"), remap = false, require = 0)
    private void phiclient$markGuiScreenEnd(int mouseX, int mouseY, float partialTicks,
            CallbackInfo callbackInfo) {
        PhiPerfProbe.get().markGuiScreenEnd();
    }
}
