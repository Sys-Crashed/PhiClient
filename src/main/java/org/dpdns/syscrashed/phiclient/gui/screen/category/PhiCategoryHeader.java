package org.dpdns.syscrashed.phiclient.gui.screen.category;

import org.dpdns.syscrashed.phiclient.gui.component.PhiIconButton;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcon;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;

/**
 * Shared geometry and rendering for PhiHub category headers
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category}).
 *
 * <p>Every primary category uses the same icon, title, description and optional back button
 * arrangement. Keeping the measurements and typography in one component prevents the Music,
 * Modules, Settings and Profile pages from drifting apart.</p>
 */
public final class PhiCategoryHeader {

    private static final float STANDARD_TOP_OFFSET = 18.0F;
    private static final float STANDARD_HEIGHT = 58.0F;
    private static final float COMPACT_TOP_OFFSET = 0.0F;
    private static final float COMPACT_HEIGHT = 34.0F;
    private static final float SEARCH_WIDTH = 200.0F;
    private static final float SEARCH_HEIGHT = 30.0F;
    private static final float SEARCH_CONTROL_GAP = 10.0F;
    private static final float BACK_BUTTON_SIZE = 34.0F;
    private static final float ICON_SIZE = 28.0F;
    private static final float BACK_ICON_GAP = 16.0F;
    private static final float ICON_TEXT_GAP = 10.0F;
    private static final float TITLE_SIZE = 17.0F;
    private static final float DESCRIPTION_SIZE = 11.5F;
    private static final float TITLE_GAP = 3.0F;

    private float uiScale = 1.0F;
    private float y;
    private float height;
    private float contentLeft;
    private float contentRight;
    private float backButtonX;
    private float backButtonY;
    private float backButtonSize;
    private float iconCenterXHome;
    private float iconCenterXSubpage;
    private float iconCenterY;
    private float iconSize;
    private float textXHome;
    private float textXSubpage;
    private float textWidthHome;
    private float textWidthSubpage;
    private float searchX;
    private float searchY;
    private float searchWidth;
    private float searchHeight;
    private float searchTextWidth;

    /**
     * Recomputes the shared header geometry for the current Hub layout.
     *
     * @param layout current Hub geometry.
     */
    public void update(PhiHubLayout layout) {
        update(layout, STANDARD_TOP_OFFSET, STANDARD_HEIGHT);
    }

    /**
     * Recomputes a compact header that replaces an existing top control row without pushing the
     * page body down.
     *
     * @param layout current Hub geometry.
     */
    public void updateCompact(PhiHubLayout layout) {
        update(layout, COMPACT_TOP_OFFSET, COMPACT_HEIGHT);
    }

    private void update(PhiHubLayout layout, float topOffset, float headerHeight) {
        this.uiScale = layout.getUiScale();
        float scale = this.uiScale;
        float hubPadding = layout.getPadding();
        float contentTop = layout.getHubY() + hubPadding;

        this.y = contentTop + topOffset * scale;
        this.height = headerHeight * scale;
        this.contentLeft = layout.getBandInnerEdgeXAt(this.y) + hubPadding;
        this.contentRight = layout.getRightEdgeXAt(this.y + this.height) - hubPadding;

        this.backButtonSize = BACK_BUTTON_SIZE * scale;
        this.backButtonX = this.contentLeft;
        this.backButtonY = this.y + (this.height - this.backButtonSize) * 0.5F;

        this.iconSize = ICON_SIZE * scale;
        this.iconCenterY = this.y + this.height * 0.5F;
        this.iconCenterXHome = this.contentLeft + this.iconSize * 0.5F;
        this.textXHome = this.iconCenterXHome + this.iconSize * 0.5F
                + ICON_TEXT_GAP * scale;
        this.textWidthHome = Math.max(0.0F, this.contentRight - this.textXHome);

        this.iconCenterXSubpage = this.backButtonX + this.backButtonSize
                + BACK_ICON_GAP * scale + this.iconSize * 0.5F;
        this.textXSubpage = this.iconCenterXSubpage + this.iconSize * 0.5F
                + ICON_TEXT_GAP * scale;
        this.textWidthSubpage = Math.max(0.0F, this.contentRight - this.textXSubpage);

        float contentWidth = Math.max(0.0F, this.contentRight - this.contentLeft);
        this.searchHeight = SEARCH_HEIGHT * scale;
        this.searchY = this.y + (this.height - this.searchHeight) * 0.5F;
        this.searchWidth = Math.min(SEARCH_WIDTH * scale, contentWidth * 0.42F);
        float searchRight = layout.getRightEdgeXAt(this.searchY + this.searchHeight) - hubPadding;
        this.searchX = searchRight - this.searchWidth;
        this.searchTextWidth = Math.max(0.0F,
                this.searchX - SEARCH_CONTROL_GAP * scale - this.textXHome);
    }

    /**
     * Draws the standard header using the full available text column.
     *
     * @param nvg           NanoVG context.
     * @param icon          header icon.
     * @param iconColor     icon color.
     * @param titleKey      localized title key.
     * @param descriptionKey localized description key.
     * @param subpage       whether the header has a back button.
     * @param backButton    configured back button.
     * @param mouseX        pointer x.
     * @param mouseY        pointer y.
     * @param partialTicks  render interpolation factor.
     */
    public void draw(NanoVGManager nvg, PhiIcon icon, int iconColor, String titleKey,
                     String descriptionKey, boolean subpage, PhiIconButton backButton,
                     int mouseX, int mouseY, float partialTicks) {
        draw(nvg, icon, iconColor, titleKey, descriptionKey, subpage, backButton,
                subpage ? this.textWidthSubpage : this.textWidthHome,
                mouseX, mouseY, partialTicks);
    }

    /**
     * Draws the standard header with a narrower text column, for pages that place a control beside it.
     *
     * @param nvg           NanoVG context.
     * @param icon          header icon.
     * @param iconColor     icon color.
     * @param titleKey      localized title key.
     * @param descriptionKey localized description key.
     * @param subpage       whether the header has a back button.
     * @param backButton    configured back button.
     * @param maxTextWidth  maximum width of the title and description column.
     * @param mouseX        pointer x.
     * @param mouseY        pointer y.
     * @param partialTicks  render interpolation factor.
     */
    public void draw(NanoVGManager nvg, PhiIcon icon, int iconColor, String titleKey,
                     String descriptionKey, boolean subpage, PhiIconButton backButton,
                     float maxTextWidth, int mouseX, int mouseY, float partialTicks) {
        if (subpage && backButton != null) {
            backButton.draw(nvg, mouseX, mouseY, partialTicks);
        }

        if (icon != null) {
            float iconCenterX = subpage ? this.iconCenterXSubpage : this.iconCenterXHome;
            icon.draw(nvg, iconCenterX, this.iconCenterY, this.iconSize, iconColor);
        }

        float titleSize = TITLE_SIZE * this.uiScale;
        float descriptionSize = DESCRIPTION_SIZE * this.uiScale;
        float titleGap = TITLE_GAP * this.uiScale;
        float totalHeight = titleSize + titleGap + descriptionSize;
        float titleY = this.y + (this.height - totalHeight) * 0.5F;
        float descriptionY = titleY + titleSize + titleGap;
        float baseWidth = subpage ? this.textWidthSubpage : this.textWidthHome;
        float textWidth = Math.max(0.0F, Math.min(baseWidth, maxTextWidth));
        float textX = subpage ? this.textXSubpage : this.textXHome;

        FittedText.draw(nvg, PhiI18n.get(titleKey), textX, titleY, textWidth,
                PhiTheme.textPrimary(), titleSize, Fonts.REGULAR);
        FittedText.draw(nvg, PhiI18n.get(descriptionKey), textX, descriptionY, textWidth,
                PhiTheme.textSecondary(), descriptionSize, Fonts.REGULAR);
    }

    /** @return design scale factor. */
    public float uiScale() {
        return this.uiScale;
    }

    /** @return top y of the header. */
    public float y() {
        return this.y;
    }

    /** @return height of the header. */
    public float height() {
        return this.height;
    }

    /** @return left x of the header content. */
    public float contentLeft() {
        return this.contentLeft;
    }

    /** @return right x of the header content. */
    public float contentRight() {
        return this.contentRight;
    }

    /** @return left x of the back button. */
    public float backButtonX() {
        return this.backButtonX;
    }

    /** @return top y of the back button. */
    public float backButtonY() {
        return this.backButtonY;
    }

    /** @return edge length of the back button. */
    public float backButtonSize() {
        return this.backButtonSize;
    }

    /** @return home header icon center x. */
    public float iconCenterXHome() {
        return this.iconCenterXHome;
    }

    /** @return subpage header icon center x. */
    public float iconCenterXSubpage() {
        return this.iconCenterXSubpage;
    }

    /** @return header icon center y. */
    public float iconCenterY() {
        return this.iconCenterY;
    }

    /** @return edge length of the header icon. */
    public float iconSize() {
        return this.iconSize;
    }

    /** @return home header text x. */
    public float textXHome() {
        return this.textXHome;
    }

    /** @return subpage header text x. */
    public float textXSubpage() {
        return this.textXSubpage;
    }

    /** @return home header text width. */
    public float textWidthHome() {
        return this.textWidthHome;
    }

    /** @return subpage header text width. */
    public float textWidthSubpage() {
        return this.textWidthSubpage;
    }

    /** @return left x of the shared search field. */
    public float searchX() {
        return this.searchX;
    }

    /** @return top y of the shared search field. */
    public float searchY() {
        return this.searchY;
    }

    /** @return width of the shared search field. */
    public float searchWidth() {
        return this.searchWidth;
    }

    /** @return height of the shared search field. */
    public float searchHeight() {
        return this.searchHeight;
    }

    /** @return width left for the home title and description beside the search field. */
    public float searchTextWidth() {
        return this.searchTextWidth;
    }
}
