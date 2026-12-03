package org.dpdns.syscrashed.phiclient;

/**
 * A manager with a startup / shutdown lifecycle (package {@code org.dpdns.syscrashed.phiclient}).
 *
 * <p>Managers mounted in {@link PhiClient} implement this so the client can initialize and release
 * them in a single, ordered pass instead of each one holding its own static latch.</p>
 */
public interface PhiLifecycle {

    /**
     * Initializes the manager. Called once, in dependency order, from {@code PhiClient.start()}.
     */
    void init();

    /**
     * Releases the manager's resources. Called once, in reverse dependency order, from
     * {@code PhiClient.stop()}.
     */
    void shutdown();
}
