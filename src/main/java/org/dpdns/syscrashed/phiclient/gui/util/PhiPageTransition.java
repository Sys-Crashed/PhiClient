package org.dpdns.syscrashed.phiclient.gui.util;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.utils.animation.Direction;
import org.dpdns.syscrashed.phiclient.utils.animation.EaseOutCubic;

/**
 * Shared full-content horizontal page transition used by Settings, Modules and Profile
 * (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 *
 * <p>Both pages travel across the full sheared content band. The outgoing page moves left on a
 * forward navigation and fades out, while the incoming page enters from the right. Backward
 * navigation reverses the movement. The outer Hub scissor remains active for the whole transition,
 * and no additional blur or frame is introduced.</p>
 *
 * @param <T> the page or immutable page snapshot type.
 */
public final class PhiPageTransition<T> {

    /** The established duration shared by the three category transitions. */
    public static final int STANDARD_DURATION_MS = 338;

    /** Draws one page without owning its state or geometry. */
    public interface PageDrawer<T> {

        /**
         * @param nvg          the drawing context.
         * @param page         the page or snapshot to draw.
         * @param partialTicks frame interpolation factor.
         */
        void draw(NanoVGManager nvg, T page, float partialTicks);
    }

    private final EaseOutCubic animation;
    private boolean running;

    /** Creates a transition with the standard category duration. */
    public PhiPageTransition() {
        this(STANDARD_DURATION_MS);
    }

    /**
     * @param durationMillis transition duration in milliseconds.
     */
    public PhiPageTransition(int durationMillis) {
        this.animation = new EaseOutCubic(Math.max(1, durationMillis), 1.0D);
    }

    /**
     * Starts a new transition in the requested direction.
     *
     * @param direction playback direction.
     */
    public void start(Direction direction) {
        this.animation.setDirection(direction != null ? direction : Direction.FORWARDS);
        this.animation.reset();
        this.running = true;
    }

    /** Cancels a transition without drawing another frame. */
    public void stop() {
        this.running = false;
    }

    /** Advances completion state for the current frame. */
    public void advance() {
        if (this.running && this.animation.isDone(this.animation.getDirection())) {
            this.running = false;
        }
    }

    /** @return true while the two pages are moving. */
    public boolean isRunning() {
        return this.running;
    }

    /**
     * Draws the outgoing and incoming pages inside the shared sheared content band.
     *
     * @param nvg          the drawing context.
     * @param layout       the current Hub layout.
     * @param outgoing     the page being left behind.
     * @param incoming     the page being entered.
     * @param drawer       page-specific drawing callback.
     * @param partialTicks frame interpolation factor.
     */
    public void draw(NanoVGManager nvg, PhiHubLayout layout, T outgoing, T incoming,
                     PageDrawer<T> drawer, float partialTicks) {
        if (!this.running || outgoing == null || incoming == null || drawer == null) {
            return;
        }

        float padding = layout.getPadding();
        float contentTop = layout.getHubY() + padding;
        float contentBottom = layout.getHubY() + layout.getHubHeight() - padding;
        float contentHeight = Math.max(0.0F, contentBottom - contentTop);
        float contentLeft = layout.getBandInnerEdgeXAt(contentTop) + padding;
        float contentRight = layout.getRightEdgeXAt(contentTop) - padding;
        float contentWidth = Math.max(0.0F, contentRight - contentLeft);

        if (contentHeight <= 0.0F || contentWidth <= 0.0F) {
            drawer.draw(nvg, incoming, partialTicks);
            return;
        }

        float progress = this.animation.getValueFloat();
        nvg.save();
        NvgScope.skewTo(nvg, contentLeft, contentTop);
        nvg.intersectScissor(0.0F, 0.0F, contentWidth, contentHeight);
        NvgScope.unskewFrom(nvg, contentLeft, contentTop);

        if (this.animation.getDirection() == Direction.BACKWARDS) {
            drawPage(nvg, incoming, -contentWidth * progress, 1.0F, drawer, partialTicks);
            drawPage(nvg, outgoing, contentWidth * (1.0F - progress), progress,
                    drawer, partialTicks);
        } else {
            drawPage(nvg, outgoing, -contentWidth * progress, 1.0F - progress,
                    drawer, partialTicks);
            drawPage(nvg, incoming, contentWidth * (1.0F - progress), 1.0F,
                    drawer, partialTicks);
        }
        nvg.restore();
    }

    private static <T> void drawPage(NanoVGManager nvg, T page, float offsetX, float alpha,
                                     PageDrawer<T> drawer, float partialTicks) {
        nvg.save();
        nvg.translate(offsetX, 0.0F);
        nvg.setGlobalAlpha(alpha);
        drawer.draw(nvg, page, partialTicks);
        nvg.resetGlobalAlpha();
        nvg.restore();
    }
}
