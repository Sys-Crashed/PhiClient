package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.component.PhiToggle;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiBooleanSetting;

/**
 * One Boolean setting row of the module settings page (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The row uses the shared {@link PhiToggle}; its listener routes changes through the page to
 * {@code PhiModuleManager}, and {@link #syncState()} reflects the authoritative value back into
 * the control.</p>
 */
public final class ModuleSettingsRow extends ModuleSettingRow {

    private static final float SWITCH_HEIGHT = 22.0F;

    private final PhiBooleanSetting setting;
    private final PhiToggle toggle = new PhiToggle(0.0F, 0.0F, 0.0F, 0.0F, false);

    /**
     * Creates a Boolean setting row.
     *
     * @param module       the owning module.
     * @param setting      the Boolean setting displayed by this row.
     * @param uiScale      the design scale factor.
     * @param cornerRadius the scaled row corner radius.
     */
    public ModuleSettingsRow(PhiModule module, PhiBooleanSetting setting, float uiScale,
                             float cornerRadius) {
        super(module, setting, uiScale, cornerRadius);
        this.setting = setting;
        bindToggle();
    }

    /**
     * Creates a Boolean row outside the module registry.
     *
     * @param settingNamespace localization namespace.
     * @param setting          the Boolean setting displayed by this row.
     * @param uiScale          the design scale factor.
     * @param cornerRadius     the scaled row corner radius.
     */
    public ModuleSettingsRow(String settingNamespace, PhiBooleanSetting setting, float uiScale,
                             float cornerRadius) {
        super(settingNamespace, setting, uiScale, cornerRadius);
        this.setting = setting;
        bindToggle();
    }

    private void bindToggle() {
        this.toggle.setOnToggled(new PhiToggle.Listener() {
            @Override
            public void onToggled(boolean value) {
                requestToggle();
            }
        });
    }

    @Override
    public void syncState() {
        this.toggle.setValue(this.setting.getValue().booleanValue());
    }

    @Override
    protected float textRightFor(float contentRight) {
        float toggleWidth = PhiToggle.recommendedWidth(SWITCH_HEIGHT) * this.uiScale;
        return contentRight - toggleWidth - TEXT_GAP * this.uiScale;
    }

    @Override
    protected void drawControl(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        positionToggle();
        this.toggle.draw(nvg, mouseX, mouseY, partialTicks);
    }

    @Override
    protected void handleClick(int mouseX, int mouseY) {
        positionToggle();
        this.toggle.mouseClicked(mouseX, mouseY, 0);
    }

    private void positionToggle() {
        float toggleWidth = PhiToggle.recommendedWidth(SWITCH_HEIGHT) * this.uiScale;
        float toggleHeight = SWITCH_HEIGHT * this.uiScale;
        float toggleX = contentRight() - toggleWidth;
        float toggleY = this.y + (this.height - toggleHeight) * 0.5F;
        this.toggle.setX(toggleX);
        this.toggle.setY(toggleY);
        this.toggle.setWidth(toggleWidth);
        this.toggle.setHeight(toggleHeight);
    }
}
