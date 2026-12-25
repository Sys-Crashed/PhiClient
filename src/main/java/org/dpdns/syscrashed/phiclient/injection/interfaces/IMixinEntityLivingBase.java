package org.dpdns.syscrashed.phiclient.injection.interfaces;

/**
 * Read access to the vanilla arm-swing animation duration (package
 * {@code org.dpdns.syscrashed.phiclient.injection.interfaces}).
 */
public interface IMixinEntityLivingBase {

    /**
     * @return the current arm-swing duration in ticks, including potion modifiers.
     */
    int getArmSwingAnimation();
}
