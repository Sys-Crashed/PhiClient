package org.dpdns.syscrashed.phiclient.gui.screen.title.scene;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.component.overlay.PlaylistRowRenderer;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.screen.GuiPhiTitleScreen;
import org.dpdns.syscrashed.phiclient.gui.screen.title.PhiAccountField;
import org.dpdns.syscrashed.phiclient.gui.screen.title.PhiTitleScene;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.HoverTint;
import org.dpdns.syscrashed.phiclient.gui.util.PhiTextWrap;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiScrollState;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccount;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccountManager;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccountType;
import org.dpdns.syscrashed.phiclient.management.account.microsoft.PhiMicrosoftAuthError;
import org.dpdns.syscrashed.phiclient.management.account.microsoft.PhiMicrosoftAuthState;
import org.dpdns.syscrashed.phiclient.platform.GameState;
import org.dpdns.syscrashed.phiclient.platform.UrlOpener;
import org.dpdns.syscrashed.phiclient.utils.animation.EaseOutCubic;
import org.lwjgl.input.Keyboard;

/**
 * The account panel of the title screen: the second scene, reached through the account entry in the
 * top left corner (package {@code org.dpdns.syscrashed.phiclient.gui.screen.title.scene}).
 *
 * <p>The panel is centred on the window and stacks the title, account list, Microsoft sign-in
 * entry, offline name input and hint line. It switches to an in-panel device-code page for
 * Microsoft login so no browser or WebView is embedded in the game UI.</p>
 *
 * <p>The panel follows the material language of the title screen: it is an axis aligned rectangle
 * without an outline, its corner radii nest concentrically (12 / 8 / 6) and the hierarchy is built
 * from the levels of the theme alone. Every size is a fixed pixel value - the title screen is drawn
 * in absolute pixels, so nothing here is derived from the UI scale. The panel itself adapts to the
 * window though: it never grows past {@link #PANEL_WIDTH}, it never reaches into the edge of the
 * window and it shortens its list when the window is too short for all of the rows.</p>
 *
 * <p>The wheel scrolls the list. The scene implements {@link #onWheel(float, int, int)}, but the
 * title screen only forwards the wheel to the background picker, so the screen has to pass it on:
 * {@code currentScene.onWheel(notches, mouseX, mouseY)} next to the call of the background
 * picker.</p>
 */
public final class AccountScene extends PhiTitleScene {

    /** The largest width the panel may have. */
    private static final float PANEL_WIDTH = 240.0F;

    /** The smallest width the panel may have (it has to fit the name of an account). */
    private static final float PANEL_MIN_WIDTH = 150.0F;

    /** The gap between the panel and the edge of the window. */
    private static final float PANEL_MARGIN = 16.0F;

    /**
     * Corner radius of the panel. It is deliberately larger than the radius of everything inside
     * it: equally rounded frames look unbalanced, the concentric nesting (12 / 8 / 6) is what makes
     * the panel read as a single object.
     */
    private static final float PANEL_RADIUS = 12.0F;

    /** Opacity of the surface of the panel. */
    private static final float PANEL_OPACITY = 0.92F;

    /** Distance between the edge of the panel and its content. */
    private static final float CONTENT_PADDING = 10.0F;

    /** Size of the title of the panel. */
    private static final float TITLE_SIZE = 14.0F;

    /** Height of the line of the title. */
    private static final float TITLE_HEIGHT = 18.0F;

    /** Distance between the title and the list. */
    private static final float TITLE_GAP = 6.0F;

    /** Height of a row of the list. */
    private static final float ROW_HEIGHT = 20.0F;

    /** Distance between two rows of the list. */
    private static final float ROW_GAP = 2.0F;

    /** Corner radius of a row of the list. */
    private static final float ROW_RADIUS = 8.0F;

    /** Edge length of the offline icon of a row. */
    private static final float ICON_SIZE = 14.0F;

    /** Distance between the left edge of a row and its icon. */
    private static final float ICON_INSET = 5.0F;

    /** Distance between the left edge of a row and the name of the account. */
    private static final float NAME_INSET = 24.0F;

    /** Size of the name of an account. */
    private static final float NAME_SIZE = 9.5F;

    /**
     * Space that the name of an account keeps to the right edge of the row, so a name never runs
     * into the delete cross.
     */
    private static final float NAME_RESERVE = 20.0F;

    /** Extra right-edge space used when a Microsoft row shows a short status marker. */
    private static final float NAME_RESERVE_STATUS = 62.0F;

    /** Edge length of the delete cross. */
    private static final float DELETE_SIZE = 9.0F;

    /**
     * Half extent of the cross inside its box, as a fraction of the box edge. It leaves a visible
     * ring around the glyph, so the cross does not touch the edge of the row.
     */
    private static final float DELETE_CROSS_RATIO = 0.25F;

    /** Distance of the delete cross to the right edge of the row. */
    private static final float DELETE_INSET = 12.0F;

    /**
     * Extra hit area around the delete cross. The cross itself is small, so the click box is
     * inflated to keep it comfortable to hit without making the icon visually bigger.
     */
    private static final float DELETE_HIT_PADDING = 3.0F;

    /** The largest number of rows that are visible at once. */
    private static final int MAX_VISIBLE_ROWS = 6;

    /** Distance between the list and the input row. */
    private static final float LIST_GAP = 6.0F;

    /** Height of the input row. */
    private static final float INPUT_HEIGHT = 20.0F;

    /** Height of the Add Microsoft account row. */
    private static final float MICROSOFT_HEIGHT = 20.0F;

    /** Height of the device-code panel. */
    private static final float AUTH_PANEL_HEIGHT = 176.0F;

    /** Size of the phase line above the verification progress bar. */
    private static final float AUTH_PHASE_SIZE = 10.5F;

    /** Height of the verification progress bar. */
    private static final float AUTH_PROGRESS_HEIGHT = 4.0F;

    /** Gap between the phase line and the verification progress bar. */
    private static final float AUTH_PROGRESS_GAP = 4.0F;

    /** Gap between the verification progress bar and the following body text. */
    private static final float AUTH_BODY_GAP = 6.0F;

    /** Size of a Microsoft authentication error. */
    private static final float AUTH_ERROR_SIZE = 10.0F;

    /** Distance between wrapped lines of a Microsoft authentication error. */
    private static final float AUTH_ERROR_LINE_HEIGHT = 13.0F;

    /** Duration of one smooth verification progress transition. */
    private static final int AUTH_PROGRESS_DURATION_MS = 700;

    /** Edge length of the device-code buttons. */
    private static final float AUTH_BUTTON_HEIGHT = 20.0F;

    /** Gap between device-code buttons. */
    private static final float AUTH_BUTTON_GAP = 6.0F;

    /** Corner radius of the input row and of the add button. */
    private static final float INNER_RADIUS = 6.0F;

    /** Edge length of the add button. */
    private static final float ADD_SIZE = 20.0F;

    /** Edge length of the icon of the add button. */
    private static final float ADD_ICON_SIZE = 14.0F;

    /** Maximum edge used when the cached 8x8 skin head is uploaded through file-image caching. */
    private static final int SKIN_HEAD_IMAGE_EDGE = 64;

    /** Distance between the input row and the add button. */
    private static final float ADD_GAP = 6.0F;

    /** Distance between the input row and the hint line. */
    private static final float HINT_GAP = 4.0F;

    /** Size of the hint line. */
    private static final float HINT_SIZE = 9.0F;

    /** Height of the hint line. */
    private static final float HINT_HEIGHT = 12.0F;

    /** The translation key of the hint that is shown while there is no error. */
    private static final String HINT_DEFAULT_KEY = "title.account.microsoft_hint";

    /** The translation key of the hint that is shown while the account setup is forced. */
    private static final String HINT_SETUP_KEY = "title.account.setup_required";

    /** The suffix of a failed action. It stays in code, so its leading space is not lost. */
    private static final String HINT_ERROR_SUFFIX = " !";

    /** The minimum distance of the panel to the top edge of the window. */
    private static final float PANEL_TOP_LIMIT = 32.0F;

    /** The minimum distance of the panel to the bottom edge of the window. */
    private static final float PANEL_BOTTOM_LIMIT = 24.0F;

    /**
     * The height of the panel without its list: the padding, the title, the input row and the hint
     * line. The list is the only part that shrinks when the window is short.
     */
    private static final float PANEL_CHROME = CONTENT_PADDING + TITLE_HEIGHT + TITLE_GAP
            + LIST_GAP + MICROSOFT_HEIGHT + LIST_GAP + INPUT_HEIGHT + HINT_GAP
            + HINT_HEIGHT + CONTENT_PADDING;

    /** The duration of the entrance of the panel (milliseconds). */
    private static final float FADE_MS = 240.0F;

    /** The distance the panel travels while it arrives. */
    private static final float FADE_RISE = 6.0F;

    /** The input row of the panel. */
    private final PhiAccountField field;

    /** The scroll state of the list of the accounts. */
    private final PhiScrollState scrollState = new PhiScrollState();

    /**
     * The truncated names of the accounts, keyed by the name of the account (text shaping is not
     * free, so a name is shaped once).
     */
    private final Map<String, String> nameCache = new HashMap<String, String>();

    /** The hover amount of every row of the list. */
    private float[] rowHover = new float[0];

    /** The hover amount of the add button. */
    private float addHover;
    private float microsoftHover;
    private float authCopyHover;
    private float authOpenHover;
    private float authCancelHover;
    private float authRetryHover;
    private float authProgressShown;
    private float authProgressFrom;
    private float authProgressTarget;
    private EaseOutCubic authProgressAnimation;
    private String autoCopiedUserCode;

    /** Whether the panel is showing the Microsoft device-code page. */
    private boolean microsoftPage;

    /** Whether the current interactive login is a reauthentication of an existing account. */
    private boolean microsoftReauth;

    /** The translation key of the last failed action (null while there is none). */
    private String error;

    /** The moment the scene became the current one. */
    private long openedAt;

    /** The moment of the last frame (the hover ramps are time based). */
    private long lastFrame = System.currentTimeMillis();

    /** The number of accounts the cached state belongs to. */
    private int knownCount = -1;

    public AccountScene(GuiPhiTitleScreen parent) {
        super(parent);

        this.field = new PhiAccountField(0.0F, 0.0F, 100.0F, INPUT_HEIGHT);
        this.field.setChangeListener(new PhiAccountField.ChangeListener() {
            @Override
            public void onChanged(String text) {
                // A new input clears the message of the last failure.
                AccountScene.this.error = null;
            }
        });
        this.field.setSubmitListener(new PhiAccountField.SubmitListener() {
            @Override
            public void onSubmit(String text) {
                AccountScene.this.createAccount(text);
            }
        });
    }

    @Override
    public void initScene() {
        this.openedAt = System.currentTimeMillis();

        // The time base of the hover ramps starts at the opening of the panel: the scene is built
        // together with the screen, so without the reset the first frame would measure the whole
        // idle time as one delta and a row under the pointer would light up instantly instead of
        // fading in.
        this.lastFrame = this.openedAt;
        this.field.reset();

        // A forced setup opens the panel for exactly one purpose - the first name - so typing can
        // start without a click.
        if (this.parent.isAccountSetupRequired()) {
            this.field.focus();
        }

        // The name input needs the repeated key events for backspace and the return key.
        Keyboard.enableRepeatEvents(true);
    }

    @Override
    public void onSceneClosed() {
        PhiAccountManager manager = this.manager();
        if (manager != null && this.microsoftPage) {
            manager.cancelMicrosoftAuth();
        }
        Keyboard.enableRepeatEvents(false);

        // The scene starts clean the next time it is opened. The focus ramp is reset as well, so
        // a focus bar that was still fading out cannot survive into the next opening.
        this.field.reset();
        this.field.setText("");
        this.error = null;
        this.scrollState.reset();
        this.nameCache.clear();

        for (int i = 0; i < this.rowHover.length; i++) {
            this.rowHover[i] = 0.0F;
        }

        this.addHover = 0.0F;
        this.microsoftHover = 0.0F;
        this.microsoftHover = 0.0F;
        this.authCopyHover = 0.0F;
        this.authOpenHover = 0.0F;
        this.authCancelHover = 0.0F;
        this.authRetryHover = 0.0F;
        this.resetAuthProgress();
        this.autoCopiedUserCode = null;
        this.microsoftPage = false;
        this.microsoftReauth = false;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks, NanoVGManager nvg, float uiScale) {
        PhiAccountManager manager = this.manager();

        if (manager == null) {
            return;
        }

        if (this.microsoftPage) {
            PhiMicrosoftAuthState auth = manager.microsoftAuthState();
            if (auth.getPhase() == PhiMicrosoftAuthState.Phase.SUCCEEDED) {
                this.microsoftPage = false;
                this.microsoftReauth = false;
                PhiMicrosoftAuthError last = manager.lastMicrosoftError();
                this.error = last != null ? last.getKey() : null;
            } else if (auth.getPhase() == PhiMicrosoftAuthState.Phase.CANCELLED) {
                this.microsoftPage = false;
                this.microsoftReauth = false;
            } else {
                this.drawMicrosoftPage(nvg, manager, mouseX, mouseY, uiScale);
                return;
            }
        }

        List<PhiAccount> accounts = manager.accounts();
        this.syncList(accounts);

        float frameDelta = this.advance();
        float height = this.parent.getScaledHeight();

        // The panel arrives with a short fade and a small rise. The opacity is applied to every
        // color of the panel instead of the global alpha, so the fade of the title screen around
        // it stays untouched.
        float fade = this.fade();
        float rise = (1.0F - fade) * FADE_RISE;

        float panelLeft = this.panelLeft();
        float panelTop = this.panelTop(height) + rise;
        float panelWidth = this.panelWidth();
        float panelHeight = this.panelHeight();

        nvg.drawRoundedRect(panelLeft, panelTop, panelWidth, panelHeight, PANEL_RADIUS,
                PhiTheme.withAlpha(PhiTheme.level1(), PANEL_OPACITY * fade));

        float contentLeft = panelLeft + CONTENT_PADDING;
        float contentWidth = this.contentWidth();

        // The title.
        float titleTop = panelTop + CONTENT_PADDING;
        FittedText.draw(nvg, PhiI18n.get("title.account.title"), contentLeft,
                this.textTop(titleTop, TITLE_SIZE, TITLE_HEIGHT), contentWidth,
                PhiTheme.withAlpha(PhiTheme.textPrimary(), fade), TITLE_SIZE, Fonts.REGULAR);

        // The list of the accounts.
        float listTop = titleTop + TITLE_HEIGHT + TITLE_GAP;
        this.drawRows(nvg, manager, accounts, manager.current(), contentLeft, listTop, fade,
                mouseX, mouseY, frameDelta);

        // Microsoft sign-in entry, directly between the account list and the offline input.
        float microsoftTop = listTop + this.listHeight() + LIST_GAP;
        this.drawMicrosoftButton(nvg, manager, contentLeft, microsoftTop, contentWidth, fade,
                mouseX, mouseY, frameDelta);

        // The name input and the add button.
        float inputTop = microsoftTop + MICROSOFT_HEIGHT + LIST_GAP;
        float inputWidth = contentWidth - ADD_SIZE - ADD_GAP;
        this.field.setBounds(contentLeft, inputTop, inputWidth, INPUT_HEIGHT);
        this.field.setOpacity(fade);
        // The placeholder is resolved per frame, so a language switch cannot leave a stale hint.
        this.field.setPlaceholder(PhiI18n.get("title.account.name_hint"));
        this.field.draw(nvg);

        float addLeft = contentLeft + contentWidth - ADD_SIZE;
        boolean addHovered = this.contains(addLeft, inputTop, ADD_SIZE, ADD_SIZE, mouseX, mouseY);
        this.addHover = HoverTint.approach(this.addHover, addHovered, frameDelta);

        nvg.drawRoundedRect(addLeft, inputTop, ADD_SIZE, ADD_SIZE, INNER_RADIUS,
                PhiTheme.withAlpha(PhiTheme.level3(), fade));

        if (this.addHover > 0.0F) {
            nvg.drawRoundedRect(addLeft, inputTop, ADD_SIZE, ADD_SIZE, INNER_RADIUS,
                    PhiTheme.withAlpha(PhiTheme.level4(), this.addHover * fade));
        }

        PhiIcons.PLUS.draw(nvg, addLeft + ADD_SIZE * 0.5F, inputTop + ADD_SIZE * 0.5F, ADD_ICON_SIZE,
                PhiTheme.withAlpha(PhiTheme.textPrimary(), fade));

        // The hint line: the reason of the last failure, otherwise the standing note about the
        // offline accounts.
        float hintTop = inputTop + INPUT_HEIGHT + HINT_GAP;
        this.drawHint(nvg, manager, contentLeft, hintTop, contentWidth, fade);
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return false;
        }

        PhiAccountManager manager = this.manager();

        if (manager == null) {
            return false;
        }
        if (this.microsoftPage) {
            return this.mouseClickedMicrosoft(manager, mouseX, mouseY);
        }

        // The input row comes first: it is the only element that is always there.
        if (this.field.contains(mouseX, mouseY)) {
            this.field.mouseClicked(mouseX, mouseY, mouseButton);
            return true;
        }

        float contentLeft = this.panelLeft() + CONTENT_PADDING;
        float contentWidth = this.contentWidth();
        float panelTop = this.panelTop(this.parent.getScaledHeight());
        float listTop = this.listTop(panelTop);
        float microsoftTop = listTop + this.listHeight() + LIST_GAP;
        float inputTop = microsoftTop + MICROSOFT_HEIGHT + LIST_GAP;
        float addLeft = contentLeft + contentWidth - ADD_SIZE;

        if (this.contains(addLeft, inputTop, ADD_SIZE, ADD_SIZE, mouseX, mouseY)) {
            this.createAccount(this.field.getText());
            return true;
        }

        if (this.contains(contentLeft, microsoftTop, contentWidth, MICROSOFT_HEIGHT,
                mouseX, mouseY)) {
            this.startMicrosoftLogin(manager, false);
            return true;
        }

        List<PhiAccount> accounts = manager.accounts();
        this.syncList(accounts);

        float offset = this.scrollState.getOffset();

        for (int i = 0; i < accounts.size(); i++) {
            PhiAccount account = accounts.get(i);
            float rowTop = listTop + i * (ROW_HEIGHT + ROW_GAP) - offset;

            if (!this.contains(contentLeft, rowTop, contentWidth, ROW_HEIGHT, mouseX, mouseY)) {
                continue;
            }

            // The delete cross wins over the selection, so a delete never switches the identity
            // by accident.
            if (!account.equals(manager.current())
                    && this.containsDelete(contentLeft, contentWidth, rowTop, mouseX, mouseY)) {
                manager.delete(account);
                return true;
            }

            // A forced setup only accepts a new name: selecting a row would confirm an identity
            // that predates the requirement.
            if (this.parent.isAccountSetupRequired()) {
                return true;
            }

            if (account.equals(manager.current())
                    && account.type() == PhiAccountType.MICROSOFT) {
                if (manager.sessionState()
                        == PhiAccountManager.SessionState.MICROSOFT_RELOGIN_REQUIRED) {
                    this.startMicrosoftLogin(manager, true);
                } else if (manager.sessionState()
                        == PhiAccountManager.SessionState.MICROSOFT_TEMPORARY_FAILURE) {
                    manager.retryCurrentMicrosoft();
                }
                return true;
            }

            manager.select(account);
            return true;
        }

        // A click outside of the panel closes it. The panel is a scene of its own, so it is left
        // the same way the background picker is closed: with a click on the empty space. Such a
        // click never creates an account and never selects one - and it is swallowed while the
        // account setup is forced, because the panel is the only way forward then.
        if (this.parent.isAccountSetupRequired()) {
            return true;
        }

        MainTitleScene main = this.parent.getSceneByClass(MainTitleScene.class);

        if (main != null) {
            this.parent.setCurrentScene(main);
        }

        return true;
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        if (this.microsoftPage) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                this.cancelMicrosoftPage();
            }
            return true;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            // The focused input releases the keyboard first, the panel is only left when the
            // input is not focused anymore.
            if (this.field.isFocused()) {
                this.field.blur();
                return true;
            }

            // The forced setup cannot be escaped: the panel only closes once an account exists.
            if (this.parent.isAccountSetupRequired()) {
                return true;
            }

            MainTitleScene main = this.parent.getSceneByClass(MainTitleScene.class);

            if (main != null) {
                this.parent.setCurrentScene(main);
            }

            return true;
        }

        return this.field.keyTyped(typedChar, keyCode);
    }

    @Override
    public void onWheel(float notches, int mouseX, int mouseY) {
        if (this.microsoftPage) {
            return;
        }
        float listTop = this.listTop(this.panelTop(this.parent.getScaledHeight()));
        float panelLeft = this.panelLeft();

        if (mouseX < panelLeft || mouseX > panelLeft + this.panelWidth()
                || mouseY < listTop || mouseY > listTop + this.listHeight()) {
            return;
        }

        this.scrollState.wheelStep(notches * (ROW_HEIGHT + ROW_GAP));
    }

    /**
     * Draws the rows of the list of the accounts.
     *
     * @param nvg        the drawing context.
     * @param accounts   the accounts.
     * @param current    the current account.
     * @param rowLeft    the left edge of a row.
     * @param listTop    the top edge of the list.
     * @param fade       the opacity of the panel.
     * @param mouseX     the pointer x.
     * @param mouseY     the pointer y.
     * @param frameDelta the time since the last frame.
     */
    private void drawRows(NanoVGManager nvg, PhiAccountManager manager,
                          List<PhiAccount> accounts, PhiAccount current,
                          float rowLeft, float listTop, float fade, int mouseX, int mouseY,
                          float frameDelta) {
        float rowWidth = this.contentWidth();
        float offset = this.scrollState.getOffset();

        // The list is clipped to its band, so a partly scrolled row can never spill over the input
        // row or the rounded corners of the panel.
        nvg.save();
        nvg.intersectScissor(this.panelLeft(), listTop, this.panelWidth(), this.listHeight());

        for (int i = 0; i < accounts.size(); i++) {
            PhiAccount account = accounts.get(i);
            float rowTop = listTop + i * (ROW_HEIGHT + ROW_GAP) - offset;

            if (rowTop + ROW_HEIGHT < listTop || rowTop > listTop + this.listHeight()) {
                continue; // outside of the viewport
            }

            boolean hovered = this.contains(rowLeft, rowTop, rowWidth, ROW_HEIGHT, mouseX, mouseY);
            this.rowHover[i] = HoverTint.approach(this.rowHover[i], hovered, frameDelta);

            boolean isCurrent = account.equals(current);

            // The selection is a plain level difference; the interface never uses an outline.
            if (isCurrent) {
                nvg.drawRoundedRect(rowLeft, rowTop, rowWidth, ROW_HEIGHT, ROW_RADIUS,
                        PhiTheme.withAlpha(PhiTheme.level5(), fade));
            } else if (this.rowHover[i] > 0.0F) {
                nvg.drawRoundedRect(rowLeft, rowTop, rowWidth, ROW_HEIGHT, ROW_RADIUS,
                        PhiTheme.withAlpha(PhiTheme.level4(), this.rowHover[i] * fade));
            }

            int iconColor = isCurrent ? PhiTheme.textPrimary() : PhiTheme.textSecondary();

            float iconLeft = rowLeft + ICON_INSET;
            float iconTop = rowTop + (ROW_HEIGHT - ICON_SIZE) * 0.5F;
            float iconCenterX = iconLeft + ICON_SIZE * 0.5F;
            if (account.type() == PhiAccountType.OFFLINE) {
                PhiIcons.OFFLINE.draw(nvg, iconCenterX, rowTop + ROW_HEIGHT * 0.5F,
                        ICON_SIZE, PhiTheme.withAlpha(iconColor, fade));
            } else {
                this.drawMicrosoftHead(nvg, manager, account, iconLeft, iconTop, fade);
            }

            String statusKey = isCurrent && account.type() == PhiAccountType.MICROSOFT
                    ? this.microsoftShortStatusKey(manager.sessionState()) : null;
            float reserve = statusKey != null ? NAME_RESERVE_STATUS : NAME_RESERVE;

            // The name is truncated, so it never runs into the delete cross.
            String name = this.label(nvg, account, rowWidth, reserve);

            nvg.drawText(name, rowLeft + NAME_INSET,
                    this.textTop(rowTop, NAME_SIZE, ROW_HEIGHT),
                    PhiTheme.withAlpha(iconColor, fade), NAME_SIZE, Fonts.REGULAR);

            if (statusKey != null) {
                int statusColor = manager.sessionState()
                        == PhiAccountManager.SessionState.MICROSOFT_READY
                        ? PhiTheme.accent()
                        : manager.sessionState()
                        == PhiAccountManager.SessionState.MICROSOFT_RESTORING
                        ? PhiTheme.textSecondary() : PhiTheme.danger();
                String status = nvg.limitText(PhiI18n.get(statusKey), 8.5F, Fonts.REGULAR,
                        Math.max(0.0F, NAME_RESERVE_STATUS - 14.0F));
                nvg.drawTextAligned(status, rowLeft + rowWidth - DELETE_INSET,
                        rowTop + (ROW_HEIGHT - 8.5F) * 0.5F,
                        org.lwjgl.nanovg.NanoVG.NVG_ALIGN_RIGHT
                                | org.lwjgl.nanovg.NanoVG.NVG_ALIGN_TOP,
                        PhiTheme.withAlpha(statusColor, fade), 8.5F, Fonts.REGULAR);
            }

            if (!isCurrent && this.rowHover[i] > 0.5F) {
                this.drawDelete(nvg, rowLeft, rowWidth, rowTop, this.rowHover[i], mouseX, mouseY, fade);
            }
        }

        nvg.restore();
    }

    private void drawMicrosoftHead(NanoVGManager nvg, PhiAccountManager manager,
                                   PhiAccount account, float left, float top, float fade) {
        File cached = manager.skinHeadFile(account);
        if (cached != null) {
            int image = nvg.getFileImage(cached, SKIN_HEAD_IMAGE_EDGE);
            if (image != 0) {
                nvg.drawImage(image, left, top, ICON_SIZE, ICON_SIZE, fade);
                return;
            }
        }

        // A neutral head silhouette is the offline/loading fallback; Microsoft rows never show "M".
        nvg.drawRoundedRect(left, top, ICON_SIZE, ICON_SIZE, 3.0F,
                PhiTheme.withAlpha(PhiTheme.level4(), fade));
        int silhouette = PhiTheme.withAlpha(PhiTheme.textSecondary(), fade);
        float headSize = ICON_SIZE * 0.42F;
        nvg.drawRoundedRect(left + (ICON_SIZE - headSize) * 0.5F,
                top + ICON_SIZE * 0.14F, headSize, headSize, headSize * 0.25F, silhouette);
        nvg.drawRoundedRect(left + ICON_SIZE * 0.18F, top + ICON_SIZE * 0.66F,
                ICON_SIZE * 0.64F, ICON_SIZE * 0.20F, ICON_SIZE * 0.10F, silhouette);
    }

    /**
     * Draws the delete cross of a row. It only shows up while the row is hovered, so the list stays
     * quiet.
     *
     * @param nvg      the drawing context.
     * @param rowLeft  the left edge of the row.
     * @param rowWidth the width of the row.
     * @param rowTop   the top edge of the row.
     * @param hover    the hover progress of the row.
     * @param mouseX   the pointer x.
     * @param mouseY   the pointer y.
     * @param fade     the opacity of the panel.
     */
    private void drawDelete(NanoVGManager nvg, float rowLeft, float rowWidth, float rowTop, float hover,
                            int mouseX, int mouseY, float fade) {
        float alpha = Math.min(1.0F, (hover - 0.5F) * 2.0F) * fade;
        float crossX = rowLeft + rowWidth - DELETE_INSET;
        float crossY = rowTop + ROW_HEIGHT * 0.5F;
        boolean crossed = this.containsDelete(rowLeft, rowWidth, rowTop, mouseX, mouseY);

        PlaylistRowRenderer.drawCross(nvg, crossX, crossY, DELETE_SIZE * DELETE_CROSS_RATIO,
                PhiTheme.withAlpha(crossed ? PhiTheme.textPrimary() : PhiTheme.textSecondary(), alpha));
    }

    /**
     * Draws the hint line below the input row.
     *
     * @param nvg   the drawing context.
     * @param left  the left edge of the line.
     * @param top   the top edge of the line.
     * @param width the width of the line.
     * @param fade  the opacity of the panel.
     */
    private void drawHint(NanoVGManager nvg, PhiAccountManager manager, float left,
                          float top, float width, float fade) {
        boolean failed = this.error != null || manager.configErrorKey() != null;
        String key = this.parent.isAccountSetupRequired() ? HINT_SETUP_KEY
                : this.microsoftHintKey(manager);
        String text = this.error != null
                ? PhiI18n.get(this.error) + HINT_ERROR_SUFFIX
                : manager.configErrorKey() != null
                ? PhiI18n.get(manager.configErrorKey()) + HINT_ERROR_SUFFIX
                : PhiI18n.get(key);
        int color = failed ? PhiTheme.danger() : PhiTheme.textSecondary();

        FittedText.draw(nvg, text, left, this.textTop(top, HINT_SIZE, HINT_HEIGHT), width,
                PhiTheme.withAlpha(color, fade), HINT_SIZE, Fonts.REGULAR);
    }

    private String microsoftHintKey(PhiAccountManager manager) {
        PhiAccount current = manager.current();
        if (current != null && current.type() == PhiAccountType.MICROSOFT
                && manager.isApplied()) {
            if (manager.sessionState()
                    == PhiAccountManager.SessionState.MICROSOFT_RESTORING) {
                return "title.account.status.restoring";
            }
            if (manager.sessionState()
                    == PhiAccountManager.SessionState.MICROSOFT_RELOGIN_REQUIRED) {
                return "title.account.status.relogin_required";
            }
            if (manager.sessionState()
                    == PhiAccountManager.SessionState.MICROSOFT_TEMPORARY_FAILURE) {
                return "title.account.status.temporary_failure";
            }
            return manager.isCredentialPersistenceDegraded()
                    ? "title.account.credential_memory_only"
                    : "title.account.microsoft_ready";
        }
        return HINT_DEFAULT_KEY;
    }

    private void drawMicrosoftButton(NanoVGManager nvg, PhiAccountManager manager,
                                     float left, float top, float width, float fade,
                                     int mouseX, int mouseY, float frameDelta) {
        boolean hovered = this.contains(left, top, width, MICROSOFT_HEIGHT, mouseX, mouseY);
        this.microsoftHover = HoverTint.approach(this.microsoftHover, hovered, frameDelta);
        nvg.drawRoundedRect(left, top, width, MICROSOFT_HEIGHT, INNER_RADIUS,
                PhiTheme.withAlpha(PhiTheme.level3(), fade));
        if (this.microsoftHover > 0.0F) {
            nvg.drawRoundedRect(left, top, width, MICROSOFT_HEIGHT, INNER_RADIUS,
                    PhiTheme.withAlpha(PhiTheme.level4(), this.microsoftHover * fade));
        }
        String label = nvg.limitText(PhiI18n.get("title.account.microsoft_add"), 9.5F,
                Fonts.REGULAR, Math.max(0.0F, width - 16.0F));
        nvg.drawTextCentered(label, left + width * 0.5F,
                top + (MICROSOFT_HEIGHT - 9.5F) * 0.5F,
                PhiTheme.withAlpha(PhiTheme.textPrimary(), fade), 9.5F, Fonts.REGULAR);
    }

    private void drawMicrosoftPage(NanoVGManager nvg, PhiAccountManager manager,
                                   int mouseX, int mouseY, float uiScale) {
        PhiMicrosoftAuthState state = manager.microsoftAuthState();
        float frameDelta = this.advance();
        float height = this.parent.getScaledHeight();
        float fade = this.fade();
        float rise = (1.0F - fade) * FADE_RISE;
        float panelLeft = this.panelLeft();
        float panelTop = this.panelTopForHeight(height, AUTH_PANEL_HEIGHT) + rise;
        float panelWidth = this.panelWidth();
        float contentLeft = panelLeft + CONTENT_PADDING;
        float contentWidth = this.contentWidth();

        nvg.drawRoundedRect(panelLeft, panelTop, panelWidth, AUTH_PANEL_HEIGHT,
                PANEL_RADIUS, PhiTheme.withAlpha(PhiTheme.level1(),
                        PANEL_OPACITY * fade));

        float titleTop = panelTop + CONTENT_PADDING;
        FittedText.draw(nvg, PhiI18n.get("title.account.microsoft.title"), contentLeft,
                this.textTop(titleTop, TITLE_SIZE, TITLE_HEIGHT), contentWidth,
                PhiTheme.withAlpha(PhiTheme.textPrimary(), fade), TITLE_SIZE,
                Fonts.REGULAR);

        float phaseTop = titleTop + TITLE_HEIGHT + 6.0F;
        FittedText.draw(nvg, PhiI18n.get(this.microsoftPhaseKey(state.getPhase())),
                contentLeft, phaseTop, contentWidth,
                PhiTheme.withAlpha(PhiTheme.textSecondary(), fade), AUTH_PHASE_SIZE,
                Fonts.REGULAR);
        float progressTop = phaseTop + AUTH_PHASE_SIZE + AUTH_PROGRESS_GAP;
        this.drawAuthProgress(nvg, contentLeft, progressTop, contentWidth, fade,
                state.getPhase());
        float bodyTop = progressTop + AUTH_PROGRESS_HEIGHT + AUTH_BODY_GAP;

        float bottom = panelTop + AUTH_PANEL_HEIGHT - CONTENT_PADDING;
        float cancelTop = bottom - AUTH_BUTTON_HEIGHT;
        float retryTop = cancelTop - AUTH_BUTTON_HEIGHT - AUTH_BUTTON_GAP;
        float actionTop = retryTop;

        if (state.getPhase() == PhiMicrosoftAuthState.Phase.WAITING_FOR_USER) {
            this.copyDeviceCodeIfNeeded(state);
            float instructionTop = bodyTop;
            FittedText.draw(nvg, PhiI18n.get("title.account.microsoft.instructions"),
                    contentLeft, instructionTop, contentWidth,
                    PhiTheme.withAlpha(PhiTheme.textSecondary(), fade), 9.5F,
                    Fonts.REGULAR);
            FittedText.draw(nvg, state.getVerificationUri(), contentLeft,
                    instructionTop + 14.0F, contentWidth,
                    PhiTheme.withAlpha(PhiTheme.accent(), fade), 10.5F,
                    Fonts.REGULAR);
            String code = nvg.limitText(state.getUserCode(), 18.0F, Fonts.REGULAR,
                    Math.max(0.0F, contentWidth - 12.0F));
            nvg.drawTextCentered(code, contentLeft + contentWidth * 0.5F,
                    instructionTop + 32.0F,
                    PhiTheme.withAlpha(PhiTheme.textPrimary(), fade), 18.0F,
                    Fonts.REGULAR);

            float half = (contentWidth - AUTH_BUTTON_GAP) * 0.5F;
            boolean copyHover = this.contains(contentLeft, actionTop, half,
                    AUTH_BUTTON_HEIGHT, mouseX, mouseY);
            boolean openHover = this.contains(contentLeft + half + AUTH_BUTTON_GAP,
                    actionTop, half, AUTH_BUTTON_HEIGHT, mouseX, mouseY);
            boolean cancelHover = this.contains(contentLeft, cancelTop, contentWidth,
                    AUTH_BUTTON_HEIGHT, mouseX, mouseY);
            this.authCopyHover = HoverTint.approach(this.authCopyHover, copyHover,
                    frameDelta);
            this.authOpenHover = HoverTint.approach(this.authOpenHover, openHover,
                    frameDelta);
            this.authCancelHover = HoverTint.approach(this.authCancelHover, cancelHover,
                    frameDelta);
            this.authRetryHover = 0.0F;
            this.drawAuthButton(nvg, contentLeft, actionTop, half,
                    "title.account.microsoft.copy", this.authCopyHover, fade, false);
            this.drawAuthButton(nvg, contentLeft + half + AUTH_BUTTON_GAP, actionTop, half,
                    "title.account.microsoft.open_browser", this.authOpenHover, fade, false);
            this.drawAuthButton(nvg, contentLeft, cancelTop, contentWidth,
                    "title.account.microsoft.cancel", this.authCancelHover, fade, false);
            return;
        }

        if (state.getPhase() == PhiMicrosoftAuthState.Phase.FAILED) {
            this.drawMicrosoftError(nvg, this.microsoftErrorText(state.getError(),
                    state.getXerrCode()), contentLeft, bodyTop, contentWidth, fade);
            boolean retryHover = state.isRetryable()
                    && this.contains(contentLeft, retryTop, contentWidth,
                    AUTH_BUTTON_HEIGHT, mouseX, mouseY);
            boolean cancelHover = this.contains(contentLeft, cancelTop, contentWidth,
                    AUTH_BUTTON_HEIGHT, mouseX, mouseY);
            this.authRetryHover = HoverTint.approach(this.authRetryHover, retryHover,
                    frameDelta);
            this.authCancelHover = HoverTint.approach(this.authCancelHover, cancelHover,
                    frameDelta);
            if (state.isRetryable()) {
                this.drawAuthButton(nvg, contentLeft, retryTop, contentWidth,
                        "title.account.microsoft.retry", this.authRetryHover, fade, false);
            }
            this.drawAuthButton(nvg, contentLeft, cancelTop, contentWidth,
                    "title.account.microsoft.cancel", this.authCancelHover, fade, false);
            return;
        }

        FittedText.draw(nvg, PhiI18n.get("title.account.microsoft.working"), contentLeft,
                bodyTop, contentWidth,
                PhiTheme.withAlpha(PhiTheme.textSecondary(), fade), 9.5F, Fonts.REGULAR);
        boolean cancelHover = this.contains(contentLeft, cancelTop, contentWidth,
                AUTH_BUTTON_HEIGHT, mouseX, mouseY);
        this.authCancelHover = HoverTint.approach(this.authCancelHover, cancelHover,
                frameDelta);
        this.authCopyHover = 0.0F;
        this.authOpenHover = 0.0F;
        this.authRetryHover = 0.0F;
        this.drawAuthButton(nvg, contentLeft, cancelTop, contentWidth,
                "title.account.microsoft.cancel", this.authCancelHover, fade, false);
    }

    private void drawMicrosoftError(NanoVGManager nvg, String text, float left, float top,
                                    float width, float fade) {
        List<String> lines = PhiTextWrap.wrap(nvg, text, AUTH_ERROR_SIZE, Fonts.REGULAR, width);
        int color = PhiTheme.withAlpha(PhiTheme.danger(), fade);
        for (int lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
            nvg.drawText(lines.get(lineIndex), left,
                    top + lineIndex * AUTH_ERROR_LINE_HEIGHT, color,
                    AUTH_ERROR_SIZE, Fonts.REGULAR);
        }
    }

    private void drawAuthProgress(NanoVGManager nvg, float left, float top, float width,
                                  float fade, PhiMicrosoftAuthState.Phase phase) {
        float progress = this.updateAuthProgress(phase);
        float radius = AUTH_PROGRESS_HEIGHT * 0.5F;

        nvg.drawRoundedRect(left, top, width, AUTH_PROGRESS_HEIGHT, radius,
                PhiTheme.withAlpha(PhiTheme.level3(), fade));

        float filled = width * progress;
        if (filled > 0.01F) {
            int color = phase == PhiMicrosoftAuthState.Phase.FAILED
                    ? PhiTheme.danger() : PhiTheme.accent();
            nvg.drawRoundedRect(left, top, filled, AUTH_PROGRESS_HEIGHT,
                    Math.min(radius, filled * 0.5F), PhiTheme.withAlpha(color, fade));
        }
    }

    private float updateAuthProgress(PhiMicrosoftAuthState.Phase phase) {
        if (phase != PhiMicrosoftAuthState.Phase.FAILED
                && phase != PhiMicrosoftAuthState.Phase.CANCELLED) {
            float target = authProgressTarget(phase);
            if (target != this.authProgressTarget) {
                this.authProgressFrom = this.authProgressShown;
                this.authProgressTarget = target;
                this.authProgressAnimation =
                        new EaseOutCubic(AUTH_PROGRESS_DURATION_MS, 1.0D);
            }
        }

        if (this.authProgressAnimation == null) {
            return this.authProgressShown;
        }

        float eased = this.authProgressAnimation.getValueFloat();
        this.authProgressShown = this.authProgressFrom
                + (this.authProgressTarget - this.authProgressFrom) * eased;
        return this.authProgressShown;
    }

    private void resetAuthProgress() {
        this.authProgressShown = 0.0F;
        this.authProgressFrom = 0.0F;
        this.authProgressTarget = 0.0F;
        this.authProgressAnimation = null;
    }

    private static float authProgressTarget(PhiMicrosoftAuthState.Phase phase) {
        if (phase == PhiMicrosoftAuthState.Phase.RESTORING) {
            return 0.20F;
        }
        if (phase == PhiMicrosoftAuthState.Phase.REQUESTING_CODE) {
            return 0.08F;
        }
        if (phase == PhiMicrosoftAuthState.Phase.WAITING_FOR_USER) {
            return 0.24F;
        }
        if (phase == PhiMicrosoftAuthState.Phase.EXCHANGING_XBOX) {
            return 0.45F;
        }
        if (phase == PhiMicrosoftAuthState.Phase.EXCHANGING_XSTS) {
            return 0.60F;
        }
        if (phase == PhiMicrosoftAuthState.Phase.EXCHANGING_MINECRAFT) {
            return 0.74F;
        }
        if (phase == PhiMicrosoftAuthState.Phase.VERIFYING_ENTITLEMENT) {
            return 0.86F;
        }
        if (phase == PhiMicrosoftAuthState.Phase.LOADING_PROFILE) {
            return 0.95F;
        }
        if (phase == PhiMicrosoftAuthState.Phase.SUCCEEDED) {
            return 1.0F;
        }
        return 0.0F;
    }

    private void copyDeviceCodeIfNeeded(PhiMicrosoftAuthState state) {
        String code = state.getUserCode();
        if (code == null || code.isEmpty() || code.equals(this.autoCopiedUserCode)) {
            return;
        }

        this.autoCopiedUserCode = code;
        GameState.get().copy(code);
    }

    private void drawAuthButton(NanoVGManager nvg, float x, float y, float width,
                                String labelKey, float hover, float fade, boolean danger) {
        nvg.drawRoundedRect(x, y, width, AUTH_BUTTON_HEIGHT, INNER_RADIUS,
                PhiTheme.withAlpha(PhiTheme.level3(), fade));
        if (hover > 0.0F) {
            nvg.drawRoundedRect(x, y, width, AUTH_BUTTON_HEIGHT, INNER_RADIUS,
                    PhiTheme.withAlpha(PhiTheme.level4(), hover * fade));
        }
        String label = nvg.limitText(PhiI18n.get(labelKey), 9.5F, Fonts.REGULAR,
                Math.max(0.0F, width - 12.0F));
        int color = danger ? PhiTheme.danger() : PhiTheme.mix(
                PhiTheme.textSecondary(), PhiTheme.textPrimary(), hover);
        nvg.drawTextCentered(label, x + width * 0.5F,
                y + (AUTH_BUTTON_HEIGHT - 9.5F) * 0.5F,
                PhiTheme.withAlpha(color, fade), 9.5F, Fonts.REGULAR);
    }

    private boolean mouseClickedMicrosoft(PhiAccountManager manager, int mouseX, int mouseY) {
        PhiMicrosoftAuthState state = manager.microsoftAuthState();
        float height = this.parent.getScaledHeight();
        float panelLeft = this.panelLeft();
        float panelTop = this.panelTopForHeight(height, AUTH_PANEL_HEIGHT);
        float contentLeft = panelLeft + CONTENT_PADDING;
        float contentWidth = this.contentWidth();
        float bottom = panelTop + AUTH_PANEL_HEIGHT - CONTENT_PADDING;
        float cancelTop = bottom - AUTH_BUTTON_HEIGHT;
        float retryTop = cancelTop - AUTH_BUTTON_HEIGHT - AUTH_BUTTON_GAP;
        float actionTop = retryTop;

        if (state.getPhase() == PhiMicrosoftAuthState.Phase.WAITING_FOR_USER) {
            float half = (contentWidth - AUTH_BUTTON_GAP) * 0.5F;
            if (this.contains(contentLeft, actionTop, half, AUTH_BUTTON_HEIGHT,
                    mouseX, mouseY)) {
                GameState.get().copy(state.getUserCode());
                return true;
            }
            if (this.contains(contentLeft + half + AUTH_BUTTON_GAP, actionTop, half,
                    AUTH_BUTTON_HEIGHT, mouseX, mouseY)) {
                String code = state.getUserCode();
                if (code != null && !code.isEmpty()) {
                    GameState.get().copy(code);
                }
                if (org.dpdns.syscrashed.phiclient.management.account.microsoft
                        .PhiMicrosoftAuthConfig.isAllowedVerificationUri(
                        state.getVerificationUri())) {
                    UrlOpener.open(state.getVerificationUri());
                }
                return true;
            }
            if (this.contains(contentLeft, cancelTop, contentWidth, AUTH_BUTTON_HEIGHT,
                    mouseX, mouseY)) {
                this.cancelMicrosoftPage();
            }
            return true;
        }

        if (state.getPhase() == PhiMicrosoftAuthState.Phase.FAILED
                && state.isRetryable()
                && this.contains(contentLeft, retryTop, contentWidth, AUTH_BUTTON_HEIGHT,
                mouseX, mouseY)) {
            this.startMicrosoftLogin(manager, this.microsoftReauth);
            return true;
        }

        if (this.contains(contentLeft, cancelTop, contentWidth, AUTH_BUTTON_HEIGHT,
                mouseX, mouseY)) {
            this.cancelMicrosoftPage();
            return true;
        }

        float panelWidth = this.panelWidth();
        boolean insidePanel = mouseX >= panelLeft && mouseX <= panelLeft + panelWidth
                && mouseY >= panelTop && mouseY <= panelTop + AUTH_PANEL_HEIGHT;
        if (!insidePanel && !this.parent.isAccountSetupRequired()) {
            this.cancelMicrosoftPage();
            MainTitleScene main = this.parent.getSceneByClass(MainTitleScene.class);
            if (main != null) {
                this.parent.setCurrentScene(main);
            }
        }
        return true;
    }

    private void startMicrosoftLogin(PhiAccountManager manager, boolean reauth) {
        long attempt = reauth ? manager.beginMicrosoftReauth() : manager.beginMicrosoftLogin();
        if (attempt <= 0L) {
            this.error = PhiMicrosoftAuthError.NOT_CONFIGURED.getKey();
            return;
        }
        this.microsoftPage = true;
        this.microsoftReauth = reauth;
        this.error = null;
        this.authCopyHover = 0.0F;
        this.authOpenHover = 0.0F;
        this.authCancelHover = 0.0F;
        this.authRetryHover = 0.0F;
        this.resetAuthProgress();
        this.autoCopiedUserCode = null;
    }

    private void cancelMicrosoftPage() {
        PhiAccountManager manager = this.manager();
        if (manager != null) {
            manager.cancelMicrosoftAuth();
        }
        this.microsoftPage = false;
        this.microsoftReauth = false;
        this.autoCopiedUserCode = null;
    }

    private String microsoftShortStatusKey(PhiAccountManager.SessionState state) {
        if (state == PhiAccountManager.SessionState.MICROSOFT_READY) {
            return "title.account.microsoft_status.ready";
        }
        if (state == PhiAccountManager.SessionState.MICROSOFT_RESTORING) {
            return "title.account.microsoft_status.restoring";
        }
        if (state == PhiAccountManager.SessionState.MICROSOFT_TEMPORARY_FAILURE) {
            return "title.account.microsoft_status.retry";
        }
        return "title.account.microsoft_status.sign_in";
    }

    private String microsoftPhaseKey(PhiMicrosoftAuthState.Phase phase) {
        if (phase == PhiMicrosoftAuthState.Phase.WAITING_FOR_USER) {
            return "title.account.microsoft.phase.waiting";
        }
        if (phase == PhiMicrosoftAuthState.Phase.EXCHANGING_XBOX) {
            return "title.account.microsoft.phase.xbox";
        }
        if (phase == PhiMicrosoftAuthState.Phase.EXCHANGING_XSTS) {
            return "title.account.microsoft.phase.xsts";
        }
        if (phase == PhiMicrosoftAuthState.Phase.EXCHANGING_MINECRAFT) {
            return "title.account.microsoft.phase.minecraft";
        }
        if (phase == PhiMicrosoftAuthState.Phase.VERIFYING_ENTITLEMENT) {
            return "title.account.microsoft.phase.entitlement";
        }
        if (phase == PhiMicrosoftAuthState.Phase.LOADING_PROFILE) {
            return "title.account.microsoft.phase.profile";
        }
        if (phase == PhiMicrosoftAuthState.Phase.FAILED) {
            return "title.account.microsoft.phase.failed";
        }
        if (phase == PhiMicrosoftAuthState.Phase.RESTORING) {
            return "title.account.microsoft.phase.restoring";
        }
        return "title.account.microsoft.phase.requesting";
    }

    private String microsoftErrorText(PhiMicrosoftAuthError error, long xerr) {
        PhiMicrosoftAuthError safe = error != null
                ? error : PhiMicrosoftAuthError.INVALID_RESPONSE;
        if ((safe == PhiMicrosoftAuthError.XSTS_UNKNOWN
                || safe == PhiMicrosoftAuthError.XSTS_BANNED
                || safe == PhiMicrosoftAuthError.XSTS_PARENTAL
                || safe == PhiMicrosoftAuthError.XSTS_NO_XBOX
                || safe == PhiMicrosoftAuthError.XSTS_REGION
                || safe == PhiMicrosoftAuthError.XSTS_ADULT_VERIFICATION
                || safe == PhiMicrosoftAuthError.XSTS_CHILD_FAMILY)
                && xerr > 0L) {
            return PhiI18n.tr(safe.getKey(), Long.valueOf(xerr)) + HINT_ERROR_SUFFIX;
        }
        return PhiI18n.get(safe.getKey()) + HINT_ERROR_SUFFIX;
    }

    /**
     * Creates an account with the given name and switches to it. A rejected name is reported in the
     * hint line.
     *
     * @param rawName the requested name.
     */
    private void createAccount(String rawName) {
        PhiAccountManager manager = this.manager();

        if (manager == null) {
            return;
        }

        String failure = manager.create(rawName);

        if (failure != null) {
            this.error = failure;
            return;
        }

        this.error = null;
        this.field.setText("");
    }

    /**
     * @return the account manager of the client (null while it is not mounted yet).
     */
    private PhiAccountManager manager() {
        return PhiClient.getInstance().getService(PhiAccountManager.class);
    }

    /**
     * Keeps the cached state of the list in sync with the accounts: the hover states grow with the
     * list and the shaped names are dropped when an account disappears.
     *
     * @param accounts the accounts.
     */
    private void syncList(List<PhiAccount> accounts) {
        if (this.knownCount != accounts.size()) {
            this.knownCount = accounts.size();

            if (this.rowHover.length < accounts.size()) {
                float[] grown = new float[accounts.size()];
                System.arraycopy(this.rowHover, 0, grown, 0, this.rowHover.length);
                this.rowHover = grown;
            }

            this.nameCache.clear();
        }

        this.scrollState.setContentSize(
                accounts.isEmpty() ? 0.0F : accounts.size() * (ROW_HEIGHT + ROW_GAP) - ROW_GAP,
                this.listHeight());
    }

    /**
     * @return the truncated name of an account (shaped once and cached).
     */
    private String label(NanoVGManager nvg, PhiAccount account, float rowWidth,
                         float reserve) {
        String cacheKey = account.name() + "|" + reserve;
        String cached = this.nameCache.get(cacheKey);

        if (cached != null) {
            return cached;
        }

        float maxWidth = Math.max(0.0F, rowWidth - reserve - NAME_INSET);
        String label = nvg.limitText(account.name(), NAME_SIZE, Fonts.REGULAR, maxWidth);

        this.nameCache.put(cacheKey, label);
        return label;
    }

    /**
     * @return the left edge of the panel.
     */
    private float panelLeft() {
        return (this.parent.getScaledWidth() - this.panelWidth()) * 0.5F;
    }

    /**
     * @return the width of the panel: it never grows past {@link #PANEL_WIDTH} and it never reaches
     *         into the edge of the window.
     */
    private float panelWidth() {
        float available = this.parent.getScaledWidth() - PANEL_MARGIN * 2.0F;

        return Math.max(PANEL_MIN_WIDTH, Math.min(PANEL_WIDTH, available));
    }

    /**
     * @return the width of the content of the panel.
     */
    private float contentWidth() {
        return this.panelWidth() - CONTENT_PADDING * 2.0F;
    }

    /**
     * @return the number of rows that fit into the window.
     */
    private int visibleRows() {
        float available = this.parent.getScaledHeight()
                - PANEL_TOP_LIMIT - PANEL_BOTTOM_LIMIT - PANEL_CHROME;
        int rows = (int) Math.floor((available + ROW_GAP) / (ROW_HEIGHT + ROW_GAP));

        return Math.max(1, Math.min(MAX_VISIBLE_ROWS, rows));
    }

    /**
     * @return the height of the list of the accounts.
     */
    private float listHeight() {
        return this.visibleRows() * (ROW_HEIGHT + ROW_GAP) - ROW_GAP;
    }

    /**
     * @return the height of the panel.
     */
    private float panelHeight() {
        return PANEL_CHROME + this.listHeight();
    }

    /**
     * @param height the height of the window.
     * @return the top edge of the panel: centred, but never under the overlays of the title screen
     *         and never over the version line.
     */
    private float panelTop(float height) {
        return this.panelTopForHeight(height, this.panelHeight());
    }

    private float panelTopForHeight(float windowHeight, float panelHeight) {
        float centred = (windowHeight - panelHeight) * 0.5F;
        float lowest = windowHeight - PANEL_BOTTOM_LIMIT - panelHeight;
        float highest = PANEL_TOP_LIMIT;

        if (lowest < highest) {
            lowest = highest;
        }

        return Math.max(highest, Math.min(centred, lowest));
    }

    /**
     * @param panelTop the top edge of the panel.
     * @return the top edge of the list of the accounts.
     */
    private float listTop(float panelTop) {
        return panelTop + CONTENT_PADDING + TITLE_HEIGHT + TITLE_GAP;
    }

    /**
     * @param rowLeft  the left edge of the row.
     * @param rowWidth the width of the row.
     * @param rowTop   the top edge of the row.
     * @param mouseX   the pointer x.
     * @param mouseY   the pointer y.
     * @return true when the pointer rests on the delete cross of the row.
     */
    private boolean containsDelete(float rowLeft, float rowWidth, float rowTop, int mouseX, int mouseY) {
        float crossX = rowLeft + rowWidth - DELETE_INSET;
        float crossY = rowTop + ROW_HEIGHT * 0.5F;
        float half = DELETE_SIZE * 0.5F + DELETE_HIT_PADDING;

        return mouseX >= crossX - half && mouseX <= crossX + half
                && mouseY >= crossY - half && mouseY <= crossY + half;
    }

    /**
     * @return true when the pointer rests on the given rectangle.
     */
    private boolean contains(float x, float y, float width, float height, int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }

    /**
     * @param top    the top edge of the line of the text.
     * @param size   the size of the text.
     * @param height the height of the line.
     * @return the y of the text. NanoVG aligns a text to its top edge, so the text is centred in
     *         its line by its own height.
     */
    private static float textTop(float top, float size, float height) {
        return top + (height - size) * 0.5F;
    }

    /**
     * @return the opacity of the panel (0 = invisible, 1 = fully visible).
     */
    private float fade() {
        float progress = Math.min(1.0F, (System.currentTimeMillis() - this.openedAt) / FADE_MS);

        // Ease out cubic: the panel arrives quickly and settles gently.
        return 1.0F - (float) Math.pow(1.0D - progress, 3.0D);
    }

    /**
     * Advances the time based state of the scene.
     *
     * @return the time since the last frame (the hover ramps are time based).
     */
    private float advance() {
        long now = System.currentTimeMillis();
        float delta = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;

        this.scrollState.update(delta);
        return delta;
    }
}
