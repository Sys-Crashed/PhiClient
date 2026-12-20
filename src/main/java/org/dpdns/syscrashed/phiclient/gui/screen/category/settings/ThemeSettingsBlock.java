package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiCheckIcon;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.HoverTint;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiToast;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.settings.PhiUserSettings;

/**
 * The Theme selection block of the Appearance Settings subpage
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 *
 * <p>The block shows two side-by-side theme previews. Every preview shape uses the global
 * 75/105-degree rounded parallelogram language, every preview color is derived from the real
 * {@link PhiTheme.DARK} and {@link PhiTheme.LIGHT} palettes, and nested shapes reduce their corner
 * radius by the inset so their arcs stay concentric. The selected tile reads the active theme from
 * {@link PhiUserSettings} every frame.</p>
 */
public final class ThemeSettingsBlock {

    private static final PhiTheme.Mode[] MODES = {
        PhiTheme.Mode.DARK,
        PhiTheme.Mode.LIGHT
    };

    private static final PhiCheckIcon CHECK_ICON = new PhiCheckIcon();

    private static final float PADDING = 14.0F;
    private static final float TITLE_SIZE = 16.0F;
    private static final float DESCRIPTION_SIZE = 11.5F;
    private static final float TITLE_GAP = 3.0F;
    private static final float SECTION_GAP = 8.0F;
    private static final float TILE_GAP = 10.0F;
    private static final float TILE_INSET = 6.0F;
    private static final float PREVIEW_HEIGHT = 30.0F;
    private static final float LABEL_HEIGHT = 16.0F;
    private static final float MARKER_SLOT = 18.0F;
    private static final float MARKER_SIZE = 13.0F;

    private final PhiUserSettings settings;
    private final PhiToast toast;
    private final PhiSheen[] sheens = new PhiSheen[MODES.length];
    private final float[] hoverAmounts = new float[MODES.length];

    private float x;
    private float y;
    private float width;
    private float height;
    private float uiScale = 1.0F;
    private float cornerRadius;
    private long lastFrame = System.currentTimeMillis();

    /**
     * @param settings the semantic settings facade.
     * @param toast    the shared toast used for save failures.
     */
    public ThemeSettingsBlock(PhiUserSettings settings, PhiToast toast) {
        if (settings == null) {
            throw new IllegalArgumentException("User settings must not be null.");
        }
        this.settings = settings;
        this.toast = toast;
        for (int i = 0; i < this.sheens.length; i++) {
            this.sheens[i] = new PhiSheen();
        }
    }

    /**
     * Updates the block geometry.
     *
     * @param x            the left x of the block's bounding box.
     * @param y            the top y of the block.
     * @param width        the bounding width of the block.
     * @param height       the height of the block.
     * @param uiScale      the design scale factor.
     * @param cornerRadius the scaled corner radius.
     */
    public void configure(float x, float y, float width, float height, float uiScale,
                          float cornerRadius) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.uiScale = uiScale;
        this.cornerRadius = cornerRadius;
    }

    /**
     * Draws the block, its two previews and the selected marker.
     *
     * @param nvg          the NanoVG context.
     * @param mouseX       the pointer x.
     * @param mouseY       the pointer y.
     * @param partialTicks the render interpolation factor.
     */
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.width <= 0.0F || this.height <= 0.0F) {
            return;
        }

        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;
        int hovered = tileAt(mouseX, mouseY);
        for (int i = 0; i < this.sheens.length; i++) {
            this.sheens[i].update(i == hovered);
            this.hoverAmounts[i] = HoverTint.approach(this.hoverAmounts[i], i == hovered,
                    deltaMs);
        }

        nvg.drawSkewRect(this.x, this.y, this.width, this.height, this.cornerRadius,
                PhiTheme.level3());

        float scale = this.uiScale;
        float padding = PADDING * scale;
        float contentLeft = PhiSkew.contentLeft(this.x, this.height, padding);
        float contentRight = PhiSkew.contentRight(this.x, this.width, padding);
        float contentWidth = Math.max(0.0F, contentRight - contentLeft);
        float titleSize = TITLE_SIZE * scale;
        float descriptionSize = DESCRIPTION_SIZE * scale;
        float titleY = this.y + padding * 0.85F;
        float descriptionY = titleY + titleSize + TITLE_GAP * scale;

        FittedText.draw(nvg, PhiI18n.get("settings.theme.title"), contentLeft, titleY,
                contentWidth, PhiTheme.textPrimary(), titleSize, Fonts.REGULAR);
        FittedText.draw(nvg, PhiI18n.get("settings.theme.desc"), contentLeft, descriptionY,
                contentWidth, PhiTheme.textSecondary(), descriptionSize, Fonts.REGULAR);

        float tileTop = descriptionY + descriptionSize + SECTION_GAP * scale;
        float tileGap = TILE_GAP * scale;
        float tileInset = TILE_INSET * scale;
        float tileRowLeft = PhiSkew.leftEdgeAt(this.x, this.y, this.height, tileTop)
                + tileInset;
        float tileRowWidth = Math.max(0.0F, this.width - tileInset * 2.0F);
        float tileWidth = Math.max(0.0F, (tileRowWidth - tileGap) / MODES.length);
        float tileHeight = Math.max(0.0F, this.y + this.height - tileInset - tileTop);
        if (tileWidth <= 0.0F || tileHeight <= 0.0F) {
            return;
        }

        PhiTheme.Mode activeMode = this.settings.theme();
        for (int i = 0; i < MODES.length; i++) {
            float anchorX = tileRowLeft + i * (tileWidth + tileGap);
            float tileX = anchorX - PhiSkew.offset(tileHeight);
            drawTile(nvg, MODES[i], activeMode, tileX, tileTop, tileWidth, tileHeight,
                    this.hoverAmounts[i]);
        }
    }

    /**
     * Handles a click on one of the theme previews.
     *
     * @param mouseX      the click x.
     * @param mouseY      the click y.
     * @param mouseButton the mouse button index.
     */
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return;
        }
        int index = tileAt(mouseX, mouseY);
        if (index < 0) {
            return;
        }

        this.sheens[index].restart();
        if (!this.settings.setTheme(MODES[index]) && this.toast != null) {
            this.toast.show(PhiI18n.get("toast.theme.title"),
                    PhiI18n.get("settings.save_failed"));
        }
    }

    private void drawTile(NanoVGManager nvg, PhiTheme.Mode mode, PhiTheme.Mode activeMode,
                          float tileX, float tileY, float tileWidth, float tileHeight,
                          float hover) {
        int index = mode == MODES[0] ? 0 : 1;
        boolean selected = mode == activeMode;
        float scale = this.uiScale;
        float padding = TILE_INSET * scale;
        float tileRadius = Math.max(0.0F, this.cornerRadius - padding);
        int base = selected ? PhiTheme.level5()
                : PhiTheme.mix(PhiTheme.level2(), PhiTheme.level4(), hover);
        nvg.drawSkewRect(tileX, tileY, tileWidth, tileHeight, tileRadius, base);
        this.sheens[index].drawSkew(nvg, tileX, tileY, tileWidth, tileHeight,
                tileRadius, hover, PhiTheme.sheen());

        float tileAnchorX = tileX + PhiSkew.offset(tileHeight);
        float previewY = tileY + padding;
        float previewAnchorX = tileAnchorX + padding - PhiSkew.SLOPE * padding;
        float previewWidth = Math.max(0.0F, tileWidth - padding * 2.0F);
        float previewHeight = Math.min(PREVIEW_HEIGHT * scale,
                Math.max(0.0F, tileHeight - padding * 2.0F - LABEL_HEIGHT * scale));
        float previewRadius = Math.max(0.0F, tileRadius - padding);

        drawPreview(nvg, mode.palette(), previewAnchorX, previewY, previewWidth, previewHeight,
                previewRadius, scale);

        float labelSize = 12.0F * scale;
        float previewBottom = previewY + previewHeight;
        float tileBottom = tileY + tileHeight - padding;
        float labelY = previewBottom + (tileBottom - previewBottom - labelSize) * 0.5F;
        float labelCenterY = labelY + labelSize * 0.5F;
        float labelLeft = PhiSkew.leftEdgeAt(tileX, tileY, tileHeight, labelCenterY) + padding;
        float labelRight = PhiSkew.rightEdgeAt(tileX, tileWidth, tileY, tileHeight, labelCenterY)
                - padding;
        float markerSize = MARKER_SIZE * scale;
        float markerSlot = MARKER_SLOT * scale;
        float markerCenterX = labelRight - markerSlot * 0.5F;
        float textRight = labelRight - markerSlot;
        int labelColor = selected ? PhiTheme.accent()
                : PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), hover);
        String labelKey = mode == PhiTheme.Mode.DARK ? "theme.dark" : "theme.light";

        FittedText.draw(nvg, PhiI18n.get(labelKey), labelLeft, labelY,
                Math.max(0.0F, textRight - labelLeft), labelColor, labelSize, Fonts.REGULAR);
        if (selected) {
            CHECK_ICON.draw(nvg, markerCenterX, labelCenterY,
                    markerSize, PhiTheme.accent());
        }
    }

    private static void drawPreview(NanoVGManager nvg, PhiTheme.Palette palette,
                                    float x, float y, float width, float height,
                                    float previewRadius, float scale) {
        if (width <= 0.0F || height <= 0.0F) {
            return;
        }

        drawSkewAnchored(nvg, x, y, width, height, previewRadius, palette.level1);

        float inset = Math.max(1.0F, 2.0F * scale);
        float innerWidth = Math.max(0.0F, width - inset * 2.0F);
        float innerHeight = Math.max(0.0F, height - inset * 2.0F);
        if (innerWidth <= 0.0F || innerHeight <= 0.0F) {
            return;
        }

        float innerAnchorX = x + inset - PhiSkew.SLOPE * inset;
        float innerY = y + inset;
        float innerRadius = Math.max(0.0F, previewRadius - inset);
        float bandWidth = innerWidth * 0.26F;
        drawSkewAnchored(nvg, innerAnchorX, innerY, bandWidth, innerHeight,
                innerRadius, palette.level2);

        float cardX = innerAnchorX + innerWidth * 0.34F;
        float cardWidth = innerWidth * 0.58F;
        float cardHeight = innerHeight * 0.40F;
        drawSkewAnchored(nvg, cardX, innerY, cardWidth, cardHeight,
                innerRadius, palette.level3);

        float barHeight = Math.max(1.5F, innerHeight * 0.12F);
        float barY = innerY + innerHeight * 0.60F;
        float barRadius = Math.max(0.0F, Math.min(innerRadius, barHeight * 0.45F));
        drawSkewAnchored(nvg, cardX, barY, innerWidth * 0.20F, barHeight,
                barRadius, palette.accent);
        drawSkewAnchored(nvg, cardX + innerWidth * 0.26F, barY, innerWidth * 0.22F,
                barHeight, barRadius, palette.textPrimary);

        float secondaryHeight = Math.max(1.0F, barHeight * 0.65F);
        float secondaryRadius = Math.max(0.0F,
                Math.min(innerRadius, secondaryHeight * 0.45F));
        drawSkewAnchored(nvg, cardX, barY + innerHeight * 0.22F, innerWidth * 0.32F,
                secondaryHeight, secondaryRadius, palette.textSecondary);
    }

    /**
     * Draws a rounded parallelogram from its top-left anchor. The shared skew helper expects the
     * bounding left x at the bottom edge, so the anchor is shifted by the shape's own shear offset.
     */
    private static void drawSkewAnchored(NanoVGManager nvg, float anchorX, float y,
                                         float width, float height, float radius, int color) {
        if (width <= 0.0F || height <= 0.0F) {
            return;
        }
        nvg.drawSkewRect(anchorX - PhiSkew.offset(height), y, width, height, radius, color);
    }

    private int tileAt(float mouseX, float mouseY) {
        if (this.width <= 0.0F || this.height <= 0.0F) {
            return -1;
        }

        float scale = this.uiScale;
        float padding = PADDING * scale;
        float titleSize = TITLE_SIZE * scale;
        float descriptionSize = DESCRIPTION_SIZE * scale;
        float titleY = this.y + padding * 0.85F;
        float descriptionY = titleY + titleSize + TITLE_GAP * scale;
        float tileTop = descriptionY + descriptionSize + SECTION_GAP * scale;
        float tileGap = TILE_GAP * scale;
        float tileInset = TILE_INSET * scale;
        float tileRowLeft = PhiSkew.leftEdgeAt(this.x, this.y, this.height, tileTop)
                + tileInset;
        float tileRowWidth = Math.max(0.0F, this.width - tileInset * 2.0F);
        float tileWidth = Math.max(0.0F, (tileRowWidth - tileGap) / MODES.length);
        float tileHeight = Math.max(0.0F, this.y + this.height - tileInset - tileTop);
        if (tileWidth <= 0.0F || tileHeight <= 0.0F) {
            return -1;
        }

        for (int i = 0; i < MODES.length; i++) {
            float anchorX = tileRowLeft + i * (tileWidth + tileGap);
            float tileX = anchorX - PhiSkew.offset(tileHeight);
            if (PhiSkew.contains(mouseX, mouseY, tileX, tileTop, tileWidth, tileHeight)) {
                return i;
            }
        }
        return -1;
    }
}
