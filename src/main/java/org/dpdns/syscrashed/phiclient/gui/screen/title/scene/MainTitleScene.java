package org.dpdns.syscrashed.phiclient.gui.screen.title.scene;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.screen.GuiPhiTitleScreen;
import org.dpdns.syscrashed.phiclient.gui.screen.title.PhiTitleButton;
import org.dpdns.syscrashed.phiclient.gui.screen.title.PhiTitleScene;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccountManager;

import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiSelectWorld;

/**
 * The main scene of the title screen: the brand block (logo and wordmark) above the three entry
 * buttons, mirroring the layout of the SoarClient main scene in the shape language of PhiClient.
 *
 * <p>The layout follows the frozen design values (scaled-resolution coordinates, fixed pixels):
 * the logo is centred with its top edge at {@code H/2 - 132} and an edge length of
 * {@code clamp(min(W, H) * 0.18, 72, 120)}, the wordmark sits 14 px below it in 20 px white, and
 * the three buttons are 180 by 20 px with a 26 px step, starting at {@code H/2 + 6}. The buttons
 * cascade along the skewed left edge of their virtual group, mirroring the change log and the
 * playlist, and the column is centred on the Multiplayer button. The corner radius adapts to the
 * button height (ratio 0.4) instead of the window scale, so the shape reads the same on every
 * window size.</p>
 *
 * <p>Singleplayer and Multiplayer are disabled while the selected Microsoft account has not
 * completed startup verification; Options stays available and the account panel remains the
 * recovery route.</p>
 */
public final class MainTitleScene extends PhiTitleScene {

    /** The logo of the client. */
    private static final String LOGO_RESOURCE = "/assets/phiclient/images/phi_logo.png";

    /** Size of the wordmark. */
    private static final float WORDMARK_SIZE = 20.0F;

    /** Distance between the logo and the wordmark. */
    private static final float WORDMARK_GAP = 14.0F;

    /** Minimum distance between the wordmark and the first button. */
    private static final float BLOCK_GAP = 7.0F;

    /** Color of the wordmark. */
    private static final int WORDMARK = 0xFFFFFFFF;

    /** Color of the shadow that lifts the wordmark off the artwork. */
    private static final int WORDMARK_SHADOW = 0x73000000;

    /** Width of a button. */
    private static final float BUTTON_WIDTH = 180.0F;

    /** Height of a button. */
    private static final float BUTTON_HEIGHT = 20.0F;

    /** Vertical distance between two buttons. */
    private static final float BUTTON_STEP = 26.0F;

    /**
     * Corner radius of a button as a fraction of its height. The title screen derives the radius
     * from the element size instead of the window scale: on the 960x540 design reference the frozen
     * value is 8 px on a 20 px high button (ratio 0.4), and the ratio stays constant on every window
     * size, so the shape always reads the same.
     */
    private static final float BUTTON_RADIUS_RATIO = 0.4F;

    private final PhiTitleButton singleplayer;
    private final PhiTitleButton multiplayer;
    private final PhiTitleButton options;

    public MainTitleScene(GuiPhiTitleScreen parent) {
        super(parent);

        this.singleplayer = new PhiTitleButton("title.button.singleplayer", 0.0F, 0.0F,
                BUTTON_WIDTH, BUTTON_HEIGHT, 0.0F, new Runnable() {
            @Override
            public void run() {
                MainTitleScene.this.mc.displayGuiScreen(new GuiSelectWorld(MainTitleScene.this.parent));
            }
        });

        this.multiplayer = new PhiTitleButton("title.button.multiplayer", 0.0F, 0.0F,
                BUTTON_WIDTH, BUTTON_HEIGHT, 0.0F, new Runnable() {
            @Override
            public void run() {
                MainTitleScene.this.mc.displayGuiScreen(new GuiMultiplayer(MainTitleScene.this.parent));
            }
        });

        this.options = new PhiTitleButton("title.button.options", 0.0F, 0.0F,
                BUTTON_WIDTH, BUTTON_HEIGHT, 0.0F, new Runnable() {
            @Override
            public void run() {
                MainTitleScene.this.mc.displayGuiScreen(
                        new GuiOptions(MainTitleScene.this.parent, MainTitleScene.this.mc.gameSettings));
            }
        });
    }

    @Override
    public void initScene() {
        // The layout follows the window, so it is rebuilt every frame.
    }

    @Override
    public void onSceneClosed() {
        // Nothing to reset: the buttons keep their hover state, which fades out on their own.
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks, NanoVGManager nvg, float uiScale) {
        float width = this.parent.getScaledWidth();
        float height = this.parent.getScaledHeight();
        float radius = BUTTON_HEIGHT * BUTTON_RADIUS_RATIO;

        // Brand block: the logo with the wordmark below it.
        float buttonTop = height * 0.5F + 6.0F;
        float logoSide = Math.max(72.0F, Math.min(120.0F, Math.min(width, height) * 0.18F));
        float logoTop = Math.max(8.0F, height * 0.5F - 132.0F);
        float wordmarkTop = logoTop + logoSide + WORDMARK_GAP;

        // The wordmark has to stay above the buttons: on a tall window the whole block moves up.
        if (wordmarkTop + WORDMARK_SIZE > buttonTop - BLOCK_GAP) {
            float shift = wordmarkTop + WORDMARK_SIZE - (buttonTop - BLOCK_GAP);

            logoTop = Math.max(8.0F, logoTop - shift);
            wordmarkTop = logoTop + logoSide + WORDMARK_GAP;
        }

        // On a very short window even that does not fit, so the logo gives up its height.
        if (wordmarkTop + WORDMARK_SIZE > buttonTop - BLOCK_GAP) {
            logoSide = Math.max(24.0F, buttonTop - BLOCK_GAP - WORDMARK_SIZE - WORDMARK_GAP - 8.0F);
            logoTop = 8.0F;
            wordmarkTop = logoTop + logoSide + WORDMARK_GAP;
        }

        float logoX = width * 0.5F - logoSide * 0.5F;

        int logo = nvg.getRasterImage(LOGO_RESOURCE);

        if (logo != 0) {
            nvg.drawImage(logo, logoX, logoTop, logoSide, logoSide, 1.0F);
        }

        // The shadow keeps the wordmark readable on every artwork.
        nvg.drawTextCentered("PhiClient", width * 0.5F + 1.0F, wordmarkTop + 1.0F,
                WORDMARK_SHADOW, WORDMARK_SIZE, Fonts.REGULAR);
        nvg.drawTextCentered("PhiClient", width * 0.5F, wordmarkTop, WORDMARK, WORDMARK_SIZE, Fonts.REGULAR);

        // The three entry buttons cascade along one skewed edge, like the change log and the
        // playlist: each button anchors to the slanted left edge of the virtual group they form.
        // The column is centred on the Multiplayer button: the visual centre of its parallelogram
        // (the centroid, shifted right of the bounding box centre by half of the skew offset)
        // sits on the vertical centre line of the screen.
        float groupHeight = BUTTON_HEIGHT * 3.0F + BUTTON_STEP * 2.0F;
        float multiplayerLeft = width * 0.5F - BUTTON_WIDTH * 0.5F
                - PhiSkew.offset(BUTTON_HEIGHT) * 0.5F;
        float groupX = multiplayerLeft
                - PhiSkew.offset(groupHeight) * (groupHeight - BUTTON_STEP) / groupHeight;

        this.singleplayer.setBounds(PhiSkew.leftEdgeAt(groupX, buttonTop, groupHeight, buttonTop),
                buttonTop, BUTTON_WIDTH, BUTTON_HEIGHT, radius);
        this.multiplayer.setBounds(PhiSkew.leftEdgeAt(groupX, buttonTop, groupHeight, buttonTop + BUTTON_STEP),
                buttonTop + BUTTON_STEP, BUTTON_WIDTH, BUTTON_HEIGHT, radius);
        this.options.setBounds(PhiSkew.leftEdgeAt(groupX, buttonTop, groupHeight,
                buttonTop + BUTTON_STEP * 2.0F), buttonTop + BUTTON_STEP * 2.0F,
                BUTTON_WIDTH, BUTTON_HEIGHT, radius);

        PhiAccountManager manager = org.dpdns.syscrashed.phiclient.PhiClient.getInstance()
                .getService(PhiAccountManager.class);
        boolean canEnter = manager == null || manager.canEnterGame();
        this.singleplayer.setEnabled(canEnter);
        this.multiplayer.setEnabled(canEnter);

        this.singleplayer.update(canEnter && this.singleplayer.contains(mouseX, mouseY));
        this.multiplayer.update(canEnter && this.multiplayer.contains(mouseX, mouseY));
        this.options.update(this.options.contains(mouseX, mouseY));

        this.singleplayer.draw(nvg);
        this.multiplayer.draw(nvg);
        this.options.draw(nvg);

        if (!canEnter && manager != null) {
            String statusKey = statusKey(manager.sessionState());
            float statusY = Math.min(height - 24.0F,
                    buttonTop + BUTTON_STEP * 3.0F + 4.0F);
            nvg.drawTextCentered(PhiI18n.get(statusKey), width * 0.5F + 1.0F,
                    statusY + 1.0F, 0x73000000, 9.5F, Fonts.REGULAR);
            nvg.drawTextCentered(PhiI18n.get(statusKey), width * 0.5F, statusY,
                    0xFFFFFFFF, 9.5F, Fonts.REGULAR);
        }
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return false;
        }

        if (this.singleplayer.contains(mouseX, mouseY)) {
            this.singleplayer.click();
            return true;
        }

        if (this.multiplayer.contains(mouseX, mouseY)) {
            this.multiplayer.click();
            return true;
        }

        if (this.options.contains(mouseX, mouseY)) {
            this.options.click();
            return true;
        }

        return false;
    }

    private static String statusKey(PhiAccountManager.SessionState state) {
        if (state == PhiAccountManager.SessionState.MICROSOFT_TEMPORARY_FAILURE) {
            return "title.account.status.temporary_failure";
        }
        if (state == PhiAccountManager.SessionState.MICROSOFT_RELOGIN_REQUIRED) {
            return "title.account.status.relogin_required";
        }
        return "title.account.status.restoring";
    }
}
