package org.dpdns.syscrashed.phiclient.gui.component;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiCheckIcon;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiCrossIcon;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.EntranceAnimation;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;

/**
 * The boolean toggle switch of the PhiClient interface
 * (package {@code org.dpdns.syscrashed.phiclient.gui.component}).
 *
 * <p>The switch consists of two 75 / 105-degree parallelogram tiles separated by a small parallel
 * gap. The left tile carries a check mark and the right tile carries a cross. The larger
 * accent-colored knob slides over one of them: in the off state it covers the left check and
 * exposes the right cross; in the on state it covers the right cross and exposes the left check.
 * The symbols stay fixed, so the 180 ms transition consists only of the knob sliding above them.
 * There is no outline, gradient, or blur.</p>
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

    /** Width-to-height ratio of the two-tile composition. */
    private static final float WIDTH_TO_HEIGHT = 8.0F / 3.0F;

    /** Duration of the knob slide in milliseconds. */
    private static final float TRANSITION_MS = 180.0F;

    /** Parallel gap between the two tile positions relative to the switch height. */
    private static final float GAP_RATIO = 0.09F;

    /** Indicator tile height relative to the knob height. */
    private static final float SLOT_HEIGHT_RATIO = 0.88F;

    /** Check-mark icon box relative to the indicator tile height. */
    private static final float CHECK_SIZE_RATIO = 0.60F;

    /** Cross icon box relative to the indicator tile height. */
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

    private final PhiSheen sheen = new PhiSheen();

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
     * Returns the width that preserves the intended two-tile proportions.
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
     * Tests the whole two-tile parallelogram against a point.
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
        this.sheen.update(isHovered());
        updatePosition(System.currentTimeMillis());

        float shear = PhiSkew.offset(this.height);
        float gap = this.height * GAP_RATIO;
        float knobWidth = (this.width - shear - gap) * 0.5F;
        float slotWidth = knobWidth;
        float slotHeight = this.height * SLOT_HEIGHT_RATIO;
        if (knobWidth <= 0.01F || slotHeight <= 0.01F) {
            return;
        }

        float slotY = this.y + (this.height - slotHeight) * 0.5F;
        float slotOffset = (knobWidth + shear) * 0.5F
                - (slotWidth + PhiSkew.offset(slotHeight)) * 0.5F;
        float travel = knobWidth + gap;
        float leftSlotX = this.x + slotOffset;
        float rightSlotX = this.x + travel + slotOffset;
        int slotColor = PhiTheme.mix(PhiTheme.level4(), PhiTheme.level5(),
                getHoverProgress());

        drawSlot(nvg, leftSlotX, slotY, slotWidth, slotHeight, slotColor);
        drawSlot(nvg, rightSlotX, slotY, slotWidth, slotHeight, slotColor);

        float centerY = this.y + this.height * 0.5F;
        float leftCenterX = leftSlotX + slotWidth * 0.5F
                + PhiSkew.offset(slotHeight) * 0.5F;
        float rightCenterX = rightSlotX + slotWidth * 0.5F
                + PhiSkew.offset(slotHeight) * 0.5F;
        int symbolColor = PhiTheme.accent();

        CHECK_ICON.draw(nvg, leftCenterX, centerY, slotHeight * CHECK_SIZE_RATIO, symbolColor);
        CROSS_ICON.draw(nvg, rightCenterX, centerY, slotHeight * CROSS_SIZE_RATIO, symbolColor);

        float knobX = this.x + travel * this.position;
        nvg.drawSkewRect(knobX, this.y, knobWidth, this.height, 0.0F, symbolColor);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || !isInside(mouseX, mouseY)) {
            return;
        }

        this.sheen.restart();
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

    private void drawSlot(NanoVGManager nvg, float x, float y, float width, float height,
                          int color) {
        nvg.drawSkewRect(x, y, width, height, 0.0F, color);
        this.sheen.drawSkew(nvg, x, y, width, height, 0.0F,
                getHoverProgress(), PhiTheme.sheen());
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
