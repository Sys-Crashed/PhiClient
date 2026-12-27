package org.dpdns.syscrashed.phiclient.gui.screen;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.PhiGuiManager;
import org.dpdns.syscrashed.phiclient.gui.util.ImeInput;
import org.dpdns.syscrashed.phiclient.platform.win32.Win32ImeBridge;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicImporter;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.navigation.PhiNavBar;
import org.dpdns.syscrashed.phiclient.gui.render.HubFrameRenderer;
import org.dpdns.syscrashed.phiclient.gui.screen.category.CosmeticsCategory;
import org.dpdns.syscrashed.phiclient.gui.screen.category.HomeCategory;
import org.dpdns.syscrashed.phiclient.gui.screen.category.ModulesCategory;
import org.dpdns.syscrashed.phiclient.gui.screen.category.MusicCategory;
import org.dpdns.syscrashed.phiclient.gui.screen.category.PhiCategory;
import org.dpdns.syscrashed.phiclient.gui.screen.category.ProfileCategory;
import org.dpdns.syscrashed.phiclient.gui.screen.category.SettingsCategory;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiToast;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.i18n.PhiLanguage;
import org.dpdns.syscrashed.phiclient.utils.animation.Animation;
import org.dpdns.syscrashed.phiclient.utils.animation.Direction;
import org.dpdns.syscrashed.phiclient.utils.animation.EaseOutCubic;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;

/**
 * The central hub of PhiClient - opened with the Right-Shift key
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen}).
 *
 * <p>Architecture of the window (design specification):</p>
 * <ul>
 *   <li>the window is a single parallelogram with 75 / 105 degree angles whose bounding box has a 16:9
 *       ratio and covers roughly half of the game window; its size follows the game window with a
 *       smooth transition and it is always centered ({@link PhiHubLayout});</li>
 *   <li>the <b>right</b> part is the content area of the active page ({@link PhiCategory}), the
 *       <b>left</b> part is the slanted navigation band ({@link PhiNavBar});</li>
 *   <li>the background is a Minecraft shader blur, everything else is drawn with NanoVG, so the fonts
 *       of the game are not affected.</li>
 * </ul>
 *
 * <p>Why a real {@link GuiScreen}: while a screen is open, Minecraft skips the raw mouse / keyboard
 * handling of the game, so the player cannot act on the world while the hub is visible. Because this
 * class overrides {@link #handleInput()}, it also has to dispatch the mouse events to itself
 * (click, release and wheel) - otherwise the interface would not react to the mouse at all.</p>
 *
 * <p>Provided overrides:</p>
 * <ul>
 *   <li>{@link #initGui()} - resets the open animation.</li>
 *   <li>{@link #drawScreen(int, int, float)} - drives the blur, the NanoVG frame and the layout.</li>
 *   <li>{@link #mouseClicked(int, int, int)} / {@link #mouseReleased(int, int, int)} - the navigation
 *       band and the page.</li>
 *   <li>{@link #handleInput()} - dispatches the mouse events and recognizes ESC / Right-Shift as
 *       "close".</li>
 *   <li>{@link #doesGuiPauseGame()} - returns false (the game keeps running while open).</li>
 *   <li>{@link #onGuiClosed()} - clears held keys so the player does not drift after closing.</li>
 * </ul>
 */
public class GuiPhiHub extends GuiScreen {

    /** A single mouse wheel notch is reported with this delta by LWJGL. */
    private static final float WHEEL_DELTA_PER_NOTCH = 120.0F;

    /** Blur radius applied to the hub area while a modal overlay is open. */
    private static final float MODAL_BLUR_RADIUS = 20.0F;

    private final Minecraft mc = Minecraft.getMinecraft();

    private final PhiHubLayout layout = new PhiHubLayout();

    /** The frames of the hub window (the body, the band, the clip and the theme wipe). */
    private final HubFrameRenderer frameRenderer = new HubFrameRenderer(this.layout);

    private final List<PhiCategory> categories = new ArrayList<PhiCategory>();

    private final PhiNavBar navBar = new PhiNavBar();

    /** Language listener owned by this screen instance and removed when the screen closes. */
    private final PhiI18n.LanguageListener languageListener;

    private PhiCategory currentCategory;

    private final Animation introAnimation = new EaseOutCubic(260, 1.0D);

    /** Animation of the current page sliding up after a navigation switch (0 = just switched). */
    private final EaseOutCubic categoryTransition = new EaseOutCubic(320, 1.0D);

    /** Whether the current page is playing the switch animation. */
    private boolean categoryTransitionActive;

    /** The width the pages were laid out for (a change triggers a re-layout). */
    private float laidOutWidth = -1.0F;

    /** The height the pages were laid out for (a change triggers a re-layout). */
    private float laidOutHeight = -1.0F;

    private long lastFrameTime;

    /**
     * The Right-Shift press that opened the screen may leak in as a "repeat" event, so every
     * Right-Shift press is ignored until one key release was received.
     */
    private boolean awaitingRightShiftRelease = true;

    /** Set while the exit animation should hand off to the fullscreen HUD editor. */
    private boolean openHudEditorAfterClose;

    /**
     * Creates the hub and registers the pages of the navigation band.
     */
    public GuiPhiHub() {
        this(null, null);
    }

    /**
     * Creates the hub and opens the requested page when it exists.
     *
     * @param initialPageName the stable page name, or any value to fall back to Home.
     */
    public GuiPhiHub(String initialPageName) {
        this(initialPageName, null);
    }

    /**
     * Creates the hub with an optional module settings page to restore.
     *
     * @param initialPageName         the stable page name, or any value to fall back to Home.
     * @param initialModuleSettingsId the module whose settings page should open, or {@code null}.
     */
    public GuiPhiHub(String initialPageName, String initialModuleSettingsId) {
        HomeCategory home = new HomeCategory();

        // Quick-access controls and empty states can open another page of the hub.
        PhiCategory.PageSwitcher pageSwitcher = new PhiCategory.PageSwitcher() {
            @Override
            public void openPage(String pageId) {
                for (PhiCategory category : GuiPhiHub.this.categories) {
                    if (category.getName().equalsIgnoreCase(pageId)) {
                        selectCategory(category);
                        return;
                    }
                }
            }
        };
        home.setPageSwitcher(pageSwitcher);

        ModulesCategory modules = new ModulesCategory();
        this.categories.add(home);
        this.categories.add(modules);
        this.categories.add(new CosmeticsCategory());
        this.categories.add(new MusicCategory());
        this.categories.add(new SettingsCategory());
        this.categories.add(new ProfileCategory());

        this.currentCategory = findCategory(initialPageName);
        if (this.currentCategory == null) {
            this.currentCategory = this.categories.get(0);
        }
        if (this.currentCategory == modules && initialModuleSettingsId != null) {
            modules.restoreSettings(initialModuleSettingsId);
        }

        this.navBar.setCategories(this.categories);
        this.navBar.setSelected(this.currentCategory);
        this.navBar.setSelectionListener(new PhiNavBar.SelectionListener() {
            @Override
            public void onCategorySelected(PhiCategory category) {
                selectCategory(category);
            }
        });
        this.navBar.setHudEditorListener(new PhiNavBar.ActionListener() {
            @Override
            public void onAction() {
                GuiPhiHub.this.openHudEditorAfterClose = true;
                GuiPhiHub.this.close();
            }
        });

        // A language switch invalidates the layout size markers, so the next frame rebuilds every
        // page (which refreshes all text caches), clears the old-language toast and replays the
        // slide-up entrance of the current page as the refresh transition.
        this.languageListener = new PhiI18n.LanguageListener() {
            @Override
            public void onLanguageChanged(PhiLanguage language) {
                GuiPhiHub.this.laidOutWidth = -1.0F;
                GuiPhiHub.this.laidOutHeight = -1.0F;

                PhiClient.getInstance().getGuiManager().getToast().hide();

                GuiPhiHub.this.categoryTransition.reset();
                GuiPhiHub.this.categoryTransition.setDirection(Direction.FORWARDS);
                GuiPhiHub.this.categoryTransitionActive = true;
            }
        };
    }

    @Override
    public void initGui() {
        super.initGui();

        PhiI18n.removeListener(this.languageListener);
        PhiI18n.addListener(this.languageListener);

        this.introAnimation.reset();
        this.introAnimation.setDirection(Direction.FORWARDS);
        this.categoryTransitionActive = false;
        this.lastFrameTime = System.currentTimeMillis();

        // Drag-and-drop music import: installed once on the LWJGL canvas, active only while the
        // hub is on screen (files dropped in game are ignored).
        PhiMusicManager.get().installDropTarget();
        PhiMusicManager.get().setDropEnabled(true);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        PhiGuiManager gui = PhiClient.getInstance().getGuiManager();

        // Once the close animation finished, actually close the screen.
        if (this.introAnimation.isDone(Direction.BACKWARDS)) {
            if (this.openHudEditorAfterClose) {
                this.openHudEditorAfterClose = false;
                this.mc.displayGuiScreen(new GuiHudEditor());
            } else {
                this.mc.displayGuiScreen(null);
            }
            return;
        }

        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrameTime);
        this.lastFrameTime = now;

        this.layout.update(this.mc.displayWidth, this.mc.displayHeight, this.width, this.height, deltaMs);
        updateLayout();

        // While a modal overlay is open the content below it must not react to the pointer: the
        // overlay owns the input, so the navigation band and the page are updated with an
        // off-screen pointer and keep no hover highlight.
        final boolean modal = this.currentCategory.hasModalOverlay();
        final int contentMouseX = modal ? -1 : mouseX;
        final int contentMouseY = modal ? -1 : mouseY;

        this.navBar.layout(this.layout);
        this.navBar.update(contentMouseX, contentMouseY, deltaMs);

        float intro = (float) Math.min(1.0D, this.introAnimation.getValue());
        // Opening the hub is not a page switch; only selectCategory starts the slide-up.
        float pageProgress = this.pageProgress();

        // 1) Background blur (written back to MC's main framebuffer, covering the sharp scene).
        gui.getBlurRenderer().render(partialTicks, 1.0F + intro * 19.0F);

        // 2) Draw the interface with NanoVG. While a modal overlay is open the hub splits into two
        //    frames: the first draws everything below the overlay, then the overlay's region is
        //    blurred locally, then the second frame draws the overlay (and the toast) on top.
        NanoVGManager nvg = gui.getNanoVGManager();
        if (!nvg.ensureReady()) {
            return;
        }

        final int mouseXFinal = mouseX;
        final int mouseYFinal = mouseY;

        if (modal) {
            nvg.setupAndDraw(new Runnable() {
                @Override
                public void run() {
                    GuiPhiHub.this.frameRenderer.drawHubBase(nvg, GuiPhiHub.this.currentCategory,
                            GuiPhiHub.this.navBar, contentMouseX, contentMouseY, partialTicks, intro,
                            pageProgress, GuiPhiHub.this.width, GuiPhiHub.this.height);
                }
            }, true);

            // The modal mask covers the whole frame: the blur fades in with the overlay entrance
            // (and out again on exit), so the entire background softens instead of a small block.
            gui.getBlurRenderer().render(partialTicks,
                    MODAL_BLUR_RADIUS * this.currentCategory.getModalProgress());

            nvg.setupAndDraw(new Runnable() {
                @Override
                public void run() {
                    GuiPhiHub.this.frameRenderer.drawOverlayFrame(nvg, GuiPhiHub.this.currentCategory,
                            mouseXFinal, mouseYFinal, partialTicks, intro, GuiPhiHub.this.width,
                            GuiPhiHub.this.height, false);
                }
            }, true);

            // A second dialog on top of the overlay (the delete confirmation) blurs the frame that
            // already contains the overlay, so the whole background softens - the UI of the first
            // dialog included.
            if (this.currentCategory.hasSecondaryOverlay()) {
                gui.getBlurRenderer().render(partialTicks,
                        MODAL_BLUR_RADIUS * this.currentCategory.getSecondaryProgress());
                nvg.setupAndDraw(new Runnable() {
                    @Override
                    public void run() {
                        GuiPhiHub.this.frameRenderer.drawOverlayFrame(nvg, GuiPhiHub.this.currentCategory,
                                mouseXFinal, mouseYFinal, partialTicks, intro,
                                GuiPhiHub.this.width, GuiPhiHub.this.height, true);
                    }
                }, true);
            }

            nvg.setupAndDraw(new Runnable() {
                @Override
                public void run() {
                    drawToast(nvg, partialTicks);
                }
            }, true);
        } else {
            nvg.setupAndDraw(new Runnable() {
                @Override
                public void run() {
                    drawHub(nvg, mouseXFinal, mouseYFinal, partialTicks, intro, pageProgress);
                }
            }, true);
        }
    }

    /**
     * Draws the hub window: the window body, the navigation band, the active page and the toast.
     *
     * @param nvg          the NanoVG drawing context.
     * @param mouseX       the pointer x.
     * @param mouseY       the pointer y.
     * @param partialTicks the render interpolation factor.
     * @param intro        the progress of the open animation.
     * @param pageProgress the progress of the page transition.
     */
    private void drawHub(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks, float intro,
                         float pageProgress) {
        this.frameRenderer.drawHubBase(nvg, this.currentCategory, this.navBar, mouseX, mouseY,
                partialTicks, intro, pageProgress, this.width, this.height);
        drawToast(nvg, partialTicks);
    }

    /**
     * Draws the toast on top of everything (it may confirm an action of the page or of the overlay).
     */
    private void drawToast(NanoVGManager nvg, float partialTicks) {
        PhiToast toast = PhiClient.getInstance().getGuiManager().getToast();

        // Music imports (dialog and drag-and-drop) report their outcome here.
        PhiMusicImporter.ImportResult importResult = PhiMusicManager.get().pollImportResult();
        if (importResult != null) {
            toast.show(PhiI18n.get("music.import.title"),
                    PhiI18n.tr("music.import.result", importResult.getImported(), importResult.getSkipped()));
        }

        toast.update();
        toast.draw(nvg, this.width, this.height, this.layout.getUiScale());
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {

        // While the window opens and closes it is scaled, so the pointer would hit a different place
        // than the one that is drawn.
        if (this.introAnimation.getValueFloat() < 1.0F) {
            return;
        }

        // A modal overlay owns the input: the navigation band must not switch pages behind it.
        if (!this.currentCategory.capturesPointer() && !this.currentCategory.hasModalOverlay()
                && this.navBar.mouseClicked(mouseX, mouseY, mouseButton)) {
            return;
        }

        // The page slides up after a switch - until the slide is over, the elements are not at the
        // place the pointer is at.
        if (this.isCategoryTransitionBlockingInput()) {
            return;
        }

        this.currentCategory.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        if (this.introAnimation.getValueFloat() < 1.0F) {
            return;
        }

        boolean pointerCaptured = this.currentCategory.capturesPointer();
        if (!pointerCaptured && !this.currentCategory.hasModalOverlay()
                && this.navBar.mouseReleased(mouseX, mouseY, mouseButton)) {
            return;
        }

        if (!pointerCaptured && this.isCategoryTransitionBlockingInput()) {
            return;
        }

        this.currentCategory.mouseReleased(mouseX, mouseY, mouseButton);
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        this.currentCategory.keyTyped(typedChar, keyCode);
    }

    /**
     * Dispatches the mouse events to the interface and swallows every other input: while the hub is
     * open the player cannot act on the game world. Only ESC and Right-Shift close the screen.
     *
     * @throws IOException never thrown, kept for the signature of the base class.
     */
    @Override
    public void handleInput() throws IOException {
        if (Mouse.isCreated()) {
            while (Mouse.next()) {
                int button = Mouse.getEventButton();
                int x = Mouse.getEventX() * this.width / this.mc.displayWidth;
                int y = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;

                if (button == -1) {
                    // A wheel event (the button index is -1 for those). Only the content of the page
                    // reacts to it - the navigation band does not scroll.
                    int wheel = Mouse.getEventDWheel();
                    if (wheel != 0) {
                        this.currentCategory.onWheel(-wheel / WHEEL_DELTA_PER_NOTCH, x, y);
                    }
                    continue;
                }

                if (Mouse.getEventButtonState()) {
                    this.mouseClicked(x, y, button);
                } else {
                    this.mouseReleased(x, y, button);
                }
            }
        }

        if (Keyboard.isCreated()) {
            while (Keyboard.next()) {
                int key = Keyboard.getEventKey();
                boolean pressed = Keyboard.getEventKeyState();

                if (key == Keyboard.KEY_ESCAPE && pressed) {
                    if (this.currentCategory.hasModalOverlay()) {
                        // ESC closes the open modal first, not the whole hub.
                        this.keyTyped('\0', key);
                    } else if (this.currentCategory.claimsKeyPress(key)) {
                        // An in-page capture owns Escape and cancels itself without closing the Hub.
                        this.keyTyped('\0', key);
                    } else if (!this.currentCategory.handleBack()) {
                        close();
                    }
                    return;
                }

                if (key == Keyboard.KEY_RSHIFT) {
                    if (pressed) {
                        if (this.currentCategory.claimsKeyPress(key)) {
                            this.keyTyped(Keyboard.getEventCharacter(), key);
                            continue;
                        }
                        if (!this.awaitingRightShiftRelease) {
                            close();
                            return;
                        }
                    } else {
                        this.awaitingRightShiftRelease = false;
                    }
                    continue;
                }

                // Every other key press reaches the page (text fields, shortcuts). The vanilla
                // GuiScreen dispatches these through keyTyped, which this override has to do too.
                if (pressed) {
                    this.keyTyped(Keyboard.getEventCharacter(), key);
                }
            }
        }

        // IME: LWJGL 2 in 1.8.9 never delivers WM_IME_* characters, so CJK text committed by the
        // input method is polled from Imm32 and fed through the regular keyTyped path.
        this.dispatchImeInput();
    }

    /**
     * Moves the IME composition window to the caret of the focused text field and injects the text
     * the input method committed since the last poll into the focused field.
     */
    private void dispatchImeInput() {
        ImeInput.dispatch(this.mc, this.width, this.height, c -> this.keyTyped(c, 0));
    }

    /** The game keeps running normally (does not pause) while this screen is open. */
    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void onGuiClosed() {
        PhiI18n.removeListener(this.languageListener);

        if (this.currentCategory != null) {
            String settingsModuleId = this.currentCategory instanceof ModulesCategory
                    ? ((ModulesCategory) this.currentCategory).getOpenSettingsModuleId() : null;
            PhiClient.getInstance().getGuiManager().rememberHubPage(
                    this.currentCategory.getName(), settingsModuleId);
        }
        this.currentCategory.onPageHidden();

        // Keys like W / Shift may be held when the screen opened; clear them so the player does not
        // drift after closing.
        KeyBinding.unPressAllKeys();

        // The music keeps playing after the hub closes; only the drop import is disabled.
        PhiMusicManager.get().setDropEnabled(false);

        // Drop the caret report so the IME candidate window is not repositioned for a closed hub.
        Win32ImeBridge.setCaretGuiPosition(-1, -1);
        Win32ImeBridge.setCaretScreenPosition(Integer.MIN_VALUE, Integer.MIN_VALUE);
    }

    /**
     * Selects a page and shows it.
     *
     * @param category the page to show.
     */
    private void selectCategory(PhiCategory category) {
        if (category == null || category == this.currentCategory) {
            return;
        }

        this.currentCategory.onPageHidden();
        this.currentCategory = category;
        this.navBar.setSelected(category);

        // Restart the slide-up entrance of the new page.
        this.categoryTransition.reset();
        this.categoryTransition.setDirection(Direction.FORWARDS);
        this.categoryTransitionActive = true;
    }

    private PhiCategory findCategory(String pageName) {
        if (pageName == null) {
            return null;
        }
        for (PhiCategory category : this.categories) {
            if (category.getName().equalsIgnoreCase(pageName)) {
                return category;
            }
        }
        return null;
    }

    private float pageProgress() {
        if (!this.categoryTransitionActive) {
            return 1.0F;
        }
        if (this.categoryTransition.isDone(Direction.FORWARDS)) {
            this.categoryTransitionActive = false;
            return 1.0F;
        }
        return this.categoryTransition.getValueFloat();
    }

    private boolean isCategoryTransitionBlockingInput() {
        return this.categoryTransitionActive
                && this.categoryTransition.getValueFloat() < 1.0F;
    }

    /**
     * Rebuilds the layout of the pages when the geometry of the hub changed.
     */
    private void updateLayout() {
        if (Math.abs(this.laidOutWidth - this.layout.getHubWidth()) < 0.5F
                && Math.abs(this.laidOutHeight - this.layout.getHubHeight()) < 0.5F) {
            return;
        }

        this.laidOutWidth = this.layout.getHubWidth();
        this.laidOutHeight = this.layout.getHubHeight();

        for (PhiCategory category : this.categories) {
            category.layout(this.layout);
        }
    }

    /**
     * Closes the screen: plays the exit animation, after which {@link #drawScreen} returns to the game.
     */
    private void close() {
        this.currentCategory.onPageHidden();
        this.introAnimation.setDirection(Direction.BACKWARDS);
    }
}
