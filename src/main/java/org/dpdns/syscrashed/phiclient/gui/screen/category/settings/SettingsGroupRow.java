package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;

/**
 * One group row on the Settings home page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 */
public final class SettingsGroupRow extends PhiComponent {

    /** Receives a request to open the row's group. */
    public interface Listener {

        /**
         * @param group the group represented by the clicked row.
         */
        void onGroupRequested(SettingsGroup group);
    }

    private static final float PADDING = 14.0F;
    private static final float ICON_SIZE = 24.0F;
    private static final float ICON_GAP = 12.0F;
    private static final float TEXT_GAP = 4.0F;
    private static final float MARKER_SLOT = 22.0F;
    private static final float MARKER_SIZE = 16.0F;

    private final SettingsGroup group;
    private final float uiScale;
    private final float cornerRadius;
    private final PhiSheen sheen = new PhiSheen();

    private Listener listener;

    /**
     * @param group        the represented settings group.
     * @param uiScale      the design scale factor.
     * @param cornerRadius the scaled row corner radius.
     */
    public SettingsGroupRow(SettingsGroup group, float uiScale, float cornerRadius) {
        super(0.0F, 0.0F, 0.0F, 0.0F);
        if (group == null) {
            throw new IllegalArgumentException("Settings group must not be null.");
        }
        this.group = group;
        this.uiScale = uiScale;
        this.cornerRadius = cornerRadius;
    }

    /**
     * @param listener the group-request callback.
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** Clears hover feedback when the row is outside its viewport. */
    public void clearHover() {
        setHovered(false);
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        updateHover(mouseX, mouseY);
        this.sheen.update(isHovered());

        int background = PhiTheme.mix(PhiTheme.level3(), PhiTheme.level4(), getHoverProgress());
        nvg.drawSkewRect(this.x, this.y, this.width, this.height, this.cornerRadius, background);
        this.sheen.drawSkew(nvg, this.x, this.y, this.width, this.height, this.cornerRadius,
                getHoverProgress(), PhiTheme.sheen());

        float padding = PADDING * this.uiScale;
        float contentLeft = PhiSkew.contentLeft(this.x, this.height, padding);
        float contentRight = PhiSkew.contentRight(this.x, this.width, padding);
        float iconSize = ICON_SIZE * this.uiScale;
        float iconCenterX = contentLeft + iconSize * 0.5F;
        float centerY = this.y + this.height * 0.5F;

        int iconColor = PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.accent(),
                getHoverProgress());
        this.group.getIcon().draw(nvg, iconCenterX, centerY, iconSize, iconColor);

        float textX = contentLeft + iconSize + ICON_GAP * this.uiScale;
        float markerSize = MARKER_SIZE * this.uiScale;
        float markerCenterX = contentRight - MARKER_SLOT * this.uiScale * 0.5F;
        float textRight = contentRight - MARKER_SLOT * this.uiScale - ICON_GAP * this.uiScale;

        PhiIcons.NEXT.draw(nvg, markerCenterX, centerY, markerSize,
                PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.accent(), getHoverProgress()));

        float titleSize = 16.0F * this.uiScale;
        float descriptionSize = 11.5F * this.uiScale;
        float totalTextHeight = titleSize + TEXT_GAP * this.uiScale + descriptionSize;
        float titleY = this.y + (this.height - totalTextHeight) * 0.5F;
        float descriptionY = titleY + titleSize + TEXT_GAP * this.uiScale;

        FittedText.draw(nvg, PhiI18n.get(this.group.getTitleKey()), textX, titleY,
                Math.max(0.0F, textRight - textX), PhiTheme.textPrimary(), titleSize,
                Fonts.REGULAR);
        FittedText.draw(nvg, PhiI18n.get(this.group.getSummaryKey()), textX, descriptionY,
                Math.max(0.0F, textRight - textX), PhiTheme.textSecondary(), descriptionSize,
                Fonts.REGULAR);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || !isInside(mouseX, mouseY)) {
            return;
        }
        this.sheen.restart();
        if (this.listener != null) {
            this.listener.onGroupRequested(this.group);
        }
    }
}
