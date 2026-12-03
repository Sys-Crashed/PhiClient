package org.dpdns.syscrashed.phiclient.gui.screen.category.music;

import org.dpdns.syscrashed.phiclient.gui.component.PhiSongCard;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicManager;

/**
 * The commands of the song rows of the music page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.music}).
 *
 * <p>A row offers four actions: play the track, toggle the favorite flag, add the track to a
 * playlist and delete it. This object routes them to the music facade and to the modal layers of
 * the page.</p>
 */
public final class MusicTrackCommands implements PhiSongCard.ActionListener {

    /** The music facade. */
    private final PhiMusicManager manager;

    /** The two modal layers of the page (the add dialog and the confirmation panel). */
    private final MusicOverlayController overlayController;

    /**
     * @param manager           the music facade.
     * @param overlayController the two modal layers of the page.
     */
    public MusicTrackCommands(PhiMusicManager manager, MusicOverlayController overlayController) {
        this.manager = manager;
        this.overlayController = overlayController;
    }

    @Override
    public void onPlay(PhiSongCard card) {
        // Bind the playback queue to the view the card belongs to, then play that track.
        // Playing by the index of the previewed list would keep the queue of the view that was
        // playing before and start its next song instead of the clicked one.
        this.manager.playTrack(card.getTrack().getId());
    }

    @Override
    public void onFavorite(PhiSongCard card) {
        String id = card.getTrack().getId();
        this.manager.setFavorite(id, !this.manager.isFavorite(id));
    }

    @Override
    public void onAddToPlaylist(PhiSongCard card) {
        this.overlayController.openPick(card.getTrack().getId());
    }

    @Override
    public void onDelete(PhiSongCard card) {
        this.overlayController.requestDeleteTrack(card.getTrack().getId(), card.getTrack().getTitle());
    }
}
