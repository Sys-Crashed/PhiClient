package org.dpdns.syscrashed.phiclient.gui.render;

import java.util.List;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.perf.PhiPerfProbe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.client.shader.Shader;
import net.minecraft.client.shader.ShaderGroup;
import net.minecraft.client.shader.ShaderManager;
import net.minecraft.client.shader.ShaderUniform;
import net.minecraft.util.ResourceLocation;

/**
 * Background blur: a two-pass (horizontal + vertical) Gaussian blur using Minecraft's own shader pipeline
 * (package {@code org.dpdns.syscrashed.phiclient.gui.render}).
 *
 * <p>Approach:</p>
 * <ul>
 *   <li>the shader is {@code assets/minecraft/shaders/post/blurArea.json} (kept in the repo resources);
 *       its two internal passes do horizontal and vertical blur;</li>
 *   <li>{@code BlurXY / BlurCoord} define the blurred region and {@code Radius} defines the strength;
 *       these uniforms have no public setter in 1.8.9, so they are set per-shader via
 *       {@link ShaderGroupAccess} (which finds the shader list by type reflection);</li>
 *   <li>the blurred result is written back to MC's main framebuffer, which is then re-bound.</li>
 * </ul>
 *
 * <p>Compared to hand-rolling an FBO + Gaussian pass, going through MC's {@link ShaderGroup} has two
 * advantages: the framebuffer chain is managed by MC (no missed viewport / texture-filter restores) and
 * it does not touch MC's {@code GlStateManager} cache.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #render(float, float)} - blurs the current main framebuffer (writes the result back).</li>
 *   <li>{@link #captureHudGlass(float, float)} - blurs into an offscreen target for shape-masked HUD glass.</li>
 *   <li>{@link #delete()} - releases the self-managed resources (called on game exit).</li>
 * </ul>
 */
public final class BlurRenderer {

    /** The blur post-processing script. */
    private static final ResourceLocation BLUR_SHADER = new ResourceLocation("shaders/post/blurArea.json");

    /** Offscreen full-frame blur used by HUD glass surfaces without modifying the main framebuffer. */
    private static final ResourceLocation HUD_GLASS_SHADER =
            new ResourceLocation("shaders/post/hudGlassBlur.json");

    private static final String HUD_GLASS_INTERMEDIATE = "hudGlassIntermediate";
    private static final String HUD_GLASS_OUTPUT = "hudGlassOutput";
    private static final int GL_LINEAR = 9729;

    private final Minecraft mc = Minecraft.getMinecraft();

    private ShaderGroup shaderGroup;
    private int lastWidth = -1;
    private int lastHeight = -1;
    private boolean disabled;

    private ShaderGroup hudGlassGroup;
    private int hudGlassLastWidth = -1;
    private int hudGlassLastHeight = -1;
    private boolean hudGlassDisabled;

    private ScaledResolution cachedScaledResolution;
    private int cachedDisplayWidth = -1;
    private int cachedDisplayHeight = -1;
    private int cachedGuiScale = -1;

    /**
     * Blurs the whole main framebuffer once (result is written back to the main framebuffer). If any
     * step fails, the renderer permanently disables itself and logs only once, to avoid spamming every
     * frame / crashing the game.
     *
     * @param partialTicks the render interpolation factor.
     * @param radius       the blur radius.
     */
    public void render(float partialTicks, float radius) {
        ScaledResolution sr = scaledResolution();
        render(partialTicks, radius, 0.0F, 0.0F, sr.getScaledWidth(), sr.getScaledHeight());
    }

    /**
     * Blurs only the given rectangle of the main framebuffer (result is written back). The rectangle
     * is given in the scaled GuiScreen coordinate space; it is widened and clamped inside the shader
     * via the {@code BlurXY / BlurCoord} region uniforms, so only the area behind a modal overlay is
     * blurred and the rest of the frame stays untouched.
     *
     * @param partialTicks the render interpolation factor.
     * @param radius       the blur radius.
     * @param x            the left x of the region.
     * @param y            the top y of the region.
     * @param width        the width of the region.
     * @param height       the height of the region.
     */
    public void render(float partialTicks, float radius, float x, float y, float width, float height) {
        if (this.disabled) {
            return;
        }

        try {
            if (!OpenGlHelper.shadersSupported) {
                this.disabled = true;
                PhiLogger.warn("Blur disabled: shaders are not supported.");
                return;
            }

            if (this.shaderGroup == null || this.lastWidth != this.mc.displayWidth || this.lastHeight != this.mc.displayHeight) {
                if (this.shaderGroup != null) {
                    this.shaderGroup.deleteShaderGroup();
                    this.shaderGroup = null;
                }

                Framebuffer main = this.mc.getFramebuffer();
                this.shaderGroup = new ShaderGroup(this.mc.getTextureManager(), this.mc.getResourceManager(), main, BLUR_SHADER);

                // Must call this: in 1.8.9 only createBindFramebuffers will
                //   1) resetProjectionMatrix() build the projection matrix;
                //   2) distribute the projection matrix to every shader.
                // Without it, the ProjMat uniform receives a null Matrix4f and
                // Shader.loadShader throws NullPointerException (this step is required here too).
                this.shaderGroup.createBindFramebuffers(this.mc.displayWidth, this.mc.displayHeight);

                this.lastWidth = this.mc.displayWidth;
                this.lastHeight = this.mc.displayHeight;
            }

            applyUniforms(radius, x, y, width, height);

            PhiPerfProbe.get().countBlur();

            this.shaderGroup.loadShaderGroup(partialTicks);

            this.mc.getFramebuffer().bindFramebuffer(true);
        } catch (Throwable t) {
            this.disabled = true;
            PhiLogger.error("Blur failed and has been disabled", t);
        }
    }

    /**
     * Renders a full-frame blurred copy to an offscreen framebuffer while leaving the main
     * framebuffer untouched.
     *
     * <p>The returned framebuffer's color texture is intended to be sampled by NanoVG and masked to
     * each HUD shape, matching the shape-masked glass approach used by SoarClient v8 without
     * changing the main framebuffer outside the HUD.</p>
     *
     * @param partialTicks the render interpolation factor.
     * @param radius       the blur radius.
     * @return the blurred output framebuffer, or {@code null} when the blur is unavailable.
     */
    public Framebuffer captureHudGlass(float partialTicks, float radius) {
        if (this.hudGlassDisabled) {
            return null;
        }

        try {
            if (!OpenGlHelper.shadersSupported) {
                this.hudGlassDisabled = true;
                PhiLogger.warn("HUD glass blur disabled: shaders are not supported.");
                return null;
            }

            if (this.hudGlassGroup == null
                    || this.hudGlassLastWidth != this.mc.displayWidth
                    || this.hudGlassLastHeight != this.mc.displayHeight) {
                if (this.hudGlassGroup != null) {
                    this.hudGlassGroup.deleteShaderGroup();
                    this.hudGlassGroup = null;
                }

                Framebuffer main = this.mc.getFramebuffer();
                this.hudGlassGroup = new ShaderGroup(this.mc.getTextureManager(),
                        this.mc.getResourceManager(), main, HUD_GLASS_SHADER);
                this.hudGlassGroup.createBindFramebuffers(this.mc.displayWidth, this.mc.displayHeight);

                Framebuffer intermediate = this.hudGlassGroup.getFramebufferRaw(HUD_GLASS_INTERMEDIATE);
                Framebuffer output = this.hudGlassGroup.getFramebufferRaw(HUD_GLASS_OUTPUT);
                if (output == null) {
                    throw new IllegalStateException("HUD glass blur output target is missing.");
                }
                if (intermediate != null) {
                    intermediate.setFramebufferFilter(GL_LINEAR);
                }
                output.setFramebufferFilter(GL_LINEAR);

                this.hudGlassLastWidth = this.mc.displayWidth;
                this.hudGlassLastHeight = this.mc.displayHeight;
            }

            applyRadius(this.hudGlassGroup, radius);
            PhiPerfProbe.get().countBlur();
            this.hudGlassGroup.loadShaderGroup(partialTicks);
            return this.hudGlassGroup.getFramebufferRaw(HUD_GLASS_OUTPUT);
        } catch (Throwable failure) {
            this.hudGlassDisabled = true;
            if (this.hudGlassGroup != null) {
                try {
                    this.hudGlassGroup.deleteShaderGroup();
                } catch (Throwable ignored) {
                    // The original failure is more useful than a cleanup failure.
                }
                this.hudGlassGroup = null;
            }
            PhiLogger.error("HUD glass blur failed and has been disabled", failure);
            return null;
        } finally {
            this.mc.getFramebuffer().bindFramebuffer(true);
        }
    }

    /**
     * Sets the uniforms for both passes: {@code BlurXY} is the region origin, {@code BlurCoord} is the
     * region size (both halved to match the half-resolution blur). The region is given in scaled
     * GuiScreen coordinates; the {@code y} axis is flipped because the shader reads the framebuffer
     * texture with its origin at the bottom left, while GuiScreen coordinates grow downwards.
     */
    private ScaledResolution scaledResolution() {
        int guiScale = this.mc.gameSettings.guiScale;
        if (this.cachedScaledResolution == null
                || this.cachedDisplayWidth != this.mc.displayWidth
                || this.cachedDisplayHeight != this.mc.displayHeight
                || this.cachedGuiScale != guiScale) {
            this.cachedScaledResolution = new ScaledResolution(this.mc);
            this.cachedDisplayWidth = this.mc.displayWidth;
            this.cachedDisplayHeight = this.mc.displayHeight;
            this.cachedGuiScale = guiScale;
        }
        return this.cachedScaledResolution;
    }

    private void applyUniforms(float radius, float x, float y, float width, float height) {
        ScaledResolution sr = scaledResolution();

        float scale = sr.getScaleFactor();
        int scaledWidth = sr.getScaledWidth();
        int scaledHeight = sr.getScaledHeight();

        List<Shader> shaders = ShaderGroupAccess.getShaders(this.shaderGroup);
        if (shaders == null) {
            return;
        }

        for (Shader shader : shaders) {
            ShaderManager manager = shader.getShaderManager();
            if (manager == null) {
                continue;
            }

            setUniform(manager, "BlurXY", x * (scale / 2.0F),
                    (scaledHeight - y - height) * (scale / 2.0F));
            setUniform(manager, "BlurCoord", width * (scale / 2.0F), height * (scale / 2.0F));
            setUniform(manager, "Radius", radius);
        }
    }

    private static void applyRadius(ShaderGroup group, float radius) {
        List<Shader> shaders = ShaderGroupAccess.getShaders(group);
        if (shaders == null) {
            return;
        }

        for (Shader shader : shaders) {
            ShaderManager manager = shader.getShaderManager();
            if (manager != null) {
                setUniform(manager, "Radius", radius);
            }
        }
    }

    private static void setUniform(ShaderManager manager, String name, float a, float b) {
        ShaderUniform uniform = manager.getShaderUniform(name);
        if (uniform != null) {
            uniform.set(a, b);
        }
    }

    private static void setUniform(ShaderManager manager, String name, float a) {
        ShaderUniform uniform = manager.getShaderUniform(name);
        if (uniform != null) {
            uniform.set(a);
        }
    }

    /**
     * Releases the self-managed resources (called when the game exits).
     */
    public void delete() {
        if (this.shaderGroup != null) {
            this.shaderGroup.deleteShaderGroup();
            this.shaderGroup = null;
        }
        if (this.hudGlassGroup != null) {
            this.hudGlassGroup.deleteShaderGroup();
            this.hudGlassGroup = null;
        }
    }
}
