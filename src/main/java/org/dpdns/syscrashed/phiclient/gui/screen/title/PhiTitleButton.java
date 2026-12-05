package org.dpdns.syscrashed.phiclient.gui.screen.title;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.util.HoverTint;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;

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

    private final String label;

    private final PhiSheen sheen = new PhiSheen();

    private final Runnable action;

    private float x;
    private float y;
    private float width;
    private float height;
    private float radius;

    private float hoverAmount;
    private long lastFrame;

    public PhiTitleButton(String label, float x, float y, float width, float height, float radius,
                          Runnable action) {
        this.label = label;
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

        this.hoverAmount = HoverTint.approach(this.hoverAmount, hovered, delta);
        this.sheen.update(hovered);
    }

    /**
     * Draws the button: the translucent surface, the hover feedback and the label. The label is
     * centred inside the slanted shape, so it sits half of the slant offset to the right.
     */
    public void draw(NanoVGManager nvg) {
        nvg.drawSkewRect(this.x, this.y, this.width, this.height, this.radius, FILL);

        this.sheen.drawSkew(nvg, this.x, this.y, this.width, this.height, this.radius,
                this.hoverAmount, FEEDBACK);

        float textY = this.y + (this.height - FONT_SIZE) * 0.5F - FONT_SIZE * 0.08F;
        float textX = this.x + this.width * 0.5F + PhiSkew.offset(this.height) * 0.5F;

        nvg.drawTextCentered(this.label, textX, textY, LABEL, FONT_SIZE, Fonts.REGULAR);
    }

    /**
     * Runs the action of the button.
     */
    public void click() {
        if (this.action != null) {
            this.action.run();
        }
    }
}
