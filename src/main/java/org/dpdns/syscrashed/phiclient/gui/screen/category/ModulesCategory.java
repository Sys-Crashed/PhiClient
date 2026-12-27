package org.dpdns.syscrashed.phiclient.gui.screen.category;

import java.util.List;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleBrowserView;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleSettingsView;
import org.dpdns.syscrashed.phiclient.gui.util.PhiPageTransition;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.utils.animation.Direction;

/**
 * The modules page of the PhiHub (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category}).
 *
 * <p>The page hosts the Phigros-inspired module browser and its non-modal settings subpage. The
 * browser keeps the selected module centred in a dial while the settings page slides in from the
 * right inside the same content band. The 338 ms cubic ease-out transition moves both pages
 * across the full content width without an alpha crossfade, clipped to the slanted content band.
 * Drawing stays in the hub's existing NanoVG frame and blur pass.</p>
 */
public class ModulesCategory extends PhiCategory {

    private enum ModulesPage {
        BROWSER,
        SETTINGS
    }

    private final ModuleBrowserView browser;
    private final ModuleSettingsView settings;
    private final PhiPageTransition<ModulesPage> settingsTransition =
            new PhiPageTransition<ModulesPage>();

    private boolean settingsVisible;
    private String restoredBrowserModuleId;

    /**
     * Creates the modules page.
     */
    public ModulesCategory() {
        super("Modules", PhiIcons.MODULES);

        PhiClient client = PhiClient.getInstance();
        this.browser = new ModuleBrowserView(client.getModuleManager(),
                client.getGuiManager().getToast());
        this.settings = new ModuleSettingsView(client.getModuleManager(),
                client.getGuiManager().getToast());

        this.browser.setSettingsListener(new ModuleBrowserView.SettingsListener() {
            @Override
            public void onSettingsRequested(PhiModule module) {
                ModulesCategory.this.openSettings(module);
            }
        });
        this.settings.setBackListener(new ModuleSettingsView.BackListener() {
            @Override
            public void onBackRequested() {
                ModulesCategory.this.closeSettings();
            }
        });
    }

    @Override
    public void layout(PhiHubLayout layout) {
        List<PhiModule> modules = PhiClient.getInstance().getModuleManager().getModules();
        this.browser.layout(layout, modules);
        if (this.restoredBrowserModuleId != null) {
            this.browser.selectModule(this.restoredBrowserModuleId);
            this.restoredBrowserModuleId = null;
        }
        this.settings.layout(layout, modules);
    }

    /**
     * Restores the settings subpage for one module without playing the slide transition.
     *
     * @param moduleId the stable module identifier.
     * @return true when the module exists and its settings page was restored.
     */
    public boolean restoreSettings(String moduleId) {
        PhiModule module = PhiClient.getInstance().getModuleManager().getModule(moduleId);
        if (module == null) {
            return false;
        }

        this.browser.blurSearch();
        this.settings.open(module);
        this.settingsVisible = true;
        this.settingsTransition.stop();
        this.restoredBrowserModuleId = moduleId;
        return true;
    }

    /**
     * @return the module whose settings page is currently open, or {@code null} when the browser is
     *         showing.
     */
    public String getOpenSettingsModuleId() {
        return this.settingsVisible ? this.settings.getModuleId() : null;
    }

    @Override
    public void draw(NanoVGManager nvg, PhiHubLayout layout, int mouseX, int mouseY, float partialTicks) {
        updateSettingsTransition();

        if (!this.settingsTransition.isRunning()) {
            if (this.settingsVisible) {
                this.settings.draw(nvg, mouseX, mouseY, partialTicks);
            } else {
                this.browser.draw(nvg, mouseX, mouseY, partialTicks);
            }
            return;
        }

        drawSettingsTransition(nvg, layout, partialTicks);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (this.settingsTransition.isRunning()) {
            return;
        }
        if (mouseButton == 1 && isSettingsLayerActive()) {
            if (this.settingsVisible) {
                closeSettings();
            }
            return;
        }

        if (this.settingsVisible) {
            this.settings.mouseClicked(mouseX, mouseY, mouseButton);
        } else {
            this.browser.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        if (this.settingsVisible) {
            this.settings.mouseReleased(mouseX, mouseY, mouseButton);
        } else {
            super.mouseReleased(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        if (this.settingsTransition.isRunning()) {
            return;
        }
        if (this.settingsVisible && this.settings.keyTyped(typedChar, keyCode)) {
            return;
        }
        if (!this.settingsVisible) {
            this.browser.keyTyped(typedChar, keyCode);
        }
    }

    @Override
    public boolean handleBack() {
        if (this.settingsVisible && this.settings.cancelKeybindCapture()) {
            return true;
        }
        if (this.browser.handleBack()) {
            return true;
        }
        if (this.settingsVisible) {
            closeSettings();
            return true;
        }
        return this.settingsTransition.isRunning();
    }

    @Override
    public boolean claimsKeyPress(int keyCode) {
        return this.settingsVisible && this.settings.isCapturingKeybind();
    }

    @Override
    public void onPageHidden() {
        this.settings.finishInteractions();
    }

    @Override
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        if (this.settingsTransition.isRunning()) {
            return false;
        }
        if (this.settingsVisible) {
            return this.settings.onWheel(notches, mouseX, mouseY);
        }
        return this.browser.onWheel(notches, mouseX, mouseY);
    }

    private void openSettings(PhiModule module) {
        if (module == null || this.settingsVisible || this.settingsTransition.isRunning()) {
            return;
        }

        this.browser.blurSearch();
        this.settings.open(module);
        this.settingsVisible = true;
        this.settingsTransition.start(Direction.FORWARDS);
    }

    private void closeSettings() {
        if (!this.settingsVisible) {
            return;
        }

        this.settings.finishInteractions();
        this.settingsVisible = false;
        this.settingsTransition.start(Direction.BACKWARDS);
    }

    private void updateSettingsTransition() {
        this.settingsTransition.advance();
    }

    private boolean isSettingsLayerActive() {
        return this.settingsVisible || this.settingsTransition.isRunning();
    }

    private void drawSettingsTransition(NanoVGManager nvg, PhiHubLayout layout,
                                        float partialTicks) {
        ModulesPage outgoing = this.settingsVisible ? ModulesPage.BROWSER : ModulesPage.SETTINGS;
        ModulesPage incoming = this.settingsVisible ? ModulesPage.SETTINGS : ModulesPage.BROWSER;
        this.settingsTransition.draw(nvg, layout, outgoing, incoming,
                new PhiPageTransition.PageDrawer<ModulesPage>() {
                    @Override
                    public void draw(NanoVGManager target, ModulesPage page,
                                     float framePartialTicks) {
                        if (page == ModulesPage.SETTINGS) {
                            ModulesCategory.this.settings.draw(target, -1, -1, framePartialTicks);
                        } else {
                            ModulesCategory.this.browser.draw(target, -1, -1, framePartialTicks);
                        }
                    }
                }, partialTicks);
    }
}
