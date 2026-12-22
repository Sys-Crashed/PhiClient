package org.dpdns.syscrashed.phiclient.gui.screen.category.profile;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.screen.category.PhiCategoryHeader;

/**
 * Shared geometry of the Profile category (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category.profile}).
 *
 * <p>The layout uses the same slanted content band as Settings but owns no page-wide surface:
 * headers, action rows and profile cards are placed directly on the Hub content area.</p>
 */
public final class ProfileLayout {

    private static final float SECTION_GAP = 8.0F;
    private static final float ACTION_HEIGHT = 28.0F;
    private static final float LIST_ACTION_WIDTH = 122.0F;
    private static final float LIST_ACTION_GAP = 8.0F;
    private static final float ROW_HEIGHT = 64.0F;
    private static final float ROW_GAP = 8.0F;
    private static final float ISSUE_HEIGHT = 42.0F;
    private static final float DIFF_ROW_HEIGHT = 38.0F;
    private static final float DIFF_ROW_GAP = 5.0F;
    private static final float ROW_ACTION_HEIGHT = 24.0F;
    private static final float ROW_ACTION_GAP = 6.0F;
    private static final float ROW_CONTENT_PADDING = 14.0F;
    private static final float DIALOG_WIDTH = 340.0F;
    private static final float DIALOG_HEIGHT = 140.0F;
    private static final float FORM_DIALOG_WIDTH = 420.0F;
    private static final float FORM_DIALOG_HEIGHT = 260.0F;
    private static final float APPLY_DIALOG_WIDTH = 480.0F;
    private static final float APPLY_DIALOG_HEIGHT = 340.0F;
    private static final float[] ROW_ACTION_WIDTHS = {58.0F, 66.0F, 60.0F, 58.0F};

    private final PhiCategoryHeader header = new PhiCategoryHeader();

    private float uiScale = 1.0F;
    private float panelY;
    private float panelWidth;
    private float panelHeight;
    private float panelTopLeft;
    private float usableWidth;
    private float panelBottom;

    private float actionY;
    private float actionHeight;
    private float listY;
    private float listX;
    private float listHeight;

    private float dialogX;
    private float dialogY;
    private float dialogWidth;
    private float dialogHeight;

    private float formDialogX;
    private float formDialogY;
    private float formDialogWidth;
    private float formDialogHeight;

    private float applyDialogX;
    private float applyDialogY;
    private float applyDialogWidth;
    private float applyDialogHeight;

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
        this.usableWidth = this.panelWidth;

        this.header.update(layout);
        this.actionY = this.header.y() + this.header.height() + SECTION_GAP * scale;
        this.actionHeight = ACTION_HEIGHT * scale;
        this.listY = this.actionY + this.actionHeight + SECTION_GAP * scale;
        this.listX = leftBoundaryAt(this.listY);
        this.listHeight = Math.max(0.0F, this.panelBottom - this.listY);

        float hubWidth = layout.getHubWidth();
        float hubHeight = layout.getHubHeight();
        float hubCenterX = layout.getHubX() + hubWidth * 0.5F
                + PhiSkew.offset(hubHeight) * 0.5F;
        float hubCenterY = layout.getHubY() + hubHeight * 0.5F;
        this.dialogWidth = DIALOG_WIDTH * scale;
        this.dialogHeight = DIALOG_HEIGHT * scale;
        this.dialogX = hubCenterX - this.dialogWidth * 0.5F
                - PhiSkew.offset(this.dialogHeight) * 0.5F;
        this.dialogY = hubCenterY - this.dialogHeight * 0.5F;

        this.formDialogWidth = FORM_DIALOG_WIDTH * scale;
        this.formDialogHeight = FORM_DIALOG_HEIGHT * scale;
        this.formDialogX = hubCenterX - this.formDialogWidth * 0.5F
                - PhiSkew.offset(this.formDialogHeight) * 0.5F;
        this.formDialogY = hubCenterY - this.formDialogHeight * 0.5F;

        this.applyDialogWidth = APPLY_DIALOG_WIDTH * scale;
        this.applyDialogHeight = APPLY_DIALOG_HEIGHT * scale;
        this.applyDialogX = hubCenterX - this.applyDialogWidth * 0.5F
                - PhiSkew.offset(this.applyDialogHeight) * 0.5F;
        this.applyDialogY = hubCenterY - this.applyDialogHeight * 0.5F;
    }

    /** @return design scale factor. */
    public float uiScale() {
        return this.uiScale;
    }

    /** @return the shared category header geometry. */
    public PhiCategoryHeader header() {
        return this.header;
    }

    /** @return top y of the header content. */
    public float headerY() {
        return this.header.y();
    }

    /** @return header height. */
    public float headerHeight() {
        return this.header.height();
    }

    /** @return left x of the back button. */
    public float backButtonX() {
        return this.header.backButtonX();
    }

    /** @return top y of the back button. */
    public float backButtonY() {
        return this.header.backButtonY();
    }

    /** @return back button edge length. */
    public float backButtonSize() {
        return this.header.backButtonSize();
    }

    /** @return home header icon center x. */
    public float headerIconCenterXHome() {
        return this.header.iconCenterXHome();
    }

    /** @return subpage header icon center x. */
    public float headerIconCenterXSubpage() {
        return this.header.iconCenterXSubpage();
    }

    /** @return header icon center y. */
    public float headerIconCenterY() {
        return this.header.iconCenterY();
    }

    /** @return header icon size. */
    public float headerIconSize() {
        return this.header.iconSize();
    }

    /** @return home header text x. */
    public float headerTextXHome() {
        return this.header.textXHome();
    }

    /** @return subpage header text x. */
    public float headerTextXSubpage() {
        return this.header.textXSubpage();
    }

    /** @return home header text width. */
    public float headerTextWidthHome() {
        return this.header.textWidthHome();
    }

    /** @return subpage header text width. */
    public float headerTextWidthSubpage() {
        return this.header.textWidthSubpage();
    }

    /** @return top y of the list-page action row. */
    public float actionY() {
        return this.actionY;
    }

    /** @return top y of a subpage body below the header. */
    public float bodyTop() {
        return this.header.y() + this.header.height() + SECTION_GAP * this.uiScale;
    }

    /** @return height of the list-page action row. */
    public float actionHeight() {
        return this.actionHeight;
    }

    /** @return width shared by both list-page action buttons. */
    public float listActionWidth() {
        return LIST_ACTION_WIDTH * this.uiScale;
    }

    /** @return gap between the two list-page action buttons. */
    public float listActionGap() {
        return LIST_ACTION_GAP * this.uiScale;
    }

    /**
     * @param index action index: create, import.
     * @param top   top y of the action row.
     * @return left x of the action button.
     */
    public float listActionX(int index, float top) {
        if (index < 0 || index > 1) {
            throw new IllegalArgumentException("List action index must be 0 or 1.");
        }
        float width = listActionWidth();
        float right = contentRightAt(top + this.actionHeight);
        return right - (2 - index) * width - (1 - index) * listActionGap();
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

    /** @return left x of the centered Profile dialog. */
    public float dialogX() {
        return this.dialogX;
    }

    /** @return top y of the centered Profile dialog. */
    public float dialogY() {
        return this.dialogY;
    }

    /** @return width of the centered Profile dialog. */
    public float dialogWidth() {
        return this.dialogWidth;
    }

    /** @return height of the centered Profile dialog. */
    public float dialogHeight() {
        return this.dialogHeight;
    }

    /** @return left x of the centered Profile form dialog. */
    public float formDialogX() {
        return this.formDialogX;
    }

    /** @return top y of the centered Profile form dialog. */
    public float formDialogY() {
        return this.formDialogY;
    }

    /** @return width of the centered Profile form dialog. */
    public float formDialogWidth() {
        return this.formDialogWidth;
    }

    /** @return height of the centered Profile form dialog. */
    public float formDialogHeight() {
        return this.formDialogHeight;
    }

    /** @return left x of the centered Profile apply dialog. */
    public float applyDialogX() {
        return this.applyDialogX;
    }

    /** @return top y of the centered Profile apply dialog. */
    public float applyDialogY() {
        return this.applyDialogY;
    }

    /** @return width of the centered Profile apply dialog. */
    public float applyDialogWidth() {
        return this.applyDialogWidth;
    }

    /** @return height of the centered Profile apply dialog. */
    public float applyDialogHeight() {
        return this.applyDialogHeight;
    }

    /** @return content width used by rows and fields. */
    public float usableWidth() {
        return this.usableWidth;
    }

    /** @return bottom y of the content area. */
    public float contentBottom() {
        return this.panelBottom;
    }

    /**
     * @param y absolute vertical position.
     * @return left edge of the content column at that height.
     */
    public float contentLeftAt(float y) {
        return leftBoundaryAt(y);
    }

    /**
     * @param y absolute vertical position.
     * @return right edge of the content column at that height.
     */
    public float contentRightAt(float y) {
        return leftBoundaryAt(y) + this.panelWidth;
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
        return leftBoundaryAt(rowY) - PhiSkew.offset(this.rowHeight());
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
