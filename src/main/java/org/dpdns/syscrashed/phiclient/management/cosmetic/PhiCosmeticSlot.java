package org.dpdns.syscrashed.phiclient.management.cosmetic;

/**
 * Stable cosmetic slots (package {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>The v0.5.0 catalog exposes only the {@code HEAD} slot. More slots can be added later without
 * changing persisted file names, because each slot owns an explicit stable identifier.</p>
 */
public enum PhiCosmeticSlot {

    /** Head-mounted cosmetics attached to the player's biped head. */
    HEAD("head");

    private final String id;

    PhiCosmeticSlot(String id) {
        this.id = id;
    }

    /**
     * @return the stable identifier used in configuration and Profile sections.
     */
    public String getId() {
        return this.id;
    }

    /**
     * Looks up a slot by its stable identifier.
     *
     * @param id the stable slot identifier.
     * @return the matching slot, or {@code null} when unknown.
     */
    public static PhiCosmeticSlot fromId(String id) {
        if (id == null) {
            return null;
        }
        for (PhiCosmeticSlot slot : values()) {
            if (slot.id.equals(id.trim())) {
                return slot;
            }
        }
        return null;
    }
}
