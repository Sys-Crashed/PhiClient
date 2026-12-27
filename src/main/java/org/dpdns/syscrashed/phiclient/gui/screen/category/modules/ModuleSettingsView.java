package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.component.PhiIconButton;
import org.dpdns.syscrashed.phiclient.gui.component.PhiToggle;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiScrollState;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiToast;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiBooleanSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiChoiceSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiKeybindSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiNumberSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting;

/**
 * The module settings subpage
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The view owns the selected module's settings header and single-column setting rows (Boolean
 * switches, bounded number sliders, enum selectors and keybind capture). It is not a modal overlay:
 * the parent category slides it horizontally inside the existing content band. All mutations are
 * routed through {@link PhiModuleManager}, and the UI always mirrors the manager's authoritative
 * state after each action.</p>
 */
public final class ModuleSettingsView {

    /** Receives a request to return to the module browser. */
    public interface BackListener {

        /** Called when the back arrow or right mouse button requests navigation back. */
        void onBackRequested();
    }

    private final ModuleSettingsLayout geometry = new ModuleSettingsLayout();
    private final List<ModuleSettingRow> rows = new ArrayList<ModuleSettingRow>();
    private final PhiScrollState scrollState = new PhiScrollState();
    private final PhiModuleManager moduleManager;
    private final PhiToast toast;
    private final PhiToggle headerPower = new PhiToggle(0.0F, 0.0F, 0.0F, 0.0F, false);

    private PhiIconButton backButton;
    private ModuleResetButton resetButton;
    private PhiModule module;
    private BackListener backListener;
    private float uiScale = 1.0F;
    private long lastFrame = System.currentTimeMillis();

    /**
     * Creates the settings subpage.
     *
     * @param moduleManager the authoritative module registry.
     * @param toast         the shared toast used for rejected changes.
     */
    public ModuleSettingsView(PhiModuleManager moduleManager, PhiToast toast) {
        if (moduleManager == null) {
            throw new IllegalArgumentException("Module manager must not be null.");
        }
        this.moduleManager = moduleManager;
        this.toast = toast;
        this.headerPower.setOnToggled(new PhiToggle.Listener() {
            @Override
            public void onToggled(boolean value) {
                ModuleSettingsView.this.toggleModuleEnabled();
            }
        });
    }

    /**
     * @param listener the callback invoked when the user leaves the settings subpage.
     */
    public void setBackListener(BackListener listener) {
        this.backListener = listener;
    }

    /**
     * Opens the settings for one module and starts with the top of its setting list visible.
     *
     * @param module the module to configure.
     */
    public void open(PhiModule module) {
        if (module == null) {
            return;
        }
        finishInteractions();
        this.module = module;
        this.scrollState.reset();
        rebuildRows();
        updateScrollRange();
        syncStates();
    }

    /**
     * @return the stable identifier of the module currently open in settings, or {@code null}.
     */
    public String getModuleId() {
        return this.module != null ? this.module.getId() : null;
    }

    /**
     * Recomputes the settings geometry for the current hub layout and refreshes localized rows.
     *
     * @param layout  the current hub geometry.
     * @param modules the current registry in stable order.
     */
    public void layout(PhiHubLayout layout, List<PhiModule> modules) {
        this.geometry.update(layout);
        this.uiScale = this.geometry.uiScale();

        if (this.module != null) {
            finishInteractions();
            PhiModule refreshed = findModule(modules, this.module.getId());
            this.module = refreshed;
            if (refreshed == null) {
                this.rows.clear();
            } else {
                rebuildRows();
            }
        }

        rebuildControls();
        updateScrollRange();
        syncStates();
    }

    /**
     * Draws the settings panel, header, reset action and scrollable setting rows.
     *
     * @param nvg          the NanoVG context.
     * @param mouseX       the pointer x.
     * @param mouseY       the pointer y.
     * @param partialTicks the render interpolation value.
     */
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.module == null || this.geometry.panelWidth() <= 0.0F
                || this.geometry.panelHeight() <= 0.0F) {
            return;
        }

        updateScroll();

        this.geometry.header().draw(nvg, ModuleBrowserIcons.iconFor(this.module),
                PhiTheme.accent(), this.module.getNameKey(), this.module.getDescriptionKey(),
                true, this.backButton, this.geometry.textWidth(), mouseX, mouseY, partialTicks);

        if (this.resetButton != null) {
            this.resetButton.draw(nvg, mouseX, mouseY, partialTicks);
        }

        this.headerPower.setValue(this.module.isEnabled());
        this.headerPower.draw(nvg, mouseX, mouseY, partialTicks);
        drawRows(nvg, mouseX, mouseY, partialTicks);
    }

    /**
     * Handles left clicks on the header and rows, and right clicks as a back action.
     *
     * @param mouseX      the pointer x.
     * @param mouseY      the pointer y.
     * @param mouseButton the mouse button.
     */
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (this.module == null) {
            return;
        }
        if (mouseButton == 1) {
            cancelKeybindCapture();
            requestBack();
            return;
        }
        if (mouseButton != 0) {
            return;
        }

        if (insideRect(mouseX, mouseY, this.geometry.backButtonX(),
                this.geometry.backButtonY(), this.geometry.backButtonSize(),
                this.geometry.backButtonSize())) {
            cancelKeybindCapture();
            if (this.backButton != null) {
                this.backButton.mouseClicked(mouseX, mouseY, mouseButton);
            }
            return;
        }

        if (this.resetButton != null && PhiSkew.contains(mouseX, mouseY,
                this.geometry.resetX(), this.geometry.resetY(),
                this.geometry.resetWidth(), this.geometry.resetHeight())) {
            cancelKeybindCapture();
            this.resetButton.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }

        if (this.headerPower.contains(mouseX, mouseY)) {
            cancelKeybindCapture();
            this.headerPower.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }

        if (!insideList(mouseX, mouseY) || this.rows.isEmpty()) {
            cancelKeybindCapture();
            return;
        }

        float scroll = this.scrollState.getOffset();
        float stride = this.geometry.rowHeight() + this.geometry.rowGap();
        for (int index = 0; index < this.rows.size(); index++) {
            float rowY = this.geometry.listY() + index * stride - scroll;
            if (rowY + this.geometry.rowHeight() < this.geometry.listY()
                    || rowY > this.geometry.listY() + this.geometry.listHeight()) {
                continue;
            }
            ModuleSettingRow row = this.rows.get(index);
            positionRow(row, rowY);
            if (PhiSkew.contains(mouseX, mouseY, row.getX(), row.getY(),
                    row.getWidth(), row.getHeight())) {
                cancelKeybindCaptureExcept(row);
                row.mouseClicked(mouseX, mouseY, mouseButton);
                return;
            }
        }
        cancelKeybindCapture();
    }

    /**
     * Forwards a primary mouse release so direct-manipulation controls can commit their gesture.
     *
     * @param mouseX      the release x.
     * @param mouseY      the release y.
     * @param mouseButton the mouse button.
     */
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        if (this.module == null || mouseButton != 0) {
            return;
        }
        for (ModuleSettingRow row : this.rows) {
            row.mouseReleased(mouseX, mouseY, mouseButton);
        }
    }

    /**
     * Handles wheel scrolling inside the settings row viewport.
     *
     * @param notches the wheel notches (positive scrolls towards later rows).
     * @param mouseX  the pointer x.
     * @param mouseY  the pointer y.
     * @return true when the pointer was over the row viewport.
     */
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        if (this.module == null || this.rows.isEmpty() || !insideList(mouseX, mouseY)) {
            return false;
        }

        float stride = this.geometry.rowHeight() + this.geometry.rowGap();
        this.scrollState.wheelStep(notches * stride);
        return true;
    }

    /**
     * Forwards a key event to the active keybind capture row.
     *
     * @param typedChar the typed character.
     * @param keyCode   the LWJGL key code.
     * @return true when a keybind row consumed the event.
     */
    public boolean keyTyped(char typedChar, int keyCode) {
        for (ModuleSettingRow row : this.rows) {
            if (row instanceof ModuleKeybindSettingRow
                    && ((ModuleKeybindSettingRow) row).consumeKeyTyped(typedChar, keyCode)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return true while one setting row is waiting for a key.
     */
    public boolean isCapturingKeybind() {
        for (ModuleSettingRow row : this.rows) {
            if (row instanceof ModuleKeybindSettingRow
                    && ((ModuleKeybindSettingRow) row).isCapturing()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Cancels key capture without changing the stored binding.
     *
     * @return true when capture was active.
     */
    public boolean cancelKeybindCapture() {
        boolean cancelled = false;
        for (ModuleSettingRow row : this.rows) {
            if (row instanceof ModuleKeybindSettingRow) {
                cancelled |= ((ModuleKeybindSettingRow) row).cancelCapture();
            }
        }
        return cancelled;
    }

    /**
     * Commits or cancels any in-progress row gesture before the page is hidden.
     */
    public void finishInteractions() {
        for (ModuleSettingRow row : this.rows) {
            row.finishInteraction();
        }
    }

    private void rebuildControls() {
        this.backButton = new PhiIconButton(this.geometry.backButtonX(),
                this.geometry.backButtonY(), this.geometry.backButtonSize(),
                this.geometry.backButtonSize(), this.uiScale, PhiIcons.BACK);
        this.backButton.setAction(new PhiIconButton.Action() {
            @Override
            public void onClicked() {
                ModuleSettingsView.this.requestBack();
            }
        });

        this.resetButton = new ModuleResetButton();
        this.resetButton.configure(this.geometry.resetX(), this.geometry.resetY(),
                this.geometry.resetWidth(), this.geometry.resetHeight(), this.uiScale,
                this.geometry.rowRadius());
        this.resetButton.setListener(new ModuleResetButton.Listener() {
            @Override
            public void onResetRequested() {
                ModuleSettingsView.this.resetSettings();
            }
        });

        this.headerPower.setX(this.geometry.powerX());
        this.headerPower.setY(this.geometry.powerY());
        this.headerPower.setWidth(this.geometry.powerWidth());
        this.headerPower.setHeight(this.geometry.powerHeight());
    }

    private void rebuildRows() {
        this.rows.clear();
        if (this.module == null) {
            return;
        }

        for (PhiSetting<?> setting : this.module.getSettings()) {
            ModuleSettingRow row;
            if (setting instanceof PhiBooleanSetting) {
                row = new ModuleSettingsRow(this.module, (PhiBooleanSetting) setting,
                        this.uiScale, this.geometry.rowRadius());
            } else if (setting instanceof PhiKeybindSetting) {
                row = new ModuleKeybindSettingRow(this.module, (PhiKeybindSetting) setting,
                        this.uiScale, this.geometry.rowRadius());
            } else if (setting instanceof PhiNumberSetting) {
                row = new ModuleNumberSettingRow(this.module, (PhiNumberSetting) setting,
                        this.uiScale, this.geometry.rowRadius());
            } else if (setting instanceof PhiChoiceSetting) {
                row = createChoiceRow((PhiChoiceSetting<?>) setting);
            } else {
                continue;
            }
            row.setListener(new ModuleSettingRow.Listener() {
                @Override
                public void onToggleRequested(ModuleSettingRow requestedRow) {
                    ModuleSettingsView.this.toggleSetting(requestedRow);
                }

                @Override
                public void onValueChangeRequested(ModuleSettingRow requestedRow,
                                                   String encodedValue) {
                    ModuleSettingsView.this.applyEncodedValue(requestedRow, encodedValue);
                }
            });
            this.rows.add(row);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private ModuleSettingRow createChoiceRow(PhiChoiceSetting<?> setting) {
        return new ModuleChoiceSettingRow(this.module, (PhiChoiceSetting) setting, this.uiScale,
                this.geometry.rowRadius());
    }

    private void drawRows(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.rows.isEmpty() || this.geometry.listHeight() <= 0.0F) {
            return;
        }

        NvgScope.pushSkewed(nvg, this.geometry.listX(), this.geometry.listY());
        // Intersect instead of replacing, so the category's slide clip stays active.
        nvg.intersectScissor(0.0F, 0.0F, this.geometry.listWidth(), this.geometry.listHeight());
        NvgScope.popSkewed(nvg, this.geometry.listX(), this.geometry.listY());

        float scroll = this.scrollState.getOffset();
        float stride = this.geometry.rowHeight() + this.geometry.rowGap();
        for (int index = 0; index < this.rows.size(); index++) {
            float rowY = this.geometry.listY() + index * stride - scroll;
            ModuleSettingRow row = this.rows.get(index);
            if (rowY + this.geometry.rowHeight() < this.geometry.listY()
                    || rowY > this.geometry.listY() + this.geometry.listHeight()) {
                row.clearHover();
                continue;
            }
            positionRow(row, rowY);
            row.draw(nvg, mouseX, mouseY, partialTicks);
        }

        NvgScope.pop(nvg);
    }

    private void positionRow(ModuleSettingRow row, float rowY) {
        row.setX(this.geometry.rowXAt(rowY));
        row.setY(rowY);
        row.setWidth(this.geometry.rowWidth());
        row.setHeight(this.geometry.rowHeight());
    }

    private void updateScroll() {
        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;
        this.scrollState.update(deltaMs);
    }

    private void updateScrollRange() {
        float viewportHeight = this.geometry.listHeight();
        float contentHeight = this.rows.isEmpty()
                ? 0.0F
                : this.rows.size() * this.geometry.rowHeight()
                        + (this.rows.size() - 1) * this.geometry.rowGap();
        this.scrollState.setContentSize(contentHeight, viewportHeight);
        this.scrollState.setOffset(this.scrollState.getOffset());
    }

    private void syncStates() {
        for (ModuleSettingRow row : this.rows) {
            row.syncState();
        }
        if (this.module != null) {
            this.headerPower.setValue(this.module.isEnabled());
        }
    }

    private void toggleSetting(ModuleSettingRow row) {
        if (this.module == null) {
            return;
        }

        if (!(row.getSetting() instanceof PhiBooleanSetting)) {
            return;
        }
        PhiBooleanSetting setting = (PhiBooleanSetting) row.getSetting();
        boolean requested = !setting.getValue().booleanValue();
        applyEncodedValue(row, Boolean.toString(requested));
    }

    private void applyEncodedValue(ModuleSettingRow row, String encodedValue) {
        if (this.module == null) {
            return;
        }

        PhiSetting<?> setting = row.getSetting();
        String normalized = setting.normalizeEncoded(encodedValue);
        if (normalized == null) {
            row.syncState();
            return;
        }

        boolean applied = this.moduleManager.setSettingValue(this.module.getId(),
                setting.getKey(), normalized);
        row.syncState();

        if (!applied && !normalized.equals(setting.encode())) {
            showFailure("modules.settings.failed.title", "modules.settings.failed.message",
                    PhiI18n.get("setting." + this.module.getId() + "." + setting.getKey() + ".name"));
        }
    }

    private void resetSettings() {
        if (this.module == null) {
            return;
        }

        boolean hadChanges = false;
        for (ModuleSettingRow row : this.rows) {
            if (!row.getSetting().isDefault()) {
                hadChanges = true;
                break;
            }
        }

        this.moduleManager.resetSettings(this.module.getId());
        syncStates();

        if (hadChanges) {
            for (ModuleSettingRow row : this.rows) {
                if (!row.getSetting().isDefault()) {
                    showFailure("modules.settings.reset_failed.title",
                            "modules.settings.reset_failed.message",
                            PhiI18n.get(this.module.getNameKey()));
                    return;
                }
            }
        }
    }

    private void toggleModuleEnabled() {
        if (this.module == null) {
            return;
        }

        boolean requested = !this.module.isEnabled();
        boolean applied = this.moduleManager.setEnabled(this.module, requested);
        this.headerPower.setValue(this.module.isEnabled());

        if (!applied && this.module.isEnabled() != requested) {
            showFailure("modules.toggle.failed.title", "modules.toggle.failed.message",
                    PhiI18n.get(this.module.getNameKey()));
        }
    }

    private void showFailure(String titleKey, String messageKey, String subject) {
        if (this.toast != null) {
            this.toast.show(PhiI18n.get(titleKey), PhiI18n.tr(messageKey, subject));
        }
    }

    private void requestBack() {
        if (this.backListener != null) {
            this.backListener.onBackRequested();
        }
    }

    private void cancelKeybindCaptureExcept(ModuleSettingRow activeRow) {
        for (ModuleSettingRow row : this.rows) {
            if (row != activeRow && row instanceof ModuleKeybindSettingRow) {
                ((ModuleKeybindSettingRow) row).cancelCapture();
            }
        }
    }

    private boolean insideList(float mouseX, float mouseY) {
        return PhiSkew.contains(mouseX, mouseY,
                this.geometry.listX() - PhiSkew.offset(this.geometry.listHeight()),
                this.geometry.listY(), this.geometry.listWidth(), this.geometry.listHeight());
    }

    private static PhiModule findModule(List<PhiModule> modules, String moduleId) {
        if (modules == null || moduleId == null) {
            return null;
        }
        for (PhiModule candidate : modules) {
            if (moduleId.equals(candidate.getId())) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean insideRect(float pointX, float pointY, float x, float y,
                                      float width, float height) {
        return pointX >= x && pointX <= x + width
                && pointY >= y && pointY <= y + height;
    }
}
