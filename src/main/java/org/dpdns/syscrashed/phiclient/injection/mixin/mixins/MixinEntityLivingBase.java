package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.injection.interfaces.IMixinEntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.world.World;

/**
 * Exposes vanilla's private arm-swing duration to old-animation interaction hooks (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>No vanilla behavior is changed; the injected interface only allows the block-hit hook to
 * respect the current Haste or Mining Fatigue swing duration.</p>
 */
@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBase extends Entity implements IMixinEntityLivingBase {

    /**
     * @param worldIn the entity world.
     */
    protected MixinEntityLivingBase(World worldIn) {
        super(worldIn);
    }

    @Shadow
    public abstract int getArmSwingAnimationEnd();

    @Override
    public int getArmSwingAnimation() {
        return this.getArmSwingAnimationEnd();
    }
}
