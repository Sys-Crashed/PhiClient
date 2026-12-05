package org.dpdns.syscrashed.phiclient.gui.screen.title;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.GuiPhiTitleScreen;

import net.minecraft.client.Minecraft;

/**
 * One stateful screen of the title screen (stage 1: the main scene; later stages add the
 * background picker and the account changer). The owner screen keeps a flat registry of scenes
 * and a single {@code currentScene}, so scenes replace each other instead of stacking.
 */
public abstract class PhiTitleScene {

    /** The owning title screen. */
    protected final GuiPhiTitleScreen parent;

    /** The Minecraft instance. */
    protected final Minecraft mc = Minecraft.getMinecraft();

    protected PhiTitleScene(GuiPhiTitleScreen parent) {
        this.parent = parent;
    }

    /**
     * Called every time this scene becomes the current one (including the very first time).
     */
    public abstract void initScene();

    /**
     * Called when this scene stops being the current one; the scene must reset any transient
     * state here so re-entering starts clean.
     */
    public abstract void onSceneClosed();

    /**
     * Draws the scene content. The backdrop, scrim and global overlays (close button, version
     * text, account placeholder) are drawn by the owner screen before/after this call.
     *
     * @param uiScale the global UI scale for the current resolution
     *                ({@code PhiMetrics.uiScale(scaledWidth)}).
     */
    public abstract void drawScreen(int mouseX, int mouseY, float partialTicks, NanoVGManager nvg, float uiScale);

    /**
     * Called from {@code GuiPhiTitleScreen#mouseClicked(int, int, int)}; overridden by scenes
     * with clickable content.
     *
     * @param mouseX      the pointer x.
     * @param mouseY      the pointer y.
     * @param mouseButton the pressed mouse button.
     * @return true when the scene consumed the click.
     */
    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        return false;
    }

    /**
     * Called from {@code GuiPhiTitleScreen#keyTyped(char, int)}; overridden by scenes that
     * consume keyboard input.
     *
     * @param typedChar the typed character.
     * @param keyCode   the pressed key code.
     * @return true when the scene consumed the key.
     */
    public boolean keyTyped(char typedChar, int keyCode) {
        return false;
    }

    /**
     * Called from {@code GuiPhiTitleScreen#handleMouseInput()}; overridden by scenes that scroll.
     *
     * @param notches the wheel movement (positive scrolls towards the end of a list).
     * @param mouseX  the pointer x.
     * @param mouseY  the pointer y.
     */
    public void onWheel(float notches, int mouseX, int mouseY) {
    }
}
