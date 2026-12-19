package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;

/**
 * Geometry of the module settings subpage
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The settings page occupies the same slanted content band as the module browser. Its panel,
 * header and rows share the hub slope so that scrolling rows stay aligned with the content edge.
 * All measurements are derived from the current hub layout and scale with the interface.</p>
 */
public final class ModuleSettingsLayout {

    /** Inset between the panel edge and its content in design pixels. */
    private static final float PANEL_PADDING = 18.0F;

    /** Height of the settings header card in design pixels. */
    private static final float HEADER_HEIGHT = 58.0F;

    /** Horizontal padding inside the header card in design pixels. */
    private static final float HEADER_PADDING = 12.0F;

    /** Size of the visible back button in design pixels. */
    private static final float BACK_BUTTON_SIZE = 34.0F;

    /** Size of the module icon in the header in design pixels. */
    private static final float MODULE_ICON_SIZE = 28.0F;

    /** Gap between the back button and the module icon in design pixels. */
    private static final float BACK_ICON_GAP = 16.0F;

    /** Gap between the module icon and the title column in design pixels. */
    private static final float ICON_TEXT_GAP = 10.0F;

    /** Width of the header module switch in design pixels. */
    private static final float POWER_WIDTH = 46.0F;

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

    private float uiScale = 1.0F;

    private float panelX;
    private float panelY;
    private float panelWidth;
    private float panelHeight;
    private float panelTopLeft;

    private float headerX;
    private float headerY;
    private float headerWidth;
    private float headerHeight;

    private float backButtonX;
    private float backButtonY;
    private float backButtonSize;

    private float iconCenterX;
    private float iconCenterY;
    private float iconSize;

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

        this.headerY = this.panelY + contentPadding;
        this.headerHeight = HEADER_HEIGHT * scale;
        float headerAnchorX = leftBoundaryAt(this.headerY) + contentPadding;
        this.headerWidth = usableWidth;
        this.headerX = headerAnchorX - PhiSkew.offset(this.headerHeight);

        float headerPadding = HEADER_PADDING * scale;
        float headerContentLeft = PhiSkew.contentLeft(this.headerX, this.headerHeight, headerPadding);
        float headerContentRight = PhiSkew.contentRight(this.headerX, this.headerWidth, headerPadding);

        this.backButtonSize = BACK_BUTTON_SIZE * scale;
        this.backButtonX = headerContentLeft;
        this.backButtonY = this.headerY + (this.headerHeight - this.backButtonSize) * 0.5F;

        this.iconSize = MODULE_ICON_SIZE * scale;
        this.iconCenterX = this.backButtonX + this.backButtonSize
                + BACK_ICON_GAP * scale + this.iconSize * 0.5F;
        this.iconCenterY = this.headerY + this.headerHeight * 0.5F;

        this.textX = this.iconCenterX + this.iconSize * 0.5F + ICON_TEXT_GAP * scale;

        this.powerWidth = POWER_WIDTH * scale;
        this.powerHeight = POWER_HEIGHT * scale;
        this.powerX = headerContentRight - this.powerWidth;
        this.powerY = this.headerY + (this.headerHeight - this.powerHeight) * 0.5F;

        this.resetWidth = RESET_WIDTH * scale;
        this.resetHeight = RESET_HEIGHT * scale;
        this.resetX = this.powerX - CONTROL_GAP * scale - this.resetWidth
                - PhiSkew.offset(this.resetHeight);
        this.resetY = this.headerY + (this.headerHeight - this.resetHeight) * 0.5F;

        this.textWidth = Math.max(0.0F, this.resetX - CONTROL_GAP * scale - this.textX);

        this.listY = this.headerY + this.headerHeight + LIST_GAP * scale;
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

    /** @return the corner radius of the settings panel. */
    public float panelRadius() {
        return PhiMetrics.CORNER_RADIUS * this.uiScale;
    }

    /** @return the left x of the header's bounding box. */
    public float headerX() {
        return this.headerX;
    }

    /** @return the top y of the header. */
    public float headerY() {
        return this.headerY;
    }

    /** @return the width of the header's bounding box. */
    public float headerWidth() {
        return this.headerWidth;
    }

    /** @return the height of the header. */
    public float headerHeight() {
        return this.headerHeight;
    }

    /** @return the corner radius used by the header and row surfaces. */
    public float rowRadius() {
        return PhiMetrics.NAV_ITEM_RADIUS * this.uiScale;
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

    /** @return the x of the module icon's centre. */
    public float iconCenterX() {
        return this.iconCenterX;
    }

    /** @return the y of the module icon's centre. */
    public float iconCenterY() {
        return this.iconCenterY;
    }

    /** @return the edge length of the module icon. */
    public float iconSize() {
        return this.iconSize;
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
