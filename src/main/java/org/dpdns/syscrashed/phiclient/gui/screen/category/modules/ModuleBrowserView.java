package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.component.PhiSearchField;
import org.dpdns.syscrashed.phiclient.gui.component.PhiToggle;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiToast;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;
import org.lwjgl.nanovg.NanoVG;

/**
 * The module browser view
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The view owns the searchable and filterable left dial and the right preview shape. The
 * preview shows the selected module's artwork in the centre of a 16:9 parallelogram; changing the
 * selection slides the old artwork out and brings the next one in along the scroll direction,
 * matching the vertical cover carousel of Phigros. The shared track-and-knob switch sits at the
 * lower-right corner of the whole page; the settings gear reports to the parent category, which
 * coordinates the non-modal settings subpage.</p>
 */
public final class ModuleBrowserView {

    /** Receives a module whose settings page should open. */
    public interface SettingsListener {

        /**
         * @param module the module whose gear was clicked.
         */
        void onSettingsRequested(PhiModule module);
    }

    /** Duration of the vertical cover-art transition. */
    private static final long ICON_TRANSITION_MS = 300L;

    private final ModuleBrowserLayout geometry = new ModuleBrowserLayout();
    private final ModuleBrowserList list = new ModuleBrowserList();
    private final ModuleCategoryBar filterBar = new ModuleCategoryBar();
    private final PhiToggle powerButton = new PhiToggle(0.0F, 0.0F, 0.0F, 0.0F, false);
    private final PhiSearchField searchField = new PhiSearchField(0.0F, 0.0F, 0.0F, 0.0F, 1.0F);
    private final PhiModuleManager moduleManager;
    private final PhiToast toast;
    private SettingsListener settingsListener;

    private List<PhiModule> allModules = Collections.emptyList();
    private List<PhiModule> visibleModules = Collections.emptyList();
    private String searchText = "";
    private PhiModuleCategory selectedCategory;

    /** Fractional index of the vertical icon carousel. */
    private float carouselPosition;
    private float carouselFrom;
    private float carouselTo;
    private int carouselTargetIndex = -1;
    private String carouselTargetModuleId;
    private long carouselStart;
    private boolean carouselInitialised;
    private boolean carouselResetPending;

    /**
     * Creates the browser view.
     *
     * @param moduleManager the authoritative module registry.
     * @param toast         the shared toast used for rejected transitions.
     */
    public ModuleBrowserView(PhiModuleManager moduleManager, PhiToast toast) {
        if (moduleManager == null) {
            throw new IllegalArgumentException("Module manager must not be null.");
        }
        this.moduleManager = moduleManager;
        this.toast = toast;
        this.powerButton.setOnToggled(new PhiToggle.Listener() {
            @Override
            public void onToggled(boolean value) {
                ModuleBrowserView.this.toggleSelectedModule();
            }
        });
        this.searchField.setChangeListener(new PhiSearchField.ChangeListener() {
            @Override
            public void onChanged(String text) {
                ModuleBrowserView.this.searchText = text != null ? text : "";
                ModuleBrowserView.this.applyFilters();
            }
        });
        this.filterBar.setListener(new ModuleCategoryBar.Listener() {
            @Override
            public void onSelected(PhiModuleCategory category) {
                ModuleBrowserView.this.selectedCategory = category;
                ModuleBrowserView.this.applyFilters();
            }
        });
        this.list.setSettingsListener(new ModuleBrowserList.SettingsListener() {
            @Override
            public void onSettingsRequested(PhiModule module) {
                if (ModuleBrowserView.this.settingsListener != null) {
                    ModuleBrowserView.this.settingsListener.onSettingsRequested(module);
                }
            }
        });
    }

    /**
     * Installs the settings-page opener used by the parent category.
     *
     * @param listener the settings callback, or {@code null} to detach it.
     */
    public void setSettingsListener(SettingsListener listener) {
        this.settingsListener = listener;
    }

    /**
     * Selects a module without playing the carousel animation. This is used when a restored
     * settings page later returns to the browser.
     *
     * @param moduleId the stable module identifier.
     * @return true when the module is present in the visible list.
     */
    public boolean selectModule(String moduleId) {
        if (moduleId == null || this.indexOf(moduleId) < 0) {
            return false;
        }
        this.list.selectModule(moduleId);
        this.carouselResetPending = true;
        return true;
    }

    /**
     * Recomputes both columns and the left-column controls for the current hub layout.
     *
     * @param layout  the current hub geometry.
     * @param modules the registered modules in stable order.
     */
    public void layout(PhiHubLayout layout, List<PhiModule> modules) {
        this.geometry.update(layout);
        this.allModules = modules != null
                ? new ArrayList<PhiModule>(modules) : Collections.<PhiModule>emptyList();

        List<PhiModuleCategory> categories = ModuleBrowserFilter.availableCategories(this.allModules);
        if (this.selectedCategory != null && !categories.contains(this.selectedCategory)) {
            this.selectedCategory = null;
        }

        this.searchField.configure(this.geometry.searchX(), this.geometry.searchY(),
                this.geometry.searchWidth(), this.geometry.searchHeight(), this.geometry.uiScale());
        this.searchField.setPlaceholder(PhiI18n.get("modules.search"));
        this.filterBar.configure(this.geometry.filterX(), this.geometry.filterY(),
                this.geometry.filterWidth(), this.geometry.filterHeight(), this.geometry.uiScale());
        this.filterBar.setOptions(categories, this.selectedCategory);
        this.powerButton.setX(this.geometry.powerButtonX());
        this.powerButton.setY(this.geometry.powerButtonY());
        this.powerButton.setWidth(this.geometry.powerButtonWidth());
        this.powerButton.setHeight(this.geometry.powerButtonHeight());

        this.applyFilters();
    }

    /**
     * Draws the preview, search controls, dial, empty state and page-level power switch.
     *
     * @param nvg          the NanoVG context.
     * @param mouseX       the pointer x.
     * @param mouseY       the pointer y.
     * @param partialTicks the render interpolation value.
     */
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        updateSelectionTransition();
        this.geometry.header().draw(nvg, PhiIcons.MODULES, PhiTheme.accent(),
                "category.modules.title", "modules.home.summary", false, null,
                this.geometry.header().searchTextWidth(), mouseX, mouseY, partialTicks);
        drawPreview(nvg);
        this.searchField.draw(nvg, mouseX, mouseY, partialTicks);
        this.filterBar.draw(nvg, mouseX, mouseY, partialTicks);
        this.list.draw(nvg, mouseX, mouseY, partialTicks);
        drawEmptyState(nvg);

        PhiModule selected = this.list.getSelectedModule();
        if (selected != null) {
            this.powerButton.setValue(selected.isEnabled());
            this.powerButton.draw(nvg, mouseX, mouseY, partialTicks);
        }
    }

    /**
     * @param mouseX      the click x.
     * @param mouseY      the click y.
     * @param mouseButton the mouse button.
     */
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        boolean searchInside = PhiSkew.contains(mouseX, mouseY, this.geometry.searchX(),
                this.geometry.searchY(), this.geometry.searchWidth(), this.geometry.searchHeight());
        this.searchField.mouseClicked(mouseX, mouseY, mouseButton);
        if (searchInside) {
            return;
        }

        if (this.filterBar.contains(mouseX, mouseY)) {
            this.filterBar.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }

        if (this.list.getSelectedModule() != null
                && this.powerButton.contains(mouseX, mouseY)) {
            this.powerButton.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }

        this.list.mouseClicked(mouseX, mouseY, mouseButton);
    }

    /**
     * @param typedChar the typed character.
     * @param keyCode   the key code.
     */
    public void keyTyped(char typedChar, int keyCode) {
        this.searchField.keyTyped(typedChar, keyCode);
    }

    /** Releases the search field's keyboard focus without discarding its text. */
    public void blurSearch() {
        this.searchField.blur();
    }

    /**
     * Lets Escape release search focus before the hub closes.
     *
     * @return true when Escape was consumed by the search field.
     */
    public boolean handleBack() {
        if (this.searchField.isFocused()) {
            this.searchField.blur();
            return true;
        }
        return false;
    }

    /**
     * @param notches the wheel notches.
     * @param mouseX  the pointer x.
     * @param mouseY  the pointer y.
     * @return true when the dial consumed the wheel.
     */
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        return this.list.onWheel(notches, mouseX, mouseY);
    }

    private void applyFilters() {
        this.visibleModules = ModuleBrowserFilter.filter(
                this.allModules, this.selectedCategory, this.searchText);
        this.list.configure(this.visibleModules, this.geometry.listX(), this.geometry.listY(),
                this.geometry.listWidth(), this.geometry.listHeight(), this.geometry.rowHeight(),
                this.geometry.rowGap(), this.geometry.rowInset(), this.geometry.rowRadius(),
                this.geometry.uiScale());
        this.carouselResetPending = true;
        if (this.visibleModules.isEmpty()) {
            this.carouselInitialised = false;
            this.carouselStart = 0L;
            this.carouselTargetModuleId = null;
            this.carouselTargetIndex = -1;
        }
    }

    private void drawPreview(NanoVGManager nvg) {
        float x = this.geometry.previewX();
        float y = this.geometry.previewY();
        float width = this.geometry.previewWidth();
        float height = this.geometry.previewHeight();
        if (width <= 0.0F || height <= 0.0F) {
            return;
        }

        nvg.drawSkewRectGradientDiagonal(x, y, width, height, this.geometry.previewRadius(),
                PhiTheme.level4(), PhiTheme.level2());

        if (this.visibleModules.isEmpty()) {
            return;
        }

        float centerX = x + width * 0.5F + PhiSkew.offset(height) * 0.5F;
        float centerY = y + height * 0.5F;
        float minimum = Math.min(width, height);
        float iconSize = minimum * 0.44F;
        float travel = height * 0.30F;

        // Draw distant artwork first so the icon nearest the centre always stays on top. At most two
        // icons are visible at once, which makes the vertical Phigros-style hand-off continuous even
        // when the user spins the wheel faster than one transition.
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < this.visibleModules.size(); i++) {
                float distance = Math.abs(this.carouselPosition - i);
                if (distance >= 1.0F || (pass == 0) == (distance < 0.5F)) {
                    continue;
                }
                float offsetY = (this.carouselPosition - i) * travel;
                float scale = 1.0F - 0.07F * distance;
                float alpha = 1.0F - distance;
                drawIcon(nvg, this.visibleModules.get(i), centerX, centerY, iconSize,
                        offsetY, scale, alpha);
            }
        }
    }

    private void drawIcon(NanoVGManager nvg, PhiModule module, float centerX, float centerY,
                          float size, float offsetY, float scale, float alpha) {
        if (module == null || alpha <= 0.002F) {
            return;
        }

        PhiIcons icon = ModuleBrowserIcons.iconFor(module);
        nvg.save();
        nvg.translate(centerX, centerY + offsetY);
        nvg.scale(scale, scale);
        icon.draw(nvg, 0.0F, 0.0F, size, PhiTheme.withAlpha(PhiTheme.accent(), alpha));
        nvg.restore();
    }

    private void drawEmptyState(NanoVGManager nvg) {
        if (!this.visibleModules.isEmpty()) {
            return;
        }

        String key = this.allModules.isEmpty() ? "modules.empty.registry" : "modules.empty.results";
        float centerX = this.geometry.listX() + this.geometry.listWidth() * 0.5F
                - PhiSkew.offset(this.geometry.listHeight()) * 0.5F;
        float centerY = this.geometry.listY() + this.geometry.listHeight() * 0.5F;
        nvg.drawTextAligned(PhiI18n.get(key), centerX, centerY,
                NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_MIDDLE,
                PhiTheme.textSecondary(), PhiMetrics.FONT_BODY * this.geometry.uiScale(),
                Fonts.REGULAR);
    }

    private void toggleSelectedModule() {
        PhiModule selected = this.list.getSelectedModule();
        if (selected == null) {
            return;
        }

        boolean requested = !selected.isEnabled();
        boolean applied = this.moduleManager.setEnabled(selected, requested);
        this.powerButton.setValue(selected.isEnabled());

        if (!applied && selected.isEnabled() != requested && this.toast != null) {
            this.toast.show(PhiI18n.get("modules.toggle.failed.title"),
                    PhiI18n.tr("modules.toggle.failed.message",
                            PhiI18n.get(selected.getNameKey())));
        }
    }

    private void updateSelectionTransition() {
        PhiModule selected = this.list.getSelectedModule();
        String selectedId = selected != null ? selected.getId() : null;
        int selectedIndex = indexOf(selectedId);
        if (selectedIndex < 0) {
            return;
        }

        long now = System.currentTimeMillis();
        advanceCarousel(now);

        if (!this.carouselInitialised || this.carouselResetPending) {
            this.carouselPosition = selectedIndex;
            this.carouselFrom = selectedIndex;
            this.carouselTo = selectedIndex;
            this.carouselTargetIndex = selectedIndex;
            this.carouselTargetModuleId = selectedId;
            this.carouselStart = 0L;
            this.carouselInitialised = true;
            this.carouselResetPending = false;
            return;
        }

        if (!sameId(this.carouselTargetModuleId, selectedId)
                || selectedIndex != this.carouselTargetIndex) {
            this.carouselFrom = this.carouselPosition;
            this.carouselTo = selectedIndex;
            this.carouselTargetIndex = selectedIndex;
            this.carouselTargetModuleId = selectedId;
            this.carouselStart = now;
        }
    }

    private void advanceCarousel(long now) {
        if (this.carouselStart == 0L) {
            return;
        }

        float progress = Math.min(1.0F,
                (now - this.carouselStart) / (float) ICON_TRANSITION_MS);
        float eased = 1.0F - (float) Math.pow(1.0D - progress, 3.0D);
        this.carouselPosition = this.carouselFrom
                + (this.carouselTo - this.carouselFrom) * eased;
        if (progress >= 1.0F) {
            this.carouselPosition = this.carouselTo;
            this.carouselStart = 0L;
        }
    }

    private int indexOf(String moduleId) {
        if (moduleId == null) {
            return -1;
        }
        for (int i = 0; i < this.visibleModules.size(); i++) {
            if (moduleId.equals(this.visibleModules.get(i).getId())) {
                return i;
            }
        }
        return -1;
    }

    private static boolean sameId(String first, String second) {
        return first == null ? second == null : first.equals(second);
    }
}
