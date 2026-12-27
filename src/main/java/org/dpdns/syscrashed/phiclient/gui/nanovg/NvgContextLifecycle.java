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
 * <p>The other details: the GL2 backend is used (MC 1.8.9's context is GL2 level); NanoVG receives
 * the scaled GuiScreen dimensions and the physical device-pixel ratio while GL keeps the full
 * physical viewport. Business code therefore uses the GuiScreen {@code width / height} coordinate
 * space directly, and glyphs, anti-aliasing and image caches all share one physical-pixel budget.</p>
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
    private boolean cachedUnicode;

    /** Physical pixels covered by one logical GuiScreen coordinate for the current frame. */
    private float contentScale = 1.0F;

    /** Increments whenever the physical-pixel mapping changes; cache keys include it. */
    private int densityEpoch = 1;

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
     * Refreshes the physical-pixel density and advances the density epoch when the mapping changed.
     */
    private void refreshDensity() {
        int displayWidth = this.mc.displayWidth;
        int displayHeight = this.mc.displayHeight;
        int guiScale = this.mc.gameSettings.guiScale;
        boolean unicode = this.mc.isUnicode();
        if (this.cachedScaledResolution == null
                || this.cachedDisplayWidth != displayWidth
                || this.cachedDisplayHeight != displayHeight
                || this.cachedGuiScale != guiScale
                || this.cachedUnicode != unicode) {
            boolean hadCache = this.cachedScaledResolution != null;
            this.densityEpoch = nextDensityEpoch(this.densityEpoch, hadCache,
                    this.cachedDisplayWidth, this.cachedDisplayHeight, this.cachedUnicode,
                    this.cachedGuiScale, displayWidth, displayHeight, unicode, guiScale);
            ScaledResolution resolution = new ScaledResolution(this.mc);
            this.cachedScaledResolution = resolution;
            this.cachedDisplayWidth = displayWidth;
            this.cachedDisplayHeight = displayHeight;
            this.cachedGuiScale = guiScale;
            this.cachedUnicode = unicode;
            this.contentScale = contentScaleFor(displayWidth, displayHeight,
                    resolution.getScaledWidth(), resolution.getScaledHeight());
        }
    }

    /**
     * Resolves the physical pixels per logical coordinate from both the display framebuffer and
     * Minecraft's scaled-resolution dimensions.
     *
     * @param displayWidth    framebuffer width in physical pixels.
     * @param displayHeight   framebuffer height in physical pixels.
     * @param scaledWidth     scaled GuiScreen width used by the frame viewport.
     * @param scaledHeight    scaled GuiScreen height used by the frame viewport.
     * @return the positive physical-pixel density.
     */
    static float contentScaleFor(int displayWidth, int displayHeight,
                                 int scaledWidth, int scaledHeight) {
        if (displayWidth <= 0 || displayHeight <= 0 || scaledWidth <= 0 || scaledHeight <= 0) {
            return 1.0F;
        }
        float widthScale = (float) displayWidth / (float) scaledWidth;
        float heightScale = (float) displayHeight / (float) scaledHeight;
        float scale = Math.min(widthScale, heightScale);
        return Float.isNaN(scale) || Float.isInfinite(scale) || scale <= 0.0F ? 1.0F : scale;
    }

    /**
     * Computes the density epoch after one display observation.
     *
     * @param currentEpoch       the previous epoch.
     * @param hadCache           whether a previous display observation exists.
     * @param previousWidth      previous framebuffer width.
     * @param previousHeight     previous framebuffer height.
     * @param previousUnicode    previous forced-Unicode state.
     * @param previousGuiScale   previous configured GUI scale.
     * @param displayWidth       current framebuffer width.
     * @param displayHeight      current framebuffer height.
     * @param unicode            current forced-Unicode state.
     * @param guiScale           current configured GUI scale.
     * @return the stable or incremented positive epoch.
     */
    static int nextDensityEpoch(int currentEpoch, boolean hadCache,
                                int previousWidth, int previousHeight, boolean previousUnicode,
                                int previousGuiScale, int displayWidth, int displayHeight,
                                boolean unicode, int guiScale) {
        int epoch = Math.max(1, currentEpoch);
        if (!hadCache) {
            return epoch;
        }
        boolean changed = previousWidth != displayWidth
                || previousHeight != displayHeight
                || previousUnicode != unicode
                || previousGuiScale != guiScale;
        return changed ? epoch + 1 : epoch;
    }

    /**
     * @return the physical-pixel density used by the current logical coordinate space.
     */
    public float getContentScale() {
        refreshDensity();
        return this.contentScale;
    }

    /**
     * @return the cache epoch for the current physical-pixel mapping.
     */
    public int getDensityEpoch() {
        refreshDensity();
        return this.densityEpoch;
    }

    /**
     * Wraps a NanoVG frame: save GL state -&gt; beginFrame with the shared density -&gt; run the task
     * -&gt; endFrame -&gt; restore GL state.
     *
     * @param task  the actual drawing logic (coordinates use the GuiScreen width/height space).
     * @param scale whether to scale to physical pixels (GUI screens always pass true).
     */
    public void setupAndDraw(Runnable task, boolean scale) {
        if (task == null || !ensureReady()) {
            return;
        }

        PhiPerfProbe.get().countSetupAndDraw();

        refreshDensity();

        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int previousActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushClientAttrib(GL_CLIENT_ALL_ATTRIB_BITS);
        // NanoVG derives font raster scale from the current transform and clamps that factor to 4.
        // Keep the physical GL viewport, draw in logical GUI coordinates and pass the full density
        // through devicePixelRatio instead; this keeps high GUI scales crisp without nvgScale.
        GL11.glViewport(0, 0, this.mc.displayWidth, this.mc.displayHeight);

        boolean frameBegun = false;
        try {
            float frameWidth = scale
                    ? this.cachedScaledResolution.getScaledWidth() : this.mc.displayWidth;
            float frameHeight = scale
                    ? this.cachedScaledResolution.getScaledHeight() : this.mc.displayHeight;
            float devicePixelRatio = scale ? this.contentScale : 1.0F;
            NanoVG.nvgBeginFrame(this.context, frameWidth, frameHeight, devicePixelRatio);
            frameBegun = true;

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
