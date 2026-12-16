package org.dpdns.syscrashed.phiclient.management.event.impl;

import org.dpdns.syscrashed.phiclient.management.event.PhiEvent;

/**
 * Read-only physical mouse-press event (package
 * {@code org.dpdns.syscrashed.phiclient.management.event.impl}).
 *
 * <p>Dispatched only for button-down edges observed while Minecraft consumes its LWJGL mouse
 * queue. The event carries the zero-based mouse button index and never consumes or modifies the
 * original input event.</p>
 */
public final class EventMousePress extends PhiEvent {

    private final int button;

    /**
     * Creates a mouse-press event.
     *
     * @param button the zero-based mouse button index.
     */
    public EventMousePress(int button) {
        this.button = button;
    }

    /**
     * @return the zero-based mouse button index.
     */
    public int getButton() {
        return this.button;
    }
}
