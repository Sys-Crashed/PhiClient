package org.dpdns.syscrashed.phiclient.gui.screen.category;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.AppearanceSettingsView;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.LanguageSettingsView;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.SettingsGroup;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.SettingsHomeView;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.SettingsLayout;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.SettingsPageView;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.SettingsSubpageView;
import org.dpdns.syscrashed.phiclient.gui.util.PhiPageTransition;
import org.dpdns.syscrashed.phiclient.utils.animation.Direction;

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

    private final SettingsLayout geometry = new SettingsLayout();
    private final SettingsHomeView homeView = new SettingsHomeView();
    private final AppearanceSettingsView appearanceView;
    private final LanguageSettingsView languageView;
    private final PhiPageTransition<SettingsPageView> transition =
            new PhiPageTransition<SettingsPageView>();

    private SettingsGroup currentGroup;
    private SettingsPageView transitionOutgoing;
    private SettingsPageView transitionIncoming;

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
        if (!this.transition.isRunning()) {
            currentView().draw(nvg, mouseX, mouseY, partialTicks);
            return;
        }
        drawTransition(nvg, layout, partialTicks);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (this.transition.isRunning()) {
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
        if (this.transition.isRunning()) {
            return true;
        }
        if (this.currentGroup != null) {
            closeGroup();
            return true;
        }
        return false;
    }

    private void openGroup(SettingsGroup group) {
        if (group == null || this.currentGroup == group || this.transition.isRunning()) {
            return;
        }

        beginTransition(group, subpageFor(group), Direction.FORWARDS);
    }

    private void closeGroup() {
        if (this.currentGroup == null || this.transition.isRunning()) {
            return;
        }

        beginTransition(null, this.homeView, Direction.BACKWARDS);
    }

    /**
     * Captures the currently visible page as the outgoing snapshot before changing the active
     * group, then starts the shared two-page transition.
     *
     * @param nextGroup the group visible when the transition settles, or {@code null} for home.
     * @param incoming  the page that becomes current after the transition.
     * @param direction the transition direction.
     */
    private void beginTransition(SettingsGroup nextGroup, SettingsPageView incoming,
            Direction direction) {
        this.transitionOutgoing = currentView();
        this.currentGroup = nextGroup;
        this.transitionIncoming = incoming;
        this.transition.start(direction);
    }

    private void updateTransition() {
        this.transition.advance();
        if (!this.transition.isRunning()) {
            this.transitionOutgoing = null;
            this.transitionIncoming = null;
        }
    }

    private SettingsPageView currentView() {
        return this.currentGroup == null ? this.homeView : subpageFor(this.currentGroup);
    }

    private SettingsPageView subpageFor(SettingsGroup group) {
        return group == SettingsGroup.APPEARANCE ? this.appearanceView : this.languageView;
    }

    private void drawTransition(NanoVGManager nvg, PhiHubLayout layout, float partialTicks) {
        if (this.transitionOutgoing == null || this.transitionIncoming == null) {
            return;
        }
        this.transition.draw(nvg, layout, this.transitionOutgoing, this.transitionIncoming,
                new PhiPageTransition.PageDrawer<SettingsPageView>() {
                    @Override
                    public void draw(NanoVGManager target, SettingsPageView page,
                                     float framePartialTicks) {
                        page.draw(target, -1, -1, framePartialTicks);
                    }
                }, partialTicks);
    }
}
