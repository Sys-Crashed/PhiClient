package org.dpdns.syscrashed.phiclient.gui.screen.category;

import org.dpdns.syscrashed.phiclient.gui.component.PhiConfirmOverlay;
import org.dpdns.syscrashed.phiclient.gui.component.PhiIconButton;
import org.dpdns.syscrashed.phiclient.gui.component.PhiMusicTabBar;
import org.dpdns.syscrashed.phiclient.gui.component.PhiPlaylistOverlay;
import org.dpdns.syscrashed.phiclient.gui.component.PhiProgressBar;
import org.dpdns.syscrashed.phiclient.gui.component.PhiSearchField;
import org.dpdns.syscrashed.phiclient.gui.component.PhiSongList;
import org.dpdns.syscrashed.phiclient.gui.component.PhiTransportBar;
import org.dpdns.syscrashed.phiclient.gui.component.PhiVolumeSlider;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicManager;
import org.dpdns.syscrashed.phiclient.management.music.PlayMode;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.category.music.MusicInputRouter;
import org.dpdns.syscrashed.phiclient.gui.screen.category.music.MusicLayout;
import org.dpdns.syscrashed.phiclient.gui.screen.category.music.MusicOverlayController;
import org.dpdns.syscrashed.phiclient.gui.screen.category.music.MusicRenderer;
import org.dpdns.syscrashed.phiclient.gui.screen.category.music.MusicStateMapper;
import org.dpdns.syscrashed.phiclient.gui.screen.category.music.MusicTrackCommands;
import org.dpdns.syscrashed.phiclient.gui.screen.category.music.MusicTransportCommands;
import org.dpdns.syscrashed.phiclient.gui.screen.category.music.MusicViewCommands;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;

/**
 * The music page of the PhiHub (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category}).
 *
 * <p>The page is the full local music player: a headline with a search field, the view tabs
 * (All / Favorite / the named playlists), the inertia-scrolled song cards and the bottom control bar
 * (current track, transport, seekable progress bar, volume, repeat mode, import and open-folder).
 * All state lives in the {@link PhiMusicManager} singleton - the page only reads snapshots and calls
 * the facade, so the playback continues when the hub closes.</p>
 *
 * <p>Geometry: the whole page shares one content column anchored at the bottom of the hub; the song
 * rows keep their x anchor while scrolling. The cards and the panel are parallelograms; the small
 * controls of the control bar are upright rounded rectangles with axis aligned hit boxes.</p>
 *
 * <p>The playlist overlay (manage / pick) covers the song list but never the control bar; while it is
 * open, it is the only component that receives input.</p>
 */
public class MusicCategory extends PhiCategory {

    private final PhiMusicManager manager = PhiMusicManager.get();

    private PhiSearchField searchField;
    private PhiMusicTabBar tabBar;
    private PhiSongList songList;

    /** The shared transport bar in the arrangement of the music page. */
    private PhiTransportBar transportBar;

    private PhiIconButton previousButton;
    private PhiIconButton playButton;
    private PhiIconButton nextButton;
    private PhiIconButton modeButton;
    private PhiIconButton importButton;
    private PhiIconButton folderButton;
    private PhiProgressBar progressBar;
    private PhiVolumeSlider volumeSlider;

    private PhiIconButton playListButton;

    /** The two modal layers of the page (the playlist dialog and the confirmation panel). */
    private final MusicOverlayController overlayController = new MusicOverlayController(this.manager);

    /** The state of the song list (the filter, the cached rows and the live flags). */
    private final MusicStateMapper stateMapper = new MusicStateMapper(this.manager);

    /** The geometry of the page (computed once per layout pass). */
    private final MusicLayout geometry = new MusicLayout();

    /** The drawing of the parts of the page that are not widgets. */
    private final MusicRenderer renderer = new MusicRenderer(this.manager, this.geometry, this.stateMapper);

    /** The four levels of input of the page. */
    private final MusicInputRouter inputRouter;

    private float uiScale = 1.0F;

    /**
     * Creates the music page.
     */
    public MusicCategory() {
        super("Music", PhiIcons.MUSIC);

        this.stateMapper.setActionListener(new MusicTrackCommands(this.manager, this.overlayController));

        // The page itself is the last level of the input: everything the modal layers did not
        // consume is forwarded to the components of the page.
        this.inputRouter = new MusicInputRouter(this.overlayController, new MusicInputRouter.Page() {
            @Override
            public void pageMouseClicked(int mouseX, int mouseY, int mouseButton) {
                MusicCategory.super.mouseClicked(mouseX, mouseY, mouseButton);
            }

            @Override
            public void pageMouseReleased(int mouseX, int mouseY, int mouseButton) {
                MusicCategory.super.mouseReleased(mouseX, mouseY, mouseButton);
            }

            @Override
            public void pageKeyTyped(char typedChar, int keyCode) {
                MusicCategory.super.keyTyped(typedChar, keyCode);
            }

            @Override
            public boolean pageOnWheel(float notches, int mouseX, int mouseY) {
                return MusicCategory.super.onWheel(notches, mouseX, mouseY);
            }
        });
    }

    @Override
    public void layout(PhiHubLayout layout) {
        clearComponents();

        // The geometry of the page is computed once per layout pass; the widgets and the drawn
        // content read the same numbers.
        this.geometry.update(layout);
        this.uiScale = this.geometry.uiScale();
        float s = this.uiScale;

        // Shared header: the category title on the left, the search field on the right.
        this.searchField = new PhiSearchField(this.geometry.searchX(), this.geometry.searchY(),
                this.geometry.searchWidth(), this.geometry.controlsHeight(), s);
        this.searchField.setPlaceholder(PhiI18n.get("music.search"));
        this.searchField.setText(this.stateMapper.searchText());
        this.searchField.setChangeListener(new PhiSearchField.ChangeListener() {
            @Override
            public void onChanged(String text) {
                MusicCategory.this.stateMapper.setSearchText(text);
            }
        });
        this.components.add(this.searchField);

        // View tabs (their own row, anchored at the bottom of the row).
        this.tabBar = new PhiMusicTabBar(this.geometry.tabX(), this.geometry.tabY(),
                this.geometry.tabWidth(), this.geometry.controlsHeight(), s);
        this.tabBar.setListener(new MusicViewCommands(this.manager, this.overlayController));
        this.components.add(this.tabBar);

        this.playListButton = new PhiIconButton(this.geometry.playButtonX(), this.geometry.tabY(),
                this.geometry.playButtonSize(), this.geometry.playButtonSize(), s, PhiIcons.PLAY_LIST);
        this.playListButton.setAction(new PhiIconButton.Action() {
            @Override
            public void onClicked() {
                MusicCategory.this.manager.playView(MusicCategory.this.manager.getView(),
                        MusicCategory.this.manager.getPlaylistName());
            }
        });
        this.components.add(this.playListButton);

        // Song list: one upright content rectangle. The left x is measured at the TOP of the list
        // (the largest left edge), the right x at the TOP as well - both slanted edges are parallel,
        // so the distance between them is the same at every height. Measuring the right edge at the
        // bottom of the viewport instead would cut the rectangle short by SLOPE * listHeight and
        // push every row away from the right edge of the hub (the rows would no longer line up).
        this.songList = new PhiSongList(this.geometry.listX(), this.geometry.listTop(),
                this.geometry.listWidth(), this.geometry.listHeight(),
                PhiMetrics.SONG_ROW_HEIGHT * s, PhiMetrics.SONG_ROW_SPACING * s);
        this.components.add(this.songList);

        buildControlBar();
        this.stateMapper.bind(this.songList, s);
        this.stateMapper.invalidate();
        this.stateMapper.rebuildCards();

        // The playlist dialog floats above the whole hub, centered on its geometric centre and sized
        // to a fixed share of the hub area (self-adaptive with the window).
        PhiPlaylistOverlay overlay = new PhiPlaylistOverlay(this.geometry.dialogX(), this.geometry.dialogY(),
                this.geometry.dialogWidth(), this.geometry.dialogHeight(), s);

        // The confirmation panel sits in the middle of the hub.
        PhiConfirmOverlay confirmOverlay = new PhiConfirmOverlay(this.geometry.confirmX(),
                this.geometry.confirmY(), this.geometry.confirmWidth(), this.geometry.confirmHeight(), s);

        // The controller owns the state of the two layers and their decisions.
        this.overlayController.bind(overlay, confirmOverlay, s);
    }

    /**
     * Builds the widgets of the bottom control bar.
     */
    private void buildControlBar() {
        float s = this.uiScale;
        float barPad = 14.0F * s;
        float contentRight = PhiSkew.contentRight(this.geometry.barX(), this.geometry.barWidth(), barPad);

        float buttonSize = 26.0F * s;
        float gap = 8.0F * s;
        float upperY = this.geometry.barY() + barPad * 0.6F;

        // Right group: volume slider, repeat mode, import, open folder.
        float volumeWidth = 104.0F * s;
        float rightX = contentRight - buttonSize; // folder is the last
        this.folderButton = new PhiIconButton(rightX, upperY, buttonSize, buttonSize, s, PhiIcons.FOLDER);
        this.folderButton.setAction(new PhiIconButton.Action() {
            @Override
            public void onClicked() {
                MusicCategory.this.manager.openMusicFolder();
            }
        });

        rightX -= buttonSize + gap;
        this.importButton = new PhiIconButton(rightX, upperY, buttonSize, buttonSize, s, PhiIcons.PLUS);
        this.importButton.setAction(new PhiIconButton.Action() {
            @Override
            public void onClicked() {
                MusicCategory.this.manager.importViaDialog();
            }
        });

        rightX -= buttonSize + gap;
        this.modeButton = new PhiIconButton(rightX, upperY, buttonSize, buttonSize, s, PhiIcons.REPEAT);
        this.modeButton.setAction(new PhiIconButton.Action() {
            @Override
            public void onClicked() {
                cyclePlayMode();
            }
        });

        this.volumeSlider = new PhiVolumeSlider(rightX - gap - volumeWidth, upperY, volumeWidth,
                buttonSize, s);
        this.volumeSlider.setVolume(this.manager.getVolumePercent());
        this.volumeSlider.setChangeListener(new PhiVolumeSlider.ChangeListener() {
            @Override
            public void onChanged(int percent) {
                MusicCategory.this.manager.setVolume(percent);
            }
        });

        // The transport: the three buttons, the cover, the texts, the progress bar and the two time
        // labels. The buttons are centred between the track info and the right group.
        float rightGroupLeft = this.volumeSlider.getX() - gap;
        this.transportBar = new PhiTransportBar(this.geometry.barX(), this.geometry.barY(),
                this.geometry.barWidth(), this.geometry.barHeight(), s,
                PhiTransportBar.Preset.MUSIC_PAGE, this.manager.getPlayer(),
                new MusicTransportCommands(this.manager, this.stateMapper), rightGroupLeft);

        this.previousButton = this.transportBar.previousButton();
        this.playButton = this.transportBar.playButton();
        this.nextButton = this.transportBar.nextButton();
        this.progressBar = this.transportBar.progressBar();

        this.components.add(this.previousButton);
        this.components.add(this.playButton);
        this.components.add(this.nextButton);
        this.components.add(this.modeButton);
        this.components.add(this.importButton);
        this.components.add(this.folderButton);
        this.components.add(this.volumeSlider);
        this.components.add(this.progressBar);
    }

    @Override
    public void draw(NanoVGManager nvg, PhiHubLayout layout, int mouseX, int mouseY, float partialTicks) {
        checkImportConflicts();

        // The overlay visibility is a linear time progress; the eased value drives the entrance,
        // the background blur and the exit symmetrically (260 ms, like the hub intro).
        this.overlayController.update();

        // Sync the live state into the widgets.
        this.tabBar.setSelection(this.manager.getView(), this.manager.getPlaylistName());
        this.tabBar.setPlaylists(this.manager.getPlaylists());
        this.volumeSlider.setVolume(this.manager.getVolumePercent());

        this.stateMapper.rebuildCards();
        this.stateMapper.syncCardStates();

        // The bar panel and the shared header are drawn BEFORE the components, so the transport buttons
        // and the sliders (drawn by super.draw) land on top of them.
        this.renderer.setUiScale(this.uiScale);
        this.renderer.drawFrame(nvg, partialTicks);

        super.draw(nvg, layout, mouseX, mouseY, partialTicks);

        this.renderer.drawControlBar(nvg, this.transportBar, this.modeButton, this.manager.getPlayMode());

        this.renderer.drawEmptyState(nvg, layout);

        this.renderer.drawSongTooltip(nvg, layout, partialTicks, this.overlayController.hasModalOverlay());
    }

    @Override
    public boolean hasModalOverlay() {
        return this.overlayController.hasModalOverlay();
    }

    @Override
    public float getModalProgress() {
        return this.overlayController.modalProgress();
    }

    @Override
    public void drawOverlayLayer(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        this.overlayController.drawOverlayLayer(nvg, mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean hasSecondaryOverlay() {
        return this.overlayController.hasSecondaryOverlay();
    }

    @Override
    public float getSecondaryProgress() {
        return this.overlayController.secondaryProgress();
    }

    @Override
    public void drawSecondaryOverlay(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        this.overlayController.drawSecondaryOverlay(nvg, mouseX, mouseY, partialTicks);
    }

    /**
     * Asks the user about a pending import collision (overwrite or cancel). The decision is applied
     * on the client thread, so the collision is published by the importer and consumed here.
     */
    private void checkImportConflicts() {
        this.overlayController.checkImportConflicts();
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        this.inputRouter.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        this.inputRouter.mouseReleased(mouseX, mouseY, mouseButton);
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        this.inputRouter.keyTyped(typedChar, keyCode);
    }

    @Override
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        return this.inputRouter.onWheel(notches, mouseX, mouseY);
    }

    /**
     * Cycles the repeat mode: sequential loop, pseudo random, single loop.
     */
    private void cyclePlayMode() {
        PlayMode current = this.manager.getPlayMode();
        PlayMode next;
        switch (current) {
            case PSEUDO_RANDOM:
                next = PlayMode.SINGLE_LOOP;
                break;
            case SINGLE_LOOP:
                next = PlayMode.SEQUENTIAL_LOOP;
                break;
            case SEQUENTIAL_LOOP:
            default:
                next = PlayMode.PSEUDO_RANDOM;
                break;
        }
        this.manager.setPlayMode(next);
    }
}
