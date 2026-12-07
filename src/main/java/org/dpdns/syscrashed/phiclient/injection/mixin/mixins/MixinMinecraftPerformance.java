package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.settings.PhiPerformanceConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.stream.IStream;
import net.minecraft.entity.Entity;

/**
 * Low-risk fixed-overhead hooks of the 0.2.0 performance phase
 * (package {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>Every hook is guarded by {@link PhiPerformanceConfig}; turning the matching switch off (in
 * {@code PhiClient/performance.properties}) restores the vanilla call exactly. The class only covers
 * costs that are paid every tick or every perspective change regardless of what is on screen:</p>
 *
 * <ul>
 *   <li>{@code startGame}: disables the per-frame {@code glGetError} polling of vanilla.</li>
 *   <li>{@code runTick}: skips the idle Twitch stream callbacks.</li>
 *   <li>{@code runTick}: wraps {@code EffectRenderer#updateEffects} in a guard so a particle failure
 *       cannot take the client down, and optionally throttles the update to 60 Hz.</li>
 *   <li>{@code runTick}: skips the entity shader reload on a perspective change (the vanilla
 *       {@code setDisplayListEntitiesDirty} call after it is kept).</li>
 * </ul>
 */
@Mixin(Minecraft.class)
public abstract class MixinMinecraftPerformance {

    /**
     * The vanilla GL-error switch; set to false at the end of {@code startGame} when the performance
     * profile asks for it.
     */
    @Shadow
    private boolean enableGLErrorChecking;

    /** Minimum interval between two particle updates when the 60 Hz limiter is on. */
    private static final long PHI_PARTICLE_INTERVAL_NANOS = 16666667L;

    /** Nanosecond timestamp of the last particle update performed by the limiter. */
    @Unique
    private long phi$lastParticleUpdateNanos;

    /**
     * Disables the per-frame {@code glGetError} polling after the game finished starting.
     *
     * @param ci the callback info.
     */
    @Inject(method = "startGame", at = @At("TAIL"))
    private void phi$disableGlErrorChecking(CallbackInfo ci) {
        if (PhiPerformanceConfig.get().isDisableGlErrorChecking()) {
            this.enableGLErrorChecking = false;
        }
    }

    /**
     * Skips the per-tick Twitch stream start callback.
     *
     * @param stream the vanilla stream instance.
     */
    @Redirect(
            method = "runTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/stream/IStream;func_152935_j()V")
    )
    private void phi$skipStreamTick(IStream stream) {
        if (!PhiPerformanceConfig.get().isSkipTwitch()) {
            stream.func_152935_j();
        }
    }

    /**
     * Skips the per-tick Twitch stream status callback.
     *
     * @param stream the vanilla stream instance.
     */
    @Redirect(
            method = "runTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/stream/IStream;func_152922_k()V")
    )
    private void phi$skipStreamStatus(IStream stream) {
        if (!PhiPerformanceConfig.get().isSkipTwitch()) {
            stream.func_152922_k();
        }
    }

    /**
     * Guards the particle update so a broken particle effect cannot crash the client.
     *
     * @param effectRenderer the vanilla particle renderer.
     */
    @Redirect(
            method = "runTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/EffectRenderer;updateEffects()V")
    )
    private void phi$guardUpdateEffects(EffectRenderer effectRenderer) {
        PhiPerformanceConfig config = PhiPerformanceConfig.get();
        if (config.isParticle60HzLimit()) {
            long now = System.nanoTime();
            if (now - this.phi$lastParticleUpdateNanos < PHI_PARTICLE_INTERVAL_NANOS) {
                return;
            }
            this.phi$lastParticleUpdateNanos = now;
        }
        if (!config.isGuardUpdateEffects()) {
            effectRenderer.updateEffects();
            return;
        }
        try {
            effectRenderer.updateEffects();
        } catch (Throwable ignored) {
            // Deliberately swallowed: a particle update failure must not take the client down.
        }
    }

    /**
     * Skips the entity shader rebuild when the player changes perspective; vanilla still marks the
     * chunk render lists dirty right after this call.
     *
     * @param entityRenderer the vanilla entity renderer.
     * @param entity         the entity the shader would be loaded for.
     */
    @Redirect(
            method = "runTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/EntityRenderer;loadEntityShader(Lnet/minecraft/entity/Entity;)V")
    )
    private void phi$skipPerspectiveShaderReload(EntityRenderer entityRenderer, Entity entity) {
        if (!PhiPerformanceConfig.get().isSkipPerspectiveShaderReload()) {
            entityRenderer.loadEntityShader(entity);
        }
    }
}
