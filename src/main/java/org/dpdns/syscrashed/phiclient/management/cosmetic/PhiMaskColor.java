package org.dpdns.syscrashed.phiclient.management.cosmetic;

/**
 * Supported face mask colors (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 */
public enum PhiMaskColor {

    /** White medical mask, the default. */
    WHITE("white"),

    /** Black layered mask. */
    BLACK("black"),

    /** Pink layered mask. */
    PINK("pink");

    private final String id;

    PhiMaskColor(String id) {
        this.id = id;
    }

    /** @return the stable persisted identifier. */
    public String getId() {
        return this.id;
    }

    /**
     * @param id persisted identifier.
     * @return the matching color, or {@code null} when unknown.
     */
    public static PhiMaskColor fromId(String id) {
        if (id == null) {
            return null;
        }
        String normalized = id.trim();
        for (PhiMaskColor color : values()) {
            if (color.id.equalsIgnoreCase(normalized)) {
                return color;
            }
        }
        return null;
    }
}
