package org.dpdns.syscrashed.phiclient.gui.screen.category;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.AppearanceSettingsView;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.LanguageSettingsView;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.SettingsGroup;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.SettingsHomeView;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.SettingsLayout;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.SettingsPageView;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.SettingsSubpageView;
import org.dpdns.syscrashed.phiclient.utils.animation.Direction;
import org.dpdns.syscrashed.phiclient.utils.animation.EaseOutCubic;

/**
 * The Settings page of the PhiHub
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category}).
 *
 * <p>The page presents a group home (Appearance and Language) and non-modal subpages. Opening a
 * group slides the home out and the target subpage in across the full slanted content band; the
 * reverse transition runs when the back button, right click or Escape returns to the home page.
 * Input is locked while either page is moving, and the transition adds no Hub frame or blur.</p>
 */
public class SettingsCategory extends PhiCategory {

    /** Duration of the horizontal home/subpage transition in milliseconds. */
    private static final int TRANSITION_MS = 338;

    private final SettingsLayout geometry = new SettingsLayout();
    private final SettingsHomeView homeView = new SettingsHomeView();
    private final AppearanceSettingsView appearanceView;
    private final LanguageSettingsView languageView;
    private final EaseOutCubic transition = new EaseOutCubic(TRANSITION_MS, 1.0D);

    private SettingsGroup currentGroup;
    private boolean transitionRunning;
    private SettingsPageView transitionTarget;

    /**
     * Creates the settings page and its routed subpages.
     */
    public SettingsCategory() {
        super("Setting", PhiIcons.SETTINGS);

        PhiClient client = PhiClient.getInstance();
        this.appearanceView = new AppearanceSettingsView(client.getUserSettings(),
                client.getGuiManager().getToast());
        this.languageView = new LanguageSettingsView(client.getUserSettings());

        this.homeView.setGroupListener(new SettingsHomeView.GroupListener() {
            @Override
            public void onGroupRequested(SettingsGroup group) {
                SettingsCategory.this.openGroup(group);
            }
        });

        SettingsSubpageView.BackListener backListener = new SettingsSubpageView.BackListener() {
            @Override
            public void onBackRequested() {
                SettingsCategory.this.closeGroup();
            }
        };
        this.appearanceView.setBackListener(backListener);
        this.languageView.setBackListener(backListener);
    }

    @Override
    public void layout(PhiHubLayout layout) {
        this.geometry.update(layout);
        this.homeView.layout(this.geometry);
        this.appearanceView.layout(this.geometry);
        this.languageView.layout(this.geometry);
    }

    @Override
    public void draw(NanoVGManager nvg, PhiHubLayout layout, int mouseX, int mouseY,
                     float partialTicks) {
        updateTransition();
        if (!this.transitionRunning) {
            currentView().draw(nvg, mouseX, mouseY, partialTicks);
            return;
        }
        drawTransition(nvg, layout, partialTicks);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (this.transitionRunning) {
            return;
        }
        if (mouseButton == 1 && this.currentGroup != null) {
            closeGroup();
            return;
        }
        currentView().mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public boolean handleBack() {
        if (this.transitionRunning) {
            return true;
        }
        if (this.currentGroup != null) {
            closeGroup();
            return true;
        }
        return false;
    }

    private void openGroup(SettingsGroup group) {
        if (group == null || this.currentGroup == group || this.transitionRunning) {
            return;
        }

        this.transitionTarget = subpageFor(group);
        this.currentGroup = group;
        this.transition.setDirection(Direction.FORWARDS);
        this.transition.reset();
        this.transitionRunning = true;
    }

    private void closeGroup() {
        if (this.currentGroup == null || this.transitionRunning) {
            return;
        }

        this.transitionTarget = subpageFor(this.currentGroup);
        this.currentGroup = null;
        this.transition.setDirection(Direction.BACKWARDS);
        this.transition.reset();
        this.transitionRunning = true;
    }

    private void updateTransition() {
        if (this.transitionRunning
                && this.transition.isDone(this.transition.getDirection())) {
            this.transitionRunning = false;
            this.transitionTarget = null;
        }
    }

    private SettingsPageView currentView() {
        return this.currentGroup == null ? this.homeView : subpageFor(this.currentGroup);
    }

    private SettingsPageView subpageFor(SettingsGroup group) {
        return group == SettingsGroup.APPEARANCE ? this.appearanceView : this.languageView;
    }

    private void drawTransition(NanoVGManager nvg, PhiHubLayout layout, float partialTicks) {
        if (this.transitionTarget == null) {
            return;
        }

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

        float progress = this.transition.getValueFloat();

        nvg.save();
        NvgScope.skewTo(nvg, contentLeft, contentTop);
        nvg.intersectScissor(0.0F, 0.0F, contentWidth, contentHeight);
        NvgScope.unskewFrom(nvg, contentLeft, contentTop);

        boolean forwards = this.transition.getDirection() == Direction.FORWARDS;
        float outgoingAlpha = forwards ? 1.0F - progress : progress;
        drawTransitionPage(nvg, this.homeView, -contentWidth * progress,
                forwards ? outgoingAlpha : 1.0F, partialTicks);
        drawTransitionPage(nvg, this.transitionTarget,
                contentWidth * (1.0F - progress), forwards ? 1.0F : outgoingAlpha,
                partialTicks);
        nvg.restore();
    }

    private static void drawTransitionPage(NanoVGManager nvg, SettingsPageView page,
                                           float offsetX, float alpha, float partialTicks) {
        nvg.save();
        nvg.translate(offsetX, 0.0F);
        nvg.setGlobalAlpha(alpha);
        page.draw(nvg, -1, -1, partialTicks);
        nvg.resetGlobalAlpha();
        nvg.restore();
    }
}
