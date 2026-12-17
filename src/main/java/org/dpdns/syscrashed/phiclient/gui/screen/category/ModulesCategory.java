package org.dpdns.syscrashed.phiclient.gui.screen.category;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleBrowserView;

/**
 * The modules page of the PhiHub (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category}).
 *
 * <p>The page hosts the Phigros-inspired module browser: a dial list on the left keeps the selected
 * module centred while a 16:9 preview shape on the right shows its artwork. The page coordinates the
 * view with the shared module registry and forwards the input that {@code GuiPhiHub} dispatches.</p>
 */
public class ModulesCategory extends PhiCategory {

    private final ModuleBrowserView browser;

    /**
     * Creates the modules page.
     */
    public ModulesCategory() {
        super("Modules", PhiIcons.MODULES);

        PhiClient client = PhiClient.getInstance();
        this.browser = new ModuleBrowserView(client.getModuleManager(),
                client.getGuiManager().getToast());
    }

    @Override
    public void layout(PhiHubLayout layout) {
        this.browser.layout(layout,
                PhiClient.getInstance().getModuleManager().getModules());
    }

    @Override
    public void draw(NanoVGManager nvg, PhiHubLayout layout, int mouseX, int mouseY, float partialTicks) {
        this.browser.draw(nvg, mouseX, mouseY, partialTicks);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        this.browser.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        this.browser.keyTyped(typedChar, keyCode);
    }

    @Override
    public boolean handleBack() {
        return this.browser.handleBack();
    }

    @Override
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        return this.browser.onWheel(notches, mouseX, mouseY);
    }
}
