package org.dpdns.syscrashed.phiclient.gui.screen.category.cosmetics;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiCheckIcon;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcon;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;

/**
 * One selectable cosmetic card (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category.cosmetics}).
 *
 * <p>The card follows the global rounded 75/105-degree shape, places the cosmetic's normalized line
 * icon directly on the card surface, and shows its localized name and selected check mark in the
 * lower label row. The None card uses the shared ban icon.</p>
 */
public final class PhiCosmeticCard extends PhiComponent {

    /** Callback invoked when a visible card is clicked. */
    public interface SelectionListener {

        /**
         * @param card the selected card.
         */
        void onSelected(PhiCosmeticCard card);
    }

    /** Callback invoked when the settings action of a configurable cosmetic is clicked. */
    public interface SettingsListener {

        /**
         * @param card the card whose settings were requested.
         */
        void onSettingsRequested(PhiCosmeticCard card);
    }

    private static final float LABEL_SIZE = 12.5F;
    private static final float MARKER_SLOT = 18.0F;
    private static final float MARKER_SIZE = 13.0F;
    private static final float GEAR_SIZE = 18.0F;
    private static final float SELECTION_ANIMATION_MS = 160.0F;
    private static final PhiCheckIcon CHECK_ICON = new PhiCheckIcon();

    private final String cosmeticId;
    private final String displayName;
    private final PhiIcon artworkIcon;
    private final boolean hasSettings;
    private final float uiScale;
    private final CosmeticsLayout geometry;
    private final PhiSheen sheen = new PhiSheen();

    private SelectionListener listener;
    private SettingsListener settingsListener;
    private boolean selected;
    private float selectionAmount;
    private float gearHover;
    private float visibleTop = Float.NEGATIVE_INFINITY;
    private float visibleBottom = Float.POSITIVE_INFINITY;
    private long lastFrame = System.currentTimeMillis();

    /**
     * Creates a card using the current grid geometry.
     *
     * @param cosmeticId stable identifier, or {@code null} for the None card.
     * @param displayName localized card label.
     * @param artworkIcon normalized line icon shared with the navigation entry.
     * @param hasSettings whether this cosmetic exposes a settings subpage.
     * @param uiScale design scale factor.
     * @param geometry current part of the page geometry.
     */
    public PhiCosmeticCard(String cosmeticId, String displayName, PhiIcon artworkIcon,
                           boolean hasSettings, float uiScale, CosmeticsLayout geometry) {
        super(0.0F, 0.0F, geometry.cardWidth(), geometry.cardHeight());
        if (displayName == null || artworkIcon == null || geometry == null) {
            throw new IllegalArgumentException("Cosmetic card fields must not be null.");
        }
        this.cosmeticId = cosmeticId;
        this.displayName = displayName;
        this.artworkIcon = artworkIcon;
        this.hasSettings = hasSettings;
        this.uiScale = uiScale;
        this.geometry = geometry;
    }

    /**
     * @param listener the selection callback.
     */
    public void setSelectionListener(SelectionListener listener) {
        this.listener = listener;
    }

    /**
     * @param listener the settings callback.
     */
    public void setSettingsListener(SettingsListener listener) {
        this.settingsListener = listener;
    }

    /**
     * @return the stable cosmetic identifier, or {@code null} for the None card.
     */
    public String getCosmeticId() {
        return this.cosmeticId;
    }

    /**
     * @param selected whether this card represents the active selection.
     */
    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    /**
     * Limits hover and clicks to the part of the card visible inside the scroll viewport.
     *
     * @param top the visible top y.
     * @param bottom the visible bottom y.
     */
    public void setVisibleBounds(float top, float bottom) {
        this.visibleTop = top;
        this.visibleBottom = bottom;
    }

    /** Clears hover feedback when the card scrolls outside the viewport. */
    public void clearHover() {
        setHovered(false);
        this.sheen.update(false);
    }

    @Override
    protected void updateHover(int mouseX, int mouseY) {
        super.updateHover(mouseX, mouseY);
        if (isHovered() && (mouseY < this.visibleTop || mouseY > this.visibleBottom)) {
            setHovered(false);
        }
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        updateHover(mouseX, mouseY);
        this.sheen.update(isHovered());

        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;
        this.selectionAmount = this.selected
                ? Math.min(1.0F, this.selectionAmount + deltaMs / SELECTION_ANIMATION_MS)
                : Math.max(0.0F, this.selectionAmount - deltaMs / SELECTION_ANIMATION_MS);

        float hover = getHoverProgress();
        this.gearHover = approach(this.gearHover,
                this.hasSettings && insideGear(mouseX, mouseY), deltaMs);

        int idleBackground = PhiTheme.mix(PhiTheme.level3(), PhiTheme.level4(), hover);
        int background = PhiTheme.mix(idleBackground, PhiTheme.level5(), this.selectionAmount);
        nvg.drawSkewRect(this.x, this.y, this.width, this.height, this.geometry.cardRadius(),
                background);
        this.sheen.drawSkew(nvg, this.x, this.y, this.width, this.height,
                this.geometry.cardRadius(),
                hover, PhiTheme.sheen());

        float scale = this.uiScale;
        float padding = this.geometry.cardPadding();
        float previewWidth = this.geometry.previewWidth();
        float previewHeight = this.geometry.previewHeight();
        float previewY = this.y + padding;
        float parentAnchorX = this.x + PhiSkew.offset(this.height);
        float previewAnchorX = parentAnchorX + padding - PhiSkew.SLOPE * padding;
        drawPreview(nvg, previewAnchorX, previewY, previewWidth, previewHeight,
                scale, hover);
        drawLabel(nvg, padding, previewY + previewHeight, scale, hover);
        drawSettingsAction(nvg, hover);
    }

    private void drawPreview(NanoVGManager nvg, float anchorX, float y, float width, float height,
                             float scale, float hover) {
        if (width <= 0.0F || height <= 0.0F) {
            return;
        }

        float centerX = anchorX + width * 0.5F - PhiSkew.SLOPE * height * 0.5F;
        float centerY = y + height * 0.5F;
        float iconSize = Math.max(4.0F * scale,
                Math.min(width * 0.42F, height * 0.64F));
        int iconColor = PhiTheme.mix(
                PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), hover),
                PhiTheme.accent(), this.selectionAmount);
        this.artworkIcon.draw(nvg, centerX, centerY, iconSize, iconColor);
    }

    private void drawSettingsAction(NanoVGManager nvg, float hover) {
        if (!this.hasSettings) {
            return;
        }
        float visibility = Math.max(this.selectionAmount, hover);
        if (visibility <= 0.001F) {
            return;
        }
        float gearSize = gearSize();
        float gearX = gearX();
        float gearY = gearY();
        int color = PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.accent(), this.gearHover);
        PhiIcons.MORE_SETTINGS.draw(nvg, gearX + gearSize * 0.5F,
                gearY + gearSize * 0.5F, gearSize * 0.78F,
                PhiTheme.withAlpha(color, visibility));
    }

    private void drawLabel(NanoVGManager nvg, float padding, float previewBottom, float scale,
                           float hover) {
        float labelSize = LABEL_SIZE * scale;
        float tileBottom = this.y + this.height - padding;
        float labelY = previewBottom
                + (tileBottom - previewBottom - labelSize) * 0.5F;
        float labelCenterY = labelY + labelSize * 0.5F;
        float labelLeft = PhiSkew.leftEdgeAt(this.x, this.y, this.height, labelCenterY)
                + padding;
        float labelRight = PhiSkew.rightEdgeAt(this.x, this.width, this.y, this.height,
                labelCenterY) - padding;
        float markerSlot = MARKER_SLOT * scale;
        float markerSize = MARKER_SIZE * scale;
        float markerCenterX = labelRight - markerSlot * 0.5F;
        float textRight = labelRight - markerSlot;

        int baseColor = PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), hover);
        int textColor = PhiTheme.mix(baseColor, PhiTheme.accent(), this.selectionAmount);
        FittedText.draw(nvg, this.displayName, labelLeft, labelY,
                Math.max(0.0F, textRight - labelLeft), textColor, labelSize, Fonts.REGULAR);

        if (this.selectionAmount > 0.001F) {
            CHECK_ICON.draw(nvg, markerCenterX, labelCenterY, markerSize,
                    PhiTheme.withAlpha(PhiTheme.accent(), this.selectionAmount));
        }
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0
                || mouseY < this.visibleTop || mouseY > this.visibleBottom
                || !isInside(mouseX, mouseY)) {
            return;
        }
        if (this.hasSettings && insideGear(mouseX, mouseY)) {
            if (this.settingsListener != null) {
                this.settingsListener.onSettingsRequested(this);
            }
            return;
        }
        if (this.listener != null) {
            this.listener.onSelected(this);
        }
    }

    private float gearSize() {
        return Math.max(8.0F, GEAR_SIZE * this.uiScale);
    }

    private float gearX() {
        float centerY = this.y + this.geometry.cardPadding() + gearSize() * 0.5F;
        return PhiSkew.rightEdgeAt(this.x, this.width, this.y, this.height, centerY)
                - this.geometry.cardPadding() - gearSize();
    }

    private float gearY() {
        return this.y + this.geometry.cardPadding();
    }

    private boolean insideGear(int mouseX, int mouseY) {
        float gearX = gearX();
        float gearY = gearY();
        float pad = 3.0F * this.uiScale;
        float size = gearSize();
        return mouseX >= gearX - pad && mouseX <= gearX + size + pad
                && mouseY >= gearY - pad && mouseY <= gearY + size + pad;
    }

    private static float approach(float current, boolean hovered, float deltaMs) {
        return hovered
                ? Math.min(1.0F, current + deltaMs / 120.0F)
                : Math.max(0.0F, current - deltaMs / 240.0F);
    }
}
