package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;

/**
 * Shared geometry of the Settings home and subpages
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 *
 * <p>The Settings panel occupies the same slanted content band as the other PhiHub pages. Its
 * header, rows and nested viewport share one slope, so scrolling and horizontal page transitions
 * stay inside the band at every window size and GUI scale.</p>
 */
public final class SettingsLayout {

    private static final float PANEL_PADDING = 18.0F;
    private static final float HEADER_HEIGHT = 58.0F;
    private static final float HEADER_PADDING = 12.0F;
    private static final float BACK_BUTTON_SIZE = 34.0F;
    private static final float HEADER_ICON_SIZE = 28.0F;
    private static final float BACK_ICON_GAP = 16.0F;
    private static final float ICON_TEXT_GAP = 10.0F;
    private static final float LIST_GAP = 10.0F;
    private static final float ROW_HEIGHT = 58.0F;
    private static final float ROW_GAP = 10.0F;

    private float uiScale = 1.0F;

    private float panelX;
    private float panelY;
    private float panelWidth;
    private float panelHeight;
    private float panelTopLeft;
    private float contentPadding;
    private float usableWidth;

    private float headerX;
    private float headerY;
    private float headerWidth;
    private float headerHeight;
    private float headerContentLeft;
    private float headerContentRight;

    private float backButtonX;
    private float backButtonY;
    private float backButtonSize;

    private float headerIconCenterXHome;
    private float headerIconCenterXSubpage;
    private float headerIconCenterY;
    private float headerIconSize;
    private float headerTextXHome;
    private float headerTextXSubpage;
    private float headerTextWidthHome;
    private float headerTextWidthSubpage;

    private float listX;
    private float listY;
    private float listWidth;
    private float listHeight;
    private float rowWidth;
    private float rowHeight;
    private float rowGap;

    /**
     * Recomputes the Settings geometry for the current hub layout.
     *
     * @param layout the current hub geometry.
     */
    public void update(PhiHubLayout layout) {
        this.uiScale = layout.getUiScale();
        float scale = this.uiScale;
        float hubPadding = layout.getPadding();

        float panelTop = layout.getHubY() + hubPadding;
        float panelBottom = layout.getHubY() + layout.getHubHeight() - hubPadding;
        this.panelTopLeft = layout.getBandInnerEdgeXAt(panelTop) + hubPadding;
        this.panelWidth = Math.max(0.0F,
                layout.getRightEdgeXAt(panelTop) - hubPadding - this.panelTopLeft);
        this.panelHeight = Math.max(0.0F, panelBottom - panelTop);
        this.panelY = panelTop;
        this.panelX = this.panelTopLeft - PhiSkew.offset(this.panelHeight);

        this.contentPadding = PANEL_PADDING * scale;
        this.usableWidth = Math.max(0.0F, this.panelWidth - this.contentPadding * 2.0F);

        this.headerY = this.panelY + this.contentPadding;
        this.headerHeight = HEADER_HEIGHT * scale;
        float headerAnchorX = leftBoundaryAt(this.headerY) + this.contentPadding;
        this.headerWidth = this.usableWidth;
        this.headerX = headerAnchorX - PhiSkew.offset(this.headerHeight);

        float headerPadding = HEADER_PADDING * scale;
        this.headerContentLeft = PhiSkew.contentLeft(this.headerX, this.headerHeight, headerPadding);
        this.headerContentRight = PhiSkew.contentRight(this.headerX, this.headerWidth, headerPadding);

        this.backButtonSize = BACK_BUTTON_SIZE * scale;
        this.backButtonX = this.headerContentLeft;
        this.backButtonY = this.headerY + (this.headerHeight - this.backButtonSize) * 0.5F;

        this.headerIconSize = HEADER_ICON_SIZE * scale;
        this.headerIconCenterY = this.headerY + this.headerHeight * 0.5F;

        this.headerIconCenterXHome = this.headerContentLeft + this.headerIconSize * 0.5F;
        this.headerTextXHome = this.headerIconCenterXHome + this.headerIconSize * 0.5F
                + ICON_TEXT_GAP * scale;
        this.headerTextWidthHome = Math.max(0.0F, this.headerContentRight - this.headerTextXHome);

        this.headerIconCenterXSubpage = this.backButtonX + this.backButtonSize
                + BACK_ICON_GAP * scale + this.headerIconSize * 0.5F;
        this.headerTextXSubpage = this.headerIconCenterXSubpage + this.headerIconSize * 0.5F
                + ICON_TEXT_GAP * scale;
        this.headerTextWidthSubpage = Math.max(0.0F,
                this.headerContentRight - this.headerTextXSubpage);

        this.listY = this.headerY + this.headerHeight + LIST_GAP * scale;
        this.listHeight = Math.max(0.0F, panelBottom - this.contentPadding - this.listY);
        this.listX = leftBoundaryAt(this.listY) + this.contentPadding;
        this.listWidth = this.usableWidth;
        this.rowWidth = this.usableWidth;
        this.rowHeight = ROW_HEIGHT * scale;
        this.rowGap = ROW_GAP * scale;
    }

    /** @return the design scale factor. */
    public float uiScale() {
        return this.uiScale;
    }

    /** @return the left x of the panel bounding box at its bottom edge. */
    public float panelX() {
        return this.panelX;
    }

    /** @return the top y of the panel. */
    public float panelY() {
        return this.panelY;
    }

    /** @return the bounding width of the panel. */
    public float panelWidth() {
        return this.panelWidth;
    }

    /** @return the height of the panel. */
    public float panelHeight() {
        return this.panelHeight;
    }

    /** @return the corner radius of the panel. */
    public float panelRadius() {
        return PhiMetrics.CORNER_RADIUS * this.uiScale;
    }

    /** @return the top y of the header content. */
    public float headerY() {
        return this.headerY;
    }

    /** @return the height of the header content. */
    public float headerHeight() {
        return this.headerHeight;
    }

    /** @return the left x of the back button. */
    public float backButtonX() {
        return this.backButtonX;
    }

    /** @return the top y of the back button. */
    public float backButtonY() {
        return this.backButtonY;
    }

    /** @return the edge length of the square back button. */
    public float backButtonSize() {
        return this.backButtonSize;
    }

    /** @return the x of the header icon centre when no back button is shown. */
    public float headerIconCenterXHome() {
        return this.headerIconCenterXHome;
    }

    /** @return the x of the header icon centre on a subpage. */
    public float headerIconCenterXSubpage() {
        return this.headerIconCenterXSubpage;
    }

    /** @return the y of the header icon centre. */
    public float headerIconCenterY() {
        return this.headerIconCenterY;
    }

    /** @return the edge length of the header icon. */
    public float headerIconSize() {
        return this.headerIconSize;
    }

    /** @return the left x of the home page header text. */
    public float headerTextXHome() {
        return this.headerTextXHome;
    }

    /** @return the left x of the subpage header text. */
    public float headerTextXSubpage() {
        return this.headerTextXSubpage;
    }

    /** @return the available width of the home page header text. */
    public float headerTextWidthHome() {
        return this.headerTextWidthHome;
    }

    /** @return the available width of the subpage header text. */
    public float headerTextWidthSubpage() {
        return this.headerTextWidthSubpage;
    }

    /** @return the top-left anchor x of the nested list viewport. */
    public float listX() {
        return this.listX;
    }

    /** @return the top y of the nested list viewport. */
    public float listY() {
        return this.listY;
    }

    /** @return the width of the nested list viewport. */
    public float listWidth() {
        return this.listWidth;
    }

    /** @return the height of the nested list viewport. */
    public float listHeight() {
        return this.listHeight;
    }

    /** @return the width of one standard Settings row. */
    public float rowWidth() {
        return this.rowWidth;
    }

    /** @return the height of one standard Settings row. */
    public float rowHeight() {
        return this.rowHeight;
    }

    /** @return the vertical gap between standard Settings rows. */
    public float rowGap() {
        return this.rowGap;
    }

    /** @return the corner radius of a standard Settings row. */
    public float rowRadius() {
        return PhiMetrics.NAV_ITEM_RADIUS * this.uiScale;
    }

    /**
     * @param rowY the row's top y.
     * @return the left x of the row's bounding box.
     */
    public float rowXAt(float rowY) {
        return leftBoundaryAt(rowY) + this.contentPadding - PhiSkew.offset(this.rowHeight);
    }

    /**
     * @param y the absolute vertical position.
     * @return the left edge of the usable page content at that height.
     */
    public float contentLeftAt(float y) {
        return leftBoundaryAt(y) + this.contentPadding;
    }

    /**
     * @param y the absolute vertical position.
     * @return the right edge of the usable page content at that height.
     */
    public float contentRightAt(float y) {
        return leftBoundaryAt(y) + this.panelWidth - this.contentPadding;
    }

    private float leftBoundaryAt(float y) {
        return this.panelTopLeft - PhiSkew.SLOPE * (y - this.panelY);
    }
}
