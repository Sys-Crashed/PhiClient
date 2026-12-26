package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;

/**
 * The visible "reset defaults" action of the module settings page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The button uses the shared slanted-card language and shows both the reset icon and a localized
 * label, so the action does not depend on an undiscoverable shortcut. Clicking it asks the owner to
 * reset the selected module's functional settings.</p>
 */
public final class ModuleResetButton extends PhiComponent {

    /** Receives a request to reset the current module's settings. */
    public interface Listener {

        /** Called when the user presses the button. */
        void onResetRequested();
    }

    private final PhiSheen sheen = new PhiSheen();
    private final String labelKey;
    private float uiScale = 1.0F;
    private float cornerRadius;
    private Listener listener;

    /**
     * Creates an unconfigured reset button.
     */
    public ModuleResetButton() {
        this("modules.settings.reset");
    }

    /**
     * Creates an unconfigured reset button with an explicit localization key.
     *
     * @param labelKey the localized action label.
     */
    public ModuleResetButton(String labelKey) {
        super(0.0F, 0.0F, 0.0F, 0.0F);
        if (labelKey == null || labelKey.trim().isEmpty()) {
            throw new IllegalArgumentException("Reset label key must not be blank.");
        }
        this.labelKey = labelKey;
    }

    /**
     * Updates the button's geometry and design scale.
     *
     * @param x            the left x of the bounding box.
     * @param y            the top y of the button.
     * @param width        the bounding width.
     * @param height       the button height.
     * @param uiScale      the design scale factor.
     * @param cornerRadius the scaled corner radius.
     */
    public void configure(float x, float y, float width, float height, float uiScale,
                          float cornerRadius) {
        setX(x);
        setY(y);
        setWidth(width);
        setHeight(height);
        this.uiScale = uiScale;
        this.cornerRadius = cornerRadius;
    }

    /**
     * @param listener the reset callback.
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.width <= 0.0F || this.height <= 0.0F) {
            return;
        }

        updateHover(mouseX, mouseY);
        this.sheen.update(isHovered());

        int background = PhiTheme.mix(PhiTheme.level3(), PhiTheme.level4(), getHoverProgress());
        nvg.drawSkewRect(this.x, this.y, this.width, this.height, this.cornerRadius, background);
        this.sheen.drawSkew(nvg, this.x, this.y, this.width, this.height, this.cornerRadius,
                getHoverProgress(), PhiTheme.sheen());

        float padding = this.height * 0.32F;
        float contentLeft = PhiSkew.contentLeft(this.x, this.height, padding);
        float contentRight = PhiSkew.contentRight(this.x, this.width, padding);
        float iconSize = this.height * 0.44F;
        float iconCenterX = contentLeft + iconSize * 0.5F;
        float iconCenterY = this.y + this.height * 0.5F;
        float textSize = PhiMetrics.FONT_BODY * this.uiScale;
        float textX = iconCenterX + iconSize * 0.5F + 7.0F * this.uiScale;

        PhiIcons.RESET.draw(nvg, iconCenterX, iconCenterY, iconSize,
                PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.accent(), getHoverProgress()));
        FittedText.draw(nvg, PhiI18n.get(this.labelKey), textX,
                this.y + (this.height - textSize) * 0.5F,
                Math.max(0.0F, contentRight - textX),
                PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), getHoverProgress()),
                textSize, Fonts.REGULAR);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || this.listener == null || !isInside(mouseX, mouseY)) {
            return;
        }

        this.listener.onResetRequested();
    }
}
