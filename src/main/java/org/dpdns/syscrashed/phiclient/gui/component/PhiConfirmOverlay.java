package org.dpdns.syscrashed.phiclient.gui.component;

import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.gui.util.PhiTextWrap;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.lwjgl.input.Keyboard;

/**
 * The generic confirmation overlay of the interface
 * (package {@code org.dpdns.syscrashed.phiclient.gui.component}).
 *
 * <p>It asks the user to confirm an action that cannot be undone, or presents a single-action
 * notice. The panel follows the global parallelogram shape, the title and the message share one
 * content column and the buttons sit at the bottom right of the panel. A destructive action paints
 * its confirm button in the danger color of the theme.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #show(String, String, String, boolean)} - fills the panel with a new question.</li>
 *   <li>{@link #show(String, String, String, String, boolean)} - fills the panel with a custom
 *       cancel label.</li>
 *   <li>{@link #showNotice(String, String, String)} - fills the panel with a single-action
 *       notice.</li>
 *   <li>{@link #setListener(Listener)} - the callbacks of the confirm and the cancel button.</li>
 * </ul>
 */
public class PhiConfirmOverlay extends PhiComponent {

    /** The actions of the confirmation panel. */
    public interface Listener {

        /** The action was confirmed. */
        void onConfirm();

        /** The action was cancelled. */
        void onCancel();
    }

    private float uiScale;

    private Listener listener;

    private String title = "";

    private String message = "";

    private String confirmLabel = "";

    private String cancelLabel = "";

    private boolean dangerous;

    private boolean singleAction;

    private final PhiSheen cancelSheen = new PhiSheen();
    private final PhiSheen confirmSheen = new PhiSheen();
    private float cancelHover;
    private float confirmHover;
    private long lastFrame = System.currentTimeMillis();

    /** Geometry of the last frame (the hit tests reuse it). */
    private float buttonY;
    private float buttonHeight;
    private float confirmX;
    private float confirmWidth;
    private float cancelX;
    private float cancelWidth;

    /** Geometry supplied by the owner; the draw pass may expand the panel height for wrapped text. */
    private float configuredX;
    private float configuredY;
    private float configuredHeight;

    /**
     * @param x       the left x of the bounding box.
     * @param y       the top y of the bounding box.
     * @param width   the width of the bounding box.
     * @param height  the height of the bounding box.
     * @param uiScale the design scale factor of the interface.
     */
    public PhiConfirmOverlay(float x, float y, float width, float height, float uiScale) {
        super(x, y, width, height);
        this.uiScale = uiScale;
        this.configuredX = x;
        this.configuredY = y;
        this.configuredHeight = height;
    }

    /**
     * @param listener the action callback.
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * Reconfigures the panel for the current Hub geometry.
     *
     * @param x       the left x of the bounding box.
     * @param y       the top y of the bounding box.
     * @param width   the width of the bounding box.
     * @param height  the height of the bounding box.
     * @param uiScale the design scale factor of the interface.
     */
    public void configure(float x, float y, float width, float height, float uiScale) {
        setX(x);
        setY(y);
        setWidth(width);
        setHeight(height);
        this.uiScale = uiScale;
        this.configuredX = x;
        this.configuredY = y;
        this.configuredHeight = height;
    }

    /**
     * Copies the visible content and action state from another confirmation overlay. This lets the
     * outgoing dialog keep its content while a replacement dialog enters at the same time.
     *
     * @param source the overlay whose content should be copied.
     */
    public void copyContentFrom(PhiConfirmOverlay source) {
        if (source == null || source == this) {
            return;
        }
        this.title = source.title;
        this.message = source.message;
        this.confirmLabel = source.confirmLabel;
        this.cancelLabel = source.cancelLabel;
        this.dangerous = source.dangerous;
        this.singleAction = source.singleAction;
    }

    /**
     * Fills the panel with a new question.
     *
     * @param title        the headline of the question.
     * @param message      the explanation below the headline.
     * @param confirmLabel the label of the confirm button.
     * @param dangerous    true if the action destroys something (the confirm button turns red).
     */
    public void show(String title, String message, String confirmLabel, boolean dangerous) {
        show(title, message, confirmLabel, PhiI18n.get("music.confirm.no"), dangerous);
    }

    /**
     * Fills the panel with a new question and a custom cancel label.
     *
     * @param title        the headline of the question.
     * @param message      the explanation below the headline.
     * @param confirmLabel the label of the confirm button.
     * @param cancelLabel  the label of the cancel button.
     * @param dangerous    true if the action destroys something.
     */
    public void show(String title, String message, String confirmLabel, String cancelLabel,
                     boolean dangerous) {
        this.title = title != null ? title : "";
        this.message = message != null ? message : "";
        this.confirmLabel = confirmLabel != null ? confirmLabel : "";
        this.cancelLabel = cancelLabel != null ? cancelLabel : "";
        this.dangerous = dangerous;
        this.singleAction = false;
    }

    /**
     * Fills the panel with a single-action notice.
     *
     * @param title        the headline of the notice.
     * @param message      the explanation below the headline.
     * @param confirmLabel the label of the confirmation button.
     */
    public void showNotice(String title, String message, String confirmLabel) {
        this.title = title != null ? title : "";
        this.message = message != null ? message : "";
        this.confirmLabel = confirmLabel != null ? confirmLabel : "";
        this.cancelLabel = "";
        this.dangerous = false;
        this.singleAction = true;
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        float radius = PhiMetrics.CORNER_RADIUS * this.uiScale;
        float padding = 16.0F * this.uiScale;
        float titleSize = PhiMetrics.FONT_TITLE * this.uiScale;
        float bodySize = PhiMetrics.FONT_BODY * this.uiScale;
        float titleLineHeight = titleSize * 1.18F;
        float bodyLineHeight = bodySize * 1.30F;
        float textGap = 3.0F * this.uiScale;
        float topPadding = padding * 0.9F;
        float bottomPadding = padding * 0.8F;
        this.buttonHeight = 26.0F * this.uiScale;

        float panelHeight = this.configuredHeight;
        List<String> titleLines = PhiTextWrap.wrap(nvg, this.title, titleSize, Fonts.REGULAR,
                contentWidth(padding, panelHeight));
        List<String> messageLines = PhiTextWrap.wrap(nvg, this.message, bodySize, Fonts.REGULAR,
                contentWidth(padding, panelHeight));
        for (int pass = 0; pass < 8; pass++) {
            float titleBlock = titleLines.size() * titleLineHeight;
            float messageBlock = messageLines.size() * bodyLineHeight;
            float gap = titleBlock > 0.0F && messageBlock > 0.0F ? textGap : 0.0F;
            float required = topPadding + titleBlock + gap + messageBlock
                    + padding * 0.55F + this.buttonHeight + bottomPadding;
            float nextHeight = Math.max(this.configuredHeight, required);
            if (Math.abs(nextHeight - panelHeight) < 0.01F) {
                break;
            }
            panelHeight = nextHeight;
            float width = contentWidth(padding, panelHeight);
            titleLines = PhiTextWrap.wrap(nvg, this.title, titleSize, Fonts.REGULAR, width);
            messageLines = PhiTextWrap.wrap(nvg, this.message, bodySize, Fonts.REGULAR, width);
        }

        this.height = panelHeight;
        this.x = this.configuredX
                - (PhiSkew.offset(panelHeight) - PhiSkew.offset(this.configuredHeight)) * 0.5F;
        this.y = this.configuredY - (panelHeight - this.configuredHeight) * 0.5F;
        float contentLeft = PhiSkew.contentLeft(this.x, this.height, padding);
        float contentRight = PhiSkew.contentRight(this.x, this.width, padding);
        float contentWidth = Math.max(0.0F, contentRight - contentLeft);
        titleLines = PhiTextWrap.wrap(nvg, this.title, titleSize, Fonts.REGULAR, contentWidth);
        messageLines = PhiTextWrap.wrap(nvg, this.message, bodySize, Fonts.REGULAR, contentWidth);

        nvg.drawSkewRect(this.x, this.y, this.width, this.height, radius, PhiTheme.level2());

        float textY = this.y + topPadding;
        for (String line : titleLines) {
            FittedText.draw(nvg, line, contentLeft, textY, contentWidth,
                    PhiTheme.textPrimary(), titleSize, Fonts.REGULAR);
            textY += titleLineHeight;
        }
        if (!titleLines.isEmpty() && !messageLines.isEmpty()) {
            textY += textGap;
        }
        for (String line : messageLines) {
            FittedText.draw(nvg, line, contentLeft, textY, contentWidth,
                    PhiTheme.textSecondary(), bodySize, Fonts.REGULAR);
            textY += bodyLineHeight;
        }

        // The buttons at the bottom right: cancel first, confirm last.
        this.buttonY = this.y + this.height - bottomPadding - this.buttonHeight;

        float labelWidth = nvg.textWidth(this.confirmLabel, bodySize, Fonts.REGULAR) + padding * 1.4F
                + PhiSkew.offset(this.buttonHeight);
        this.confirmWidth = labelWidth;
        this.confirmX = contentRight - this.confirmWidth;

        if (!this.singleAction) {
            this.cancelWidth = nvg.textWidth(this.cancelLabel, bodySize, Fonts.REGULAR)
                    + padding * 1.4F + PhiSkew.offset(this.buttonHeight);
            this.cancelX = this.confirmX - this.cancelWidth - padding * 0.5F;
        } else {
            this.cancelWidth = 0.0F;
            this.cancelX = this.confirmX;
        }

        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;
        boolean cancelHovered = !this.singleAction
                && PhiSkew.contains(mouseX, mouseY, this.cancelX, this.buttonY,
                this.cancelWidth, this.buttonHeight);
        boolean confirmHovered = PhiSkew.contains(mouseX, mouseY, this.confirmX, this.buttonY,
                this.confirmWidth, this.buttonHeight);
        this.cancelHover = approach(this.cancelHover, cancelHovered, deltaMs);
        this.confirmHover = approach(this.confirmHover, confirmHovered, deltaMs);
        this.cancelSheen.update(cancelHovered);
        this.confirmSheen.update(confirmHovered);

        float buttonRadius = PhiMetrics.NAV_ITEM_RADIUS * this.uiScale;
        if (!this.singleAction) {
            nvg.drawSkewRect(this.cancelX, this.buttonY, this.cancelWidth, this.buttonHeight,
                    buttonRadius, PhiTheme.mix(PhiTheme.level3(), PhiTheme.level4(), this.cancelHover));
            this.cancelSheen.drawSkew(nvg, this.cancelX, this.buttonY, this.cancelWidth,
                    this.buttonHeight, buttonRadius, this.cancelHover, PhiTheme.sheen());
            nvg.drawText(this.cancelLabel,
                    PhiSkew.contentLeft(this.cancelX, this.buttonHeight, padding * 0.7F),
                    this.buttonY + (this.buttonHeight - bodySize) * 0.5F,
                    PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), this.cancelHover),
                    bodySize, Fonts.REGULAR);
        }

        int confirmBase = this.dangerous ? PhiTheme.level3() : PhiTheme.level4();
        int confirmHoveredColor = this.dangerous ? PhiTheme.level4() : PhiTheme.level5();
        nvg.drawSkewRect(this.confirmX, this.buttonY, this.confirmWidth, this.buttonHeight,
                buttonRadius, PhiTheme.mix(confirmBase, confirmHoveredColor, this.confirmHover));
        this.confirmSheen.drawSkew(nvg, this.confirmX, this.buttonY, this.confirmWidth, this.buttonHeight,
                buttonRadius, this.confirmHover, PhiTheme.sheen());
        nvg.drawText(this.confirmLabel, PhiSkew.contentLeft(this.confirmX, this.buttonHeight, padding * 0.7F),
                this.buttonY + (this.buttonHeight - bodySize) * 0.5F,
                this.dangerous ? PhiTheme.danger() : PhiTheme.accent(), bodySize, Fonts.REGULAR);
    }

    private float contentWidth(float padding, float panelHeight) {
        float left = PhiSkew.contentLeft(this.x, panelHeight, padding);
        float right = PhiSkew.contentRight(this.x, this.width, padding);
        return Math.max(0.0F, right - left);
    }

    /**
     * Moves a button hover amount toward its target (120 ms in, 300 ms out).
     */
    private static float approach(float current, boolean hovered, float deltaMs) {
        return hovered
                ? Math.min(1.0F, current + deltaMs / 120.0F)
                : Math.max(0.0F, current - deltaMs / 300.0F);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || this.listener == null) {
            return;
        }

        if (!isInside(mouseX, mouseY)) {
            this.listener.onCancel();
            return;
        }

        // The button hit test matches the hover test (PhiSkew.contains), so the pointer and the
        // highlight always agree.
        if (PhiSkew.contains(mouseX, mouseY, this.confirmX, this.buttonY, this.confirmWidth, this.buttonHeight)) {
            this.confirmSheen.restart();
            this.listener.onConfirm();
            return;
        }
        if (!this.singleAction && PhiSkew.contains(mouseX, mouseY, this.cancelX, this.buttonY,
                this.cancelWidth, this.buttonHeight)) {
            this.cancelSheen.restart();
            this.listener.onCancel();
            return;
        }
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        if (this.listener == null) {
            return;
        }

        if (keyCode == Keyboard.KEY_RETURN) {
            this.listener.onConfirm();
        } else if (keyCode == Keyboard.KEY_ESCAPE) {
            this.listener.onCancel();
        }
    }
}
