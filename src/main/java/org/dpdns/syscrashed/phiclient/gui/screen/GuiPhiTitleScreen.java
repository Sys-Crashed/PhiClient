package org.dpdns.syscrashed.phiclient.gui.screen;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.component.PhiAccountHeadRenderer;
import org.dpdns.syscrashed.phiclient.gui.component.PhiGitHubPanel;
import org.dpdns.syscrashed.phiclient.gui.component.overlay.PlaylistRowRenderer;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.screen.title.PhiBackgroundPanel;
import org.dpdns.syscrashed.phiclient.gui.screen.title.PhiTitleBackground;
import org.dpdns.syscrashed.phiclient.gui.screen.title.PhiTitleScene;
import org.dpdns.syscrashed.phiclient.gui.screen.title.scene.AccountScene;
import org.dpdns.syscrashed.phiclient.gui.screen.title.scene.MainTitleScene;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.HoverTint;
import org.dpdns.syscrashed.phiclient.gui.util.ImeInput;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccount;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccountManager;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccountType;
import org.dpdns.syscrashed.phiclient.management.title.PhiTitleBackgroundLibrary;
import org.dpdns.syscrashed.phiclient.platform.win32.Win32ImeBridge;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;

/**
 * The PhiClient title screen: replaces the vanilla {@code GuiMainMenu} everywhere it would be
 * shown (see {@code MixinMinecraft#phi$replaceMainMenu}).
 *
 * <p>The screen owns the backdrop and a flat registry of scenes with a single current scene: the
 * main scene and the account panel of stage 3 are the two entries of that registry, they replace
 * each other instead of stacking. Rendering order per frame: backdrop with parallax and scrim, then
 * the current scene, then the global overlays - the close button in the top right, the account
 * entry in the top left and the version line in the bottom left. The pointer tests of the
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

    /** Edge length of the icon inside the account placeholder. */
    private static final float ACCOUNT_ICON_SIZE = 14.0F;

    /** Fill of the close button and of the account placeholder: rgba(230, 230, 230, 0.35). */
    private static final int OVERLAY_FILL = 0x59E6E6E6;

    /** Fill of the background overlay while the picker is open: rgba(230, 230, 230, 0.55). */
    private static final int OVERLAY_FILL_ACTIVE = 0x8CE6E6E6;

    /** Distance between the two overlays in the top right corner. */
    private static final float OVERLAY_GAP = 6.0F;

    /** Edge length of the icon inside the background overlay. */
    private static final float BACKGROUND_ICON_SIZE = 12.0F;

    /** A single mouse wheel notch is reported with this delta by LWJGL. */
    private static final float WHEEL_DELTA_PER_NOTCH = 120.0F;

    /** Color of the hover feedback of the overlays. */
    private static final int OVERLAY_FEEDBACK = 0x59FFFFFF;

    /** Size of the version line. */
    private static final float VERSION_FONT_SIZE = 9.0F;

    /** Gap between the copyright line and the left edge of the background picker while it is open. */
    private static final float COPYRIGHT_PANEL_GAP = 4.0F;

    /** Minimum gap between the version line and the copyright line. */
    private static final float COPYRIGHT_VERSION_GAP = 8.0F;

    /** Color of the version line. */
    private static final int VERSION = 0xFFFFFFFF;

    /** Color of the shadow below the version line. */
    private static final int VERSION_SHADOW = 0x73000000;

    private final Minecraft mc = Minecraft.getMinecraft();

    private final PhiTitleBackground background = new PhiTitleBackground();

    private final PhiTitleBackgroundLibrary library = new PhiTitleBackgroundLibrary();

    private final PhiBackgroundPanel panel;

    private final List<PhiTitleScene> scenes = new ArrayList<PhiTitleScene>();

    private PhiTitleScene currentScene;

    private ScaledResolution resolution;

    private float closeHover;
    private float accountHover;
    private float backgroundHover;
    private float githubHover;
    private long lastFrame;
    private long openedAt;

    /** True once the screen has been laid out; initGui also runs on a resize/fullscreen toggle. */
    private boolean initialized;

    /** Set by a repeated initGui so the resize/fullscreen frame does not touch Win32 IME state. */
    private boolean imeSkipPending;

    /** Last display geometry observed by the IME poll, or -1 before the first input frame. */
    private int imeDisplayWidth = -1;
    private int imeDisplayHeight = -1;
    private boolean imeFullscreen;

    /**
     * True while the account setup is forced (no confirmed account yet): the account panel is the
     * only scene that leads anywhere and it cannot be closed.
     */
    private boolean accountSetupMode;

    public GuiPhiTitleScreen() {
        this.scenes.add(new MainTitleScene(this));
        this.scenes.add(new AccountScene(this));
        this.currentScene = this.scenes.get(0);
        this.openedAt = System.currentTimeMillis();

        // The persisted background is applied before the first frame is drawn.
        this.library.load();
        this.panel = new PhiBackgroundPanel(this, this.library, this.background);
        this.applyBackground(this.library.current());
    }

    /**
     * Applies a background entry to the backdrop of the title screen.
     */
    private void applyBackground(PhiTitleBackgroundLibrary.Entry entry) {
        this.background.setSource(entry.isBuiltin() ? null : entry.file());
    }

    /**
     * Follows the images of the background folder that were deleted, added or replaced outside of
     * the client (in the file manager). The list, the thumbnail cache and the backdrop are brought
     * up to date in the same frame, so the picker never shows an image that is already gone and the
     * backdrop never keeps a deleted one.
     */
    private void followBackgroundFolder() {
        List<File> changedFiles = this.library.poll();

        if (changedFiles.isEmpty()) {
            return;
        }

        this.panel.onLibraryChanged(changedFiles);

        // The poll may have fallen back to the built-in artwork; re-applying the current entry also
        // re-decodes a file that was replaced under the same name.
        this.applyBackground(this.library.current());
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

        // The background picker belongs to the main scene, so it never follows another one.
        this.panel.close();

        this.currentScene = scene;
        this.currentScene.initScene();
    }

    /**
     * Opens the account panel, or closes it and returns to the main scene when it is already open.
     * While the account setup is forced the panel can only be opened, never closed: the main scene
     * holds the singleplayer and multiplayer buttons.
     */
    private void toggleAccountScene() {
        AccountScene account = this.getSceneByClass(AccountScene.class);
        MainTitleScene main = this.getSceneByClass(MainTitleScene.class);

        if (account == null || main == null) {
            return;
        }

        if (this.currentScene != account) {
            this.setCurrentScene(account);
        } else if (!this.accountSetupMode) {
            this.setCurrentScene(main);
        }
    }

    /**
     * @return true while the player has not confirmed any account selection yet, so the account
     *         panel has to stay open until one is applied.
     */
    public boolean isAccountSetupRequired() {
        PhiAccountManager manager = PhiClient.getInstance().getService(PhiAccountManager.class);

        return manager != null && !manager.isApplied();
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
        super.initGui();

        // Fullscreen and window resizes call initGui again. Re-running the scene setup would replay
        // the entrance fade and drop the focus of the account field, so only the first layout does it.
        if (this.initialized) {
            // The display size is already updated by GuiScreen#setWorldAndResolution. Drop the
            // cached scaled resolution and skip Win32 IME polling for this transition frame.
            this.resolution = null;
            this.imeSkipPending = true;
            return;
        }

        this.initialized = true;
        this.openedAt = System.currentTimeMillis();

        // A first launch has no account at all: the account panel is the only scene that leads
        // anywhere, so it replaces the main scene before the first frame.
        if (this.isAccountSetupRequired()) {
            AccountScene account = this.getSceneByClass(AccountScene.class);

            if (account != null) {
                this.accountSetupMode = true;
                this.setCurrentScene(account);
                return;
            }
        }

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

        // The forced account setup ends as soon as the player created the first account. The scene
        // is switched here, before anything is drawn, so no scene is swapped in the middle of a
        // NanoVG frame.
        if (this.accountSetupMode && !this.isAccountSetupRequired()) {
            this.accountSetupMode = false;

            MainTitleScene main = this.getSceneByClass(MainTitleScene.class);

            if (main != null) {
                this.setCurrentScene(main);
            }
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

                GuiPhiTitleScreen.this.followBackgroundFolder();

                GuiPhiTitleScreen.this.background.draw(nvg, resolution);

                // The selected image may have been deleted from the folder: the backdrop falls back
                // to the built-in artwork and the persisted selection is reset to match it.
                if (GuiPhiTitleScreen.this.background.consumeSourceFallback()) {
                    GuiPhiTitleScreen.this.library.fallBackToBuiltin();
                }

                if (GuiPhiTitleScreen.this.currentScene != null) {
                    GuiPhiTitleScreen.this.currentScene.drawScreen(
                            mouseX, mouseY, partialTicks, nvg, uiScale);
                }

                // The background picker is chrome of the title screen: it is drawn over the scene
                // and under the global overlays.
                GuiPhiTitleScreen.this.panel.draw(nvg, mouseX, mouseY, (float) delta);

                GuiPhiTitleScreen.this.drawOverlays(nvg, mouseX, mouseY, resolution, uiScale, delta);

                nvg.resetGlobalAlpha();
            }
        }, true);
    }

    /**
     * Draws the global overlays of the title screen: the close, repository and background buttons
     * in the top right, the account placeholder in the top left, the version line in the bottom
     * left and the copyright line in the bottom right.
     */
    private void drawOverlays(NanoVGManager nvg, int mouseX, int mouseY, ScaledResolution resolution,
                              float uiScale, long delta) {
        float width = resolution.getScaledWidth();
        float height = resolution.getScaledHeight();

        // The corner radius adapts to the edge length of the overlays, not to the window scale,
        // so the two squares read the same on every window size.
        float overlayRadius = CLOSE_SIZE * OVERLAY_RADIUS_RATIO;

        // Close button: a square replacement of the quit button of the vanilla menu.
        float closeX = overlayX(width, 0);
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

        // Background overlay: the entry point of the background picker. It sits left of the close
        // button and is built exactly like the account placeholder in the top left corner.
        float backgroundX = overlayX(width, 1);
        float githubX = overlayX(width, 2);

        boolean backgroundHovered = mouseX >= backgroundX && mouseX <= backgroundX + CLOSE_SIZE
                && mouseY >= closeY && mouseY <= closeY + CLOSE_SIZE;

        this.backgroundHover = HoverTint.approach(this.backgroundHover, backgroundHovered, delta);

        nvg.drawRoundedRect(backgroundX, closeY, CLOSE_SIZE, CLOSE_SIZE, overlayRadius,
                this.panel.isOpen() ? OVERLAY_FILL_ACTIVE : OVERLAY_FILL);
        nvg.drawRoundedRect(backgroundX, closeY, CLOSE_SIZE, CLOSE_SIZE, overlayRadius,
                PhiTheme.withAlpha(OVERLAY_FEEDBACK, this.backgroundHover));

        PhiIcons.PICTURE.draw(nvg, backgroundX + CLOSE_SIZE * 0.5F,
                closeY + CLOSE_SIZE * 0.5F, BACKGROUND_ICON_SIZE,
                PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), this.backgroundHover));

        // Repository overlay: the entry point of the repository, built exactly like the other two
        // squares of the group.
        boolean githubHovered = mouseX >= githubX && mouseX <= githubX + CLOSE_SIZE
                && mouseY >= closeY && mouseY <= closeY + CLOSE_SIZE;

        this.githubHover = HoverTint.approach(this.githubHover, githubHovered, delta);

        nvg.drawRoundedRect(githubX, closeY, CLOSE_SIZE, CLOSE_SIZE, overlayRadius, OVERLAY_FILL);
        nvg.drawRoundedRect(githubX, closeY, CLOSE_SIZE, CLOSE_SIZE, overlayRadius,
                PhiTheme.withAlpha(OVERLAY_FEEDBACK, this.githubHover));

        PhiIcons.GITHUB.draw(nvg, githubX + CLOSE_SIZE * 0.5F,
                closeY + CLOSE_SIZE * 0.5F, BACKGROUND_ICON_SIZE,
                PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), this.githubHover));

        // Account placeholder: the entry point of the account panel of stage 3. It stays in the top
        // left corner and carries a brighter surface while the panel is open.
        float accountX = ACCOUNT_MARGIN;
        float accountY = ACCOUNT_MARGIN;

        boolean accountHovered = mouseX >= accountX && mouseX <= accountX + ACCOUNT_SIZE
                && mouseY >= accountY && mouseY <= accountY + ACCOUNT_SIZE;

        this.accountHover = HoverTint.approach(this.accountHover, accountHovered, delta);

        boolean accountOpen = this.currentScene instanceof AccountScene;

        nvg.drawRoundedRect(accountX, accountY, ACCOUNT_SIZE, ACCOUNT_SIZE, overlayRadius,
                accountOpen ? OVERLAY_FILL_ACTIVE : OVERLAY_FILL);
        nvg.drawRoundedRect(accountX, accountY, ACCOUNT_SIZE, ACCOUNT_SIZE, overlayRadius,
                PhiTheme.withAlpha(OVERLAY_FEEDBACK, this.accountHover));

        float accountIconX = accountX + ACCOUNT_SIZE * 0.5F;
        float accountIconY = accountY + ACCOUNT_SIZE * 0.5F;
        float accountIconLeft = accountX + (ACCOUNT_SIZE - PhiAccountHeadRenderer.SIZE) * 0.5F;
        float accountIconTop = accountY + (ACCOUNT_SIZE - PhiAccountHeadRenderer.SIZE) * 0.5F;
        int accountIconColor = PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(),
                this.accountHover);

        PhiAccountManager accountManager =
                PhiClient.getInstance().getService(PhiAccountManager.class);
        PhiAccount selected = accountManager != null && accountManager.isApplied()
                        ? accountManager.current() : null;
        if (selected == null || selected.type() == PhiAccountType.OFFLINE) {
            PhiIcons.OFFLINE.draw(nvg, accountIconX, accountIconY, ACCOUNT_ICON_SIZE,
                    accountIconColor);
        } else {
            PhiAccountHeadRenderer.draw(nvg, accountManager, selected,
                    accountIconLeft, accountIconTop, 4.0F, 1.0F);
        }

        // Version line: the replacement of the "Minecraft 1.8.9" of the vanilla menu.
        float versionY = height - 12.0F;
        String version = "PhiClient v" + PhiClient.VERSION + " for Minecraft " + PhiClient.MC_VERSION;

        nvg.drawText(version, 5.0F, versionY + 1.0F, VERSION_SHADOW, VERSION_FONT_SIZE, Fonts.REGULAR);
        nvg.drawText(version, 4.0F, versionY, VERSION, VERSION_FONT_SIZE, Fonts.REGULAR);

        // Copyright line: mirrors the version line in the bottom right corner. The background picker
        // owns the right edge while it is shown, so the line is pushed to the left of the panel
        // instead of being hidden, moving with the same progress as the slide.
        String copyright = "Copyright Mojang AB. Do not distribute!";
        float copyrightRight = width - 4.0F - this.panel.getReservedWidth()
                - COPYRIGHT_PANEL_GAP * this.panel.getProgress();
        float copyrightLeft = 5.0F + nvg.textWidth(version, VERSION_FONT_SIZE, Fonts.REGULAR)
                + COPYRIGHT_VERSION_GAP;

        // Being pushed left can make the line run into the version line on a narrow window. It is
        // shortened with an ellipsis instead of being dropped, so the credit never disappears while
        // there is room for at least a few characters. The tail is cut first, so the remaining text
        // still starts with "Copyright ...".
        String fitted = nvg.limitText(copyright, VERSION_FONT_SIZE, Fonts.REGULAR,
                copyrightRight - copyrightLeft);

        if (!fitted.isEmpty()) {
            float copyrightX = copyrightRight - nvg.textWidth(fitted, VERSION_FONT_SIZE, Fonts.REGULAR);

            nvg.drawText(fitted, copyrightX + 1.0F, versionY + 1.0F,
                    VERSION_SHADOW, VERSION_FONT_SIZE, Fonts.REGULAR);
            nvg.drawText(fitted, copyrightX, versionY, VERSION, VERSION_FONT_SIZE, Fonts.REGULAR);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0) {
            float width = getScaledWidth();

            float closeX = overlayX(width, 0);
            float backgroundX = overlayX(width, 1);
            float githubX = overlayX(width, 2);

            if (mouseX >= closeX && mouseX <= closeX + CLOSE_SIZE
                    && mouseY >= CLOSE_TOP && mouseY <= CLOSE_TOP + CLOSE_SIZE) {
                this.mc.shutdown();
                return;
            }

            if (mouseX >= backgroundX && mouseX <= backgroundX + CLOSE_SIZE
                    && mouseY >= CLOSE_TOP && mouseY <= CLOSE_TOP + CLOSE_SIZE) {
                // The picker belongs to the main scene: opening it would be a way back to the
                // singleplayer/multiplayer buttons while the account setup is still forced.
                if (this.accountSetupMode) {
                    return;
                }

                if (this.panel.isOpen()) {
                    this.panel.close();
                } else {
                    // The background picker belongs to the main scene, so the account panel gives
                    // way to it instead of both of them being shown at the same time.
                    MainTitleScene main = this.getSceneByClass(MainTitleScene.class);

                    if (main != null && this.currentScene != main) {
                        this.setCurrentScene(main);
                    }

                    this.panel.open();
                }

                return;
            }

            if (mouseX >= githubX && mouseX <= githubX + CLOSE_SIZE
                    && mouseY >= CLOSE_TOP && mouseY <= CLOSE_TOP + CLOSE_SIZE) {
                PhiGitHubPanel.openRepository();
                return;
            }

            // The account entry opens the account panel and closes it again: the panel and the
            // main scene replace each other, they never stack.
            if (mouseX >= ACCOUNT_MARGIN && mouseX <= ACCOUNT_MARGIN + ACCOUNT_SIZE
                    && mouseY >= ACCOUNT_MARGIN && mouseY <= ACCOUNT_MARGIN + ACCOUNT_SIZE) {
                this.toggleAccountScene();
                return;
            }
        }

        if (this.panel.isOpen()) {
            if (this.panel.mouseClicked(mouseX, mouseY, mouseButton)) {
                return;
            }

            // A click outside of the panel closes it and never reaches the scene.
            this.panel.close();
            return;
        }

        if (this.currentScene != null) {
            this.currentScene.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        // The panel comes first: it consumes the escape key while it is open, so the screen itself
        // stays open.
        if (this.panel.keyTyped(typedChar, keyCode)) {
            return;
        }

        if (this.currentScene != null && this.currentScene.keyTyped(typedChar, keyCode)) {
            return;
        }

        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void onGuiClosed() {
        this.library.shutdown();
        Win32ImeBridge.setCaretGuiPosition(-1, -1);
        Win32ImeBridge.setCaretScreenPosition(Integer.MIN_VALUE, Integer.MIN_VALUE);
        super.onGuiClosed();
    }

    @Override
    public void handleInput() throws IOException {
        // Reuse GuiScreen's standard input lifecycle. Its handleKeyboardInput() delivers each key
        // through keyTyped() and dispatches global shortcuts (F11 fullscreen, F2 screenshot) once.
        super.handleInput();
        this.dispatchImeInput();
    }

    /**
     * Handles the wheel that vanilla GuiScreen does not forward and delegates every button event to
     * the standard mouse lifecycle.
     *
     * @throws IOException propagated from {@link GuiScreen#handleMouseInput()}.
     */
    @Override
    public void handleMouseInput() throws IOException {
        int button = Mouse.getEventButton();
        if (button != -1) {
            super.handleMouseInput();
            return;
        }

        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) {
            return;
        }

        int x = Mouse.getEventX() * this.width / this.mc.displayWidth;
        int y = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;
        float notches = -wheel / WHEEL_DELTA_PER_NOTCH;
        this.panel.onWheel(notches, x, y);
        if (this.currentScene != null) {
            this.currentScene.onWheel(notches, x, y);
        }
    }

    /**
     * Polls IME input only after the standard input pass, with a focused text field and stable
     * display geometry.
     */
    private void dispatchImeInput() {
        if (this.imeSkipPending) {
            this.imeSkipPending = false;
            this.rememberImeGeometry();
            return;
        }

        int displayWidth = this.mc.displayWidth;
        int displayHeight = this.mc.displayHeight;
        boolean fullscreen = Display.isFullscreen();
        boolean geometryChanged = this.imeDisplayWidth >= 0
                && (this.imeDisplayWidth != displayWidth
                || this.imeDisplayHeight != displayHeight
                || this.imeFullscreen != fullscreen);
        this.imeDisplayWidth = displayWidth;
        this.imeDisplayHeight = displayHeight;
        this.imeFullscreen = fullscreen;
        if (geometryChanged || !Win32ImeBridge.hasCaret()) {
            return;
        }

        // LWJGL 2 in 1.8.9 never delivers WM_IME_* characters, so committed CJK text is polled
        // from Imm32 and fed through the regular key path.
        ImeInput.dispatch(this.mc, this.width, this.height, this::typeCommitted);
    }

    private void rememberImeGeometry() {
        this.imeDisplayWidth = this.mc.displayWidth;
        this.imeDisplayHeight = this.mc.displayHeight;
        this.imeFullscreen = Display.isFullscreen();
    }

    /**
     * Injects one character committed by the input method.
     *
     * <p>The key path of the scenes declares no exception, only the vanilla part of
     * {@link #keyTyped(char, int)} does; the declaration is absorbed here instead of being pushed
     * into the IME bridge, which has no way to handle a failure of the game.</p>
     *
     * @param c the committed character.
     */
    private void typeCommitted(char c) {
        try {
            this.keyTyped(c, 0);
        } catch (IOException e) {
            // The vanilla part of the key path cannot fail for a printable character.
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    /**
     * @param width the width of the screen in scaled coordinates.
     * @param slot  the position of the overlay counted from the right edge (0 = close button,
     *              1 = background picker, 2 = repository).
     * @return the left edge of the overlay, so drawing and hit testing share one layout.
     */
    private static float overlayX(float width, int slot) {
        return width - CLOSE_MARGIN - CLOSE_SIZE - slot * (CLOSE_SIZE + OVERLAY_GAP);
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
