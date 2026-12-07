package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.injection.interfaces.IMixinRenderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import net.minecraft.client.renderer.entity.RenderManager;

/**
 * Exposes the camera position of {@code RenderManager} (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>The entity occlusion query needs the same camera offset that vanilla uses when it transforms
 * entity positions, but the three fields are private. This mixin only adds read access; no vanilla
 * behavior changes.</p>
 */
@Mixin(RenderManager.class)
public abstract class MixinRenderManager implements IMixinRenderManager {

    @Shadow
    private double renderPosX;

    @Shadow
    private double renderPosY;

    @Shadow
    private double renderPosZ;

    @Override
    public double getRenderPosX() {
        return this.renderPosX;
    }

    @Override
    public double getRenderPosY() {
        return this.renderPosY;
    }

    @Override
    public double getRenderPosZ() {
        return this.renderPosZ;
    }
}
