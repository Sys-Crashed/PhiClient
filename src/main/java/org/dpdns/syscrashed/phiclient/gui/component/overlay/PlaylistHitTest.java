package org.dpdns.syscrashed.phiclient.gui.component.overlay;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;

/**
 * The geometry of the playlist dialog
 * (package {@code org.dpdns.syscrashed.phiclient.gui.component.overlay}).
 *
 * <p>The dialog is a slanted band, so every element of it has to be measured against the two
 * slanted edges instead of against the bounding box. This object owns that measurement: it derives
 * the edges, the name field, the row list and the action buttons from the rectangle of the dialog
 * and answers the hit tests, so the dialog itself only draws and reacts.</p>
 */
public final class PlaylistHitTest {

    /** The left x of the dialog. */
    private final float x;

    /** The top y of the dialog. */
    private final float y;

    /** The width of the dialog. */
    private final float width;

    /** The height of the dialog. */
    private final float height;

    /** The inset of the elements to the edges of the dialog. */
    private float padding;

    /** The name field. */
    private float fieldX;
    private float fieldY;
    private float fieldWidth;
    private float fieldHeight;

    /** The row list. */
    private float listTop;
    private float listBottom;
    private float rowHeight;
    private float rowGap;

    /** The close icon. */
    private float closeX;
    private float closeY;
    private float closeSize;

    /** The left x of the dialog title, using the same inset as the row boxes. */
    private float titleX;

    /** The confirm button. */
    private float confirmX;
    private float confirmY;
    private float confirmWidth;
    private float confirmHeight;

    /** The cancel button. */
    private float cancelX;
    private float cancelY;
    private float cancelWidth;
    private float cancelHeight;

    /** The rename button. */
    private float renameX;
    private float renameY;
    private float renameWidth;
    private float renameHeight;

    /** The delete button. */
    private float deleteX;
    private float deleteY;
    private float deleteWidth;
    private float deleteHeight;

    /**
     * @param x      the left x of the dialog.
     * @param y      the top y of the dialog.
     * @param width  the width of the dialog.
     * @param height the height of the dialog.
     */
    public PlaylistHitTest(float x, float y, float width, float height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /**
     * Derives the geometry of the current mode from the rectangle of the dialog. The buttons are
     * inscribed into the slanted right line of the dialog, so their right end keeps the same inset
     * to the border as the rows above them.
     *
     * @param mode              the mode of the dialog.
     * @param uiScale           the design scale factor of the interface.
     * @param titleSize         the font size of the title.
     * @param confirmTextWidth  the text width of the confirm label.
     * @param cancelTextWidth   the text width of the cancel label.
     * @param renameTextWidth   the text width of the rename label.
     * @param deleteTextWidth   the text width of the delete label.
     */
    public void layout(PlaylistModeState.Mode mode, float uiScale, float titleSize,
                       float confirmTextWidth, float cancelTextWidth, float renameTextWidth,
                       float deleteTextWidth) {
        this.padding = 16.0F * uiScale;
        float buttonHeight = 26.0F * uiScale;
        this.fieldHeight = 26.0F * uiScale;

        // The close icon is pinned to the slanted right edge of the dialog.
        this.closeSize = PhiMetrics.PLAYLIST_CLOSE_SIZE * uiScale;
        this.closeY = this.y + this.padding * 0.8F;
        this.closeX = PhiSkew.rightEdgeAt(this.x, this.width,
                this.y, this.height, this.closeY + this.closeSize * 0.5F)
                - this.padding * 0.8F - this.closeSize;
        this.titleX = this.edgeLeft(this.closeY);

        // The name field (CREATE) and the rename field (MANAGE). The field is inscribed into the
        // slanted band of the dialog like the rows below it, so its right end is on the same
        // slanted line as theirs and both have the same length. MANAGE reserves the width of the
        // rename button on the right of the field.
        this.fieldY = this.y + this.padding * 0.8F + titleSize + this.padding * 0.7F;
        float fieldBottom = this.fieldY + this.fieldHeight;
        this.fieldX = edgeLeft(fieldBottom);
        this.fieldWidth = Math.max(20.0F, edgeRight(fieldBottom) - this.fieldX);

        if (mode == PlaylistModeState.Mode.MANAGE) {
            this.renameWidth = renameTextWidth + this.padding * 1.4F
                    + PhiSkew.offset(buttonHeight);
            this.renameHeight = buttonHeight;
            this.renameY = this.fieldY;
            this.renameX = edgeRight(fieldBottom) - this.renameWidth;
            this.fieldWidth = Math.max(20.0F, this.renameX - this.padding * 0.5F - this.fieldX);
        }

        // The create and manage dialogs are both dense track lists, so they share one row height.
        // The add-to-playlist picker keeps the library row height used for playlist names.
        this.rowHeight = rowHeightFor(mode, uiScale);
        this.rowGap = PhiMetrics.SONG_ROW_SPACING * uiScale;
        this.listTop = this.fieldY + (mode == PlaylistModeState.Mode.CREATE
                || mode == PlaylistModeState.Mode.MANAGE
                ? this.fieldHeight + this.padding * 0.6F : this.padding * 0.4F);

        // Bottom action row: confirm / cancel (CREATE, ADD) or the delete button (MANAGE).
        this.confirmWidth = 0.0F;
        this.cancelWidth = 0.0F;
        this.deleteWidth = 0.0F;
        float buttonY = this.y + this.height - this.padding * 0.8F - buttonHeight;
        float buttonBottom = buttonY + buttonHeight;

        if (mode == PlaylistModeState.Mode.CREATE || mode == PlaylistModeState.Mode.ADD) {
            this.confirmHeight = buttonHeight;
            this.cancelHeight = buttonHeight;
            this.confirmY = buttonY;
            this.cancelY = buttonY;
            this.confirmWidth = confirmTextWidth + this.padding * 1.4F
                    + PhiSkew.offset(buttonHeight);
            this.cancelWidth = cancelTextWidth + this.padding * 1.4F
                    + PhiSkew.offset(buttonHeight);
            this.confirmX = edgeRight(buttonBottom) - this.confirmWidth;
            this.cancelX = this.confirmX - this.cancelWidth - this.padding * 0.5F;
        } else if (mode == PlaylistModeState.Mode.MANAGE) {
            this.deleteHeight = buttonHeight;
            this.deleteY = buttonY;
            this.deleteWidth = deleteTextWidth + this.padding * 1.4F
                    + PhiSkew.offset(buttonHeight);
            this.deleteX = edgeRight(buttonBottom) - this.deleteWidth;
        }

        this.listBottom = buttonY - this.padding * 0.6F;
    }

    /**
     * @param mode    the dialog mode.
     * @param uiScale the design scale factor.
     * @return the scaled row height shared by drawing, hit testing and wheel input.
     */
    public static float rowHeightFor(PlaylistModeState.Mode mode, float uiScale) {
        float designHeight = mode == PlaylistModeState.Mode.ADD
                ? PhiMetrics.SONG_ROW_HEIGHT : PhiMetrics.MANAGE_ROW_HEIGHT;
        return designHeight * uiScale;
    }

    /**
     * @return the x of the left slanted edge of the dialog at the given y, plus the inset. Every
     *         element of the dialog uses this line as its left boundary, so all of them share one
     *         slanted baseline.
     */
    public float edgeLeft(float pointY) {
        return PhiSkew.leftEdgeAt(this.x, this.y, this.height,
                pointY) + this.padding;
    }

    /**
     * @return the x of the right slanted edge of the dialog at the given y, minus the inset.
     */
    public float edgeRight(float pointY) {
        return PhiSkew.rightEdgeAt(this.x, this.width, this.y,
                this.height, pointY) - this.padding;
    }

    /**
     * @return the inset of the elements to the edges of the dialog.
     */
    public float padding() {
        return this.padding;
    }

    /**
     * @return the left x of the name field.
     */
    public float fieldX() {
        return this.fieldX;
    }

    /**
     * @return the top y of the name field.
     */
    public float fieldY() {
        return this.fieldY;
    }

    /**
     * @return the width of the name field.
     */
    public float fieldWidth() {
        return this.fieldWidth;
    }

    /**
     * @return the height of the name field.
     */
    public float fieldHeight() {
        return this.fieldHeight;
    }

    /**
     * @return the top y of the row list.
     */
    public float listTop() {
        return this.listTop;
    }

    /**
     * @return the bottom y of the row list.
     */
    public float listBottom() {
        return this.listBottom;
    }

    /**
     * @return the height of one row.
     */
    public float rowHeight() {
        return this.rowHeight;
    }

    /**
     * @return the gap between two rows.
     */
    public float rowGap() {
        return this.rowGap;
    }

    /**
     * @return the left x of the close icon.
     */
    public float closeX() {
        return this.closeX;
    }

    /**
     * @return the top y of the close icon.
     */
    public float closeY() {
        return this.closeY;
    }

    /**
     * @return the edge length of the close icon.
     */
    public float closeSize() {
        return this.closeSize;
    }

    /**
     * @return the left x of the title text, sharing the row-box inset from the dialog edge.
     */
    public float titleX() {
        return this.titleX;
    }

    /**
     * @return the left x of the confirm button.
     */
    public float confirmX() {
        return this.confirmX;
    }

    /**
     * @return the top y of the confirm button.
     */
    public float confirmY() {
        return this.confirmY;
    }

    /**
     * @return the width of the confirm button.
     */
    public float confirmWidth() {
        return this.confirmWidth;
    }

    /**
     * @return the height of the confirm button.
     */
    public float confirmHeight() {
        return this.confirmHeight;
    }

    /**
     * @return the left x of the cancel button.
     */
    public float cancelX() {
        return this.cancelX;
    }

    /**
     * @return the top y of the cancel button.
     */
    public float cancelY() {
        return this.cancelY;
    }

    /**
     * @return the width of the cancel button.
     */
    public float cancelWidth() {
        return this.cancelWidth;
    }

    /**
     * @return the height of the cancel button.
     */
    public float cancelHeight() {
        return this.cancelHeight;
    }

    /**
     * @return the left x of the rename button.
     */
    public float renameX() {
        return this.renameX;
    }

    /**
     * @return the top y of the rename button.
     */
    public float renameY() {
        return this.renameY;
    }

    /**
     * @return the width of the rename button.
     */
    public float renameWidth() {
        return this.renameWidth;
    }

    /**
     * @return the height of the rename button.
     */
    public float renameHeight() {
        return this.renameHeight;
    }

    /**
     * @return the left x of the delete button.
     */
    public float deleteX() {
        return this.deleteX;
    }

    /**
     * @return the top y of the delete button.
     */
    public float deleteY() {
        return this.deleteY;
    }

    /**
     * @return the width of the delete button.
     */
    public float deleteWidth() {
        return this.deleteWidth;
    }

    /**
     * @return the height of the delete button.
     */
    public float deleteHeight() {
        return this.deleteHeight;
    }

    /**
     * @param mouseX the mouse x.
     * @param mouseY the mouse y.
     * @return true when the pointer is on the close icon.
     */
    public boolean insideClose(int mouseX, int mouseY) {
        return mouseX >= this.closeX && mouseX <= this.closeX + this.closeSize
                && mouseY >= this.closeY && mouseY <= this.closeY + this.closeSize;
    }

    /**
     * @param mouseX the mouse x.
     * @param mouseY the mouse y.
     * @return true when the pointer is on the confirm button.
     */
    public boolean insideConfirm(int mouseX, int mouseY) {
        return PhiSkew.contains(mouseX, mouseY, this.confirmX, this.confirmY,
                this.confirmWidth, this.confirmHeight);
    }

    /**
     * @param mouseX the mouse x.
     * @param mouseY the mouse y.
     * @return true when the pointer is on the cancel button.
     */
    public boolean insideCancel(int mouseX, int mouseY) {
        return PhiSkew.contains(mouseX, mouseY, this.cancelX, this.cancelY,
                this.cancelWidth, this.cancelHeight);
    }

    /**
     * @param mouseX the mouse x.
     * @param mouseY the mouse y.
     * @return true when the pointer is on the rename button.
     */
    public boolean insideRename(int mouseX, int mouseY) {
        return PhiSkew.contains(mouseX, mouseY, this.renameX, this.renameY,
                this.renameWidth, this.renameHeight);
    }

    /**
     * @param mouseX the mouse x.
     * @param mouseY the mouse y.
     * @return true when the pointer is on the delete button.
     */
    public boolean insideDelete(int mouseX, int mouseY) {
        return PhiSkew.contains(mouseX, mouseY, this.deleteX, this.deleteY,
                this.deleteWidth, this.deleteHeight);
    }

    /**
     * @param mouseY   the mouse y.
     * @param offset   the current scroll offset of the list.
     * @param rowCount the number of rows.
     * @return the index of the row under the pointer (-1 when there is none).
     */
    public int rowIndexAt(int mouseY, float offset, int rowCount) {
        if (mouseY < this.listTop || mouseY > this.listBottom) {
            return -1;
        }
        int index = (int) ((mouseY - this.listTop + offset) / (this.rowHeight + this.rowGap));
        if (index < 0 || index >= rowCount) {
            return -1;
        }
        return index;
    }

    /**
     * The remove icon at the right end of a row uses the same geometry the row is drawn with, so
     * the hit test and the drawn icon always agree.
     *
     * @param index  the index of the row.
     * @param offset the current scroll offset of the list.
     * @param uiScale the design scale factor of the interface.
     * @return the left x of the icon.
     */
    public float removeIconLeft(int index, float offset, float uiScale) {
        float rowStride = this.rowHeight + this.rowGap;
        float rowY = this.listTop + index * rowStride - offset;
        float rowX = PhiSkew.leftEdgeAt(this.x, this.y, this.height, rowY + this.rowHeight)
                + this.padding;
        float rowWidth = this.width - this.padding * 2.0F;
        float removeSize = PhiMetrics.PLAYLIST_REMOVE_SIZE * uiScale;
        float centerY = rowY + this.rowHeight * 0.5F;
        float removeCenterX = PhiSkew.rightEdgeAt(rowX, rowWidth, rowY, this.rowHeight, centerY)
                - this.padding * 0.8F - removeSize * 0.5F;
        return removeCenterX - removeSize * 0.5F;
    }

    /**
     * @param index  the index of the row.
     * @param offset the current scroll offset of the list.
     * @param uiScale the design scale factor of the interface.
     * @return the top y of the remove icon.
     */
    public float removeIconTop(int index, float offset, float uiScale) {
        float rowStride = this.rowHeight + this.rowGap;
        float rowY = this.listTop + index * rowStride - offset;
        float removeSize = PhiMetrics.PLAYLIST_REMOVE_SIZE * uiScale;
        return rowY + this.rowHeight * 0.5F - removeSize * 0.5F;
    }
}
