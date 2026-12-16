package org.dpdns.syscrashed.phiclient.management.event.impl;

import org.dpdns.syscrashed.phiclient.management.event.PhiEvent;

/**
 * Writable gamma-read event (package
 * {@code org.dpdns.syscrashed.phiclient.management.event.impl}).
 *
 * <p>Hooks dispatch this event with the game's stored gamma value. Listeners may replace
 * {@link #getGamma()} without modifying {@code GameSettings}; when no listener changes the value,
 * the original setting is returned unchanged.</p>
 */
public final class EventGamma extends PhiEvent {

    private float gamma;

    /**
     * Creates an event carrying the original gamma value.
     *
     * @param originalGamma the gamma value read from the game settings.
     */
    public EventGamma(float originalGamma) {
        this.gamma = originalGamma;
    }

    /**
     * @return the gamma value to use for this lightmap calculation.
     */
    public float getGamma() {
        return this.gamma;
    }

    /**
     * Replaces the gamma value used for this lightmap calculation.
     *
     * @param gamma the replacement gamma value.
     */
    public void setGamma(float gamma) {
        this.gamma = gamma;
    }
}
