package org.dpdns.syscrashed.phiclient.management.cosmetic;

/**
 * Supported sunglasses lens colors (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 */
public enum PhiSunglassesLensColor {

    /** Blue-black lens, the default. */
    BLUE("blue"),

    /** Pale pearl lens. */
    WHITE("white"),

    /** Deep black lens. */
    BLACK("black"),

    /** Pink lens. */
    PINK("pink");

    private final String id;

    PhiSunglassesLensColor(String id) {
        this.id = id;
    }

    /** @return the stable persisted identifier. */
    public String getId() {
        return this.id;
    }

    /**
     * @param id persisted identifier.
     * @return the matching lens color, or {@code null} when unknown.
     */
    public static PhiSunglassesLensColor fromId(String id) {
        if (id == null) {
            return null;
        }
        String normalized = id.trim();
        for (PhiSunglassesLensColor color : values()) {
            if (color.id.equalsIgnoreCase(normalized)) {
                return color;
            }
        }
        return null;
    }
}
