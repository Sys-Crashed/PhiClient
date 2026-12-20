package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import org.dpdns.syscrashed.phiclient.gui.component.PhiIconButton;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;

/**
 * Shared chrome for a Settings subpage
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 *
 * <p>The base class owns the panel, group header and back button. Concrete subpages only lay out
 * and draw their content rows inside the shared list viewport.</p>
 */
public abstract class SettingsSubpageView implements SettingsPageView {

    /** Receives a request to return to the Settings home page. */
    public interface BackListener {

        /** Called when the back button or a right click requests navigation back. */
        void onBackRequested();
    }

    private final SettingsGroup group;
    private SettingsLayout geometry = new SettingsLayout();
    private PhiIconButton backButton;
    private BackListener backListener;

    /**
     * @param group the group represented by this subpage.
     */
    protected SettingsSubpageView(SettingsGroup group) {
        if (group == null) {
            throw new IllegalArgumentException("Settings group must not be null.");
        }
        this.group = group;
    }

    /**
     * @param listener the callback invoked when the user leaves this subpage.
     */
    public void setBackListener(BackListener listener) {
        this.backListener = listener;
    }

    /**
     * @return the group represented by this subpage.
     */
    public SettingsGroup getGroup() {
        return this.group;
    }

    /**
     * @return the current Settings geometry.
     */
    protected final SettingsLayout geometry() {
        return this.geometry;
    }

    @Override
    public final void layout(SettingsLayout layout) {
        this.geometry = layout;
        rebuildBackButton();
        layoutContent(layout);
    }

    @Override
    public final void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.geometry.panelWidth() <= 0.0F || this.geometry.panelHeight() <= 0.0F) {
            return;
        }

        SettingsPageRenderer.drawPanel(nvg, this.geometry);
        SettingsPageRenderer.drawHeader(nvg, this.geometry, this.group.getIcon(),
                this.group.getTitleKey(), this.group.getSummaryKey(), true, this.backButton,
                mouseX, mouseY, partialTicks);
        drawContent(nvg, mouseX, mouseY, partialTicks);
    }

    @Override
    public final void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton == 1) {
            requestBack();
            return;
        }
        if (mouseButton != 0) {
            return;
        }
        if (insideBackButton(mouseX, mouseY)) {
            if (this.backButton != null) {
                this.backButton.mouseClicked(mouseX, mouseY, mouseButton);
            }
            return;
        }
        onContentClicked(mouseX, mouseY, mouseButton);
    }

    /**
     * Computes content-specific geometry.
     *
     * @param layout the current Settings geometry.
     */
    protected abstract void layoutContent(SettingsLayout layout);

    /**
     * Draws content-specific rows after the shared page chrome.
     *
     * @param nvg          the NanoVG context.
     * @param mouseX       the pointer x.
     * @param mouseY       the pointer y.
     * @param partialTicks the render interpolation factor.
     */
    protected abstract void drawContent(NanoVGManager nvg, int mouseX, int mouseY,
                                        float partialTicks);

    /**
     * Handles a primary click that was not consumed by the back button.
     *
     * @param mouseX      the click x.
     * @param mouseY      the click y.
     * @param mouseButton the mouse button index.
     */
    protected abstract void onContentClicked(int mouseX, int mouseY, int mouseButton);

    private void rebuildBackButton() {
        if (this.geometry.backButtonSize() <= 0.0F) {
            this.backButton = null;
            return;
        }
        this.backButton = new PhiIconButton(this.geometry.backButtonX(),
                this.geometry.backButtonY(), this.geometry.backButtonSize(),
                this.geometry.backButtonSize(), this.geometry.uiScale(), PhiIcons.BACK);
        this.backButton.setAction(new PhiIconButton.Action() {
            @Override
            public void onClicked() {
                SettingsSubpageView.this.requestBack();
            }
        });
    }

    private void requestBack() {
        if (this.backListener != null) {
            this.backListener.onBackRequested();
        }
    }

    private boolean insideBackButton(float mouseX, float mouseY) {
        return this.geometry.backButtonSize() > 0.0F
                && mouseX >= this.geometry.backButtonX()
                && mouseX <= this.geometry.backButtonX() + this.geometry.backButtonSize()
                && mouseY >= this.geometry.backButtonY()
                && mouseY <= this.geometry.backButtonY() + this.geometry.backButtonSize();
    }
}
