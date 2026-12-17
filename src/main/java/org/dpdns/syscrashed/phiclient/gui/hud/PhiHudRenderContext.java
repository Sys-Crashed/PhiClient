package org.dpdns.syscrashed.phiclient.gui.hud;

/**
 * Per-frame rendering context shared by HUD element renderers (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>The context carries the optional full-screen blurred framebuffer image and the viewport in
 * the current NanoVG coordinate space. Real overlays and the future editor preview can therefore
 * feed the same renderer with either a live or preview context.</p>
 */
public final class PhiHudRenderContext {

    private final int blurImage;
    private final float viewportWidth;
    private final float viewportHeight;
    private final boolean preview;

    /**
     * @param blurImage       the NanoVG image handle of the blurred background, or {@code 0}.
     * @param viewportWidth   the viewport width in NanoVG coordinates.
     * @param viewportHeight  the viewport height in NanoVG coordinates.
     * @param preview         whether this context is for the HUD editor preview.
     */
    public PhiHudRenderContext(int blurImage, float viewportWidth, float viewportHeight, boolean preview) {
        this.blurImage = blurImage;
        this.viewportWidth = viewportWidth;
        this.viewportHeight = viewportHeight;
        this.preview = preview;
    }

    /**
     * @return true when a valid blurred background texture is available.
     */
    public boolean hasBlur() {
        return this.blurImage != 0 && this.viewportWidth > 0.0F && this.viewportHeight > 0.0F;
    }

    /**
     * @return the NanoVG image handle of the blurred background, or {@code 0}.
     */
    public int getBlurImage() {
        return this.blurImage;
    }

    /**
     * @return the viewport width in NanoVG coordinates.
     */
    public float getViewportWidth() {
        return this.viewportWidth;
    }

    /**
     * @return the viewport height in NanoVG coordinates.
     */
    public float getViewportHeight() {
        return this.viewportHeight;
    }

    /**
     * @return true when drawing for the HUD editor preview.
     */
    public boolean isPreview() {
        return this.preview;
    }
}
