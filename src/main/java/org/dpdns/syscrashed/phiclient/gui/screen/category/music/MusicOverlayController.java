package org.dpdns.syscrashed.phiclient.gui.screen.category.music;

import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.component.PhiConfirmOverlay;
import org.dpdns.syscrashed.phiclient.gui.component.PhiPlaylistOverlay;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.music.LibraryView;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicImporter;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicManager;
import org.dpdns.syscrashed.phiclient.management.music.PhiPlaylist;

/**
 * The two modal overlays of the music page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.music}).
 *
 * <p>The playlist dialog and the confirmation panel are the two modal layers of the page. The
 * controller owns them, their visibility, the entrance and the exit of the layers and the decisions
 * the user makes in them (creating a playlist, adding a track, deleting a track, deciding an import
 * collision).</p>
 *
 * <p>The visibility is a linear time progress; the eased value drives the entrance, the background
 * blur and the exit symmetrically (260 ms, like the hub intro).</p>
 */
public final class MusicOverlayController implements PhiPlaylistOverlay.Listener, PhiConfirmOverlay.Listener {

    /** Duration of the overlay entrance and exit (matches the hub intro animation). */
    private static final float OVERLAY_ANIMATION_MS = 260.0F;

    /** The music facade. */
    private final PhiMusicManager manager;

    /** The design scale factor of the interface. */
    private float uiScale;

    /** The playlist dialog. */
    private PhiPlaylistOverlay overlay;

    /** The confirmation panel. */
    private PhiConfirmOverlay confirmOverlay;

    /** True while the playlist overlay is open. */
    private boolean overlayVisible;

    /** True while the confirmation overlay is open. */
    private boolean confirmVisible;

    /** Animated visibility of the two overlays (they keep drawing while fading out). */
    private float overlayVisibility;
    private float confirmVisibility;

    /** The time of the last frame (the visibility moves with the delta). */
    private long lastFrame = System.currentTimeMillis();

    /** The import collision the confirmation overlay decides (null when there is none). */
    private PhiMusicImporter.ImportConflict pendingConflict;

    /** The track the confirmation overlay deletes (empty when the overlay confirms a track). */
    private String pendingDeleteTrackId = "";

    /** The playlist the confirmation overlay deletes (empty when the overlay confirms a track). */
    private String pendingDeletePlaylist = "";

    /** The playlist the management overlay acts on. */
    private String manageTarget = "";

    /** Called after a track was deleted, so the list can be rebuilt. */
    private Runnable trackDeleted;

    /**
     * @param manager the music facade.
     */
    public MusicOverlayController(PhiMusicManager manager) {
        this.manager = manager;
    }

    /**
     * Takes the two overlays of the current layout. A new layout brings new overlays, so the state
     * of the layers starts from closed again.
     *
     * @param overlay        the playlist dialog.
     * @param confirmOverlay the confirmation panel.
     * @param uiScale        the design scale factor of the interface.
     */
    public void bind(PhiPlaylistOverlay overlay, PhiConfirmOverlay confirmOverlay, float uiScale) {
        this.uiScale = uiScale;
        this.overlay = overlay;
        this.confirmOverlay = confirmOverlay;
        this.overlay.setListener(this);
        this.confirmOverlay.setListener(this);

        this.overlayVisible = false;
        this.confirmVisible = false;
        this.overlayVisibility = 0.0F;
        this.confirmVisibility = 0.0F;
        this.pendingConflict = null;
        this.pendingDeleteTrackId = "";
        this.pendingDeletePlaylist = "";
        this.manageTarget = "";
    }

    /**
     * @param trackDeleted called after a track was deleted.
     */
    public void setTrackDeletedListener(Runnable trackDeleted) {
        this.trackDeleted = trackDeleted;
    }

    /**
     * @return the playlist dialog.
     */
    public PhiPlaylistOverlay overlay() {
        return this.overlay;
    }

    /**
     * @return the confirmation panel.
     */
    public PhiConfirmOverlay confirmOverlay() {
        return this.confirmOverlay;
    }

    /**
     * @return true while the playlist overlay is open.
     */
    public boolean isOverlayVisible() {
        return this.overlayVisible;
    }

    /**
     * @return true while the confirmation overlay is open.
     */
    public boolean isConfirmVisible() {
        return this.confirmVisible;
    }

    /**
     * @return the playlist the management overlay acts on.
     */
    public String manageTarget() {
        return this.manageTarget;
    }

    /**
     * Moves the visibility of the overlays with the time that passed since the last frame.
     */
    public void update() {
        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;

        this.overlayVisibility = this.overlayVisible
                ? Math.min(1.0F, this.overlayVisibility + deltaMs / OVERLAY_ANIMATION_MS)
                : Math.max(0.0F, this.overlayVisibility - deltaMs / OVERLAY_ANIMATION_MS);
        this.confirmVisibility = this.confirmVisible
                ? Math.min(1.0F, this.confirmVisibility + deltaMs / OVERLAY_ANIMATION_MS)
                : Math.max(0.0F, this.confirmVisibility - deltaMs / OVERLAY_ANIMATION_MS);
    }

    /**
     * @return true while one of the two overlays blocks the page.
     */
    public boolean hasModalOverlay() {
        return this.overlayVisible || this.confirmVisible
                || this.overlayVisibility > 0.001F || this.confirmVisibility > 0.001F;
    }

    /**
     * @return the eased progress of the modal layer (it drives the background blur).
     */
    public float modalProgress() {
        return Math.max(ease(this.overlayVisibility), ease(this.confirmVisibility));
    }

    /**
     * @return true while the confirmation layer blocks the page.
     */
    public boolean hasSecondaryOverlay() {
        return this.confirmVisible || this.confirmVisibility > 0.001F;
    }

    /**
     * @return the eased progress of the confirmation layer.
     */
    public float secondaryProgress() {
        return ease(this.confirmVisibility);
    }

    /**
     * Draws the playlist dialog.
     *
     * @param nvg          the NanoVG drawing context.
     * @param mouseX       the mouse x.
     * @param mouseY       the mouse y.
     * @param partialTicks the partial ticks of the frame.
     */
    public void drawOverlayLayer(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.overlayVisible || this.overlayVisibility > 0.001F) {
            drawOverlayFade(nvg, this.overlay, this.overlayVisibility, mouseX, mouseY, partialTicks);
        }
    }

    /**
     * Draws the confirmation panel.
     *
     * @param nvg          the NanoVG drawing context.
     * @param mouseX       the mouse x.
     * @param mouseY       the mouse y.
     * @param partialTicks the partial ticks of the frame.
     */
    public void drawSecondaryOverlay(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.confirmVisible || this.confirmVisibility > 0.001F) {
            drawOverlayFade(nvg, this.confirmOverlay, this.confirmVisibility, mouseX, mouseY, partialTicks);
        }
    }

    /**
     * Asks the user about a pending import collision (overwrite or cancel). The decision is applied
     * on the client thread, so the collision is published by the importer and consumed here.
     */
    public void checkImportConflicts() {
        if (this.confirmVisible || this.pendingConflict != null || !this.manager.hasPendingImportConflicts()) {
            return;
        }

        PhiMusicImporter.ImportConflict conflict = this.manager.pollNextImportConflict();
        if (conflict == null) {
            return;
        }

        this.pendingConflict = conflict;
        this.confirmOverlay.show(PhiI18n.get("music.import.title"),
                PhiI18n.tr("music.import.conflict", conflict.getTargetName()),
                PhiI18n.get("music.import.conflict.overwrite"), false);
        this.confirmVisible = true;
    }

    /**
     * Opens the management overlay for a playlist.
     *
     * @param name the playlist name.
     */
    public void openManage(String name) {
        this.manageTarget = name;
        this.overlay.showManage(name, this.manager.getLibrary().getEffectiveTracks(
                LibraryView.PLAYLIST, name));
        this.overlayVisible = true;
    }

    /**
     * Opens the create dialog: a name field and a checklist of every library track.
     */
    public void openCreate() {
        this.overlay.showCreate(this.manager.getLibrary().getAllTracks());
        this.overlayVisible = true;
    }

    /**
     * Opens the add dialog for a track.
     *
     * @param trackId the track to add.
     */
    public void openPick(String trackId) {
        List<String> names = new ArrayList<String>();
        for (PhiPlaylist playlist : this.manager.getPlaylists()) {
            names.add(playlist.getName());
        }
        this.overlay.showAdd(names, trackId);
        this.overlayVisible = true;
    }

    /**
     * Asks the user to confirm the deletion of a track.
     *
     * @param trackId    the id of the track.
     * @param trackTitle the title of the track (shown in the question).
     */
    public void requestDeleteTrack(String trackId, String trackTitle) {
        this.pendingDeleteTrackId = trackId;
        this.confirmOverlay.show(PhiI18n.get("music.track.delete.title"),
                PhiI18n.tr("music.track.delete.message", trackTitle),
                PhiI18n.get("music.track.delete"), true);
        this.confirmVisible = true;
    }

    /**
     * Asks the user to confirm the deletion of a playlist.
     *
     * @param name the playlist to delete.
     */
    public void requestDeletePlaylist(String name) {
        this.pendingDeletePlaylist = name;
        this.confirmOverlay.show(PhiI18n.get("music.playlist.delete.title"),
                PhiI18n.tr("music.playlist.delete.message", name),
                PhiI18n.get("music.playlist.delete"), true);
        this.confirmVisible = true;
    }

    @Override
    public void onClose() {
        this.overlayVisible = false;
    }

    @Override
    public void onCreate(String name, List<String> trackIds) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            showToast(PhiI18n.get("music.playlist.new"), PhiI18n.get("music.playlist.name_empty"));
            return;
        }
        if (this.manager.getLibrary().getPlaylist(trimmed) != null) {
            showToast(PhiI18n.get("music.playlist.new"), PhiI18n.get("music.playlist.name_duplicate"));
            return;
        }
        if (!this.manager.createPlaylist(trimmed)) {
            return;
        }
        if (trackIds != null) {
            for (String trackId : trackIds) {
                this.manager.addToPlaylist(trimmed, trackId);
            }
        }
        this.manager.setView(LibraryView.PLAYLIST, trimmed);
        this.overlayVisible = false;
    }

    @Override
    public void onAddToPlaylist(String playlistName, String trackId) {
        if (playlistName == null || playlistName.isEmpty()) {
            showToast(PhiI18n.get("music.playlist.add"), PhiI18n.get("music.playlist.none_selected"));
            return;
        }
        this.manager.addToPlaylist(playlistName, trackId);
        this.overlayVisible = false;
    }

    @Override
    public void onRename(String oldName, String newName) {
        String trimmed = newName == null ? "" : newName.trim();
        if (trimmed.isEmpty() || trimmed.equals(oldName)) {
            return;
        }
        if (this.manager.getLibrary().getPlaylist(trimmed) != null) {
            showToast(PhiI18n.get("music.playlist.manage"), PhiI18n.get("music.playlist.name_duplicate"));
            return;
        }
        if (this.manager.renamePlaylist(oldName, trimmed)) {
            this.manageTarget = trimmed;
            this.overlay.showManage(trimmed,
                    this.manager.getLibrary().getEffectiveTracks(LibraryView.PLAYLIST, trimmed));
        }
    }

    @Override
    public void onDeletePlaylist(String name) {
        requestDeletePlaylist(name);
    }

    @Override
    public void onRemoveFromPlaylist(String playlistName, String trackId) {
        this.manager.removeFromPlaylist(playlistName, trackId);
        this.overlay.rebuildMembers(this.manager.getLibrary().getEffectiveTracks(
                LibraryView.PLAYLIST, playlistName));
    }

    @Override
    public void onConfirm() {
        this.confirmVisible = false;

        if (this.pendingConflict != null) {
            PhiMusicImporter.ImportConflict conflict = this.pendingConflict;
            this.pendingConflict = null;
            this.manager.resolveImportConflict(conflict, true);
            return;
        }

        String playlistName = this.pendingDeletePlaylist;
        this.pendingDeletePlaylist = "";
        if (!playlistName.isEmpty()) {
            this.manager.deletePlaylist(playlistName);
            this.overlayVisible = false;
            return;
        }

        String id = this.pendingDeleteTrackId;
        this.pendingDeleteTrackId = "";
        if (!id.isEmpty()) {
            this.manager.deleteTrack(id);
            if (this.trackDeleted != null) {
                this.trackDeleted.run();
            }
        }
    }

    @Override
    public void onCancel() {
        this.confirmVisible = false;

        if (this.pendingConflict != null) {
            PhiMusicImporter.ImportConflict conflict = this.pendingConflict;
            this.pendingConflict = null;
            this.manager.resolveImportConflict(conflict, false);
            return;
        }

        this.pendingDeletePlaylist = "";
        this.pendingDeleteTrackId = "";
    }

    /**
     * Shows a toast (used for validation feedback while a dialog stays open).
     *
     * @param title   the title of the toast.
     * @param message the message of the toast.
     */
    private void showToast(String title, String message) {
        PhiClient.getInstance().getGuiManager().getToast().show(title, message);
    }

    /**
     * @return the easeOutCubic of a linear visibility progress (the curve of the hub intro).
     */
    private static float ease(float value) {
        float v = Math.max(0.0F, Math.min(1.0F, value));
        float inverse = 1.0F - v;
        return 1.0F - inverse * inverse * inverse;
    }

    /**
     * Draws an overlay with the same entrance as the hub window: it eases in with a small scale-up
     * (0.94 to 1.0), slides up by {@code 38 * uiScale} and fades in, all driven by the same eased
     * progress that also drives the background blur. The exit plays the same curve backwards.
     *
     * @param nvg          the NanoVG drawing context.
     * @param overlay      the overlay to draw.
     * @param visibility   the linear visibility of the overlay.
     * @param mouseX       the mouse x.
     * @param mouseY       the mouse y.
     * @param partialTicks the partial ticks of the frame.
     */
    private void drawOverlayFade(NanoVGManager nvg, PhiComponent overlay, float visibility,
                                 int mouseX, int mouseY, float partialTicks) {
        float value = Math.max(0.0F, Math.min(1.0F, visibility));
        float eased = ease(value);
        float scale = 0.94F + 0.06F * eased;
        float centerX = overlay.getX() + overlay.getWidth() * 0.5F;
        float centerY = overlay.getY() + overlay.getHeight() * 0.5F;
        float shift = (1.0F - eased) * 38.0F * this.uiScale;

        nvg.save();
        nvg.translate(centerX, centerY);
        nvg.scale(scale, scale);
        nvg.translate(-centerX, -centerY);
        nvg.translate(0.0F, shift);
        nvg.setGlobalAlpha(eased);

        // The entrance scales and shifts the drawn geometry, so the un-transformed pointer would not
        // match the hover shape. Freeze the hover until the overlay settled (the hub intro does the
        // same); once settled the geometry is back at its laid-out position and hover works again.
        boolean settled = value >= 1.0F;
        overlay.draw(nvg, settled ? mouseX : -1, settled ? mouseY : -1, partialTicks);
        nvg.restore();
    }
}
