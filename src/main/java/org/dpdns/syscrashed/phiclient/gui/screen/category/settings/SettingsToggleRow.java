package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.component.PhiToggle;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;

/**
 * One Boolean Settings row with the shared {@link PhiToggle}
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 */
public final class SettingsToggleRow extends PhiComponent {

    /** Supplies the authoritative value of the row. */
    public interface StateProvider {

        /** @return the current authoritative Boolean value. */
        boolean get();
    }

    /** Receives a request to change the row's value. */
    public interface Listener {

        /**
         * @param requested the requested value.
         * @return true when the authoritative owner accepted the change.
         */
        boolean onToggleRequested(boolean requested);
    }

    private static final float PADDING = 14.0F;
    private static final float TEXT_GAP = 12.0F;
    private static final float SWITCH_HEIGHT = 22.0F;

    private final String nameKey;
    private final String descriptionKey;
    private final float uiScale;
    private final float cornerRadius;
    private final StateProvider stateProvider;
    private final PhiSheen sheen = new PhiSheen();
    private final PhiToggle toggle = new PhiToggle(0.0F, 0.0F, 0.0F, 0.0F, false);

    /**
     * @param nameKey        the localization key of the row title.
     * @param descriptionKey the localization key of the row description.
     * @param uiScale        the design scale factor.
     * @param cornerRadius   the scaled row corner radius.
     * @param stateProvider  the authoritative value provider.
     * @param listener       the change callback.
     */
    public SettingsToggleRow(String nameKey, String descriptionKey, float uiScale,
                             float cornerRadius, StateProvider stateProvider,
                             final Listener listener) {
        super(0.0F, 0.0F, 0.0F, 0.0F);
        if (stateProvider == null) {
            throw new IllegalArgumentException("State provider must not be null.");
        }
        this.nameKey = nameKey;
        this.descriptionKey = descriptionKey;
        this.uiScale = uiScale;
        this.cornerRadius = cornerRadius;
        this.stateProvider = stateProvider;
        this.toggle.setValue(stateProvider.get());
        this.toggle.setOnToggled(new PhiToggle.Listener() {
            @Override
            public void onToggled(boolean value) {
                boolean accepted = listener != null && listener.onToggleRequested(value);
                if (!accepted) {
                    SettingsToggleRow.this.toggle.setValue(
                            SettingsToggleRow.this.stateProvider.get());
                }
            }
        });
    }

    /** Copies the authoritative value into the switch without notifying the listener. */
    public void syncState() {
        this.toggle.setValue(this.stateProvider.get());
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
        this.toggle.setX(PhiSkew.contentRight(this.x, this.width, padding) - toggleWidth);
        this.toggle.setY(this.y + (this.height - toggleHeight) * 0.5F);
        this.toggle.setWidth(toggleWidth);
        this.toggle.setHeight(toggleHeight);
    }
}
