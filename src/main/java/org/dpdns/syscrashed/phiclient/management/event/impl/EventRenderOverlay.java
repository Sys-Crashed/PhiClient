package org.dpdns.syscrashed.phiclient.management.event.impl;

import org.dpdns.syscrashed.phiclient.management.event.PhiEvent;

/**
 * Read-only game-overlay render event (package
 * {@code org.dpdns.syscrashed.phiclient.management.event.impl}).
 *
 * <p>Dispatched after {@code GuiIngame#renderGameOverlay} has finished its vanilla work. The event
 * carries the render interpolation factor and does not consume, cancel or reorder the vanilla
 * overlay pipeline.</p>
 */
public final class EventRenderOverlay extends PhiEvent {

    private final float partialTicks;

    /**
     * Creates the overlay render event.
     *
     * @param partialTicks the render interpolation factor.
     */
    public EventRenderOverlay(float partialTicks) {
        this.partialTicks = partialTicks;
    }

    /**
     * @return the render interpolation factor.
     */
    public float getPartialTicks() {
        return this.partialTicks;
    }
}
