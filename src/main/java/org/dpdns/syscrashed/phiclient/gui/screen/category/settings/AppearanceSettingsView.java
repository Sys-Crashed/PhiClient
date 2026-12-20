package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiToast;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.settings.PhiUserSettings;

/**
 * The Appearance Settings subpage
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 */
public final class AppearanceSettingsView extends SettingsSubpageView {

    private static final float THEME_BLOCK_HEIGHT = 128.0F;

    private final PhiUserSettings settings;
    private final PhiToast toast;
    private final ThemeSettingsBlock themeBlock;
    private SettingsToggleRow hudRoundedRow;

    /**
     * Creates the Appearance subpage.
     *
     * @param settings the semantic settings facade.
     * @param toast    the shared toast used for save failures.
     */
    public AppearanceSettingsView(PhiUserSettings settings, PhiToast toast) {
        super(SettingsGroup.APPEARANCE);
        if (settings == null) {
            throw new IllegalArgumentException("User settings must not be null.");
        }
        this.settings = settings;
        this.toast = toast;
        this.themeBlock = new ThemeSettingsBlock(settings, toast);
    }

    @Override
    protected void layoutContent(SettingsLayout layout) {
        float scale = layout.uiScale();
        float themeHeight = THEME_BLOCK_HEIGHT * scale;
        float themeX = layout.contentLeftAt(layout.listY()) - PhiSkew.offset(themeHeight);
        this.themeBlock.configure(themeX, layout.listY(), layout.rowWidth(), themeHeight,
                scale, PhiMetrics.CORNER_RADIUS * scale);

        float rowY = layout.listY() + themeHeight + layout.rowGap();
        this.hudRoundedRow = new SettingsToggleRow("settings.hud_rounded.title",
                "settings.hud_rounded.desc", scale, layout.rowRadius(),
                new SettingsToggleRow.StateProvider() {
                    @Override
                    public boolean get() {
                        return AppearanceSettingsView.this.settings.hudRoundedCorners();
                    }
                },
                new SettingsToggleRow.Listener() {
                    @Override
                    public boolean onToggleRequested(boolean requested) {
                        boolean applied = AppearanceSettingsView.this.settings
                                .setHudRoundedCorners(requested);
                        boolean inEffect = AppearanceSettingsView.this.settings
                                .hudRoundedCorners() == requested;
                        if (!applied || !inEffect) {
                            AppearanceSettingsView.this.showSaveFailure();
                            return false;
                        }
                        return true;
                    }
                });
        this.hudRoundedRow.setX(layout.rowXAt(rowY));
        this.hudRoundedRow.setY(rowY);
        this.hudRoundedRow.setWidth(layout.rowWidth());
        this.hudRoundedRow.setHeight(layout.rowHeight());
    }

    @Override
    protected void drawContent(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        SettingsLayout geometry = geometry();
        if (geometry.listHeight() <= 0.0F) {
            return;
        }

        NvgScope.pushSkewed(nvg, geometry.listX(), geometry.listY());
        nvg.intersectScissor(0.0F, 0.0F, geometry.listWidth(), geometry.listHeight());
        NvgScope.popSkewed(nvg, geometry.listX(), geometry.listY());

        this.themeBlock.draw(nvg, mouseX, mouseY, partialTicks);
        if (this.hudRoundedRow != null) {
            this.hudRoundedRow.draw(nvg, mouseX, mouseY, partialTicks);
        }

        NvgScope.pop(nvg);
    }

    @Override
    protected void onContentClicked(int mouseX, int mouseY, int mouseButton) {
        if (!SettingsPageRenderer.insideList(geometry(), mouseX, mouseY)) {
            return;
        }
        this.themeBlock.mouseClicked(mouseX, mouseY, mouseButton);
        if (this.hudRoundedRow != null) {
            this.hudRoundedRow.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    private void showSaveFailure() {
        if (this.toast != null) {
            this.toast.show(PhiI18n.get("category.settings.title"),
                    PhiI18n.get("settings.save_failed"));
        }
    }
}
