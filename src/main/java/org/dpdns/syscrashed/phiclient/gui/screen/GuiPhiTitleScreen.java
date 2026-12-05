package org.dpdns.syscrashed.phiclient.gui.screen;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.title.PhiTitleBackground;
import org.dpdns.syscrashed.phiclient.gui.screen.title.PhiTitleScene;
import org.dpdns.syscrashed.phiclient.gui.screen.title.scene.MainTitleScene;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;

/**
 * The PhiClient title screen: replaces the vanilla {@code GuiMainMenu} everywhere it would be
 * shown (see {@code MixinMinecraft#phi$replaceMainMenu}).
 *
 * <p>The screen owns the backdrop and a flat registry of scenes with a single current scene;
 * later stages add the background picker and the account changer as additional
 * {@link PhiTitleScene}s. Rendering order per frame: backdrop with parallax and scrim, then the
 * current scene, then the global overlays owned by MiniMax M3.1 (top-right close button, bottom-
 * left version text and the account placeholder, with the hover feedback wired by K3.1 pro).
 * Input is forwarded to the current scene; the global overlay hit tests are owned by MiniMax
 * M3.1.</p>
 */
public class GuiPhiTitleScreen extends GuiScreen {

    private final Minecraft mc = Minecraft.getMinecraft();

    private final PhiTitleBackground background = new PhiTitleBackground();

    private final List<PhiTitleScene> scenes = new ArrayList<PhiTitleScene>();

    private PhiTitleScene currentScene;

    public GuiPhiTitleScreen() {
        this.scenes.add(new MainTitleScene(this));
        this.currentScene = this.scenes.get(0);
    }

    /**
     * Makes the given registered scene current: the outgoing scene is closed and the incoming
     * one is initialised.
     */
    public void setCurrentScene(PhiTitleScene scene) {
        if (scene == null || !this.scenes.contains(scene)) {
            return;
        }

        if (this.currentScene != null) {
            this.currentScene.onSceneClosed();
        }

        this.currentScene = scene;
        this.currentScene.initScene();
    }

    /**
     * Returns the registered scene of the given class, or {@code null}.
     */
    @SuppressWarnings("unchecked")
    public <T extends PhiTitleScene> T getSceneByClass(Class<T> sceneClass) {
        for (PhiTitleScene scene : this.scenes) {
            if (sceneClass.isInstance(scene)) {
                return (T) scene;
            }
        }

        return null;
    }

    @Override
    public void initGui() {
        if (this.currentScene != null) {
            this.currentScene.initScene();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        NanoVGManager nvg = PhiClient.getInstance().getGuiManager().getNanoVGManager();

        if (!nvg.ensureReady()) {
            return;
        }

        final ScaledResolution resolution = new ScaledResolution(this.mc);
        final float uiScale = PhiMetrics.uiScale(resolution.getScaledWidth());

        nvg.setupAndDraw(new Runnable() {
            @Override
            public void run() {
                GuiPhiTitleScreen.this.background.draw(nvg, resolution);

                if (GuiPhiTitleScreen.this.currentScene != null) {
                    GuiPhiTitleScreen.this.currentScene.drawScreen(
                            mouseX, mouseY, partialTicks, nvg, uiScale);
                }

                // TODO(MiniMax M3.1): draw the global overlays here, after the scene:
                //   - top-right close button 22x22 at (W-28, 6), glyph "X" 12px white centred,
                //     rounded parallelogram, click -> mc.shutdown();
                //   - bottom-left version text at (4, H-12), 9px white, Fonts.REGULAR:
                //     "PhiClient v" + PhiClient.VERSION + " for Minecraft " + PhiClient.MC_VERSION;
                //   - account placeholder 20x20 at (6, 6) with the Steve head 14x14 at (9, 9);
                //   - hover feedback via PhiSheen.drawSkew (K3.1 pro wiring).
            }
        }, true);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        // TODO(MiniMax M3.1): hit test the global overlays (close button, account placeholder)
        // before forwarding to the scene.

        if (this.currentScene != null) {
            this.currentScene.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        super.keyTyped(typedChar, keyCode);

        if (this.currentScene != null) {
            this.currentScene.keyTyped(typedChar, keyCode);
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
