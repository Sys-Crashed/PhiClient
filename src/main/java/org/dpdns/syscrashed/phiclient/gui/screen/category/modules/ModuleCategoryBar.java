package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.HoverTint;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;

/**
 * The category filter row of the module browser
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The row contains the localized "All" chip followed only by categories that actually exist in
 * the current module registry. Every tab derives its width from the measured label plus horizontal
 * padding and the skew offset, so short and long labels keep their natural width. Selected and
 * hovered states use the same slanted-chip language as the rest of PhiHub; tabs that do not fit the
 * row are clipped instead of wrapping.</p>
 */
public final class ModuleCategoryBar extends PhiComponent {

    /** Receives the selected category, where {@code null} means all modules. */
    public interface Listener {

        /**
         * @param category the selected category, or {@code null} for All.
         */
        void onSelected(PhiModuleCategory category);
    }

    private static final class Tab {

        private PhiModuleCategory category;
        private String label;
        private float x;
        private float width;
        private float hoverAmount;
        private float selectedAmount;
        private final PhiSheen sheen = new PhiSheen();
    }

    private final List<Tab> tabs = new ArrayList<Tab>();
    private List<PhiModuleCategory> categories = Collections.emptyList();
    private PhiModuleCategory selectedCategory;
    private Listener listener;
    private float uiScale = 1.0F;
    private boolean rebuild = true;
    private long lastFrame = System.currentTimeMillis();

    /**
     * Creates an unconfigured category row.
     */
    public ModuleCategoryBar() {
        super(0.0F, 0.0F, 0.0F, 0.0F);
    }

    /**
     * Updates the row geometry for the current hub layout.
     *
     * @param x       the left x of the bounding box.
     * @param y       the top y of the bounding box.
     * @param width   the bounding width.
     * @param height  the bounding height.
     * @param uiScale the design scale factor.
     */
    public void configure(float x, float y, float width, float height, float uiScale) {
        setX(x);
        setY(y);
        setWidth(width);
        setHeight(height);
        this.uiScale = uiScale;
        this.tabs.clear();
        this.rebuild = true;
    }

    /**
     * @param listener the category selection callback.
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * Replaces the available categories and synchronizes the selected category.
     *
     * @param categories the non-empty categories in display order.
     * @param selected   the selected category, or {@code null} for All.
     */
    public void setOptions(List<PhiModuleCategory> categories, PhiModuleCategory selected) {
        List<PhiModuleCategory> copy = categories != null
                ? new ArrayList<PhiModuleCategory>(categories)
                : Collections.<PhiModuleCategory>emptyList();
        if (!copy.equals(this.categories)) {
            this.categories = copy;
            this.tabs.clear();
            this.rebuild = true;
        }
        this.selectedCategory = selected;
    }

    /**
     * @param pointX the point x.
     * @param pointY the point y.
     * @return true when the point is inside one of the visible tabs.
     */
    public boolean contains(float pointX, float pointY) {
        for (Tab tab : this.tabs) {
            if (!Float.isNaN(tab.x)
                    && PhiSkew.contains(pointX, pointY, tab.x, this.y, tab.width, this.height)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.width <= 0.0F || this.height <= 0.0F) {
            return;
        }
        if (this.rebuild) {
            buildTabs(nvg);
        }

        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;
        float radius = PhiMetrics.NAV_ITEM_RADIUS * this.uiScale;
        float gap = 6.0F * this.uiScale;
        float textSize = PhiMetrics.FONT_BODY * this.uiScale;

        nvg.save();
        // Keep the row in the same shear space as the caller's clip before intersecting it.
        NvgScope.skewTo(nvg, this.x + PhiSkew.offset(this.height), this.y);
        nvg.intersectScissor(-1.0F, -1.0F, this.width + 2.0F, this.height + 2.0F);
        NvgScope.unskewFrom(nvg, this.x + PhiSkew.offset(this.height), this.y);

        float cursor = this.x;
        for (Tab tab : this.tabs) {
            if (cursor + tab.width > this.x + this.width + 0.01F) {
                break;
            }

            boolean hovered = PhiSkew.contains(mouseX, mouseY, cursor, this.y,
                    tab.width, this.height);
            boolean selected = tab.category == this.selectedCategory;
            tab.hoverAmount = HoverTint.approach(tab.hoverAmount, hovered, deltaMs);
            tab.selectedAmount = selected
                    ? Math.min(1.0F, tab.selectedAmount + deltaMs / 160.0F)
                    : Math.max(0.0F, tab.selectedAmount - deltaMs / 160.0F);
            tab.sheen.update(hovered);

            int background = PhiTheme.mix(
                    PhiTheme.mix(PhiTheme.level3(), PhiTheme.level4(), tab.hoverAmount),
                    PhiTheme.level5(), tab.selectedAmount);
            nvg.drawSkewRect(cursor, this.y, tab.width, this.height, radius, background);
            tab.sheen.drawSkew(nvg, cursor, this.y, tab.width, this.height, radius,
                    tab.hoverAmount, PhiTheme.sheen());

            float horizontal = this.height * 0.35F;
            float textX = PhiSkew.contentLeft(cursor, this.height, horizontal);
            int color = PhiTheme.mix(
                    PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), tab.hoverAmount),
                    PhiTheme.accent(), tab.selectedAmount);
            nvg.drawText(tab.label, textX, this.y + (this.height - textSize) * 0.5F,
                    color, textSize, Fonts.REGULAR);

            tab.x = cursor;
            cursor += tab.width + gap;
        }

        nvg.restore();
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || this.listener == null) {
            return;
        }

        for (Tab tab : this.tabs) {
            if (!Float.isNaN(tab.x)
                    && PhiSkew.contains(mouseX, mouseY, tab.x, this.y, tab.width, this.height)) {
                this.selectedCategory = tab.category;
                this.listener.onSelected(tab.category);
                return;
            }
        }
    }

    private void buildTabs(NanoVGManager nvg) {
        this.tabs.clear();
        float textSize = PhiMetrics.FONT_BODY * this.uiScale;
        float horizontal = this.height * 0.35F;
        addTab(nvg, PhiI18n.get("modules.filter.all"), null, textSize, horizontal);
        for (PhiModuleCategory category : this.categories) {
            addTab(nvg, PhiI18n.get(categoryKey(category)), category, textSize, horizontal);
        }
        this.rebuild = false;
    }

    private void addTab(NanoVGManager nvg, String label, PhiModuleCategory category,
                        float textSize, float horizontal) {
        Tab tab = new Tab();
        tab.category = category;
        tab.label = label;
        tab.x = Float.NaN;
        tab.width = nvg.textWidth(label, textSize, Fonts.REGULAR)
                + horizontal * 2.0F + PhiSkew.offset(this.height);
        this.tabs.add(tab);
    }

    private static String categoryKey(PhiModuleCategory category) {
        switch (category) {
            case HUD:
                return "modules.category.hud";
            case PLAYER:
                return "modules.category.player";
            case RENDER:
                return "modules.category.render";
            case WORLD:
                return "modules.category.world";
            case OTHER:
            default:
                return "modules.category.other";
        }
    }
}
