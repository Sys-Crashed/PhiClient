package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.component.shape.PhiRoundedSquareShape;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;

/**
 * The page-level checkbox switch of the module browser
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The visual follows SoarClient's compact checkbox/toggle control: a rounded capsule track,
 * an accent gradient that fades in for the enabled state, and a circular knob that slides between
 * the two inset positions. The control is placed at the lower-right corner of the whole page and
 * remains controlled by the module manager: a click only asks the owner to attempt the
 * transition.</p>
 */
public final class ModulePowerButton extends PhiComponent {

    /** Receives a request to toggle the currently selected module. */
    public interface ActionListener {

        /** Called when the user presses the switch. */
        void onToggleRequested();
    }

    /** Duration of the slider and track-color transition in milliseconds. */
    private static final float TRANSITION_MS = 180.0F;

    private ActionListener listener;
    private boolean enabled;
    private float enabledAmount;
    private long lastFrame = System.currentTimeMillis();

    /**
     * Creates an unconfigured switch. Geometry is supplied by the browser layout.
     */
    public ModulePowerButton() {
        super(0.0F, 0.0F, 0.0F, 0.0F, PhiRoundedSquareShape.INSTANCE);
    }

    /**
     * Updates the switch rectangle for the current hub geometry.
     *
     * @param x      the left x of the capsule.
     * @param y      the top y of the capsule.
     * @param width  the capsule width.
     * @param height the capsule height.
     */
    public void configure(float x, float y, float width, float height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /**
     * @param listener the callback invoked when the user presses the switch.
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
     * @return true when the point is inside the capsule.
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

        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;
        float target = this.enabled ? 1.0F : 0.0F;
        this.enabledAmount += (target - this.enabledAmount)
                * Math.min(1.0F, deltaMs / TRANSITION_MS);

        // SoarClient proportions: a 34x16 track, 7px corner radius, 11px knob and a 2.5px inset.
        float radius = this.height * (7.0F / 16.0F);
        float inset = this.height * (2.5F / 16.0F);
        float knobSize = this.height * (11.0F / 16.0F);
        float travel = this.width - knobSize - inset * 2.0F;

        int track = PhiTheme.mix(PhiTheme.level4(), PhiTheme.level5(), getHoverProgress());
        nvg.drawRoundedRect(this.x, this.y, this.width, this.height, radius, track);

        if (this.enabledAmount > 0.001F) {
            int accent = PhiTheme.accent();
            nvg.drawGradientRoundedRect(this.x, this.y, this.width, this.height, radius,
                    PhiTheme.withAlpha(accent, this.enabledAmount),
                    PhiTheme.withAlpha(accent, this.enabledAmount * 0.72F));
        }

        int contrast = contrastOnAccent(PhiTheme.accent());
        int knobColor = PhiTheme.mix(PhiTheme.textSecondary(), contrast, this.enabledAmount);
        float knobX = this.x + inset + travel * this.enabledAmount;
        float knobY = this.y + inset;
        nvg.drawRoundedRect(knobX, knobY, knobSize, knobSize, knobSize * 0.5F, knobColor);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || this.listener == null || !isInside(mouseX, mouseY)) {
            return;
        }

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
