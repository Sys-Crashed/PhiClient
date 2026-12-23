package org.dpdns.syscrashed.phiclient.gui.screen.category.music;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.dpdns.syscrashed.phiclient.gui.component.PhiSongCard;
import org.dpdns.syscrashed.phiclient.gui.component.PhiSongList;
import org.dpdns.syscrashed.phiclient.management.music.LibraryView;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicLibrary;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicManager;
import org.dpdns.syscrashed.phiclient.management.music.PhiTrack;

/**
 * The state of the song list of the music page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.music}).
 *
 * <p>The page shows the tracks of the current view, filtered by the text of the search field. The
 * rows are widgets, so they are rebuilt only when the visible list really changes: the mapper keeps
 * a signature of the visible track ids and compares it with the one of the last pass.</p>
 *
 * <p>The mapper also syncs the live state of the player into the rows (the favourite flag and the
 * playing flag), so the page does not have to walk the list itself.</p>
 */
public final class MusicStateMapper {

    private final PhiMusicManager manager;

    /** The current search filter. */
    private String searchText = "";

    /** The cache key of the visible track list (the cards rebuild only when it changes). */
    private String cardsSignature;

    /** The cached rows, keyed by the track id. */
    private final List<PhiSongCard> cards = new ArrayList<PhiSongCard>();

    /** The list the rows belong to (the rows are its cards). */
    private PhiSongList songList;

    /** The design scale factor of the interface. */
    private float uiScale = 1.0F;

    /** The listener that receives the actions of a row. */
    private PhiSongCard.ActionListener actionListener;

    /**
     * @param manager the music facade.
     */
    public MusicStateMapper(PhiMusicManager manager) {
        this.manager = manager;
    }

    /**
     * @param songList the list the rows belong to.
     * @param uiScale  the design scale factor of the interface.
     */
    public void bind(PhiSongList songList, float uiScale) {
        if (this.songList != songList || Float.floatToIntBits(this.uiScale)
                != Float.floatToIntBits(uiScale)) {
            invalidate();
        }
        this.songList = songList;
        this.uiScale = uiScale;
    }

    /**
     * @param actionListener the listener that receives the actions of a row.
     */
    public void setActionListener(PhiSongCard.ActionListener actionListener) {
        if (this.actionListener != actionListener) {
            invalidate();
        }
        this.actionListener = actionListener;
    }

    /**
     * @param text the current search filter.
     */
    public void setSearchText(String text) {
        this.searchText = text != null ? text : "";
    }

    /**
     * @return the current search filter.
     */
    public String searchText() {
        return this.searchText;
    }

    /**
     * @return the rows of the visible list.
     */
    public List<PhiSongCard> cards() {
        return this.cards;
    }

    /**
     * @return true when the visible list is empty.
     */
    public boolean isEmpty() {
        return this.cards.isEmpty();
    }

    /**
     * Forces the rows to be rebuilt in the next pass (the list was replaced by a new layout).
     */
    public void invalidate() {
        this.cardsSignature = null;
    }

    /**
     * Rebuilds the song cards when the view, the filter or the library changed.
     */
    public void rebuildCards() {
        if (this.songList == null) {
            return;
        }

        String current = cacheKey();
        if (current.equals(this.cardsSignature)) {
            return;
        }
        this.cardsSignature = current;

        List<PhiTrack> visible = visibleTracks();
        this.cards.clear();
        float width = this.songList.getWidth();
        for (PhiTrack track : visible) {
            PhiSongCard card = new PhiSongCard(track, this.songList.getX(), 0.0F, width, this.uiScale);
            if (this.actionListener != null) {
                card.setActionListener(this.actionListener);
            }
            this.cards.add(card);
        }
        this.songList.setCards(this.cards);
    }

    private String cacheKey() {
        LibraryView view = this.manager.getView();
        String playlist = this.manager.getPlaylistName();
        return this.manager.getLibrary().getRevision()
                + "\u0000" + (view != null ? view.name() : "")
                + "\u0000" + (playlist != null ? playlist : "")
                + "\u0000" + this.searchText
                + "\u0000" + this.songList.getX()
                + "\u0000" + this.songList.getWidth()
                + "\u0000" + this.uiScale;
    }

    /**
     * Syncs the favorite / playing flags into the rows.
     */
    public void syncCardStates() {
        File currentFile = this.manager.getPlayer().getCurrentTrack();
        String currentId = currentFile != null
                ? PhiMusicLibrary.toId(this.manager.getMusicFolder(), currentFile) : "";
        boolean playing = this.manager.getPlayer().isPlaying();

        for (PhiSongCard card : this.cards) {
            String id = card.getTrack().getId();
            card.setFavorite(this.manager.isFavorite(id));
            card.setPlaying(playing && id.equals(currentId));
        }
    }

    /**
     * @return the library track of the currently playing file (null when unknown).
     */
    public PhiTrack currentLibraryTrack() {
        File current = this.manager.getPlayer().getCurrentTrack();
        if (current == null) {
            return null;
        }
        return this.manager.getLibrary().getTrack(
                PhiMusicLibrary.toId(this.manager.getMusicFolder(), current));
    }

    /**
     * @return the tracks of the current view filtered by the search text (title or artist).
     */
    private List<PhiTrack> visibleTracks() {
        List<PhiTrack> tracks = this.manager.getTracks();
        String filter = this.searchText.trim().toLowerCase(Locale.ROOT);
        if (filter.isEmpty()) {
            return tracks;
        }
        List<PhiTrack> filtered = new ArrayList<PhiTrack>();
        for (PhiTrack track : tracks) {
            String artist = track.getArtist() != null ? track.getArtist() : "";
            if (track.getTitle().toLowerCase(Locale.ROOT).contains(filter)
                    || artist.toLowerCase(Locale.ROOT).contains(filter)) {
                filtered.add(track);
            }
        }
        return filtered;
    }
}
