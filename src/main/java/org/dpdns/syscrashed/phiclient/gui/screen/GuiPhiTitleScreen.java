package org.dpdns.syscrashed.phiclient.gui.screen;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.component.overlay.PlaylistRowRenderer;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.screen.title.PhiTitleBackground;
import org.dpdns.syscrashed.phiclient.gui.screen.title.PhiTitleScene;
import org.dpdns.syscrashed.phiclient.gui.screen.title.scene.MainTitleScene;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.HoverTint;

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
 * current scene, then the global overlays - the close button in the top right, the account
 * placeholder in the top left and the version line in the bottom left. The pointer tests of the
 * overlays run before the ones of the current scene.</p>
 */
public class GuiPhiTitleScreen extends GuiScreen {

    /** Duration of the entrance fade (milliseconds). */
    private static final float FADE_MS = 400.0F;

    /** Edge length of the close button; it matches the account placeholder for symmetry. */
    private static final float CLOSE_SIZE = 20.0F;

    /** Distance of the close button to the right edge; it matches the account margin. */
    private static final float CLOSE_MARGIN = 6.0F;

    /** Distance of the close button to the top edge. */
    private static final float CLOSE_TOP = 6.0F;

    /** Half extent of the cross glyph, as a fraction of the edge of the close button. */
    private static final float CLOSE_CROSS_RATIO = 0.20F;

    /**
     * Corner radius of an overlay as a fraction of its edge length. The radius adapts to the
     * element size instead of the window scale, so the squares read the same on every window size.
     */
    private static final float OVERLAY_RADIUS_RATIO = 0.35F;

    /** Edge length of the account placeholder. */
    private static final float ACCOUNT_SIZE = 20.0F;

    /** Distance of the account placeholder to the left and top edge. */
    private static final float ACCOUNT_MARGIN = 6.0F;

    /** Edge length of the logo inside the account placeholder. */
    private static final float ACCOUNT_LOGO_SIZE = 14.0F;

    /** The logo of the client, used by the placeholder and by the main scene. */
    private static final String LOGO_RESOURCE = "/assets/phiclient/images/phi_logo.png";

    /** Fill of the close button and of the account placeholder: rgba(230, 230, 230, 0.35). */
    private static final int OVERLAY_FILL = 0x59E6E6E6;

    /** Color of the hover feedback of the overlays. */
    private static final int OVERLAY_FEEDBACK = 0x59FFFFFF;

    /** Size of the version line. */
    private static final float VERSION_FONT_SIZE = 9.0F;

    /** Color of the version line. */
    private static final int VERSION = 0xFFFFFFFF;

    /** Color of the shadow below the version line. */
    private static final int VERSION_SHADOW = 0x73000000;

    private final Minecraft mc = Minecraft.getMinecraft();

    private final PhiTitleBackground background = new PhiTitleBackground();

    private final List<PhiTitleScene> scenes = new ArrayList<PhiTitleScene>();

    private PhiTitleScene currentScene;

    private ScaledResolution resolution;

    private float closeHover;
    private float accountHover;
    private long lastFrame;
    private long openedAt;

    public GuiPhiTitleScreen() {
        this.scenes.add(new MainTitleScene(this));
        this.currentScene = this.scenes.get(0);
        this.openedAt = System.currentTimeMillis();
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

    /**
     * @return the width of the screen in scaled coordinates.
     */
    public float getScaledWidth() {
        return getResolution().getScaledWidth();
    }

    /**
     * @return the height of the screen in scaled coordinates.
     */
    public float getScaledHeight() {
        return getResolution().getScaledHeight();
    }

    /**
     * @return the resolution of the current frame; it is refreshed while drawing.
     */
    private ScaledResolution getResolution() {
        if (this.resolution == null) {
            this.resolution = new ScaledResolution(this.mc);
        }

        return this.resolution;
    }

    @Override
    public void initGui() {
        this.openedAt = System.currentTimeMillis();

        if (this.currentScene != null) {
            this.currentScene.initScene();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        NanoVGManager nvg = PhiClient.getInstance().getGuiManager().getNanoVGManager();

        if (nvg == null || !nvg.ensureReady()) {
            return;
        }

        final ScaledResolution resolution = new ScaledResolution(this.mc);
        this.resolution = resolution;
        final float uiScale = PhiMetrics.uiScale(resolution.getScaledWidth());

        long now = System.currentTimeMillis();
        long delta = this.lastFrame == 0L ? 0L : now - this.lastFrame;
        this.lastFrame = now;

        final float fade = fadeIn(now);

        nvg.setupAndDraw(new Runnable() {
            @Override
            public void run() {
                nvg.setGlobalAlpha(fade);

                GuiPhiTitleScreen.this.background.draw(nvg, resolution);

                if (GuiPhiTitleScreen.this.currentScene != null) {
                    GuiPhiTitleScreen.this.currentScene.drawScreen(
                            mouseX, mouseY, partialTicks, nvg, uiScale);
                }

                GuiPhiTitleScreen.this.drawOverlays(nvg, mouseX, mouseY, resolution, uiScale, delta);

                nvg.resetGlobalAlpha();
            }
        }, true);
    }

    /**
     * Draws the global overlays of the title screen: the close button in the top right, the account
     * placeholder in the top left, the version line in the bottom left and the copyright line in
     * the bottom right.
     */
    private void drawOverlays(NanoVGManager nvg, int mouseX, int mouseY, ScaledResolution resolution,
                              float uiScale, long delta) {
        float width = resolution.getScaledWidth();
        float height = resolution.getScaledHeight();

        // The corner radius adapts to the edge length of the overlays, not to the window scale,
        // so the two squares read the same on every window size.
        float overlayRadius = CLOSE_SIZE * OVERLAY_RADIUS_RATIO;

        // Close button: a square replacement of the quit button of the vanilla menu.
        float closeX = width - CLOSE_MARGIN - CLOSE_SIZE;
        float closeY = CLOSE_TOP;

        boolean closeHovered = mouseX >= closeX && mouseX <= closeX + CLOSE_SIZE
                && mouseY >= closeY && mouseY <= closeY + CLOSE_SIZE;

        this.closeHover = HoverTint.approach(this.closeHover, closeHovered, delta);

        nvg.drawRoundedRect(closeX, closeY, CLOSE_SIZE, CLOSE_SIZE, overlayRadius, OVERLAY_FILL);
        nvg.drawRoundedRect(closeX, closeY, CLOSE_SIZE, CLOSE_SIZE, overlayRadius,
                PhiTheme.withAlpha(OVERLAY_FEEDBACK, this.closeHover));

        PlaylistRowRenderer.drawCross(nvg, closeX + CLOSE_SIZE * 0.5F, closeY + CLOSE_SIZE * 0.5F,
                CLOSE_SIZE * (CLOSE_CROSS_RATIO + 0.05F * this.closeHover),
                PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), this.closeHover));

        // Account placeholder: the entry point of the account changer of a later stage.
        float accountX = ACCOUNT_MARGIN;
        float accountY = ACCOUNT_MARGIN;

        boolean accountHovered = mouseX >= accountX && mouseX <= accountX + ACCOUNT_SIZE
                && mouseY >= accountY && mouseY <= accountY + ACCOUNT_SIZE;

        this.accountHover = HoverTint.approach(this.accountHover, accountHovered, delta);

        nvg.drawRoundedRect(accountX, accountY, ACCOUNT_SIZE, ACCOUNT_SIZE, overlayRadius, OVERLAY_FILL);
        nvg.drawRoundedRect(accountX, accountY, ACCOUNT_SIZE, ACCOUNT_SIZE, overlayRadius,
                PhiTheme.withAlpha(OVERLAY_FEEDBACK, this.accountHover));

        int logo = nvg.getRasterImage(LOGO_RESOURCE);

        if (logo != 0) {
            float logoX = accountX + (ACCOUNT_SIZE - ACCOUNT_LOGO_SIZE) * 0.5F;
            float logoY = accountY + (ACCOUNT_SIZE - ACCOUNT_LOGO_SIZE) * 0.5F;

            nvg.drawImage(logo, logoX, logoY, ACCOUNT_LOGO_SIZE, ACCOUNT_LOGO_SIZE, 1.0F);
        }

        // Version line: the replacement of the "Minecraft 1.8.9" of the vanilla menu.
        float versionY = height - 12.0F;
        String version = "PhiClient v" + PhiClient.VERSION + " for Minecraft " + PhiClient.MC_VERSION;

        nvg.drawText(version, 5.0F, versionY + 1.0F, VERSION_SHADOW, VERSION_FONT_SIZE, Fonts.REGULAR);
        nvg.drawText(version, 4.0F, versionY, VERSION, VERSION_FONT_SIZE, Fonts.REGULAR);

        // Copyright line: mirrors the version line in the bottom right corner.
        String copyright = "Copyright Mojang AB. Do not distribute!";
        float copyrightX = width - 4.0F - nvg.textWidth(copyright, VERSION_FONT_SIZE, Fonts.REGULAR);

        // The two lines share one baseline height, so the copyright line is skipped as soon as
        // the window gets narrow enough for them to meet.
        if (copyrightX > 5.0F + nvg.textWidth(version, VERSION_FONT_SIZE, Fonts.REGULAR)) {
            nvg.drawText(copyright, copyrightX + 1.0F, versionY + 1.0F,
                    VERSION_SHADOW, VERSION_FONT_SIZE, Fonts.REGULAR);
            nvg.drawText(copyright, copyrightX, versionY, VERSION, VERSION_FONT_SIZE, Fonts.REGULAR);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0) {
            float width = getScaledWidth();

            float closeX = width - CLOSE_MARGIN - CLOSE_SIZE;

            if (mouseX >= closeX && mouseX <= closeX + CLOSE_SIZE
                    && mouseY >= CLOSE_TOP && mouseY <= CLOSE_TOP + CLOSE_SIZE) {
                this.mc.shutdown();
                return;
            }
        }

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

    /**
     * @return the progress of the entrance fade (0 = invisible, 1 = fully visible).
     */
    private float fadeIn(long now) {
        float progress = Math.max(0.0F, Math.min(1.0F, (now - this.openedAt) / FADE_MS));

        // Ease out cubic: the screen arrives quickly and settles gently.
        return 1.0F - (float) Math.pow(1.0D - progress, 3.0D);
    }
}
