package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.screen.category.PhiCategoryHeader;

/**
 * Shared geometry of the Settings home and subpages
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 *
 * <p>The Settings content occupies the same slanted content band as the other PhiHub pages. Its
 * header, rows and nested viewport share one slope, so scrolling and horizontal page transitions
 * stay inside the band at every window size and GUI scale.</p>
 */
public final class SettingsLayout {

    private static final float PANEL_PADDING = PhiCategoryHeader.PANEL_PADDING;
    private static final float LIST_GAP = 10.0F;
    private static final float ROW_HEIGHT = 58.0F;
    private static final float ROW_GAP = 10.0F;

    private final PhiCategoryHeader header = new PhiCategoryHeader();

    private float uiScale = 1.0F;

    private float panelX;
    private float panelY;
    private float panelWidth;
    private float panelHeight;
    private float panelTopLeft;
    private float contentPadding;
    private float usableWidth;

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

        this.header.update(layout);
        this.listY = this.header.y() + this.header.height() + LIST_GAP * scale;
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

    /** @return the shared category header geometry. */
    public PhiCategoryHeader header() {
        return this.header;
    }

    /** @return the top y of the header content. */
    public float headerY() {
        return this.header.y();
    }

    /** @return the height of the header content. */
    public float headerHeight() {
        return this.header.height();
    }

    /** @return the left x of the back button. */
    public float backButtonX() {
        return this.header.backButtonX();
    }

    /** @return the top y of the back button. */
    public float backButtonY() {
        return this.header.backButtonY();
    }

    /** @return the edge length of the square back button. */
    public float backButtonSize() {
        return this.header.backButtonSize();
    }

    /** @return the x of the header icon centre when no back button is shown. */
    public float headerIconCenterXHome() {
        return this.header.iconCenterXHome();
    }

    /** @return the x of the header icon centre on a subpage. */
    public float headerIconCenterXSubpage() {
        return this.header.iconCenterXSubpage();
    }

    /** @return the y of the header icon centre. */
    public float headerIconCenterY() {
        return this.header.iconCenterY();
    }

    /** @return the edge length of the header icon. */
    public float headerIconSize() {
        return this.header.iconSize();
    }

    /** @return the left x of the home page header text. */
    public float headerTextXHome() {
        return this.header.textXHome();
    }

    /** @return the left x of the subpage header text. */
    public float headerTextXSubpage() {
        return this.header.textXSubpage();
    }

    /** @return the available width of the home page header text. */
    public float headerTextWidthHome() {
        return this.header.textWidthHome();
    }

    /** @return the available width of the subpage header text. */
    public float headerTextWidthSubpage() {
        return this.header.textWidthSubpage();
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
