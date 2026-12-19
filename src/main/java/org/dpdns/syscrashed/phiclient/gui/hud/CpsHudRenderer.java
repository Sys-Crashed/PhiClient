package org.dpdns.syscrashed.phiclient.gui.hud;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.i18n.PhiLanguage;
import org.dpdns.syscrashed.phiclient.management.module.impl.CpsModule;

/**
 * CPS HUD renderer (package {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>The rendered string is rebuilt only when either click count, the right-click visibility
 * setting or the active language changes.</p>
 */
public final class CpsHudRenderer implements PhiHudRenderer {

    private final CpsModule module;
    private final float baseScale;

    private String cachedText;
    private int cachedLeft = -1;
    private int cachedRight = -1;
    private boolean cachedShowRight;
    private PhiLanguage cachedLanguage;

    /**
     * @param module the CPS module supplying live counts and the right-click setting.
     * @param baseScale the baseline visual multiplier applied at user scale {@code 1.0}.
     */
    public CpsHudRenderer(CpsModule module, float baseScale) {
        if (module == null) {
            throw new IllegalArgumentException("CPS module must not be null.");
        }
        if (!isPositiveFinite(baseScale)) {
            throw new IllegalArgumentException("CPS base scale must be positive and finite.");
        }
        this.module = module;
        this.baseScale = baseScale;
    }

    @Override
    public String getHudId() {
        return CpsModule.ID;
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
        int left = this.module.getLeftClicks();
        boolean showRight = this.module.isShowRightClick();
        int right = showRight ? this.module.getRightClicks() : 0;
        PhiLanguage language = PhiI18n.current();
        if (this.cachedText != null
                && left == this.cachedLeft
                && right == this.cachedRight
                && showRight == this.cachedShowRight
                && language == this.cachedLanguage) {
            return;
        }

        this.cachedText = showRight
                ? PhiI18n.tr("hud.cps.both", Integer.valueOf(left), Integer.valueOf(right))
                : PhiI18n.tr("hud.cps.left", Integer.valueOf(left));
        this.cachedLeft = left;
        this.cachedRight = right;
        this.cachedShowRight = showRight;
        this.cachedLanguage = language;
    }

    private static boolean isPositiveFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value) && value > 0.0F;
    }
}
