package org.dpdns.syscrashed.phiclient.gui.component;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.lwjgl.input.Mouse;
import org.lwjgl.nanovg.NanoVG;

/**
 * A slanted integer slider of the settings page (package
 * {@code org.dpdns.syscrashed.phiclient.gui.component}).
 *
 * <p>The control keeps the global shape of the interface (a 75 / 105 degree parallelogram), so it
 * shares the hover and click rule of the cards and the switches. The track occupies the left part and
 * the formatted value sits on the right; dragging the track changes the value in fixed steps and
 * pushes it to the {@link ChangeListener}. The page persists the value through
 * {@code PhiPerformanceConfig}.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #draw(NanoVGManager, int, int, float)} - renders the slider.</li>
 *   <li>{@link #mouseClicked(int, int, int)} / {@link #mouseReleased(int, int, int)} - drag handling.</li>
 *   <li>{@link #setValue(int)} / {@link #getValue()} - the current value.</li>
 *   <li>{@link #setChangeListener(ChangeListener)} - the change callback.</li>
 * </ul>
 */
public class PhiFpsSlider extends PhiComponent {

    /** Receives the new value of the slider. */
    public interface ChangeListener {

        /**
         * @param value the new value.
         */
        void onChanged(int value);
    }

    private final int min;
    private final int max;
    private final int step;
    private final PhiSheen sheen = new PhiSheen();

    private int value;
    private boolean dragging;
    private ChangeListener listener;
    private float trackX;
    private float trackWidth;
    private float labelWidth;

    /**
     * @param x      the left x of the bounding box.
     * @param y      the top y of the bounding box.
     * @param width  the width of the bounding box.
     * @param height the height of the bounding box.
     * @param min    the minimum value.
     * @param max    the maximum value.
     * @param step   the value step.
     * @param value  the initial value.
     */
    public PhiFpsSlider(float x, float y, float width, float height,
                        int min, int max, int step, int value) {
        super(x, y, width, height);

        this.min = min;
        this.max = max;
        this.step = Math.max(1, step);
        this.value = clamp(value);
    }

    /**
     * @return the current value.
     */
    public int getValue() {
        return this.value;
    }

    /**
     * Sets the value without notifying the listener (external sync).
     *
     * @param value the new value (clamped).
     */
    public void setValue(int value) {
        this.value = clamp(value);
    }

    /**
     * @param listener the change callback.
     */
    public void setChangeListener(ChangeListener listener) {
        this.listener = listener;
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        updateHover(mouseX, mouseY);
        this.sheen.update(isHovered());

        if (this.dragging) {
            if (Mouse.isButtonDown(0)) {
                updateFromMouse(mouseX);
            } else {
                this.dragging = false;
            }
        }

        float radius = this.height * 0.3F;
        float labelSize = PhiMetrics.FONT_BODY * (this.height / 20.0F) * 0.85F;
        String label = PhiI18n.tr("settings.guiFpsCap.value", String.valueOf(this.value));
        this.labelWidth = nvg.textWidth(this.max + " FPS", labelSize, Fonts.REGULAR);

        int background = PhiTheme.mix(PhiTheme.level4(), PhiTheme.level5(), getHoverProgress());
        nvg.drawSkewRect(this.x, this.y, this.width, this.height, radius, background);
        this.sheen.drawSkew(nvg, this.x, this.y, this.width, this.height, radius,
                getHoverProgress(), PhiTheme.sheen());

        float trackHeight = Math.max(3.0F, this.height * 0.30F);
        this.trackX = this.x + this.height * 0.25F;
        float trackRight = this.x + this.width - this.labelWidth - this.height * 0.35F;
        this.trackWidth = Math.max(4.0F, trackRight - this.trackX);

        float trackY = this.y + (this.height - trackHeight) * 0.5F;
        float trackRadius = trackHeight * 0.5F;
        nvg.drawSkewRect(this.trackX, trackY, this.trackWidth, trackHeight, trackRadius, PhiTheme.level5());

        float ratio = ratio();
        if (ratio > 0.0F) {
            nvg.drawSkewRect(this.trackX, trackY, this.trackWidth * ratio, trackHeight,
                    trackRadius, PhiTheme.accent());
        }

        nvg.drawTextAligned(label, this.x + this.width - this.height * 0.15F,
                this.y + (this.height - labelSize) * 0.5F,
                NanoVG.NVG_ALIGN_RIGHT | NanoVG.NVG_ALIGN_TOP,
                PhiTheme.textSecondary(), labelSize, Fonts.REGULAR);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || !isInside(mouseX, mouseY)) {
            return;
        }
        this.dragging = true;
        updateFromMouse(mouseX);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton == 0) {
            this.dragging = false;
        }
    }

    /**
     * Maps the pointer x onto the track and pushes the stepped value.
     *
     * @param mouseX the pointer x.
     */
    private void updateFromMouse(int mouseX) {
        if (this.trackWidth <= 0.0F) {
            return;
        }

        float ratio = (mouseX - this.trackX) / this.trackWidth;
        int raw = Math.round(this.min + Math.max(0.0F, Math.min(1.0F, ratio)) * (this.max - this.min));
        int stepped = Math.round(raw / (float) this.step) * this.step;
        int next = clamp(stepped);

        if (next != this.value) {
            this.value = next;
            if (this.listener != null) {
                this.listener.onChanged(next);
            }
        }
    }

    private float ratio() {
        return this.max > this.min ? (this.value - this.min) / (float) (this.max - this.min) : 0.0F;
    }

    private int clamp(int raw) {
        int stepped = Math.round(raw / (float) this.step) * this.step;
        return Math.max(this.min, Math.min(this.max, stepped));
    }
}
