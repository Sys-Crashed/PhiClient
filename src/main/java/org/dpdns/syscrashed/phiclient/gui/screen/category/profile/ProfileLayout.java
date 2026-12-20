package org.dpdns.syscrashed.phiclient.gui.screen.category.profile;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;

/**
 * Shared geometry of the Profile category (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category.profile}).
 *
 * <p>The layout uses the same slanted content band as Settings but owns no page-wide surface:
 * headers, action rows and profile cards are placed directly on the Hub content area.</p>
 */
public final class ProfileLayout {

    private static final float PADDING = 18.0F;
    private static final float HEADER_HEIGHT = 54.0F;
    private static final float HEADER_PADDING = 12.0F;
    private static final float BACK_BUTTON_SIZE = 34.0F;
    private static final float HEADER_ICON_SIZE = 28.0F;
    private static final float BACK_ICON_GAP = 16.0F;
    private static final float ICON_TEXT_GAP = 10.0F;
    private static final float SECTION_GAP = 8.0F;
    private static final float ACTION_HEIGHT = 28.0F;
    private static final float ROW_HEIGHT = 64.0F;
    private static final float ROW_GAP = 8.0F;
    private static final float ISSUE_HEIGHT = 42.0F;
    private static final float DIFF_ROW_HEIGHT = 38.0F;
    private static final float DIFF_ROW_GAP = 5.0F;
    private static final float FORM_LABEL_HEIGHT = 17.0F;
    private static final float FORM_FIELD_HEIGHT = 34.0F;
    private static final float ROW_ACTION_HEIGHT = 24.0F;
    private static final float ROW_ACTION_GAP = 6.0F;
    private static final float ROW_CONTENT_PADDING = 14.0F;
    private static final float[] ROW_ACTION_WIDTHS = {58.0F, 66.0F, 60.0F, 58.0F};

    private float uiScale = 1.0F;
    private float panelY;
    private float panelWidth;
    private float panelHeight;
    private float panelTopLeft;
    private float contentPadding;
    private float usableWidth;
    private float panelBottom;

    private float headerY;
    private float headerHeight;
    private float headerX;
    private float headerWidth;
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

    private float actionY;
    private float actionHeight;
    private float listY;
    private float listX;
    private float listHeight;

    /**
     * Recomputes all geometry for the current Hub layout.
     *
     * @param layout current Hub geometry.
     */
    public void update(PhiHubLayout layout) {
        this.uiScale = layout.getUiScale();
        float scale = this.uiScale;
        float hubPadding = layout.getPadding();
        float panelTop = layout.getHubY() + hubPadding;
        this.panelBottom = layout.getHubY() + layout.getHubHeight() - hubPadding;
        this.panelTopLeft = layout.getBandInnerEdgeXAt(panelTop) + hubPadding;
        this.panelWidth = Math.max(0.0F,
                layout.getRightEdgeXAt(panelTop) - hubPadding - this.panelTopLeft);
        this.panelY = panelTop;
        this.panelHeight = Math.max(0.0F, this.panelBottom - panelTop);
        this.contentPadding = PADDING * scale;
        this.usableWidth = Math.max(0.0F, this.panelWidth - this.contentPadding * 2.0F);

        this.headerY = this.panelY + this.contentPadding;
        this.headerHeight = HEADER_HEIGHT * scale;
        float headerAnchorX = leftBoundaryAt(this.headerY) + this.contentPadding;
        this.headerWidth = this.usableWidth;
        this.headerX = headerAnchorX - PhiSkew.offset(this.headerHeight);

        float headerPadding = HEADER_PADDING * scale;
        this.headerContentLeft = PhiSkew.contentLeft(this.headerX, this.headerHeight,
                headerPadding);
        this.headerContentRight = PhiSkew.contentRight(this.headerX, this.headerWidth,
                headerPadding);

        this.backButtonSize = BACK_BUTTON_SIZE * scale;
        this.backButtonX = this.headerContentLeft;
        this.backButtonY = this.headerY + (this.headerHeight - this.backButtonSize) * 0.5F;
        this.headerIconSize = HEADER_ICON_SIZE * scale;
        this.headerIconCenterY = this.headerY + this.headerHeight * 0.5F;
        this.headerIconCenterXHome = this.headerContentLeft + this.headerIconSize * 0.5F;
        this.headerTextXHome = this.headerIconCenterXHome + this.headerIconSize * 0.5F
                + ICON_TEXT_GAP * scale;
        this.headerTextWidthHome = Math.max(0.0F,
                this.headerContentRight - this.headerTextXHome);
        this.headerIconCenterXSubpage = this.backButtonX + this.backButtonSize
                + BACK_ICON_GAP * scale + this.headerIconSize * 0.5F;
        this.headerTextXSubpage = this.headerIconCenterXSubpage
                + this.headerIconSize * 0.5F + ICON_TEXT_GAP * scale;
        this.headerTextWidthSubpage = Math.max(0.0F,
                this.headerContentRight - this.headerTextXSubpage);

        this.actionY = this.headerY + this.headerHeight + SECTION_GAP * scale;
        this.actionHeight = ACTION_HEIGHT * scale;
        this.listY = this.actionY + this.actionHeight + SECTION_GAP * scale;
        this.listX = leftBoundaryAt(this.listY) + this.contentPadding;
        this.listHeight = Math.max(0.0F,
                this.panelBottom - this.contentPadding - this.listY);
    }

    /** @return design scale factor. */
    public float uiScale() {
        return this.uiScale;
    }

    /** @return top y of the header content. */
    public float headerY() {
        return this.headerY;
    }

    /** @return header height. */
    public float headerHeight() {
        return this.headerHeight;
    }

    /** @return left x of the back button. */
    public float backButtonX() {
        return this.backButtonX;
    }

    /** @return top y of the back button. */
    public float backButtonY() {
        return this.backButtonY;
    }

    /** @return back button edge length. */
    public float backButtonSize() {
        return this.backButtonSize;
    }

    /** @return home header icon center x. */
    public float headerIconCenterXHome() {
        return this.headerIconCenterXHome;
    }

    /** @return subpage header icon center x. */
    public float headerIconCenterXSubpage() {
        return this.headerIconCenterXSubpage;
    }

    /** @return header icon center y. */
    public float headerIconCenterY() {
        return this.headerIconCenterY;
    }

    /** @return header icon size. */
    public float headerIconSize() {
        return this.headerIconSize;
    }

    /** @return home header text x. */
    public float headerTextXHome() {
        return this.headerTextXHome;
    }

    /** @return subpage header text x. */
    public float headerTextXSubpage() {
        return this.headerTextXSubpage;
    }

    /** @return home header text width. */
    public float headerTextWidthHome() {
        return this.headerTextWidthHome;
    }

    /** @return subpage header text width. */
    public float headerTextWidthSubpage() {
        return this.headerTextWidthSubpage;
    }

    /** @return top y of the list-page action row. */
    public float actionY() {
        return this.actionY;
    }

    /** @return top y of a subpage body below the header. */
    public float bodyTop() {
        return this.headerY + this.headerHeight + SECTION_GAP * this.uiScale;
    }

    /** @return height of the list-page action row. */
    public float actionHeight() {
        return this.actionHeight;
    }

    /** @return top y of the list/diff viewport. */
    public float listY() {
        return this.listY;
    }

    /** @return left x of the list viewport. */
    public float listX() {
        return this.listX;
    }

    /** @return list viewport height. */
    public float listHeight() {
        return this.listHeight;
    }

    /** @return content width used by rows and fields. */
    public float usableWidth() {
        return this.usableWidth;
    }

    /** @return content padding. */
    public float contentPadding() {
        return this.contentPadding;
    }

    /** @return bottom y of the content area. */
    public float contentBottom() {
        return this.panelBottom - this.contentPadding;
    }

    /**
     * @param y absolute vertical position.
     * @return left edge of the content column at that height.
     */
    public float contentLeftAt(float y) {
        return leftBoundaryAt(y) + this.contentPadding;
    }

    /**
     * @param y absolute vertical position.
     * @return right edge of the content column at that height.
     */
    public float contentRightAt(float y) {
        return leftBoundaryAt(y) + this.panelWidth - this.contentPadding;
    }

    /** @return profile row height. */
    public float rowHeight() {
        return ROW_HEIGHT * this.uiScale;
    }

    /** @return profile row gap. */
    public float rowGap() {
        return ROW_GAP * this.uiScale;
    }

    /** @return profile issue row height. */
    public float issueHeight() {
        return ISSUE_HEIGHT * this.uiScale;
    }

    /** @return diff row height. */
    public float diffRowHeight() {
        return DIFF_ROW_HEIGHT * this.uiScale;
    }

    /** @return gap between diff rows. */
    public float diffRowGap() {
        return DIFF_ROW_GAP * this.uiScale;
    }

    /** @return row corner radius. */
    public float rowRadius() {
        return PhiMetrics.NAV_ITEM_RADIUS * this.uiScale;
    }

    /**
     * @param rowY row top.
     * @return slanted row left anchor.
     */
    public float rowXAt(float rowY) {
        return leftBoundaryAt(rowY) + this.contentPadding - PhiSkew.offset(this.rowHeight());
    }

    /** @return form label line height. */
    public float formLabelHeight() {
        return FORM_LABEL_HEIGHT * this.uiScale;
    }

    /** @return form input height. */
    public float formFieldHeight() {
        return FORM_FIELD_HEIGHT * this.uiScale;
    }

    /** @return row action button height. */
    public float rowActionHeight() {
        return ROW_ACTION_HEIGHT * this.uiScale;
    }

    /**
     * @param rowX profile row left.
     * @param index action index: apply, rename, export, delete.
     * @return action button left x.
     */
    public float rowActionX(float rowX, int index) {
        float offset = 0.0F;
        for (int i = 0; i < index; i++) {
            offset += ROW_ACTION_WIDTHS[i] * this.uiScale + rowActionGap();
        }
        float contentRight = PhiSkew.contentRight(rowX, this.usableWidth,
                ROW_CONTENT_PADDING * this.uiScale);
        return contentRight - rowActionTotalWidth() + offset;
    }

    /**
     * @param index action index.
     * @return action button width.
     */
    public float rowActionWidth(int index) {
        return ROW_ACTION_WIDTHS[index] * this.uiScale;
    }

    /** @return gap between row action buttons. */
    public float rowActionGap() {
        return ROW_ACTION_GAP * this.uiScale;
    }

    /** @return total width of the four row action buttons. */
    public float rowActionTotalWidth() {
        float total = rowActionGap() * 3.0F;
        for (float width : ROW_ACTION_WIDTHS) {
            total += width * this.uiScale;
        }
        return total;
    }

    /** @return row text content left x. */
    public float rowContentLeft(float rowX) {
        return PhiSkew.contentLeft(rowX, rowHeight(),
                ROW_CONTENT_PADDING * this.uiScale);
    }

    /** @return row content right x before the action buttons. */
    public float rowContentRight(float rowX) {
        return PhiSkew.contentRight(rowX, this.usableWidth,
                ROW_CONTENT_PADDING * this.uiScale);
    }

    private float leftBoundaryAt(float y) {
        return this.panelTopLeft - PhiSkew.SLOPE * (y - this.panelY);
    }
}
