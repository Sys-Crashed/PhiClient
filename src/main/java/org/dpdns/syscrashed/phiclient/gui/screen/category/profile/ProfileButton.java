package org.dpdns.syscrashed.phiclient.gui.screen.category.profile;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;

/**
 * Skewed text button used by the Profile category (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category.profile}).
 */
public final class ProfileButton extends PhiComponent {

    /** Visual role of the button. */
    public enum Style {
        PRIMARY,
        SECONDARY,
        DANGER
    }

    /** Click callback. */
    public interface Listener {
        void onClicked();
    }

    private float uiScale;
    private final String labelKey;
    private final Style style;
    private final PhiSheen sheen = new PhiSheen();
    private Listener listener;
    private boolean enabled = true;

    /**
     * @param x        bounding left.
     * @param y        bounding top.
     * @param width    bounding width.
     * @param height   bounding height.
     * @param uiScale  design scale.
     * @param labelKey translation key.
     * @param style    visual role.
     */
    public ProfileButton(float x, float y, float width, float height, float uiScale,
                         String labelKey, Style style) {
        super(x, y, width, height);
        this.uiScale = uiScale;
        this.labelKey = labelKey;
        this.style = style;
    }

    /**
     * @param x      bounding left.
     * @param y      bounding top.
     * @param width  bounding width.
     * @param height bounding height.
     * @param scale  design scale.
     */
    public void configure(float x, float y, float width, float height, float scale) {
        setX(x);
        setY(y);
        setWidth(width);
        setHeight(height);
        this.uiScale = scale;
    }

    /**
     * @param listener click callback.
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * @param enabled whether the button accepts clicks.
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        updateHover(this.enabled ? mouseX : -1, this.enabled ? mouseY : -1);
        boolean hovered = this.enabled && isHovered();
        this.sheen.update(hovered);
        float progress = this.enabled ? getHoverProgress() : 0.0F;

        int base = this.style == Style.PRIMARY ? PhiTheme.level4() : PhiTheme.level3();
        int hover = this.style == Style.PRIMARY ? PhiTheme.level5() : PhiTheme.level4();
        nvg.drawSkewRect(this.x, this.y, this.width, this.height,
                this.height * 0.34F, PhiTheme.mix(base, hover, progress));
        if (this.enabled) {
            this.sheen.drawSkew(nvg, this.x, this.y, this.width, this.height,
                    this.height * 0.34F, progress, PhiTheme.sheen());
        }

        float padding = this.height * 0.28F;
        float contentLeft = PhiSkew.contentLeft(this.x, this.height, padding);
        float contentRight = PhiSkew.contentRight(this.x, this.width, padding);
        float fontSize = Math.min(13.0F * this.uiScale, this.height * 0.46F);
        float textY = this.y + (this.height - fontSize) * 0.5F;
        int color;
        if (!this.enabled) {
            color = PhiTheme.textSecondary();
        } else if (this.style == Style.DANGER) {
            color = PhiTheme.danger();
        } else if (this.style == Style.PRIMARY) {
            color = PhiTheme.accent();
        } else {
            color = PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), progress);
        }
        FittedText.draw(nvg, PhiI18n.get(this.labelKey), contentLeft, textY,
                Math.max(0.0F, contentRight - contentLeft), color, fontSize, Fonts.REGULAR);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (!this.enabled || mouseButton != 0 || this.listener == null
                || !isInside(mouseX, mouseY)) {
            return;
        }
        this.sheen.restart();
        this.listener.onClicked();
    }
}
