package org.dpdns.syscrashed.phiclient.utils;

import java.io.File;

import net.minecraft.client.Minecraft;

/**
 * Central path provider for PhiClient (package {@code org.dpdns.syscrashed.phiclient.utils}).
 *
 * <p>This is the single place that reads {@code Minecraft.getMinecraft().mcDataDir}; every other
 * class that needs a client file (config, music folder, binaries) goes through here, so the game
 * directory convention ({@code <game dir>/PhiClient/...}) is defined exactly once.</p>
 */
public final class PhiPaths {

    private PhiPaths() {
    }

    /**
     * @return the game directory, or {@code null} when it is unavailable (e.g. very early startup).
     */
    public static File gameDirOrNull() {
        try {
            return Minecraft.getMinecraft().mcDataDir;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * @return the game directory, falling back to the current working directory when unavailable.
     */
    public static File gameDir() {
        File dir = gameDirOrNull();
        return dir != null ? dir : new File(".").getAbsoluteFile();
    }

    /**
     * @return the PhiClient data folder inside the game directory.
     */
    public static File clientDir() {
        return new File(gameDir(), PhiConstants.CLIENT_DIR);
    }

    /**
     * @param name the config file name.
     * @return the config file inside the PhiClient data folder.
     */
    public static File configFile(String name) {
        return new File(clientDir(), name);
    }

    /**
     * @return the music folder inside the PhiClient data folder.
     */
    public static File musicDir() {
        return new File(clientDir(), "music");
    }

    /**
     * @return the binaries folder inside the PhiClient data folder.
     */
    public static File binDir() {
        return new File(clientDir(), "bin");
    }

    /**
     * @return the folder that holds the user background images of the title screen.
     */
    public static File backgroundsDir() {
        return new File(clientDir(), "backgrounds");
    }

    /**
     * @return the folder that holds exported and locally managed client profiles.
     */
    public static File profilesDir() {
        return new File(clientDir(), "profiles");
    }
}
