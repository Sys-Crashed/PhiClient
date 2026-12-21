package org.dpdns.syscrashed.phiclient.gui.screen.category.music;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.screen.category.PhiCategoryHeader;

/**
 * The geometry of the music page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.music}).
 *
 * <p>The music page is a stack of rows inside the slanted hub: the headline with the search field,
 * the row of the view tabs, the song list and the control bar at the bottom. Every row measures its
 * own content rectangle at its <em>own</em> height, because the left edge of the hub leans to the
 * right - a row near the top starts further right than a row near the bottom.</p>
 *
 * <p>This class owns those numbers. The page asks for them once per layout pass instead of deriving
 * them again in the draw pass, so the widgets and the drawn content always share one geometry.</p>
 */
public final class MusicLayout {

    /** Height of the search field and of the tab bar in design pixels. */
    private static final float ROW_CONTROLS_HEIGHT = 30.0F;

    /** Height of the bottom control bar in design pixels. */
    private static final float BAR_HEIGHT = 96.0F;

    /** Vertical gap below the shared page header in design pixels. */
    private static final float HEADER_GAP = 12.0F;

    /** Horizontal gap between the title column and search field in design pixels. */
    private static final float HEADER_CONTROL_GAP = 10.0F;

    /** Share of the hub area the playlist dialog covers (the dialog is self-adaptive). */
    private static final float DIALOG_AREA_RATIO = 0.35F;

    /** Width of the confirmation panel in design pixels. */
    private static final float CONFIRM_WIDTH = 340.0F;

    /** Height of the confirmation panel in design pixels. */
    private static final float CONFIRM_HEIGHT = 140.0F;

    private final PhiCategoryHeader header = new PhiCategoryHeader();

    private float uiScale = 1.0F;
    private float controlsHeight;

    private float searchX;
    private float searchY;
    private float searchWidth;
    private float headerTextWidth;

    private float tabX;
    private float tabY;
    private float tabWidth;
    private float playButtonX;
    private float playButtonSize;

    private float listX;
    private float listTop;
    private float listWidth;
    private float listHeight;

    private float barX;
    private float barY;
    private float barWidth;
    private float barHeight;

    private float dialogX;
    private float dialogY;
    private float dialogWidth;
    private float dialogHeight;

    private float confirmX;
    private float confirmY;
    private float confirmWidth;
    private float confirmHeight;

    /**
     * Recomputes the geometry of the page for the current hub.
     *
     * @param layout the current geometry of the hub.
     */
    public void update(PhiHubLayout layout) {
        this.uiScale = layout.getUiScale();
        float s = this.uiScale;
        float padding = layout.getPadding();
        float top = layout.getHubY() + padding;
        float contentBottom = layout.getHubY() + layout.getHubHeight() - padding;

        this.controlsHeight = ROW_CONTROLS_HEIGHT * s;

        // Shared category header with the search field beside the title column.
        this.header.update(layout);
        float headerWidth = Math.max(0.0F,
                this.header.contentRight() - this.header.contentLeft());
        this.searchWidth = Math.min(200.0F * s,
                headerWidth * 0.42F);
        this.searchY = this.header.y() + (this.header.height() - this.controlsHeight) * 0.5F;
        this.searchX = this.header.contentRight() - this.searchWidth;
        this.headerTextWidth = Math.max(0.0F,
                this.searchX - HEADER_CONTROL_GAP * s - this.header.textXHome());

        // View tabs (their own row, anchored at the bottom of the row).
        float tabY = this.header.y() + this.header.height() + HEADER_GAP * s;
        float tabBottom = tabY + this.controlsHeight;
        this.tabY = tabY;
        this.tabX = contentLeft(layout, tabBottom);
        float tabRight = contentRight(layout, tabBottom);

        // The play button of the current view: selecting a playlist only previews it, the play
        // button starts it explicitly.
        this.playButtonSize = this.controlsHeight;
        this.playButtonX = tabRight - this.playButtonSize;
        this.tabWidth = this.playButtonX - 8.0F * s - this.tabX;

        // Bottom control bar: a parallelogram anchored at the bottom of the hub (its left edge
        // follows the hub edge, like the cards of the home page).
        this.barHeight = BAR_HEIGHT * s;
        this.barY = contentBottom - this.barHeight;
        this.barX = contentLeft(layout, contentBottom);
        this.barWidth = contentRight(layout, contentBottom) - this.barX;

        // Song list: one upright content rectangle. The left x is measured at the TOP of the list
        // (the largest left edge), the right x at the TOP as well - both slanted edges are parallel,
        // so the distance between them is the same at every height. Measuring the right edge at the
        // bottom of the viewport instead would cut the rectangle short by SLOPE * listHeight and
        // push every row away from the right edge of the hub (the rows would no longer line up).
        float listTop = tabBottom + 12.0F * s;
        this.listTop = listTop;
        this.listHeight = Math.max(40.0F * s, this.barY - 12.0F * s - listTop);
        float listX = contentLeft(layout, listTop);
        this.listX = listX;
        this.listWidth = contentRight(layout, listTop) - listX;

        // The playlist dialog floats above the whole hub, centered on its geometric centre and sized
        // to a fixed share of the hub area (self-adaptive with the window).
        float hubW = layout.getHubWidth();
        float hubH = layout.getHubHeight();
        float ratio = (float) Math.sqrt(DIALOG_AREA_RATIO);
        this.dialogWidth = Math.max(280.0F * s, hubW * ratio);
        this.dialogHeight = Math.max(200.0F * s, hubH * ratio);
        float hubCenterX = layout.getHubX() + hubW * 0.5F + PhiSkew.offset(hubH) * 0.5F;
        float hubCenterY = layout.getHubY() + hubH * 0.5F;
        this.dialogX = hubCenterX - this.dialogWidth * 0.5F - PhiSkew.offset(this.dialogHeight) * 0.5F;
        this.dialogY = hubCenterY - this.dialogHeight * 0.5F;

        // The confirmation panel sits in the middle of the hub.
        this.confirmWidth = CONFIRM_WIDTH * s;
        this.confirmHeight = CONFIRM_HEIGHT * s;
        this.confirmX = hubCenterX - this.confirmWidth * 0.5F - PhiSkew.offset(this.confirmHeight) * 0.5F;
        this.confirmY = hubCenterY - this.confirmHeight * 0.5F;
    }

    /**
     * @return the design scale factor of the interface.
     */
    public float uiScale() {
        return this.uiScale;
    }

    /**
     * @return the height of the search field and of the tab bar.
     */
    public float controlsHeight() {
        return this.controlsHeight;
    }

    /**
     * @return the shared category header geometry.
     */
    public PhiCategoryHeader header() {
        return this.header;
    }

    /**
     * @return the maximum width of the header title and description.
     */
    public float headerTextWidth() {
        return this.headerTextWidth;
    }

    /**
     * @return the left x of the search field.
     */
    public float searchX() {
        return this.searchX;
    }

    /**
     * @return the top y of the search field.
     */
    public float searchY() {
        return this.searchY;
    }

    /**
     * @return the width of the search field.
     */
    public float searchWidth() {
        return this.searchWidth;
    }

    /**
     * @return the left x of the tab bar.
     */
    public float tabX() {
        return this.tabX;
    }

    /**
     * @return the top y of the tab bar.
     */
    public float tabY() {
        return this.tabY;
    }

    /**
     * @return the width of the tab bar.
     */
    public float tabWidth() {
        return this.tabWidth;
    }

    /**
     * @return the left x of the play button of the current view.
     */
    public float playButtonX() {
        return this.playButtonX;
    }

    /**
     * @return the edge length of the play button of the current view.
     */
    public float playButtonSize() {
        return this.playButtonSize;
    }

    /**
     * @return the left x of the song list.
     */
    public float listX() {
        return this.listX;
    }

    /**
     * @return the top y of the song list.
     */
    public float listTop() {
        return this.listTop;
    }

    /**
     * @return the width of the song list.
     */
    public float listWidth() {
        return this.listWidth;
    }

    /**
     * @return the height of the song list.
     */
    public float listHeight() {
        return this.listHeight;
    }

    /**
     * @return the left x of the control bar.
     */
    public float barX() {
        return this.barX;
    }

    /**
     * @return the top y of the control bar.
     */
    public float barY() {
        return this.barY;
    }

    /**
     * @return the width of the control bar.
     */
    public float barWidth() {
        return this.barWidth;
    }

    /**
     * @return the height of the control bar.
     */
    public float barHeight() {
        return this.barHeight;
    }

    /**
     * @return the left x of the playlist dialog.
     */
    public float dialogX() {
        return this.dialogX;
    }

    /**
     * @return the top y of the playlist dialog.
     */
    public float dialogY() {
        return this.dialogY;
    }

    /**
     * @return the width of the playlist dialog.
     */
    public float dialogWidth() {
        return this.dialogWidth;
    }

    /**
     * @return the height of the playlist dialog.
     */
    public float dialogHeight() {
        return this.dialogHeight;
    }

    /**
     * @return the left x of the confirmation panel.
     */
    public float confirmX() {
        return this.confirmX;
    }

    /**
     * @return the top y of the confirmation panel.
     */
    public float confirmY() {
        return this.confirmY;
    }

    /**
     * @return the width of the confirmation panel.
     */
    public float confirmWidth() {
        return this.confirmWidth;
    }

    /**
     * @return the height of the confirmation panel.
     */
    public float confirmHeight() {
        return this.confirmHeight;
    }

    /**
     * @param layout the current geometry of the hub.
     * @param y      the vertical position of the element that is placed against the left side.
     * @return the left x of the content area at the given vertical position.
     */
    private static float contentLeft(PhiHubLayout layout, float y) {
        return layout.getBandInnerEdgeXAt(y) + layout.getPadding();
    }

    /**
     * @param layout the current geometry of the hub.
     * @param y      the vertical position of the element that is placed against the right side.
     * @return the right x of the content area at the given vertical position.
     */
    private static float contentRight(PhiHubLayout layout, float y) {
        return layout.getRightEdgeXAt(y) - layout.getPadding();
    }
}
