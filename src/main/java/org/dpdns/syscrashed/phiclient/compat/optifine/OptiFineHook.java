package org.dpdns.syscrashed.phiclient.compat.optifine;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import net.minecraft.client.Minecraft;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.world.World;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

/**
 * Hooks OptiFine's class transformer into the LaunchWrapper transform chain and queries its runtime
 * flags (package {@code org.dpdns.syscrashed.phiclient.compat.optifine}).
 *
 * <p>Every interaction stays reflection-based and degrades silently in the dev (SRG) environment, where
 * OptiFine is not on the classpath.</p>
 */
public final class OptiFineHook {

    /** OptiFine's class transformer; the only thing {@code optifine.OptiFineTweaker} does is register it. */
    private static final String CLASS_TRANSFORMER = "optifine.OptiFineClassTransformer";
    /** OptiFine's main config class, in the default package (e.g. {@code Config.getVersion()} / {@code isFastRender()}). */
    private static final String CLASS_CONFIG = "Config";
    /** OptiFine's custom-sky registry. */
    private static final String CLASS_CUSTOM_SKY = "net.optifine.CustomSky";
    /** OptiFine's query for whether the current world has custom sky layers available. */
    private static final String METHOD_HAS_SKY_LAYERS = "hasSkyLayers";
    /** The "fast render" switch field injected into GameSettings (this name survives obfuscation). */
    private static final String FIELD_FAST_RENDER = "ofFastRender";
    /**
     * The prefix handed to {@code LaunchClassLoader#addClassLoaderExclusion}.
     *
     * <p>This matches exactly what launchwrapper computes when handling
     * {@code --tweakClass optifine.OptiFineTweaker} (the package name, no trailing dot). Do <b>not</b> write
     * {@code net.optifine}: classes under that package still must be loaded by LaunchClassLoader, otherwise
     * future {@code @Pseudo} mixins would fail.</p>
     */
    private static final String EXCLUSION_OPTIFINE = "optifine";

    private static boolean hookChecked;
    private static boolean hooked;
    private static boolean customSkyLookupChecked;
    private static Method customSkyHasLayers;

    private OptiFineHook() {
    }

    /**
     * Attempts to register OptiFine's class transformer onto the LaunchWrapper transform chain.
     *
     * <p>Must be called by {@code PhiTweaker#injectIntoClassLoader} <strong>before</strong> Mixin is
     * initialized: OptiFine's delta patches target the <em>unmodified</em> vanilla bytes (with MD5
     * verification), so applying Mixin first would mis-match; the correct order is OptiFine patches, then
     * Mixin weaves.</p>
     *
     * @param classLoader the LaunchClassLoader to register the transformer on.
     * @return true if OptiFine is usable (registered now, or already registered by another tweaker).
     */
    public static boolean hook(LaunchClassLoader classLoader) {
        if (hookChecked) {
            return hooked;
        }
        hookChecked = true;

        try {
            // 1) [Critical step] Make optifine.* load from the parent loader (system classpath) instead.
            //    This is exactly what launchwrapper does for --tweakClass optifine.OptiFineTweaker:
            //    Launch.java:97 -> classLoader.addClassLoaderExclusion("optifine").
            //    Without this, optifine.* is defined by LaunchClassLoader itself, its CodeSource becomes a
            //    jar-entry URL and OptiFine immediately fails with "Can not find the OptiFine JAR".
            if (OptiFineProvisioner.isVisibleToSystemClassLoader()) {
                classLoader.addClassLoaderExclusion(EXCLUSION_OPTIFINE);
            } else {
                PhiLogger.warn("OptiFine is not visible to the parent class loader; "
                        + "it may fail to locate its own jar.");
            }

            Class<?> transformerClass = Class.forName(CLASS_TRANSFORMER, false, classLoader);

            // OptiFineClassTransformer writes its own instance into the static field `instance` on construction.
            // If another entry (e.g. an extra --tweakClass optifine.OptiFineTweaker) already registered it,
            // do not register again, or the same class would be patched twice.
            Field instanceField = transformerClass.getField("instance");
            if (instanceField.get(null) != null) {
                hooked = true;
                return hooked;
            }

            classLoader.registerTransformer(CLASS_TRANSFORMER);
            hooked = instanceField.get(null) != null;
            if (!hooked) {
                PhiLogger.warn("OptiFine transformer was registered but did not initialize "
                        + "(it could not locate its own jar).");
            }
        } catch (ClassNotFoundException ignored) {
            // No OptiFine on the classpath (the dev environment is exactly this case) - expected.
            hooked = false;
        } catch (Throwable throwable) {
            hooked = false;
            PhiLogger.error("Failed to hook OptiFine.", throwable);
        }

        return hooked;
    }

    /**
     * @return true if OptiFine is actually usable.
     */
    public static boolean isLoaded() {
        return hooked || OptiFineDetector.isDetected() || findConfigClass() != null;
    }

    /**
     * @return the OptiFine version string, e.g. {@code OptiFine_1.8.9_HD_U_M5}; null if unavailable.
     */
    public static String getVersion() {
        Class<?> config = findConfigClass();
        if (config == null) {
            return null;
        }

        Object version = invokeStatic(config, "getVersion");
        return version == null ? null : String.valueOf(version);
    }

    /**
     * @return whether OptiFine's "fast render" (multi-threaded rendering, conflicts with most custom 2D rendering) is on.
     */
    public static boolean isFastRenderEnabled() {
        return readBooleanFlag("isFastRender");
    }

    /**
     * @return whether OptiFine shaders are currently active.
     */
    public static boolean isShadersEnabled() {
        return readBooleanFlag("isShaders");
    }

    /**
     * Queries OptiFine's custom-sky registry for the current world.
     *
     * <p>The lookup stays reflection-based so the vanilla development environment does not need
     * OptiFine classes at compile time or runtime.</p>
     *
     * @param world the world being rendered.
     * @return true when OptiFine has custom sky layers available for the world.
     */
    public static boolean hasCustomSky(World world) {
        if (world == null) {
            return false;
        }

        Method method = findCustomSkyHasLayers();
        if (method == null) {
            return false;
        }

        try {
            return Boolean.TRUE.equals(method.invoke(null, world));
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Enables / disables OptiFine's "fast render".
     *
     * <p>Custom rendering (e.g. NanoVG / self-drawn HUD) generally needs this off, otherwise the render
     * state is corrupted by the extra thread. Note OptiFine re-reads the config every time the video
     * settings screen is opened, so this may need to be re-applied at the right moment.</p>
     *
     * @param enabled the desired fast-render state.
     * @return true if the flag was set successfully.
     */
    public static boolean setFastRenderEnabled(boolean enabled) {
        try {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (minecraft == null || minecraft.gameSettings == null) {
                return false;
            }

            Field field = findField(minecraft.gameSettings.getClass(), FIELD_FAST_RENDER);
            if (field == null || field.getType() != boolean.class) {
                return false;
            }

            field.setAccessible(true);
            field.setBoolean(minecraft.gameSettings, enabled);
            return true;
        } catch (Throwable throwable) {
            PhiLogger.error("Failed to set OptiFine fast render.", throwable);
            return false;
        }
    }

    /**
     * Reads a boolean flag by invoking a no-arg static method on the OptiFine config class.
     *
     * @param methodName the method name (e.g. {@code isFastRender}).
     * @return the boolean value, or false if OptiFine is unavailable / the call fails.
     */
    private static boolean readBooleanFlag(String methodName) {
        Class<?> config = findConfigClass();
        if (config == null) {
            return false;
        }

        Object value = invokeStatic(config, methodName);
        return value instanceof Boolean && (Boolean) value;
    }

    /**
     * Resolves the OptiFine config class (default package), or {@code null} if not present.
     */
    private static Class<?> findConfigClass() {
        try {
            return Class.forName(CLASS_CONFIG);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Resolves OptiFine's custom-sky query method, or {@code null} when OptiFine is absent.
     */
    private static Method findCustomSkyHasLayers() {
        if (customSkyLookupChecked) {
            return customSkyHasLayers;
        }
        customSkyLookupChecked = true;

        try {
            Class<?> customSkyClass = Class.forName(CLASS_CUSTOM_SKY, false,
                    OptiFineHook.class.getClassLoader());
            Method method = customSkyClass.getMethod(METHOD_HAS_SKY_LAYERS, World.class);
            if (Modifier.isStatic(method.getModifiers()) && method.getReturnType() == boolean.class) {
                customSkyHasLayers = method;
            }
        } catch (Throwable ignored) {
            customSkyHasLayers = null;
        }
        return customSkyHasLayers;
    }

    /**
     * Invokes a no-arg static method and returns its result (or {@code null} on failure).
     */
    private static Object invokeStatic(Class<?> owner, String methodName) {
        try {
            Method method = owner.getMethod(methodName);
            return method.invoke(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Finds a field by name, walking up the superclass chain.
     */
    private static Field findField(Class<?> owner, String name) {
        Class<?> current = owner;
        while (current != null) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }
}
