package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;

/**
 * The Settings home page with grouped entries
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 */
public final class SettingsHomeView implements SettingsPageView {

    /** Receives a request to open one Settings group. */
    public interface GroupListener {

        /**
         * @param group the requested group.
         */
        void onGroupRequested(SettingsGroup group);
    }

    private final List<SettingsGroupRow> rows = new ArrayList<SettingsGroupRow>();
    private SettingsLayout geometry = new SettingsLayout();
    private GroupListener listener;

    /**
     * @param listener the group-request callback.
     */
    public void setGroupListener(GroupListener listener) {
        this.listener = listener;
    }

    @Override
    public void layout(SettingsLayout layout) {
        this.geometry = layout;
        this.rows.clear();
        for (SettingsGroup group : SettingsGroup.values()) {
            SettingsGroupRow row = new SettingsGroupRow(group, layout.uiScale(),
                    layout.rowRadius());
            row.setListener(new SettingsGroupRow.Listener() {
                @Override
                public void onGroupRequested(SettingsGroup requested) {
                    if (SettingsHomeView.this.listener != null) {
                        SettingsHomeView.this.listener.onGroupRequested(requested);
                    }
                }
            });
            this.rows.add(row);
        }
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.geometry.panelWidth() <= 0.0F || this.geometry.panelHeight() <= 0.0F) {
            return;
        }

        SettingsPageRenderer.drawPanel(nvg, this.geometry);
        SettingsPageRenderer.drawHeader(nvg, this.geometry, PhiIcons.SETTINGS,
                "category.settings.title", "settings.home.summary", false, null,
                mouseX, mouseY, partialTicks);

        if (this.rows.isEmpty() || this.geometry.listHeight() <= 0.0F) {
            return;
        }

        NvgScope.pushSkewed(nvg, this.geometry.listX(), this.geometry.listY());
        nvg.intersectScissor(0.0F, 0.0F, this.geometry.listWidth(), this.geometry.listHeight());
        NvgScope.popSkewed(nvg, this.geometry.listX(), this.geometry.listY());

        float stride = this.geometry.rowHeight() + this.geometry.rowGap();
        for (int index = 0; index < this.rows.size(); index++) {
            float rowY = this.geometry.listY() + index * stride;
            SettingsGroupRow row = this.rows.get(index);
            if (rowY + this.geometry.rowHeight() > this.geometry.listY() + this.geometry.listHeight()) {
                row.clearHover();
                continue;
            }
            row.setX(this.geometry.rowXAt(rowY));
            row.setY(rowY);
            row.setWidth(this.geometry.rowWidth());
            row.setHeight(this.geometry.rowHeight());
            row.draw(nvg, mouseX, mouseY, partialTicks);
        }

        NvgScope.pop(nvg);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || !SettingsPageRenderer.insideList(this.geometry, mouseX, mouseY)) {
            return;
        }

        float stride = this.geometry.rowHeight() + this.geometry.rowGap();
        for (int index = 0; index < this.rows.size(); index++) {
            float rowY = this.geometry.listY() + index * stride;
            SettingsGroupRow row = this.rows.get(index);
            row.setX(this.geometry.rowXAt(rowY));
            row.setY(rowY);
            row.setWidth(this.geometry.rowWidth());
            row.setHeight(this.geometry.rowHeight());
            if (row.getY() + row.getHeight() > this.geometry.listY() + this.geometry.listHeight()) {
                continue;
            }
            row.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }
}
