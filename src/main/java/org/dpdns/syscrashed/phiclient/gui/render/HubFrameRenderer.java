package org.dpdns.syscrashed.phiclient.gui.render;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.navigation.PhiNavBar;
import org.dpdns.syscrashed.phiclient.gui.screen.category.PhiCategory;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.EntranceAnimation;

/**
 * The frames of the hub window
 * (package {@code org.dpdns.syscrashed.phiclient.gui.render}).
 *
 * <p>The window body, the navigation band, the clip of the window and the diagonal wipe of the
 * theme change are the decoration of the hub; they do not belong to the screen that orchestrates
 * the frames. This object owns them, so the screen only decides <em>when</em> a frame is drawn and
 * <em>what</em> it contains.</p>
 */
public final class HubFrameRenderer {

    /** Dark modal mask that keeps light-theme dialogs legible over a white blurred frame. */
    private static final int MODAL_SCRIM = 0x66000000;

    /** The geometry of the hub. */
    private final PhiHubLayout layout;

    /**
     * @param layout the geometry of the hub.
     */
    public HubFrameRenderer(PhiHubLayout layout) {
        this.layout = layout;
    }

    /**
     * Draws the window body, the navigation band and the active page - but not the modal overlay
     * nor the toast. This is the first NanoVG frame of the modal path, drawn before the local
     * blur.
     *
     * @param nvg          the NanoVG drawing context.
     * @param category     the active page.
     * @param navBar       the navigation band.
     * @param mouseX       the pointer x.
     * @param mouseY       the pointer y.
     * @param partialTicks the render interpolation factor.
     * @param intro        the progress of the open animation.
     * @param pageProgress the progress of the page transition.
     * @param screenWidth  the width of the screen.
     * @param screenHeight the height of the screen.
     */
    public void drawHubBase(NanoVGManager nvg, PhiCategory category, PhiNavBar navBar,
                            int mouseX, int mouseY, float partialTicks, float intro,
                            float pageProgress, int screenWidth, int screenHeight) {
        applyHubScale(nvg, intro);

        drawWindow(nvg);

        // Content area of the active page. After a navigation switch the new page slides up from
        // below and fades in, while the previous page is hidden immediately.
        float pageShift = EntranceAnimation.rise(pageProgress) * this.layout.getUiScale();

        float hubX = this.layout.getHubX();
        float hubY = this.layout.getHubY();
        float hubWidth = this.layout.getHubWidth();
        float hubHeight = this.layout.getHubHeight();
        float offset = this.layout.getSkewOffset();

        nvg.save();
        nvg.setGlobalAlpha(pageProgress);

        applyWindowScissor(nvg, hubX, hubY, hubWidth, hubHeight, offset);

        nvg.translate(0.0F, pageShift);
        category.draw(nvg, this.layout, mouseX, mouseY, partialTicks);
        nvg.restore();
        nvg.resetGlobalAlpha();

        // A component may reset the scissor while drawing its own clipped areas - re-apply the
        // window clip so the navigation band stays inside the window. The restore above already
        // undid the page shift, so the scissor is anchored to the window again.
        applyWindowScissor(nvg, hubX, hubY, hubWidth, hubHeight, offset);

        // Navigation band entries.
        navBar.draw(nvg, mouseX, mouseY, partialTicks);

        nvg.restore();

        // The tooltip is drawn above everything - it may overlap the content area.
        navBar.drawTooltip(nvg, screenWidth, screenHeight);
    }

    /**
     * Draws one overlay frame of the modal path: the modal overlay, or the secondary dialog on top
     * of it. The hub blurs the frame before each of them, so the second dialog also softens the
     * first one. The toast is drawn in its own frame afterwards.
     *
     * @param nvg          the NanoVG drawing context.
     * @param category     the active page.
     * @param mouseX       the pointer x.
     * @param mouseY       the pointer y.
     * @param partialTicks the render interpolation factor.
     * @param intro        the progress of the open animation.
     * @param screenWidth  the scaled screen width.
     * @param screenHeight the scaled screen height.
     * @param secondary    true for the second dialog on top of the overlay.
     */
    public void drawOverlayFrame(NanoVGManager nvg, PhiCategory category, int mouseX, int mouseY,
                                 float partialTicks, float intro, int screenWidth,
                                 int screenHeight, boolean secondary) {
        if (!secondary) {
            drawModalScrim(nvg, category.getModalProgress(), screenWidth, screenHeight);
        }
        applyHubScale(nvg, intro);
        if (secondary) {
            category.drawSecondaryOverlay(nvg, mouseX, mouseY, partialTicks);
        } else {
            category.drawOverlayLayer(nvg, mouseX, mouseY, partialTicks);
        }
        nvg.restore();
    }

    /**
     * Draws a uniform full-screen dim mask behind the primary modal layer. A full-screen mask avoids
     * introducing a visible edge along the Hub window while preserving dialog contrast.
     *
     * @param nvg          NanoVG drawing context.
     * @param progress     eased modal entrance progress.
     * @param screenWidth  the scaled screen width.
     * @param screenHeight the scaled screen height.
     */
    private void drawModalScrim(NanoVGManager nvg, float progress, int screenWidth,
                                int screenHeight) {
        float alpha = Math.max(0.0F, Math.min(1.0F, progress));
        if (alpha <= 0.001F) {
            return;
        }
        nvg.drawRect(0.0F, 0.0F, screenWidth, screenHeight,
                PhiTheme.withAlpha(MODAL_SCRIM, alpha));
    }

    /**
     * Applies the open / close scale of the hub (the window shrinks a little while it animates).
     *
     * @param nvg   the NanoVG drawing context.
     * @param intro the progress of the open animation.
     */
    public void applyHubScale(NanoVGManager nvg, float intro) {
        float centerX = this.layout.getHubX() + this.layout.getHubWidth() * 0.5F;
        float centerY = this.layout.getHubY() + this.layout.getHubHeight() * 0.5F;
        float scale = EntranceAnimation.scale(intro);

        nvg.save();
        nvg.translate(centerX, centerY);
        nvg.scale(scale, scale);
        nvg.translate(-centerX, -centerY);
    }

    /**
     * Draws the window body and the navigation band. Both are built from sheared rounded
     * rectangles, so the band shares the exact corner arcs of the window it is placed in.
     *
     * <p>While the theme changes, the window is not simply cross faded: it is wiped diagonally from
     * the lower left corner to the upper right corner.</p>
     *
     * @param nvg the NanoVG drawing context.
     */
    public void drawWindow(NanoVGManager nvg) {
        float hubX = this.layout.getHubX();
        float hubY = this.layout.getHubY();
        float hubWidth = this.layout.getHubWidth();
        float hubHeight = this.layout.getHubHeight();
        float offset = this.layout.getSkewOffset();
        float radius = PhiMetrics.CORNER_RADIUS * this.layout.getUiScale();
        float bandWidth = this.layout.getBandWidth();

        NvgScope.pushSkewed(nvg, hubX + offset, hubY);

        if (PhiTheme.isTransitioning()) {
            drawWiped(nvg, 0.0F, 0.0F, hubWidth, hubHeight, radius,
                    PhiTheme.previous().level1, PhiTheme.active().level1, false);
            drawWiped(nvg, 0.0F, 0.0F, bandWidth, hubHeight, radius,
                    PhiTheme.previous().level2, PhiTheme.active().level2, true);
        } else {
            // Window body (the global rounded parallelogram).
            nvg.drawRoundedRect(0.0F, 0.0F, hubWidth, hubHeight, radius, PhiTheme.level1());

            // Navigation band on the left side: it hugs the slanted left edge of the window, so its
            // outer corners share the corner arcs of the window while its inner edge stays
            // straight.
            nvg.drawRoundedRectVarying(0.0F, 0.0F, bandWidth, hubHeight, radius, 0.0F, 0.0F, radius,
                    PhiTheme.level2());
        }

        NvgScope.pop(nvg);
    }

    /**
     * Clips the following drawing to the slanted window shape of the hub. The scissor is set in
     * the sheared coordinate system of the window, so the clip follows its slanted edges; the
     * shear is undone afterwards while the scissor keeps the shape it was transformed into. Must be
     * called whenever the current transform matches the hub window (no page shift applied).
     *
     * @param nvg       the NanoVG drawing context.
     * @param hubX      the left edge of the hub window.
     * @param hubY      the top edge of the hub window.
     * @param hubWidth  the width of the hub window.
     * @param hubHeight the height of the hub window.
     * @param offset    the shear offset of the hub window.
     */
    public void applyWindowScissor(NanoVGManager nvg, float hubX, float hubY, float hubWidth,
                                   float hubHeight, float offset) {
        NvgScope.skewTo(nvg, hubX + offset, hubY);
        nvg.scissor(0.0F, 0.0F, hubWidth, hubHeight);
        NvgScope.unskewFrom(nvg, hubX + offset, hubY);
    }

    /**
     * Draws a shape that is wiped diagonally: the lower left corner changes first, the upper right
     * corner last.
     *
     * @param nvg      the NanoVG drawing context.
     * @param x        the left x of the shape.
     * @param y        the top y of the shape.
     * @param width    the width of the shape.
     * @param height   the height of the shape.
     * @param radius   the corner radius of the shape.
     * @param oldColor the color before the transition.
     * @param newColor the color after the transition.
     * @param varying  whether the shape uses different radii for its corners.
     */
    public void drawWiped(NanoVGManager nvg, float x, float y, float width, float height,
                          float radius, int oldColor, int newColor, boolean varying) {
        final int strips = 48;
        float stripHeight = height / strips;
        float progress = PhiTheme.transition();

        for (int i = 0; i < strips; i++) {
            float stripY = i * stripHeight;

            // The axis of the wipe - the lower left corner comes first, the upper right one last.
            float axis = (1.0F - (i + 0.5F) / strips) * 0.5F;
            float local = (progress - axis * 0.55F) / 0.45F;
            local = Math.max(0.0F, Math.min(1.0F, local));

            int color = PhiTheme.mix(oldColor, newColor, local);

            nvg.scissor(x, y + stripY, width, stripHeight + 1.0F);

            if (varying) {
                nvg.drawRoundedRectVarying(x, y, width, height, radius, 0.0F, 0.0F, radius, color);
            } else {
                nvg.drawRoundedRect(x, y, width, height, radius, color);
            }
        }

        nvg.resetScissor();
    }
}
