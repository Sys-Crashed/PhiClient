package org.dpdns.syscrashed.phiclient.management.event;

/**
 * Holds the singleton event bus used by {@link PhiEvent#call()}
 * (package {@code org.dpdns.syscrashed.phiclient.management.event}).
 *
 * <p>The bus is injected once at startup and never replaced afterwards. This indirection lets the
 * event package dispatch events without a compile-time dependency on the root package, breaking the
 * previous {@code management.event -> root -> management.event} cycle.</p>
 */
public final class EventBusHolder {

    private static volatile EventManager bus;

    private EventBusHolder() {
    }

    /**
     * Installs the event bus. Called once during {@code PhiClient} initialization, before any event
     * is dispatched.
     *
     * @param bus the event manager to hold.
     */
    public static void set(EventManager bus) {
        EventBusHolder.bus = bus;
    }

    /**
     * @return the installed event bus.
     */
    public static EventManager get() {
        return bus;
    }
}
