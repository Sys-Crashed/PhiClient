package org.dpdns.syscrashed.phiclient.gui.hud;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;

/**
 * Shared renderer contract for one editable HUD element (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>The same implementation serves the real in-game overlay and the later HUD editor preview.
 * Renderers measure their content at scale {@code 1.0} and draw inside a caller-provided local
 * rectangle; they never read or mutate the persisted placement and never manage the NanoVG
 * context lifecycle themselves.</p>
 */
public interface PhiHudRenderer {

    /**
     * @return the stable HUD identifier from {@code PhiHudCatalog}.
     */
    String getHudId();

    /**
     * Measures the intrinsic size at scale {@code 1.0}.
     *
     * @param nvg     the active NanoVG facade.
     * @param preview true when drawing for the HUD editor preview.
     * @return the measured intrinsic size.
     */
    Size measure(NanoVGManager nvg, boolean preview);

    /**
     * Draws the element inside its caller-provided local rectangle.
     *
     * @param nvg     the active NanoVG facade.
     * @param x       the clamped left coordinate.
     * @param y       the clamped top coordinate.
     * @param width   the scaled width.
     * @param height  the scaled height.
     * @param scale   the placement scale.
     * @param context the shared background and preview context.
     */
    void draw(NanoVGManager nvg, float x, float y, float width, float height,
            float scale, PhiHudRenderContext context);

    /**
     * Intrinsic unscaled size returned by {@link #measure(NanoVGManager, boolean)}.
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
