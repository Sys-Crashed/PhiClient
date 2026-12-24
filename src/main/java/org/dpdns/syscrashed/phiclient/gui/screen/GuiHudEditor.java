package org.dpdns.syscrashed.phiclient.gui.screen;

import java.io.IOException;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.PhiGuiManager;
import org.dpdns.syscrashed.phiclient.gui.hud.editor.HudEditorController;
import org.dpdns.syscrashed.phiclient.gui.hud.editor.HudEditorGlRenderer;
import org.dpdns.syscrashed.phiclient.gui.hud.editor.HudEditorRenderer;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiToast;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.KeyBinding;

/**
 * Fullscreen HUD editing screen (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen}).
 *
 * <p>PhiHub is gone and the game frame behind the editor is blurred once. The frame order is
 * background blur, one isolated GUI-GL preview pass for item-based HUD elements, then one NanoVG
 * frame for the remaining HUD elements and the editor selection layer. The same shared renderers
 * used by the in-game overlay are reused here. Escape cancels an active drag first and otherwise
 * returns to PhiHub. Arrow keys and WASD nudge the selected HUD by one viewport pixel per key
 * event.</p>
 */
public final class GuiHudEditor extends GuiScreen {

    private static final float WHEEL_DELTA_PER_NOTCH = 120.0F;
    private static final float BLUR_RADIUS = 20.0F;
    private static final float NUDGE_STEP = 1.0F;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final HudEditorController controller;
    private final HudEditorGlRenderer glRenderer = new HudEditorGlRenderer();
    private final HudEditorRenderer renderer = new HudEditorRenderer();

    /**
     * Creates the fullscreen HUD editor.
     */
    public GuiHudEditor() {
        PhiClient client = PhiClient.getInstance();
        this.controller = new HudEditorController(client.getModuleManager(),
                client.getGuiManager().getHudRendererRegistry(),
                client.getGuiManager().getToast());
        this.controller.setOpenModulesListener(new Runnable() {
            @Override
            public void run() {
                GuiHudEditor.this.controller.onPageHidden();
                GuiHudEditor.this.mc.displayGuiScreen(new GuiPhiHub("Modules"));
            }
        });
    }

    @Override
    public void initGui() {
        super.initGui();
        updateViewport();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        updateViewport();

        PhiGuiManager gui = PhiClient.getInstance().getGuiManager();
        gui.getBlurRenderer().render(partialTicks, BLUR_RADIUS);

        this.controller.beforeGlFrame(mouseX, mouseY);
        this.glRenderer.draw(this.controller, this.width, this.height);

        NanoVGManager nvg = gui.getNanoVGManager();
        if (!nvg.ensureReady()) {
            return;
        }

        final int pointerX = mouseX;
        final int pointerY = mouseY;
        final float framePartialTicks = partialTicks;
        final PhiToast toast = gui.getToast();
        toast.update();
        nvg.setupAndDraw(new Runnable() {
            @Override
            public void run() {
                GuiHudEditor.this.controller.beforeFrame(nvg, pointerX, pointerY);
                GuiHudEditor.this.renderer.draw(nvg, GuiHudEditor.this.controller,
                        pointerX, pointerY, framePartialTicks);
                toast.draw(nvg, GuiHudEditor.this.width, GuiHudEditor.this.height,
                        PhiMetrics.uiScale(GuiHudEditor.this.width));
            }
        }, true);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        this.controller.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        this.controller.mouseReleased(mouseX, mouseY, mouseButton);
    }

    @Override
    public void handleInput() throws IOException {
        if (Mouse.isCreated()) {
            while (Mouse.next()) {
                int button = Mouse.getEventButton();
                int x = Mouse.getEventX() * this.width / this.mc.displayWidth;
                int y = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;

                if (button == -1) {
                    int wheel = Mouse.getEventDWheel();
                    if (wheel != 0) {
                        this.controller.onWheel(-wheel / WHEEL_DELTA_PER_NOTCH, x, y);
                    }
                    continue;
                }

                if (Mouse.getEventButtonState()) {
                    this.controller.mouseClicked(x, y, button);
                } else {
                    this.controller.mouseReleased(x, y, button);
                }
            }
        }

        if (Keyboard.isCreated()) {
            while (Keyboard.next()) {
                int key = Keyboard.getEventKey();
                boolean pressed = Keyboard.getEventKeyState();
                if (!pressed) {
                    continue;
                }
                if (key == Keyboard.KEY_ESCAPE) {
                    if (this.controller.cancelActiveGesture()) {
                        return;
                    }
                    returnToHub();
                    return;
                }
                this.nudgeSelectedFor(key);
            }
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void onGuiClosed() {
        this.controller.onPageHidden();
        KeyBinding.unPressAllKeys();
    }

    private void returnToHub() {
        this.controller.onPageHidden();
        this.mc.displayGuiScreen(PhiClient.getInstance().getGuiManager().createHub());
    }

    private void nudgeSelectedFor(int key) {
        switch (key) {
            case Keyboard.KEY_UP:
            case Keyboard.KEY_W:
                this.controller.nudgeSelected(0.0F, -NUDGE_STEP);
                break;
            case Keyboard.KEY_DOWN:
            case Keyboard.KEY_S:
                this.controller.nudgeSelected(0.0F, NUDGE_STEP);
                break;
            case Keyboard.KEY_LEFT:
            case Keyboard.KEY_A:
                this.controller.nudgeSelected(-NUDGE_STEP, 0.0F);
                break;
            case Keyboard.KEY_RIGHT:
            case Keyboard.KEY_D:
                this.controller.nudgeSelected(NUDGE_STEP, 0.0F);
                break;
            default:
                break;
        }
    }

    private void updateViewport() {
        ScaledResolution resolution = new ScaledResolution(this.mc);
        this.controller.updateLayout(resolution.getScaledWidth(), resolution.getScaledHeight());
    }
}
