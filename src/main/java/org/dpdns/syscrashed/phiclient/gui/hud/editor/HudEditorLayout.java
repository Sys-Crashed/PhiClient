package org.dpdns.syscrashed.phiclient.gui.hud.editor;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;

/**
 * Geometry of the fullscreen HUD editor (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud.editor}).
 *
 * <p>The editable canvas is the entire scaled Minecraft viewport, so the HUD elements use exactly
 * the same coordinates and viewport-width scale as the real overlay. Only the compact toolbar,
 * footer hint and empty-state panel are laid out as floating editor chrome.</p>
 */
public final class HudEditorLayout {

    private static final float BAR_HEIGHT = 44.0F;
    private static final float BAR_MAX_WIDTH = 860.0F;
    private static final float BAR_PADDING = 12.0F;
    private static final float BAR_TOP_INSET = 12.0F;

    private static final float FOOTER_HEIGHT = 24.0F;
    private static final float FOOTER_MAX_WIDTH = 600.0F;
    private static final float FOOTER_BOTTOM_INSET = 12.0F;

    private static final float RESET_WIDTH = 178.0F;
    private static final float RESET_HEIGHT = 28.0F;
    private static final float SNAP_LABEL_WIDTH = 52.0F;
    private static final float SNAP_TOGGLE_WIDTH = 34.0F;
    private static final float SNAP_TOGGLE_HEIGHT = 18.0F;
    private static final float SCALE_WIDTH = 88.0F;
    private static final float CONTROL_GAP = 10.0F;

    private static final float EMPTY_MAX_WIDTH = 620.0F;
    private static final float EMPTY_MAX_HEIGHT = 200.0F;
    private static final float EMPTY_PADDING = 18.0F;
    private static final float EMPTY_ACTION_WIDTH = 174.0F;
    private static final float EMPTY_ACTION_HEIGHT = 34.0F;

    private float viewportWidth;
    private float viewportHeight;
    private float uiScale = 1.0F;
    private float viewportScale;

    private float canvasX;
    private float canvasY;
    private float canvasWidth;
    private float canvasHeight;

    private float infoX;
    private float infoY;
    private float infoWidth;
    private float infoHeight;

    private float footerX;
    private float footerY;
    private float footerWidth;
    private float footerHeight;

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
     * Recomputes the fullscreen editor geometry.
     *
     * @param viewportWidth  the scaled Minecraft viewport width.
     * @param viewportHeight the scaled Minecraft viewport height.
     */
    public void update(float viewportWidth, float viewportHeight) {
        if (!isPositiveFinite(viewportWidth) || !isPositiveFinite(viewportHeight)) {
            clear();
            return;
        }

        this.viewportWidth = viewportWidth;
        this.viewportHeight = viewportHeight;
        this.uiScale = viewportWidth / PhiMetrics.DESIGN_WIDTH;
        this.viewportScale = this.uiScale;

        this.canvasX = 0.0F;
        this.canvasY = 0.0F;
        this.canvasWidth = viewportWidth;
        this.canvasHeight = viewportHeight;

        updateToolbar();
        updateFooter();
        updateEmptyState();
    }

    private void updateToolbar() {
        float scale = this.uiScale;
        this.infoHeight = Math.min(BAR_HEIGHT * scale, this.viewportHeight * 0.25F);
        this.infoWidth = Math.min(BAR_MAX_WIDTH * scale,
                Math.max(0.0F, this.viewportWidth - 40.0F * scale));
        this.infoX = this.viewportWidth * 0.5F - this.infoWidth * 0.5F
                - PhiSkew.offset(this.infoHeight) * 0.5F;
        this.infoY = Math.min(BAR_TOP_INSET * scale,
                Math.max(0.0F, this.viewportHeight * 0.08F));

        float padding = BAR_PADDING * scale;
        float contentLeft = PhiSkew.contentLeft(this.infoX, this.infoHeight, padding);
        float contentRight = PhiSkew.contentRight(this.infoX, this.infoWidth, padding);
        float centerY = this.infoY + this.infoHeight * 0.5F;
        float gap = CONTROL_GAP * scale;

        this.resetWidth = Math.min(RESET_WIDTH * scale,
                Math.max(0.0F, contentRight - contentLeft));
        this.resetHeight = Math.min(RESET_HEIGHT * scale, this.infoHeight);
        this.resetX = contentRight - this.resetWidth;
        this.resetY = centerY - this.resetHeight * 0.5F;

        float resetLeftAtCenter = this.resetX + PhiSkew.offset(this.resetHeight) * 0.5F;
        this.snapToggleWidth = SNAP_TOGGLE_WIDTH * scale;
        this.snapToggleHeight = SNAP_TOGGLE_HEIGHT * scale;
        this.snapToggleX = resetLeftAtCenter - gap - this.snapToggleWidth
                - PhiSkew.offset(this.snapToggleHeight) * 0.5F;
        this.snapToggleY = centerY - this.snapToggleHeight * 0.5F;

        float toggleLeftAtCenter = this.snapToggleX
                + PhiSkew.offset(this.snapToggleHeight) * 0.5F;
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

    private void updateFooter() {
        float scale = this.uiScale;
        this.footerHeight = Math.min(FOOTER_HEIGHT * scale, this.viewportHeight * 0.15F);
        this.footerWidth = Math.min(FOOTER_MAX_WIDTH * scale,
                Math.max(0.0F, this.viewportWidth - 40.0F * scale));
        this.footerX = this.viewportWidth * 0.5F - this.footerWidth * 0.5F
                - PhiSkew.offset(this.footerHeight) * 0.5F;
        this.footerY = this.viewportHeight - FOOTER_BOTTOM_INSET * scale - this.footerHeight;

        float padding = BAR_PADDING * scale;
        this.footerTextX = PhiSkew.contentLeft(this.footerX, this.footerHeight, padding);
        this.footerTextWidth = Math.max(0.0F,
                PhiSkew.contentRight(this.footerX, this.footerWidth, padding) - this.footerTextX);
        float fontSize = 11.0F * scale;
        this.footerTextY = this.footerY + (this.footerHeight - fontSize) * 0.5F;
    }

    private void updateEmptyState() {
        float scale = this.uiScale;
        this.emptyWidth = Math.min(EMPTY_MAX_WIDTH * scale,
                Math.max(0.0F, this.viewportWidth - 64.0F * scale));
        this.emptyHeight = Math.min(EMPTY_MAX_HEIGHT * scale,
                Math.max(0.0F, this.viewportHeight - 80.0F * scale));
        this.emptyX = this.viewportWidth * 0.5F - this.emptyWidth * 0.5F
                - PhiSkew.offset(this.emptyHeight) * 0.5F;
        this.emptyY = this.viewportHeight * 0.5F - this.emptyHeight * 0.5F;
        this.emptyContentCenterX = this.viewportWidth * 0.5F;

        float offset = PhiSkew.offset(this.emptyHeight);
        float emptySafeWidth = Math.max(0.0F,
                this.emptyWidth - offset - EMPTY_PADDING * scale * 2.0F);
        float titleSize = 19.0F * scale;
        float descriptionSize = 12.5F * scale;
        float actionGap = 8.0F * scale;
        float descriptionGap = 8.0F * scale;
        float groupHeight = titleSize + descriptionGap + descriptionSize
                + actionGap + EMPTY_ACTION_HEIGHT * scale;
        float groupTop = this.viewportHeight * 0.5F - groupHeight * 0.5F;

        this.emptyTitleY = groupTop;
        this.emptyDescriptionY = this.emptyTitleY + titleSize + descriptionGap;
        this.emptyActionHeight = EMPTY_ACTION_HEIGHT * scale;
        this.emptyActionWidth = Math.min(EMPTY_ACTION_WIDTH * scale, emptySafeWidth);
        this.emptyActionX = this.emptyContentCenterX - this.emptyActionWidth * 0.5F
                - PhiSkew.offset(this.emptyActionHeight) * 0.5F;
        this.emptyActionY = this.emptyDescriptionY + descriptionSize + actionGap;
    }

    private void clear() {
        this.viewportWidth = 0.0F;
        this.viewportHeight = 0.0F;
        this.uiScale = 0.0F;
        this.viewportScale = 0.0F;
        this.canvasX = 0.0F;
        this.canvasY = 0.0F;
        this.canvasWidth = 0.0F;
        this.canvasHeight = 0.0F;
        this.infoWidth = 0.0F;
        this.infoHeight = 0.0F;
        this.footerWidth = 0.0F;
        this.footerHeight = 0.0F;
        this.emptyWidth = 0.0F;
        this.emptyHeight = 0.0F;
        this.emptyActionWidth = 0.0F;
        this.emptyActionHeight = 0.0F;
    }

    /** @param x pointer x. @param y pointer y. @return true when the point is on the fullscreen canvas. */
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

    /** @param x pointer x. @param y pointer y. @return true when the toolbar surface is hit. */
    public boolean containsInfoBar(float x, float y) {
        return PhiSkew.contains(x, y, this.infoX, this.infoY, this.infoWidth, this.infoHeight);
    }

    /** @param x pointer x. @param y pointer y. @return true when the footer hint surface is hit. */
    public boolean containsFooter(float x, float y) {
        return PhiSkew.contains(x, y, this.footerX, this.footerY, this.footerWidth,
                this.footerHeight);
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

    /** @return the current editor scale, matching the real HUD viewport-width scale. */
    public float uiScale() {
        return this.uiScale;
    }

    /** @return the scaled radius of the toolbar and footer. */
    public float barRadius() {
        return PhiMetrics.NAV_ITEM_RADIUS * this.uiScale;
    }

    /** @return the scaled radius of the empty-state panel. */
    public float panelRadius() {
        return PhiMetrics.CORNER_RADIUS * this.uiScale;
    }

    /** @return the scaled viewport width. */
    public float viewportWidth() { return this.viewportWidth; }

    /** @return the scaled viewport height. */
    public float viewportHeight() { return this.viewportHeight; }

    /** @return the real-overlay equivalent HUD scale. */
    public float viewportScale() { return this.viewportScale; }

    /** @return the canvas left coordinate (always zero). */
    public float canvasX() { return this.canvasX; }

    /** @return the canvas top coordinate (always zero). */
    public float canvasY() { return this.canvasY; }

    /** @return the fullscreen canvas width. */
    public float canvasWidth() { return this.canvasWidth; }

    /** @return the fullscreen canvas height. */
    public float canvasHeight() { return this.canvasHeight; }

    /** @return the left x of the toolbar shape. */
    public float infoX() { return this.infoX; }

    /** @return the top y of the toolbar. */
    public float infoY() { return this.infoY; }

    /** @return the unskewed width parameter of the toolbar. */
    public float infoWidth() { return this.infoWidth; }

    /** @return the height of the toolbar. */
    public float infoHeight() { return this.infoHeight; }

    /** @return the left x of the footer hint shape. */
    public float footerX() { return this.footerX; }

    /** @return the top y of the footer hint. */
    public float footerY() { return this.footerY; }

    /** @return the unskewed width parameter of the footer hint. */
    public float footerWidth() { return this.footerWidth; }

    /** @return the height of the footer hint. */
    public float footerHeight() { return this.footerHeight; }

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

    private static boolean isPositiveFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value) && value > 0.0F;
    }
}
