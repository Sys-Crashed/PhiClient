package org.dpdns.syscrashed.phiclient.gui.screen.category.hud;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;

/**
 * Geometry of the HUD editor
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.hud}).
 *
 * <p>The editor lives inside the existing slanted content band. Its header, footer and preview frame
 * share the hub slope, while the viewport canvas itself is axis aligned and fitted to the current
 * Minecraft aspect ratio inside the preview frame's safe content rectangle. All sizes are derived
 * from the current {@link PhiHubLayout} and scale uniformly with the interface.</p>
 */
public final class HudEditorLayout {

    private static final float HEADER_HEIGHT = 44.0F;
    private static final float FOOTER_HEIGHT = 24.0F;
    private static final float SECTION_GAP = 8.0F;
    private static final float PANEL_PADDING = 12.0F;
    private static final float PREVIEW_SAFE_PADDING = 10.0F;

    private static final float RESET_WIDTH = 178.0F;
    private static final float RESET_HEIGHT = 28.0F;
    private static final float SNAP_LABEL_WIDTH = 52.0F;
    private static final float SNAP_TOGGLE_WIDTH = 34.0F;
    private static final float SNAP_TOGGLE_HEIGHT = 18.0F;
    private static final float SCALE_WIDTH = 88.0F;
    private static final float CONTROL_GAP = 10.0F;

    private static final float EMPTY_ACTION_WIDTH = 174.0F;
    private static final float EMPTY_ACTION_HEIGHT = 34.0F;

    private float uiScale = 1.0F;

    private float contentTop;
    private float contentBottom;
    private float contentLeftTop;
    private float contentWidth;
    private float contentHeight;

    private float infoX;
    private float infoY;
    private float infoWidth;
    private float infoHeight;

    private float footerX;
    private float footerY;
    private float footerWidth;
    private float footerHeight;

    private float previewX;
    private float previewY;
    private float previewWidth;
    private float previewHeight;

    private float canvasX;
    private float canvasY;
    private float canvasWidth;
    private float canvasHeight;
    private float canvasRadius;
    private float previewViewportScale;

    private float selectedTextX;
    private float selectedTextY;
    private float selectedTextWidth;
    private float scaleTextX;
    private float scaleTextY;
    private float scaleTextWidth;
    private float snapLabelX;
    private float snapLabelY;
    private float snapLabelWidth;
    private float snapToggleX;
    private float snapToggleY;
    private float snapToggleWidth;
    private float snapToggleHeight;
    private float resetX;
    private float resetY;
    private float resetWidth;
    private float resetHeight;

    private float footerTextX;
    private float footerTextY;
    private float footerTextWidth;

    private float emptyX;
    private float emptyY;
    private float emptyWidth;
    private float emptyHeight;
    private float emptyContentCenterX;
    private float emptyTitleY;
    private float emptyDescriptionY;
    private float emptyActionX;
    private float emptyActionY;
    private float emptyActionWidth;
    private float emptyActionHeight;

    /**
     * Recomputes every editor rectangle for the current hub geometry.
     *
     * @param layout the current hub geometry.
     */
    public void update(PhiHubLayout layout) {
        this.uiScale = layout.getUiScale();
        float scale = this.uiScale;
        float hubPadding = layout.getPadding();

        this.contentTop = layout.getHubY() + hubPadding;
        this.contentBottom = layout.getHubY() + layout.getHubHeight() - hubPadding;
        this.contentHeight = Math.max(0.0F, this.contentBottom - this.contentTop);
        this.contentLeftTop = layout.getBandInnerEdgeXAt(this.contentTop) + hubPadding;
        float contentRightTop = layout.getRightEdgeXAt(this.contentTop) - hubPadding;
        this.contentWidth = Math.max(0.0F, contentRightTop - this.contentLeftTop);

        updateEmptyState(scale);
        updateEditor(layout, scale);
    }

    private void updateEmptyState(float scale) {
        this.emptyY = this.contentTop;
        this.emptyHeight = this.contentHeight;
        this.emptyX = this.contentLeftTop - PhiSkew.offset(this.emptyHeight);
        this.emptyWidth = this.contentWidth;

        float offset = PhiSkew.offset(this.emptyHeight);
        this.emptyContentCenterX = this.emptyX + this.emptyWidth * 0.5F + offset * 0.5F;
        float emptySafeWidth = Math.max(0.0F, this.emptyWidth - offset - PANEL_PADDING * scale * 2.0F);

        float titleSize = 19.0F * scale;
        float descriptionSize = 12.5F * scale;
        float actionGap = 8.0F * scale;
        float descriptionGap = 8.0F * scale;
        float groupHeight = titleSize + descriptionGap + descriptionSize
                + actionGap + EMPTY_ACTION_HEIGHT * scale;
        float groupTop = this.contentTop + (this.contentHeight - groupHeight) * 0.5F;

        this.emptyTitleY = groupTop;
        this.emptyDescriptionY = this.emptyTitleY + titleSize + descriptionGap;

        this.emptyActionHeight = EMPTY_ACTION_HEIGHT * scale;
        this.emptyActionWidth = Math.min(EMPTY_ACTION_WIDTH * scale,
                Math.max(0.0F, emptySafeWidth));
        this.emptyActionX = this.emptyContentCenterX - this.emptyActionWidth * 0.5F
                - PhiSkew.offset(this.emptyActionHeight) * 0.5F;
        this.emptyActionY = this.emptyDescriptionY + descriptionSize + actionGap;
    }

    private void updateEditor(PhiHubLayout layout, float scale) {
        float gap = SECTION_GAP * scale;
        this.infoHeight = HEADER_HEIGHT * scale;
        this.infoY = this.contentTop;
        this.infoX = this.contentLeftTop - PhiSkew.offset(this.infoHeight);
        this.infoWidth = this.contentWidth;

        this.footerHeight = FOOTER_HEIGHT * scale;
        this.footerY = this.contentBottom - this.footerHeight;
        float footerAnchorLeft = leftBoundaryAt(this.footerY, layout);
        this.footerX = footerAnchorLeft - PhiSkew.offset(this.footerHeight);
        this.footerWidth = this.contentWidth;

        this.previewY = this.infoY + this.infoHeight + gap;
        float previewBottom = this.footerY - gap;
        this.previewHeight = Math.max(0.0F, previewBottom - this.previewY);
        float previewAnchorLeft = leftBoundaryAt(this.previewY, layout);
        this.previewX = previewAnchorLeft - PhiSkew.offset(this.previewHeight);
        this.previewWidth = this.contentWidth;

        updateCanvas(layout, scale);
        updateInfoControls(scale);
        updateFooterText(scale);
    }

    private void updateCanvas(PhiHubLayout layout, float scale) {
        float safe = Math.min(PREVIEW_SAFE_PADDING * scale,
                Math.min(this.previewWidth, this.previewHeight) * 0.12F);
        float safeLeft = PhiSkew.contentLeft(this.previewX, this.previewHeight, safe);
        float safeRight = PhiSkew.contentRight(this.previewX, this.previewWidth, safe);
        float safeTop = this.previewY + safe;
        float safeBottom = this.previewY + this.previewHeight - safe;
        float availableWidth = Math.max(0.0F, safeRight - safeLeft);
        float availableHeight = Math.max(0.0F, safeBottom - safeTop);

        float aspect = primaryViewportAspect(layout);
        this.canvasWidth = Math.min(availableWidth, availableHeight * aspect);
        this.canvasHeight = aspect > 0.0F ? this.canvasWidth / aspect : 0.0F;
        this.canvasX = safeLeft + (availableWidth - this.canvasWidth) * 0.5F;
        this.canvasY = safeTop + (availableHeight - this.canvasHeight) * 0.5F;
        this.canvasRadius = Math.min(9.0F * scale,
                Math.min(this.canvasWidth, this.canvasHeight) * 0.16F);
        this.previewViewportScale = finitePositive(this.canvasWidth, 0.0F)
                / PhiMetrics.DESIGN_WIDTH;
    }

    private void updateInfoControls(float scale) {
        float padding = PANEL_PADDING * scale;
        float contentLeft = PhiSkew.contentLeft(this.infoX, this.infoHeight, padding);
        float contentRight = PhiSkew.contentRight(this.infoX, this.infoWidth, padding);
        float centerY = this.infoY + this.infoHeight * 0.5F;
        float gap = CONTROL_GAP * scale;

        this.resetWidth = Math.min(RESET_WIDTH * scale, Math.max(0.0F, contentRight - contentLeft));
        this.resetHeight = Math.min(RESET_HEIGHT * scale, this.infoHeight);
        this.resetX = contentRight - this.resetWidth;
        this.resetY = centerY - this.resetHeight * 0.5F;

        float resetLeftAtCenter = this.resetX + PhiSkew.offset(this.resetHeight) * 0.5F;
        this.snapToggleWidth = SNAP_TOGGLE_WIDTH * scale;
        this.snapToggleHeight = SNAP_TOGGLE_HEIGHT * scale;
        this.snapToggleX = resetLeftAtCenter - gap - this.snapToggleWidth
                - PhiSkew.offset(this.snapToggleHeight) * 0.5F;
        this.snapToggleY = centerY - this.snapToggleHeight * 0.5F;

        float toggleLeftAtCenter = this.snapToggleX + PhiSkew.offset(this.snapToggleHeight) * 0.5F;
        this.snapLabelWidth = SNAP_LABEL_WIDTH * scale;
        this.snapLabelX = toggleLeftAtCenter - 6.0F * scale - this.snapLabelWidth;
        this.snapLabelY = centerY - PhiMetrics.FONT_BODY * scale * 0.5F;

        this.scaleTextWidth = SCALE_WIDTH * scale;
        this.scaleTextX = this.snapLabelX - gap - this.scaleTextWidth;
        this.scaleTextY = centerY - PhiMetrics.FONT_BODY * scale * 0.5F;

        this.selectedTextX = contentLeft;
        this.selectedTextWidth = Math.max(0.0F,
                this.scaleTextX - gap - this.selectedTextX);
        this.selectedTextY = centerY - PhiMetrics.FONT_BODY * scale * 0.5F;
    }

    private void updateFooterText(float scale) {
        float padding = PANEL_PADDING * scale;
        this.footerTextX = PhiSkew.contentLeft(this.footerX, this.footerHeight, padding);
        this.footerTextWidth = Math.max(0.0F,
                PhiSkew.contentRight(this.footerX, this.footerWidth, padding) - this.footerTextX);
        float fontSize = 11.0F * scale;
        this.footerTextY = this.footerY + (this.footerHeight - fontSize) * 0.5F;
    }

    private float leftBoundaryAt(float y, PhiHubLayout layout) {
        return layout.getBandInnerEdgeXAt(y) + layout.getPadding();
    }

    private static float primaryViewportAspect(PhiHubLayout layout) {
        float width = layout.getDisplayWidth();
        float height = layout.getDisplayHeight();
        if (width <= 0 || height <= 0) {
            return 16.0F / 9.0F;
        }
        return width / (float) height;
    }

    private static float finitePositive(float value, float fallback) {
        return Float.isNaN(value) || Float.isInfinite(value) || value <= 0.0F
                ? fallback : value;
    }

    /** @param x pointer x. @param y pointer y. @return true when the point is on the viewport canvas. */
    public boolean containsCanvas(float x, float y) {
        return this.canvasWidth > 0.0F && this.canvasHeight > 0.0F
                && x >= this.canvasX && x <= this.canvasX + this.canvasWidth
                && y >= this.canvasY && y <= this.canvasY + this.canvasHeight;
    }

    /** @param x pointer x. @param y pointer y. @return true when the snap switch is hit. */
    public boolean containsSnapToggle(float x, float y) {
        return PhiSkew.contains(x, y, this.snapToggleX, this.snapToggleY,
                this.snapToggleWidth, this.snapToggleHeight);
    }

    /** @param x pointer x. @param y pointer y. @return true when the reset control is hit. */
    public boolean containsReset(float x, float y) {
        return PhiSkew.contains(x, y, this.resetX, this.resetY, this.resetWidth, this.resetHeight);
    }

    /** @param x pointer x. @param y pointer y. @return true when the empty-state action is hit. */
    public boolean containsEmptyAction(float x, float y) {
        return PhiSkew.contains(x, y, this.emptyActionX, this.emptyActionY,
                this.emptyActionWidth, this.emptyActionHeight);
    }

    /** @return the current design scale factor. */
    public float uiScale() {
        return this.uiScale;
    }

    /** @return the scaled radius of the header and footer surfaces. */
    public float barRadius() {
        return PhiMetrics.NAV_ITEM_RADIUS * this.uiScale;
    }

    /** @return the scaled radius of the preview frame. */
    public float previewRadius() {
        return PhiMetrics.CORNER_RADIUS * this.uiScale;
    }

    /** @return the top of the usable content band. */
    public float contentTop() { return this.contentTop; }

    /** @return the bottom of the usable content band. */
    public float contentBottom() { return this.contentBottom; }

    /** @return the top-left anchor of the usable content band. */
    public float contentLeftTop() { return this.contentLeftTop; }

    /** @return the horizontal width of the usable content band. */
    public float contentWidth() { return this.contentWidth; }

    /** @return the vertical height of the usable content band. */
    public float contentHeight() { return this.contentHeight; }

    /** @return the left x of the info bar shape. */
    public float infoX() { return this.infoX; }

    /** @return the top y of the info bar. */
    public float infoY() { return this.infoY; }

    /** @return the unskewed width parameter of the info bar. */
    public float infoWidth() { return this.infoWidth; }

    /** @return the height of the info bar. */
    public float infoHeight() { return this.infoHeight; }

    /** @return the left x of the footer shape. */
    public float footerX() { return this.footerX; }

    /** @return the top y of the footer. */
    public float footerY() { return this.footerY; }

    /** @return the unskewed width parameter of the footer. */
    public float footerWidth() { return this.footerWidth; }

    /** @return the height of the footer. */
    public float footerHeight() { return this.footerHeight; }

    /** @return the left x of the preview frame shape. */
    public float previewX() { return this.previewX; }

    /** @return the top y of the preview frame. */
    public float previewY() { return this.previewY; }

    /** @return the unskewed width parameter of the preview frame. */
    public float previewWidth() { return this.previewWidth; }

    /** @return the height of the preview frame. */
    public float previewHeight() { return this.previewHeight; }

    /** @return the left x of the axis-aligned viewport canvas. */
    public float canvasX() { return this.canvasX; }

    /** @return the top y of the axis-aligned viewport canvas. */
    public float canvasY() { return this.canvasY; }

    /** @return the width of the viewport canvas. */
    public float canvasWidth() { return this.canvasWidth; }

    /** @return the height of the viewport canvas. */
    public float canvasHeight() { return this.canvasHeight; }

    /** @return the corner radius of the viewport canvas background. */
    public float canvasRadius() { return this.canvasRadius; }

    /** @return the uniform scale matching the real HUD's viewport-width scale. */
    public float previewViewportScale() { return this.previewViewportScale; }

    /** @return the left x of the selected-element text column. */
    public float selectedTextX() { return this.selectedTextX; }

    /** @return the top y of the selected-element text. */
    public float selectedTextY() { return this.selectedTextY; }

    /** @return the available width of the selected-element text. */
    public float selectedTextWidth() { return this.selectedTextWidth; }

    /** @return the left x of the scale text. */
    public float scaleTextX() { return this.scaleTextX; }

    /** @return the top y of the scale text. */
    public float scaleTextY() { return this.scaleTextY; }

    /** @return the reserved width of the scale text. */
    public float scaleTextWidth() { return this.scaleTextWidth; }

    /** @return the left x of the snap label. */
    public float snapLabelX() { return this.snapLabelX; }

    /** @return the top y of the snap label. */
    public float snapLabelY() { return this.snapLabelY; }

    /** @return the reserved width of the snap label. */
    public float snapLabelWidth() { return this.snapLabelWidth; }

    /** @return the left x of the snap switch shape. */
    public float snapToggleX() { return this.snapToggleX; }

    /** @return the top y of the snap switch. */
    public float snapToggleY() { return this.snapToggleY; }

    /** @return the unskewed width parameter of the snap switch. */
    public float snapToggleWidth() { return this.snapToggleWidth; }

    /** @return the height of the snap switch. */
    public float snapToggleHeight() { return this.snapToggleHeight; }

    /** @return the left x of the reset button shape. */
    public float resetX() { return this.resetX; }

    /** @return the top y of the reset button. */
    public float resetY() { return this.resetY; }

    /** @return the unskewed width parameter of the reset button. */
    public float resetWidth() { return this.resetWidth; }

    /** @return the height of the reset button. */
    public float resetHeight() { return this.resetHeight; }

    /** @return the left x of the footer hint text. */
    public float footerTextX() { return this.footerTextX; }

    /** @return the top y of the footer hint text. */
    public float footerTextY() { return this.footerTextY; }

    /** @return the available width of the footer hint text. */
    public float footerTextWidth() { return this.footerTextWidth; }

    /** @return the left x of the empty-state panel shape. */
    public float emptyX() { return this.emptyX; }

    /** @return the top y of the empty-state panel. */
    public float emptyY() { return this.emptyY; }

    /** @return the unskewed width parameter of the empty-state panel. */
    public float emptyWidth() { return this.emptyWidth; }

    /** @return the height of the empty-state panel. */
    public float emptyHeight() { return this.emptyHeight; }

    /** @return the geometric horizontal centre of the empty-state panel. */
    public float emptyContentCenterX() { return this.emptyContentCenterX; }

    /** @return the top y of the empty-state title. */
    public float emptyTitleY() { return this.emptyTitleY; }

    /** @return the top y of the empty-state description. */
    public float emptyDescriptionY() { return this.emptyDescriptionY; }

    /** @return the left x of the empty-state action shape. */
    public float emptyActionX() { return this.emptyActionX; }

    /** @return the top y of the empty-state action. */
    public float emptyActionY() { return this.emptyActionY; }

    /** @return the unskewed width parameter of the empty-state action. */
    public float emptyActionWidth() { return this.emptyActionWidth; }

    /** @return the height of the empty-state action. */
    public float emptyActionHeight() { return this.emptyActionHeight; }
}
