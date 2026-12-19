package org.dpdns.syscrashed.phiclient.gui.hud.editor;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;

/**
 * Geometry of the fullscreen HUD editor (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud.editor}).
 *
 * <p>The editable canvas is the entire scaled Minecraft viewport, so the HUD elements use exactly
 * the same coordinates and viewport-width scale as the real overlay. The editor keeps no fixed
 * top or bottom information bars; selection information is drawn beside the selected HUD element.
 * Only the compact reset action and the empty-state panel need independent layout geometry.</p>
 */
public final class HudEditorLayout {

    private static final float RESET_WIDTH = 178.0F;
    private static final float RESET_HEIGHT = 28.0F;
    private static final float RESET_MARGIN = 16.0F;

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

    private float resetX;
    private float resetY;
    private float resetWidth;
    private float resetHeight;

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

        updateResetButton();
        updateEmptyState();
    }

    private void updateResetButton() {
        float scale = this.uiScale;
        float margin = RESET_MARGIN * scale;
        this.resetHeight = Math.min(RESET_HEIGHT * scale,
                Math.max(0.0F, this.viewportHeight - margin * 2.0F));
        float maxWidth = Math.max(0.0F, this.viewportWidth - margin * 2.0F
                - PhiSkew.offset(this.resetHeight));
        this.resetWidth = Math.min(RESET_WIDTH * scale, maxWidth);
        this.resetX = this.viewportWidth - margin - this.resetWidth
                - PhiSkew.offset(this.resetHeight);
        this.resetY = margin;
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
        this.resetWidth = 0.0F;
        this.resetHeight = 0.0F;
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

    /** @return the left x of the standalone reset button's bounding box. */
    public float resetX() { return this.resetX; }

    /** @return the top y of the standalone reset button. */
    public float resetY() { return this.resetY; }

    /** @return the unskewed width parameter of the reset button. */
    public float resetWidth() { return this.resetWidth; }

    /** @return the height of the reset button. */
    public float resetHeight() { return this.resetHeight; }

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
