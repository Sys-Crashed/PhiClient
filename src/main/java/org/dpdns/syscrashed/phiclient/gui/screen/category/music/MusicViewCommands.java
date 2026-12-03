package org.dpdns.syscrashed.phiclient.gui.screen.category.music;

import org.dpdns.syscrashed.phiclient.gui.component.PhiMusicTabBar;
import org.dpdns.syscrashed.phiclient.management.music.LibraryView;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicManager;

/**
 * The commands of the view tabs of the music page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.music}).
 *
 * <p>The tab bar shows the three views of the library (all tracks, favorites and the playlists) and
 * the two playlist commands. This object routes them to the music facade and to the modal layers
 * of the page.</p>
 */
public final class MusicViewCommands implements PhiMusicTabBar.Listener {

    /** The music facade. */
    private final PhiMusicManager manager;

    /** The two modal layers of the page (the create and the manage dialog). */
    private final MusicOverlayController overlayController;

    /**
     * @param manager           the music facade.
     * @param overlayController the two modal layers of the page.
     */
    public MusicViewCommands(PhiMusicManager manager, MusicOverlayController overlayController) {
        this.manager = manager;
        this.overlayController = overlayController;
    }

    @Override
    public void onSelectAll() {
        this.manager.setView(LibraryView.ALL, "");
    }

    @Override
    public void onSelectFavorite() {
        this.manager.setView(LibraryView.FAVORITE, "");
    }

    @Override
    public void onSelectPlaylist(String name) {
        this.manager.setView(LibraryView.PLAYLIST, name);
    }

    @Override
    public void onCreatePlaylist() {
        // The create dialog applies the name only when its confirm button is pressed.
        this.overlayController.openCreate();
    }

    @Override
    public void onManagePlaylist(String name) {
        this.overlayController.openManage(name);
    }
}
