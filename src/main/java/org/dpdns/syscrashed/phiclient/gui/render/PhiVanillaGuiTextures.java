package org.dpdns.syscrashed.phiclient.gui.render;

import java.awt.image.BufferedImage;
import java.io.InputStream;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.util.ResourceLocation;

/**
 * Fallback copies of vanilla GUI textures (package
 * {@code org.dpdns.syscrashed.phiclient.gui.render}).
 *
 * <p>Some 1.8.9 resource packs replace {@code textures/gui/widgets.png} with a sheet copied from
 * an older Minecraft version. Those sheets leave the lock-icon slots transparent or solid white,
 * which makes vanilla's difficulty-lock button appear as a white square. The fallback below
 * uploads the unmodified 1.8.9 sheet from the game classpath to a separate texture location, so
 * only that button can use it without changing any resource-pack file.</p>
 */
public final class PhiVanillaGuiTextures {

    private static final String LOG_PREFIX = "[Vanilla GUI] ";
    private static final String VANILLA_WIDGETS_RESOURCE =
            "assets/minecraft/textures/gui/widgets.png";
    private static final ResourceLocation FALLBACK_WIDGETS =
            new ResourceLocation("phiclient", "textures/gui/vanilla_widgets.png");

    private static TextureManager preparedManager;
    private static boolean loadAttempted;
    private static boolean fallbackAvailable;

    private PhiVanillaGuiTextures() {
    }

    /**
     * Binds the unmodified 1.8.9 widget sheet when it can be loaded. The texture manager may be
     * replaced after a game restart, in which case the fallback is prepared again.
     *
     * @param textures the active Minecraft texture manager.
     * @return true when the fallback was bound; false leaves the caller's current binding intact.
     */
    public static boolean bindVanillaWidgets(TextureManager textures) {
        if (textures == null) {
            return false;
        }

        if (preparedManager != textures) {
            preparedManager = textures;
            loadAttempted = false;
            fallbackAvailable = false;
        }
        if (!loadAttempted) {
            loadAttempted = true;
            fallbackAvailable = loadFallback(textures);
        }
        if (!fallbackAvailable) {
            return false;
        }

        textures.bindTexture(FALLBACK_WIDGETS);
        return true;
    }

    private static boolean loadFallback(TextureManager textures) {
        InputStream stream = openVanillaWidgets();
        if (stream == null) {
            PhiLogger.warn(LOG_PREFIX + "could not locate the vanilla widgets texture; "
                    + "leaving the active resource pack binding untouched.");
            return false;
        }

        try {
            BufferedImage image = TextureUtil.readBufferedImage(stream);
            if (image == null) {
                PhiLogger.warn(LOG_PREFIX + "the vanilla widgets texture could not be decoded.");
                return false;
            }
            return textures.loadTexture(FALLBACK_WIDGETS, new DynamicTexture(image));
        } catch (Throwable failure) {
            PhiLogger.warn(LOG_PREFIX + "failed to upload the vanilla widgets fallback: "
                    + failure.getMessage());
            return false;
        }
    }

    private static InputStream openVanillaWidgets() {
        ClassLoader loader = Minecraft.class.getClassLoader();
        InputStream stream = loader != null
                ? loader.getResourceAsStream(VANILLA_WIDGETS_RESOURCE) : null;
        if (stream == null) {
            stream = Minecraft.class.getResourceAsStream("/" + VANILLA_WIDGETS_RESOURCE);
        }
        return stream;
    }
}
