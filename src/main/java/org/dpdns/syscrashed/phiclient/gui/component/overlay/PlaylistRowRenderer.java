package org.dpdns.syscrashed.phiclient.gui.component.overlay;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiCrossIcon;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.HoverTint;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;

/**
 * The rows of the playlist dialog
 * (package {@code org.dpdns.syscrashed.phiclient.gui.component.overlay}).
 *
 * <p>One row of the list is interpreted according to the mode of the dialog: a checklist in CREATE,
 * a plain selectable row in ADD and a member row with a remove icon in MANAGE. The renderer draws
 * the row and the small shapes of the dialog (the checkbox, the buttons and the cross); the state
 * of the row itself lives in {@link Row}.</p>
 */
public final class PlaylistRowRenderer {

    /** Reused vector cross for the close and remove controls. */
    private static final PhiCrossIcon CROSS_ICON = new PhiCrossIcon();

    /** One row of the list, interpreted according to the mode. */
    public static final class Row {

        /** The title of the row (the track title or the playlist name). */
        public String title = "";

        /** The id of the track the row stands for. */
        public String trackId = "";

        /** The name of the playlist the row stands for (ADD mode). */
        public String playlistName = "";

        /** True when the row is checked (CREATE mode). */
        public boolean checked;

        /** The current hover amount of the row. */
        public float hoverAmount;

        /** The current hover amount of the remove icon (MANAGE mode). */
        public float removeHover;

        /** The hover sheen of the row. */
        public final PhiSheen sheen = new PhiSheen();
    }

    /** The design scale factor of the interface. */
    private final float uiScale;

    /**
     * @param uiScale the design scale factor of the interface.
     */
    public PlaylistRowRenderer(float uiScale) {
        this.uiScale = uiScale;
    }

    /**
     * Draws one row of the list. The row starts at the slanted left edge and runs along the diagonal.
     *
     * @param nvg                  the NanoVG drawing context.
     * @param row                  the row to draw.
     * @param mode                 the mode of the dialog.
     * @param selectedPlaylistName the selected playlist (ADD mode).
     * @param rowX                 the left x of the row.
     * @param rowY                 the top y of the row.
     * @param rowHeight            the height of the row.
     * @param dialogWidth          the width of the dialog.
     * @param bodySize             the font size of the row.
     * @param mouseX               the mouse x.
     * @param mouseY               the mouse y.
     * @param deltaMs              the time since the last frame.
     */
    public void drawRow(NanoVGManager nvg, Row row, PlaylistModeState.Mode mode, String selectedPlaylistName,
                        float rowX, float rowY, float rowHeight, float dialogWidth,
                        float bodySize, int mouseX, int mouseY, float deltaMs) {
        float padding = 16.0F * this.uiScale;
        // The row spans the dialog between its two slanted edges: the width is the width of the
        // dialog minus the two insets, so the right end keeps the same distance to the right edge
        // as the left end keeps to the left edge - at every row and at every scroll position.
        float rowWidth = dialogWidth - padding * 2.0F;
        float radius = PhiMetrics.NAV_ITEM_RADIUS * this.uiScale;

        boolean selected = mode == PlaylistModeState.Mode.ADD
                && row.playlistName.equals(selectedPlaylistName);
        boolean hovered = PhiSkew.contains(mouseX, mouseY, rowX, rowY, rowWidth, rowHeight);
        row.hoverAmount = approach(row.hoverAmount, hovered, deltaMs);
        row.sheen.update(hovered);

        int background = selected ? PhiTheme.level5()
                : PhiTheme.mix(PhiTheme.level3(), PhiTheme.level4(), row.hoverAmount);
        nvg.drawSkewRect(rowX, rowY, rowWidth, rowHeight, radius, background);
        row.sheen.drawSkew(nvg, rowX, rowY, rowWidth, rowHeight, radius,
                row.hoverAmount, PhiTheme.sheen());

        int textColor = selected ? PhiTheme.accent()
                : PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), row.hoverAmount);
        float textY = rowY + (rowHeight - bodySize) * 0.5F;
        // Every element of the row follows the slanted edges of the row, so nothing can leave it.
        float textLeft = PhiSkew.leftEdgeAt(rowX, rowY, rowHeight, textY) + padding * 0.6F;

        if (mode == PlaylistModeState.Mode.CREATE) {
            float checkSize = PhiMetrics.PLAYLIST_CHECK_SIZE * this.uiScale;
            float checkY = rowY + (rowHeight - checkSize) * 0.5F;
            float checkX = PhiSkew.leftEdgeAt(rowX, rowY, rowHeight, checkY) + padding * 0.6F;
            drawCheckbox(nvg, checkX, checkY, checkSize, row.checked, textColor);
            float checkRight = checkX + checkSize;
            // The text ends before the slanted right edge of the row, not before its lower corner.
            float textRight = PhiSkew.rightEdgeAt(rowX, rowWidth, rowY, rowHeight, textY)
                    - padding * 0.6F;
            FittedText.draw(nvg, row.title, checkRight + padding * 0.6F, textY,
                    Math.max(0.0F, textRight - (checkRight + padding * 0.6F)),
                    textColor, bodySize, Fonts.REGULAR);
            return;
        }

        if (mode == PlaylistModeState.Mode.MANAGE) {
            float removeSize = PhiMetrics.PLAYLIST_REMOVE_SIZE * this.uiScale;
            float centerY = rowY + rowHeight * 0.5F;
            float removeCenterX = PhiSkew.rightEdgeAt(rowX, rowWidth, rowY, rowHeight,
                    centerY) - padding * 0.8F - removeSize * 0.5F;
            boolean removeHovered = insideBox(mouseX, mouseY,
                    removeCenterX - removeSize * 0.5F, centerY - removeSize * 0.5F, removeSize);
            row.removeHover = approach(row.removeHover, removeHovered, deltaMs);
            // A trash can instead of a cross: it is the same icon the song rows of the library use.
            PhiIcons.DELETE.drawScaled(nvg, removeCenterX, centerY, removeSize,
                    PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.danger(), row.removeHover),
                    1.0F + 0.10F * row.removeHover);
            float textRight = removeCenterX - removeSize * 0.5F - padding * 0.6F;
            FittedText.draw(nvg, row.title, textLeft, textY,
                    Math.max(0.0F, textRight - textLeft),
                    textColor, bodySize, Fonts.REGULAR);
            return;
        }

        // ADD: a plain selectable row.
        float addTextRight = PhiSkew.rightEdgeAt(rowX, rowWidth, rowY, rowHeight, textY)
                - padding * 0.6F;
        FittedText.draw(nvg, row.title, textLeft, textY,
                Math.max(0.0F, addTextRight - textLeft),
                textColor, bodySize, Fonts.REGULAR);
    }

    /**
     * Draws a checkbox (an upright rounded square with a check mark when selected).
     *
     * @param nvg     the NanoVG drawing context.
     * @param x       the left x of the checkbox.
     * @param y       the top y of the checkbox.
     * @param size    the edge length of the checkbox.
     * @param checked true when the checkbox is checked.
     * @param color   the color of the outline.
     */
    public static void drawCheckbox(NanoVGManager nvg, float x, float y, float size, boolean checked,
                                    int color) {
        float radius = size * 0.25F;
        if (checked) {
            nvg.drawRoundedRect(x, y, size, size, radius, PhiTheme.accent());
            float w = nvg.resolveStrokeWidth(size * 0.13F);
            nvg.drawLine(x + size * 0.24F, y + size * 0.52F, x + size * 0.42F, y + size * 0.70F,
                    PhiTheme.textPrimary(), w);
            nvg.drawLine(x + size * 0.42F, y + size * 0.70F, x + size * 0.78F, y + size * 0.30F,
                    PhiTheme.textPrimary(), w);
        } else {
            nvg.drawRoundedRectOutline(x, y, size, size, radius,
                    nvg.resolveStrokeWidth(size * 0.10F), color);
        }
    }

    /**
     * Draws a button with the shared sheen hover template.
     *
     * @param nvg            the NanoVG drawing context.
     * @param label          the label of the button.
     * @param bx             the left x of the button.
     * @param by             the top y of the button.
     * @param bw             the width of the button.
     * @param bh             the height of the button.
     * @param radius         the corner radius of the button.
     * @param bodySize       the font size of the label.
     * @param padding        the inset of the label.
     * @param hover          the current hover amount of the button.
     * @param sheen          the hover sheen of the button.
     * @param primary        true for the primary button.
     * @param textColor      the color of the label.
     * @param textHoverColor the color of the hovered label.
     */
    public static void drawButton(NanoVGManager nvg, String label, float bx, float by, float bw, float bh,
                                  float radius, float bodySize, float padding, float hover,
                                  PhiSheen sheen, boolean primary, int textColor, int textHoverColor) {
        int base = primary ? PhiTheme.level4() : PhiTheme.level3();
        int hovered = primary ? PhiTheme.level5() : PhiTheme.level4();
        nvg.drawSkewRect(bx, by, bw, bh, radius, PhiTheme.mix(base, hovered, hover));
        sheen.drawSkew(nvg, bx, by, bw, bh, radius, hover, PhiTheme.sheen());
        nvg.drawText(label, PhiSkew.contentLeft(bx, bh, padding * 0.7F),
                by + (bh - bodySize) * 0.5F, PhiTheme.mix(textColor, textHoverColor, hover),
                bodySize, Fonts.REGULAR);
    }

    /**
     * Draws a small cross (the close / remove icon).
     *
     * @param nvg     the NanoVG drawing context.
     * @param centerX the centre x of the cross.
     * @param centerY the centre y of the cross.
     * @param half    the half length of the cross.
     * @param color   the color of the cross.
     */
    public static void drawCross(NanoVGManager nvg, float centerX, float centerY, float half, int color) {
        CROSS_ICON.draw(nvg, centerX, centerY, half * 2.0F, color);
    }

    /**
     * Moves a hover amount toward its target (120 ms in, 420 ms out).
     *
     * @param current the current amount.
     * @param hovered true when the element is hovered.
     * @param deltaMs the time since the last frame.
     * @return the new amount.
     */
    public static float approach(float current, boolean hovered, float deltaMs) {
        return HoverTint.approach(current, hovered, deltaMs);
    }

    /**
     * @param pointX the x of the point.
     * @param pointY the y of the point.
     * @param boxX   the left x of the box.
     * @param boxY   the top y of the box.
     * @param size   the edge length of the box.
     * @return true when the point is inside the box.
     */
    public static boolean insideBox(float pointX, float pointY, float boxX, float boxY, float size) {
        return pointX >= boxX && pointX <= boxX + size && pointY >= boxY && pointY <= boxY + size;
    }
}
