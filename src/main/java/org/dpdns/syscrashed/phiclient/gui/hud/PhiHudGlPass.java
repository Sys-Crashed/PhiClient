package org.dpdns.syscrashed.phiclient.gui.hud;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;

/**
 * Isolated GUI-GL drawing pass for HUD elements that use Minecraft's item renderer (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>The pass establishes the vanilla GUI orthographic projection, prepares the fixed-function
 * item state, runs the supplied drawing task, and restores the caller's matrices, shader program,
 * texture unit, client attributes and cached GL state. It must never be nested inside a NanoVG
 * frame. A single pass can draw every GUI-GL HUD element before the optional NanoVG frame begins.</p>
 */
public final class PhiHudGlPass {

    private static final String LOG_PREFIX = "[HUD] ";
    /** {@code GL_CLIENT_ALL_ATTRIB_BITS}; LWJGL 2 does not expose the constant in GL11. */
    private static final int GL_CLIENT_ALL_ATTRIB_BITS = 0xFFFFFFFF;
    /** {@code GL_RESCALE_NORMAL}; LWJGL 2 exposes it through GlStateManager only. */
    private static final int GL_RESCALE_NORMAL = 0x803A;
    private static final float GUI_Z_TRANSLATION = -2000.0F;

    /**
     * LWJGL 2's generated {@code glGetFloat}/{@code glGetBoolean}/{@code glGetInteger} array
     * overloads unconditionally call {@code BufferChecks.checkBuffer(buffer, 16)}, regardless of
     * the queried pname or how many values the driver writes back. Every buffer passed to those
     * overloads must therefore have at least 16 elements.
     */
    private static final int GL_GET_BUFFER_SIZE = 16;
    private static final ByteBuffer COLOR_MASK_BUFFER =
            BufferUtils.createByteBuffer(GL_GET_BUFFER_SIZE);
    private static final FloatBuffer ALPHA_REFERENCE_BUFFER =
            BufferUtils.createFloatBuffer(GL_GET_BUFFER_SIZE);
    private static final FloatBuffer CURRENT_COLOR_BUFFER =
            BufferUtils.createFloatBuffer(GL_GET_BUFFER_SIZE);

    private final Minecraft mc = Minecraft.getMinecraft();

    /**
     * Executes one isolated GUI-GL HUD pass.
     *
     * @param viewportWidth  the scaled viewport width.
     * @param viewportHeight the scaled viewport height.
     * @param task           the drawing task.
     */
    public void draw(float viewportWidth, float viewportHeight, Runnable task) {
        if (task == null || !isPositiveFinite(viewportWidth) || !isPositiveFinite(viewportHeight)) {
            return;
        }

        int previousProgram = 0;
        int previousActiveTexture = GL13.GL_TEXTURE0;
        int previousMatrixMode = GL11.GL_MODELVIEW;
        float savedZLevel = 0.0F;
        boolean pushedAttributes = false;
        boolean pushedClientAttributes = false;
        boolean pushedProjection = false;
        boolean pushedModelView = false;
        boolean pushedTexture = false;
        StateSnapshot snapshot = null;

        try {
            previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
            previousActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
            previousMatrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
            savedZLevel = this.mc.getRenderItem().zLevel;

            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
            pushedAttributes = true;
            GL11.glPushClientAttrib(GL_CLIENT_ALL_ATTRIB_BITS);
            pushedClientAttributes = true;

            GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            snapshot = StateSnapshot.capture();

            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPushMatrix();
            pushedProjection = true;
            GL11.glLoadIdentity();
            GL11.glOrtho(0.0D, viewportWidth, viewportHeight, 0.0D, 1000.0D, 3000.0D);

            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPushMatrix();
            pushedModelView = true;
            GL11.glLoadIdentity();
            GL11.glTranslatef(0.0F, 0.0F, GUI_Z_TRANSLATION);

            GL11.glMatrixMode(GL11.GL_TEXTURE);
            GL11.glPushMatrix();
            pushedTexture = true;
            GL11.glMatrixMode(GL11.GL_MODELVIEW);

            GL20.glUseProgram(0);
            prepareItemState();
            this.mc.getRenderItem().zLevel = 0.0F;
            task.run();
        } catch (Throwable failure) {
            PhiLogger.error(LOG_PREFIX + "GUI-GL HUD pass failed; skipping it.", failure);
        } finally {
            this.mc.getRenderItem().zLevel = savedZLevel;

            if (pushedTexture) {
                GL11.glMatrixMode(GL11.GL_TEXTURE);
                GL11.glPopMatrix();
            }
            if (pushedModelView) {
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                GL11.glPopMatrix();
            }
            if (pushedProjection) {
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glPopMatrix();
            }
            GL11.glMatrixMode(previousMatrixMode);

            if (pushedClientAttributes) {
                GL11.glPopClientAttrib();
            }
            if (pushedAttributes) {
                GL11.glPopAttrib();
            }
            GL20.glUseProgram(previousProgram);

            // Raw attribute restoration does not update Minecraft's cached GlStateManager fields.
            // Reapply the captured values through GlStateManager so later vanilla draws observe a
            // cache and driver state that agree with each other.
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            if (snapshot != null) {
                snapshot.restore();
            }
            GL13.glActiveTexture(previousActiveTexture);
            GlStateManager.setActiveTexture(previousActiveTexture);
        }
    }

    private static void prepareItemState() {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.disableFog();
        GlStateManager.enableTexture2D();
        GlStateManager.enableRescaleNormal();
        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        RenderHelper.enableGUIStandardItemLighting();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
    }

    private static boolean isPositiveFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value) && value > 0.0F;
    }

    /**
     * Raw fixed-function state captured before the pass so GlStateManager caches can be synchronized
     * after the raw attribute stack is restored.
     */
    private static final class StateSnapshot {

        private final boolean alphaEnabled;
        private final int alphaFunc;
        private final float alphaRef;
        private final boolean lightingEnabled;
        private final boolean light0Enabled;
        private final boolean light1Enabled;
        private final boolean colorMaterialEnabled;
        private final int colorMaterialFace;
        private final int colorMaterialMode;
        private final boolean depthEnabled;
        private final int depthFunc;
        private final boolean depthMask;
        private final boolean blendEnabled;
        private final int blendSrcRgb;
        private final int blendDstRgb;
        private final int blendSrcAlpha;
        private final int blendDstAlpha;
        private final boolean textureEnabled;
        private final int textureBinding;
        private final boolean rescaleNormalEnabled;
        private final boolean cullEnabled;
        private final boolean fogEnabled;
        private final boolean redMask;
        private final boolean greenMask;
        private final boolean blueMask;
        private final boolean alphaMask;
        private final float currentRed;
        private final float currentGreen;
        private final float currentBlue;
        private final float currentAlpha;
        private final int shadeModel;

        private StateSnapshot(boolean alphaEnabled, int alphaFunc, float alphaRef,
                boolean lightingEnabled, boolean light0Enabled, boolean light1Enabled,
                boolean colorMaterialEnabled, int colorMaterialFace, int colorMaterialMode,
                boolean depthEnabled, int depthFunc, boolean depthMask, boolean blendEnabled,
                int blendSrcRgb, int blendDstRgb, int blendSrcAlpha, int blendDstAlpha,
                boolean textureEnabled, int textureBinding, boolean rescaleNormalEnabled,
                boolean cullEnabled, boolean fogEnabled, boolean redMask, boolean greenMask,
                boolean blueMask, boolean alphaMask, float currentRed, float currentGreen,
                float currentBlue, float currentAlpha, int shadeModel) {
            this.alphaEnabled = alphaEnabled;
            this.alphaFunc = alphaFunc;
            this.alphaRef = alphaRef;
            this.lightingEnabled = lightingEnabled;
            this.light0Enabled = light0Enabled;
            this.light1Enabled = light1Enabled;
            this.colorMaterialEnabled = colorMaterialEnabled;
            this.colorMaterialFace = colorMaterialFace;
            this.colorMaterialMode = colorMaterialMode;
            this.depthEnabled = depthEnabled;
            this.depthFunc = depthFunc;
            this.depthMask = depthMask;
            this.blendEnabled = blendEnabled;
            this.blendSrcRgb = blendSrcRgb;
            this.blendDstRgb = blendDstRgb;
            this.blendSrcAlpha = blendSrcAlpha;
            this.blendDstAlpha = blendDstAlpha;
            this.textureEnabled = textureEnabled;
            this.textureBinding = textureBinding;
            this.rescaleNormalEnabled = rescaleNormalEnabled;
            this.cullEnabled = cullEnabled;
            this.fogEnabled = fogEnabled;
            this.redMask = redMask;
            this.greenMask = greenMask;
            this.blueMask = blueMask;
            this.alphaMask = alphaMask;
            this.currentRed = currentRed;
            this.currentGreen = currentGreen;
            this.currentBlue = currentBlue;
            this.currentAlpha = currentAlpha;
            this.shadeModel = shadeModel;
        }

        private static StateSnapshot capture() {
            ALPHA_REFERENCE_BUFFER.clear();
            GL11.glGetFloat(GL11.GL_ALPHA_TEST_REF, ALPHA_REFERENCE_BUFFER);
            float alphaRef = ALPHA_REFERENCE_BUFFER.get(0);

            CURRENT_COLOR_BUFFER.clear();
            GL11.glGetFloat(GL11.GL_CURRENT_COLOR, CURRENT_COLOR_BUFFER);
            float currentRed = CURRENT_COLOR_BUFFER.get(0);
            float currentGreen = CURRENT_COLOR_BUFFER.get(1);
            float currentBlue = CURRENT_COLOR_BUFFER.get(2);
            float currentAlpha = CURRENT_COLOR_BUFFER.get(3);

            COLOR_MASK_BUFFER.clear();
            GL11.glGetBoolean(GL11.GL_COLOR_WRITEMASK, COLOR_MASK_BUFFER);
            boolean redMask = COLOR_MASK_BUFFER.get(0) != 0;
            boolean greenMask = COLOR_MASK_BUFFER.get(1) != 0;
            boolean blueMask = COLOR_MASK_BUFFER.get(2) != 0;
            boolean alphaMask = COLOR_MASK_BUFFER.get(3) != 0;

            return new StateSnapshot(
                    GL11.glIsEnabled(GL11.GL_ALPHA_TEST),
                    GL11.glGetInteger(GL11.GL_ALPHA_TEST_FUNC), alphaRef,
                    GL11.glIsEnabled(GL11.GL_LIGHTING),
                    GL11.glIsEnabled(GL11.GL_LIGHT0),
                    GL11.glIsEnabled(GL11.GL_LIGHT1),
                    GL11.glIsEnabled(GL11.GL_COLOR_MATERIAL),
                    GL11.glGetInteger(GL11.GL_COLOR_MATERIAL_FACE),
                    GL11.glGetInteger(GL11.GL_COLOR_MATERIAL_PARAMETER),
                    GL11.glIsEnabled(GL11.GL_DEPTH_TEST),
                    GL11.glGetInteger(GL11.GL_DEPTH_FUNC),
                    GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK),
                    GL11.glIsEnabled(GL11.GL_BLEND),
                    GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB),
                    GL11.glGetInteger(GL14.GL_BLEND_DST_RGB),
                    GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA),
                    GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA),
                    GL11.glIsEnabled(GL11.GL_TEXTURE_2D),
                    GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D),
                    GL11.glIsEnabled(GL_RESCALE_NORMAL),
                    GL11.glIsEnabled(GL11.GL_CULL_FACE),
                    GL11.glIsEnabled(GL11.GL_FOG),
                    redMask, greenMask, blueMask, alphaMask,
                    currentRed, currentGreen, currentBlue, currentAlpha,
                    GL11.glGetInteger(GL11.GL_SHADE_MODEL));
        }

        private void restore() {
            if (this.blendEnabled) {
                GlStateManager.enableBlend();
            } else {
                GlStateManager.disableBlend();
            }
            GlStateManager.tryBlendFuncSeparate(this.blendSrcRgb, this.blendDstRgb,
                    this.blendSrcAlpha, this.blendDstAlpha);

            if (this.alphaEnabled) {
                GlStateManager.enableAlpha();
            } else {
                GlStateManager.disableAlpha();
            }
            GlStateManager.alphaFunc(this.alphaFunc, this.alphaRef);

            if (this.lightingEnabled) {
                GlStateManager.enableLighting();
            } else {
                GlStateManager.disableLighting();
            }
            if (this.light0Enabled) {
                GlStateManager.enableLight(0);
            } else {
                GlStateManager.disableLight(0);
            }
            if (this.light1Enabled) {
                GlStateManager.enableLight(1);
            } else {
                GlStateManager.disableLight(1);
            }
            if (this.colorMaterialEnabled) {
                GlStateManager.enableColorMaterial();
            } else {
                GlStateManager.disableColorMaterial();
            }
            GlStateManager.colorMaterial(this.colorMaterialFace, this.colorMaterialMode);

            if (this.depthEnabled) {
                GlStateManager.enableDepth();
            } else {
                GlStateManager.disableDepth();
            }
            GlStateManager.depthFunc(this.depthFunc);
            GlStateManager.depthMask(this.depthMask);

            if (this.textureEnabled) {
                GlStateManager.enableTexture2D();
            } else {
                GlStateManager.disableTexture2D();
            }
            GlStateManager.bindTexture(this.textureBinding);

            if (this.rescaleNormalEnabled) {
                GlStateManager.enableRescaleNormal();
            } else {
                GlStateManager.disableRescaleNormal();
            }
            if (this.cullEnabled) {
                GlStateManager.enableCull();
            } else {
                GlStateManager.disableCull();
            }
            if (this.fogEnabled) {
                GlStateManager.enableFog();
            } else {
                GlStateManager.disableFog();
            }

            GlStateManager.colorMask(this.redMask, this.greenMask, this.blueMask, this.alphaMask);
            GlStateManager.color(this.currentRed, this.currentGreen, this.currentBlue,
                    this.currentAlpha);
            GlStateManager.shadeModel(this.shadeModel);
        }
    }
}
