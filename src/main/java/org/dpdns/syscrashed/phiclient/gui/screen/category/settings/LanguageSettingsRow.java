package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiCheckIcon;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.i18n.PhiLanguage;

/**
 * One language row of the Language Settings subpage
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 */
public final class LanguageSettingsRow extends PhiComponent {

    /** Receives a request to select the row's language. */
    public interface Listener {

        /**
         * @param language the requested language.
         */
        void onLanguageRequested(PhiLanguage language);
    }

    private static final PhiCheckIcon CHECK_ICON = new PhiCheckIcon();

    private static final float PADDING = 16.0F;
    private static final float LABEL_SIZE = 16.0F;
    private static final float MARKER_SLOT = 24.0F;
    private static final float MARKER_SIZE = 16.0F;

    private final PhiLanguage language;
    private final float uiScale;
    private final float cornerRadius;
    private final PhiSheen sheen = new PhiSheen();

    private Listener listener;

    /**
     * @param language     the represented language.
     * @param uiScale      the design scale factor.
     * @param cornerRadius the scaled row corner radius.
     */
    public LanguageSettingsRow(PhiLanguage language, float uiScale, float cornerRadius) {
        super(0.0F, 0.0F, 0.0F, 0.0F);
        if (language == null) {
            throw new IllegalArgumentException("Language must not be null.");
        }
        this.language = language;
        this.uiScale = uiScale;
        this.cornerRadius = cornerRadius;
    }

    /**
     * @param listener the language-request callback.
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** Clears hover feedback when the row is outside the visible viewport. */
    public void clearHover() {
        setHovered(false);
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        updateHover(mouseX, mouseY);
        this.sheen.update(isHovered());

        boolean selected = PhiI18n.current() == this.language;
        int background = selected ? PhiTheme.level5()
                : PhiTheme.mix(PhiTheme.level3(), PhiTheme.level4(), getHoverProgress());
        nvg.drawSkewRect(this.x, this.y, this.width, this.height, this.cornerRadius, background);
        this.sheen.drawSkew(nvg, this.x, this.y, this.width, this.height, this.cornerRadius,
                getHoverProgress(), PhiTheme.sheen());

        float padding = PADDING * this.uiScale;
        float contentLeft = PhiSkew.contentLeft(this.x, this.height, padding);
        float contentRight = PhiSkew.contentRight(this.x, this.width, padding);
        float labelSize = LABEL_SIZE * this.uiScale;
        float labelY = this.y + (this.height - labelSize) * 0.5F;
        float markerSize = MARKER_SIZE * this.uiScale;
        float markerSlot = MARKER_SLOT * this.uiScale;
        float markerCenterX = contentRight - markerSlot * 0.5F;
        float labelRight = contentRight - markerSlot;
        int labelColor = selected ? PhiTheme.accent()
                : PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(),
                        getHoverProgress());

        FittedText.draw(nvg, this.language.getDisplayName(), contentLeft, labelY,
                Math.max(0.0F, labelRight - contentLeft), labelColor, labelSize, Fonts.REGULAR);

        // The marker slot is always reserved, so selecting a language never shifts the label.
        if (selected) {
            CHECK_ICON.draw(nvg, markerCenterX, this.y + this.height * 0.5F,
                    markerSize, PhiTheme.accent());
        }
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || !isInside(mouseX, mouseY)) {
            return;
        }
        this.sheen.restart();
        if (this.listener != null) {
            this.listener.onLanguageRequested(this.language);
        }
    }
}
