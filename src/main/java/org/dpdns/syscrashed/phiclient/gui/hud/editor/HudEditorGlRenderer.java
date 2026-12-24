package org.dpdns.syscrashed.phiclient.gui.hud.editor;

import org.dpdns.syscrashed.phiclient.gui.hud.PhiHudGlPass;

/**
 * GUI-GL preview channel of the HUD editor (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud.editor}).
 *
 * <p>The preview runs after the background blur and before the single NanoVG editor frame, mirroring
 * the real overlay's GUI-GL-before-NanoVG order. Selection outlines and labels stay in the NanoVG
 * layer above both channels.</p>
 */
public final class HudEditorGlRenderer implements Runnable {

    private final PhiHudGlPass pass = new PhiHudGlPass();

    private HudEditorController frameController;

    /**
     * Draws the visible GUI-GL HUD previews for one editor frame.
     *
     * @param controller     the editor controller with a synchronized preview scene.
     * @param viewportWidth  the scaled viewport width.
     * @param viewportHeight the scaled viewport height.
     */
    public void draw(HudEditorController controller, float viewportWidth, float viewportHeight) {
        if (controller == null || !controller.hasVisibleGlItems()) {
            return;
        }
        this.frameController = controller;
        try {
            this.pass.draw(viewportWidth, viewportHeight, this);
        } finally {
            this.frameController = null;
        }
    }

    @Override
    public void run() {
        if (this.frameController != null) {
            this.frameController.drawVisibleGlItems();
        }
    }
}
