package org.dpdns.syscrashed.phiclient.gui.screen.category;

import org.dpdns.syscrashed.phiclient.gui.component.PhiCard;
import org.dpdns.syscrashed.phiclient.gui.component.PhiFpsSlider;
import org.dpdns.syscrashed.phiclient.gui.component.PhiLanguageSelector;
import org.dpdns.syscrashed.phiclient.gui.component.PhiToggle;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.settings.PhiPerformanceConfig;

/**
 * The settings page of the PhiHub (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category}).
 *
 * <p>The page hosts the theme switch of the design specification: a toggle that switches between the
 * dark and the light palette of the interface. The remaining settings (language drop down, ...) are
 * implemented in a later stage.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #layout(PhiHubLayout)} - builds the cards of the page.</li>
 * </ul>
 */
public class SettingsCategory extends PhiCategory {

    /** Width of the theme switch. */
    private static final float TOGGLE_WIDTH = 38.0F;

    /** Height of the theme switch. */
    private static final float TOGGLE_HEIGHT = 20.0F;

    /** Width of the language selector (three segments plus the gaps). */
    private static final float LANGUAGE_WIDTH = 216.0F;

    /** Width of the GUI frame-rate slider. */
    private static final float SLIDER_WIDTH = 200.0F;

    private final PhiToggle themeToggle;

    private final PhiToggle vboToggle;

    private final PhiFpsSlider guiFpsSlider;

    private final PhiLanguageSelector languageSelector = new PhiLanguageSelector(0.0F, 0.0F, 0.0F, 0.0F);

    /**
     * Creates the settings page.
     */
    public SettingsCategory() {
        super("Setting", PhiIcons.SETTINGS);

        this.themeToggle = new PhiToggle(0.0F, 0.0F, 0.0F, 0.0F, PhiTheme.isLight());
        this.themeToggle.setOnToggled(new PhiToggle.Listener() {
            @Override
            public void onToggled(boolean value) {
                PhiTheme.setActive(value ? PhiTheme.LIGHT : PhiTheme.DARK);
            }
        });

        this.guiFpsSlider = new PhiFpsSlider(0.0F, 0.0F, 0.0F, 0.0F,
                PhiPerformanceConfig.MIN_GUI_FPS_CAP,
                PhiPerformanceConfig.MAX_GUI_FPS_CAP,
                PhiPerformanceConfig.GUI_FPS_CAP_STEP,
                PhiPerformanceConfig.get().getGuiFpsCap());
        this.guiFpsSlider.setChangeListener(new PhiFpsSlider.ChangeListener() {
            @Override
            public void onChanged(int value) {
                PhiPerformanceConfig.get().setGuiFpsCap(value);
            }
        });

        this.vboToggle = new PhiToggle(0.0F, 0.0F, 0.0F, 0.0F,
                PhiPerformanceConfig.get().isForceVbo());
        this.vboToggle.setOnToggled(new PhiToggle.Listener() {
            @Override
            public void onToggled(boolean value) {
                PhiPerformanceConfig.get().setForceVbo(value);
            }
        });
    }

    @Override
    public void layout(PhiHubLayout layout) {
        clearComponents();

        float uiScale = layout.getUiScale();
        float cardHeight = PhiMetrics.CARD_HEIGHT * uiScale;
        float spacing = PhiMetrics.CARD_SPACING * uiScale;
        float cardPadding = PhiMetrics.CARD_PADDING * uiScale;
        float top = layout.getHubY() + layout.getPadding();

        // Theme row: a card with the theme switch on its right side.
        float cardBottom = top + cardHeight;
        float cardX = contentLeft(layout, cardBottom);
        float cardWidth = contentRight(layout, cardBottom) - cardX;

        float toggleWidth = TOGGLE_WIDTH * uiScale;
        float toggleHeight = TOGGLE_HEIGHT * uiScale;
        float toggleY = top + (cardHeight - toggleHeight) * 0.5F;

        // The switch shares the content column of the card - the same right edge as the status text of
        // the other cards, otherwise the two would not be aligned.
        float toggleX = PhiSkew.contentRight(cardX, cardWidth, cardPadding) - toggleWidth;

        this.themeToggle.setX(toggleX);
        this.themeToggle.setY(toggleY);
        this.themeToggle.setWidth(toggleWidth);
        this.themeToggle.setHeight(toggleHeight);
        this.themeToggle.setValue(PhiTheme.isLight());

        PhiCard themeCard = new PhiCard(cardX, top, cardWidth, cardHeight, uiScale,
                PhiI18n.get("settings.theme.title"), PhiI18n.get("settings.theme.desc"), null);
        themeCard.setTrailing(this.themeToggle);

        this.components.add(themeCard);

        // Language row: a card with the three-segment language selector on its right side. The
        // selector shares the content column of the card, the same right edge as the theme switch.
        top += cardHeight + spacing;
        cardBottom = top + cardHeight;
        cardX = contentLeft(layout, cardBottom);
        cardWidth = contentRight(layout, cardBottom) - cardX;

        float selectorWidth = LANGUAGE_WIDTH * uiScale;
        float selectorHeight = TOGGLE_HEIGHT * uiScale;
        float selectorY = top + (cardHeight - selectorHeight) * 0.5F;
        float selectorX = PhiSkew.contentRight(cardX, cardWidth, cardPadding) - selectorWidth;

        this.languageSelector.setX(selectorX);
        this.languageSelector.setY(selectorY);
        this.languageSelector.setWidth(selectorWidth);
        this.languageSelector.setHeight(selectorHeight);

        PhiCard languageCard = new PhiCard(cardX, top, cardWidth, cardHeight, uiScale,
                PhiI18n.get("settings.language.title"), PhiI18n.get("settings.language.desc"), null);
        languageCard.setTrailing(this.languageSelector);

        this.components.add(languageCard);

        // GUI frame-rate row: the world itself stays uncapped, every open screen follows this limit.
        top += cardHeight + spacing;
        cardBottom = top + cardHeight;
        cardX = contentLeft(layout, cardBottom);
        cardWidth = contentRight(layout, cardBottom) - cardX;

        float sliderWidth = SLIDER_WIDTH * uiScale;
        float sliderHeight = TOGGLE_HEIGHT * uiScale;
        float sliderY = top + (cardHeight - sliderHeight) * 0.5F;
        float sliderX = PhiSkew.contentRight(cardX, cardWidth, cardPadding) - sliderWidth;

        this.guiFpsSlider.setX(sliderX);
        this.guiFpsSlider.setY(sliderY);
        this.guiFpsSlider.setWidth(sliderWidth);
        this.guiFpsSlider.setHeight(sliderHeight);
        this.guiFpsSlider.setValue(PhiPerformanceConfig.get().getGuiFpsCap());

        PhiCard fpsCard = new PhiCard(cardX, top, cardWidth, cardHeight, uiScale,
                PhiI18n.get("settings.guiFpsCap.title"), PhiI18n.get("settings.guiFpsCap.desc"), null);
        fpsCard.setTrailing(this.guiFpsSlider);

        this.components.add(fpsCard);

        // VBO row: the switch shares the right edge of the other controls.
        top += cardHeight + spacing;
        cardBottom = top + cardHeight;
        cardX = contentLeft(layout, cardBottom);
        cardWidth = contentRight(layout, cardBottom) - cardX;

        float vboWidth = TOGGLE_WIDTH * uiScale;
        float vboHeight = TOGGLE_HEIGHT * uiScale;
        float vboY = top + (cardHeight - vboHeight) * 0.5F;
        float vboX = PhiSkew.contentRight(cardX, cardWidth, cardPadding) - vboWidth;

        this.vboToggle.setX(vboX);
        this.vboToggle.setY(vboY);
        this.vboToggle.setWidth(vboWidth);
        this.vboToggle.setHeight(vboHeight);
        this.vboToggle.setValue(PhiPerformanceConfig.get().isForceVbo());

        PhiCard vboCard = new PhiCard(cardX, top, cardWidth, cardHeight, uiScale,
                PhiI18n.get("settings.forceVbo.title"), PhiI18n.get("settings.forceVbo.desc"), null);
        vboCard.setTrailing(this.vboToggle);

        this.components.add(vboCard);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        // The theme switch and the language selector are not part of the component list (the cards
        // draw them), so they have to receive the clicks on their own.
        this.themeToggle.mouseClicked(mouseX, mouseY, mouseButton);
        this.languageSelector.mouseClicked(mouseX, mouseY, mouseButton);
        this.guiFpsSlider.mouseClicked(mouseX, mouseY, mouseButton);
        this.vboToggle.mouseClicked(mouseX, mouseY, mouseButton);

        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        // Sliders only stop dragging when the release reaches them.
        this.guiFpsSlider.mouseReleased(mouseX, mouseY, mouseButton);

        super.mouseReleased(mouseX, mouseY, mouseButton);
    }
}
