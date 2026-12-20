package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import org.dpdns.syscrashed.phiclient.gui.component.PhiIconButton;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcon;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;

/**
 * Draws the shared panel, header and hit-testing helpers used by every Settings page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 */
public final class SettingsPageRenderer {

    private static final float TITLE_SIZE = 17.0F;
    private static final float DESCRIPTION_SIZE = 11.5F;
    private static final float TITLE_GAP = 3.0F;

    private SettingsPageRenderer() {
    }

    /**
     * Draws the shared content panel behind a Settings page.
     *
     * @param nvg      the NanoVG context.
     * @param geometry the current Settings geometry.
     */
    public static void drawPanel(NanoVGManager nvg, SettingsLayout geometry) {
        if (geometry == null || geometry.panelWidth() <= 0.0F
                || geometry.panelHeight() <= 0.0F) {
            return;
        }
        nvg.drawSkewRect(geometry.panelX(), geometry.panelY(), geometry.panelWidth(),
                geometry.panelHeight(), geometry.panelRadius(), PhiTheme.level2());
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
        float scale = geometry.uiScale();
        float titleSize = TITLE_SIZE * scale;
        float descriptionSize = DESCRIPTION_SIZE * scale;
        float totalHeight = titleSize + TITLE_GAP * scale + descriptionSize;
        float titleY = geometry.headerY() + (geometry.headerHeight() - totalHeight) * 0.5F;
        float descriptionY = titleY + titleSize + TITLE_GAP * scale;

        if (subpage && backButton != null) {
            backButton.draw(nvg, mouseX, mouseY, partialTicks);
        }

        if (icon != null) {
            float iconCenterX = subpage
                    ? geometry.headerIconCenterXSubpage() : geometry.headerIconCenterXHome();
            icon.draw(nvg, iconCenterX, geometry.headerIconCenterY(),
                    geometry.headerIconSize(), PhiTheme.accent());
        }

        float textX = subpage ? geometry.headerTextXSubpage() : geometry.headerTextXHome();
        float textWidth = subpage
                ? geometry.headerTextWidthSubpage() : geometry.headerTextWidthHome();
        FittedText.draw(nvg, PhiI18n.get(titleKey), textX, titleY, textWidth,
                PhiTheme.textPrimary(), titleSize, Fonts.REGULAR);
        FittedText.draw(nvg, PhiI18n.get(descriptionKey), textX, descriptionY, textWidth,
                PhiTheme.textSecondary(), descriptionSize, Fonts.REGULAR);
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
