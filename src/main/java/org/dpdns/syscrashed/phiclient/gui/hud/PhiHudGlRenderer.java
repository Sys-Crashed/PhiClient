package org.dpdns.syscrashed.phiclient.gui.hud;

/**
 * Shared renderer contract for a GUI-GL HUD element (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>Renderers implementing this contract must be invoked only inside {@link PhiHudGlPass}, outside
 * every NanoVG frame. The pass owns projection setup and GL state isolation; the renderer owns only
 * its local matrix scope and drawing. Measuring is independent of NanoVG so the real overlay and
 * the fullscreen editor can lay out the same element before the optional NanoVG frame begins.</p>
 */
public interface PhiHudGlRenderer {

    /**
     * @return the stable HUD identifier from {@code PhiHudCatalog}.
     */
    String getHudId();

    /**
     * Measures the intrinsic size at scale {@code 1.0}.
     *
     * @return the measured intrinsic size.
     */
    Size measure();

    /**
     * Draws the element inside its caller-provided local rectangle.
     *
     * @param x       the clamped left coordinate.
     * @param y       the clamped top coordinate.
     * @param width   the scaled width.
     * @param height  the scaled height.
     * @param scale   the placement scale.
     * @param context the shared background and preview context.
     */
    void draw(float x, float y, float width, float height, float scale,
            PhiHudRenderContext context);

    /**
     * Intrinsic unscaled size returned by {@link #measure()}.
     */
    final class Size {

        private final float width;
        private final float height;

        /**
         * @param width  the intrinsic width.
         * @param height the intrinsic height.
         */
        public Size(float width, float height) {
            this.width = width;
            this.height = height;
        }

        /**
         * @return the intrinsic width.
         */
        public float getWidth() {
            return this.width;
        }

        /**
         * @return the intrinsic height.
         */
        public float getHeight() {
            return this.height;
        }
    }
}
