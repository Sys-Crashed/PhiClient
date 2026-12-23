package org.dpdns.syscrashed.phiclient.gui.nanovg;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Font;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.FontManager;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.perf.PhiPerfProbe;
import org.lwjgl.BufferUtils;
import org.lwjgl.nanovg.NSVGImage;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoSVG;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.nanovg.NanoVGGL2;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.system.MemoryUtil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
/**
 * The lifecycle of the NanoVG context
 * (package {@code org.dpdns.syscrashed.phiclient.gui.nanovg}).
 *
 * <p>Two critical fixes for MC 1.8.9:</p>
 * <ol>
 *   <li><b>Lazy context creation</b> ({@link #ensureReady()}): not created during
 *       {@code Minecraft#startGame}. NanoVG's GL2 backend <b>binds its own shader program</b> in
 *       {@code nvgCreate}, while MC 1.8.9's font atlas (built in {@code FontRenderer}'s constructor)
 *       uses the fixed pipeline - if NanoVG's program is still bound then, the glyph atlas is
 *       corrupted and every font in the game is garbled. So the context must be created only at the
 *       moment the GUI actually needs it.</li>
 *   <li><b>Explicit shader-program restore</b>: {@code glPushAttrib / glPopAttrib} does <b>not</b>
 *       include the current program, so after each frame we must restore {@code glUseProgram} to its
 *       previous value, otherwise MC's subsequent fixed-pipeline rendering bleeds into NanoVG's
 *       shader.</li>
 * </ol>
 *
 * <p>The other details: the GL2 backend is used (MC 1.8.9's context is GL2 level); drawing is sized
 * in physical pixels (displayWidth / displayHeight) then scaled via {@code nvgScale}, so business
 * code can use the GuiScreen {@code width / height} coordinate space directly.</p>
 */
public final class NvgContextLifecycle {

    private static final Logger LOGGER = LogManager.getLogger("PhiClient/NanoVG");

    /** {@code GL_CLIENT_ALL_ATTRIB_BITS}: LWJGL 2 does not expose this constant in GL11, so it is hard-coded from gl.h. */
    private static final int GL_CLIENT_ALL_ATTRIB_BITS = 0xFFFFFFFF;

    /** The Minecraft instance (the frame is sized after its display resolution). */
    private final Minecraft mc = Minecraft.getMinecraft();

    /** The font manager (the fonts are built with the context). */
    private final FontManager fontManager = new FontManager();

    /** The native NanoVG context handle (0 when it does not exist). */
    private long context;

    /** True when the context was created successfully. */
    private boolean ready;

    private ScaledResolution cachedScaledResolution;
    private int cachedDisplayWidth = -1;
    private int cachedDisplayHeight = -1;
    private int cachedGuiScale = -1;

    /** True when the creation failed (it is never retried). */
    private boolean failed;

    /** True while the creation is running (it must not be started twice). */
    private boolean creating;

    /** Releases the cached images before the context is destroyed. */
    private Runnable imageCleanup;

    /**
     * @param imageCleanup releases the cached images (the images live in the shape renderer).
     */
    public void setImageCleanup(Runnable imageCleanup) {
        this.imageCleanup = imageCleanup;
    }
    /**
     * Ensures the NanoVG context is available; returns false if it cannot be created (and only attempts
     * creation once).
     *
     * <p>Must be called on the render thread, after the GL context is ready.</p>
     *
     * @return true if the context is (now) usable.
     */
    public boolean ensureReady() {
        if (this.ready) {
            return true;
        }
        if (this.failed || this.creating) {
            return false;
        }

        this.creating = true;

        int previousProgram = 0;
        int previousMatrixMode = GL11.GL_MODELVIEW;
        int previousActiveTexture = GL13.GL_TEXTURE0;

        try {
            previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
            previousMatrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
            previousActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);

            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
            GL11.glPushClientAttrib(GL_CLIENT_ALL_ATTRIB_BITS);

            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPushMatrix();
            GL11.glLoadIdentity();

            this.context = NanoVGGL2.nvgCreate(NanoVGGL2.NVG_ANTIALIAS);
            if (this.context == 0L) {
                this.failed = true;
                PhiLogger.error("Failed to create NanoVG context (nvgCreate returned NULL).");
                return false;
            }

            this.fontManager.init(this.context);

            this.ready = true;
            PhiLogger.info("NanoVG context created: 0x" + Long.toHexString(this.context));
            LOGGER.info("OpenGL vendor: {}", glString(GL11.GL_VENDOR));
            LOGGER.info("OpenGL renderer: {}", glString(GL11.GL_RENDERER));
        } catch (Throwable t) {
            this.failed = true;
            this.context = 0L;
            PhiLogger.error("Failed to initialize NanoVG", t);
            return false;
        } finally {
            this.creating = false;

            // NanoVG leaves its shader program bound - must restore it, otherwise MC's fixed-pipeline
            // rendering (font atlas, HUD, blocks) would all run through NanoVG's shader.
            GL20.glUseProgram(previousProgram);
            GL11.glPopMatrix();
            GL11.glMatrixMode(previousMatrixMode);
            GL13.glActiveTexture(previousActiveTexture);
            GL11.glPopClientAttrib();
            GL11.glPopAttrib();
            GL20.glUseProgram(previousProgram);
        }

        return this.ready;
    }

    /**
     * @return true if the NanoVG context has been created successfully.
     */
    public boolean isReady() {
        return this.ready;
    }

    /**
     * @return the native NanoVG context handle (0 if not created).
     */
    public long getContext() {
        return this.context;
    }

    /**
     * Deletes the NanoVG context (called on shutdown).
     */
    public void shutdown() {
        if (!this.ready) {
            return;
        }
        try {
            if (this.imageCleanup != null) {
                this.imageCleanup.run();
            }

            NanoVGGL2.nvgDelete(this.context);
            PhiLogger.info("NanoVG context destroyed.");
        } catch (Throwable t) {
            PhiLogger.error("Failed to destroy NanoVG context", t);
        }
        this.ready = false;
        this.context = 0L;
    }

    /**
     * Wraps a NanoVG frame: save GL state -&gt; beginFrame -&gt; (optional scale by GuiScreen factor) -&gt;
     * run the task -&gt; endFrame -&gt; restore GL state.
     *
     * @param task  the actual drawing logic (coordinates use the GuiScreen width/height space).
     * @param scale whether to scale by the {@link ScaledResolution} factor (GUI screens always pass true).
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

    public void setupAndDraw(Runnable task, boolean scale) {
        if (task == null || !ensureReady()) {
            return;
        }

        PhiPerfProbe.get().countSetupAndDraw();

        ScaledResolution sr = scaledResolution();

        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int previousActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushClientAttrib(GL_CLIENT_ALL_ATTRIB_BITS);

        boolean frameBegun = false;
        try {
            NanoVG.nvgBeginFrame(this.context, this.mc.displayWidth, this.mc.displayHeight, 1.0F);
            frameBegun = true;

            if (scale) {
                NanoVG.nvgScale(this.context, sr.getScaleFactor(), sr.getScaleFactor());
            }

            task.run();

            // MC may have alpha test enabled; NanoVG's GL2 backend does not disable it, and without doing so
            // alpha-tested shapes would be discarded.
            GL11.glDisable(GL11.GL_ALPHA_TEST);
        } catch (Throwable t) {
            PhiLogger.error("Failed to draw NanoVG frame", t);
        } finally {
            if (frameBegun) {
                try {
                    NanoVG.nvgEndFrame(this.context);
                } catch (Throwable endFailure) {
                    PhiLogger.error("Failed to end NanoVG frame after a draw failure", endFailure);
                }
            }
            GL20.glUseProgram(previousProgram);
            GL13.glActiveTexture(previousActiveTexture);
            GL11.glPopClientAttrib();
            GL11.glPopAttrib();
        }
    }

    private static String glString(int name) {
        String value = GL11.glGetString(name);
        return value == null ? "<unknown>" : value;
    }
}
