package org.dpdns.syscrashed.phiclient.management.hud;

/**
 * Horizontal gravity of an editable HUD anchor (package
 * {@code org.dpdns.syscrashed.phiclient.management.hud}).
 */
public enum PhiHudAnchorX {

    /** Pin the HUD's left edge to the normalized anchor position. */
    LEFT("left", 0.0F),

    /** Pin the HUD's horizontal centre to the normalized anchor position. */
    CENTER("center", 0.5F),

    /** Pin the HUD's right edge to the normalized anchor position. */
    RIGHT("right", 1.0F);

    private final String id;
    private final float factor;

    PhiHudAnchorX(String id, float factor) {
        this.id = id;
        this.factor = factor;
    }

    /** @return the stable lowercase identifier used by configuration and Profiles. */
    public String getId() {
        return this.id;
    }

    /** @return the fraction of the HUD width between its left edge and this anchor. */
    public float getFactor() {
        return this.factor;
    }

    /**
     * @param id the stable identifier.
     * @return the matching anchor, or {@code null} when unknown.
     */
    public static PhiHudAnchorX fromId(String id) {
        if (id == null) {
            return null;
        }
        String normalized = id.trim();
        for (PhiHudAnchorX anchor : values()) {
            if (anchor.id.equalsIgnoreCase(normalized)) {
                return anchor;
            }
        }
        return null;
    }
}
