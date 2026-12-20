package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.component.PhiScrollable;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiScrollState;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;

/**
 * The dial-style module list
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The selected module always occupies the middle of the list viewport. Wheel input changes the
 * selection by whole rows and click input selects the clicked row; both animate the column until the
 * new selection is centred. Rows follow the diagonal anchor of the hub while moving, so the list
 * scrolls along the slant instead of drifting horizontally. Only rows intersecting the viewport are
 * drawn and receive input.</p>
 */
public final class ModuleBrowserList extends PhiComponent implements PhiScrollable {

    /** Receives a settings request without changing the current selection. */
    public interface SettingsListener {

        /**
         * @param module the module whose gear was clicked.
         */
        void onSettingsRequested(PhiModule module);
    }

    private static final float FRAME_MARGIN_DESIGN = 3.0F;

    private final List<ModuleBrowserRow> rows = new ArrayList<ModuleBrowserRow>();
    private final PhiScrollState scrollState = new PhiScrollState();

    private SettingsListener settingsListener;
    private String selectedModuleId;
    private float rowHeight;
    private float rowGap;
    private float rowInset;
    private float uiScale = 1.0F;
    private float cornerRadius;
    private long lastFrame = System.currentTimeMillis();

    /**
     * Creates an empty dial that is configured on every hub layout pass.
     */
    public ModuleBrowserList() {
        super(0.0F, 0.0F, 0.0F, 0.0F);
    }

    /** @param listener the settings-request callback. */
    public void setSettingsListener(SettingsListener listener) {
        this.settingsListener = listener;
    }

    /**
     * Rebuilds the dial rows for the current module registry and geometry.
     *
     * @param modules      the modules in registry order.
     * @param x            the left x of the dial column at its top edge.
     * @param y            the top y of the dial column.
     * @param width        the horizontal width of the dial column.
     * @param height       the height of the dial column.
     * @param rowHeight    the scaled row height.
     * @param rowGap       the scaled gap between rows.
     * @param rowInset     the scaled horizontal row inset.
     * @param cornerRadius the scaled row corner radius.
     * @param uiScale      the design scale factor.
     */
    public void configure(List<PhiModule> modules, float x, float y, float width, float height,
                          float rowHeight, float rowGap, float rowInset, float cornerRadius,
                          float uiScale) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.rowHeight = rowHeight;
        this.rowGap = rowGap;
        this.rowInset = rowInset;
        this.cornerRadius = cornerRadius;
        this.uiScale = uiScale;

        String previousSelection = this.selectedModuleId;
        this.rows.clear();

        if (modules != null) {
            float rowWidth = Math.max(0.0F, width - rowInset * 2.0F);
            for (PhiModule module : modules) {
                final PhiModule entry = module;
                ModuleBrowserRow row = new ModuleBrowserRow(entry, 0.0F, 0.0F,
                        rowWidth, rowHeight, uiScale, cornerRadius);
                row.setListener(new ModuleBrowserRow.Listener() {
                    @Override
                    public void onSelected(ModuleBrowserRow selectedRow) {
                        selectModule(selectedRow.getModule().getId(), true);
                    }

                    @Override
                    public void onSettingsRequested(ModuleBrowserRow requestedRow) {
                        if (ModuleBrowserList.this.settingsListener != null) {
                            ModuleBrowserList.this.settingsListener.onSettingsRequested(
                                    requestedRow.getModule());
                        }
                    }
                });
                this.rows.add(row);
            }
        }

        int selectedIndex = indexOf(previousSelection);
        if (selectedIndex < 0 && !this.rows.isEmpty()) {
            selectedIndex = 0;
        }
        applySelection(selectedIndex, false);
    }

    /**
     * @return the currently selected module, or {@code null} when the registry is empty.
     */
    public PhiModule getSelectedModule() {
        int index = selectedIndex();
        return index >= 0 ? this.rows.get(index).getModule() : null;
    }

    /**
     * Selects a module immediately so a restored browser matches a previously open settings page.
     *
     * @param moduleId the stable module identifier.
     * @return true when the module exists in the current row set.
     */
    public boolean selectModule(String moduleId) {
        int target = indexOf(moduleId);
        if (target < 0) {
            return false;
        }
        applySelection(target, false);
        return true;
    }

    @Override
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        if (!isInside(mouseX, mouseY) || this.rows.isEmpty()) {
            return false;
        }

        int steps = Math.round(notches);
        if (steps == 0 && notches > 0.0F) {
            steps = 1;
        } else if (steps == 0 && notches < 0.0F) {
            steps = -1;
        }
        if (steps != 0) {
            int current = selectedIndex();
            int target = Math.max(0, Math.min(this.rows.size() - 1, current + steps));
            selectModule(this.rows.get(target).getModule().getId(), true);
        }
        return true;
    }

    /**
     * The dial origin is its top-left corner because rows are positioned from the slanted anchor.
     * The shared skew hit test expects the bounding-box left, so shift the origin by the shear
     * offset of the whole viewport.
     */
    @Override
    protected boolean isInside(float pointX, float pointY) {
        return PhiSkew.contains(pointX, pointY, this.x - PhiSkew.offset(this.height),
                this.y, this.width, this.height);
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;
        this.scrollState.update(deltaMs);

        if (this.rows.isEmpty() || this.width <= 0.0F || this.height <= 0.0F) {
            return;
        }

        NvgScope.pushSkewed(nvg, this.x, this.y);
        float clipPadding = PhiSkew.offset(this.rowHeight) + this.rowInset
                + FRAME_MARGIN_DESIGN * this.uiScale + 1.0F;
        // Intersect instead of replacing, so the category's slide clip stays active.
        nvg.intersectScissor(-clipPadding, 0.0F, this.width + clipPadding * 2.0F, this.height);
        NvgScope.popSkewed(nvg, this.x, this.y);

        float scroll = this.scrollState.getOffset();
        float stride = this.rowHeight + this.rowGap;
        float rowWidth = Math.max(0.0F, this.width - this.rowInset * 2.0F);

        for (int i = 0; i < this.rows.size(); i++) {
            float rowY = this.y + i * stride - scroll;
            ModuleBrowserRow row = this.rows.get(i);
            if (rowY + this.rowHeight < this.y || rowY > this.y + this.height) {
                row.clearHover();
                continue;
            }

            float topLeftX = this.x + this.rowInset + PhiSkew.SLOPE * (scroll - i * stride);
            float rowX = topLeftX - PhiSkew.offset(this.rowHeight);
            row.setX(rowX);
            row.setY(rowY);
            row.setWidth(rowWidth);
            row.setVisibleBounds(Math.max(rowY, this.y),
                    Math.min(rowY + this.rowHeight, this.y + this.height));
            row.draw(nvg, mouseX, mouseY, partialTicks);
        }

        NvgScope.pop(nvg);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || this.rows.isEmpty()) {
            return;
        }

        float scroll = this.scrollState.getOffset();
        float stride = this.rowHeight + this.rowGap;
        for (int i = 0; i < this.rows.size(); i++) {
            float rowY = this.y + i * stride - scroll;
            if (rowY + this.rowHeight < this.y || rowY > this.y + this.height) {
                continue;
            }
            float visibleTop = Math.max(rowY, this.y);
            float visibleBottom = Math.min(rowY + this.rowHeight, this.y + this.height);
            if (mouseY < visibleTop || mouseY > visibleBottom) {
                continue;
            }
            this.rows.get(i).mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    private void selectModule(String moduleId, boolean animate) {
        int target = indexOf(moduleId);
        if (target < 0) {
            return;
        }
        applySelection(target, animate);
    }

    private void applySelection(int selectedIndex, boolean animate) {
        this.selectedModuleId = selectedIndex >= 0 && selectedIndex < this.rows.size()
                ? this.rows.get(selectedIndex).getModule().getId() : null;
        for (int i = 0; i < this.rows.size(); i++) {
            this.rows.get(i).setSelected(i == selectedIndex);
        }

        updateScrollRange();
        if (selectedIndex >= 0) {
            float targetOffset = targetOffset(selectedIndex);
            if (animate) {
                this.scrollState.animateTo(targetOffset);
            } else {
                this.scrollState.setOffset(targetOffset);
            }
        }
    }

    private void updateScrollRange() {
        if (this.rows.isEmpty()) {
            this.scrollState.setOffsetRange(0.0F, 0.0F);
            return;
        }

        float centreOffset = Math.max(0.0F, (this.height - this.rowHeight) * 0.5F);
        float stride = this.rowHeight + this.rowGap;
        float minimum = -centreOffset;
        float maximum = (this.rows.size() - 1) * stride - centreOffset;
        this.scrollState.setOffsetRange(minimum, maximum);
    }

    private float targetOffset(int index) {
        float centreOffset = (this.height - this.rowHeight) * 0.5F;
        return index * (this.rowHeight + this.rowGap) - centreOffset;
    }

    private int selectedIndex() {
        return indexOf(this.selectedModuleId);
    }

    private int indexOf(String moduleId) {
        if (moduleId == null) {
            return -1;
        }
        for (int i = 0; i < this.rows.size(); i++) {
            if (moduleId.equals(this.rows.get(i).getModule().getId())) {
                return i;
            }
        }
        return -1;
    }
}
