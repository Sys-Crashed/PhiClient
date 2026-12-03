package org.dpdns.syscrashed.phiclient.gui.component.overlay;

import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.component.PhiSearchField;
import org.dpdns.syscrashed.phiclient.gui.component.overlay.PlaylistRowRenderer.Row;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiScrollState;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;

/**
 * The state of the playlist dialog
 * (package {@code org.dpdns.syscrashed.phiclient.gui.component.overlay}).
 *
 * <p>The dialog has three modes that share one shell: CREATE (a name field and a checklist of the
 * library tracks), ADD (the list of the target playlists with a single selection) and MANAGE (a
 * rename field and the member list). The mode and the fields that only exist in one of them live
 * here, so the dialog itself only reacts to the state instead of carrying it.</p>
 */
public final class PlaylistModeState {

    /** The mode of the dialog. */
    public enum Mode { CREATE, ADD, MANAGE }

    /** The name field (CREATE) and the rename field (MANAGE). */
    private final PhiSearchField nameField;

    /** The scroll state of the row list. */
    private final PhiScrollState scrollState = new PhiScrollState();

    /** The current mode. */
    private Mode mode = Mode.CREATE;

    /** MANAGE: the name of the playlist the dialog acts on. */
    private String playlistName = "";

    /** ADD: the track that the confirm adds. */
    private String pickTrackId = "";

    /** ADD: the selected playlist name (empty = no selection). */
    private String selectedPlaylistName = "";

    /** The rows of the list. */
    private final List<Row> rows = new ArrayList<Row>();

    /**
     * @param uiScale the design scale factor of the interface.
     */
    public PlaylistModeState(float uiScale) {
        float fieldHeight = 26.0F * uiScale;
        this.nameField = new PhiSearchField(0.0F, 0.0F, 0.0F, fieldHeight, uiScale);
        // It is a plain name field: no search icon and no submit listener - the text is only read
        // when the confirm / rename button is pressed, so return or focus loss never applies it.
        this.nameField.setShowIcon(false);
        this.nameField.setPlaceholder(PhiI18n.get("music.playlist.name_hint"));
    }

    /**
     * @return the name field (CREATE) and the rename field (MANAGE).
     */
    public PhiSearchField nameField() {
        return this.nameField;
    }

    /**
     * @return the scroll state of the row list.
     */
    public PhiScrollState scrollState() {
        return this.scrollState;
    }

    /**
     * @return the current mode.
     */
    public Mode mode() {
        return this.mode;
    }

    /**
     * @param mode the current mode.
     */
    public void setMode(Mode mode) {
        this.mode = mode;
    }

    /**
     * @return the name of the playlist the dialog acts on (MANAGE).
     */
    public String playlistName() {
        return this.playlistName;
    }

    /**
     * @param playlistName the name of the playlist the dialog acts on (MANAGE).
     */
    public void setPlaylistName(String playlistName) {
        this.playlistName = playlistName != null ? playlistName : "";
    }

    /**
     * @return the track that the confirm adds (ADD).
     */
    public String pickTrackId() {
        return this.pickTrackId;
    }

    /**
     * @param pickTrackId the track that the confirm adds (ADD).
     */
    public void setPickTrackId(String pickTrackId) {
        this.pickTrackId = pickTrackId != null ? pickTrackId : "";
    }

    /**
     * @return the selected playlist name (empty = no selection).
     */
    public String selectedPlaylistName() {
        return this.selectedPlaylistName;
    }

    /**
     * @param selectedPlaylistName the selected playlist name (empty = no selection).
     */
    public void setSelectedPlaylistName(String selectedPlaylistName) {
        this.selectedPlaylistName = selectedPlaylistName != null ? selectedPlaylistName : "";
    }

    /**
     * @return the rows of the list.
     */
    public List<Row> rows() {
        return this.rows;
    }
}
