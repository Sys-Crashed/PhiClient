package org.dpdns.syscrashed.phiclient.compat.optifine;

/**
 * Detects whether OptiFine is present on the classpath
 * (package {@code org.dpdns.syscrashed.phiclient.compat.optifine}).
 *
 * <p>The probe is resource-based (never {@code Class.forName}), so detection is safe in the tweaker's
 * earliest callback, before any OptiFine class is loaded.</p>
 */
public final class OptiFineDetector {

    /** The transformer class's resource path (used for probing; checking the resource never triggers class loading). */
    static final String RESOURCE_TRANSFORMER = "optifine/OptiFineClassTransformer.class";

    private static boolean detected;

    private OptiFineDetector() {
    }

    /**
     * Early existence probe (decides whether OptiFine is ready, in the tweaker's earliest callback).
     *
     * <p>The probe point is the resource {@code optifine/OptiFineClassTransformer.class}: it is always
     * present in OptiFine's jar, is independent of whether the game has started, and so is safe to check
     * in the tweaker's earliest callback.</p>
     *
     * @return true if OptiFine was found on the classpath.
     */
    public static boolean detectOptiFine() {
        detected = findOptiFineResource() != null;
        return detected;
    }

    /**
     * @return the cached result of {@link #detectOptiFine()}.
     */
    public static boolean isDetected() {
        return detected;
    }

    /**
     * @return true if OptiFine can currently be found on the classpath (a live re-check).
     */
    public static boolean isOnClasspath() {
        return findOptiFineResource() != null;
    }

    /**
     * Probes by resource only - never calls {@code Class.forName}.
     *
     * <p>Reason: once OptiFine's class is loaded by LaunchClassLoader <em>before</em>
     * {@code addClassLoaderExclusion}, it is cached as "defined by LaunchClassLoader", and excluding it
     * afterwards is too late - the transformer then cannot obtain a {@code file:} CodeSource.</p>
     *
     * @return the resource URL, or {@code null} if not found.
     */
    private static java.net.URL findOptiFineResource() {
        try {
            ClassLoader system = ClassLoader.getSystemClassLoader();
            if (system != null) {
                java.net.URL url = system.getResource(RESOURCE_TRANSFORMER);
                if (url != null) {
                    return url;
                }
            }
        } catch (Throwable ignored) {
            // fall through
        }

        try {
            return OptiFineDetector.class.getClassLoader().getResource(RESOURCE_TRANSFORMER);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
