package org.dpdns.syscrashed.phiclient.gui.nanovg;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Font;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.FontManager;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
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
 * The state of the NanoVG canvas
 * (package {@code org.dpdns.syscrashed.phiclient.gui.nanovg}).
 *
 * <p>The state helpers are the save / restore pair and the transformations of the canvas. They
 * always belong to the context, so they read the handle from the lifecycle instead of holding a
 * copy of it (the context is created lazily and can be destroyed again).</p>
 */
public final class NvgStateScope implements NvgScope.State {

    /** The lifecycle of the NanoVG context (it owns the handle). */
    private final NvgContextLifecycle lifecycle;

    /**
     * @param lifecycle the lifecycle of the NanoVG context.
     */
    public NvgStateScope(NvgContextLifecycle lifecycle) {
        this.lifecycle = lifecycle;
    }
    /** Saves the current NanoVG state (push). */
    public void save() {
        NanoVG.nvgSave(this.lifecycle.getContext());
    }

    /** Restores the most recently saved NanoVG state (pop). */
    public void restore() {
        NanoVG.nvgRestore(this.lifecycle.getContext());
    }

    /** Translates the current NanoVG coordinate system. */
    public void translate(float x, float y) {
        NanoVG.nvgTranslate(this.lifecycle.getContext(), x, y);
    }

    /** Scales the current NanoVG coordinate system. */
    public void scale(float x, float y) {
        NanoVG.nvgScale(this.lifecycle.getContext(), x, y);
    }

    /**
     * Skews the current NanoVG coordinate system along the x axis.
     *
     * <p>Used to build the global shape of the interface: a rounded rectangle that is sheared by
     * {@link PhiSkew#SHEAR_DEGREES} becomes a parallelogram with rounded corners.</p>
     *
     * @param degrees the shear angle in degrees.
     */
    public void skewX(float degrees) {
        NanoVG.nvgSkewX(this.lifecycle.getContext(), (float) Math.toRadians(degrees));
    }

    /** Rotates the current NanoVG coordinate system around its origin. */
    public void rotate(float degrees) {
        NanoVG.nvgRotate(this.lifecycle.getContext(), (float) Math.toRadians(degrees));
    }

    /** Sets a scissor rectangle (clips subsequent drawing, replacing any previous scissor). */
    public void scissor(float x, float y, float width, float height) {
        NanoVG.nvgScissor(this.lifecycle.getContext(), x, y, width, height);
    }

    /**
     * Intersects the current scissor with the given rectangle instead of replacing it. Used by
     * nested clipped drawing (for example the hover sheen inside a clipped list row): the inner
     * clip must never widen the clip the caller already set, or the drawing would spill out of the
     * viewport.
     */
    public void intersectScissor(float x, float y, float width, float height) {
        NanoVG.nvgIntersectScissor(this.lifecycle.getContext(), x, y, width, height);
    }

    /** Removes the scissor rectangle. */
    public void resetScissor() {
        NanoVG.nvgResetScissor(this.lifecycle.getContext());
    }

    /**
     * Sets the global alpha that is applied to every subsequent draw call.
     *
     * @param alpha the alpha value in the range {@code [0, 1]}.
     */
    public void setGlobalAlpha(float alpha) {
        NanoVG.nvgGlobalAlpha(this.lifecycle.getContext(), Math.max(0.0F, Math.min(1.0F, alpha)));
    }

    /** Resets the global alpha back to 1. */
    public void resetGlobalAlpha() {
        NanoVG.nvgGlobalAlpha(this.lifecycle.getContext(), 1.0F);
    }
}