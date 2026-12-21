package org.dpdns.syscrashed.phiclient.gui.screen.category;

import java.util.List;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleBrowserView;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleSettingsView;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.utils.animation.Direction;
import org.dpdns.syscrashed.phiclient.utils.animation.EaseOutCubic;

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

    /** Duration of the horizontal browser/settings transition in milliseconds. */
    private static final int SETTINGS_TRANSITION_MS = 338;

    private final ModuleBrowserView browser;
    private final ModuleSettingsView settings;
    private final EaseOutCubic settingsTransition =
            new EaseOutCubic(SETTINGS_TRANSITION_MS, 1.0D);

    private boolean settingsVisible;
    private boolean settingsTransitionRunning;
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
        this.settingsTransitionRunning = false;
        this.settingsTransition.setDirection(Direction.FORWARDS);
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

        if (!this.settingsTransitionRunning) {
            if (this.settingsVisible) {
                this.settings.draw(nvg, mouseX, mouseY, partialTicks);
            } else {
                this.browser.draw(nvg, mouseX, mouseY, partialTicks);
            }
            return;
        }

        drawSettingsTransition(nvg, layout, mouseX, mouseY, partialTicks);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (this.settingsTransitionRunning) {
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
    public void keyTyped(char typedChar, int keyCode) {
        if (this.settingsTransitionRunning) {
            return;
        }
        if (!this.settingsVisible) {
            this.browser.keyTyped(typedChar, keyCode);
        }
    }

    @Override
    public boolean handleBack() {
        if (this.browser.handleBack()) {
            return true;
        }
        if (this.settingsVisible) {
            closeSettings();
            return true;
        }
        return this.settingsTransitionRunning;
    }

    @Override
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        if (this.settingsTransitionRunning) {
            return false;
        }
        if (this.settingsVisible) {
            return this.settings.onWheel(notches, mouseX, mouseY);
        }
        return this.browser.onWheel(notches, mouseX, mouseY);
    }

    private void openSettings(PhiModule module) {
        if (module == null || this.settingsVisible || this.settingsTransitionRunning) {
            return;
        }

        this.browser.blurSearch();
        this.settings.open(module);
        this.settingsVisible = true;
        this.settingsTransition.setDirection(Direction.FORWARDS);
        this.settingsTransition.reset();
        this.settingsTransitionRunning = true;
    }

    private void closeSettings() {
        if (!this.settingsVisible) {
            return;
        }

        this.settingsVisible = false;
        this.settingsTransition.setDirection(Direction.BACKWARDS);
        this.settingsTransition.reset();
        this.settingsTransitionRunning = true;
    }

    private void updateSettingsTransition() {
        if (this.settingsTransitionRunning
                && this.settingsTransition.isDone(this.settingsTransition.getDirection())) {
            this.settingsTransitionRunning = false;
        }
    }

    private boolean isSettingsLayerActive() {
        return this.settingsVisible || this.settingsTransitionRunning;
    }

    private void drawSettingsTransition(NanoVGManager nvg, PhiHubLayout layout, int mouseX,
                                        int mouseY, float partialTicks) {
        float padding = layout.getPadding();
        float contentTop = layout.getHubY() + padding;
        float contentBottom = layout.getHubY() + layout.getHubHeight() - padding;
        float contentHeight = Math.max(0.0F, contentBottom - contentTop);
        float contentLeft = layout.getBandInnerEdgeXAt(contentTop) + padding;
        float contentRight = layout.getRightEdgeXAt(contentTop) - padding;
        float contentWidth = Math.max(0.0F, contentRight - contentLeft);
        if (contentHeight <= 0.0F || contentWidth <= 0.0F) {
            return;
        }

        float progress = this.settingsTransition.getValueFloat();

        // The pages are moving, so their static hit geometry no longer matches the pointer.
        // Suppress hover feedback until the slide has completed. Intersect with the hub scissor
        // so the slanted content band remains clipped to both the window and the moving page's
        // own viewport clips.
        nvg.save();
        NvgScope.skewTo(nvg, contentLeft, contentTop);
        nvg.intersectScissor(0.0F, 0.0F, contentWidth, contentHeight);
        NvgScope.unskewFrom(nvg, contentLeft, contentTop);

        boolean forwards = this.settingsTransition.getDirection() == Direction.FORWARDS;
        float outgoingAlpha = forwards ? 1.0F - progress : progress;
        drawTransitionPage(nvg, false, -contentWidth * progress,
                forwards ? outgoingAlpha : 1.0F, partialTicks);
        drawTransitionPage(nvg, true, contentWidth * (1.0F - progress),
                forwards ? 1.0F : outgoingAlpha, partialTicks);
        nvg.restore();
    }

    private void drawTransitionPage(NanoVGManager nvg, boolean settingsPage, float offsetX,
                                    float alpha, float partialTicks) {
        nvg.save();
        nvg.translate(offsetX, 0.0F);
        nvg.setGlobalAlpha(alpha);
        if (settingsPage) {
            this.settings.draw(nvg, -1, -1, partialTicks);
        } else {
            this.browser.draw(nvg, -1, -1, partialTicks);
        }
        nvg.resetGlobalAlpha();
        nvg.restore();
    }
}
