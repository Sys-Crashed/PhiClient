package org.dpdns.syscrashed.phiclient.gui.hud;

/**
 * Per-frame rendering context shared by HUD element renderers (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>The context carries presentation flags shared by every HUD renderer: whether surface corners
 * are rounded and whether this is the real overlay or the future editor preview. This keeps global
 * Settings page choices out of individual modules while still letting renderers share one drawing
 * pipeline.</p>
 */
public final class PhiHudRenderContext {

    private final boolean roundedCorners;
    private final boolean preview;

    /**
     * @param roundedCorners whether HUD surfaces use rounded corners.
     * @param preview        whether this context is for the HUD editor preview.
     */
    public PhiHudRenderContext(boolean roundedCorners, boolean preview) {
        this.roundedCorners = roundedCorners;
        this.preview = preview;
    }

    /**
     * @return true when HUD surfaces use rounded corners.
     */
    public boolean areCornersRounded() {
        return this.roundedCorners;
    }

    /**
     * @return true when drawing for the HUD editor preview.
     */
    public boolean isPreview() {
        return this.preview;
    }
}
