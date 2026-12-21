package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import org.dpdns.syscrashed.phiclient.gui.component.PhiIconButton;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcon;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;

/**
 * Draws the shared header and hit-testing helpers used by every Settings page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 */
public final class SettingsPageRenderer {

    private SettingsPageRenderer() {
    }

    /**
     * Draws the header icon, title and description, plus the optional back button.
     *
     * @param nvg           the NanoVG context.
     * @param geometry      the current Settings geometry.
     * @param icon          the page or group icon.
     * @param titleKey      the localized title key.
     * @param descriptionKey the localized description key.
     * @param subpage       whether the page is a subpage with a back button.
     * @param backButton    the optional back button.
     * @param mouseX        the pointer x.
     * @param mouseY        the pointer y.
     * @param partialTicks  the render interpolation factor.
     */
    public static void drawHeader(NanoVGManager nvg, SettingsLayout geometry, PhiIcon icon,
                                  String titleKey, String descriptionKey, boolean subpage,
                                  PhiIconButton backButton, int mouseX, int mouseY,
                                  float partialTicks) {
        geometry.header().draw(nvg, icon, PhiTheme.accent(), titleKey, descriptionKey,
                subpage, backButton, mouseX, mouseY, partialTicks);
    }

    /**
     * Tests whether a point lies inside the shared nested list viewport.
     *
     * @param geometry the current Settings geometry.
     * @param pointX   the point x.
     * @param pointY   the point y.
     * @return true when the point is inside the slanted viewport.
     */
    public static boolean insideList(SettingsLayout geometry, float pointX, float pointY) {
        return geometry != null && PhiSkew.contains(pointX, pointY,
                geometry.listX() - PhiSkew.offset(geometry.listHeight()),
                geometry.listY(), geometry.listWidth(), geometry.listHeight());
    }
}
