package org.dpdns.syscrashed.phiclient.gui.hud;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleBrowserIcons;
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

    private String cachedText;
    private int cachedLeft = -1;
    private int cachedRight = -1;
    private boolean cachedShowRight;
    private PhiLanguage cachedLanguage;

    /**
     * @param module the CPS module supplying live counts and the right-click setting.
     */
    public CpsHudRenderer(CpsModule module) {
        if (module == null) {
            throw new IllegalArgumentException("CPS module must not be null.");
        }
        this.module = module;
    }

    @Override
    public String getHudId() {
        return CpsModule.ID;
    }

    @Override
    public Size measure(NanoVGManager nvg, boolean preview) {
        this.refreshText();
        return new Size(PhiHudStyle.panelWidth(nvg, this.cachedText, this.module.isShowIcon()),
                PhiHudStyle.PANEL_HEIGHT);
    }

    @Override
    public void draw(NanoVGManager nvg, float x, float y, float width, float height,
            float scale, PhiHudRenderContext context) {
        this.refreshText();
        PhiIcons icon = this.module.isShowIcon() ? ModuleBrowserIcons.iconFor(this.module) : null;
        PhiHudStyle.drawTextPanel(nvg, x, y, width, height, scale, context,
                this.cachedText, icon);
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
}
