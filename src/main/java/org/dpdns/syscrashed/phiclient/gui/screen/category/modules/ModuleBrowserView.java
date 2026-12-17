package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.lwjgl.nanovg.NanoVG;

/**
 * The module browser view
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The view owns the left dial and the right preview shape. The preview shows the selected
 * module's artwork in the centre of a 16:9 parallelogram; changing the selection slides the old
 * artwork out and brings the next one in along the scroll direction, matching the vertical cover
 * carousel of Phigros. The switch and settings page are added by later C6/C7 blocks.</p>
 */
public final class ModuleBrowserView {

    /** Duration of the vertical cover-art transition. */
    private static final long ICON_TRANSITION_MS = 300L;

    private final ModuleBrowserLayout geometry = new ModuleBrowserLayout();
    private final ModuleBrowserList list = new ModuleBrowserList();

    private List<PhiModule> modules = Collections.emptyList();

    /** Fractional index of the vertical icon carousel. */
    private float carouselPosition;
    private float carouselFrom;
    private float carouselTo;
    private int carouselTargetIndex = -1;
    private long carouselStart;
    private boolean carouselInitialised;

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
        this.modules = modules != null
                ? new ArrayList<PhiModule>(modules) : Collections.<PhiModule>emptyList();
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
        updateSelectionTransition();
        drawPreview(nvg);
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

    private void drawPreview(NanoVGManager nvg) {
        float x = this.geometry.previewX();
        float y = this.geometry.previewY();
        float width = this.geometry.previewWidth();
        float height = this.geometry.previewHeight();
        if (width <= 0.0F || height <= 0.0F) {
            return;
        }

        nvg.drawSkewRectGradientDiagonal(x, y, width, height, this.geometry.previewRadius(),
                PhiTheme.level4(), PhiTheme.level2());

        if (this.modules.isEmpty()) {
            return;
        }

        float centerX = x + width * 0.5F + PhiSkew.offset(height) * 0.5F;
        float centerY = y + height * 0.5F;
        float minimum = Math.min(width, height);
        float haloRadius = minimum * 0.33F;
        nvg.drawCircle(centerX, centerY, haloRadius,
                PhiTheme.withAlpha(PhiTheme.accent(), 0.055F));
        nvg.beginPath();
        nvg.arc(centerX, centerY, haloRadius, 0.0F, (float) (Math.PI * 2.0D), NanoVG.NVG_CW);
        nvg.strokePath(PhiTheme.withAlpha(PhiTheme.accent(), 0.13F),
                Math.max(1.0F, 1.2F * this.geometry.uiScale()));

        float iconSize = minimum * 0.44F;
        float travel = height * 0.30F;

        // Draw distant artwork first so the icon nearest the centre always stays on top. At most two
        // icons are visible at once, which makes the vertical Phigros-style hand-off continuous even
        // when the user spins the wheel faster than one transition.
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < this.modules.size(); i++) {
                float distance = Math.abs(this.carouselPosition - i);
                if (distance >= 1.0F || (pass == 0) == (distance < 0.5F)) {
                    continue;
                }
                float offsetY = (this.carouselPosition - i) * travel;
                float scale = 1.0F - 0.07F * distance;
                float alpha = 1.0F - distance;
                drawIcon(nvg, this.modules.get(i), centerX, centerY, iconSize,
                        offsetY, scale, alpha);
            }
        }
    }

    private void drawIcon(NanoVGManager nvg, PhiModule module, float centerX, float centerY,
                          float size, float offsetY, float scale, float alpha) {
        if (module == null || alpha <= 0.002F) {
            return;
        }

        PhiIcons icon = ModuleBrowserIcons.iconFor(module);
        nvg.save();
        nvg.translate(centerX, centerY + offsetY);
        nvg.scale(scale, scale);
        icon.draw(nvg, 0.0F, 0.0F, size, PhiTheme.withAlpha(PhiTheme.accent(), alpha));
        nvg.restore();
    }

    private void updateSelectionTransition() {
        PhiModule selected = this.list.getSelectedModule();
        int selectedIndex = indexOf(selected != null ? selected.getId() : null);
        if (selectedIndex < 0) {
            return;
        }

        long now = System.currentTimeMillis();
        advanceCarousel(now);

        if (!this.carouselInitialised) {
            this.carouselPosition = selectedIndex;
            this.carouselFrom = selectedIndex;
            this.carouselTo = selectedIndex;
            this.carouselTargetIndex = selectedIndex;
            this.carouselStart = 0L;
            this.carouselInitialised = true;
            return;
        }

        if (selectedIndex != this.carouselTargetIndex) {
            this.carouselFrom = this.carouselPosition;
            this.carouselTo = selectedIndex;
            this.carouselTargetIndex = selectedIndex;
            this.carouselStart = now;
        }
    }

    private void advanceCarousel(long now) {
        if (this.carouselStart == 0L) {
            return;
        }

        float progress = Math.min(1.0F,
                (now - this.carouselStart) / (float) ICON_TRANSITION_MS);
        float eased = 1.0F - (float) Math.pow(1.0D - progress, 3.0D);
        this.carouselPosition = this.carouselFrom
                + (this.carouselTo - this.carouselFrom) * eased;
        if (progress >= 1.0F) {
            this.carouselPosition = this.carouselTo;
            this.carouselStart = 0L;
        }
    }

    private int indexOf(String moduleId) {
        if (moduleId == null) {
            return -1;
        }
        for (int i = 0; i < this.modules.size(); i++) {
            if (moduleId.equals(this.modules.get(i).getId())) {
                return i;
            }
        }
        return -1;
    }
}
