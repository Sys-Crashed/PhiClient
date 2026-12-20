package org.dpdns.syscrashed.phiclient.compat.optifine;

import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.world.World;

/**
 * Runtime compatibility facade for OptiFine (1.8.9 HD U M5)
 * (package {@code org.dpdns.syscrashed.phiclient.compat.optifine}).
 *
 * <p>This facade keeps the public API stable while the actual work is split between
 * {@link OptiFineDetector} (presence probing) and {@link OptiFineHook} (transformer registration and
 * runtime flags). Every interaction remains reflection-based and degrades silently in the dev (SRG)
 * environment, where OptiFine is not on the classpath.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #detectOptiFine()} - early existence check via resources (no class loading).</li>
 *   <li>{@link #hook(LaunchClassLoader)} - registers OptiFine's class transformer onto LaunchWrapper, before Mixin init.</li>
 *   <li>{@link #isOptiFineDetected()} - cached result of {@link #detectOptiFine()}.</li>
 *   <li>{@link #isOptiFineOnClasspath()} - live re-check of OptiFine presence (needed under Forge).</li>
 *   <li>{@link #isLoaded()} / {@link #getVersion()} - runtime availability and version string.</li>
 *   <li>{@link #isFastRenderEnabled()} / {@link #isShadersEnabled()} - feature flags.</li>
 *   <li>{@link #hasCustomSky(World)} - whether OptiFine has custom sky layers for the current world.</li>
 *   <li>{@link #setFastRenderEnabled(boolean)} - toggles OptiFine fast render (custom 2D rendering usually needs it off).</li>
 * </ul>
 */
public final class OptiFineCompat {

    private OptiFineCompat() {
    }

    /**
     * @return true if OptiFine was found on the classpath.
     */
    public static boolean detectOptiFine() {
        return OptiFineDetector.detectOptiFine();
    }

    /**
     * @return true if OptiFine is usable (registered now, or already registered by another tweaker).
     */
    public static boolean hook(LaunchClassLoader classLoader) {
        return OptiFineHook.hook(classLoader);
    }

    /**
     * @return the cached detection result.
     */
    public static boolean isOptiFineDetected() {
        return OptiFineDetector.isDetected();
    }

    /**
     * @return true if OptiFine can currently be found.
     */
    public static boolean isOptiFineOnClasspath() {
        return OptiFineDetector.isOnClasspath();
    }

    /**
     * @return true if OptiFine is actually usable.
     */
    public static boolean isLoaded() {
        return OptiFineHook.isLoaded();
    }

    /**
     * @return the OptiFine version string, e.g. {@code OptiFine_1.8.9_HD_U_M5}; null if unavailable.
     */
    public static String getVersion() {
        return OptiFineHook.getVersion();
    }

    /**
     * @return whether OptiFine's "fast render" is on.
     */
    public static boolean isFastRenderEnabled() {
        return OptiFineHook.isFastRenderEnabled();
    }

    /**
     * @return whether OptiFine shaders are currently active.
     */
    public static boolean isShadersEnabled() {
        return OptiFineHook.isShadersEnabled();
    }

    /**
     * @param world the world being rendered.
     * @return true when OptiFine has custom sky layers available for the world.
     */
    public static boolean hasCustomSky(World world) {
        return OptiFineHook.hasCustomSky(world);
    }

    /**
     * @param enabled the desired fast-render state.
     * @return true if the flag was set successfully.
     */
    public static boolean setFastRenderEnabled(boolean enabled) {
        return OptiFineHook.setFastRenderEnabled(enabled);
    }
}
