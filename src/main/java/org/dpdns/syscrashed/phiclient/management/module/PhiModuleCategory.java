package org.dpdns.syscrashed.phiclient.management.module;

/**
 * Stable categories used to group PhiClient modules (package
 * {@code org.dpdns.syscrashed.phiclient.management.module}).
 *
 * <p>Categories are part of the module registry contract rather than display text. Localized
 * category names belong to the UI layer, while these constants stay stable for persistence and
 * filtering.</p>
 */
public enum PhiModuleCategory {

    /** Modules that contribute an element to the HUD. */
    HUD,

    /** Modules that affect player-side information or behavior. */
    PLAYER,

    /** Modules that change rendering behavior. */
    RENDER,

    /** Modules that interact with the world. */
    WORLD,

    /** Modules that do not fit another built-in category. */
    OTHER
}
