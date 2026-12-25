package org.dpdns.syscrashed.phiclient.gui.hud;

/**
 * Exposes the package-private Ping formatting rule to the dependency-free check runner
 * (package {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 */
public final class PingHudCheck {

    private PingHudCheck() {
    }

    /**
     * Formats a Ping HUD value from platform state and a localized millisecond template.
     *
     * @param singleplayer whether the local integrated server hosts the active world.
     * @param latencyMs    the sampled server latency in milliseconds.
     * @param format       the localized {@code %d} millisecond template.
     * @return the text displayed by the Ping HUD.
     */
    public static String formatLatency(boolean singleplayer, double latencyMs, String format) {
        return PingHudRenderer.formatLatency(singleplayer, latencyMs, format);
    }
}
