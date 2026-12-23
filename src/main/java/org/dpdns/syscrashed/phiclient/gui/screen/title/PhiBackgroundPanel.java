package org.dpdns.syscrashed.phiclient.gui.screen.title;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.gui.component.overlay.PlaylistRowRenderer;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.screen.GuiPhiTitleScreen;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.HoverTint;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiScrollState;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.title.PhiTitleBackgroundLibrary;
import org.dpdns.syscrashed.phiclient.utils.RasterImages;
import org.lwjgl.system.MemoryUtil;

/**
 * The background picker of the title screen (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.title}).
 *
 * <p>The panel slides in from the right edge of the window and lists the built-in artwork plus every
 * image of the background folder as a 16:9 thumbnail. Clicking a thumbnail switches the backdrop of
 * the title screen immediately; the panel stays open. Two buttons at the bottom import images
 * through the system dialog and open the background folder in the file manager.</p>
 *
 * <p>The panel is a deliberate exception to the slanted shape language of the client: it and its
 * thumbnails are axis aligned rectangles, but they nest their corner radii (12 / 8 / 6) instead of
 * sharing one - a frame and the elements inside it only look balanced when the outer radius is the
 * larger one. No outline is used anywhere: the levels of the theme and the thumbnails themselves
 * build the hierarchy.</p>
 *
 * <p>Hovering an entry reveals a delete chip in the top right corner of its thumbnail, so images can
 * be removed without leaving the game. The built-in artwork cannot be deleted.</p>
 *
 * <p>The panel is a chrome element of the title screen, not a scene: it lives in the screen, is
 * drawn between the current scene and the global overlays and is closed whenever the scene
 * changes.</p>
 */
public final class PhiBackgroundPanel {

    /** The built-in artwork of the title screen (the thumbnail of the built-in entry). */
    private static final String BUILTIN_RESOURCE = "/assets/phiclient/images/title_background.png";

    /** The translation key of the built-in entry. */
    private static final String BUILTIN_LABEL_KEY = "title.background.builtin";

    /** Width of the panel. */
    private static final float PANEL_WIDTH = 180.0F;

    /** Distance of the panel to the right edge of the window. */
    private static final float PANEL_MARGIN = 6.0F;

    /** Top edge of the panel (it starts below the 20x20 edge overlays). */
    private static final float PANEL_TOP = 32.0F;

    /** Distance of the panel to the bottom edge of the window. */
    private static final float PANEL_BOTTOM = 6.0F;

    /** Opacity of the panel surface. */
    private static final float PANEL_OPACITY = 0.92F;

    /** Distance between the panel edge and its content. */
    private static final float CONTENT_PADDING = 10.0F;

    /** Width of a thumbnail. */
    private static final float THUMB_WIDTH = 160.0F;

    /** Height of a thumbnail (16:9). */
    private static final float THUMB_HEIGHT = 90.0F;

    /** Distance between a thumbnail and its name. */
    private static final float NAME_GAP = 4.0F;

    /** Size of the name of an entry. */
    private static final float NAME_SIZE = 9.0F;

    /** Height of the name line of an entry. */
    private static final float NAME_HEIGHT = 12.0F;

    /** Distance between two entries. */
    private static final float ENTRY_GAP = 10.0F;

    /** Height of an entry (the thumbnail and its name). */
    private static final float ENTRY_HEIGHT = THUMB_HEIGHT + NAME_GAP + NAME_HEIGHT;

    /** The margin of the selection block around a thumbnail. */
    private static final float SELECT_PADDING = 4.0F;

    /** Height of an action button. */
    private static final float BUTTON_HEIGHT = 18.0F;

    /** Horizontal padding that the label of an action button keeps to its edges. */
    private static final float BUTTON_LABEL_PADDING = 4.0F;

    /**
     * Corner radius of the panel and of the outer corners of its buttons. It is deliberately larger
     * than the radius of everything inside it: equally rounded frames look unbalanced, the
     * concentric nesting (12 / 8 / 6) is what makes the panel read as a single object.
     */
    private static final float PANEL_RADIUS = 12.0F;

    /** Corner radius of the selection block around a thumbnail. */
    private static final float SELECT_RADIUS = 8.0F;

    /** Corner radius of a thumbnail (and of its placeholder). */
    private static final float THUMB_RADIUS = 6.0F;

    /** The largest edge a thumbnail is decoded at; a 160x90 box never needs more than this. */
    private static final int THUMB_MAX_EDGE = 384;

    /** Edge length of the delete chip of an entry. */
    private static final float DELETE_SIZE = 9.0F;

    /**
     * Half extent of the cross inside the delete chip, as a fraction of the chip edge. It leaves a
     * visible ring of the chip surface around the glyph, so the icon does not touch its edge.
     */
    private static final float DELETE_CROSS_RATIO = 0.25F;

    /** Distance of the delete chip from the top right corner of a thumbnail. */
    private static final float DELETE_INSET = 4.0F;

    /**
     * Extra hit area around the delete chip. The chip itself is small, so the click box is inflated
     * to keep it comfortable to hit without making the icon visually bigger.
     */
    private static final float DELETE_HIT_PADDING = 3.0F;

    /** The translation key of the import button. */
    private static final String IMPORT_LABEL_KEY = "title.background.import";

    /** The translation key of the folder button. */
    private static final String FOLDER_LABEL_KEY = "title.background.folder";

    /** The duration of the slide in and out (milliseconds). */
    private static final float SLIDE_MS = 240.0F;

    /** The owning title screen. */
    private final GuiPhiTitleScreen parent;

    /** The background library (the entries and the persisted selection). */
    private final PhiTitleBackgroundLibrary library;

    /** The backdrop the panel switches. */
    private final PhiTitleBackground background;

    /** The scroll state of the entry list. */
    private final PhiScrollState scrollState = new PhiScrollState();

    /**
     * The textures of the entries, keyed by entry key and stored as {@code {handle, width, height}}.
     * The cache keeps the frame free of file system calls: an entry is only stat-ed once, when its
     * texture is uploaded.
     */
    private final Map<String, int[]> imageCache = new HashMap<String, int[]>();

    /** The truncated labels of the entries, keyed by entry key (text shaping is not free). */
    private final Map<String, String> labelCache = new HashMap<String, String>();

    /**
     * The files whose textures still have to be released: one after an in-game deletion, or many
     * when images disappeared from the folder while the client was running.
     */
    private final List<File> pendingReleases = new ArrayList<File>();

    /**
     * The files that were replaced under the same name and whose cached textures still have to be
     * re-validated, so the next thumbnail lookup uploads the new version instead of trusting the
     * texture for the rest of the validation window.
     */
    private final List<File> pendingInvalidations = new ArrayList<File>();

    /** The hover amount of every entry (indexed like the entry list). */
    private float[] entryHover = new float[0];

    /** The hover amount of the import button. */
    private float importHover;

    /** The hover amount of the folder button. */
    private float folderHover;

    /** The pixel size of the built-in artwork (decoded once). */
    private int[] builtinSize;

    /** The slide progress (0 = off screen, 1 = fully visible). */
    private float progress;

    /** The slide progress the panel moves towards. */
    private float target;

    /** The linear time progress of the slide (0 = hidden, 1 = fully shown). */
    private float slideLinear;

    /** The number of images that may still be decoded in the current frame. */
    private int decodeBudget;

    public PhiBackgroundPanel(GuiPhiTitleScreen parent, PhiTitleBackgroundLibrary library,
                              PhiTitleBackground background) {
        this.parent = parent;
        this.library = library;
        this.background = background;
    }

    /**
     * Shows the panel.
     */
    public void open() {
        this.target = 1.0F;
    }

    /**
     * Hides the panel.
     */
    public void close() {
        this.target = 0.0F;
    }

    /**
     * @return true while the panel is open.
     */
    public boolean isOpen() {
        return this.target > 0.0F;
    }

    /**
     * @return the slide progress (0 = completely off screen, 1 = fully shown). Overlays that share
     *         the bottom edge with the panel use it to move along with the slide.
     */
    public float getProgress() {
        return this.progress;
    }

    /**
     * @return the width the panel currently takes away from the right edge of the window, including
     *         its outer margin (0 while hidden, margin plus panel width when fully shown).
     */
    public float getReservedWidth() {
        return (PANEL_MARGIN + PANEL_WIDTH) * this.progress;
    }

    /**
     * Advances the panel state.
     *
     * <p>The slide is a 240 ms ease-out cubic: the linear time progress moves towards the target and
     * the drawn progress is {@code 1 - (1 - t)^3}, so the panel arrives quickly and settles gently.
     * The same curve drives both directions - the panel is still drawn while it leaves, until the
     * progress reaches zero.</p>
     *
     * @param deltaMs the time since the last frame.
     */
    public void update(float deltaMs) {
        float step = Math.max(0.0F, deltaMs) / SLIDE_MS;

        if (this.slideLinear < this.target) {
            this.slideLinear = Math.min(this.target, this.slideLinear + step);
        } else if (this.slideLinear > this.target) {
            this.slideLinear = Math.max(this.target, this.slideLinear - step);
        }

        // Ease out cubic: fast at the start, gentle at the end.
        this.progress = 1.0F - (float) Math.pow(1.0D - this.slideLinear, 3.0D);

        this.scrollState.update(deltaMs);
    }

    /**
     * Draws the panel.
     *
     * @param nvg     the NanoVG drawing context.
     * @param mouseX  the pointer x.
     * @param mouseY  the pointer y.
     * @param deltaMs the time since the last frame.
     */
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float deltaMs) {
        this.update(deltaMs);
        this.flushPendingImageWork(nvg);

        if (this.progress <= 0.0F) {
            return;
        }

        float width = this.parent.getScaledWidth();
        float height = this.parent.getScaledHeight();

        // The panel slides in from the right edge; at progress 0 it is completely off screen.
        float panelX = width - (PANEL_MARGIN + PANEL_WIDTH) * this.progress;
        float panelTop = PANEL_TOP;
        float panelHeight = height - PANEL_TOP - PANEL_BOTTOM;

        nvg.drawRoundedRect(panelX, panelTop, PANEL_WIDTH, panelHeight, PANEL_RADIUS,
                PhiTheme.withAlpha(PhiTheme.level1(), PANEL_OPACITY));

        this.drawEntries(nvg, panelX, mouseX, mouseY, deltaMs);
        this.drawButtons(nvg, panelX, height, mouseX, mouseY, deltaMs);
    }

    /**
     * @return the top edge of the entry list, which is also the top of its mask. It sits one
     *         {@link #SELECT_PADDING} above the content, so the overhang of the selection block of
     *         the first entry stays inside the mask and keeps the same distance to the panel edge as
     *         it has on the left and on the right.
     */
    private static float listTopY() {
        return PANEL_TOP + CONTENT_PADDING - SELECT_PADDING;
    }

    /**
     * @param count the number of entries.
     * @return the total height of the entry list. It carries one {@link #SELECT_PADDING} of extra
     *         room at the bottom, so the highlight block of the last entry can overhang its
     *         thumbnail without being cut off by the list mask.
     */
    private static float contentHeightFor(int count) {
        if (count <= 0) {
            return 0.0F;
        }

        return count * (ENTRY_HEIGHT + ENTRY_GAP) - ENTRY_GAP + SELECT_PADDING;
    }

    /**
     * Draws the entry list.
     */
    private void drawEntries(NanoVGManager nvg, float panelX, int mouseX, int mouseY, float deltaMs) {
        List<PhiTitleBackgroundLibrary.Entry> entries = this.library.entries();
        float height = this.parent.getScaledHeight();

        float listTop = listTopY();
        float listBottom = height - PANEL_BOTTOM - BUTTON_HEIGHT;
        float viewport = Math.max(1.0F, listBottom - listTop);

        this.scrollState.setContentSize(contentHeightFor(entries.size()), viewport);

        // The selection block of an entry overhangs its thumbnail by one selection padding, so the
        // entries start that much below the mask: the block of the first entry then touches the top
        // of the mask instead of being cut off by it.
        float contentTop = listTop + SELECT_PADDING;
        float offset = this.scrollState.getOffset();
        float thumbX = panelX + CONTENT_PADDING;
        String currentKey = this.library.current().key();

        this.decodeBudget = 1;
        this.ensureHoverCapacity(entries.size());

        // The list is clipped to the band between the top of the panel and the buttons, so a
        // partly scrolled entry can never spill over the buttons or the rounded corners.
        nvg.save();
        nvg.intersectScissor(panelX, listTop, PANEL_WIDTH, viewport);

        for (int i = 0; i < entries.size(); i++) {
            PhiTitleBackgroundLibrary.Entry entry = entries.get(i);
            float entryTop = contentTop + i * (ENTRY_HEIGHT + ENTRY_GAP) - offset;

            if (entryTop + ENTRY_HEIGHT < listTop || entryTop > listBottom) {
                continue; // outside of the viewport
            }

            boolean hovered = this.containsEntry(thumbX, entryTop, mouseX, mouseY);
            this.entryHover[i] = HoverTint.approach(this.entryHover[i], hovered, deltaMs);

            boolean selected = entry.key().equals(currentKey);

            // The selection block is a plain level difference; the interface never uses an outline.
            if (selected) {
                nvg.drawRoundedRect(thumbX - SELECT_PADDING, entryTop - SELECT_PADDING,
                        THUMB_WIDTH + SELECT_PADDING * 2.0F, THUMB_HEIGHT + SELECT_PADDING * 2.0F,
                        SELECT_RADIUS, PhiTheme.level5());
            } else if (this.entryHover[i] > 0.0F) {
                nvg.drawRoundedRect(thumbX - SELECT_PADDING, entryTop - SELECT_PADDING,
                        THUMB_WIDTH + SELECT_PADDING * 2.0F, THUMB_HEIGHT + SELECT_PADDING * 2.0F,
                        SELECT_RADIUS, PhiTheme.withAlpha(PhiTheme.level4(), this.entryHover[i]));
            }

            int[] image = this.image(nvg, entry);

            if (image != null) {
                drawCover(nvg, image[0], thumbX, entryTop, THUMB_WIDTH, THUMB_HEIGHT, image[1], image[2]);
            } else {
                // The image is not decoded yet (the frame budget is spent) - a plain placeholder.
                nvg.drawRoundedRect(thumbX, entryTop, THUMB_WIDTH, THUMB_HEIGHT, THUMB_RADIUS,
                        PhiTheme.level3());
            }

            this.drawDeleteChip(nvg, entry, thumbX, entryTop, mouseX, mouseY, this.entryHover[i]);

            String label = this.label(nvg, entry);

            // The selected entry is drawn in the primary text color (near black on the light
            // surface), the others in the secondary one, so the selection reads at a glance.
            nvg.drawText(label, thumbX, entryTop + THUMB_HEIGHT + NAME_GAP,
                    selected ? PhiTheme.textPrimary() : PhiTheme.textSecondary(),
                    NAME_SIZE, Fonts.REGULAR);
        }

        nvg.restore();
    }

    /**
     * Draws the action buttons at the bottom of the panel.
     */
    private void drawButtons(NanoVGManager nvg, float panelX, float height, int mouseX, int mouseY,
                             float deltaMs) {
        float buttonTop = height - PANEL_BOTTOM - BUTTON_HEIGHT;
        float half = PANEL_WIDTH * 0.5F;
        float importX = panelX;
        float folderX = panelX + half;

        boolean importHovered = this.containsButton(importX, buttonTop, half, mouseX, mouseY);
        boolean folderHovered = this.containsButton(folderX, buttonTop, half, mouseX, mouseY);

        this.importHover = HoverTint.approach(this.importHover, importHovered, deltaMs);
        this.folderHover = HoverTint.approach(this.folderHover, folderHovered, deltaMs);

        // The two buttons tile the bottom of the panel: no gap between them and no inset to the
        // left and the right. Only the two outer bottom corners follow the radius of the panel.
        nvg.drawRoundedRectVarying(importX, buttonTop, half, BUTTON_HEIGHT,
                0.0F, 0.0F, 0.0F, PANEL_RADIUS, PhiTheme.level3());
        nvg.drawRoundedRectVarying(importX, buttonTop, half, BUTTON_HEIGHT,
                0.0F, 0.0F, 0.0F, PANEL_RADIUS,
                PhiTheme.withAlpha(PhiTheme.level4(), this.importHover));

        nvg.drawRoundedRectVarying(folderX, buttonTop, half, BUTTON_HEIGHT,
                0.0F, 0.0F, PANEL_RADIUS, 0.0F, PhiTheme.level3());
        nvg.drawRoundedRectVarying(folderX, buttonTop, half, BUTTON_HEIGHT,
                0.0F, 0.0F, PANEL_RADIUS, 0.0F,
                PhiTheme.withAlpha(PhiTheme.level4(), this.folderHover));

        float labelY = buttonTop + (BUTTON_HEIGHT - NAME_SIZE) * 0.5F;
        int labelColor = PhiTheme.textPrimary();
        float labelWidth = Math.max(0.0F, half - BUTTON_LABEL_PADDING * 2.0F);

        // The labels are resolved on every frame, and they are cut to the half of the panel so a
        // longer translation cannot spill over the neighbouring button.
        nvg.drawTextCentered(
                nvg.limitText(PhiI18n.get(IMPORT_LABEL_KEY), NAME_SIZE, Fonts.REGULAR, labelWidth),
                importX + half * 0.5F, labelY, labelColor, NAME_SIZE, Fonts.REGULAR);
        nvg.drawTextCentered(
                nvg.limitText(PhiI18n.get(FOLDER_LABEL_KEY), NAME_SIZE, Fonts.REGULAR, labelWidth),
                folderX + half * 0.5F, labelY, labelColor, NAME_SIZE, Fonts.REGULAR);
    }

    /**
     * Draws the delete chip of an entry. The built-in artwork cannot be deleted, and the chip only
     * shows up while the entry is hovered, so the list stays quiet.
     *
     * @param nvg      the drawing context.
     * @param entry    the entry.
     * @param thumbX   the left edge of the thumbnail.
     * @param entryTop the top edge of the thumbnail.
     * @param mouseX   the pointer x.
     * @param mouseY   the pointer y.
     * @param hover    the hover progress of the entry.
     */
    private void drawDeleteChip(NanoVGManager nvg, PhiTitleBackgroundLibrary.Entry entry, float thumbX,
                                float entryTop, int mouseX, int mouseY, float hover) {
        if (entry.isBuiltin() || hover <= 0.5F) {
            return;
        }

        float alpha = Math.min(1.0F, (hover - 0.5F) * 2.0F);
        float chipX = deleteChipX(thumbX);
        float chipY = deleteChipY(entryTop);
        boolean chipHovered = containsDeleteChip(chipX, chipY, mouseX, mouseY);
        int crossColor = PhiTheme.withAlpha(
                chipHovered ? PhiTheme.textPrimary() : PhiTheme.textSecondary(), alpha);

        nvg.drawRoundedRect(chipX, chipY, DELETE_SIZE, DELETE_SIZE, DELETE_SIZE * 0.5F,
                PhiTheme.withAlpha(PhiTheme.level1(), 0.85F * alpha));
        PlaylistRowRenderer.drawCross(nvg, chipX + DELETE_SIZE * 0.5F, chipY + DELETE_SIZE * 0.5F,
                DELETE_SIZE * DELETE_CROSS_RATIO, crossColor);
    }

    /**
     * @param thumbX the left edge of the thumbnail.
     * @return the left edge of the delete chip of that entry.
     */
    private static float deleteChipX(float thumbX) {
        return thumbX + THUMB_WIDTH - DELETE_INSET - DELETE_SIZE;
    }

    /**
     * @param entryTop the top edge of the thumbnail.
     * @return the top edge of the delete chip of that entry.
     */
    private static float deleteChipY(float entryTop) {
        return entryTop + DELETE_INSET;
    }

    /**
     * Tests the pointer against the delete chip, including the inflated hit area.
     *
     * @param chipX  the left edge of the chip.
     * @param chipY  the top edge of the chip.
     * @param mouseX the pointer x.
     * @param mouseY the pointer y.
     * @return true when the pointer is on the chip.
     */
    private static boolean containsDeleteChip(float chipX, float chipY, int mouseX, int mouseY) {
        return contains(chipX - DELETE_HIT_PADDING, chipY - DELETE_HIT_PADDING,
                DELETE_SIZE + DELETE_HIT_PADDING * 2.0F, DELETE_SIZE + DELETE_HIT_PADDING * 2.0F,
                mouseX, mouseY);
    }

    /**
     * Removes an entry from the gallery. The library deletes the file and rebuilds the list; when the
     * deleted image was the backdrop, the built-in artwork takes over immediately.
     *
     * @param entry the entry to delete.
     */
    private void deleteEntry(PhiTitleBackgroundLibrary.Entry entry) {
        String selectedBefore = this.library.current().key();

        if (!this.library.delete(entry)) {
            return;
        }

        this.imageCache.remove(entry.key());
        this.labelCache.remove(entry.key());

        // The textures of the deleted file are released on the next frame, once the backdrop has
        // switched away from them.
        this.pendingReleases.add(entry.file());

        for (int i = 0; i < this.entryHover.length; i++) {
            // The list shifted, so the cached hover progress no longer belongs to those rows.
            this.entryHover[i] = 0.0F;
        }

        if (selectedBefore.equals(entry.key())) {
            this.background.setSource(null);
        }
    }

    /**
     * Rebuilds the visual state after the folder changed behind the panel's back, i.e. an image was
     * deleted or replaced in the file manager. The thumbnail, the label and the texture of every
     * affected entry are dropped and the textures are released on the next frame, and the hover
     * progress of the rows is reset because the rows moved up.
     *
     * @param changedFiles the image files that disappeared or changed on disk.
     */
    public void onLibraryChanged(List<File> changedFiles) {
        if (changedFiles.isEmpty()) {
            return;
        }

        for (File file : changedFiles) {
            String key = file.getName();

            this.imageCache.remove(key);
            this.labelCache.remove(key);

            if (!file.isFile()) {
                // The image is gone for good, so its textures are freed instead of waiting for a
                // re-upload that will never happen.
                this.pendingReleases.add(file);
            } else {
                // A replaced file keeps its handles until the next decode, but its cached stamp has
                // to be forgotten: otherwise the re-upload would wait for the end of the regular
                // validation window and the thumbnail would keep the old picture until then.
                this.pendingInvalidations.add(file);
            }
        }

        for (int i = 0; i < this.entryHover.length; i++) {
            this.entryHover[i] = 0.0F;
        }
    }

    /**
     * @return true when the pointer is inside the given rectangle.
     */
    private static boolean contains(float x, float y, float width, float height,
                                    int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }

    /**
     * Applies the file system changes that were noticed in the previous frame: the cached stamps of
     * replaced files are invalidated (so the next lookup uploads the new version), and the textures
     * of deleted files are released. The release is delayed by one frame, so the backdrop has
     * already switched away from a deleted image before its handle is freed.
     *
     * @param nvg the drawing context.
     */
    private void flushPendingImageWork(NanoVGManager nvg) {
        for (File file : this.pendingInvalidations) {
            nvg.invalidateFileImages(file);
        }

        this.pendingInvalidations.clear();

        if (this.pendingReleases.isEmpty()) {
            return;
        }

        for (File file : this.pendingReleases) {
            nvg.releaseFileImages(file);
        }

        this.pendingReleases.clear();
    }

    /**
     * Returns the texture of an entry as {@code {handle, width, height}}. The lookup is a plain map
     * read on the entry key, so the frame never adds up paths nor stats the files of the library;
     * only a texture that is not uploaded yet costs one decode, and at most one of those is allowed
     * per frame.
     *
     * @param nvg   the drawing context.
     * @param entry the entry.
     * @return the texture, or {@code null} while it is not decoded yet.
     */
    private int[] image(NanoVGManager nvg, PhiTitleBackgroundLibrary.Entry entry) {
        String key = entry.key();
        int[] cached = this.imageCache.get(key);

        if (cached != null) {
            return cached;
        }

        if (this.decodeBudget <= 0) {
            return null;
        }

        this.decodeBudget--;

        int handle;
        int[] size;

        if (entry.isBuiltin()) {
            handle = nvg.getRasterImage(BUILTIN_RESOURCE);
            size = this.builtinSize();
        } else {
            File file = entry.file();

            if (file == null) {
                return null;
            }

            // Thumbnails are decoded at their own, much smaller maximum edge: uploading a full
            // 2048-pixel texture (and generating its mipmaps) for a 160x90 box was what made the
            // slide and the scroll stutter.
            handle = nvg.getFileImage(file, THUMB_MAX_EDGE);
            size = nvg.getFileImageSize(file, THUMB_MAX_EDGE);
        }

        if (handle == 0 || size == null) {
            return null;
        }

        int[] resolved = new int[] { handle, size[0], size[1] };
        this.imageCache.put(key, resolved);
        return resolved;
    }

    /**
     * @return the pixel size of the built-in artwork (decoded once per screen).
     */
    private int[] builtinSize() {
        if (this.builtinSize == null) {
            RasterImages.Raster raster = RasterImages.loadPng(BUILTIN_RESOURCE, PhiBackgroundPanel.class);

            if (raster == null) {
                return null;
            }

            this.builtinSize = new int[] { raster.width, raster.height };
            MemoryUtil.memFree(raster.pixels);
        }

        return this.builtinSize;
    }

    /**
     * @return the truncated label of an entry (shaped once and cached: text shaping is not free).
     */
    private String label(NanoVGManager nvg, PhiTitleBackgroundLibrary.Entry entry) {
        String key = labelCacheKey(entry);
        String cached = this.labelCache.get(key);

        if (cached != null) {
            return cached;
        }

        String name = entry.isBuiltin() ? PhiI18n.get(BUILTIN_LABEL_KEY) : entry.name();
        String label = nvg.limitText(name, NAME_SIZE, Fonts.REGULAR, THUMB_WIDTH);
        this.labelCache.put(key, label);
        return label;
    }

    /**
     * @param entry the entry.
     * @return the cache key of the label. A file name is language independent, while the label of
     *         the built-in entry is translated, so its cache entry carries the current language.
     */
    private static String labelCacheKey(PhiTitleBackgroundLibrary.Entry entry) {
        return entry.isBuiltin() ? entry.key() + ":" + PhiI18n.current().getId() : entry.key();
    }

    /**
     * Draws a thumbnail with a cover crop: the image always fills the rectangle, it is never
     * stretched.
     */
    private static void drawCover(NanoVGManager nvg, int image, float x, float y, float width, float height,
                                  int textureWidth, int textureHeight) {
        float targetAspect = width / height;
        float imageAspect = (float) textureWidth / textureHeight;

        float regionX;
        float regionY;
        float regionWidth;
        float regionHeight;

        if (imageAspect > targetAspect) {
            regionHeight = textureHeight;
            regionWidth = textureHeight * targetAspect;
            regionX = (textureWidth - regionWidth) * 0.5F;
            regionY = 0.0F;
        } else {
            regionWidth = textureWidth;
            regionHeight = textureWidth / targetAspect;
            regionX = 0.0F;
            regionY = (textureHeight - regionHeight) * 0.5F;
        }

        nvg.drawImageRegion(image, x, y, width, height, THUMB_RADIUS,
                regionX, regionY, regionWidth, regionHeight, textureWidth, textureHeight, 1.0F);
    }

    /**
     * @return true when the pointer rests on the entry at the given position.
     */
    private boolean containsEntry(float thumbX, float entryTop, int mouseX, int mouseY) {
        return mouseX >= thumbX && mouseX <= thumbX + THUMB_WIDTH
                && mouseY >= entryTop && mouseY <= entryTop + ENTRY_HEIGHT;
    }

    /**
     * @return true when the pointer rests on the button at the given position.
     */
    private boolean containsButton(float buttonX, float buttonTop, float buttonWidth,
                                   int mouseX, int mouseY) {
        return mouseX >= buttonX && mouseX <= buttonX + buttonWidth
                && mouseY >= buttonTop && mouseY <= buttonTop + BUTTON_HEIGHT;
    }

    /**
     * Handles a click inside the panel.
     *
     * @param mouseX      the pointer x.
     * @param mouseY      the pointer y.
     * @param mouseButton the pressed mouse button.
     * @return true when the panel consumed the click.
     */
    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || !this.isOpen()) {
            return false;
        }

        float width = this.parent.getScaledWidth();
        float height = this.parent.getScaledHeight();

        float panelX = width - (PANEL_MARGIN + PANEL_WIDTH) * this.progress;
        float buttonTop = height - PANEL_BOTTOM - BUTTON_HEIGHT;
        float half = PANEL_WIDTH * 0.5F;
        float importX = panelX;
        float folderX = panelX + half;

        if (this.containsButton(importX, buttonTop, half, mouseX, mouseY)) {
            this.importImages();
            return true;
        }

        if (this.containsButton(folderX, buttonTop, half, mouseX, mouseY)) {
            this.library.openFolder();
            return true;
        }

        List<PhiTitleBackgroundLibrary.Entry> entries = this.library.entries();
        float listTop = listTopY();
        float listBottom = buttonTop;
        float viewport = Math.max(1.0F, listBottom - listTop);
        this.scrollState.setContentSize(contentHeightFor(entries.size()), viewport);

        float contentTop = listTop + SELECT_PADDING;
        float offset = this.scrollState.getOffset();
        float thumbX = panelX + CONTENT_PADDING;

        for (int i = 0; i < entries.size(); i++) {
            PhiTitleBackgroundLibrary.Entry entry = entries.get(i);
            float entryTop = contentTop + i * (ENTRY_HEIGHT + ENTRY_GAP) - offset;

            if (!this.containsEntry(thumbX, entryTop, mouseX, mouseY)) {
                continue;
            }

            // The delete chip sits in the top right corner of the thumbnail and wins over the
            // selection, so a delete never changes the backdrop by accident.
            if (!entry.isBuiltin() && containsDeleteChip(deleteChipX(thumbX), deleteChipY(entryTop),
                    mouseX, mouseY)) {
                this.deleteEntry(entry);
                return true;
            }

            this.select(entry);
            return true;
        }

        return false;
    }

    /**
     * Handles a key press: the escape key closes the panel.
     *
     * @param typedChar the typed character.
     * @param keyCode   the pressed key code.
     * @return true when the panel consumed the key.
     */
    public boolean keyTyped(char typedChar, int keyCode) {
        if (keyCode == 1 && this.isOpen()) { // escape
            this.close();
            return true;
        }

        return false;
    }

    /**
     * Handles the mouse wheel while the pointer rests inside the panel.
     *
     * @param notches the wheel movement (positive scrolls towards the end of the list).
     * @param mouseX  the pointer x.
     * @param mouseY  the pointer y.
     * @return true when the panel consumed the wheel.
     */
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        if (!this.isOpen()) {
            return false;
        }

        float width = this.parent.getScaledWidth();
        float height = this.parent.getScaledHeight();

        float panelX = width - (PANEL_MARGIN + PANEL_WIDTH) * this.progress;
        float panelTop = PANEL_TOP;
        float panelHeight = height - PANEL_TOP - PANEL_BOTTOM;

        if (mouseX < panelX || mouseX > panelX + PANEL_WIDTH
                || mouseY < panelTop || mouseY > panelTop + panelHeight) {
            return false;
        }

        this.scrollState.wheelStep(notches * (ENTRY_HEIGHT + ENTRY_GAP));
        return true;
    }

    /**
     * Switches the backdrop to the given entry and remembers the selection.
     */
    private void select(PhiTitleBackgroundLibrary.Entry entry) {
        if (!this.library.select(entry)) {
            return;
        }

        this.background.setSource(entry.isBuiltin() ? null : entry.file());
    }

    /**
     * Imports images through the system dialog and rebuilds the list.
     */
    private void importImages() {
        int imported = this.library.importViaDialog();

        if (imported > 0) {
            this.scrollState.reset();
        }
    }

    /**
     * Grows the hover array so that every entry has a state.
     */
    private void ensureHoverCapacity(int size) {
        if (this.entryHover.length >= size) {
            return;
        }

        float[] grown = new float[size];
        System.arraycopy(this.entryHover, 0, grown, 0, this.entryHover.length);
        this.entryHover = grown;
    }
}
