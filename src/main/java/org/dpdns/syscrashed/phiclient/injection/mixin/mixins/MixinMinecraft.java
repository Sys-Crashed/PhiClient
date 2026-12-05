package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.screen.GuiPhiTitleScreen;
import org.dpdns.syscrashed.phiclient.gui.splash.PhiSplashScreen;
import org.dpdns.syscrashed.phiclient.management.event.impl.EventTick;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.texture.TextureManager;
import org.lwjgl.opengl.Display;

/**
 * Mixin onto vanilla {@link Minecraft}; the second entry layer for PhiClient
 * (package {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <ul>
 *   <li>{@code createDisplay}: rewrites the window title after the display is created (vanilla hard-codes "Minecraft 1.8.9").</li>
 *   <li>{@code startGame}: triggers {@link PhiClient#start()} after the {@code ingameGUI} field is assigned (the real business init point).</li>
 *   <li>{@code drawSplashScreen}: replaces the vanilla Mojang splash with {@link PhiSplashScreen} (white background + centered logo fade-in).</li>
 *   <li>{@code displayGuiScreen}: replaces every {@link GuiMainMenu} with the custom title screen
 *       {@link GuiPhiTitleScreen}, and re-routes "close to nothing" while no world is loaded back to
 *       that same title screen (ESC on the title screen must not fall back to the vanilla menu).</li>
 *   <li>{@code runTick}: dispatches {@link EventTick} at the end of every frame, closing the event-bus loop.</li>
 *   <li>{@code shutdownMinecraftApplet}: triggers {@link PhiClient#stop()}.</li>
 * </ul>
 *
 * <p>Extend by "Mixin hooks a lifecycle -&gt; dispatches an event -&gt; a module listens", rather than
 * piling business logic directly into this class.</p>
 */
@Mixin(Minecraft.class)
public class MixinMinecraft {

    @Inject(method = "createDisplay", at = @At("TAIL"))
    private void phi$createDisplay(CallbackInfo ci) {
        Display.setTitle(PhiClient.WINDOW_TITLE);
    }

    @Inject(
            method = "startGame",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/Minecraft;ingameGUI:Lnet/minecraft/client/gui/GuiIngame;",
                    opcode = Opcodes.PUTFIELD,
                    shift = At.Shift.AFTER
            )
    )
    private void phi$startGame(CallbackInfo ci) {
        PhiClient.getInstance().start();
    }

    @Inject(method = "drawSplashScreen", at = @At("HEAD"), cancellable = true)
    private void phi$overrideSplash(TextureManager textureManagerInstance, CallbackInfo ci) {
        PhiSplashScreen.draw(textureManagerInstance);
        ci.cancel();
    }

    @Inject(method = "displayGuiScreen", at = @At("HEAD"), cancellable = true)
    private void phi$replaceMainMenu(GuiScreen screen, CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();

        // The vanilla title screen never opens; every attempt to show it becomes the custom one.
        if (screen instanceof GuiMainMenu && !(screen instanceof GuiPhiTitleScreen)) {
            ci.cancel();
            mc.displayGuiScreen(new GuiPhiTitleScreen());
            return;
        }

        // displayGuiScreen(null) falls back to "new GuiMainMenu()" while no world is loaded: ESC on
        // the title screen, the handshake of a server connection, the start of an integrated world
        // and the shutdown all take that path. The custom title screen takes the place of the
        // vanilla menu, so the vanilla menu never shows up.
        if (screen == null && mc.theWorld == null) {
            ci.cancel();

            // ESC on the title screen keeps the screen instead of building a new one (the fade-in
            // would start again otherwise).
            if (!(mc.currentScreen instanceof GuiPhiTitleScreen)) {
                mc.displayGuiScreen(new GuiPhiTitleScreen());
            }
        }
    }

    @Inject(method = "runTick", at = @At("TAIL"))
    private void phi$runTick(CallbackInfo ci) {
        new EventTick().call();
    }

    @Inject(method = "shutdownMinecraftApplet", at = @At("HEAD"))
    private void phi$shutdown(CallbackInfo ci) {
        PhiClient.getInstance().stop();
    }
}
