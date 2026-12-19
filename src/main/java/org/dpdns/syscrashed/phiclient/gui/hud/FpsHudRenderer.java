package org.dpdns.syscrashed.phiclient.gui.hud;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.i18n.PhiLanguage;
import org.dpdns.syscrashed.phiclient.management.module.impl.FpsModule;

import net.minecraft.client.Minecraft;

/**
 * FPS HUD renderer (package {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>The displayed string is rebuilt only when the debug FPS, the {@code showLabel} setting or the
 * active language changes. The renderer draws only inside the local rectangle supplied by the HUD
 * runtime.</p>
 */
public final class FpsHudRenderer implements PhiHudRenderer {

    private final FpsModule module;
    private final float baseScale;

    private String cachedText;
    private int cachedFps = Integer.MIN_VALUE;
    private boolean cachedShowLabel;
    private PhiLanguage cachedLanguage;

    /**
     * @param module the FPS module supplying the label setting.
     * @param baseScale the baseline visual multiplier applied at user scale {@code 1.0}.
     */
    public FpsHudRenderer(FpsModule module, float baseScale) {
        if (module == null) {
            throw new IllegalArgumentException("FPS module must not be null.");
        }
        if (!isPositiveFinite(baseScale)) {
            throw new IllegalArgumentException("FPS base scale must be positive and finite.");
        }
        this.module = module;
        this.baseScale = baseScale;
    }

    @Override
    public String getHudId() {
        return FpsModule.ID;
    }

    @Override
    public Size measure(NanoVGManager nvg, boolean preview) {
        this.refreshText();
        return new Size(PhiHudStyle.panelWidth(nvg, this.cachedText) * this.baseScale,
                PhiHudStyle.PANEL_HEIGHT * this.baseScale);
    }

    @Override
    public void draw(NanoVGManager nvg, float x, float y, float width, float height,
            float scale, PhiHudRenderContext context) {
        this.refreshText();
        PhiHudStyle.drawTextPanel(nvg, x, y, width, height, scale * this.baseScale, context,
                this.cachedText);
    }

    private void refreshText() {
        int fps = Minecraft.getDebugFPS();
        boolean showLabel = this.module.isShowLabel();
        PhiLanguage language = PhiI18n.current();
        if (this.cachedText != null
                && fps == this.cachedFps
                && showLabel == this.cachedShowLabel
                && language == this.cachedLanguage) {
            return;
        }

        this.cachedText = showLabel
                ? PhiI18n.tr("hud.fps.label", Integer.valueOf(fps))
                : Integer.toString(fps);
        this.cachedFps = fps;
        this.cachedShowLabel = showLabel;
        this.cachedLanguage = language;
    }

    private static boolean isPositiveFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value) && value > 0.0F;
    }
}
