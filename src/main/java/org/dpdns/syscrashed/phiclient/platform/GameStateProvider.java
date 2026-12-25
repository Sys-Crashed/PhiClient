package org.dpdns.syscrashed.phiclient.platform;

/**
 * The values of the running game that the UI shows
 * (package {@code org.dpdns.syscrashed.phiclient.platform}).
 *
 * <p>This interface isolates the UI from the Minecraft world / player / clipboard types. Every
 * method works without a world as well - the interface can be queried on the title screen, where
 * there is no player and no world, and returns a placeholder instead of throwing.</p>
 */
public interface GameStateProvider {

    /**
     * @return the time of the game world in the format {@code HH:mm}.
     */
    String getTime();

    /**
     * @return the weather of the game world (clear, rain or thunderstorm).
     */
    String getWeather();

    /**
     * @return the dimension the player is in (overworld, nether or end).
     */
    String getDimension();

    /**
     * @return the position of the player in the format {@code x, y, z}.
     */
    String getCoordinates();

    /**
     * @return the address of the server the player is on (or "Singleplayer").
     */
    String getServerAddress();

    /**
     * @return the most recently sampled ping to the connected server in milliseconds, or zero
     *         when no online server is active.
     */
    long getServerPing();

    /**
     * @return true while the active world is hosted by the integrated server, including a LAN world
     *         opened by this client.
     */
    boolean isSingleplayer();

    /**
     * Copies a text into the clipboard of the system.
     *
     * @param text the text to copy.
     * @return true if the text could be copied.
     */
    boolean copy(String text);
}
