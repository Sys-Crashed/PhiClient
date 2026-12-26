package org.dpdns.syscrashed.phiclient.management.render;

import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.render.ShaderGroupAccess;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.lwjgl.opengl.GL11;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.client.shader.Shader;
import net.minecraft.client.shader.ShaderGroup;
import net.minecraft.client.shader.ShaderUniform;
import net.minecraft.util.ResourceLocation;

/**
 * SoarClient-style temporal motion blur for the world pass (package
 * {@code org.dpdns.syscrashed.phiclient.management.render}).
 *
 * <p>The renderer uses Minecraft 1.8.9's {@link ShaderGroup} pipeline and the bundled
 * {@code motion_blur} post-process script: current main framebuffer to swap with the previous
 * frame as {@code PrevSampler}, swap to the previous target, and swap back to the main
 * framebuffer. The {@code BlurFactor} comes from the module's SoarClient-compatible amount setting
 * and is not scaled by refresh rate. The optional legacy accumulation mode is applied in
 * {@code Minecraft.updateDisplay}, immediately before the back buffer is swapped. HUD and screen
 * drawing happen after the world pass, so they remain sharp in shader mode.</p>
 */
public final class MotionBlurRenderer {

    private static final MotionBlurRenderer INSTANCE = new MotionBlurRenderer();
    private static final ResourceLocation MOTION_BLUR_SHADER =
            new ResourceLocation("minecraft:shaders/post/motion_blur.json");
    private static final String UNIFORM_BLUR_FACTOR = "BlurFactor";
    private static final String LOG_PREFIX = "[Motion Blur] ";
    private static final long ACCUM_ERROR_CHECK_INTERVAL_NANOS = 1000000000L;

    private ShaderGroup shaderGroup;
    private ShaderUniform blurFactorUniform;
    private int groupWidth = -1;
    private int groupHeight = -1;
    private boolean historyPrimed;
    private boolean renderedThisFrame;
    private Object lastWorld;
    private Object lastViewEntity;
    private int lastPerspective = -1;
    private boolean shaderFailed;
    private boolean accumFailed;
    private long nextAccumErrorCheckNanos;

    private MotionBlurRenderer() {
    }

    /**
     * @return the shared renderer instance.
     */
    public static MotionBlurRenderer get() {
        return INSTANCE;
    }

    /**
     * Resets the renderer for a fresh module activation.
     */
    public void reset() {
        releaseGroup();
        clearTracking();
        this.shaderFailed = false;
        this.accumFailed = false;
        this.nextAccumErrorCheckNanos = 0L;
    }

    /**
     * Releases shader-group resources when the module is disabled or the client stops.
     */
    public void delete() {
        releaseGroup();
        clearTracking();
        this.accumFailed = false;
        this.nextAccumErrorCheckNanos = 0L;
    }

    /**
     * Marks the start of one {@code updateCameraAndRender} call so a single frame can never run the
     * shader group more than once.
     */
    public void beginFrame() {
        this.renderedThisFrame = false;
    }

    /**
     * Applies the SoarClient motion-blur shader group after world rendering and before HUD
     * rendering.
     *
     * @param partialTicks the current render interpolation factor.
     * @param amount       the SoarClient-compatible previous-frame mix amount.
     */
    public void render(float partialTicks, float amount) {
        if (this.shaderFailed || this.renderedThisFrame) {
            return;
        }
        this.renderedThisFrame = true;

        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null) {
            this.shaderFailed = true;
            return;
        }
        if (!OpenGlHelper.shadersSupported || !OpenGlHelper.isFramebufferEnabled()) {
            fail(new IllegalStateException("Framebuffer shader support is unavailable."));
            return;
        }

        Framebuffer main = minecraft.getFramebuffer();
        if (main == null
                || minecraft.theWorld == null
                || minecraft.getRenderViewEntity() == null
                || minecraft.displayWidth <= 0
                || minecraft.displayHeight <= 0
                || main.framebufferWidth <= 0
                || main.framebufferHeight <= 0) {
            return;
        }

        try {
            Object world = minecraft.theWorld;
            Object viewEntity = minecraft.getRenderViewEntity();
            int perspective = minecraft.gameSettings != null
                    ? minecraft.gameSettings.thirdPersonView : 0;
            if (world != this.lastWorld
                    || viewEntity != this.lastViewEntity
                    || perspective != this.lastPerspective) {
                releaseGroup();
                this.lastWorld = world;
                this.lastViewEntity = viewEntity;
                this.lastPerspective = perspective;
            }

            if (this.shaderGroup == null
                    || this.groupWidth != minecraft.displayWidth
                    || this.groupHeight != minecraft.displayHeight) {
                createGroup(minecraft, main);
            }

            this.blurFactorUniform.set(this.historyPrimed
                    ? clamp(amount, 0.0F, 1.0F) : 0.0F);
            this.historyPrimed = true;

            GlStateManager.matrixMode(GL11.GL_TEXTURE);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            this.shaderGroup.loadShaderGroup(partialTicks);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        } catch (Throwable failure) {
            fail(failure);
        }
    }

    /**
     * Applies SoarClient's legacy accumulation-buffer mode at the display-update boundary.
     *
     * @param amount the previous-frame mix amount in {@code [0.1, 0.9]}.
     */
    public void renderAccum(float amount) {
        if (this.accumFailed) {
            return;
        }

        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.thePlayer == null) {
            return;
        }

        try {
            float factor = clamp(amount, 0.0F, 1.0F);
            GL11.glAccum(GL11.GL_MULT, factor);
            GL11.glAccum(GL11.GL_ACCUM, 1.0F - factor);
            GL11.glAccum(GL11.GL_RETURN, 1.0F);

            long now = System.nanoTime();
            if (now >= this.nextAccumErrorCheckNanos) {
                this.nextAccumErrorCheckNanos = now + ACCUM_ERROR_CHECK_INTERVAL_NANOS;
                if (GL11.glGetError() == GL11.GL_INVALID_OPERATION) {
                    this.accumFailed = true;
                    PhiLogger.warn(LOG_PREFIX
                            + "Accum mode is unavailable on this driver; Shader mode is unaffected.");
                }
            }
        } catch (Throwable failure) {
            this.accumFailed = true;
            PhiLogger.error(LOG_PREFIX
                    + "Accum mode failed and has been disabled for this module session.", failure);
        }
    }

    private void createGroup(Minecraft minecraft, Framebuffer main) throws Exception {
        releaseGroup();
        ShaderGroup created = new ShaderGroup(minecraft.getTextureManager(),
                minecraft.getResourceManager(), main, MOTION_BLUR_SHADER);
        created.createBindFramebuffers(minecraft.displayWidth, minecraft.displayHeight);

        ShaderUniform found = findBlurFactor(created);
        if (found == null) {
            try {
                created.deleteShaderGroup();
            } catch (Throwable ignored) {
                // The original failure is more useful than a secondary cleanup failure.
            }
            throw new IllegalStateException("Motion blur shader does not expose BlurFactor.");
        }

        this.shaderGroup = created;
        this.blurFactorUniform = found;
        this.groupWidth = minecraft.displayWidth;
        this.groupHeight = minecraft.displayHeight;
        this.historyPrimed = false;
    }

    private static ShaderUniform findBlurFactor(ShaderGroup group) {
        List<Shader> shaders = ShaderGroupAccess.getShaders(group);
        if (shaders == null) {
            return null;
        }
        for (Shader shader : shaders) {
            if (shader == null || shader.getShaderManager() == null) {
                continue;
            }
            ShaderUniform uniform =
                    shader.getShaderManager().getShaderUniform(UNIFORM_BLUR_FACTOR);
            if (uniform != null) {
                return uniform;
            }
        }
        return null;
    }

    private void fail(Throwable failure) {
        this.shaderFailed = true;
        releaseGroup();
        clearTracking();
        PhiLogger.error(LOG_PREFIX + "renderer failed and has been disabled for this module session.",
                failure);
    }

    private void clearTracking() {
        this.historyPrimed = false;
        this.renderedThisFrame = false;
        this.lastWorld = null;
        this.lastViewEntity = null;
        this.lastPerspective = -1;
    }

    private void releaseGroup() {
        this.blurFactorUniform = null;
        this.groupWidth = -1;
        this.groupHeight = -1;
        this.historyPrimed = false;
        if (this.shaderGroup == null) {
            return;
        }

        try {
            this.shaderGroup.deleteShaderGroup();
        } catch (Throwable ignored) {
            // Cleanup during context shutdown may race a lost GL context; never mask shutdown.
        } finally {
            this.shaderGroup = null;
            rebindMainFramebuffer();
        }
    }

    private static void rebindMainFramebuffer() {
        Minecraft minecraft = Minecraft.getMinecraft();
        Framebuffer main = minecraft != null ? minecraft.getFramebuffer() : null;
        if (main == null) {
            return;
        }

        try {
            main.bindFramebuffer(true);
        } catch (Throwable ignored) {
            // The client may already be tearing down its GL context.
        }
    }

    private static float clamp(float value, float minimum, float maximum) {
        return value < minimum ? minimum : (value > maximum ? maximum : value);
    }
}
