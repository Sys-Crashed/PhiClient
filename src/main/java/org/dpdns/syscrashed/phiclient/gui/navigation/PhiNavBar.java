package org.dpdns.syscrashed.phiclient.gui.navigation;

import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.render.PhiLogoRenderer;
import org.dpdns.syscrashed.phiclient.gui.screen.category.PhiCategory;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.HoverTint;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiTooltip;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;

/**
 * The navigation band of the PhiHub (package {@code org.dpdns.syscrashed.phiclient.gui.navigation}).
 *
 * <p>The band lives on the <b>left</b> side of the hub and follows the slanted left edge of the window.
 * Every entry is a parallelogram of the global shape family whose left edge lies exactly on that
 * slanted edge, so the band keeps a constant width at every height. The entries share one vertical
 * alignment line on their left side.</p>
 *
 * <p>Interaction (design specification): the entries show their icon only, they are transparent by
 * default, use the hover level when the pointer is over them and the selected level (plus the accent
 * color for the icon) when they are the active page. A press produces a short 0.08 s feedback. There
 * is no disabled state - a feature that is not available is simply not listed.</p>
 *
 * <p>At the top of the band sits the brand mark of the client: it is a plain square that is centered
 * on the axis of the band and that is <b>not</b> sheared, so the diamond and the glow of the logo keep
 * their shape. The mark is purely decorative - it is not listed as an entry, it has no hover, no
 * click and no tooltip - and the entries start below it.</p>
 *
 * <p>A separate action button sits at the bottom of the band. It is not a category: pressing it
 * asks the hub to exit and hand off to the fullscreen blurred HUD editor, matching SoarClient's
 * layout button.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #setCategories(List)} / {@link #setSelectionListener(SelectionListener)} /
 *       {@link #setHudEditorListener(ActionListener)} - configuration.</li>
 *   <li>{@link #setSelected(PhiCategory)} / {@link #getSelected()} - the active page.</li>
 *   <li>{@link #layout(PhiHubLayout)} - recomputes the geometry of the entries.</li>
 *   <li>{@link #update(int, int, float)} - the hover detection and the tooltip.</li>
 *   <li>{@link #draw(NanoVGManager, int, int, float)} / {@link #drawTooltip(NanoVGManager, int, int)}
 *       - rendering.</li>
 *   <li>{@link #mouseClicked(int, int, int)} / {@link #mouseReleased(int, int, int)} - interaction.</li>
 * </ul>
 */
public class PhiNavBar {

    /** Callback that is invoked when the user selects a navigation entry. */
    public interface SelectionListener {
        /**
         * @param category the entry that was selected.
         */
        void onCategorySelected(PhiCategory category);
    }

    /** Callback that is invoked by the bottom HUD-editor action button. */
    public interface ActionListener {

        /** Called when the user releases the HUD-editor button inside its hit area. */
        void onAction();
    }

    /** Duration of the press feedback. */
    private static final float PRESS_FEEDBACK_MS = 80.0F;

    /** The progress the reveal starts with, so a quick movement over the entry is visible. */
    private static final float HOVER_MIN_START = 0.18F;

    private final List<PhiCategory> categories = new ArrayList<PhiCategory>();

    private final PhiTooltip tooltip = new PhiTooltip();

    /** The brand mark at the top of the band. */
    private final PhiLogoRenderer logo = new PhiLogoRenderer();

    private SelectionListener listener;
    private ActionListener hudEditorListener;

    private PhiCategory selected;

    private float itemHeight;
    private float itemSpacing;
    private float itemsTopY;

    /** The brand mark at the top of the band (a plain square that is not sheared). */
    private float logoSize;

    /** The top y of the brand mark. */
    private float logoTop;

    /** The x of the center of the brand mark. */
    private float logoCenterX;

    private float[] itemTops = new float[0];
    private float[] itemWidths = new float[0];
    private float[] itemLeftXs = new float[0];

    private float actionTop;
    private float actionLeftX;
    private float actionWidth;
    private float actionHeight;

    private int hoveredIndex = -1;
    private int pressedIndex = -1;
    private int pressTargetIndex = -1;
    private boolean actionHovered;
    private boolean actionPressed;
    private long pressStart;

    private float tooltipAnchorX;
    private float tooltipAnchorY;

    /** Progress of the hover reveal of the active entry (0 = no hover, 1 = fully hovered). */
    private float hoverAmount;

    /** The entry the hover reveal belongs to (it stays there while the reveal fades out). */
    private int revealIndex = -1;

    /** The sheen of the entry the pointer entered most recently. */
    private final PhiSheen sheen = new PhiSheen();
    private final PhiSheen actionSheen = new PhiSheen();

    private int hoverIndexPrev = -1;

    /**
     * @return the entries of the navigation band.
     */
    public List<PhiCategory> getCategories() {
        return this.categories;
    }

    /**
     * Replaces the entries of the navigation band.
     *
     * @param categories the new entries (in display order).
     */
    public void setCategories(List<PhiCategory> categories) {
        this.categories.clear();
        this.categories.addAll(categories);

        this.itemTops = new float[this.categories.size()];
        this.itemWidths = new float[this.categories.size()];
        this.itemLeftXs = new float[this.categories.size()];
    }

    /**
     * @param listener the callback that receives the selected entry.
     */
    public void setSelectionListener(SelectionListener listener) {
        this.listener = listener;
    }

    /**
     * @param listener callback invoked when the HUD-editor action button is pressed.
     */
    public void setHudEditorListener(ActionListener listener) {
        this.hudEditorListener = listener;
    }

    /**
     * @param category the entry that should be marked as active (may be null).
     */
    public void setSelected(PhiCategory category) {
        this.selected = category;
    }

    /**
     * @return the entry that is currently active.
     */
    public PhiCategory getSelected() {
        return this.selected;
    }

    /**
     * @return the number of navigation entries positioned by the last layout pass.
     */
    public int getItemCount() {
        return this.categories.size();
    }

    /**
     * @param index navigation entry index.
     * @return the top y of that entry, or {@code 0} when the index is out of range.
     */
    public float getItemTop(int index) {
        return index >= 0 && index < this.itemTops.length ? this.itemTops[index] : 0.0F;
    }

    /**
     * @param index navigation entry index.
     * @return the left x of that entry, or {@code 0} when the index is out of range.
     */
    public float getItemLeftX(int index) {
        return index >= 0 && index < this.itemLeftXs.length ? this.itemLeftXs[index] : 0.0F;
    }

    /**
     * @param index navigation entry index.
     * @return the bounding width of that entry, or {@code 0} when the index is out of range.
     */
    public float getItemWidth(int index) {
        return index >= 0 && index < this.itemWidths.length ? this.itemWidths[index] : 0.0F;
    }

    /** @return the shared navigation entry height. */
    public float getItemHeight() {
        return this.itemHeight;
    }

    /** @return the top y of the bottom HUD-editor action. */
    public float getActionTop() {
        return this.actionTop;
    }

    /** @return the left x of the bottom HUD-editor action. */
    public float getActionLeftX() {
        return this.actionLeftX;
    }

    /** @return the bounding width of the bottom HUD-editor action. */
    public float getActionWidth() {
        return this.actionWidth;
    }

    /** @return the height of the bottom HUD-editor action. */
    public float getActionHeight() {
        return this.actionHeight;
    }

    /**
     * Recomputes the geometry of the entries for the current hub layout.
     *
     * @param layout the current geometry of the hub.
     */
    public void layout(PhiHubLayout layout) {
        this.itemHeight = PhiMetrics.NAV_ITEM_HEIGHT * layout.getUiScale();
        this.itemSpacing = PhiMetrics.NAV_ITEM_SPACING * layout.getUiScale();

        // The brand mark sits in a uniform frame: the gaps above and below the square equal its
        // horizontal margin, so the mark has the same distance to every edge of the band. It is a
        // plain square that is centered on the axis of the slanted band, so it stays inside the
        // band at every height - the band leans to the right, but the square does not.
        this.logoSize = PhiMetrics.NAV_LOGO_SIZE * layout.getUiScale();

        // The horizontal margin of the square inside the band (measured at the height of its
        // center, where the slanted edge shifts it by half the slope offset).
        float margin = Math.max(0.0F, (layout.getBandWidth() - this.logoSize) * 0.5F);

        this.logoTop = layout.getHubY() + margin;
        this.logoCenterX = layout.getBandOuterEdgeXAt(this.logoTop + this.logoSize * 0.5F)
                + layout.getBandWidth() * 0.5F;

        // The entries start below the mark with the same margin that frames it.
        this.itemsTopY = this.logoTop + this.logoSize + margin;

        float padding = PhiMetrics.NAV_PADDING * layout.getUiScale();
        float width = Math.max(1.0F, layout.getBandWidth() - padding * 2.0F);

        for (int i = 0; i < this.categories.size(); i++) {
            float top = this.itemsTopY + i * (this.itemHeight + this.itemSpacing);
            this.itemTops[i] = top;
            this.itemWidths[i] = width;

            // The band is a ribbon of constant width that hugs the slanted left edge of the hub, so
            // every entry starts a little further to the right the higher it is placed.
            this.itemLeftXs[i] = layout.getBandOuterEdgeXAt(top + this.itemHeight) + padding;
        }

        // Keep the regular navigation width and height, then translate the bottom action downward
        // so the same navigation padding frames its left, right and bottom edges.
        float hubBottom = layout.getHubY() + layout.getHubHeight();
        this.actionWidth = width;
        this.actionHeight = this.itemHeight;
        this.actionTop = hubBottom - padding - this.actionHeight;
        this.actionLeftX = layout.getBandOuterEdgeXAt(this.actionTop + this.actionHeight)
                + padding;
    }

    /**
     * Updates the hover state, the scroll inertia and the tooltip.
     *
     * @param mouseX   the pointer x.
     * @param mouseY   the pointer y.
     * @param deltaMs  the time in milliseconds since the previous frame.
     */
    public void update(int mouseX, int mouseY, float deltaMs) {
        if (this.pressedIndex >= 0 && System.currentTimeMillis() - this.pressStart > PRESS_FEEDBACK_MS) {
            // The short press feedback has expired, but the button is still held down.
            this.pressedIndex = -1;
        }

        this.hoveredIndex = findEntry(mouseX, mouseY);
        this.actionHovered = this.hoveredIndex < 0 && containsAction(mouseX, mouseY);
        this.actionSheen.update(this.actionHovered);

        // Animate the hover reveal toward the active entry.
        if (this.hoveredIndex >= 0) {
            if (this.hoverIndexPrev != this.hoveredIndex) {
                // The pointer entered another entry: the reveal spreads from the new position.
                this.revealIndex = this.hoveredIndex;
                this.sheen.restart();

                // The reveal does not start at a single point, it already covers a small area when
                // the pointer only passes over the entry for a moment.
                this.hoverAmount = Math.max(this.hoverAmount, HOVER_MIN_START);
            }

            // The reveal grows quickly ...
            this.hoverAmount = HoverTint.navApproach(this.hoverAmount, true, deltaMs);
        } else {
            // ... and fades out slowly, so it stays visible long enough to be seen. The entry it
            // belongs to is kept until the reveal has faded away completely.
            this.hoverAmount = HoverTint.navApproach(this.hoverAmount, false, deltaMs);
        }

        this.hoverIndexPrev = this.hoveredIndex;

        String text = "";
        boolean showTooltip = false;

        if (this.hoveredIndex >= 0) {
            PhiCategory category = this.categories.get(this.hoveredIndex);
            text = category.getDisplayName();
            showTooltip = true;

            float top = this.itemTops[this.hoveredIndex];
            float width = this.itemWidths[this.hoveredIndex];
            float offset = PhiSkew.offset(this.itemHeight);

            // The anchor is only updated while an entry is hovered. When the pointer leaves, the
            // tooltip keeps its position and fades out in place instead of following the mouse.
            this.tooltipAnchorX = this.itemLeftXs[this.hoveredIndex] + width * 0.5F + offset * 0.5F;
            this.tooltipAnchorY = top + this.itemHeight * 0.5F;
        } else if (this.actionHovered && this.actionWidth > 0.0F) {
            text = PhiI18n.get("hud.editor.button");
            showTooltip = true;
            this.tooltipAnchorX = this.actionLeftX + this.actionWidth * 0.5F
                    + PhiSkew.offset(this.actionHeight) * 0.5F;
            this.tooltipAnchorY = this.actionTop + this.actionHeight * 0.5F;
        }

        this.tooltip.update(text, showTooltip, deltaMs);
    }

    /**
     * Draws the entries of the navigation band.
     *
     * @param nvg          the NanoVG drawing context.
     * @param mouseX       the pointer x.
     * @param mouseY       the pointer y.
     * @param partialTicks the render interpolation factor.
     */
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        float uiScale = this.itemHeight / Math.max(1.0F, PhiMetrics.NAV_ITEM_HEIGHT);
        float iconSize = PhiMetrics.NAV_ICON_SIZE * uiScale;
        float radius = PhiMetrics.NAV_ITEM_RADIUS * uiScale;
        float offset = PhiSkew.offset(this.itemHeight);

        // The brand mark at the top of the band. It is purely decorative: it is drawn before the
        // entries and takes no part in the hover, the hit testing or the tooltip.
        if (this.logoSize > 0.0F) {
            this.logo.draw(nvg, this.logoCenterX, this.logoTop, this.logoSize);
        }

        for (int i = 0; i < this.categories.size(); i++) {
            PhiCategory category = this.categories.get(i);
            boolean isSelected = category == this.selected;
            boolean isHovered = i == this.hoveredIndex;

            float top = this.itemTops[i];
            float width = this.itemWidths[i];

            if (width <= 0.0F) {
                continue;
            }

            // Base background: the selected entry uses the selected level, otherwise the card level.
            int base = isSelected ? PhiTheme.level5() : PhiTheme.level3();
            nvg.drawSkewRect(this.itemLeftXs[i], top, width, this.itemHeight, radius, base);

            // A sheen sweeps along the slanted axis, then a faint tint marks the hover. A press
            // flashes the accent. The entry keeps its feedback while the tint fades out.
            // The sweep plays to the end even when the pointer only passed over the entry: the tint
            // fades out with the hover, but the band must not stop halfway.
            if (i == this.revealIndex && (this.hoverAmount > 0.001F || this.sheen.isSweeping())) {
                int revealColor = (i == this.pressedIndex)
                        ? PhiTheme.accent()
                        : (isSelected ? PhiTheme.mix(PhiTheme.level5(), PhiTheme.accent(), 0.45F) : PhiTheme.level4());
                this.sheen.drawSkew(nvg, this.itemLeftXs[i], top, width, this.itemHeight, radius,
                        this.hoverAmount, revealColor);
            }

            int iconColor = isSelected ? PhiTheme.accent() : (isHovered ? PhiTheme.textPrimary() : PhiTheme.textSecondary());
            float centerX = this.itemLeftXs[i] + width * 0.5F + offset * 0.5F;
            float centerY = top + this.itemHeight * 0.5F;

            category.getIcon().draw(nvg, centerX, centerY, iconSize, iconColor);
        }

        drawHudEditorButton(nvg, uiScale, iconSize, radius);
    }

    private void drawHudEditorButton(NanoVGManager nvg, float uiScale, float iconSize,
            float radius) {
        if (this.actionWidth <= 0.0F || this.actionHeight <= 0.0F) {
            return;
        }

        float accentMix = this.actionPressed ? 0.42F : (this.actionHovered ? 0.28F : 0.14F);
        int background = PhiTheme.mix(PhiTheme.level3(), PhiTheme.accent(), accentMix);
        nvg.drawSkewRect(this.actionLeftX, this.actionTop, this.actionWidth, this.actionHeight,
                radius, background);
        this.actionSheen.drawSkew(nvg, this.actionLeftX, this.actionTop, this.actionWidth,
                this.actionHeight, radius, this.actionHovered ? 1.0F : 0.0F, PhiTheme.sheen());

        float centerX = this.actionLeftX + this.actionWidth * 0.5F
                + PhiSkew.offset(this.actionHeight) * 0.5F;
        float centerY = this.actionTop + this.actionHeight * 0.5F;
        int iconColor = this.actionHovered || this.actionPressed
                ? PhiTheme.accent() : PhiTheme.textPrimary();
        PhiIcons.HUD.draw(nvg, centerX, centerY, iconSize, iconColor);
    }

    /**
     * Draws the tooltip of the hovered entry (called after the content so that it stays on top).
     *
     * @param nvg          the NanoVG drawing context.
     * @param screenWidth  the width of the game window.
     * @param screenHeight the height of the game window.
     */
    public void drawTooltip(NanoVGManager nvg, int screenWidth, int screenHeight) {
        if (!this.tooltip.isVisible()) {
            return;
        }

        float uiScale = this.itemHeight / Math.max(1.0F, PhiMetrics.NAV_ITEM_HEIGHT);
        this.tooltip.draw(nvg, this.tooltipAnchorX, this.tooltipAnchorY, screenWidth, screenHeight, uiScale);
    }

    /**
     * Handles a mouse click on the navigation band.
     *
     * @param mouseX      the click x.
     * @param mouseY      the click y.
     * @param mouseButton the mouse button index.
     * @return true if the click was consumed by the navigation band.
     */
    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return false;
        }

        if (containsAction(mouseX, mouseY)) {
            this.actionPressed = true;
            return true;
        }

        int index = findEntry(mouseX, mouseY);
        if (index < 0) {
            return false;
        }

        this.pressedIndex = index;
        this.pressTargetIndex = index;
        this.pressStart = System.currentTimeMillis();
        return true;
    }

    /**
     * Handles a mouse release on the navigation band, selecting a released category or invoking
     * the bottom HUD-editor action button.
     *
     * @param mouseX      the release x.
     * @param mouseY      the release y.
     * @param mouseButton the mouse button index.
     * @return true if the release was consumed by the navigation band.
     */
    public boolean mouseReleased(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return false;
        }

        if (this.actionPressed) {
            this.actionPressed = false;
            if (containsAction(mouseX, mouseY) && this.hudEditorListener != null) {
                this.hudEditorListener.onAction();
            }
            return true;
        }

        if (this.pressTargetIndex < 0) {
            return false;
        }

        int index = findEntry(mouseX, mouseY);
        int pressed = this.pressTargetIndex;

        this.pressedIndex = -1;
        this.pressTargetIndex = -1;

        if (index >= 0 && index == pressed) {
            PhiCategory category = this.categories.get(index);
            this.selected = category;

            if (this.listener != null) {
                this.listener.onCategorySelected(category);
            }
        }

        return true;
    }

    /**
     * @param mouseX the pointer x.
     * @param mouseY the pointer y.
     * @return the index of the entry below the pointer (-1 if there is none).
     */
    private int findEntry(int mouseX, int mouseY) {
        for (int i = 0; i < this.categories.size(); i++) {
            if (PhiSkew.contains(mouseX, mouseY, this.itemLeftXs[i], this.itemTops[i], this.itemWidths[i], this.itemHeight)) {
                return i;
            }
        }

        return -1;
    }

    private boolean containsAction(float mouseX, float mouseY) {
        return this.actionWidth > 0.0F && this.actionHeight > 0.0F
                && PhiSkew.contains(mouseX, mouseY, this.actionLeftX, this.actionTop,
                        this.actionWidth, this.actionHeight);
    }
}
