package org.dpdns.syscrashed.phiclient.management.settings;

import java.util.Properties;

/**
 * Package-level checks for strict performance Boolean parsing
 * (package {@code org.dpdns.syscrashed.phiclient.management.settings}).
 */
public final class PerformanceBooleanCheck {

    private PerformanceBooleanCheck() {
    }

    /**
     * Verifies explicit true/false values and fallback behavior for malformed text.
     *
     * @return true when all cases match.
     */
    public static boolean run() {
        Properties properties = new Properties();
        properties.setProperty("enabled", "true");
        properties.setProperty("disabled", " FALSE ");
        properties.setProperty("invalidTrue", "yes");
        properties.setProperty("invalidFalse", "1");
        return PhiPerformanceConfig.parseBoolean(properties, "enabled", false)
                && !PhiPerformanceConfig.parseBoolean(properties, "disabled", true)
                && PhiPerformanceConfig.parseBoolean(properties, "invalidTrue", true)
                && !PhiPerformanceConfig.parseBoolean(properties, "invalidFalse", false);
    }
}
