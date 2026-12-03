package org.dpdns.syscrashed.phiclient.gui.screen.category.music;

import org.dpdns.syscrashed.phiclient.gui.component.PhiTransportBar;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicManager;
import org.dpdns.syscrashed.phiclient.management.music.PhiTrack;

/**
 * The commands of the transport bar of the music page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.music}).
 *
 * <p>The transport bar shows the track of the current view and the four actions of the player
 * (previous, play or pause, next and seek). This object routes them to the music facade.</p>
 */
public final class MusicTransportCommands implements PhiTransportBar.Listener {

    /** The music facade. */
    private final PhiMusicManager manager;

    /** The state of the song list (it knows the track of the current view). */
    private final MusicStateMapper stateMapper;

    /**
     * @param manager     the music facade.
     * @param stateMapper the state of the song list.
     */
    public MusicTransportCommands(PhiMusicManager manager, MusicStateMapper stateMapper) {
        this.manager = manager;
        this.stateMapper = stateMapper;
    }

    @Override
    public String title() {
        PhiTrack current = this.stateMapper.currentLibraryTrack();

        return current != null ? current.getTitle() : this.manager.getPlayer().getTitle();
    }

    @Override
    public String artist() {
        PhiTrack current = this.stateMapper.currentLibraryTrack();
        if (current != null && current.getArtist() != null) {
            return current.getArtist();
        }

        return this.manager.getPlayer().getArtist();
    }

    @Override
    public int trackCount() {
        // The music page has no counter in the title row.
        return 0;
    }

    @Override
    public void onPrevious() {
        this.manager.previous();
    }

    @Override
    public void onToggle() {
        this.manager.toggle();
    }

    @Override
    public void onNext() {
        this.manager.next();
    }

    @Override
    public void onSeek(float ratio) {
        this.manager.seek(ratio);
    }
}
