package org.dpdns.syscrashed.phiclient.gui.screen.category;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.category.hud.HudEditorController;
import org.dpdns.syscrashed.phiclient.gui.screen.category.hud.HudEditorRenderer;

/**
 * The HUD page of the PhiHub (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category}).
 *
 * <p>The page hosts the in-hub HUD editor: an aspect-correct viewport preview using the shared HUD
 * renderers, direct dragging, snapping, wheel scaling, reset and an empty state that links to the
 * Modules page. The editor draws inside the hub's existing frame and never opens a modal overlay or
 * an additional blur pass.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #layout(PhiHubLayout)} - updates the editor geometry.</li>
 *   <li>{@link #draw(NanoVGManager, PhiHubLayout, int, int, float)} - renders the editor.</li>
 * </ul>
 */
public class HudCategory extends PhiCategory {

    private final HudEditorController controller;
    private final HudEditorRenderer renderer = new HudEditorRenderer();

    /**
     * Creates the HUD page.
     */
    public HudCategory() {
        super("HUD", PhiIcons.HUD);

        PhiClient client = PhiClient.getInstance();
        this.controller = new HudEditorController(client.getModuleManager(),
                client.getGuiManager().getHudRendererRegistry(),
                client.getGuiManager().getToast());
        this.controller.setOpenModulesListener(new Runnable() {
            @Override
            public void run() {
                if (HudCategory.this.getPageSwitcher() != null) {
                    HudCategory.this.getPageSwitcher().openPage("Modules");
                }
            }
        });
    }

    @Override
    public void layout(PhiHubLayout layout) {
        clearComponents();
        this.controller.updateLayout(layout);
    }

    @Override
    public void draw(NanoVGManager nvg, PhiHubLayout layout, int mouseX, int mouseY,
            float partialTicks) {
        this.controller.beforeFrame(nvg, mouseX, mouseY);
        this.renderer.draw(nvg, this.controller, mouseX, mouseY, partialTicks);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        this.controller.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        this.controller.mouseReleased(mouseX, mouseY, mouseButton);
    }

    @Override
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        return this.controller.onWheel(notches, mouseX, mouseY);
    }

    @Override
    public boolean handleBack() {
        return this.controller.cancelActiveGesture();
    }

    @Override
    public void onPageHidden() {
        this.controller.onPageHidden();
    }

    @Override
    public boolean capturesPointer() {
        return this.controller.capturesPointer();
    }
}
