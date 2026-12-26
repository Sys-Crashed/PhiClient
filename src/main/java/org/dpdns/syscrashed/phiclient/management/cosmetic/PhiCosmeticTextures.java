package org.dpdns.syscrashed.phiclient.management.cosmetic;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import javax.imageio.ImageIO;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.utils.IoUtils;
import org.dpdns.syscrashed.phiclient.utils.ResourceUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.util.ResourceLocation;

/**
 * Classpath texture bridge for built-in cosmetics (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>Minecraft 1.8.9's default resource pack only serves the {@code minecraft} and {@code realms}
 * domains. A {@code phiclient:textures/...} location therefore cannot be loaded by
 * {@code SimpleTexture}; binding it directly produces the purple-black missing texture. This class
 * decodes the bundled PNG through the owning class loader and registers it with the vanilla
 * {@link TextureManager} as a {@link DynamicTexture}, so normal texture binding and GL restoration
 * remain unchanged.</p>
 */
public final class PhiCosmeticTextures {

    private static final String LOG_PREFIX = "[Cosmetics] ";
    private static final Set<ResourceLocation> FAILED_TEXTURES = Collections.newSetFromMap(
            new ConcurrentHashMap<ResourceLocation, Boolean>());

    private PhiCosmeticTextures() {
    }

    /**
     * Decodes the bundled texture of one cosmetic without touching OpenGL or Minecraft state.
     *
     * @param definition the cosmetic definition.
     * @return a validated texture image, or {@code null} when the resource is missing or invalid.
     */
    public static BufferedImage readImage(PhiCosmeticDefinition definition) {
        if (definition == null) {
            return null;
        }
        BufferedImage image = decode(definition);
        if (image == null) {
            return null;
        }
        if (image.getWidth() != definition.getModel().getTextureWidth()
                || image.getHeight() != definition.getModel().getTextureHeight()) {
            return null;
        }
        return image;
    }

    /**
     * Ensures the cosmetic texture is registered with Minecraft's texture manager.
     *
     * @param definition the cosmetic definition about to be rendered.
     * @return true when the texture can be bound safely.
     */
    public static boolean ensureLoaded(PhiCosmeticDefinition definition) {
        if (definition == null) {
            return false;
        }

        ResourceLocation location = definition.getTexture();
        if (FAILED_TEXTURES.contains(location)) {
            return false;
        }

        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null) {
            return false;
        }
        TextureManager textures = minecraft.getTextureManager();
        ITextureObject existing = textures.getTexture(location);
        if (existing != null && existing != TextureUtil.missingTexture) {
            return true;
        }

        BufferedImage image = readImage(definition);
        if (image == null) {
            fail(location, "could not decode " + definition.getTextureResource()
                    + " with dimensions " + definition.getModel().getTextureWidth() + "x"
                    + definition.getModel().getTextureHeight() + ".");
            return false;
        }

        try {
            boolean loaded = textures.loadTexture(location, new DynamicTexture(image));
            if (!loaded || textures.getTexture(location) == TextureUtil.missingTexture) {
                fail(location, "vanilla texture manager rejected "
                        + definition.getTextureResource() + ".");
                return false;
            }
            return true;
        } catch (RuntimeException exception) {
            FAILED_TEXTURES.add(location);
            PhiLogger.error("Could not register cosmetic texture " + location + ".", exception);
            return false;
        }
    }

    private static BufferedImage decode(PhiCosmeticDefinition definition) {
        InputStream input = ResourceUtils.openStream(definition.getTextureResource(),
                PhiCosmeticTextures.class);
        if (input == null) {
            return null;
        }
        try {
            return ImageIO.read(input);
        } catch (IOException exception) {
            return null;
        } finally {
            IoUtils.closeQuietly(input);
        }
    }

    private static void fail(ResourceLocation location, String reason) {
        if (FAILED_TEXTURES.add(location)) {
            PhiLogger.error(LOG_PREFIX + "texture " + location + ": " + reason);
        }
    }
}
