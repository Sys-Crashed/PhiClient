package org.dpdns.syscrashed.phiclient.gui.component;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiCheckIcon;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiCrossIcon;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.EntranceAnimation;

/**
 * The boolean toggle switch of the PhiClient interface
 * (package {@code org.dpdns.syscrashed.phiclient.gui.component}).
 *
 * <p>The switch is one long, rounded 75 / 105-degree parallelogram track with a shorter rounded
 * accent-colored knob layered above it. The left half of the track carries a check mark and the
 * right half carries a cross. In the off state the knob covers the left check and exposes the right
 * cross; in the on state it covers the right cross and exposes the left check. The symbols stay
 * fixed, so the 180 ms transition consists only of the knob sliding across the track. There is no
 * outline, gradient, sheen, or blur.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #recommendedWidth(float)} - the width that preserves the control's intended aspect
 *       ratio.</li>
 *   <li>{@link #draw(NanoVGManager, int, int, float)} - renders the switch.</li>
 *   <li>{@link #mouseClicked(int, int, int)} - toggles the switch.</li>
 *   <li>{@link #contains(float, float)} - tests the full switch hit region.</li>
 *   <li>{@link #isValue()} / {@link #setValue(boolean)} - the state of the switch.</li>
 *   <li>{@link #setOnToggled(Listener)} - the callback that receives a state change.</li>
 * </ul>
 */
public class PhiToggle extends PhiComponent {

    /** Callback that is invoked when the user toggles the switch. */
    public interface Listener {
        /**
         * @param value the new state of the switch.
         */
        void onToggled(boolean value);
    }

    /** Width-to-height ratio of the track and knob composition. */
    private static final float WIDTH_TO_HEIGHT = 8.0F / 3.0F;

    /** Duration of the knob slide in milliseconds. */
    private static final float TRANSITION_MS = 180.0F;

    /** Track height relative to the full knob height. */
    private static final float TRACK_HEIGHT_RATIO = 0.88F;

    /** Corner radius relative to each shape's own height. */
    private static final float CORNER_RADIUS_RATIO = 0.28F;

    /** Check-mark icon box relative to the track height. */
    private static final float CHECK_SIZE_RATIO = 0.60F;

    /** Cross icon box relative to the track height. */
    private static final float CROSS_SIZE_RATIO = 0.40F;

    private static final PhiCheckIcon CHECK_ICON = new PhiCheckIcon();
    private static final PhiCrossIcon CROSS_ICON = new PhiCrossIcon();

    private boolean value;

    /** The animated position of the knob (0 = off / left, 1 = on / right). */
    private float position;

    private float animationFrom;
    private float animationTo;
    private long animationStart;

    private Listener listener;

    /**
     * @param x      the left x of the switch's bounding box.
     * @param y      the top y of the switch.
     * @param width  the bounding width of the switch.
     * @param height the height of the switch.
     * @param value  the initial state of the switch.
     */
    public PhiToggle(float x, float y, float width, float height, boolean value) {
        super(x, y, width, height);

        this.value = value;
        this.position = value ? 1.0F : 0.0F;
        this.animationFrom = this.position;
        this.animationTo = this.position;
    }

    /**
     * Returns the width that preserves the intended track and knob proportions.
     *
     * @param height the switch height.
     * @return the recommended bounding width.
     */
    public static float recommendedWidth(float height) {
        return Math.max(0.0F, height) * WIDTH_TO_HEIGHT;
    }

    /**
     * @param listener the callback that receives the state changes.
     */
    public void setOnToggled(Listener listener) {
        this.listener = listener;
    }

    /**
     * @return true if the switch is on.
     */
    public boolean isValue() {
        return this.value;
    }

    /**
     * Sets the state of the switch without notifying the listener. A changed value starts the same
     * slide animation as a click, so an owner can safely copy an authoritative state back after a
     * rejected toggle.
     *
     * @param value the new state.
     */
    public void setValue(boolean value) {
        if (this.value == value) {
            return;
        }

        this.value = value;
        beginTransition();
    }

    /**
     * Tests the complete track region against a point.
     *
     * @param pointX the point x.
     * @param pointY the point y.
     * @return true when the point is inside the switch's overall hit region.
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
        updatePosition(System.currentTimeMillis());

        float shear = PhiSkew.offset(this.height);
        float trackHeight = this.height * TRACK_HEIGHT_RATIO;
        float trackShear = PhiSkew.offset(trackHeight);
        float trackWidth = this.width - trackShear;
        float knobWidth = trackWidth * 0.5F;
        float travel = this.width - knobWidth - shear;
        if (trackWidth <= 0.01F || trackHeight <= 0.01F || knobWidth <= 0.01F
                || travel <= 0.01F) {
            return;
        }

        float trackY = this.y + (this.height - trackHeight) * 0.5F;
        float trackRadius = trackHeight * CORNER_RADIUS_RATIO;
        int trackColor = PhiTheme.mix(PhiTheme.level4(), PhiTheme.level5(),
                getHoverProgress());
        nvg.drawSkewRect(this.x, trackY, trackWidth, trackHeight, trackRadius, trackColor);

        float centerY = this.y + this.height * 0.5F;
        float leftCenterX = this.x + trackWidth * 0.25F + trackShear * 0.5F;
        float rightCenterX = leftCenterX + knobWidth;
        int symbolColor = PhiTheme.accent();

        CHECK_ICON.draw(nvg, leftCenterX, centerY, trackHeight * CHECK_SIZE_RATIO, symbolColor);
        CROSS_ICON.draw(nvg, rightCenterX, centerY, trackHeight * CROSS_SIZE_RATIO, symbolColor);

        float knobX = this.x + travel * this.position;
        float knobRadius = this.height * CORNER_RADIUS_RATIO;
        nvg.drawSkewRect(knobX, this.y, knobWidth, this.height, knobRadius, symbolColor);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || !isInside(mouseX, mouseY)) {
            return;
        }

        this.value = !this.value;
        beginTransition();

        if (this.listener != null) {
            this.listener.onToggled(this.value);
        }
    }

    @Override
    protected boolean isInside(float pointX, float pointY) {
        if (this.width <= 0.0F || this.height <= 0.0F) {
            return false;
        }

        float edgeWidth = this.width - PhiSkew.offset(this.height);
        return edgeWidth > 0.0F
                && PhiSkew.contains(pointX, pointY, this.x, this.y,
                edgeWidth, this.height);
    }

    private void beginTransition() {
        float target = this.value ? 1.0F : 0.0F;
        if (Math.abs(target - this.position) < 0.001F) {
            this.position = target;
            this.animationFrom = target;
            this.animationTo = target;
            this.animationStart = 0L;
            return;
        }

        this.animationFrom = this.position;
        this.animationTo = target;
        this.animationStart = System.currentTimeMillis();
    }

    private void updatePosition(long now) {
        if (this.animationStart == 0L) {
            return;
        }

        float progress = Math.min(1.0F,
                (now - this.animationStart) / TRANSITION_MS);
        float eased = EntranceAnimation.easeOutCubic(progress);
        this.position = this.animationFrom
                + (this.animationTo - this.animationFrom) * eased;
        if (progress >= 1.0F) {
            this.position = this.animationTo;
            this.animationStart = 0L;
        }
    }
}
