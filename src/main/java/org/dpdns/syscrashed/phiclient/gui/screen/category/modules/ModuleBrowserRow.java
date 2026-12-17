package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.layout.SkewedRect;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;

/**
 * One row of the module dial
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The row contains the module icon, its localized name and, when the module declares settings,
 * a gear button on the right. The selected row is surrounded by a separate translucent frame layer
 * so selection is visible without relying on text color alone. Hover feedback uses the shared
 * {@link PhiSheen}, matching the rest of PhiHub.</p>
 */
public final class ModuleBrowserRow extends PhiComponent {

    /** Receives the actions of a row. */
    public interface Listener {

        /**
         * @param row the row that was selected.
         */
        void onSelected(ModuleBrowserRow row);

        /**
         * @param row the row whose gear button was clicked.
         */
        void onSettingsRequested(ModuleBrowserRow row);
    }

    private final PhiModule module;
    private final PhiIcons icon;
    private final float uiScale;
    private final float cornerRadius;
    private final PhiSheen sheen = new PhiSheen();

    private Listener listener;
    private boolean selected;
    private float visibleTop = Float.NEGATIVE_INFINITY;
    private float visibleBottom = Float.POSITIVE_INFINITY;
    private float gearHover;
    private long lastFrame = System.currentTimeMillis();

    /**
     * @param module       the module represented by the row.
     * @param x            the left x of the bounding box.
     * @param y            the top y of the bounding box.
     * @param width        the bounding width.
     * @param height       the bounding height.
     * @param uiScale      the design scale factor.
     * @param cornerRadius the corner radius of the row shape.
     */
    public ModuleBrowserRow(PhiModule module, float x, float y, float width, float height,
                            float uiScale, float cornerRadius) {
        super(x, y, width, height);
        this.module = module;
        this.icon = ModuleBrowserIcons.iconFor(module);
        this.uiScale = uiScale;
        this.cornerRadius = cornerRadius;
    }

    /** @return the module represented by this row. */
    public PhiModule getModule() {
        return this.module;
    }

    /** @param listener the callback for selection and settings. */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** @param selected whether this row is the current module. */
    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    /**
     * Limits hover and click handling to the part of the row that the dial viewport shows.
     *
     * @param top    the visible top.
     * @param bottom the visible bottom.
     */
    public void setVisibleBounds(float top, float bottom) {
        this.visibleTop = top;
        this.visibleBottom = bottom;
    }

    /** Clears hover feedback when the row leaves the viewport. */
    public void clearHover() {
        setHovered(false);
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
        boolean gearHovered = hasSettings() && insideGear(mouseX, mouseY);
        this.gearHover = approach(this.gearHover, gearHovered, deltaMs);

        if (this.selected) {
            drawSelectionFrame(nvg);
        }

        int background = this.selected ? PhiTheme.level5()
                : PhiTheme.mix(PhiTheme.level3(), PhiTheme.level4(), getHoverProgress());
        nvg.drawSkewRect(this.x, this.y, this.width, this.height, this.cornerRadius, background);
        this.sheen.drawSkew(nvg, this.x, this.y, this.width, this.height, this.cornerRadius,
                getHoverProgress(), PhiTheme.sheen());

        float padding = 14.0F * this.uiScale;
        SkewedRect content = new SkewedRect(this.x, this.y, this.width, this.height, padding);
        float contentLeft = content.contentLeft();
        float contentRight = content.contentRight();
        float iconSize = this.height * 0.44F;
        float iconCenterY = this.y + this.height * 0.5F;

        this.icon.draw(nvg, contentLeft + iconSize * 0.5F, iconCenterY, iconSize,
                this.selected ? PhiTheme.accent() : PhiTheme.textSecondary());

        float gearSize = gearSize();
        float gearX = contentRight - gearSize;
        float textX = contentLeft + iconSize + 10.0F * this.uiScale;
        float textRight = hasSettings() ? gearX - 8.0F * this.uiScale : contentRight;
        float fontSize = 16.0F * this.uiScale;
        float textY = this.y + (this.height - fontSize) * 0.5F;

        FittedText.draw(nvg, PhiI18n.get(this.module.getNameKey()), textX, textY,
                Math.max(0.0F, textRight - textX), PhiTheme.textPrimary(), fontSize, Fonts.REGULAR);

        if (hasSettings()) {
            float gearY = this.y + (this.height - gearSize) * 0.5F;
            int gearBackground = PhiTheme.mix(PhiTheme.level4(), PhiTheme.level5(), this.gearHover);
            nvg.drawRoundedRect(gearX, gearY, gearSize, gearSize,
                    this.uiScale * 8.0F, gearBackground);
            PhiIcons.MORE_SETTINGS.draw(nvg, gearX + gearSize * 0.5F,
                    gearY + gearSize * 0.5F, gearSize * 0.62F,
                    PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.accent(), this.gearHover));
        }
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || mouseY < this.visibleTop || mouseY > this.visibleBottom) {
            return;
        }

        if (hasSettings() && insideGear(mouseX, mouseY)) {
            if (this.listener != null) {
                this.listener.onSettingsRequested(this);
            }
            return;
        }

        if (isInside(mouseX, mouseY) && this.listener != null) {
            this.listener.onSelected(this);
        }
    }

    private void drawSelectionFrame(NanoVGManager nvg) {
        float border = 3.0F * this.uiScale;
        float centerX = this.x + this.width * 0.5F + PhiSkew.offset(this.height) * 0.5F;
        float centerY = this.y + this.height * 0.5F;
        float outerWidth = this.width + border * 2.0F;
        float outerHeight = this.height + border * 2.0F;
        float outerX = centerX - outerWidth * 0.5F - PhiSkew.offset(outerHeight) * 0.5F;
        float outerY = centerY - outerHeight * 0.5F;

        nvg.drawSkewRect(outerX, outerY, outerWidth, outerHeight, this.cornerRadius + border,
                PhiTheme.withAlpha(PhiTheme.accent(), 0.34F));
    }

    private boolean hasSettings() {
        return !this.module.getSettings().isEmpty();
    }

    private float gearSize() {
        return 28.0F * this.uiScale;
    }

    private boolean insideGear(int mouseX, int mouseY) {
        float gearSize = gearSize();
        float padding = 14.0F * this.uiScale;
        float gearX = PhiSkew.contentRight(this.x, this.width, padding) - gearSize;
        float gearY = this.y + (this.height - gearSize) * 0.5F;
        return mouseX >= gearX && mouseX <= gearX + gearSize
                && mouseY >= gearY && mouseY <= gearY + gearSize;
    }

    private static float approach(float current, boolean hovered, float deltaMs) {
        return hovered
                ? Math.min(1.0F, current + deltaMs / 120.0F)
                : Math.max(0.0F, current - deltaMs / 240.0F);
    }
}
