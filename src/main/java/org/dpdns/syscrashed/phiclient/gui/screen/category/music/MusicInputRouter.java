package org.dpdns.syscrashed.phiclient.gui.screen.category.music;

/**
 * The input of the music page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.music}).
 *
 * <p>The page has four levels of input, and only the topmost one is allowed to react: the
 * confirmation panel, then the playlist dialog, then the components of the page (the search field,
 * the tabs, the song rows and the buttons of the control bar), and last the page itself.</p>
 *
 * <p>The router owns that order. The two modal layers belong to the
 * {@link MusicOverlayController}; everything below them is forwarded to the {@link Page} of the
 * page, so the page does not have to repeat the same four checks in every input method.</p>
 */
public final class MusicInputRouter {

    /**
     * The part of the page that is not a modal layer.
     */
    public interface Page {

        /**
         * @param mouseX      the mouse x.
         * @param mouseY      the mouse y.
         * @param mouseButton the mouse button.
         */
        void pageMouseClicked(int mouseX, int mouseY, int mouseButton);

        /**
         * @param mouseX      the mouse x.
         * @param mouseY      the mouse y.
         * @param mouseButton the mouse button.
         */
        void pageMouseReleased(int mouseX, int mouseY, int mouseButton);

        /**
         * @param typedChar the typed character.
         * @param keyCode   the key code.
         */
        void pageKeyTyped(char typedChar, int keyCode);

        /**
         * @param notches the wheel notches.
         * @param mouseX  the mouse x.
         * @param mouseY  the mouse y.
         * @return true when the wheel was consumed.
         */
        boolean pageOnWheel(float notches, int mouseX, int mouseY);
    }

    /** The two modal layers of the page. */
    private final MusicOverlayController overlayController;

    /** The part of the page below the modal layers. */
    private final Page page;

    /**
     * @param overlayController the two modal layers of the page.
     * @param page              the part of the page below the modal layers.
     */
    public MusicInputRouter(MusicOverlayController overlayController, Page page) {
        this.overlayController = overlayController;
        this.page = page;
    }

    /**
     * @param mouseX      the mouse x.
     * @param mouseY      the mouse y.
     * @param mouseButton the mouse button.
     */
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (this.overlayController.isConfirmVisible()) {
            this.overlayController.confirmOverlay().mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }
        if (this.overlayController.isOverlayVisible()) {
            this.overlayController.overlay().mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }
        if (this.overlayController.hasModalOverlay()) {
            return;
        }
        this.page.pageMouseClicked(mouseX, mouseY, mouseButton);
    }

    /**
     * @param mouseX      the mouse x.
     * @param mouseY      the mouse y.
     * @param mouseButton the mouse button.
     */
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        if (this.overlayController.hasModalOverlay()) {
            return;
        }
        this.page.pageMouseReleased(mouseX, mouseY, mouseButton);
    }

    /**
     * @param typedChar the typed character.
     * @param keyCode   the key code.
     */
    public void keyTyped(char typedChar, int keyCode) {
        if (this.overlayController.isConfirmVisible()) {
            this.overlayController.confirmOverlay().keyTyped(typedChar, keyCode);
            return;
        }
        if (this.overlayController.isOverlayVisible()) {
            this.overlayController.overlay().keyTyped(typedChar, keyCode);
            return;
        }
        if (this.overlayController.hasModalOverlay()) {
            return;
        }
        this.page.pageKeyTyped(typedChar, keyCode);
    }

    /**
     * @param notches the wheel notches.
     * @param mouseX  the mouse x.
     * @param mouseY  the mouse y.
     * @return true when the wheel was consumed.
     */
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        if (this.overlayController.isConfirmVisible()) {
            return true;
        }
        if (this.overlayController.isOverlayVisible()) {
            return this.overlayController.overlay().onWheel(notches, mouseX, mouseY);
        }
        if (this.overlayController.hasModalOverlay()) {
            return true;
        }
        return this.page.pageOnWheel(notches, mouseX, mouseY);
    }
}
