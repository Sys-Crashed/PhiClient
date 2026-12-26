package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.screen.GuiPhiTitleScreen;
import org.dpdns.syscrashed.phiclient.gui.splash.PhiSplashScreen;
import org.dpdns.syscrashed.phiclient.injection.interfaces.IMixinEntityLivingBase;
import org.dpdns.syscrashed.phiclient.injection.interfaces.IMixinMinecraft;
import org.dpdns.syscrashed.phiclient.management.event.impl.EventTick;
import org.dpdns.syscrashed.phiclient.management.module.impl.MotionBlurModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.OldAnimationsModule;
import org.dpdns.syscrashed.phiclient.management.perf.PhiPerfProbe;
import org.dpdns.syscrashed.phiclient.management.render.MotionBlurRenderer;
import org.dpdns.syscrashed.phiclient.management.settings.PhiPerformanceConfig;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Session;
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
 *   <li>{@code getLimitFramerate}: lifts the vanilla 30 fps cap of "no world + a screen" for the custom
 *       title screen (see {@link #phi$titleScreenFramerate}), so the menu is not throttled by
 *       {@code Display.sync(30)} regardless of how cheap its frame became. It also returns the
 *       Phase 0 probe cap override while a world is loaded.</li>
 *   <li>{@code isFramerateLimitBelowMax}: keeps the probe cap override inside {@code Display.sync}
 *       instead of letting vanilla treat it as "above the slider maximum" and skip the limiter.</li>
 *   <li>{@code runGameLoop} / {@code runTick}: frame and logic boundaries for {@link PhiPerfProbe}.</li>
 *   <li>{@code session}: a {@code @Shadow @Mutable} write path ({@link IMixinMinecraft#setSession})
 *       so the offline account manager can switch the active identity at runtime.</li>
 *   <li>{@code shutdownMinecraftApplet}: triggers {@link PhiClient#stop()}.</li>
 * </ul>
 *
 * <p>Extend by "Mixin hooks a lifecycle -&gt; dispatches an event -&gt; a module listens", rather than
 * piling business logic directly into this class.</p>
 */
@Mixin(Minecraft.class)
public abstract class MixinMinecraft implements IMixinMinecraft {

    /**
     * The vanilla {@code session} field, mirrored so the client can write it (see
     * {@link #setSession(Session)}). The {@code @Mutable} annotation makes the mixin transformer
     * strip the {@code final} flag of the field at application time - without it the write below
     * would fail with an {@code IllegalAccessError}.
     */
    @Shadow
    @Mutable
    private Session session;

    @Shadow
    private int leftClickCounter;

    @Shadow
    private MovingObjectPosition objectMouseOver;

    @Shadow
    public WorldClient theWorld;

    @Shadow
    public EntityPlayerSP thePlayer;

    @Shadow
    public EffectRenderer effectRenderer;

    @Shadow
    public PlayerControllerMP playerController;

    @Shadow
    public GameSettings gameSettings;

    /**
     * Replaces the {@code session} field of {@link Minecraft} (see {@link IMixinMinecraft}).
     *
     * <p>The field is {@code private final} in vanilla, so the write goes through the mirrored
     * {@link #session} field instead of an accessor: this Mixin version only lets {@code @Mutable}
     * sit on a field, and {@code @Shadow} + {@code @Mutable} redirects the write to the target
     * field with its {@code final} flag removed.</p>
     */
    @Override
    public void setSession(Session session) {
        this.session = session;
    }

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

    /**
     * Applies the frame-rate policy of 0.2.0.
     *
     * <p>1.8.9 hard-codes 30 fps whenever no world is loaded but a screen is open
     * ({@code getLimitFramerate()}), and {@code runGameLoop} feeds that value into
     * {@code Display.sync}. The policy has three branches:</p>
     *
     * <ul>
     *   <li>a loaded world without a screen is uncapped: returning the vanilla maximum makes
     *       {@code isFramerateLimitBelowMax()} false, so the sync is skipped entirely;</li>
     *   <li>every open screen (custom title screen, PhiHub, vanilla menus) uses the configurable GUI
     *       limit, 60 fps by default.</li>
     * </ul>
     *
     * @param cir the return value callback (the frame cap in fps).
     */
    @Inject(method = "getLimitFramerate", at = @At("HEAD"), cancellable = true)
    private void phi$limitFramerate(CallbackInfoReturnable<Integer> cir) {
        Minecraft mc = Minecraft.getMinecraft();

        if (mc.currentScreen != null) {
            cir.setReturnValue(PhiPerformanceConfig.GUI_FPS_CAP);
            return;
        }

        if (mc.theWorld != null) {
            cir.setReturnValue((int) GameSettings.Options.FRAMERATE_LIMIT.getValueMax());
        }
    }

    @Inject(method = "runGameLoop", at = @At("HEAD"))
    private void phi$frameStart(CallbackInfo ci) {
        PhiPerfProbe.get().markFrameStart();
    }

    @Inject(method = "runGameLoop", at = @At("RETURN"))
    private void phi$frameEnd(CallbackInfo ci) {
        PhiPerfProbe.get().markFrameEnd();
    }

    /**
     * Applies SoarClient's optional accumulation-buffer motion blur at the same display-update
     * boundary used by the reference implementation.
     *
     * @param ci callback info.
     */
    @Inject(method = "updateDisplay", at = @At("HEAD"))
    private void phi$applyMotionBlurAccum(CallbackInfo ci) {
        MotionBlurModule module = MotionBlurModule.getActive();
        if (module != null && module.getMode() == MotionBlurModule.Mode.ACCUM) {
            MotionBlurRenderer.get().renderAccum(module.getAmount());
        }
    }

    @Inject(method = "runTick", at = @At("HEAD"))
    private void phi$logicStart(CallbackInfo ci) {
        PhiPerfProbe.get().markLogicStart();
    }

    @Inject(method = "runTick", at = @At("TAIL"))
    private void phi$runTick(CallbackInfo ci) {
        new EventTick().call();
        PhiPerfProbe.get().markLogicEnd();
    }

    /**
     * Restores the legacy left-click block-hitting interaction while the player is holding the use
     * key. The original method remains responsible for every case outside the module's exact
     * block-hit and pushing switches.
     *
     * @param leftClick whether the left mouse button is currently held.
     * @param ci        callback info.
     */
    @Inject(method = "sendClickBlockToController", at = @At("HEAD"))
    private void phi$oldPushing(boolean leftClick, CallbackInfo ci) {
        OldAnimationsModule module = OldAnimationsModule.getActive();
        if (module == null || !module.isBlockHit() || !module.isPushing()
                || this.gameSettings == null || !this.gameSettings.keyBindUseItem.isKeyDown()
                || this.theWorld == null || this.thePlayer == null
                || this.effectRenderer == null || this.playerController == null) {
            return;
        }

        if (this.leftClickCounter <= 0 && leftClick && this.objectMouseOver != null
                && this.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            BlockPos position = this.objectMouseOver.getBlockPos();
            if (!this.theWorld.isAirBlock(position) && this.thePlayer.isAllowEdit()) {
                if (module.isPushingParticles()) {
                    this.effectRenderer.addBlockHitEffects(position,
                            this.objectMouseOver.sideHit);
                }

                int swingDuration =
                        ((IMixinEntityLivingBase) this.thePlayer).getArmSwingAnimation();
                if (!this.thePlayer.isSwingInProgress
                        || this.thePlayer.swingProgressInt >= swingDuration / 2
                        || this.thePlayer.swingProgressInt < 0) {
                    this.thePlayer.swingProgressInt = -1;
                    this.thePlayer.isSwingInProgress = true;
                }
            }
        } else {
            this.playerController.resetBlockRemoving();
        }
    }

    @Inject(method = "shutdownMinecraftApplet", at = @At("HEAD"))
    private void phi$shutdown(CallbackInfo ci) {
        PhiClient.getInstance().stop();
    }
}
