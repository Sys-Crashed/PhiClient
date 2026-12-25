package org.dpdns.syscrashed.phiclient.platform;

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.BlockPos;
import net.minecraft.world.storage.WorldInfo;

/**
 * The default {@link GameStateProvider}, reading the running game's world and player state
 * (package {@code org.dpdns.syscrashed.phiclient.platform}).
 *
 * <p>This is the single place in the platform layer that references the Minecraft world, player and
 * clipboard types. Every method works without a world as well - the interface can be queried on the
 * title screen, where there is no player and no world, and returns a placeholder instead of throwing.</p>
 */
public final class GameState implements GameStateProvider {

    /** The length of a day in ticks. */
    private static final long DAY_LENGTH = 24000L;

    /** The tick of the day at which the sun rises. */
    private static final long SUNRISE = 6000L;

    /** The text that is shown when the game is not running. */
    private static final String UNKNOWN = "-";

    private static final GameStateProvider INSTANCE = new GameState();

    private GameState() {
    }

    /**
     * @return the shared game-state provider.
     */
    public static GameStateProvider get() {
        return INSTANCE;
    }

    @Override
    public String getTime() {
        Minecraft mc = Minecraft.getMinecraft();

        if (mc.theWorld == null) {
            return UNKNOWN;
        }

        long dayTime = mc.theWorld.getWorldTime() % DAY_LENGTH;
        int hours = (int) ((dayTime + SUNRISE) % DAY_LENGTH / 1000L);
        int minutes = (int) (dayTime % 1000L * 60L / 1000L);

        return String.format("%02d:%02d", hours, minutes);
    }

    @Override
    public String getWeather() {
        Minecraft mc = Minecraft.getMinecraft();

        if (mc.theWorld == null) {
            return UNKNOWN;
        }

        WorldInfo info = mc.theWorld.getWorldInfo();

        if (info.isThundering()) {
            return "Thunder";
        }

        return info.isRaining() ? "Rain" : "Clear";
    }

    @Override
    public String getDimension() {
        Minecraft mc = Minecraft.getMinecraft();

        if (mc.thePlayer == null) {
            return UNKNOWN;
        }

        switch (mc.thePlayer.dimension) {
            case 1:
                return "Nether";
            case 2:
                return "The End";
            default:
                return "Overworld";
        }
    }

    @Override
    public String getCoordinates() {
        Minecraft mc = Minecraft.getMinecraft();

        if (mc.thePlayer == null) {
            return UNKNOWN;
        }

        BlockPos position = mc.thePlayer.getPosition();

        return position.getX() + ", " + position.getY() + ", " + position.getZ();
    }

    @Override
    public String getServerAddress() {
        Minecraft mc = Minecraft.getMinecraft();

        if (mc == null) {
            return UNKNOWN;
        }

        if (isSingleplayer()) {
            return "Singleplayer";
        }

        ServerData serverData = mc.getCurrentServerData();
        if (serverData == null || serverData.serverIP == null) {
            return UNKNOWN;
        }

        return serverData.serverIP;
    }

    @Override
    public long getServerPing() {
        Minecraft mc = Minecraft.getMinecraft();

        if (mc == null || isSingleplayer()) {
            return 0L;
        }

        ServerData serverData = mc.getCurrentServerData();
        return serverData != null ? serverData.pingToServer : 0L;
    }

    @Override
    public boolean isSingleplayer() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc != null && mc.theWorld != null && mc.isSingleplayer();
    }

    @Override
    public boolean copy(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }

        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
            return true;
        } catch (Throwable t) {
            // The clipboard is not available on every system (for example without a display).
            return false;
        }
    }
}
