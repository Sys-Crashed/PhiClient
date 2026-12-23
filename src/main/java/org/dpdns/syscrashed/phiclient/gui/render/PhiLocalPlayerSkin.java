package org.dpdns.syscrashed.phiclient.gui.render;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccount;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccountManager;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccountType;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

/**
 * Local texture bridge for the selected Microsoft account skin (package
 * {@code org.dpdns.syscrashed.phiclient.gui.render}).
 *
 * <p>Minecraft 1.8.9 downloads Microsoft player skins through the legacy HTTP texture host, which
 * can time out on mainland networks and leave a local save permanently on the default skin. This
 * bridge loads the already cached 64x64 skin into Minecraft's texture manager and supplies that
 * resource to the current player's {@code getLocationSkin()} path.</p>
 */
public final class PhiLocalPlayerSkin {

    private static final ResourceLocation LOCATION =
            new ResourceLocation("phiclient", "local_account_skin");

    private static UUID targetUuid;
    private static String loadedStamp;
    private static boolean loaded;
    private static String outerStamp;
    private static boolean outerLoaded;
    private static boolean outerLayer;

    private PhiLocalPlayerSkin() {
    }

    /**
     * @param playerUuid selected Microsoft profile UUID.
     */
    public static void setTarget(UUID playerUuid) {
        if (playerUuid == null || playerUuid.equals(targetUuid)) {
            return;
        }
        clearLoadedTexture();
        targetUuid = playerUuid;
    }

    /** Clears the Microsoft-only skin override when an offline account is selected. */
    public static void clear() {
        if (targetUuid == null && !loaded) {
            return;
        }
        clearLoadedTexture();
        targetUuid = null;
    }

    /**
     * Returns the locally cached skin for the selected Microsoft player, loading it on first use.
     *
     * @param playerUuid player profile UUID.
     * @return local skin location, or {@code null} when vanilla should decide.
     */
    public static ResourceLocation locationFor(UUID playerUuid) {
        if (targetUuid == null || playerUuid == null || !targetUuid.equals(playerUuid)) {
            return null;
        }

        File file = resolveFile(playerUuid);
        if (file == null || !file.isFile()) {
            return null;
        }

        String stamp = file.lastModified() + "|" + file.length();
        if (loaded && stamp.equals(loadedStamp)) {
            return LOCATION;
        }

        BufferedImage image;
        try {
            image = ImageIO.read(file);
        } catch (IOException exception) {
            return null;
        }
        if (image == null || image.getWidth() != 64
                || image.getHeight() != 64 && image.getHeight() != 32) {
            return null;
        }

        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null) {
            return null;
        }
        TextureManager textures = minecraft.getTextureManager();
        if (textures.getTexture(LOCATION) != null) {
            textures.deleteTexture(LOCATION);
        }
        textures.loadTexture(LOCATION, new DynamicTexture(image));
        loaded = true;
        loadedStamp = stamp;
        return LOCATION;
    }

    /**
     * @return true when the selected skin has visible pixels in the head's outer hat layer.
     */
    public static boolean hasOuterLayer() {
        File file = resolveFile(targetUuid);
        if (file == null || !file.isFile()) {
            return false;
        }
        String stamp = file.lastModified() + "|" + file.length();
        if (outerLoaded && stamp.equals(outerStamp)) {
            return outerLayer;
        }

        BufferedImage image;
        try {
            image = ImageIO.read(file);
        } catch (IOException exception) {
            return false;
        }
        if (image == null) {
            return false;
        }

        outerLayer = hasVisibleHatLayer(image);
        outerStamp = stamp;
        outerLoaded = true;
        return outerLayer;
    }

    private static File resolveFile(UUID playerUuid) {
        if (targetUuid == null || playerUuid == null || !targetUuid.equals(playerUuid)) {
            return null;
        }
        PhiClient client = PhiClient.getInstance();
        PhiAccountManager manager = client != null
                ? client.getService(PhiAccountManager.class) : null;
        PhiAccount current = manager != null ? manager.current() : null;
        if (current == null || current.type() != PhiAccountType.MICROSOFT
                || !current.uuid().equalsIgnoreCase(playerUuid.toString())) {
            return null;
        }
        return manager.skinTextureFile(current);
    }

    private static boolean hasVisibleHatLayer(BufferedImage image) {
        if (image.getWidth() < 64 || image.getHeight() < 32) {
            return false;
        }
        for (int y = 8; y < 16; y++) {
            for (int x = 40; x < 48; x++) {
                if (((image.getRGB(x, y) >>> 24) & 0xFF) != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void clearLoadedTexture() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (loaded && minecraft != null
                && minecraft.getTextureManager().getTexture(LOCATION) != null) {
            minecraft.getTextureManager().deleteTexture(LOCATION);
        }
        loaded = false;
        loadedStamp = null;
        outerLoaded = false;
        outerStamp = null;
    }
}
