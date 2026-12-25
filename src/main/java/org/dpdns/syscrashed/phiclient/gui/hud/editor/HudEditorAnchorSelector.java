package org.dpdns.syscrashed.phiclient.gui.hud.editor;

import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorX;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorY;

/**
 * Layout geometry of the HUD editor's 3x3 anchor selector (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud.editor}).
 *
 * <p>The selector is a larger axis-aligned rounded square that follows the selected HUD on its
 * right when space permits, otherwise on its left. It intentionally does not use the background
 * parallelogram shape. The controller and renderer share this one geometry object, so the hit
 * cells and drawn cells can never drift apart.</p>
 */
public final class HudEditorAnchorSelector {

    private static final float CELL_SIZE = 14.0F;
    private static final float CELL_GAP = 4.0F;
    private static final float PADDING = 11.0F;
    private static final float MARGIN = 8.0F;
    private static final float CORNER_RADIUS = 12.0F;
    private static final float CELL_RADIUS = 4.0F;
    private static final float GRID_SIZE = CELL_SIZE * 3.0F + CELL_GAP * 2.0F;
    private static final float PANEL_SIZE = GRID_SIZE + PADDING * 2.0F;

    private HudEditorAnchorSelector() {
    }

    /**
     * Computes the selector geometry beside one selected HUD.
     *
     * @param viewportWidth  fullscreen viewport width.
     * @param viewportHeight fullscreen viewport height.
     * @param uiScale        fullscreen design scale.
     * @param itemX          selected HUD left.
     * @param itemY          selected HUD top.
     * @param itemWidth      selected HUD width.
     * @param itemHeight     selected HUD height.
     * @return immutable selector geometry.
     */
    public static Geometry layout(float viewportWidth, float viewportHeight, float uiScale,
            float itemX, float itemY, float itemWidth, float itemHeight) {
        float scale = Math.max(0.0F, uiScale);
        float panelSize = PANEL_SIZE * scale;
        float margin = MARGIN * scale;

        float rightX = itemX + itemWidth + margin;
        float leftX = itemX - margin - panelSize;
        float x;
        if (rightX + panelSize <= viewportWidth - margin) {
            x = rightX;
        } else if (leftX >= margin) {
            x = leftX;
        } else {
            x = Math.max(margin,
                    Math.min(viewportWidth - margin - panelSize, rightX));
        }
        float y = Math.max(margin,
                Math.min(viewportHeight - margin - panelSize, itemY));

        boolean selectorOnRight = x + panelSize * 0.5F
                >= itemX + itemWidth * 0.5F;
        return new Geometry(x, y, panelSize, scale, selectorOnRight);
    }

    /**
     * One frame's selector placement and hit-test geometry.
     */
    public static final class Geometry {

        private final float x;
        private final float y;
        private final float size;
        private final float scale;
        private final float entranceStartOffsetSign;
        private final float cellSize;
        private final float cellGap;
        private final float padding;
        private final float gridLeft;
        private final float gridTop;

        private Geometry(float x, float y, float size, float scale, boolean selectorOnRight) {
            this.x = x;
            this.y = y;
            this.size = size;
            this.scale = scale;
            this.entranceStartOffsetSign = selectorOnRight ? -1.0F : 1.0F;
            this.cellSize = CELL_SIZE * scale;
            this.cellGap = CELL_GAP * scale;
            this.padding = PADDING * scale;
            this.gridLeft = x + this.padding;
            this.gridTop = y + this.padding;
        }

        /** @return the selector's bounding left coordinate. */
        public float getX() {
            return this.x;
        }

        /** @return the selector's top coordinate. */
        public float getY() {
            return this.y;
        }

        /** @return the common width and height of the square selector panel. */
        public float getSize() {
            return this.size;
        }

        /** @return the interface design scale. */
        public float getScale() {
            return this.scale;
        }

        /**
         * Returns the sign of the selector's starting horizontal offset. A selector to the right
         * of the HUD starts to its own left and moves right ({@code -1}); a selector to the left
         * starts to its own right and moves left ({@code +1}), so it always enters from the side
         * adjacent to the HUD.
         *
         * @return {@code -1} or {@code +1}.
         */
        public float getEntranceStartOffsetSign() {
            return this.entranceStartOffsetSign;
        }

        /** @return the scaled corner radius. */
        public float getRadius() {
            return CORNER_RADIUS * this.scale;
        }

        /** @return the scaled corner radius of each anchor cell. */
        public float getCellRadius() {
            return CELL_RADIUS * this.scale;
        }

        /**
         * @param column anchor column in {@code [0, 2]}.
         * @param row    anchor row in {@code [0, 2]}.
         * @return the cell's left coordinate.
         */
        public float cellX(int column) {
            return this.gridLeft + column * (this.cellSize + this.cellGap);
        }

        /**
         * @param row anchor row in {@code [0, 2]}.
         * @return the cell's top coordinate.
         */
        public float cellY(int row) {
            return this.gridTop + row * (this.cellSize + this.cellGap);
        }

        /** @return the scaled cell edge length. */
        public float cellSize() {
            return this.cellSize;
        }

        /**
         * @param mouseX pointer x.
         * @param mouseY pointer y.
         * @return the hovered row in {@code [0, 2]}, or {@code -1}.
         */
        public int rowAt(float mouseX, float mouseY) {
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 3; column++) {
                    if (containsCell(mouseX, mouseY, column, row)) {
                        return row;
                    }
                }
            }
            return -1;
        }

        /**
         * @param mouseX pointer x.
         * @param mouseY pointer y.
         * @return the hovered column in {@code [0, 2]}, or {@code -1}.
         */
        public int columnAt(float mouseX, float mouseY) {
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 3; column++) {
                    if (containsCell(mouseX, mouseY, column, row)) {
                        return column;
                    }
                }
            }
            return -1;
        }

        /**
         * @param mouseX pointer x.
         * @param mouseY pointer y.
         * @return true when the pointer is over the selector shape.
         */
        public boolean contains(float mouseX, float mouseY) {
            return mouseX >= this.x && mouseX <= this.x + this.size
                    && mouseY >= this.y && mouseY <= this.y + this.size;
        }

        private boolean containsCell(float mouseX, float mouseY, int column, int row) {
            float cellX = cellX(column);
            float cellY = cellY(row);
            return mouseX >= cellX && mouseX <= cellX + this.cellSize
                    && mouseY >= cellY && mouseY <= cellY + this.cellSize;
        }
    }

    /**
     * @param column anchor column in {@code [0, 2]}.
     * @return the matching horizontal gravity.
     */
    public static PhiHudAnchorX anchorX(int column) {
        if (column == 0) {
            return PhiHudAnchorX.LEFT;
        }
        return column == 2 ? PhiHudAnchorX.RIGHT : PhiHudAnchorX.CENTER;
    }

    /**
     * @param row anchor row in {@code [0, 2]}.
     * @return the matching vertical gravity.
     */
    public static PhiHudAnchorY anchorY(int row) {
        if (row == 0) {
            return PhiHudAnchorY.TOP;
        }
        return row == 2 ? PhiHudAnchorY.BOTTOM : PhiHudAnchorY.CENTER;
    }
}
