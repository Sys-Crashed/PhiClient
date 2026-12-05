package org.dpdns.syscrashed.phiclient.gui.screen.title.scene;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.GuiPhiTitleScreen;
import org.dpdns.syscrashed.phiclient.gui.screen.title.PhiTitleScene;

/**
 * Stage 1 main scene of the title screen. The visual layout is owned by MiniMax M3.1 and is
 * specified below (all values are scaled-resolution coordinates, fixed pixels, matching the
 * SoarClient main scene but with PhiClient's rounded parallelogram instead of Soar's 4.5px
 * corner radius):
 *
 * <ul>
 *   <li>Logo: {@code /assets/phiclient/images/phi_logo.png}, side = {@code clamp(min(W,H)*0.18, 72, 120)},
 *       centred on {@code x = W/2}, top edge at {@code y = H/2 - 132}.</li>
 *   <li>Wordmark: {@code "PhiClient"}, {@code Fonts.REGULAR}, 20px, white, centred on {@code W/2},
 *       baseline at {@code logoBottom + 14}.</li>
 *   <li>Three buttons: {@code x = W/2 - 90}, {@code w = 180}, {@code h = 20}, {@code step = 26},
 *       first at {@code y = H/2 + 6}; label 9.5px white, centred. Top to bottom:
 *       Singleplayer ({@code new GuiSelectWorld(parent)}), Multiplayer
 *       ({@code new GuiMultiplayer(parent)}), Options ({@code new GuiOptions(parent, mc.gameSettings)}).</li>
 *   <li>Button visual: rounded parallelogram via {@code nvg.drawSkewRect(x, y, w, h, radius, color)}
 *       with {@code radius = PhiMetrics.CORNER_RADIUS * uiScale}, fill {@code rgba(230, 230, 230, 0.35)}
 *       (ARGB {@code 0x59E6E6E6}), no outline. Hit test {@code PhiSkew.contains}, hover feedback
 *       {@code PhiSheen.drawSkew} (K3.1 pro wiring).</li>
 * </ul>
 *
 * <p>The scene draws nothing until the layout is implemented; the screen still shows the
 * backdrop so the handoff is visually verifiable.</p>
 */
public final class MainTitleScene extends PhiTitleScene {

    public MainTitleScene(GuiPhiTitleScreen parent) {
        super(parent);
    }

    @Override
    public void initScene() {
        // TODO(MiniMax M3.1): build the three PhiTitleButton instances (spec above).
    }

    @Override
    public void onSceneClosed() {
        // TODO(MiniMax M3.1): reset hover states.
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks, NanoVGManager nvg, float uiScale) {
        // TODO(MiniMax M3.1): draw logo + wordmark + the three buttons (spec above).
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        // TODO(MiniMax M3.1): hit test and open the corresponding vanilla screen (spec above).
    }
}
