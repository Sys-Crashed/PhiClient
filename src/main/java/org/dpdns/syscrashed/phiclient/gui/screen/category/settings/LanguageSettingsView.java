package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.i18n.PhiLanguage;
import org.dpdns.syscrashed.phiclient.management.settings.PhiUserSettings;

/**
 * The Language Settings subpage
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 */
public final class LanguageSettingsView extends SettingsSubpageView {

    private final PhiUserSettings settings;
    private final List<LanguageSettingsRow> rows = new ArrayList<LanguageSettingsRow>();

    /**
     * Creates the Language subpage.
     *
     * @param settings the semantic settings facade.
     */
    public LanguageSettingsView(PhiUserSettings settings) {
        super(SettingsGroup.LANGUAGE);
        if (settings == null) {
            throw new IllegalArgumentException("User settings must not be null.");
        }
        this.settings = settings;
    }

    @Override
    protected void layoutContent(SettingsLayout layout) {
        this.rows.clear();
        for (PhiLanguage language : PhiI18n.available()) {
            LanguageSettingsRow row = new LanguageSettingsRow(language, layout.uiScale(),
                    layout.rowRadius());
            row.setListener(new LanguageSettingsRow.Listener() {
                @Override
                public void onLanguageRequested(PhiLanguage requested) {
                    LanguageSettingsView.this.settings.setLanguage(requested);
                }
            });
            this.rows.add(row);
        }
    }

    @Override
    protected void drawContent(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        SettingsLayout geometry = geometry();
        if (this.rows.isEmpty() || geometry.listHeight() <= 0.0F) {
            return;
        }

        NvgScope.pushSkewed(nvg, geometry.listX(), geometry.listY());
        nvg.intersectScissor(0.0F, 0.0F, geometry.listWidth(), geometry.listHeight());
        NvgScope.popSkewed(nvg, geometry.listX(), geometry.listY());

        float stride = geometry.rowHeight() + geometry.rowGap();
        for (int index = 0; index < this.rows.size(); index++) {
            float rowY = geometry.listY() + index * stride;
            LanguageSettingsRow row = this.rows.get(index);
            if (rowY + geometry.rowHeight() > geometry.listY() + geometry.listHeight()) {
                row.clearHover();
                continue;
            }
            positionRow(row, geometry, rowY);
            row.draw(nvg, mouseX, mouseY, partialTicks);
        }

        NvgScope.pop(nvg);
    }

    @Override
    protected void onContentClicked(int mouseX, int mouseY, int mouseButton) {
        SettingsLayout geometry = geometry();
        if (mouseButton != 0
                || !SettingsPageRenderer.insideList(geometry, mouseX, mouseY)) {
            return;
        }

        float stride = geometry.rowHeight() + geometry.rowGap();
        for (int index = 0; index < this.rows.size(); index++) {
            float rowY = geometry.listY() + index * stride;
            LanguageSettingsRow row = this.rows.get(index);
            if (rowY + geometry.rowHeight() > geometry.listY() + geometry.listHeight()) {
                continue;
            }
            positionRow(row, geometry, rowY);
            row.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    private static void positionRow(LanguageSettingsRow row, SettingsLayout geometry, float rowY) {
        row.setX(geometry.rowXAt(rowY));
        row.setY(rowY);
        row.setWidth(geometry.rowWidth());
        row.setHeight(geometry.rowHeight());
    }
}
