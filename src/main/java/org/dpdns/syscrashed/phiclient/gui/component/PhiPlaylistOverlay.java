package org.dpdns.syscrashed.phiclient.gui.component;

import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.component.overlay.PlaylistHitTest;
import org.dpdns.syscrashed.phiclient.gui.component.overlay.PlaylistModeState;
import org.dpdns.syscrashed.phiclient.gui.component.overlay.PlaylistRowRenderer;
import org.dpdns.syscrashed.phiclient.gui.component.overlay.PlaylistRowRenderer.Row;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.music.PhiTrack;

/**
 * The playlist dialog of the music page (package {@code org.dpdns.syscrashed.phiclient.gui.component}).
 *
 * <p>One modal, self-adaptive parallelogram panel that floats above every other element of the hub.
 * Three modes share one shell:</p>
 * <ul>
 *   <li><b>CREATE</b> - a name field, a checklist of every library track (all unchecked by default)
 *       and a confirm / cancel row. The name is applied only when the confirm button is pressed.</li>
 *   <li><b>ADD</b> - the list of the existing playlists with a single selection; the confirm button
 *       adds the pending track to the selected playlist. Cancel / the close icon change nothing.</li>
 *   <li><b>MANAGE</b> - a rename field with its own confirm button, the member list (each row removes
 *       itself) and a delete-playlist button at the bottom (confirmed elsewhere).</li>
 * </ul>
 *
 * <p>The title row carries only the close icon (pinned to the slanted right edge); there is no delete
 * key in the title row. The rows scroll along the diagonal of the panel, exactly like the change log:
 * their x anchor is measured at the un-scrolled row position and slides {@link PhiSkew#SLOPE} pixels
 * right per scrolled pixel. Every interactive element uses the shared {@link PhiSheen} hover template
 * with one shape family for both hover and click.</p>
 */
public class PhiPlaylistOverlay extends PhiComponent implements PhiScrollable {

    /** The actions the dialog offers to the music page. */
    public interface Listener {

        /** Closes the dialog without applying anything. */
        void onClose();

        /**
         * Creates a playlist with the given name and member track ids (CREATE mode, confirm only).
         *
         * @param name     the entered name.
         * @param trackIds the checked track identifiers.
         */
        void onCreate(String name, List<String> trackIds);

        /**
         * Adds the pending track to the selected playlist (ADD mode, confirm only).
         *
         * @param playlistName the selected playlist name.
         * @param trackId      the track to add.
         */
        void onAddToPlaylist(String playlistName, String trackId);

        /**
         * Renames the managed playlist (MANAGE mode, confirm only).
         *
         * @param oldName the current name.
         * @param newName the new name.
         */
        void onRename(String oldName, String newName);

        /** Deletes the managed playlist (MANAGE mode; the caller confirms first). */
        void onDeletePlaylist(String name);

        /**
         * Removes a member from the managed playlist (MANAGE mode).
         *
         * @param playlistName the playlist name.
         * @param trackId      the member to remove.
         */
        void onRemoveFromPlaylist(String playlistName, String trackId);
    }

    private final float uiScale;

    /** The mode of the dialog and the fields that only exist in one of them. */
    private final PlaylistModeState state;

    /** The geometry of the dialog and the hit tests. */
    private final PlaylistHitTest hitTest;

    /** The rows of the list. */
    private final PlaylistRowRenderer rowRenderer;

    private Listener listener;

    private final PhiSheen confirmSheen = new PhiSheen();
    private final PhiSheen cancelSheen = new PhiSheen();
    private final PhiSheen renameSheen = new PhiSheen();
    private final PhiSheen deleteSheen = new PhiSheen();

    private float confirmHover;
    private float cancelHover;
    private float renameHover;
    private float deleteHover;
    private float closeHover;

    private long lastFrame = System.currentTimeMillis();

    /**
     * @param x       the left x of the dialog bounding box.
     * @param y       the top y of the dialog bounding box.
     * @param width   the width of the dialog bounding box.
     * @param height  the height of the dialog bounding box.
     * @param uiScale the design scale factor of the interface.
     */
    public PhiPlaylistOverlay(float x, float y, float width, float height, float uiScale) {
        super(x, y, width, height);
        this.uiScale = uiScale;

        this.state = new PlaylistModeState(uiScale);
        this.hitTest = new PlaylistHitTest(x, y, width, height);
        this.rowRenderer = new PlaylistRowRenderer(uiScale);
    }

    /**
     * @param listener the action callback.
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * Shows the create mode: a name field and a checklist of every library track.
     *
     * @param allTracks the full library (every track, in sort order).
     */
    public void showCreate(List<PhiTrack> allTracks) {
        this.state.setMode(PlaylistModeState.Mode.CREATE);
        this.state.setPlaylistName("");
        this.state.nameField().setText("");
        this.state.scrollState().reset();
        this.state.rows().clear();
        if (allTracks != null) {
            for (PhiTrack track : allTracks) {
                Row row = new Row();
                row.trackId = track.getId();
                row.title = track.getTitle();
                row.checked = false;
                this.state.rows().add(row);
            }
        }
    }

    /**
     * Shows the add mode: the list of the target playlists.
     *
     * @param playlistNames the available playlist names.
     * @param trackId       the track the confirm adds.
     */
    public void showAdd(List<String> playlistNames, String trackId) {
        this.state.setMode(PlaylistModeState.Mode.ADD);
        this.state.setPlaylistName("");
        this.state.setPickTrackId(trackId);
        this.state.setSelectedPlaylistName("");
        this.state.nameField().setText("");
        this.state.scrollState().reset();
        this.state.rows().clear();
        if (playlistNames != null) {
            for (String target : playlistNames) {
                Row row = new Row();
                row.playlistName = target;
                row.title = target;
                this.state.rows().add(row);
            }
        }
    }

    /**
     * Shows the manage mode for a playlist.
     *
     * @param name    the playlist name.
     * @param members the current members (may be empty).
     */
    public void showManage(String name, List<PhiTrack> members) {
        this.state.setMode(PlaylistModeState.Mode.MANAGE);
        this.state.setPlaylistName(name);
        this.state.nameField().setText(this.state.playlistName());
        this.state.scrollState().reset();
        this.state.rows().clear();
        if (members != null) {
            for (PhiTrack track : members) {
                Row row = new Row();
                row.trackId = track.getId();
                row.title = track.getTitle();
                this.state.rows().add(row);
            }
        }
    }

    /**
     * Rebuilds the member rows (MANAGE mode, after a remove).
     *
     * @param members the current members.
     */
    public void rebuildMembers(List<PhiTrack> members) {
        this.state.rows().clear();
        if (members != null) {
            for (PhiTrack track : members) {
                Row row = new Row();
                row.trackId = track.getId();
                row.title = track.getTitle();
                this.state.rows().add(row);
            }
        }
    }

    /**
     * @return the mode of the dialog.
     */
    public PlaylistModeState.Mode getMode() {
        return this.state.mode();
    }

    /**
     * @return the name field text of the dialog (read by the owner when confirming).
     */
    public String getNameText() {
        return this.state.nameField().getText();
    }

    /**
     * @return the selected playlist name (ADD mode; empty when nothing is selected).
     */
    public String getSelectedPlaylistName() {
        return this.state.selectedPlaylistName();
    }

    @Override
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        if (!isInside(mouseX, mouseY)) {
            return false;
        }
        // One wheel notch glides a fixed two rows with a CubicOut ease, so the movement is smooth
        // and predictable and every row can be selected. The step uses the row height of the mode.
        float rowH = (this.state.mode() == PlaylistModeState.Mode.MANAGE
                ? PhiMetrics.MANAGE_ROW_HEIGHT : PhiMetrics.SONG_ROW_HEIGHT) * this.uiScale;
        float step = notches * PhiMetrics.WHEEL_ROWS_PER_NOTCH
                * (rowH + PhiMetrics.SONG_ROW_SPACING * this.uiScale);
        this.state.scrollState().wheelStep(step);
        return true;
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;

        float radius = PhiMetrics.CORNER_RADIUS * this.uiScale;
        float titleSize = PhiMetrics.FONT_TITLE * this.uiScale;
        float bodySize = PhiMetrics.FONT_BODY * this.uiScale;
        float buttonRadius = PhiMetrics.NAV_ITEM_RADIUS * this.uiScale;
        PlaylistModeState.Mode mode = this.state.mode();

        // The geometry of the current mode: the two slanted edges, the name field, the row list and
        // the action buttons. They are derived from the rectangle of the dialog, so the drawn
        // content and the hit tests always share one geometry.
        this.hitTest.layout(mode, this.uiScale, titleSize,
                nvg.textWidth(PhiI18n.get("music.confirm.yes"), bodySize, Fonts.REGULAR),
                nvg.textWidth(PhiI18n.get("music.confirm.no"), bodySize, Fonts.REGULAR),
                nvg.textWidth(PhiI18n.get("music.playlist.rename"), bodySize, Fonts.REGULAR),
                nvg.textWidth(PhiI18n.get("music.playlist.delete"), bodySize, Fonts.REGULAR));
        float padding = this.hitTest.padding();

        nvg.drawSkewRect(this.x, this.y, this.width, this.height, radius, PhiTheme.level2());

        // Title row: the title on the left, the close icon pinned to the slanted right edge.
        boolean closeHovered = this.hitTest.insideClose(mouseX, mouseY);
        this.closeHover = PlaylistRowRenderer.approach(this.closeHover, closeHovered, deltaMs);
        PlaylistRowRenderer.drawCross(nvg, this.hitTest.closeX() + this.hitTest.closeSize() * 0.5F,
                this.hitTest.closeY() + this.hitTest.closeSize() * 0.5F,
                this.hitTest.closeSize() * (0.5F + 0.05F * this.closeHover),
                PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), this.closeHover));

        String title = PhiI18n.get(modeTitleKey());
        // The title shares the slanted left line of the dialog: its left end keeps the inset to
        // the edge of the dialog at the height of the text.
        float titleLeft = this.hitTest.edgeLeft(this.hitTest.closeY() + titleSize);
        float titleRight = this.hitTest.closeX() - padding * 0.5F;
        FittedText.draw(nvg, title, titleLeft, this.hitTest.closeY(),
                Math.max(0.0F, titleRight - titleLeft), PhiTheme.textPrimary(), titleSize, Fonts.REGULAR);

        // Name field (CREATE) and the rename field (MANAGE).
        if (mode == PlaylistModeState.Mode.CREATE || mode == PlaylistModeState.Mode.MANAGE) {
            this.state.nameField().setX(this.hitTest.fieldX());
            this.state.nameField().setY(this.hitTest.fieldY());
            this.state.nameField().setWidth(this.hitTest.fieldWidth());
            this.state.nameField().setHeight(this.hitTest.fieldHeight());
            this.state.nameField().draw(nvg, mouseX, mouseY, partialTicks);
        }

        // The row list, clipped to the panel. The rows use the same metrics as the library list of
        // the music page, so both lists share one relaxed rhythm.
        float rowStride = this.hitTest.rowHeight() + this.hitTest.rowGap();
        this.state.scrollState().setContentSize(
                Math.max(0.0F, this.state.rows().size() * rowStride - this.hitTest.rowGap()),
                Math.max(0.0F, this.hitTest.listBottom() - this.hitTest.listTop()));
        this.state.scrollState().update(deltaMs);

        float offset = this.state.scrollState().getOffset();

        // The rows follow the slanted left edge and scroll along the diagonal, like the change log.
        // A scissor rectangle is axis aligned, so the slanted band is clipped by its bounding box:
        // a row leans to the right on the top and to the left on the bottom, so the box has to
        // reach SLOPE * rowHeight beyond the band on the slanted sides.
        float clipLeft = PhiSkew.leftEdgeAt(this.x, this.y, this.height, this.hitTest.listBottom())
                + padding - 1.0F;
        float clipRight = PhiSkew.rightEdgeAt(this.x, this.width, this.y, this.height,
                this.hitTest.listTop()) + PhiSkew.offset(this.hitTest.rowHeight()) - padding + 1.0F;
        nvg.save();
        nvg.scissor(clipLeft, this.hitTest.listTop(), clipRight - clipLeft,
                Math.max(0.0F, this.hitTest.listBottom() - this.hitTest.listTop()));

        if (this.state.rows().isEmpty()) {
            String empty = PhiI18n.get(mode == PlaylistModeState.Mode.ADD ? "music.playlist.empty"
                    : "music.playlist.tracks.empty");
            nvg.drawTextCentered(empty, this.x + this.width * 0.5F + PhiSkew.offset(this.height) * 0.5F,
                    this.hitTest.listTop()
                            + (this.hitTest.listBottom() - this.hitTest.listTop()) * 0.4F,
                    PhiTheme.textSecondary(), bodySize, Fonts.REGULAR);
        } else {
            for (int i = 0; i < this.state.rows().size(); i++) {
                float rowY = this.hitTest.listTop() + i * rowStride - offset;
                if (rowY + this.hitTest.rowHeight() < this.hitTest.listTop()
                        || rowY > this.hitTest.listBottom()) {
                    continue;
                }
                // The row is inscribed into the slanted band of the dialog: its bottom left corner
                // keeps the inset to the left edge and its top right corner the inset to the right
                // edge, so the right end is no closer to the border than the left end. The anchor
                // follows the scrolled row, so the rows travel along the diagonal.
                float anchorX = PhiSkew.leftEdgeAt(this.x, this.y, this.height,
                        rowY + this.hitTest.rowHeight()) + padding;
                this.rowRenderer.drawRow(nvg, this.state.rows().get(i), mode,
                        this.state.selectedPlaylistName(), anchorX, rowY, this.hitTest.rowHeight(),
                        this.width, bodySize, mouseX, mouseY, deltaMs);
            }
        }

        nvg.restore();

        // Action buttons.
        updateButtonHover(mouseX, mouseY, deltaMs);
        if (mode == PlaylistModeState.Mode.CREATE || mode == PlaylistModeState.Mode.ADD) {
            PlaylistRowRenderer.drawButton(nvg, PhiI18n.get("music.confirm.no"),
                    this.hitTest.cancelX(), this.hitTest.cancelY(), this.hitTest.cancelWidth(),
                    this.hitTest.cancelHeight(), buttonRadius, bodySize, padding,
                    this.cancelHover, this.cancelSheen, false,
                    PhiTheme.textSecondary(), PhiTheme.textPrimary());
            PlaylistRowRenderer.drawButton(nvg, PhiI18n.get("music.confirm.yes"),
                    this.hitTest.confirmX(), this.hitTest.confirmY(), this.hitTest.confirmWidth(),
                    this.hitTest.confirmHeight(), buttonRadius, bodySize, padding,
                    this.confirmHover, this.confirmSheen, true,
                    PhiTheme.accent(), PhiTheme.accent());
        } else if (mode == PlaylistModeState.Mode.MANAGE) {
            PlaylistRowRenderer.drawButton(nvg, PhiI18n.get("music.playlist.rename"),
                    this.hitTest.renameX(), this.hitTest.renameY(), this.hitTest.renameWidth(),
                    this.hitTest.renameHeight(), buttonRadius, bodySize, padding,
                    this.renameHover, this.renameSheen, false,
                    PhiTheme.textSecondary(), PhiTheme.textPrimary());
            PlaylistRowRenderer.drawButton(nvg, PhiI18n.get("music.playlist.delete"),
                    this.hitTest.deleteX(), this.hitTest.deleteY(), this.hitTest.deleteWidth(),
                    this.hitTest.deleteHeight(), buttonRadius, bodySize, padding,
                    this.deleteHover, this.deleteSheen, false,
                    PhiTheme.textSecondary(), PhiTheme.danger());
        }
    }

    /**
     * @return the i18n key of the dialog title of the current mode.
     */
    private String modeTitleKey() {
        switch (this.state.mode()) {
            case ADD:
                return "music.playlist.add";
            case MANAGE:
                return "music.playlist.manage";
            case CREATE:
            default:
                return "music.playlist.new";
        }
    }



    /**
     * Updates the hover state of the action buttons (after their geometry was computed).
     */
    private void updateButtonHover(int mouseX, int mouseY, float deltaMs) {
        if (this.state.mode() == PlaylistModeState.Mode.CREATE
                || this.state.mode() == PlaylistModeState.Mode.ADD) {
            boolean confirmHovered = this.hitTest.insideConfirm(mouseX, mouseY);
            boolean cancelHovered = this.hitTest.insideCancel(mouseX, mouseY);
            this.confirmHover = PlaylistRowRenderer.approach(this.confirmHover, confirmHovered, deltaMs);
            this.cancelHover = PlaylistRowRenderer.approach(this.cancelHover, cancelHovered, deltaMs);
            this.confirmSheen.update(confirmHovered);
            this.cancelSheen.update(cancelHovered);
        } else if (this.state.mode() == PlaylistModeState.Mode.MANAGE) {
            boolean renameHovered = this.hitTest.insideRename(mouseX, mouseY);
            boolean deleteHovered = this.hitTest.insideDelete(mouseX, mouseY);
            this.renameHover = PlaylistRowRenderer.approach(this.renameHover, renameHovered, deltaMs);
            this.deleteHover = PlaylistRowRenderer.approach(this.deleteHover, deleteHovered, deltaMs);
            this.renameSheen.update(renameHovered);
            this.deleteSheen.update(deleteHovered);
        }
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || this.listener == null) {
            return;
        }

        if (!isInside(mouseX, mouseY)) {
            this.listener.onClose();
            return;
        }

        // Close icon.
        if (this.hitTest.insideClose(mouseX, mouseY)) {
            this.listener.onClose();
            return;
        }

        // Forward to the name field (focus handling).
        this.state.nameField().mouseClicked(mouseX, mouseY, mouseButton);

        // Action buttons.
        PlaylistModeState.Mode mode = this.state.mode();
        if (mode == PlaylistModeState.Mode.CREATE || mode == PlaylistModeState.Mode.ADD) {
            if (this.hitTest.insideConfirm(mouseX, mouseY)) {
                this.confirmSheen.restart();
                onConfirm();
                return;
            }
            if (this.hitTest.insideCancel(mouseX, mouseY)) {
                this.cancelSheen.restart();
                this.listener.onClose();
                return;
            }
        } else if (mode == PlaylistModeState.Mode.MANAGE) {
            if (this.hitTest.insideRename(mouseX, mouseY)) {
                this.renameSheen.restart();
                if (this.listener != null) {
                    this.listener.onRename(this.state.playlistName(), this.state.nameField().getText());
                }
                return;
            }
            if (this.hitTest.insideDelete(mouseX, mouseY)) {
                this.deleteSheen.restart();
                this.listener.onDeletePlaylist(this.state.playlistName());
                return;
            }
        }

        // Rows.
        float offset = this.state.scrollState().getOffset();
        int index = this.hitTest.rowIndexAt(mouseY, offset, this.state.rows().size());
        if (index < 0) {
            return;
        }
        Row row = this.state.rows().get(index);

        if (mode == PlaylistModeState.Mode.CREATE) {
            row.checked = !row.checked;
            return;
        }
        if (mode == PlaylistModeState.Mode.ADD) {
            this.state.setSelectedPlaylistName(row.playlistName);
            return;
        }
        if (mode == PlaylistModeState.Mode.MANAGE) {
            // The remove icon at the right end of the row - the same geometry the row is drawn with.
            float removeSize = PhiMetrics.PLAYLIST_REMOVE_SIZE * this.uiScale;
            if (PlaylistRowRenderer.insideBox(mouseX, mouseY,
                    this.hitTest.removeIconLeft(index, offset, this.uiScale),
                    this.hitTest.removeIconTop(index, offset, this.uiScale),
                    removeSize)) {
                this.listener.onRemoveFromPlaylist(this.state.playlistName(), row.trackId);
            }
        }
    }

    /**
     * Applies the confirm action of the current mode (CREATE / ADD).
     */
    private void onConfirm() {
        if (this.listener == null) {
            return;
        }
        if (this.state.mode() == PlaylistModeState.Mode.CREATE) {
            List<String> checked = new ArrayList<String>();
            for (Row row : this.state.rows()) {
                if (row.checked) {
                    checked.add(row.trackId);
                }
            }
            this.listener.onCreate(this.state.nameField().getText(), checked);
            return;
        }
        if (this.state.mode() == PlaylistModeState.Mode.ADD) {
            this.listener.onAddToPlaylist(this.state.selectedPlaylistName(), this.state.pickTrackId());
        }
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        if (keyCode == org.lwjgl.input.Keyboard.KEY_ESCAPE) {
            if (this.listener != null) {
                this.listener.onClose();
            }
            return;
        }
        this.state.nameField().keyTyped(typedChar, keyCode);
    }
}
