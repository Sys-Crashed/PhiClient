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
    private static final String TEXTURE_ROOT = "/assets/phiclient/textures/cosmetics/";
    private static final ResourceLocation HEADPHONE_BLACK = new ResourceLocation(
            "phiclient", "textures/cosmetics/headphone_black.png");
    private static final ResourceLocation HEADPHONE_WHITE = new ResourceLocation(
            "phiclient", "textures/cosmetics/headphone_white.png");
    private static final ResourceLocation HEADPHONE_PINK = new ResourceLocation(
            "phiclient", "textures/cosmetics/headphone_pink.png");
    private static final ResourceLocation MASK_BLACK = new ResourceLocation(
            "phiclient", "textures/cosmetics/mask_black.png");
    private static final ResourceLocation MASK_PINK = new ResourceLocation(
            "phiclient", "textures/cosmetics/mask_pink.png");
    private static final ResourceLocation SUNGLASSES_WHITE = new ResourceLocation(
            "phiclient", "textures/cosmetics/sunglasses_white.png");
    private static final ResourceLocation SUNGLASSES_BLACK = new ResourceLocation(
            "phiclient", "textures/cosmetics/sunglasses_black.png");
    private static final ResourceLocation SUNGLASSES_PINK = new ResourceLocation(
            "phiclient", "textures/cosmetics/sunglasses_pink.png");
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
        return readImage(definition, PhiCosmeticSettings.defaults());
    }

    /**
     * Decodes one color variant without touching OpenGL or Minecraft state.
     *
     * @param definition the cosmetic definition.
     * @param colorScheme the requested headphone color scheme.
     * @return a validated texture image, or {@code null} when the resource is missing or invalid.
     */
    public static BufferedImage readImage(PhiCosmeticDefinition definition,
                                          PhiCosmeticColorScheme colorScheme) {
        return readImage(definition, PhiCosmeticSettings.defaults()
                .withHeadphoneSettings(new PhiHeadphoneSettings(
                        colorScheme != null ? colorScheme : PhiCosmeticColorScheme.DEFAULT,
                        true)));
    }

    /**
     * Decodes one texture variant selected by the complete cosmetic settings.
     *
     * @param definition the cosmetic definition.
     * @param settings the complete per-cosmetic settings.
     * @return a validated texture image, or {@code null} when missing or invalid.
     */
    public static BufferedImage readImage(PhiCosmeticDefinition definition,
                                          PhiCosmeticSettings settings) {
        if (definition == null) {
            return null;
        }
        BufferedImage image = decode(definition, settings != null
                ? settings : PhiCosmeticSettings.defaults());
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
        return ensureLoaded(definition, PhiCosmeticSettings.defaults());
    }

    /**
     * Ensures the texture variant selected by the headphone settings is registered.
     *
     * @param definition the cosmetic definition about to be rendered.
     * @param settings the active headphone settings.
     * @return true when the texture can be bound safely.
     */
    public static boolean ensureLoaded(PhiCosmeticDefinition definition,
                                       PhiHeadphoneSettings settings) {
        return ensureLoaded(definition, PhiCosmeticSettings.defaults()
                .withHeadphoneSettings(settings));
    }

    /**
     * Ensures the texture variant selected by the complete settings is registered.
     *
     * @param definition the cosmetic definition about to be rendered.
     * @param settings the complete per-cosmetic settings.
     * @return true when the texture can be bound safely.
     */
    public static boolean ensureLoaded(PhiCosmeticDefinition definition,
                                       PhiCosmeticSettings settings) {
        if (definition == null) {
            return false;
        }

        PhiCosmeticSettings normalized = settings != null
                ? settings : PhiCosmeticSettings.defaults();
        ResourceLocation location = textureLocation(definition, normalized);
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

        BufferedImage image = readImage(definition, normalized);
        if (image == null) {
            fail(location, "could not decode " + textureResource(definition, normalized)
                    + " with dimensions " + definition.getModel().getTextureWidth() + "x"
                    + definition.getModel().getTextureHeight() + ".");
            return false;
        }

        try {
            boolean loaded = textures.loadTexture(location, new DynamicTexture(image));
            if (!loaded || textures.getTexture(location) == TextureUtil.missingTexture) {
                fail(location, "vanilla texture manager rejected "
                        + textureResource(definition, normalized) + ".");
                return false;
            }
            return true;
        } catch (RuntimeException exception) {
            FAILED_TEXTURES.add(location);
            PhiLogger.error("Could not register cosmetic texture " + location + ".", exception);
            return false;
        }
    }

    /**
     * @param definition the cosmetic definition.
     * @param settings the active headphone settings.
     * @return the namespaced texture location to bind.
     */
    public static ResourceLocation textureLocation(PhiCosmeticDefinition definition,
                                                   PhiHeadphoneSettings settings) {
        return textureLocation(definition, PhiCosmeticSettings.defaults()
                .withHeadphoneSettings(settings));
    }

    /**
     * @param definition the cosmetic definition.
     * @param settings the complete per-cosmetic settings.
     * @return the namespaced texture location to bind.
     */
    public static ResourceLocation textureLocation(PhiCosmeticDefinition definition,
                                                   PhiCosmeticSettings settings) {
        if (definition == null) {
            return null;
        }
        PhiCosmeticSettings normalized = settings != null
                ? settings : PhiCosmeticSettings.defaults();
        if (PhiCosmeticCatalog.HEADPHONE_ID.equals(definition.getId())) {
            PhiCosmeticColorScheme scheme = normalized.getHeadphoneSettings().getColorScheme();
            switch (scheme) {
                case BLACK:
                    return HEADPHONE_BLACK;
                case WHITE:
                    return HEADPHONE_WHITE;
                case PINK:
                    return HEADPHONE_PINK;
                case DEFAULT:
                default:
                    return definition.getTexture();
            }
        }
        if (PhiCosmeticCatalog.MASK_ID.equals(definition.getId())) {
            switch (normalized.getFaceMaskSettings().getColor()) {
                case BLACK:
                    return MASK_BLACK;
                case PINK:
                    return MASK_PINK;
                case WHITE:
                default:
                    return definition.getTexture();
            }
        }
        if (PhiCosmeticCatalog.SUNGLASSES_ID.equals(definition.getId())) {
            switch (normalized.getSunglassesSettings().getLensColor()) {
                case WHITE:
                    return SUNGLASSES_WHITE;
                case BLACK:
                    return SUNGLASSES_BLACK;
                case PINK:
                    return SUNGLASSES_PINK;
                case BLUE:
                default:
                    return definition.getTexture();
            }
        }
        return definition.getTexture();
    }

    /**
     * @param definition the cosmetic definition.
     * @param settings the active headphone settings.
     * @return the class-path PNG resource matching the selected texture location.
     */
    public static String textureResource(PhiCosmeticDefinition definition,
                                         PhiHeadphoneSettings settings) {
        return textureResource(definition, PhiCosmeticSettings.defaults()
                .withHeadphoneSettings(settings));
    }

    /**
     * @param definition the cosmetic definition.
     * @param settings the complete per-cosmetic settings.
     * @return the class-path PNG resource matching the selected texture location.
     */
    public static String textureResource(PhiCosmeticDefinition definition,
                                         PhiCosmeticSettings settings) {
        ResourceLocation location = textureLocation(definition, settings);
        return location != null ? TEXTURE_ROOT
                + location.getResourcePath().substring("textures/cosmetics/".length()) : null;
    }

    private static BufferedImage decode(PhiCosmeticDefinition definition,
                                        PhiCosmeticSettings settings) {
        String resource = textureResource(definition, settings);
        InputStream input = ResourceUtils.openStream(resource,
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
