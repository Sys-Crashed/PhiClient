package org.dpdns.syscrashed.phiclient.injection.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.Minecraft;

/**
 * Accessors into {@link Minecraft} for the client mixins. Implemented by
 * {@link org.dpdns.syscrashed.phiclient.injection.mixin.mixins.MixinMinecraft}, which is the mixin
 * applied to the game class.
 */
@Mixin(Minecraft.class)
public interface IMixinMinecraft {

    /**
     * The volatile "running" flag ({@code field_71425_J} in SRG); {@code false} once the game
     * started shutting down. The field is package-private in the deobfuscated game, so plain
     * Java code cannot read it.
     */
    @Accessor("running")
    boolean phi$isRunning();
}
