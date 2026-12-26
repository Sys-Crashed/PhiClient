package org.dpdns.syscrashed.phiclient.management.cosmetic;

/**
 * Built-in headphone color schemes (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>Each scheme maps to a complete layered texture atlas rather than a single tint applied at
 * render time, so highlights, body panels and accent details keep deliberate contrast.</p>
 */
public enum PhiCosmeticColorScheme {

    /** Original teal and coral palette. */
    DEFAULT("default"),

    /** Graphite and gunmetal palette. */
    BLACK("black"),

    /** Layered porcelain and cool grey palette. */
    WHITE("white"),

    /** Berry and pastel pink palette. */
    PINK("pink");

    private final String id;

    PhiCosmeticColorScheme(String id) {
        this.id = id;
    }

    /** @return the stable identifier used by configuration and Profile snapshots. */
    public String getId() {
        return this.id;
    }

    /**
     * @param id persisted identifier.
     * @return the matching scheme, or {@code null} when unknown.
     */
    public static PhiCosmeticColorScheme fromId(String id) {
        if (id == null) {
            return null;
        }
        String normalized = id.trim();
        for (PhiCosmeticColorScheme scheme : values()) {
            if (scheme.id.equalsIgnoreCase(normalized)) {
                return scheme;
            }
        }
        return null;
    }
}
