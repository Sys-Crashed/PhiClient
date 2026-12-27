package org.dpdns.syscrashed.phiclient.management.event.impl;

import org.dpdns.syscrashed.phiclient.management.event.PhiEvent;

/**
 * Cancellable mouse-wheel event (package
 * {@code org.dpdns.syscrashed.phiclient.management.event.impl}).
 *
 * <p>The event carries the raw {@code Mouse#getEventDWheel()} value. Cancelling it makes the
 * corresponding Minecraft hook return zero while leaving every unrelated wheel consumer
 * untouched.</p>
 */
public final class EventMouseScroll extends PhiEvent {

    private final int wheel;

    /**
     * Creates a mouse-scroll event.
     *
     * @param wheel the raw LWJGL wheel delta.
     */
    public EventMouseScroll(int wheel) {
        this.wheel = wheel;
    }

    /**
     * @return the raw LWJGL wheel delta.
     */
    public int getWheel() {
        return this.wheel;
    }
}
