package org.dpdns.syscrashed.phiclient.gui.splash;

import java.awt.image.BufferedImage;
import java.io.InputStream;

import javax.imageio.ImageIO;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.utils.IoUtils;
import org.dpdns.syscrashed.phiclient.utils.animation.EaseOutCubic;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;

/**
 * PhiClient startup splash screen (package {@code org.dpdns.syscrashed.phiclient.gui.splash}).
 *
 * <p>Replaces the vanilla 1.8.9 {@code Minecraft#drawSplashScreen} with a minimal white screen and
 * the centered {@code phi_logo.png} fading in over one second. The visual is the "white
 * background + logo" counterpart to SoarClient's black splash; the logo keeps its negative-space
 * look on white: the bright half melts into the background and only the dark half of the φ is
 * visible (the same look as the nav bar in the light theme, and fully intended).</p>
 *
 * <p>Rendering follows the vanilla splash's own state sequence (projection ortho on scaled
 * coordinates, modelview translated to -2000, lighting/fog/depth off, texture 2D on) and uses
 * plain GL11/GlStateManager with the vanilla {@link Tessellator}. It deliberately does <b>not</b>
 * touch NanoVG: the NanoVG context must never be created during {@code startGame}, because
 * {@code nvgCreate} binds its own shader program while vanilla's {@code FontRenderer} is still
 * building its glyph atlas on the fixed pipeline (see {@code NvgContextLifecycle}); doing so would
 * corrupt the atlas and garble every font in the game. For the same reason no LWJGL 3 class may be
 * loaded here - the LWJGL 3 natives are installed much later, in {@code PhiClient#start()}.</p>
 *
 * <p>Lifecycle: {@code drawSplashScreen} is invoked exactly once from {@code Minecraft#startGame()};
 * the white frame stays on the screen buffer until the main menu's first frame overwrites it. A
 * static latch guarantees the fade loop runs only once even if the vanilla method were ever called
 * again, so repeated calls just redraw the final frame.</p>
 */
public final class PhiSplashScreen {

    /** The light-theme logo: its dark half pops against the bright (white) background. */
    private static final String LOGO_RESOURCE = "/assets/phiclient/images/phi_logo.png";

    /** Fade-in duration in milliseconds (matches Soar's DecelerateAnimation(1000, 1)). */
    private static final int FADE_DURATION_MS = 1000;

    /** Logo size = clamp(min(scaledW, scaledH) * LOGO_RATIO, LOGO_MIN, LOGO_MAX), in scaled pixels. */
    private static final float LOGO_RATIO = 0.28F;
    private static final float LOGO_MIN = 96F;
    private static final float LOGO_MAX = 256F;

    /** Once the fade loop has run, later calls only redraw the final frame. */
    private static boolean fadePlayed;

    /** The logo texture location, loaded and cached on first use; null when the logo is unavailable. */
    private static ResourceLocation logoLocation;

    private static boolean logoUnavailable;

    private PhiSplashScreen() {
    }

    /**
     * Draws the splash: an opaque white screen with the centered logo fading in over
     * {@link #FADE_DURATION_MS}. Idempotent - the first call runs the fade loop (blocking, capped
     * at 60 fps), every later call redraws only the final frame.
     *
     * @param textureManager the vanilla texture manager (used to own the logo texture).
     */
    public static void draw(TextureManager textureManager) {
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution scaledResolution = new ScaledResolution(mc);

        // Mirror the vanilla splash's GL state sequence: ortho projection on scaled coordinates,
        // modelview translated back, and the fixed pipeline states vanilla expects.
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0.0D, scaledResolution.getScaledWidth(), scaledResolution.getScaledHeight(), 0.0D,
                1000.0D, 3000.0D);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.loadIdentity();
        GlStateManager.translate(0.0F, 0.0F, -2000.0F);
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.disableDepth();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        bindLogo(textureManager);

        float logoSize = clamp(Math.min(scaledResolution.getScaledWidth(), scaledResolution.getScaledHeight())
                * LOGO_RATIO, LOGO_MIN, LOGO_MAX);
        float left = (scaledResolution.getScaledWidth() - logoSize) * 0.5F;
        float top = (scaledResolution.getScaledHeight() - logoSize) * 0.5F;

        if (!fadePlayed) {
            fadePlayed = true;
            EaseOutCubic fade = new EaseOutCubic(FADE_DURATION_MS, 1.0D);
            while (!fade.isDone()) {
                renderFrame(left, top, logoSize, fade.getValueFloat());
                mc.updateDisplay();
                Display.sync(60);
            }
        }

        renderFrame(left, top, logoSize, 1.0F);
        mc.updateDisplay();
    }

    /**
     * Draws one frame: clears the whole framebuffer to opaque white, then draws the centered 1:1
     * logo quad with the given alpha (the white background is never translucent). With no logo
     * bound this degrades to a plain white screen.
     */
    private static void renderFrame(float left, float top, float logoSize, float alpha) {
        GlStateManager.clearColor(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT);

        if (logoLocation == null) {
            return;
        }

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ZERO);

        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer worldRenderer = tessellator.getWorldRenderer();
        int colorAlpha = (int) (alpha * 255.0F);
        worldRenderer.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR);
        // V axis follows vanilla's splash convention: screen top samples the bottom of the image.
        worldRenderer.pos(left, top + logoSize, 0.0D).tex(0.0D, 1.0D).color(255, 255, 255, colorAlpha).endVertex();
        worldRenderer.pos(left + logoSize, top + logoSize, 0.0D).tex(1.0D, 1.0D).color(255, 255, 255, colorAlpha).endVertex();
        worldRenderer.pos(left + logoSize, top, 0.0D).tex(1.0D, 0.0D).color(255, 255, 255, colorAlpha).endVertex();
        worldRenderer.pos(left, top, 0.0D).tex(0.0D, 0.0D).color(255, 255, 255, colorAlpha).endVertex();
        tessellator.draw();
    }

    /**
     * Decodes {@code phi_logo.png}, uploads it once through vanilla's {@link DynamicTexture} and
     * binds it. Any failure logs a single warning and leaves {@link #logoLocation} null, which
     * degrades the splash to a plain white screen without throwing or blocking startup.
     */
    private static void bindLogo(TextureManager textureManager) {
        if (logoLocation != null) {
            textureManager.bindTexture(logoLocation);
            return;
        }
        if (logoUnavailable) {
            return;
        }

        InputStream in = openLogoStream();
        if (in == null) {
            logoUnavailable = true;
            PhiLogger.warn("Splash logo not found on classpath: " + LOGO_RESOURCE
                    + " - showing a plain white splash.");
            return;
        }

        try {
            BufferedImage image = ImageIO.read(in);
            if (image == null) {
                logoUnavailable = true;
                PhiLogger.warn("Splash logo could not be decoded: " + LOGO_RESOURCE
                        + " - showing a plain white splash.");
                return;
            }

            logoLocation = textureManager.getDynamicTextureLocation(
                    "phiclient_splash_logo", new DynamicTexture(image));
            textureManager.bindTexture(logoLocation);
            // Vanilla uploads GUI textures with NEAREST filtering; the 512px logo is drawn
            // downscaled, so smooth it with LINEAR on this one texture object only.
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        } catch (Exception e) {
            logoUnavailable = true;
            PhiLogger.warn("Splash logo failed to load: " + LOGO_RESOURCE
                    + " - showing a plain white splash.");
        } finally {
            IoUtils.closeQuietly(in);
        }
    }

    /**
     * Opens the logo resource with the same resolution semantics as {@code ResourceUtils}: the
     * owning class first, then the system class loader (release builds sit on the system classpath).
     */
    private static InputStream openLogoStream() {
        InputStream in = PhiSplashScreen.class.getResourceAsStream(LOGO_RESOURCE);
        if (in == null) {
            in = ClassLoader.getSystemResourceAsStream(LOGO_RESOURCE.substring(1));
        }
        return in;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
