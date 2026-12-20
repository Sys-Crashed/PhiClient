package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.component.PhiToggle;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiBooleanSetting;

/**
 * One Boolean setting row of the module settings page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The row presents the localized setting name and description on the left and the shared
 * track-and-knob switch on the right. The row never mutates the setting itself: its listener
 * routes every toggle through {@code PhiModuleManager}, and {@link #syncState()} reflects the
 * authoritative value back into the control.</p>
 */
public final class ModuleSettingsRow extends PhiComponent {

    /** Receives a request to toggle this row's setting. */
    public interface Listener {

        /**
         * @param row the row whose switch was clicked.
         */
        void onToggleRequested(ModuleSettingsRow row);
    }

    private static final float PADDING = 14.0F;
    private static final float TEXT_GAP = 12.0F;
    private static final float SWITCH_HEIGHT = 22.0F;

    private final PhiBooleanSetting setting;
    private final String nameKey;
    private final String descriptionKey;
    private final float uiScale;
    private final float cornerRadius;
    private final PhiSheen sheen = new PhiSheen();
    private final PhiToggle toggle = new PhiToggle(0.0F, 0.0F, 0.0F, 0.0F, false);

    private Listener listener;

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
        super(0.0F, 0.0F, 0.0F, 0.0F);
        if (module == null || setting == null) {
            throw new IllegalArgumentException("Module and setting must not be null.");
        }
        this.setting = setting;
        this.nameKey = "setting." + module.getId() + "." + setting.getKey() + ".name";
        this.descriptionKey = "setting." + module.getId() + "." + setting.getKey()
                + ".description";
        this.uiScale = uiScale;
        this.cornerRadius = cornerRadius;
        this.toggle.setOnToggled(new PhiToggle.Listener() {
            @Override
            public void onToggled(boolean value) {
                if (ModuleSettingsRow.this.listener != null) {
                    ModuleSettingsRow.this.listener.onToggleRequested(ModuleSettingsRow.this);
                }
            }
        });
    }

    /**
     * @param listener the toggle-request callback.
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * @return the Boolean setting represented by this row.
     */
    public PhiBooleanSetting getSetting() {
        return this.setting;
    }

    /**
     * Copies the authoritative setting value into the switch without notifying the listener.
     */
    public void syncState() {
        this.toggle.setValue(this.setting.getValue().booleanValue());
    }

    /** Clears hover feedback when the row leaves the visible scroll viewport. */
    public void clearHover() {
        setHovered(false);
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        updateHover(mouseX, mouseY);
        this.sheen.update(isHovered());
        positionToggle();
        syncState();

        int background = PhiTheme.mix(PhiTheme.level3(), PhiTheme.level4(), getHoverProgress());
        nvg.drawSkewRect(this.x, this.y, this.width, this.height, this.cornerRadius, background);
        this.sheen.drawSkew(nvg, this.x, this.y, this.width, this.height, this.cornerRadius,
                getHoverProgress(), PhiTheme.sheen());

        float padding = PADDING * this.uiScale;
        float contentLeft = PhiSkew.contentLeft(this.x, this.height, padding);
        float contentRight = PhiSkew.contentRight(this.x, this.width, padding);
        float textRight = this.toggle.getX() - TEXT_GAP * this.uiScale;
        float titleSize = 16.0F * this.uiScale;
        float descriptionSize = 11.5F * this.uiScale;
        float totalTextHeight = titleSize + 4.0F * this.uiScale + descriptionSize;
        float titleY = this.y + (this.height - totalTextHeight) * 0.5F;
        float descriptionY = titleY + titleSize + 4.0F * this.uiScale;

        FittedText.draw(nvg, PhiI18n.get(this.nameKey), contentLeft, titleY,
                Math.max(0.0F, textRight - contentLeft), PhiTheme.textPrimary(),
                titleSize, Fonts.REGULAR);
        FittedText.draw(nvg, PhiI18n.get(this.descriptionKey), contentLeft, descriptionY,
                Math.max(0.0F, textRight - contentLeft), PhiTheme.textSecondary(),
                descriptionSize, Fonts.REGULAR);

        this.toggle.draw(nvg, mouseX, mouseY, partialTicks);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return;
        }

        positionToggle();
        this.toggle.mouseClicked(mouseX, mouseY, mouseButton);
    }

    private void positionToggle() {
        float padding = PADDING * this.uiScale;
        float toggleWidth = PhiToggle.recommendedWidth(SWITCH_HEIGHT) * this.uiScale;
        float toggleHeight = SWITCH_HEIGHT * this.uiScale;
        float toggleX = PhiSkew.contentRight(this.x, this.width, padding) - toggleWidth;
        float toggleY = this.y + (this.height - toggleHeight) * 0.5F;
        this.toggle.setX(toggleX);
        this.toggle.setY(toggleY);
        this.toggle.setWidth(toggleWidth);
        this.toggle.setHeight(toggleHeight);
    }
}
