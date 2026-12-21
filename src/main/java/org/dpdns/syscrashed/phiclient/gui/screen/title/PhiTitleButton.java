package org.dpdns.syscrashed.phiclient.gui.screen.title;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.util.HoverTint;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;

/**
 * A button of the title screen (package {@code org.dpdns.syscrashed.phiclient.gui.screen.title}).
 *
 * <p>The button is the global shape of the client - a rounded parallelogram - so the outline and
 * the hit area stay identical: the pointer test runs through {@link PhiSkew#contains(float, float,
 * float, float, float, float)} and never through a plain rectangle. The hover feedback is the
 * shared one of the interface: a sheen sweeps along the slanted axis (260 ms) and a faint tint
 * stays while the pointer rests inside (120 ms in, 420 ms out).</p>
 */
public final class PhiTitleButton {

    /** Size of the label. */
    private static final float FONT_SIZE = 9.5F;

    /** Fill of the button: rgba(230, 230, 230, 0.35). */
    private static final int FILL = 0x59E6E6E6;

    /** Color of the label. */
    private static final int LABEL = 0xFFFFFFFF;

    /** Color of the hover feedback. */
    private static final int FEEDBACK = 0x59FFFFFF;

    /** Fill of a disabled button. */
    private static final int FILL_DISABLED = 0x26E6E6E6;

    /** Label color of a disabled button. */
    private static final int LABEL_DISABLED = 0x80FFFFFF;

    /** Minimum horizontal padding that the label keeps to the slanted edges of the button. */
    private static final float LABEL_PADDING = 8.0F;

    /** The translation key of the label, resolved on every frame so a language switch applies. */
    private final String labelKey;

    private final PhiSheen sheen = new PhiSheen();

    private final Runnable action;

    private float x;
    private float y;
    private float width;
    private float height;
    private float radius;

    private float hoverAmount;
    private long lastFrame;
    private boolean enabled = true;

    public PhiTitleButton(String labelKey, float x, float y, float width, float height, float radius,
                          Runnable action) {
        this.labelKey = labelKey;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.radius = radius;
        this.action = action;
    }

    /**
     * Moves the button to a new position and size (the layout follows the window).
     */
    public void setBounds(float x, float y, float width, float height, float radius) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.radius = radius;
    }

    /**
     * @param enabled whether the button accepts hover and click feedback.
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            this.hoverAmount = 0.0F;
            this.sheen.update(false);
        }
    }

    /** @return whether the button accepts clicks. */
    public boolean isEnabled() {
        return this.enabled;
    }

    /**
     * @return whether the point is inside the slanted shape of the button.
     */
    public boolean contains(float pointX, float pointY) {
        return PhiSkew.contains(pointX, pointY, this.x, this.y, this.width, this.height);
    }

    /**
     * Advances the hover feedback of the button.
     *
     * @param hovered whether the pointer currently rests inside the button.
     */
    public void update(boolean hovered) {
        long now = System.currentTimeMillis();
        long delta = this.lastFrame == 0L ? 0L : now - this.lastFrame;
        this.lastFrame = now;

        boolean activeHover = hovered && this.enabled;
        this.hoverAmount = HoverTint.approach(this.hoverAmount, activeHover, delta);
        this.sheen.update(activeHover);
    }

    /**
     * Draws the button: the translucent surface, the hover feedback and the label. The label is
     * centred inside the slanted shape, so it sits half of the slant offset to the right.
     */
    public void draw(NanoVGManager nvg) {
        nvg.drawSkewRect(this.x, this.y, this.width, this.height, this.radius,
                this.enabled ? FILL : FILL_DISABLED);

        if (this.enabled) {
            this.sheen.drawSkew(nvg, this.x, this.y, this.width, this.height, this.radius,
                    this.hoverAmount, FEEDBACK);
        }

        float textY = this.y + (this.height - FONT_SIZE) * 0.5F - FONT_SIZE * 0.08F;
        float textX = this.x + this.width * 0.5F + PhiSkew.offset(this.height) * 0.5F;

        // The label is resolved on every frame, so a language switch is reflected immediately. The
        // translated text may be longer than the English one, so it is cut to the inner width of
        // the button instead of spilling over the slanted edges.
        String label = nvg.limitText(PhiI18n.get(this.labelKey), FONT_SIZE, Fonts.REGULAR,
                Math.max(0.0F, this.width - LABEL_PADDING * 2.0F));

        nvg.drawTextCentered(label, textX, textY,
                this.enabled ? LABEL : LABEL_DISABLED, FONT_SIZE, Fonts.REGULAR);
    }

    /**
     * Runs the action of the button.
     */
    public void click() {
        if (this.enabled && this.action != null) {
            this.action.run();
        }
    }
}
