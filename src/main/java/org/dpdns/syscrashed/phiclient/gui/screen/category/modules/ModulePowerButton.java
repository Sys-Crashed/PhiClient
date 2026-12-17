package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.layout.SkewedRect;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;

/**
 * The power control at the lower-right corner of a module preview
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The control is a controlled button: it never changes its own state. The owner calls
 * {@link #setEnabled(boolean)} with the module's real manager state, and a click only asks the owner
 * to attempt the transition. The label, background, track and knob therefore cannot present a false
 * enabled state when the module manager rejects a change.</p>
 */
public final class ModulePowerButton extends PhiComponent {

    /** Receives a request to toggle the currently selected module. */
    public interface ActionListener {

        /** Called when the user presses the power button. */
        void onToggleRequested();
    }

    /** Duration of the state transition in milliseconds. */
    private static final float TRANSITION_MS = 160.0F;

    private final PhiSheen sheen = new PhiSheen();

    private ActionListener listener;
    private boolean enabled;
    private float enabledAmount;
    private float uiScale = 1.0F;
    private float cornerRadius;
    private long lastFrame = System.currentTimeMillis();

    /**
     * Creates an unconfigured power button. Geometry and scale are supplied by the browser layout.
     */
    public ModulePowerButton() {
        super(0.0F, 0.0F, 0.0F, 0.0F);
    }

    /**
     * Updates the button rectangle for the current hub geometry.
     *
     * @param x            the left x of the bounding box.
     * @param y            the top y of the bounding box.
     * @param width        the bounding width.
     * @param height       the bounding height.
     * @param cornerRadius the scaled corner radius.
     * @param uiScale      the design scale factor.
     */
    public void configure(float x, float y, float width, float height, float cornerRadius,
                          float uiScale) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.cornerRadius = cornerRadius;
        this.uiScale = uiScale;
    }

    /**
     * @param listener the callback invoked when the user presses the button.
     */
    public void setActionListener(ActionListener listener) {
        this.listener = listener;
    }

    /**
     * Applies the module's real state without triggering the action listener.
     *
     * @param enabled whether the selected module is currently enabled.
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * @param pointX the point x.
     * @param pointY the point y.
     * @return true when the point is inside the slanted button shape.
     */
    public boolean contains(float pointX, float pointY) {
        return isInside(pointX, pointY);
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.width <= 0.0F || this.height <= 0.0F) {
            return;
        }

        updateHover(mouseX, mouseY);
        this.sheen.update(isHovered());

        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;
        float target = this.enabled ? 1.0F : 0.0F;
        this.enabledAmount += (target - this.enabledAmount)
                * Math.min(1.0F, deltaMs / TRANSITION_MS);

        float pressScale = getPressScale();
        float drawWidth = this.width * pressScale;
        float drawHeight = this.height * pressScale;
        float centerX = this.x + this.width * 0.5F + PhiSkew.offset(this.height) * 0.5F;
        float centerY = this.y + this.height * 0.5F;
        float drawX = centerX - drawWidth * 0.5F - PhiSkew.offset(drawHeight) * 0.5F;
        float drawY = centerY - drawHeight * 0.5F;
        float radius = this.cornerRadius * pressScale;

        int offBackground = PhiTheme.mix(PhiTheme.level4(), PhiTheme.level5(), getHoverProgress());
        int background = PhiTheme.mix(offBackground, PhiTheme.accent(), this.enabledAmount);
        nvg.drawSkewRect(drawX, drawY, drawWidth, drawHeight, radius, background);
        int contrast = contrastOnAccent(background);
        this.sheen.drawSkew(nvg, drawX, drawY, drawWidth, drawHeight, radius,
                getHoverProgress(), contrast);

        float padding = 15.0F * this.uiScale;
        SkewedRect content = new SkewedRect(drawX, drawY, drawWidth, drawHeight, padding);
        float contentLeft = content.contentLeft();
        float contentRight = content.contentRight();

        float trackWidth = 30.0F * this.uiScale;
        float trackHeight = 13.0F * this.uiScale;
        float trackY = drawY + (drawHeight - trackHeight) * 0.5F;
        int accentContrast = contrastOnAccent(PhiTheme.accent());
        int track = PhiTheme.mix(PhiTheme.level5(), accentContrast, this.enabledAmount);
        nvg.drawSkewRect(contentLeft, trackY, trackWidth, trackHeight,
                trackHeight * 0.5F, track);

        float inset = 2.0F * this.uiScale;
        float knobSize = trackHeight - inset * 2.0F;
        float travel = trackWidth - knobSize - inset * 2.0F;
        float knobX = contentLeft + inset + travel * this.enabledAmount;
        float knobY = trackY + inset;
        int knob = PhiTheme.mix(PhiTheme.textPrimary(), PhiTheme.accent(), this.enabledAmount);
        nvg.drawSkewRect(knobX, knobY, knobSize, knobSize, knobSize * 0.5F, knob);

        String label = PhiI18n.get(this.enabled ? "modules.toggle.enabled" : "modules.toggle.disabled");
        float fontSize = 14.0F * this.uiScale;
        float textX = contentLeft + trackWidth + 10.0F * this.uiScale;
        float textY = drawY + (drawHeight - fontSize) * 0.5F;
        FittedText.draw(nvg, label, textX, textY, Math.max(0.0F, contentRight - textX),
                contrast, fontSize, Fonts.REGULAR);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || this.listener == null || !isInside(mouseX, mouseY)) {
            return;
        }

        beginPress();
        this.sheen.restart();
        this.listener.onToggleRequested();
    }

    private static int contrastOnAccent(int accent) {
        int red = (accent >> 16) & 0xFF;
        int green = (accent >> 8) & 0xFF;
        int blue = accent & 0xFF;
        float luminance = (red * 299.0F + green * 587.0F + blue * 114.0F) / 255000.0F;
        return luminance >= 0.56F ? 0xFF111318 : 0xFFFFFFFF;
    }
}
