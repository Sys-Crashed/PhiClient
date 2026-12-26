package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting;

/**
 * Shared geometry and text layout for one module setting row (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>Rows render the same card, title and description; concrete subclasses own the right-side
 * control and translate pointer gestures into encoded setting values for
 * {@code PhiModuleManager}.</p>
 */
public abstract class ModuleSettingRow extends PhiComponent {

    /** Receives setting changes requested by a row control. */
    public interface Listener {

        /**
         * @param row the Boolean row whose switch was clicked.
         */
        void onToggleRequested(ModuleSettingRow row);

        /**
         * @param row          the row whose value changed.
         * @param encodedValue the canonical encoded value to persist.
         */
        void onValueChangeRequested(ModuleSettingRow row, String encodedValue);
    }

    /** Horizontal padding inside a row in design pixels. */
    protected static final float PADDING = 14.0F;

    /** Gap between the text column and the right-side control in design pixels. */
    protected static final float TEXT_GAP = 12.0F;

    private final String moduleId;
    private final PhiSetting<?> setting;
    private final String nameKey;
    private final String descriptionKey;
    private final float cornerRadius;
    private final PhiSheen sheen = new PhiSheen();

    /** Design scale factor shared with the owning settings page. */
    protected final float uiScale;

    private Listener listener;

    /**
     * Creates a setting row.
     *
     * @param module       the owning module.
     * @param setting      the setting represented by this row.
     * @param uiScale      the design scale factor.
     * @param cornerRadius the scaled row corner radius.
     */
    protected ModuleSettingRow(PhiModule module, PhiSetting<?> setting, float uiScale,
                               float cornerRadius) {
        this(module != null ? module.getId() : null, setting, uiScale, cornerRadius);
    }

    /**
     * Creates a setting row not owned by a {@link PhiModule}. The namespace is used for the shared
     * {@code setting.<namespace>.<key>.name/description} localization keys.
     *
     * @param settingNamespace stable localization namespace.
     * @param setting          the setting represented by this row.
     * @param uiScale          the design scale factor.
     * @param cornerRadius     the scaled row corner radius.
     */
    protected ModuleSettingRow(String settingNamespace, PhiSetting<?> setting, float uiScale,
                               float cornerRadius) {
        super(0.0F, 0.0F, 0.0F, 0.0F);
        if (settingNamespace == null || setting == null) {
            throw new IllegalArgumentException("Setting namespace and setting must not be null.");
        }
        this.moduleId = settingNamespace;
        this.setting = setting;
        this.nameKey = "setting." + settingNamespace + "." + setting.getKey() + ".name";
        this.descriptionKey = "setting." + settingNamespace + "." + setting.getKey()
                + ".description";
        this.uiScale = uiScale;
        this.cornerRadius = cornerRadius;
    }

    /**
     * @param listener the change callback.
     */
    public final void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * @return the setting represented by this row.
     */
    public final PhiSetting<?> getSetting() {
        return this.setting;
    }

    /** Clears hover feedback when the row leaves the visible scroll viewport. */
    public final void clearHover() {
        setHovered(false);
    }

    /**
     * Copies the authoritative setting value into the row's control without notifying the
     * listener.
     */
    public abstract void syncState();

    /** Commits any direct-manipulation gesture before the page closes or changes. */
    public void finishInteraction() {
        // Default no-op.
    }

    @Override
    public final void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        updateHover(mouseX, mouseY);
        this.sheen.update(isHovered());
        syncState();

        int background = PhiTheme.mix(PhiTheme.level3(), PhiTheme.level4(),
                getHoverProgress());
        nvg.drawSkewRect(this.x, this.y, this.width, this.height, this.cornerRadius, background);
        this.sheen.drawSkew(nvg, this.x, this.y, this.width, this.height, this.cornerRadius,
                getHoverProgress(), PhiTheme.sheen());

        float contentLeft = PhiSkew.contentLeft(this.x, this.height, padding());
        float contentRight = PhiSkew.contentRight(this.x, this.width, padding());
        float textRight = Math.max(contentLeft, textRightFor(contentRight));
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

        drawControl(nvg, mouseX, mouseY, partialTicks);
    }

    @Override
    public final void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || !isInside(mouseX, mouseY)) {
            return;
        }
        handleClick(mouseX, mouseY);
    }

    @Override
    public final void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton == 0) {
            handleRelease(mouseX, mouseY);
        }
    }

    /** @return the scaled row padding. */
    protected final float padding() {
        return PADDING * this.uiScale;
    }

    /** @return the row's content right edge. */
    protected final float contentRight() {
        return PhiSkew.contentRight(this.x, this.width, padding());
    }

    /** @return the owning module id. */
    protected final String moduleId() {
        return this.moduleId;
    }

    /** Requests the owning view to flip a Boolean setting. */
    protected final void requestToggle() {
        if (this.listener != null) {
            this.listener.onToggleRequested(this);
        }
    }

    /**
     * Requests the owning view to apply an encoded setting value.
     *
     * @param encodedValue the canonical encoded value.
     */
    protected final void requestValue(String encodedValue) {
        if (this.listener != null) {
            this.listener.onValueChangeRequested(this, encodedValue);
        }
    }

    /**
     * @param contentRight the row's content right edge.
     * @return the right edge reserved for the title and description.
     */
    protected abstract float textRightFor(float contentRight);

    /**
     * Draws the right-side setting control.
     *
     * @param nvg          the NanoVG context.
     * @param mouseX       the pointer x.
     * @param mouseY       the pointer y.
     * @param partialTicks the render interpolation value.
     */
    protected abstract void drawControl(NanoVGManager nvg, int mouseX, int mouseY,
                                        float partialTicks);

    /**
     * Handles a primary click inside the row.
     *
     * @param mouseX the click x.
     * @param mouseY the click y.
     */
    protected abstract void handleClick(int mouseX, int mouseY);

    /**
     * Handles a primary release. Subclasses with drag gestures override this.
     *
     * @param mouseX the release x.
     * @param mouseY the release y.
     */
    protected void handleRelease(int mouseX, int mouseY) {
        // Default no-op.
    }
}
