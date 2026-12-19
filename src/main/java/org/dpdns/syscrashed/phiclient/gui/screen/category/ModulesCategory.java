package org.dpdns.syscrashed.phiclient.gui.screen.category;

import java.util.List;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleBrowserView;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleSettingsView;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.utils.animation.Direction;
import org.dpdns.syscrashed.phiclient.utils.animation.EaseOutCubic;

/**
 * The modules page of the PhiHub (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category}).
 *
 * <p>The page hosts the Phigros-inspired module browser and its non-modal settings subpage. The
 * browser keeps the selected module centred in a dial while the settings page slides in from the
 * right inside the same content band. The category owns the shared transition so drawing stays in
 * the hub's existing NanoVG frame and blur pass.</p>
 */
public class ModulesCategory extends PhiCategory {

    /** Duration of the horizontal browser/settings transition in milliseconds. */
    private static final int SETTINGS_TRANSITION_MS = 260;

    /** Extra inset from the hub edge during the slide to absorb anti-aliased edges. */
    private static final float TRANSITION_EDGE_GUARD = 2.0F;

    private final ModuleBrowserView browser;
    private final ModuleSettingsView settings;
    private final EaseOutCubic settingsTransition =
            new EaseOutCubic(SETTINGS_TRANSITION_MS, 1.0D);

    private boolean settingsVisible;
    private boolean settingsTransitionRunning;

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
        this.settings.layout(layout, modules);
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
        float contentTop = layout.getHubY() + layout.getPadding();
        float contentBottom = layout.getHubY() + layout.getHubHeight() - layout.getPadding();
        float contentHeight = Math.max(0.0F, contentBottom - contentTop);
        if (contentHeight <= 0.0F) {
            return;
        }

        float progress = this.settingsTransition.getValueFloat();
        float guard = TRANSITION_EDGE_GUARD * layout.getUiScale();
        float browserTravel = Math.max(0.0F,
                layout.getBandWidth() + layout.getPadding() - guard);
        float settingsTravel = Math.max(0.0F, layout.getPadding() - guard);

        // The pages are moving, so their static hit geometry no longer matches the pointer. Suppress
        // hover feedback until the slide has completed. The travel stays inside the hub body:
        // NanoVG scissors are axis-aligned, so a full-width slide would expose the outgoing page
        // outside the slanted content band.
        drawTransitionPage(nvg, false, -browserTravel * progress, 1.0F - progress,
                partialTicks);
        drawTransitionPage(nvg, true, settingsTravel * (1.0F - progress), progress,
                partialTicks);

        drawContentEdgeMasks(nvg, layout, contentTop, contentHeight);
    }

    private void drawTransitionPage(NanoVGManager nvg, boolean settingsPage, float offsetX,
                                    float alpha, float partialTicks) {
        if (alpha <= 0.001F) {
            return;
        }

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

    private static void drawContentEdgeMasks(NanoVGManager nvg, PhiHubLayout layout,
                                             float contentTop, float contentHeight) {
        float bandLeft = layout.getLeftEdgeXAt(contentTop);
        float bandInnerLeft = layout.getBandInnerEdgeXAt(contentTop);
        float rightGutterLeft = layout.getRightEdgeXAt(contentTop) - layout.getPadding();

        fillSlantedStrip(nvg, bandLeft, layout.getBandWidth(), contentTop, contentHeight,
                PhiTheme.level2());
        fillSlantedStrip(nvg, bandInnerLeft, layout.getPadding(), contentTop, contentHeight,
                PhiTheme.level1());
        fillSlantedStrip(nvg, rightGutterLeft, layout.getPadding(), contentTop, contentHeight,
                PhiTheme.level1());
    }

    private static void fillSlantedStrip(NanoVGManager nvg, float topLeftX, float width,
                                         float top, float height, int color) {
        if (width <= 0.0F || height <= 0.0F) {
            return;
        }

        float offset = PhiSkew.offset(height);
        nvg.beginPath();
        nvg.moveTo(topLeftX, top);
        nvg.lineTo(topLeftX + width, top);
        nvg.lineTo(topLeftX + width - offset, top + height);
        nvg.lineTo(topLeftX - offset, top + height);
        nvg.closePath();
        nvg.fillPath(color);
    }
}
