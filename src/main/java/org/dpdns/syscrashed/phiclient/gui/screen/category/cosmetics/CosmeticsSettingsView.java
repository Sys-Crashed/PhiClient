package org.dpdns.syscrashed.phiclient.gui.screen.category.cosmetics;

import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.component.PhiIconButton;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleChoiceSettingRow;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleNumberSettingRow;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleResetButton;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleSettingRow;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleSettingsLayout;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleSettingsRow;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiScrollState;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiToast;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticColorScheme;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticCatalog;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticDefinition;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticManager;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiFaceMaskSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiHeadphoneSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiMaskColor;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiSantaHatSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiSunglassesLensColor;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiSunglassesSettings;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiBooleanSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiChoiceSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiNumberSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting;

/**
 * Settings subpage for a configurable cosmetic
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.cosmetics}).
 *
 * <p>The view reuses the shared Module settings row controls and horizontal-page layout so each
 * cosmetic's Boolean, choice and numeric controls have the same motion, failure handling and
 * scroll behavior as module settings.</p>
 */
public final class CosmeticsSettingsView {

    /** Receives a request to return to the cosmetic browser. */
    public interface BackListener {

        /** Called when the back arrow, right click or Escape requests navigation back. */
        void onBackRequested();
    }

    private static final String HEADPHONE_NAMESPACE = "headphone";
    private static final String SANTA_HAT_NAMESPACE = "santa_hat";
    private static final String MASK_NAMESPACE = "mask";
    private static final String SUNGLASSES_NAMESPACE = "sunglasses";

    private final ModuleSettingsLayout geometry = new ModuleSettingsLayout();
    private final List<ModuleSettingRow> rows = new ArrayList<ModuleSettingRow>();
    private final PhiScrollState scrollState = new PhiScrollState();
    private final PhiChoiceSetting<PhiCosmeticColorScheme> colorSetting =
            new PhiChoiceSetting<PhiCosmeticColorScheme>("color", PhiCosmeticColorScheme.class,
                    PhiCosmeticColorScheme.DEFAULT);
    private final PhiBooleanSetting microphoneSetting =
            new PhiBooleanSetting("microphone", true);
    private final PhiBooleanSetting santaHatTiltedSetting =
            new PhiBooleanSetting("tilted", true);
    private final PhiChoiceSetting<PhiMaskColor> maskColorSetting =
            new PhiChoiceSetting<PhiMaskColor>("color", PhiMaskColor.class, PhiMaskColor.WHITE);
    private final PhiNumberSetting maskOffsetSetting =
            new PhiNumberSetting("offset", PhiFaceMaskSettings.DEFAULT_VERTICAL_OFFSET,
                    PhiFaceMaskSettings.MIN_VERTICAL_OFFSET,
                    PhiFaceMaskSettings.MAX_VERTICAL_OFFSET,
                    PhiFaceMaskSettings.VERTICAL_OFFSET_STEP);
    private final PhiChoiceSetting<PhiSunglassesLensColor> sunglassesLensColorSetting =
            new PhiChoiceSetting<PhiSunglassesLensColor>("lensColor",
                    PhiSunglassesLensColor.class, PhiSunglassesLensColor.BLUE);

    private final PhiToast toast;
    private PhiCosmeticManager manager;
    private PhiIconButton backButton;
    private ModuleResetButton resetButton;
    private PhiCosmeticDefinition definition;
    private BackListener backListener;
    private float uiScale = 1.0F;
    private long lastFrame = System.currentTimeMillis();

    /**
     * @param toast the shared toast used for save failures.
     */
    public CosmeticsSettingsView(PhiToast toast) {
        this.toast = toast;
    }

    /**
     * @param listener the back callback.
     */
    public void setBackListener(BackListener listener) {
        this.backListener = listener;
    }

    /**
     * @param manager the active cosmetic authority.
     */
    public void setManager(PhiCosmeticManager manager) {
        this.manager = manager;
    }

    /**
     * Opens settings for one cosmetic and resets the row scroll.
     *
     * @param definition the selected cosmetic definition.
     */
    public void open(PhiCosmeticDefinition definition) {
        if (definition == null) {
            return;
        }
        finishInteractions();
        this.definition = definition;
        this.scrollState.reset();
        rebuildRows();
        updateScrollRange();
        syncStates();
    }

    /** @return the stable id of the open cosmetic, or {@code null}. */
    public String getCosmeticId() {
        return this.definition != null ? this.definition.getId() : null;
    }

    /**
     * Recomputes geometry and refreshes localized rows.
     *
     * @param layout the current Hub layout.
     */
    public void layout(PhiHubLayout layout) {
        this.geometry.update(layout);
        this.uiScale = this.geometry.uiScale();

        if (this.definition != null) {
            finishInteractions();
            PhiCosmeticDefinition refreshed = this.manager != null
                    && this.manager.getCatalog() != null
                    ? this.manager.getCatalog().findById(this.definition.getId()) : null;
            this.definition = refreshed;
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
     * Draws the header, reset action and scrollable setting rows.
     *
     * @param nvg          the NanoVG context.
     * @param mouseX       the pointer x.
     * @param mouseY       the pointer y.
     * @param partialTicks frame interpolation factor.
     */
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.definition == null || this.geometry.panelWidth() <= 0.0F
                || this.geometry.panelHeight() <= 0.0F) {
            return;
        }

        updateScroll();
        this.geometry.header().draw(nvg,
                PhiIcons.iconForResource(this.definition.getIconResource()),
                PhiTheme.accent(), this.definition.getNameKey(),
                "cosmetics.settings.summary", true, this.backButton,
                headerTextWidth(), mouseX, mouseY, partialTicks);

        if (this.resetButton != null) {
            this.resetButton.draw(nvg, mouseX, mouseY, partialTicks);
        }
        drawRows(nvg, mouseX, mouseY, partialTicks);
    }

    /**
     * Handles row and header clicks.
     *
     * @param mouseX      the click x.
     * @param mouseY      the click y.
     * @param mouseButton the mouse button.
     */
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (this.definition == null) {
            return;
        }
        if (mouseButton == 1) {
            requestBack();
            return;
        }
        if (mouseButton != 0) {
            return;
        }
        if (insideRect(mouseX, mouseY, this.geometry.backButtonX(),
                this.geometry.backButtonY(), this.geometry.backButtonSize(),
                this.geometry.backButtonSize())) {
            if (this.backButton != null) {
                this.backButton.mouseClicked(mouseX, mouseY, mouseButton);
            }
            return;
        }
        if (this.resetButton != null && PhiSkew.contains(mouseX, mouseY,
                resetX(), this.geometry.resetY(),
                this.geometry.resetWidth(), this.geometry.resetHeight())) {
            this.resetButton.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }
        if (!insideList(mouseX, mouseY) || this.rows.isEmpty()) {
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
                row.mouseClicked(mouseX, mouseY, mouseButton);
                return;
            }
        }
    }

    /**
     * Forwards a primary release to direct-manipulation controls.
     *
     * @param mouseX      the release x.
     * @param mouseY      the release y.
     * @param mouseButton the mouse button.
     */
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return;
        }
        for (ModuleSettingRow row : this.rows) {
            row.mouseReleased(mouseX, mouseY, mouseButton);
        }
    }

    /**
     * @param notches the wheel notches.
     * @param mouseX  the pointer x.
     * @param mouseY  the pointer y.
     * @return true when the row viewport consumed the wheel event.
     */
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        if (this.rows.isEmpty() || !insideList(mouseX, mouseY)) {
            return false;
        }
        float stride = this.geometry.rowHeight() + this.geometry.rowGap();
        this.scrollState.wheelStep(notches * stride);
        return true;
    }

    /** Commits or cancels row gestures before leaving the subpage. */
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
                CosmeticsSettingsView.this.requestBack();
            }
        });
        this.resetButton = new ModuleResetButton("cosmetics.settings.reset");
        this.resetButton.configure(resetX(), this.geometry.resetY(),
                this.geometry.resetWidth(), this.geometry.resetHeight(), this.uiScale,
                this.geometry.rowRadius());
        this.resetButton.setListener(new ModuleResetButton.Listener() {
            @Override
            public void onResetRequested() {
                CosmeticsSettingsView.this.resetSettings();
            }
        });
    }

    private void rebuildRows() {
        this.rows.clear();
        if (this.definition == null) {
            return;
        }
        ModuleSettingRow.Listener listener = new ModuleSettingRow.Listener() {
            @Override
            public void onToggleRequested(ModuleSettingRow requestedRow) {
                PhiBooleanSetting setting =
                        (PhiBooleanSetting) requestedRow.getSetting();
                CosmeticsSettingsView.this.applyEncodedValue(requestedRow,
                        Boolean.toString(!setting.getValue().booleanValue()));
            }

            @Override
            public void onValueChangeRequested(ModuleSettingRow requestedRow,
                                               String encodedValue) {
                CosmeticsSettingsView.this.applyEncodedValue(requestedRow, encodedValue);
            }
        };

        String id = this.definition.getId();
        if (PhiCosmeticCatalog.HEADPHONE_ID.equals(id)) {
            addRow(new ModuleChoiceSettingRow<PhiCosmeticColorScheme>(
                    HEADPHONE_NAMESPACE, this.colorSetting, this.uiScale,
                    this.geometry.rowRadius()), listener);
            addRow(new ModuleSettingsRow(HEADPHONE_NAMESPACE, this.microphoneSetting,
                    this.uiScale, this.geometry.rowRadius()), listener);
        } else if (PhiCosmeticCatalog.CHRISTMAS_HAT_ID.equals(id)) {
            addRow(new ModuleSettingsRow(SANTA_HAT_NAMESPACE, this.santaHatTiltedSetting,
                    this.uiScale, this.geometry.rowRadius()), listener);
        } else if (PhiCosmeticCatalog.MASK_ID.equals(id)) {
            addRow(new ModuleChoiceSettingRow<PhiMaskColor>(MASK_NAMESPACE,
                    this.maskColorSetting, this.uiScale, this.geometry.rowRadius()), listener);
            addRow(new ModuleNumberSettingRow(MASK_NAMESPACE, this.maskOffsetSetting,
                    this.uiScale, this.geometry.rowRadius()), listener);
        } else if (PhiCosmeticCatalog.SUNGLASSES_ID.equals(id)) {
            addRow(new ModuleChoiceSettingRow<PhiSunglassesLensColor>(
                    SUNGLASSES_NAMESPACE, this.sunglassesLensColorSetting, this.uiScale,
                    this.geometry.rowRadius()), listener);
        }
    }

    private void addRow(ModuleSettingRow row, ModuleSettingRow.Listener listener) {
        row.setListener(listener);
        this.rows.add(row);
    }

    private void drawRows(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.rows.isEmpty() || this.geometry.listHeight() <= 0.0F) {
            return;
        }

        NvgScope.pushSkewed(nvg, this.geometry.listX(), this.geometry.listY());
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
        float contentHeight = this.rows.isEmpty() ? 0.0F
                : this.rows.size() * this.geometry.rowHeight()
                        + (this.rows.size() - 1) * this.geometry.rowGap();
        this.scrollState.setContentSize(contentHeight, this.geometry.listHeight());
        this.scrollState.setOffset(this.scrollState.getOffset());
    }

    private void syncStates() {
        PhiCosmeticSettings settings = this.manager != null
                ? this.manager.getSelection().getSettings() : PhiCosmeticSettings.defaults();
        PhiHeadphoneSettings headphone = settings.getHeadphoneSettings();
        PhiSantaHatSettings santaHat = settings.getSantaHatSettings();
        PhiFaceMaskSettings mask = settings.getFaceMaskSettings();
        PhiSunglassesSettings sunglasses = settings.getSunglassesSettings();
        this.colorSetting.applyEncoded(headphone.getColorScheme().getId());
        this.microphoneSetting.applyEncoded(
                Boolean.toString(headphone.isMicrophoneEnabled()));
        this.santaHatTiltedSetting.applyEncoded(Boolean.toString(santaHat.isTilted()));
        this.maskColorSetting.applyEncoded(mask.getColor().getId());
        this.maskOffsetSetting.applyEncoded(Float.toString(mask.getVerticalOffset()));
        this.sunglassesLensColorSetting.applyEncoded(
                sunglasses.getLensColor().getId());
        for (ModuleSettingRow row : this.rows) {
            row.syncState();
        }
    }

    private void applyEncodedValue(ModuleSettingRow row, String encodedValue) {
        PhiSetting<?> setting = row.getSetting();
        String normalized = setting.normalizeEncoded(encodedValue);
        if (normalized == null) {
            row.syncState();
            return;
        }

        boolean applied;
        if (setting == this.colorSetting) {
            PhiCosmeticColorScheme scheme = PhiCosmeticColorScheme.fromId(normalized);
            applied = this.manager != null && this.manager.setHeadphoneColorScheme(scheme);
        } else if (setting == this.microphoneSetting) {
            applied = this.manager != null && this.manager.setHeadphoneMicrophone(
                    Boolean.parseBoolean(normalized));
        } else if (setting == this.santaHatTiltedSetting) {
            applied = this.manager != null && this.manager.setSantaHatTilted(
                    Boolean.parseBoolean(normalized));
        } else if (setting == this.maskColorSetting) {
            applied = this.manager != null && this.manager.setFaceMaskColor(
                    PhiMaskColor.fromId(normalized));
        } else if (setting == this.maskOffsetSetting) {
            applied = this.manager != null && this.manager.setFaceMaskVerticalOffset(
                    Float.parseFloat(normalized));
        } else if (setting == this.sunglassesLensColorSetting) {
            applied = this.manager != null && this.manager.setSunglassesLensColor(
                    PhiSunglassesLensColor.fromId(normalized));
        } else {
            row.syncState();
            return;
        }

        if (applied) {
            setting.applyEncoded(normalized);
        }
        syncStates();
        if (!applied && !normalized.equals(setting.encode())) {
            showFailure();
        }
    }

    private void resetSettings() {
        boolean applied = false;
        if (this.manager != null && this.definition != null) {
            String id = this.definition.getId();
            if (PhiCosmeticCatalog.HEADPHONE_ID.equals(id)) {
                applied = this.manager.resetHeadphoneSettings();
            } else if (PhiCosmeticCatalog.CHRISTMAS_HAT_ID.equals(id)) {
                applied = this.manager.resetSantaHatSettings();
            } else if (PhiCosmeticCatalog.MASK_ID.equals(id)) {
                applied = this.manager.resetFaceMaskSettings();
            } else if (PhiCosmeticCatalog.SUNGLASSES_ID.equals(id)) {
                applied = this.manager.resetSunglassesSettings();
            }
        }
        syncStates();
        if (!applied && !currentSettingsAtDefaults()) {
            showFailure();
        }
    }

    private boolean currentSettingsAtDefaults() {
        if (this.manager == null || this.definition == null) {
            return false;
        }
        String id = this.definition.getId();
        if (PhiCosmeticCatalog.HEADPHONE_ID.equals(id)) {
            return this.manager.getHeadphoneSettings().equals(
                    PhiHeadphoneSettings.defaults());
        }
        if (PhiCosmeticCatalog.CHRISTMAS_HAT_ID.equals(id)) {
            return this.manager.getSantaHatSettings().equals(
                    PhiSantaHatSettings.defaults());
        }
        if (PhiCosmeticCatalog.MASK_ID.equals(id)) {
            return this.manager.getFaceMaskSettings().equals(
                    PhiFaceMaskSettings.defaults());
        }
        return PhiCosmeticCatalog.SUNGLASSES_ID.equals(id)
                && this.manager.getSunglassesSettings().equals(
                PhiSunglassesSettings.defaults());
    }

    private void showFailure() {
        if (this.toast != null) {
            this.toast.show(PhiI18n.get("category.cosmetics.title"),
                    PhiI18n.get("settings.save_failed"));
        }
    }

    private void requestBack() {
        if (this.backListener != null) {
            this.backListener.onBackRequested();
        }
    }

    private boolean insideList(float mouseX, float mouseY) {
        return PhiSkew.contains(mouseX, mouseY,
                this.geometry.listX() - PhiSkew.offset(this.geometry.listHeight()),
                this.geometry.listY(), this.geometry.listWidth(), this.geometry.listHeight());
    }

    private float resetX() {
        return this.geometry.header().contentRight() - this.geometry.resetWidth()
                - PhiSkew.offset(this.geometry.resetHeight());
    }

    private float headerTextWidth() {
        float gap = 10.0F * this.uiScale;
        return Math.max(0.0F, Math.min(this.geometry.header().textWidthSubpage(),
                resetX() - gap - this.geometry.textX()));
    }

    private static boolean insideRect(float pointX, float pointY, float x, float y,
                                      float width, float height) {
        return pointX >= x && pointX <= x + width
                && pointY >= y && pointY <= y + height;
    }
}
