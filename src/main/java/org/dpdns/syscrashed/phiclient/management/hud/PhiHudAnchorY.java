package org.dpdns.syscrashed.phiclient.management.hud;

/**
 * Vertical gravity of an editable HUD anchor (package
 * {@code org.dpdns.syscrashed.phiclient.management.hud}).
 */
public enum PhiHudAnchorY {

    /** Pin the HUD's top edge to the normalized anchor position. */
    TOP("top", 0.0F),

    /** Pin the HUD's vertical centre to the normalized anchor position. */
    CENTER("center", 0.5F),

    /** Pin the HUD's bottom edge to the normalized anchor position. */
    BOTTOM("bottom", 1.0F);

    private final String id;
    private final float factor;

    PhiHudAnchorY(String id, float factor) {
        this.id = id;
        this.factor = factor;
    }

    /** @return the stable lowercase identifier used by configuration and Profiles. */
    public String getId() {
        return this.id;
    }

    /** @return the fraction of the HUD height between its top edge and this anchor. */
    public float getFactor() {
        return this.factor;
    }

    /**
     * @param id the stable identifier.
     * @return the matching anchor, or {@code null} when unknown.
     */
    public static PhiHudAnchorY fromId(String id) {
        if (id == null) {
            return null;
        }
        String normalized = id.trim();
        for (PhiHudAnchorY anchor : values()) {
            if (anchor.id.equalsIgnoreCase(normalized)) {
                return anchor;
            }
        }
        return null;
    }
}
