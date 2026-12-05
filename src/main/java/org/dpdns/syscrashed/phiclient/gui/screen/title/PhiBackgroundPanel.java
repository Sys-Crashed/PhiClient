package org.dpdns.syscrashed.phiclient.gui.screen.title;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.screen.GuiPhiTitleScreen;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.HoverTint;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiScrollState;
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
 * <p>The panel is a deliberate exception to the shape language of the client: the user asked for
 * plain rectangles, because the slanted edges of the interface would look out of place inside a
 * rectangular frame. Everything inside the panel is therefore axis aligned and has no corner radius
 * and no outline - the levels of the theme and the thumbnails themselves build the hierarchy.</p>
 *
 * <p>The panel is a chrome element of the title screen, not a scene: it lives in the screen, is
 * drawn between the current scene and the global overlays and is closed whenever the scene
 * changes.</p>
 */
public final class PhiBackgroundPanel {

    /** The built-in artwork of the title screen (the thumbnail of the built-in entry). */
    private static final String BUILTIN_RESOURCE = "/assets/phiclient/images/title_background.png";

    /** The label of the built-in entry. */
    private static final String BUILTIN_LABEL = "Built-in";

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

    /** Width of an action button. */
    private static final float BUTTON_WIDTH = 76.0F;

    /** Distance between the two action buttons. */
    private static final float BUTTON_GAP = 8.0F;

    /** Distance between the list and the action buttons. */
    private static final float BUTTON_MARGIN = 10.0F;

    /** The label of the import button. */
    private static final String IMPORT_LABEL = "+ Import";

    /** The label of the folder button. */
    private static final String FOLDER_LABEL = "Folder";

    /** The color of a name. */
    private static final int NAME_COLOR = 0xFFA0A6B0;

    /** The color of the name of the selected entry. */
    private static final int NAME_SELECTED = 0xFFE8EAED;

    /** The color of a button label. */
    private static final int LABEL = 0xFFFFFFFF;

    /** The color of the shadow below a button label. */
    private static final int LABEL_SHADOW = 0x73000000;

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

    /** The images that were already requested from the texture cache. */
    private final Map<String, Boolean> requested = new HashMap<String, Boolean>();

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

        if (this.progress <= 0.0F) {
            return;
        }

        float width = this.parent.getScaledWidth();
        float height = this.parent.getScaledHeight();

        // The panel slides in from the right edge; at progress 0 it is completely off screen.
        float panelX = width - (PANEL_MARGIN + PANEL_WIDTH) * this.progress;
        float panelTop = PANEL_TOP;
        float panelHeight = height - PANEL_TOP - PANEL_BOTTOM;

        nvg.drawRect(panelX, panelTop, PANEL_WIDTH, panelHeight,
                PhiTheme.withAlpha(PhiTheme.level1(), PANEL_OPACITY));

        this.drawEntries(nvg, panelX, mouseX, mouseY, deltaMs);
        this.drawButtons(nvg, panelX, height, mouseX, mouseY, deltaMs);
    }

    /**
     * Draws the entry list.
     */
    private void drawEntries(NanoVGManager nvg, float panelX, int mouseX, int mouseY, float deltaMs) {
        List<PhiTitleBackgroundLibrary.Entry> entries = this.library.entries();
        float height = this.parent.getScaledHeight();

        float listTop = PANEL_TOP + CONTENT_PADDING;
        float buttonTop = height - PANEL_BOTTOM - BUTTON_HEIGHT;
        float listBottom = buttonTop - BUTTON_MARGIN;
        float viewport = Math.max(1.0F, listBottom - listTop);

        float contentHeight = Math.max(0.0F, entries.size() * (ENTRY_HEIGHT + ENTRY_GAP) - ENTRY_GAP);
        this.scrollState.setContentSize(contentHeight, viewport);

        float offset = this.scrollState.getOffset();
        float thumbX = panelX + CONTENT_PADDING;

        this.decodeBudget = 1;

        for (int i = 0; i < entries.size(); i++) {
            PhiTitleBackgroundLibrary.Entry entry = entries.get(i);
            float entryTop = listTop + i * (ENTRY_HEIGHT + ENTRY_GAP) - offset;

            if (entryTop + ENTRY_HEIGHT < listTop || entryTop > listBottom) {
                continue; // outside of the viewport
            }

            this.ensureHoverCapacity(entries.size());

            boolean hovered = this.containsEntry(thumbX, entryTop, mouseX, mouseY);
            this.entryHover[i] = HoverTint.approach(this.entryHover[i], hovered, deltaMs);

            boolean selected = entry.key().equals(this.library.current().key());

            // The selection block is a plain level difference; the interface never uses an outline.
            if (selected) {
                nvg.drawRect(thumbX - SELECT_PADDING, entryTop - SELECT_PADDING,
                        THUMB_WIDTH + SELECT_PADDING * 2.0F, THUMB_HEIGHT + SELECT_PADDING * 2.0F,
                        PhiTheme.level5());
            } else if (this.entryHover[i] > 0.0F) {
                nvg.drawRect(thumbX - SELECT_PADDING, entryTop - SELECT_PADDING,
                        THUMB_WIDTH + SELECT_PADDING * 2.0F, THUMB_HEIGHT + SELECT_PADDING * 2.0F,
                        PhiTheme.withAlpha(PhiTheme.level4(), this.entryHover[i]));
            }

            int image = this.thumbnail(nvg, entry);

            if (image != 0) {
                int[] size = this.thumbnailSize(nvg, entry);

                if (size != null) {
                    drawCover(nvg, image, thumbX, entryTop, THUMB_WIDTH, THUMB_HEIGHT, size[0], size[1]);
                }
            } else {
                // The image is not decoded yet (the frame budget is spent) - a plain placeholder.
                nvg.drawRect(thumbX, entryTop, THUMB_WIDTH, THUMB_HEIGHT, PhiTheme.level3());
            }

            String name = entry.isBuiltin() ? BUILTIN_LABEL : entry.name();
            String label = nvg.limitText(name, NAME_SIZE, Fonts.REGULAR, THUMB_WIDTH);

            nvg.drawText(label, thumbX, entryTop + THUMB_HEIGHT + NAME_GAP,
                    selected ? NAME_SELECTED : NAME_COLOR, NAME_SIZE, Fonts.REGULAR);
        }
    }

    /**
     * Draws the action buttons at the bottom of the panel.
     */
    private void drawButtons(NanoVGManager nvg, float panelX, float height, int mouseX, int mouseY,
                             float deltaMs) {
        float buttonTop = height - PANEL_BOTTOM - BUTTON_HEIGHT;
        float importX = panelX + CONTENT_PADDING;
        float folderX = importX + BUTTON_WIDTH + BUTTON_GAP;

        boolean importHovered = this.containsButton(importX, buttonTop, mouseX, mouseY);
        boolean folderHovered = this.containsButton(folderX, buttonTop, mouseX, mouseY);

        this.importHover = HoverTint.approach(this.importHover, importHovered, deltaMs);
        this.folderHover = HoverTint.approach(this.folderHover, folderHovered, deltaMs);

        nvg.drawRect(importX, buttonTop, BUTTON_WIDTH, BUTTON_HEIGHT, PhiTheme.level3());
        nvg.drawRect(importX, buttonTop, BUTTON_WIDTH, BUTTON_HEIGHT,
                PhiTheme.withAlpha(PhiTheme.level4(), this.importHover));

        nvg.drawRect(folderX, buttonTop, BUTTON_WIDTH, BUTTON_HEIGHT, PhiTheme.level3());
        nvg.drawRect(folderX, buttonTop, BUTTON_WIDTH, BUTTON_HEIGHT,
                PhiTheme.withAlpha(PhiTheme.level4(), this.folderHover));

        float labelY = buttonTop + (BUTTON_HEIGHT - NAME_SIZE) * 0.5F;

        nvg.drawTextCentered(IMPORT_LABEL, importX + BUTTON_WIDTH * 0.5F, labelY + 1.0F,
                LABEL_SHADOW, NAME_SIZE, Fonts.REGULAR);
        nvg.drawTextCentered(IMPORT_LABEL, importX + BUTTON_WIDTH * 0.5F, labelY,
                LABEL, NAME_SIZE, Fonts.REGULAR);

        nvg.drawTextCentered(FOLDER_LABEL, folderX + BUTTON_WIDTH * 0.5F, labelY + 1.0F,
                LABEL_SHADOW, NAME_SIZE, Fonts.REGULAR);
        nvg.drawTextCentered(FOLDER_LABEL, folderX + BUTTON_WIDTH * 0.5F, labelY,
                LABEL, NAME_SIZE, Fonts.REGULAR);
    }

    /**
     * @return the texture handle of the thumbnail of an entry (0 when it is not ready).
     */
    private int thumbnail(NanoVGManager nvg, PhiTitleBackgroundLibrary.Entry entry) {
        if (entry.isBuiltin()) {
            return nvg.getRasterImage(BUILTIN_RESOURCE);
        }

        File file = entry.file();

        if (file == null) {
            return 0;
        }

        String key = file.getAbsolutePath() + "|" + file.lastModified() + "|" + file.length();

        if (!this.requested.containsKey(key)) {
            // Only one new image is decoded per frame, so a long list never stalls the screen.
            if (this.decodeBudget <= 0) {
                return 0;
            }

            this.decodeBudget--;

            int image = nvg.getFileImage(file);

            if (image != 0) {
                this.requested.put(key, Boolean.TRUE);
            }

            return image;
        }

        return nvg.getFileImage(file);
    }

    /**
     * @return the pixel size of the image of an entry, or {@code null} when it is unknown.
     */
    private int[] thumbnailSize(NanoVGManager nvg, PhiTitleBackgroundLibrary.Entry entry) {
        if (entry.isBuiltin()) {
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

        File file = entry.file();

        if (file == null) {
            return null;
        }

        return nvg.getFileImageSize(file);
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

        nvg.drawImageRegion(image, x, y, width, height, 0.0F,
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
    private boolean containsButton(float buttonX, float buttonTop, int mouseX, int mouseY) {
        return mouseX >= buttonX && mouseX <= buttonX + BUTTON_WIDTH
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
        float importX = panelX + CONTENT_PADDING;
        float folderX = importX + BUTTON_WIDTH + BUTTON_GAP;

        if (this.containsButton(importX, buttonTop, mouseX, mouseY)) {
            this.importImages();
            return true;
        }

        if (this.containsButton(folderX, buttonTop, mouseX, mouseY)) {
            this.library.openFolder();
            return true;
        }

        List<PhiTitleBackgroundLibrary.Entry> entries = this.library.entries();
        float listTop = PANEL_TOP + CONTENT_PADDING;
        float buttonTopBound = buttonTop - BUTTON_MARGIN;
        float listBottom = buttonTopBound;
        float viewport = Math.max(1.0F, listBottom - listTop);
        float contentHeight = Math.max(0.0F, entries.size() * (ENTRY_HEIGHT + ENTRY_GAP) - ENTRY_GAP);
        this.scrollState.setContentSize(contentHeight, viewport);

        float offset = this.scrollState.getOffset();
        float thumbX = panelX + CONTENT_PADDING;

        for (int i = 0; i < entries.size(); i++) {
            PhiTitleBackgroundLibrary.Entry entry = entries.get(i);
            float entryTop = listTop + i * (ENTRY_HEIGHT + ENTRY_GAP) - offset;

            if (!this.containsEntry(thumbX, entryTop, mouseX, mouseY)) {
                continue;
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
