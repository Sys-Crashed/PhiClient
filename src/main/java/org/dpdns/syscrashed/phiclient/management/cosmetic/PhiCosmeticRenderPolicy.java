package org.dpdns.syscrashed.phiclient.management.cosmetic;

/**
 * Pure render eligibility rules for local-player cosmetics (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>This class intentionally contains no OpenGL or entity access. The player renderer gathers the
 * current facts and asks this policy whether the selected cosmetic may be drawn, which keeps the
 * identity, visibility, spectator and helmet rules directly testable without a graphics context.</p>
 */
public final class PhiCosmeticRenderPolicy {

    private PhiCosmeticRenderPolicy() {
    }

    /**
     * @param slot the cosmetic slot to check.
     * @return true when the renderer implements that slot in v0.5.0.
     */
    public static boolean isSupportedSlot(PhiCosmeticSlot slot) {
        return slot == PhiCosmeticSlot.HEAD;
    }

    /**
     * Decides whether a selected cosmetic may be rendered for the current player.
     *
     * @param localPlayer whether the rendered entity is the local player instance.
     * @param invisible whether the player is invisible.
     * @param spectator whether the player is in spectator mode.
     * @param definition the selected definition, or {@code null} when the slot is empty.
     * @param hasHelmet whether the player currently wears a helmet.
     * @return true only when the selected head cosmetic is visible and does not conflict with armor.
     */
    public static boolean shouldRender(boolean localPlayer, boolean invisible, boolean spectator,
                                       PhiCosmeticDefinition definition, boolean hasHelmet) {
        if (!localPlayer || invisible || spectator || definition == null) {
            return false;
        }
        if (!isSupportedSlot(definition.getSlot())) {
            return false;
        }
        return !(definition.isHideWithHelmet() && hasHelmet);
    }
}
