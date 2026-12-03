package org.dpdns.syscrashed.phiclient.gui.component;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicManager;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicPlayer;

/**
 * The music control area of the home page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.component}).
 *
 * <p>The area shows the album cover, the title and the artist of the current track, the transport
 * buttons (previous, play / pause, next), the progress bar with the time of the track and the number of
 * tracks of the playlist. All elements use the global shape of the interface.</p>
 *
 * <p><b>Layout rule</b> (the same rule the Soar client uses): the area owns exactly one content
 * column (see {@link PhiCard}). The cover sits at the left edge of the column, the title and the artist
 * behind it, the transport buttons and the button of the repository at the right edge. The three
 * transport buttons are placed symmetrically around their centre and the progress bar runs between the
 * two time labels, so the whole area reads as one grid.</p>
 *
 * <p>The playback is real: the player reads the audio files of the folder {@code PhiClient/music} inside
 * the game directory (see {@link PhiMusicPlayer}). If the folder is empty, the area shows the path of
 * the folder instead of a fake track.</p>
 *
 * <p>The area is the home page's arrangement of the shared {@link PhiTransportBar}; the music page
 * shows the same transport in its own arrangement.</p>
 */
public class PhiMusicControl extends PhiComponent {

    private final float uiScale;

    /** The shared playback engine (the hub keeps playing after the GUI closes). */
    private final PhiMusicPlayer player = PhiMusicManager.get().getPlayer();

    /** The shared transport bar in the arrangement of the home page. */
    private final PhiTransportBar transportBar;

    /**
     * @param x       the left x of the bounding box.
     * @param y       the top y of the bounding box.
     * @param width   the width of the bounding box.
     * @param height  the height of the bounding box.
     * @param uiScale the design scale factor of the interface.
     */
    public PhiMusicControl(float x, float y, float width, float height, float uiScale) {
        super(x, y, width, height);

        this.uiScale = uiScale;

        this.transportBar = new PhiTransportBar(x, y, width, height, uiScale, PhiTransportBar.Preset.HOME,
                this.player, new TransportListener(), 0.0F);
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        float radius = PhiMetrics.CORNER_RADIUS * this.uiScale;

        nvg.drawSkewRect(this.x, this.y, this.width, this.height, radius, PhiTheme.level2());

        this.transportBar.drawContent(nvg);
        this.transportBar.drawButtons(nvg, mouseX, mouseY, partialTicks);
        this.transportBar.progressBar().draw(nvg, mouseX, mouseY, partialTicks);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        this.transportBar.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        this.transportBar.mouseReleased(mouseX, mouseY, mouseButton);
        super.mouseReleased(mouseX, mouseY, mouseButton);
    }

    /**
     * Feeds the transport bar with the shared player and routes the actions back to it.
     */
    private final class TransportListener implements PhiTransportBar.Listener {

        @Override
        public String title() {
            return PhiMusicControl.this.player.getTitle();
        }

        @Override
        public String artist() {
            return PhiMusicControl.this.player.getArtist();
        }

        @Override
        public int trackCount() {
            return PhiMusicControl.this.player.getTrackCount();
        }

        @Override
        public void onPrevious() {
            PhiMusicControl.this.player.previous();
        }

        @Override
        public void onToggle() {
            PhiMusicControl.this.player.toggle();
        }

        @Override
        public void onNext() {
            PhiMusicControl.this.player.next();
        }

        @Override
        public void onSeek(float ratio) {
            PhiMusicControl.this.player.seek(ratio);
        }
    }
}
