package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.component.PhiToggle;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.screen.category.PhiCategoryHeader;

/**
 * Geometry of the module browser
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The content band is split evenly into a dial list on the left and a preview column on the
 * right. Both columns share the slope of the hub edges, so their boundaries stay parallel at every
 * height. The selected module is always centred vertically in the left column while the right column
 * contains a geometrically centred 16:9 preview shape of the same skew family.</p>
 */
public final class ModuleBrowserLayout {

    /** Share of the content band reserved for the module dial. */
    private static final float LIST_WIDTH_RATIO = 0.50F;

    /** Horizontal gap between the dial and the preview column in design pixels. */
    private static final float COLUMN_GAP = 12.0F;

    /** Height of one module row in design pixels. */
    private static final float ROW_HEIGHT = 64.0F;

    /** Height of the module search field in design pixels. */
    private static final float SEARCH_HEIGHT = 30.0F;

    /** Height of the category chip row in design pixels. */
    private static final float FILTER_HEIGHT = 26.0F;

    /** Gap below the search field in design pixels. */
    private static final float SEARCH_GAP = 8.0F;

    /** Gap between the category row and the module dial in design pixels. */
    private static final float FILTER_GAP = 10.0F;

    /** Gap between the shared page header and the browser controls in design pixels. */
    private static final float HEADER_GAP = 10.0F;

    /** Vertical gap between two module rows in design pixels. */
    private static final float ROW_GAP = 10.0F;

    /** Horizontal inset of a row from its column in design pixels. */
    private static final float ROW_INSET = 6.0F;

    /** Width-to-height ratio of the preview shape. */
    private static final float PREVIEW_ASPECT = 16.0F / 9.0F;

    /** Inset between the page content corner and the power button in design pixels. */
    private static final float PAGE_BUTTON_INSET = 18.0F;

    /** Height of the power button in design pixels. */
    private static final float POWER_BUTTON_HEIGHT = 42.0F;

    private final PhiCategoryHeader header = new PhiCategoryHeader();

    private float uiScale = 1.0F;

    private float listX;
    private float listY;
    private float listWidth;
    private float listHeight;
    private float rowHeight;
    private float rowGap;
    private float rowInset;

    private float searchX;
    private float searchY;
    private float searchWidth;
    private float searchHeight;

    private float filterX;
    private float filterY;
    private float filterWidth;
    private float filterHeight;

    private float previewX;
    private float previewY;
    private float previewWidth;
    private float previewHeight;

    private float powerButtonX;
    private float powerButtonY;
    private float powerButtonWidth;
    private float powerButtonHeight;

    /**
     * Recomputes the geometry for the current hub.
     *
     * @param layout the current hub geometry.
     */
    public void update(PhiHubLayout layout) {
        this.uiScale = layout.getUiScale();
        float scale = this.uiScale;
        float padding = layout.getPadding();
        float contentTop = layout.getHubY() + padding;
        float contentBottom = layout.getHubY() + layout.getHubHeight() - padding;
        float contentLeft = layout.getBandInnerEdgeXAt(contentTop) + padding;
        float contentRight = layout.getRightEdgeXAt(contentTop) - padding;
        float contentWidth = Math.max(0.0F, contentRight - contentLeft);
        float gap = COLUMN_GAP * scale;
        float availableWidth = Math.max(0.0F, contentWidth - gap);
        this.header.update(layout);
        float bodyTop = this.header.y() + this.header.height() + HEADER_GAP * scale;
        float bodyHeight = Math.max(0.0F, contentBottom - bodyTop);

        this.listWidth = availableWidth * LIST_WIDTH_RATIO;
        this.rowHeight = ROW_HEIGHT * scale;
        this.rowGap = ROW_GAP * scale;
        this.rowInset = ROW_INSET * scale;

        float previewColumnX = contentLeft + this.listWidth + gap;
        float previewColumnWidth = Math.max(0.0F, contentWidth - this.listWidth - gap);
        this.previewWidth = Math.min(previewColumnWidth, bodyHeight * PREVIEW_ASPECT);
        this.previewHeight = this.previewWidth / PREVIEW_ASPECT;

        // Centre the preview by the geometric centre of two shapes of the same skew family. The
        // bounding boxes are not centred because their top edges are shifted to the right.
        float bodyColumnX = previewColumnX - PhiSkew.SLOPE * (bodyTop - contentTop);
        float columnCentreX = bodyColumnX + previewColumnWidth * 0.5F
                - PhiSkew.offset(bodyHeight) * 0.5F;
        float columnCentreY = (bodyTop + contentBottom) * 0.5F;
        this.previewX = columnCentreX - this.previewWidth * 0.5F
                - PhiSkew.offset(this.previewHeight) * 0.5F;
        this.previewY = columnCentreY - this.previewHeight * 0.5F;

        float pageRight = layout.getRightEdgeXAt(contentBottom) - padding;
        float pageButtonInset = PAGE_BUTTON_INSET * scale;
        this.powerButtonHeight = POWER_BUTTON_HEIGHT * scale;
        this.powerButtonWidth = PhiToggle.recommendedWidth(POWER_BUTTON_HEIGHT) * scale;
        this.powerButtonX = pageRight - pageButtonInset
                - this.powerButtonWidth;
        this.powerButtonY = contentBottom - pageButtonInset
                - this.powerButtonHeight;

        float rowWidth = Math.max(0.0F, this.listWidth - this.rowInset * 2.0F);
        this.searchHeight = SEARCH_HEIGHT * scale;
        this.searchY = bodyTop;
        float searchTopLeftX = contentLeft - PhiSkew.SLOPE * (this.searchY - contentTop)
                + this.rowInset;
        this.searchX = searchTopLeftX - PhiSkew.offset(this.searchHeight);
        this.searchWidth = rowWidth;

        this.filterHeight = FILTER_HEIGHT * scale;
        this.filterY = this.searchY + this.searchHeight + SEARCH_GAP * scale;
        float filterTopLeftX = contentLeft
                - PhiSkew.SLOPE * (this.filterY - contentTop) + this.rowInset;
        this.filterX = filterTopLeftX - PhiSkew.offset(this.filterHeight);
        this.filterWidth = rowWidth;

        this.listY = this.filterY + this.filterHeight + FILTER_GAP * scale;
        this.listX = contentLeft - PhiSkew.SLOPE * (this.listY - contentTop);
        this.listHeight = Math.max(0.0F, contentBottom - this.listY);
    }

    /** @return the design scale factor. */
    public float uiScale() {
        return this.uiScale;
    }

    /** @return the shared category header geometry. */
    public PhiCategoryHeader header() {
        return this.header;
    }

    /** @return the left x of the dial column at its top edge. */
    public float listX() {
        return this.listX;
    }

    /** @return the top y of the dial column. */
    public float listY() {
        return this.listY;
    }

    /** @return the horizontal width of the dial column. */
    public float listWidth() {
        return this.listWidth;
    }

    /** @return the height of the dial column. */
    public float listHeight() {
        return this.listHeight;
    }

    /** @return the height of one module row. */
    public float rowHeight() {
        return this.rowHeight;
    }

    /** @return the vertical gap between two module rows. */
    public float rowGap() {
        return this.rowGap;
    }

    /** @return the horizontal inset of a row from the dial column. */
    public float rowInset() {
        return this.rowInset;
    }

    /** @return the left x of the search field's bounding box. */
    public float searchX() {
        return this.searchX;
    }

    /** @return the top y of the search field. */
    public float searchY() {
        return this.searchY;
    }

    /** @return the width of the search field. */
    public float searchWidth() {
        return this.searchWidth;
    }

    /** @return the height of the search field. */
    public float searchHeight() {
        return this.searchHeight;
    }

    /** @return the left x of the category row's bounding box. */
    public float filterX() {
        return this.filterX;
    }

    /** @return the top y of the category row. */
    public float filterY() {
        return this.filterY;
    }

    /** @return the width of the category row. */
    public float filterWidth() {
        return this.filterWidth;
    }

    /** @return the height of the category row. */
    public float filterHeight() {
        return this.filterHeight;
    }

    /** @return the left x of the preview shape. */
    public float previewX() {
        return this.previewX;
    }

    /** @return the top y of the preview shape. */
    public float previewY() {
        return this.previewY;
    }

    /** @return the width of the preview shape. */
    public float previewWidth() {
        return this.previewWidth;
    }

    /** @return the height of the preview shape. */
    public float previewHeight() {
        return this.previewHeight;
    }

    /** @return the left x of the power button's bounding box. */
    public float powerButtonX() {
        return this.powerButtonX;
    }

    /** @return the top y of the power button's bounding box. */
    public float powerButtonY() {
        return this.powerButtonY;
    }

    /** @return the bounding width of the power button. */
    public float powerButtonWidth() {
        return this.powerButtonWidth;
    }

    /** @return the bounding height of the power button. */
    public float powerButtonHeight() {
        return this.powerButtonHeight;
    }

    /** @return the corner radius used by the preview shape. */
    public float previewRadius() {
        return PhiMetrics.CORNER_RADIUS * this.uiScale;
    }

    /** @return the corner radius used by a module row. */
    public float rowRadius() {
        return PhiMetrics.NAV_ITEM_RADIUS * this.uiScale;
    }
}
