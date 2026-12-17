package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;

/**
 * The module browser view
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The view owns the left dial and the right preview shape. The preview always shows the selected
 * module's artwork in the centre of a 16:9 parallelogram. The switch and settings page are added by
 * later C6/C7 blocks, so this view currently owns only spatial browsing and selection.</p>
 */
public final class ModuleBrowserView {

    private final ModuleBrowserLayout geometry = new ModuleBrowserLayout();
    private final ModuleBrowserList list = new ModuleBrowserList();

    /**
     * Recomputes both columns for the current hub layout.
     *
     * @param layout       the current hub geometry.
     * @param modules      the registered modules in stable order.
     */
    public void layout(PhiHubLayout layout, List<PhiModule> modules) {
        this.geometry.update(layout);
        this.list.configure(modules, this.geometry.listX(), this.geometry.listY(),
                this.geometry.listWidth(), this.geometry.listHeight(), this.geometry.rowHeight(),
                this.geometry.rowGap(), this.geometry.rowInset(), this.geometry.rowRadius(),
                this.geometry.uiScale());
    }

    /**
     * Draws the preview and the dial.
     *
     * @param nvg          the NanoVG context.
     * @param mouseX       the pointer x.
     * @param mouseY       the pointer y.
     * @param partialTicks the render interpolation value.
     */
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        drawPreview(nvg, this.list.getSelectedModule());
        this.list.draw(nvg, mouseX, mouseY, partialTicks);
    }

    /**
     * @param mouseX      the click x.
     * @param mouseY      the click y.
     * @param mouseButton the mouse button.
     */
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        this.list.mouseClicked(mouseX, mouseY, mouseButton);
    }

    /**
     * @param notches the wheel notches.
     * @param mouseX  the pointer x.
     * @param mouseY  the pointer y.
     * @return true when the dial consumed the wheel.
     */
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        return this.list.onWheel(notches, mouseX, mouseY);
    }

    private void drawPreview(NanoVGManager nvg, PhiModule selected) {
        float x = this.geometry.previewX();
        float y = this.geometry.previewY();
        float width = this.geometry.previewWidth();
        float height = this.geometry.previewHeight();
        if (width <= 0.0F || height <= 0.0F) {
            return;
        }

        nvg.drawSkewRectGradientDiagonal(x, y, width, height, this.geometry.previewRadius(),
                PhiTheme.level3(), PhiTheme.level4());

        if (selected == null) {
            return;
        }

        float centerX = x + width * 0.5F + PhiSkew.offset(height) * 0.5F;
        float centerY = y + height * 0.5F;
        float iconSize = Math.min(width, height) * 0.42F;
        PhiIcons icon = ModuleBrowserIcons.iconFor(selected);
        icon.draw(nvg, centerX, centerY, iconSize, PhiTheme.accent());
    }
}
