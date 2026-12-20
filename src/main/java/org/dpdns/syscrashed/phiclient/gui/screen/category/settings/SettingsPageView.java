package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;

/**
 * A drawable page hosted by the Settings category
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 */
public interface SettingsPageView {

    /**
     * Recomputes all geometry for the current Settings layout.
     *
     * @param layout the current Settings geometry.
     */
    void layout(SettingsLayout layout);

    /**
     * Draws the page for the current frame.
     *
     * @param nvg          the NanoVG context.
     * @param mouseX       the pointer x.
     * @param mouseY       the pointer y.
     * @param partialTicks the render interpolation factor.
     */
    void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks);

    /**
     * Handles a mouse click while this page is interactive.
     *
     * @param mouseX      the click x.
     * @param mouseY      the click y.
     * @param mouseButton the mouse button index.
     */
    void mouseClicked(int mouseX, int mouseY, int mouseButton);
}
