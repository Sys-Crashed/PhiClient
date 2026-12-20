package org.dpdns.syscrashed.phiclient.gui.screen.category;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.component.PhiCard;
import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.component.PhiLanguageSelector;
import org.dpdns.syscrashed.phiclient.gui.component.PhiToggle;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiToast;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;
import org.dpdns.syscrashed.phiclient.management.settings.PhiUserSettings;

/**
 * The settings page of the PhiHub (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category}).
 *
 * <p>The page hosts the theme toggle, the HUD rounded-corner toggle and the three-segment language
 * selector. The performance policy of the client (forced VBO, 60 fps GUI cap) is fixed and
 * deliberately not exposed as a setting.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #layout(PhiHubLayout)} - builds the cards of the page.</li>
 * </ul>
 */
public class SettingsCategory extends PhiCategory {

    /** Height of the theme switch. */
    private static final float TOGGLE_HEIGHT = 20.0F;

    /** Width of the language selector (three segments plus the gaps). */
    private static final float LANGUAGE_WIDTH = 216.0F;

    private final PhiToggle themeToggle;

    private final PhiModuleManager modules;

    private final PhiUserSettings userSettings;

    private final PhiToast toast;

    private final PhiToggle hudRoundedToggle;

    private final PhiLanguageSelector languageSelector = new PhiLanguageSelector(0.0F, 0.0F, 0.0F, 0.0F);

    /**
     * Creates the settings page.
     */
    public SettingsCategory() {
        super("Setting", PhiIcons.SETTINGS);

        this.modules = PhiClient.getInstance().getModuleManager();
        this.userSettings = PhiClient.getInstance().getUserSettings();
        this.toast = PhiClient.getInstance().getGuiManager().getToast();

        this.themeToggle = new PhiToggle(0.0F, 0.0F, 0.0F, 0.0F, PhiTheme.isLight());
        this.themeToggle.setOnToggled(new PhiToggle.Listener() {
            @Override
            public void onToggled(boolean value) {
                PhiTheme.Mode requested = value ? PhiTheme.Mode.LIGHT : PhiTheme.Mode.DARK;
                if (!SettingsCategory.this.userSettings.setTheme(requested)) {
                    SettingsCategory.this.themeToggle.setValue(PhiTheme.isLight());
                    showSaveFailure();
                }
            }
        });

        this.hudRoundedToggle = new PhiToggle(0.0F, 0.0F, 0.0F, 0.0F,
                this.modules.isHudRoundedCorners());
        this.hudRoundedToggle.setOnToggled(new PhiToggle.Listener() {
            @Override
            public void onToggled(boolean value) {
                if (!SettingsCategory.this.modules.setHudRoundedCorners(value)) {
                    SettingsCategory.this.hudRoundedToggle.setValue(
                            SettingsCategory.this.modules.isHudRoundedCorners());
                }
            }
        });
    }

    @Override
    public void layout(PhiHubLayout layout) {
        clearComponents();

        float uiScale = layout.getUiScale();
        float spacing = PhiMetrics.CARD_SPACING * uiScale;
        float top = layout.getHubY() + layout.getPadding();
        float toggleWidth = PhiToggle.recommendedWidth(TOGGLE_HEIGHT) * uiScale;
        float toggleHeight = TOGGLE_HEIGHT * uiScale;

        this.themeToggle.setValue(PhiTheme.isLight());
        top = addSettingCard(layout, top, "settings.theme.title", "settings.theme.desc",
                this.themeToggle, toggleWidth, toggleHeight) + spacing;

        this.hudRoundedToggle.setValue(this.modules.isHudRoundedCorners());
        top = addSettingCard(layout, top, "settings.hud_rounded.title", "settings.hud_rounded.desc",
                this.hudRoundedToggle, toggleWidth, toggleHeight) + spacing;

        addSettingCard(layout, top, "settings.language.title", "settings.language.desc",
                this.languageSelector, LANGUAGE_WIDTH * uiScale, toggleHeight);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        // Trailing controls are drawn by their cards, so they receive clicks separately.
        this.themeToggle.mouseClicked(mouseX, mouseY, mouseButton);
        this.hudRoundedToggle.mouseClicked(mouseX, mouseY, mouseButton);
        this.languageSelector.mouseClicked(mouseX, mouseY, mouseButton);

        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    /**
     * Lays out one settings row and returns its bottom coordinate.
     */
    private float addSettingCard(PhiHubLayout layout, float top, String titleKey,
            String descriptionKey, PhiComponent trailing, float trailingWidth, float trailingHeight) {
        float uiScale = layout.getUiScale();
        float cardHeight = PhiMetrics.CARD_HEIGHT * uiScale;
        float cardBottom = top + cardHeight;
        float cardX = contentLeft(layout, cardBottom);
        float cardWidth = contentRight(layout, cardBottom) - cardX;
        float cardPadding = PhiMetrics.CARD_PADDING * uiScale;

        trailing.setX(PhiSkew.contentRight(cardX, cardWidth, cardPadding) - trailingWidth);
        trailing.setY(top + (cardHeight - trailingHeight) * 0.5F);
        trailing.setWidth(trailingWidth);
        trailing.setHeight(trailingHeight);

        PhiCard card = new PhiCard(cardX, top, cardWidth, cardHeight, uiScale,
                PhiI18n.get(titleKey), PhiI18n.get(descriptionKey), null);
        card.setTrailing(trailing);
        this.components.add(card);
        return cardBottom;
    }

    private void showSaveFailure() {
        if (this.toast != null) {
            this.toast.show(PhiI18n.get("toast.theme.title"), PhiI18n.get("settings.save_failed"));
        }
    }
}
