package org.dpdns.syscrashed.phiclient.gui.hud.editor;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.lwjgl.nanovg.NanoVG;

/**
 * Empty-state panel of the HUD editor
 * (package {@code org.dpdns.syscrashed.phiclient.gui.hud.editor}).
 *
 * <p>The panel is a component so the shared modal entrance can transform and fade the entire
 * empty-state box, including its title, description and Modules action.</p>
 */
public final class HudEditorEmptyState extends PhiComponent {

    private static final float PANEL_PADDING = 12.0F;
    private static final float TITLE_SIZE = 19.0F;
    private static final float DESCRIPTION_SIZE = 12.5F;
    private static final float CONTROL_TEXT_SIZE = 11.5F;
    private static final float OVERLAY_ANIMATION_MS = 260.0F;

    private final PhiSheen actionSheen = new PhiSheen();

    private long lastFrame = System.currentTimeMillis();
    private float uiScale = 1.0F;
    private float panelRadius;
    private float contentCenterX;
    private float titleY;
    private float descriptionY;
    private float actionX;
    private float actionY;
    private float actionWidth;
    private float actionHeight;
    private float visibility;

    /** Creates an empty HUD-editor state panel. */
    public HudEditorEmptyState() {
        super(0.0F, 0.0F, 0.0F, 0.0F);
    }

    /**
     * Copies the current empty-state geometry before drawing.
     *
     * @param geometry current HUD editor layout.
     */
    public void configure(HudEditorLayout geometry) {
        setX(geometry.emptyX());
        setY(geometry.emptyY());
        setWidth(geometry.emptyWidth());
        setHeight(geometry.emptyHeight());
        this.uiScale = geometry.uiScale();
        this.panelRadius = geometry.panelRadius();
        this.contentCenterX = geometry.emptyContentCenterX();
        this.titleY = geometry.emptyTitleY();
        this.descriptionY = geometry.emptyDescriptionY();
        this.actionX = geometry.emptyActionX();
        this.actionY = geometry.emptyActionY();
        this.actionWidth = geometry.emptyActionWidth();
        this.actionHeight = geometry.emptyActionHeight();
    }

    /**
     * Advances the modal-style entrance when the empty state is active.
     *
     * @param active whether no enabled HUD elements are shown.
     */
    public void advance(boolean active) {
        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, Math.max(0.0F, now - this.lastFrame));
        this.lastFrame = now;
        if (!active) {
            this.visibility = 0.0F;
            this.actionSheen.update(false);
            return;
        }
        this.visibility = Math.min(1.0F,
                this.visibility + deltaMs / OVERLAY_ANIMATION_MS);
    }

    /** @return linear visibility of the empty-state panel in {@code [0, 1]}. */
    public float visibility() {
        return this.visibility;
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.width <= 0.0F || this.height <= 0.0F) {
            return;
        }
        nvg.drawSkewRect(this.x, this.y, this.width, this.height,
                this.panelRadius, PhiTheme.level2());

        float padding = PANEL_PADDING * this.uiScale;
        float safeLeft = PhiSkew.contentLeft(this.x, this.height, padding);
        float safeRight = PhiSkew.contentRight(this.x, this.width, padding);
        float textWidth = Math.max(0.0F, safeRight - safeLeft);

        FittedText.drawAligned(nvg, PhiI18n.get("hud.editor.empty.title"),
                this.contentCenterX, this.titleY, textWidth,
                NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_TOP,
                PhiTheme.textPrimary(), TITLE_SIZE * this.uiScale, Fonts.REGULAR);
        FittedText.drawAligned(nvg, PhiI18n.get("hud.editor.empty.description"),
                this.contentCenterX, this.descriptionY, textWidth,
                NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_TOP,
                PhiTheme.textSecondary(), DESCRIPTION_SIZE * this.uiScale, Fonts.REGULAR);

        drawAction(nvg, mouseX, mouseY);
    }

    private void drawAction(NanoVGManager nvg, int mouseX, int mouseY) {
        if (this.actionWidth <= 0.0F || this.actionHeight <= 0.0F) {
            return;
        }

        boolean hovered = PhiSkew.contains(mouseX, mouseY,
                this.actionX, this.actionY, this.actionWidth, this.actionHeight);
        float hoverAmount = hovered ? 1.0F : 0.0F;
        this.actionSheen.update(hovered);
        int background = PhiTheme.mix(PhiTheme.level4(), PhiTheme.level5(), hoverAmount);
        float radius = PhiMetrics.NAV_ITEM_RADIUS * this.uiScale;

        nvg.drawSkewRect(this.actionX, this.actionY, this.actionWidth,
                this.actionHeight, radius, background);
        this.actionSheen.drawSkew(nvg, this.actionX, this.actionY,
                this.actionWidth, this.actionHeight, radius, hoverAmount, PhiTheme.sheen());

        float padding = this.actionHeight * 0.28F;
        float contentLeft = PhiSkew.contentLeft(this.actionX, this.actionHeight, padding);
        float contentRight = PhiSkew.contentRight(this.actionX, this.actionWidth, padding);
        float iconSize = this.actionHeight * 0.44F;
        float textSize = CONTROL_TEXT_SIZE * this.uiScale;
        String text = PhiI18n.get("hud.editor.empty.modules");
        float textWidth = nvg.textWidth(text, textSize, Fonts.REGULAR);
        float gap = 6.0F * this.uiScale;
        float totalWidth = iconSize + gap + textWidth;
        float centerX = this.actionX + this.actionWidth * 0.5F
                + PhiSkew.offset(this.actionHeight) * 0.5F;
        float startX = centerX - totalWidth * 0.5F;
        float centerY = this.actionY + this.actionHeight * 0.5F;
        int iconColor = PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.accent(), hoverAmount);
        int textColor = PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), hoverAmount);

        startX = Math.max(contentLeft, startX);
        float availableTextWidth = Math.max(0.0F,
                contentRight - (startX + iconSize + gap));
        PhiIcons.MODULES.draw(nvg, startX + iconSize * 0.5F, centerY, iconSize, iconColor);
        FittedText.draw(nvg, text, startX + iconSize + gap,
                this.actionY + (this.actionHeight - textSize) * 0.5F,
                availableTextWidth, textColor, textSize, Fonts.REGULAR);
    }
}
