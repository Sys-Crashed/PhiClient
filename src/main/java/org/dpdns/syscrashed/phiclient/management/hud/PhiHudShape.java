package org.dpdns.syscrashed.phiclient.management.hud;

/**
 * Shape family of an editable HUD element (package
 * {@code org.dpdns.syscrashed.phiclient.management.hud}).
 *
 * <p>The HUD uses only two shape families: an axis-aligned rounded rectangle and the same
 * 75/105-degree rounded parallelogram used by the rest of the interface. Keeping the shape on the
 * catalog entry lets renderers, hit testing and the future HUD editor share one definition.</p>
 */
public enum PhiHudShape {

    /** Axis-aligned rectangle. */
    RECTANGLE,

    /** Rounded parallelogram following {@code PhiSkew}. */
    SKEWED
}
