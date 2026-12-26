package org.dpdns.syscrashed.phiclient.gui.screen.category.cosmetics;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.screen.category.PhiCategoryHeader;

/**
 * Geometry of the Cosmetics category
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.cosmetics}).
 *
 * <p>The page places a responsive card grid inside the same slanted content band as the other
 * primary categories. The header and viewport share one sloped left boundary, cards are inscribed
 * into that band at their current vertical position, and every column uses one constant width so
 * scrolling cannot make rows drift horizontally.</p>
 */
public final class CosmeticsLayout {

    private static final float VIEWPORT_GAP = PhiCategoryHeader.CONTROL_ROW_GAP;
    private static final float CARD_GAP = 10.0F;
    private static final float CARD_PADDING = 12.0F;
    private static final float CARD_LABEL_GAP = 8.0F;
    private static final float CARD_LABEL_HEIGHT = 18.0F;
    private static final float MIN_CARD_WIDTH = 180.0F;
    private static final float PREVIEW_HEIGHT_RATIO = 320.0F / 512.0F;
    private static final int MAX_COLUMNS = 4;

    private final PhiCategoryHeader header = new PhiCategoryHeader();

    private float uiScale = 1.0F;
    private float hubPadding;
    private float viewportTop;
    private float viewportHeight;
    private float viewportX;
    private float viewportWidth;

    private int itemCount;
    private int columns = 1;
    private int rowCount;
    private float cardWidth;
    private float cardHeight;
    private float cardGap;
    private float cardPadding;
    private float cardRadius;
    private float labelGap;
    private float labelHeight;
    private float previewWidth;
    private float previewHeight;
    private float previewRadius;
    private float contentHeight;
    private float rowStride;

    /**
     * Recomputes the page geometry for the current Hub layout and item count.
     *
     * @param layout the current Hub geometry.
     * @param itemCount the number of cards, including the fixed None card.
     */
    public void update(PhiHubLayout layout, int itemCount) {
        this.uiScale = layout.getUiScale();
        float scale = this.uiScale;
        this.hubPadding = layout.getPadding();
        this.itemCount = Math.max(0, itemCount);

        this.header.update(layout);
        this.viewportTop = this.header.y() + this.header.height() + VIEWPORT_GAP * scale;
        float contentBottom = layout.getHubY() + layout.getHubHeight() - this.hubPadding;
        this.viewportHeight = Math.max(0.0F, contentBottom - this.viewportTop);
        this.viewportX = layout.getBandInnerEdgeXAt(this.viewportTop) + this.hubPadding;
        this.viewportWidth = Math.max(0.0F,
                layout.getRightEdgeXAt(this.viewportTop) - this.hubPadding - this.viewportX);

        this.cardGap = CARD_GAP * scale;
        this.cardPadding = CARD_PADDING * scale;
        this.labelGap = CARD_LABEL_GAP * scale;
        this.labelHeight = CARD_LABEL_HEIGHT * scale;
        this.cardRadius = PhiMetrics.CORNER_RADIUS * scale;
        this.previewRadius = Math.max(0.0F, this.cardRadius - this.cardPadding);

        float minimumWidth = MIN_CARD_WIDTH * scale;
        int fitColumns = this.viewportWidth <= 0.0F ? 1
                : Math.max(1, (int) Math.floor(
                (this.viewportWidth + this.cardGap) / (minimumWidth + this.cardGap)));
        int desiredColumns = this.itemCount <= 0 ? 1
                : Math.min(this.itemCount, MAX_COLUMNS);
        this.columns = Math.max(1, Math.min(MAX_COLUMNS,
                Math.min(desiredColumns, fitColumns)));

        this.cardWidth = Math.max(0.0F,
                (this.viewportWidth - this.cardGap * (this.columns - 1)) / this.columns);
        this.previewWidth = Math.max(0.0F, this.cardWidth - this.cardPadding * 2.0F);
        this.previewHeight = Math.max(0.0F, this.previewWidth * PREVIEW_HEIGHT_RATIO);
        this.cardHeight = this.cardPadding * 2.0F + this.previewHeight
                + this.labelGap + this.labelHeight;
        this.rowStride = this.cardHeight + this.cardGap;
        this.rowCount = this.itemCount == 0 ? 0
                : (this.itemCount + this.columns - 1) / this.columns;
        this.contentHeight = this.rowCount == 0 ? 0.0F
                : this.rowCount * this.cardHeight + (this.rowCount - 1) * this.cardGap;
    }

    /**
     * @param column zero-based card column.
     * @param rowTop the current top y of the row after scrolling.
     * @return the bounding left x expected by the slanted card surface.
     */
    public float cardXAt(int column, float rowTop) {
        int normalizedColumn = Math.max(0, Math.min(this.columns - 1, column));
        return contentLeftAt(rowTop)
                + normalizedColumn * (this.cardWidth + this.cardGap)
                - PhiSkew.offset(this.cardHeight);
    }

    /**
     * @param row zero-based card row.
     * @param scroll the current vertical scroll offset.
     * @return the top y of that row.
     */
    public float rowTopAt(int row, float scroll) {
        return this.viewportTop + Math.max(0, row) * this.rowStride - scroll;
    }

    /**
     * @param y an absolute vertical position.
     * @return the left boundary of the usable content band at that height.
     */
    public float contentLeftAt(float y) {
        return this.viewportX - PhiSkew.SLOPE * (y - this.viewportTop);
    }

    /**
     * @param y an absolute vertical position.
     * @return the right boundary of the usable content band at that height.
     */
    public float contentRightAt(float y) {
        return contentLeftAt(y) + this.viewportWidth;
    }

    /**
     * @param pointX the pointer x.
     * @param pointY the pointer y.
     * @return true when the pointer is inside the slanted card viewport.
     */
    public boolean containsViewport(float pointX, float pointY) {
        return this.viewportWidth > 0.0F && this.viewportHeight > 0.0F
                && PhiSkew.contains(pointX, pointY,
                this.viewportX - PhiSkew.offset(this.viewportHeight),
                this.viewportTop, this.viewportWidth, this.viewportHeight);
    }

    /** @return the shared category header geometry. */
    public PhiCategoryHeader header() {
        return this.header;
    }

    /** @return the design scale factor. */
    public float uiScale() {
        return this.uiScale;
    }

    /** @return the Hub padding used for this layout. */
    public float hubPadding() {
        return this.hubPadding;
    }

    /** @return the left x of the viewport at its top edge. */
    public float viewportX() {
        return this.viewportX;
    }

    /** @return the top y of the card viewport. */
    public float viewportTop() {
        return this.viewportTop;
    }

    /** @return the bounding width of the card viewport. */
    public float viewportWidth() {
        return this.viewportWidth;
    }

    /** @return the visible height of the card viewport. */
    public float viewportHeight() {
        return this.viewportHeight;
    }

    /** @return the number of cards represented by this layout. */
    public int itemCount() {
        return this.itemCount;
    }

    /** @return the number of responsive columns. */
    public int columns() {
        return this.columns;
    }

    /** @return the number of card rows. */
    public int rowCount() {
        return this.rowCount;
    }

    /** @return the bounding width of one card. */
    public float cardWidth() {
        return this.cardWidth;
    }

    /** @return the full height of one card. */
    public float cardHeight() {
        return this.cardHeight;
    }

    /** @return the gap between cards in both axes. */
    public float cardGap() {
        return this.cardGap;
    }

    /** @return the inset between a card surface and its preview. */
    public float cardPadding() {
        return this.cardPadding;
    }

    /** @return the outer card corner radius. */
    public float cardRadius() {
        return this.cardRadius;
    }

    /** @return the nested preview corner radius. */
    public float previewRadius() {
        return this.previewRadius;
    }

    /** @return the width of the framed preview. */
    public float previewWidth() {
        return this.previewWidth;
    }

    /** @return the height of the framed preview. */
    public float previewHeight() {
        return this.previewHeight;
    }

    /** @return the gap between the preview and its label row. */
    public float labelGap() {
        return this.labelGap;
    }

    /** @return the height reserved for the card label row. */
    public float labelHeight() {
        return this.labelHeight;
    }

    /** @return the vertical distance from one row to the next. */
    public float rowStride() {
        return this.rowStride;
    }

    /** @return the total height of every card row. */
    public float contentHeight() {
        return this.contentHeight;
    }

    /** @return the maximum valid scroll offset. */
    public float maxScroll() {
        return Math.max(0.0F, this.contentHeight - this.viewportHeight);
    }
}
