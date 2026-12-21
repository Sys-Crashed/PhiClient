package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.component.PhiToggle;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.screen.category.PhiCategoryHeader;

/**
 * Geometry of the module settings subpage
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The settings page occupies the same slanted content band as the module browser. Its header
 * and rows share the hub slope so that scrolling rows stay aligned with the content edge.
 * All measurements are derived from the current hub layout and scale with the interface.</p>
 */
public final class ModuleSettingsLayout {

    /** Inset between the panel edge and its content in design pixels. */
    private static final float PANEL_PADDING = PhiCategoryHeader.PANEL_PADDING;

    /** Height of the header module switch in design pixels. */
    private static final float POWER_HEIGHT = 22.0F;

    /** Width of the reset button in design pixels. */
    private static final float RESET_WIDTH = 154.0F;

    /** Height of the reset button in design pixels. */
    private static final float RESET_HEIGHT = 34.0F;

    /** Gap between the reset button and the header module switch in design pixels. */
    private static final float CONTROL_GAP = 10.0F;

    /** Gap between the header card and the scrollable settings rows in design pixels. */
    private static final float LIST_GAP = 10.0F;

    /** Height of one Boolean setting row in design pixels. */
    private static final float ROW_HEIGHT = 58.0F;

    /** Vertical gap between setting rows in design pixels. */
    private static final float ROW_GAP = 10.0F;

    private final PhiCategoryHeader header = new PhiCategoryHeader();

    private float uiScale = 1.0F;

    private float panelX;
    private float panelY;
    private float panelWidth;
    private float panelHeight;
    private float panelTopLeft;

    private float textX;
    private float textWidth;

    private float powerX;
    private float powerY;
    private float powerWidth;
    private float powerHeight;

    private float resetX;
    private float resetY;
    private float resetWidth;
    private float resetHeight;

    private float listX;
    private float listY;
    private float listWidth;
    private float listHeight;
    private float rowWidth;
    private float rowHeight;
    private float rowGap;

    /**
     * Recomputes the settings page geometry for the current hub layout.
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

        float contentPadding = PANEL_PADDING * scale;
        float usableWidth = Math.max(0.0F, this.panelWidth - contentPadding * 2.0F);

        this.header.update(layout);
        this.textX = this.header.textXSubpage();

        this.powerHeight = POWER_HEIGHT * scale;
        this.powerWidth = PhiToggle.recommendedWidth(POWER_HEIGHT) * scale;
        this.powerX = this.header.contentRight() - this.powerWidth;
        this.powerY = this.header.y() + (this.header.height() - this.powerHeight) * 0.5F;

        this.resetWidth = RESET_WIDTH * scale;
        this.resetHeight = RESET_HEIGHT * scale;
        this.resetX = this.powerX - CONTROL_GAP * scale - this.resetWidth
                - PhiSkew.offset(this.resetHeight);
        this.resetY = this.header.y() + (this.header.height() - this.resetHeight) * 0.5F;

        this.textWidth = Math.max(0.0F, Math.min(this.header.textWidthSubpage(),
                this.resetX - CONTROL_GAP * scale - this.textX));

        this.listY = this.header.y() + this.header.height() + LIST_GAP * scale;
        this.listHeight = Math.max(0.0F, panelBottom - contentPadding - this.listY);
        this.listX = leftBoundaryAt(this.listY) + contentPadding;
        this.listWidth = usableWidth;
        this.rowWidth = usableWidth;
        this.rowHeight = ROW_HEIGHT * scale;
        this.rowGap = ROW_GAP * scale;
    }

    /** @return the design scale factor. */
    public float uiScale() {
        return this.uiScale;
    }

    /** @return the left x of the settings panel's bounding box. */
    public float panelX() {
        return this.panelX;
    }

    /** @return the top y of the settings panel. */
    public float panelY() {
        return this.panelY;
    }

    /** @return the width of the settings panel's bounding box. */
    public float panelWidth() {
        return this.panelWidth;
    }

    /** @return the height of the settings panel. */
    public float panelHeight() {
        return this.panelHeight;
    }

    /** @return the shared category header geometry. */
    public PhiCategoryHeader header() {
        return this.header;
    }

    /** @return the left x of the header's bounding box. */
    public float headerX() {
        return this.header.contentLeft();
    }

    /** @return the top y of the header. */
    public float headerY() {
        return this.header.y();
    }

    /** @return the width of the header's bounding box. */
    public float headerWidth() {
        return Math.max(0.0F, this.header.contentRight() - this.header.contentLeft());
    }

    /** @return the height of the header. */
    public float headerHeight() {
        return this.header.height();
    }

    /** @return the corner radius used by the header and row surfaces. */
    public float rowRadius() {
        return PhiMetrics.NAV_ITEM_RADIUS * this.uiScale;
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

    /** @return the x of the module icon's centre. */
    public float iconCenterX() {
        return this.header.iconCenterXSubpage();
    }

    /** @return the y of the module icon's centre. */
    public float iconCenterY() {
        return this.header.iconCenterY();
    }

    /** @return the edge length of the module icon. */
    public float iconSize() {
        return this.header.iconSize();
    }

    /** @return the left x of the header title and description. */
    public float textX() {
        return this.textX;
    }

    /** @return the maximum width of the header title and description. */
    public float textWidth() {
        return this.textWidth;
    }

    /** @return the left x of the header module switch. */
    public float powerX() {
        return this.powerX;
    }

    /** @return the top y of the header module switch. */
    public float powerY() {
        return this.powerY;
    }

    /** @return the width of the header module switch. */
    public float powerWidth() {
        return this.powerWidth;
    }

    /** @return the height of the header module switch. */
    public float powerHeight() {
        return this.powerHeight;
    }

    /** @return the left x of the reset button's bounding box. */
    public float resetX() {
        return this.resetX;
    }

    /** @return the top y of the reset button. */
    public float resetY() {
        return this.resetY;
    }

    /** @return the width of the reset button's bounding box. */
    public float resetWidth() {
        return this.resetWidth;
    }

    /** @return the height of the reset button. */
    public float resetHeight() {
        return this.resetHeight;
    }

    /** @return the top-left anchor x of the settings row viewport. */
    public float listX() {
        return this.listX;
    }

    /** @return the top y of the settings row viewport. */
    public float listY() {
        return this.listY;
    }

    /** @return the width of the settings row viewport. */
    public float listWidth() {
        return this.listWidth;
    }

    /** @return the height of the settings row viewport. */
    public float listHeight() {
        return this.listHeight;
    }

    /** @return the width of one settings row's bounding box. */
    public float rowWidth() {
        return this.rowWidth;
    }

    /** @return the height of one settings row. */
    public float rowHeight() {
        return this.rowHeight;
    }

    /** @return the vertical gap between settings rows. */
    public float rowGap() {
        return this.rowGap;
    }

    /**
     * @param rowY the row's top y.
     * @return the left x of the row's bounding box.
     */
    public float rowXAt(float rowY) {
        return rowAnchorAt(rowY) - PhiSkew.offset(this.rowHeight);
    }

    /**
     * @param y the absolute vertical position.
     * @return the left edge of the usable page content at that height.
     */
    public float contentLeftAt(float y) {
        return leftBoundaryAt(y) + PANEL_PADDING * this.uiScale;
    }

    /**
     * @param y the absolute vertical position.
     * @return the right edge of the usable page content at that height.
     */
    public float contentRightAt(float y) {
        return leftBoundaryAt(y) + this.panelWidth - PANEL_PADDING * this.uiScale;
    }

    private float rowAnchorAt(float rowY) {
        return leftBoundaryAt(rowY) + PANEL_PADDING * this.uiScale;
    }

    private float leftBoundaryAt(float y) {
        return this.panelTopLeft - PhiSkew.SLOPE * (y - this.panelY);
    }
}
