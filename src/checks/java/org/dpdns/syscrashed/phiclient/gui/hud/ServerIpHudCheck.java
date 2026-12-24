package org.dpdns.syscrashed.phiclient.gui.hud;

/**
 * Exposes the package-private Server IP formatting rule to the dependency-free check runner
 * (package {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 */
public final class ServerIpHudCheck {

    private ServerIpHudCheck() {
    }

    /**
     * Formats a Server IP HUD value from platform state and the localized singleplayer label.
     *
     * @param singleplayer      whether the local integrated server hosts the active world.
     * @param serverAddress     the raw online address, or a missing-data placeholder.
     * @param singleplayerLabel the localized label for singleplayer.
     * @return the text displayed by the Server IP HUD.
     */
    public static String formatAddress(boolean singleplayer, String serverAddress,
            String singleplayerLabel) {
        return ServerIpHudRenderer.formatAddress(singleplayer, serverAddress, singleplayerLabel);
    }
}
