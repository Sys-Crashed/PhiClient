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
 * The reusable color objects of the NanoVG layer.
 *
 * <p>NanoVG copies the color values into its own state, so one scratch object per role is enough
 * and no native memory is allocated while drawing. The gradient needs a second object, because
 * both end points have to be alive at the same time.</p>
 */
public final class NvgColors {

    /** Reused color object (avoids allocating native memory on every draw). */
    private NVGColor scratchColor;

    /** Second color object used for gradients. */
    private NVGColor scratchColorAlt;
    /**
     * ARGB (0xAARRGGBB) -&gt; NanoVG color.
     */
    public NVGColor color(int argb) {
        if (this.scratchColor == null) {
            this.scratchColor = NVGColor.create();
        }
        return fill(this.scratchColor, argb);
    }

    /**
     * The gradient's second end-point color (uses a separate buffer from {@link #color(int)} to avoid clobbering).
     */
    public NVGColor colorAlt(int argb) {
        if (this.scratchColorAlt == null) {
            this.scratchColorAlt = NVGColor.create();
        }
        return fill(this.scratchColorAlt, argb);
    }

    private static NVGColor fill(NVGColor target, int argb) {
        NanoVG.nvgRGBA(
                (byte) ((argb >> 16) & 0xFF),
                (byte) ((argb >> 8) & 0xFF),
                (byte) (argb & 0xFF),
                (byte) ((argb >> 24) & 0xFF),
                target);
        return target;
    }
}