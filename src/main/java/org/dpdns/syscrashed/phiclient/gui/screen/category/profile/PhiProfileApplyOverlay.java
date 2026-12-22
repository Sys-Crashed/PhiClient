package org.dpdns.syscrashed.phiclient.gui.screen.category.profile;

import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiTextWrap;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiScrollState;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileDiff;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfilePlan;
import org.lwjgl.input.Keyboard;

/**
 * The modal apply-confirmation overlay
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.profile}).
 *
 * <p>The dialog keeps the Profile list visible behind the semantic diff preview, scrolls long
 * change lists inside the panel, and delegates the final apply or cancel action to the category.</p>
 */
public final class PhiProfileApplyOverlay extends PhiComponent {

    /** Receives the apply-confirmation actions. */
    public interface Listener {

        /** Applies the plan currently shown in the dialog. */
        void onConfirm();

        /** Cancels the apply operation without changing the current configuration. */
        void onCancel();
    }

    private static final float PADDING = 16.0F;
    private static final float TITLE_SIZE = 17.0F;
    private static final float BODY_SIZE = 11.5F;
    private static final float COUNT_SIZE = 11.0F;
    private static final float COUNT_HEIGHT = 16.0F;
    private static final float ROW_PADDING = 12.0F;
    private static final float BUTTON_HEIGHT = 28.0F;
    private static final float APPLY_WIDTH = 82.0F;
    private static final float CANCEL_WIDTH = 76.0F;
    private static final float BUTTON_GAP = 8.0F;

    private final ProfileButton applyButton =
            new ProfileButton(0.0F, 0.0F, 0.0F, 0.0F, 1.0F,
                    "profile.action.apply", ProfileButton.Style.PRIMARY);
    private final ProfileButton cancelButton =
            new ProfileButton(0.0F, 0.0F, 0.0F, 0.0F, 1.0F,
                    "profile.action.cancel", ProfileButton.Style.SECONDARY);
    private final PhiScrollState scroll = new PhiScrollState();

    private Listener listener;
    private PhiProfilePlan plan;
    private float uiScale = 1.0F;
    private float contentLeft;
    private float contentRight;
    private float listTop;
    private float listHeight;
    private float listClipX;
    private float listHitX;
    private float diffRowHeight;
    private float diffRowGap;
    private float diffRowRadius;
    private float buttonY;

    /** Creates an empty apply-confirmation overlay. */
    public PhiProfileApplyOverlay() {
        super(0.0F, 0.0F, 0.0F, 0.0F);
        this.applyButton.setListener(new ProfileButton.Listener() {
            @Override
            public void onClicked() {
                if (PhiProfileApplyOverlay.this.listener != null) {
                    PhiProfileApplyOverlay.this.listener.onConfirm();
                }
            }
        });
        this.cancelButton.setListener(new ProfileButton.Listener() {
            @Override
            public void onClicked() {
                if (PhiProfileApplyOverlay.this.listener != null) {
                    PhiProfileApplyOverlay.this.listener.onCancel();
                }
            }
        });
    }

    /**
     * @param listener the confirmation callback.
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * Reconfigures the dialog for the current Hub geometry.
     *
     * @param x       left x of the dialog.
     * @param y       top y of the dialog.
     * @param width   dialog width.
     * @param height  dialog height.
     * @param uiScale design scale factor.
     */
    public void configure(float x, float y, float width, float height, float uiScale) {
        setX(x);
        setY(y);
        setWidth(width);
        setHeight(height);
        this.uiScale = uiScale;
    }

    /**
     * Displays a prepared plan and resets the diff viewport.
     *
     * @param plan plan prepared for application.
     */
    public void show(PhiProfilePlan plan) {
        this.plan = plan;
        this.scroll.reset();
    }

    /**
     * Advances the diff viewport's inertial scrolling.
     *
     * @param deltaMs elapsed frame time.
     */
    public void advance(float deltaMs) {
        this.scroll.update(deltaMs);
    }

    /** @return the plan currently displayed, or {@code null} when the dialog is empty. */
    public PhiProfilePlan getPlan() {
        return this.plan;
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        if (this.plan == null) {
            return;
        }
        this.layout(nvg);
        float scale = this.uiScale;
        float padding = PADDING * scale;
        float titleSize = TITLE_SIZE * scale;
        float bodySize = BODY_SIZE * scale;
        float titleY = this.y + padding * 0.9F;
        float titleLineHeight = titleSize * 1.18F;
        float summaryY = titleY + titleLineHeight + 3.0F * scale;
        float bodyLineHeight = bodySize * 1.30F;
        float contentWidth = Math.max(0.0F, this.contentRight - this.contentLeft);

        nvg.drawSkewRect(this.x, this.y, this.width, this.height,
                PhiMetrics.CORNER_RADIUS * scale, PhiTheme.level2());
        FittedText.draw(nvg, PhiI18n.get("profile.apply.title"), this.contentLeft, titleY,
                contentWidth, PhiTheme.textPrimary(), titleSize, Fonts.REGULAR);

        List<String> summaryLines = PhiTextWrap.wrap(nvg,
                PhiI18n.get("profile.apply.summary"), bodySize, Fonts.REGULAR, contentWidth);
        float lineY = summaryY;
        for (String line : summaryLines) {
            FittedText.draw(nvg, line, this.contentLeft, lineY, contentWidth,
                    PhiTheme.textSecondary(), bodySize, Fonts.REGULAR);
            lineY += bodyLineHeight;
        }

        float countSize = COUNT_SIZE * scale;
        float countY = summaryY + Math.max(bodyLineHeight,
                summaryLines.size() * bodyLineHeight) + 2.0F * scale;
        FittedText.draw(nvg, summaryText(this.plan), this.contentLeft,
                countY + (COUNT_HEIGHT * scale - countSize) * 0.5F, contentWidth,
                PhiTheme.textSecondary(), countSize, Fonts.REGULAR);

        this.drawDiffList(nvg);
        this.applyButton.draw(nvg, mouseX, mouseY, partialTicks);
        this.cancelButton.draw(nvg, mouseX, mouseY, partialTicks);
    }

    private void drawDiffList(NanoVGManager nvg) {
        if (this.listHeight <= 0.0F) {
            return;
        }
        List<PhiProfileDiff.Entry> entries = this.plan.getDiff().getEntries();
        float scale = this.uiScale;
        if (entries.isEmpty()) {
            float cardHeight = Math.min(68.0F * scale, this.listHeight);
            float cardTop = ProfileRenderer.centeredTop(this.listTop, this.listHeight, cardHeight);
            float cardX = this.contentLeft - PhiSkew.offset(cardHeight);
            ProfileRenderer.drawMessageCard(nvg, cardX, cardTop,
                    Math.max(0.0F, this.contentRight - this.contentLeft), cardHeight,
                    this.diffRowRadius, scale, PhiI18n.get("profile.apply.no_changes"),
                    PhiI18n.get("profile.apply.no_changes_desc"), false);
            return;
        }

        NvgScope.pushSkewed(nvg, this.listClipX, this.listTop);
        nvg.intersectScissor(0.0F, 0.0F, this.width, this.listHeight);
        NvgScope.popSkewed(nvg, this.listClipX, this.listTop);

        float padding = PADDING * scale;
        float rowPadding = ROW_PADDING * scale;
        float rowMargin = padding - rowPadding;
        float rowWidth = Math.max(0.0F, this.width - rowMargin * 2.0F);
        float stride = this.diffRowHeight + this.diffRowGap;
        float offset = this.scroll.getOffset();
        for (int index = 0; index < entries.size(); index++) {
            float rowY = this.listTop + index * stride - offset;
            if (rowY + this.diffRowHeight < this.listTop
                    || rowY > this.listTop + this.listHeight) {
                continue;
            }
            float rowX = this.diffRowX(rowY);
            ProfileRenderer.drawDiffRow(nvg, scale, entries.get(index), rowX, rowY,
                    rowWidth, this.diffRowHeight, this.diffRowRadius);
        }
        NvgScope.pop(nvg);
    }

    private float diffRowX(float rowY) {
        float rowMargin = (PADDING - ROW_PADDING) * this.uiScale;
        return PhiSkew.leftEdgeAt(this.x, this.y, this.height, rowY)
                + rowMargin - PhiSkew.offset(this.diffRowHeight);
    }

    private void layout(NanoVGManager nvg) {
        float scale = this.uiScale;
        float padding = PADDING * scale;
        float titleSize = TITLE_SIZE * scale;
        float bodySize = BODY_SIZE * scale;
        float titleLineHeight = titleSize * 1.18F;
        float bodyLineHeight = bodySize * 1.30F;
        float contentWidth = Math.max(0.0F, this.width - PhiSkew.offset(this.height)
                - padding * 2.0F);
        this.contentLeft = PhiSkew.contentLeft(this.x, this.height, padding);
        this.contentRight = this.contentLeft + contentWidth;

        float titleY = this.y + padding * 0.9F;
        List<String> summaryLines = PhiTextWrap.wrap(nvg,
                PhiI18n.get("profile.apply.summary"), bodySize, Fonts.REGULAR, contentWidth);
        float summaryHeight = Math.max(bodyLineHeight, summaryLines.size() * bodyLineHeight);
        float listTop = titleY + titleLineHeight + 3.0F * scale + summaryHeight
                + 2.0F * scale + COUNT_HEIGHT * scale + 4.0F * scale;
        float buttonHeight = BUTTON_HEIGHT * scale;
        this.buttonY = this.y + this.height - padding * 0.8F - buttonHeight;
        this.listTop = listTop;
        this.listHeight = Math.max(0.0F, this.buttonY - 8.0F * scale - this.listTop);
        this.diffRowHeight = 38.0F * scale;
        this.diffRowGap = 5.0F * scale;
        this.diffRowRadius = PhiMetrics.NAV_ITEM_RADIUS * scale;
        this.listClipX = PhiSkew.leftEdgeAt(this.x, this.y, this.height, this.listTop);
        this.listHitX = this.listClipX - PhiSkew.offset(this.listHeight);

        float stride = this.diffRowHeight + this.diffRowGap;
        List<PhiProfileDiff.Entry> entries = this.plan.getDiff().getEntries();
        this.scroll.setContentSize(entries.isEmpty() ? 0.0F
                : entries.size() * stride - this.diffRowGap, this.listHeight);

        float gap = BUTTON_GAP * scale;
        float applyWidth = APPLY_WIDTH * scale;
        float cancelWidth = CANCEL_WIDTH * scale;
        this.applyButton.configure(this.contentRight - applyWidth, this.buttonY,
                applyWidth, buttonHeight, scale);
        this.cancelButton.configure(
                this.contentRight - applyWidth - gap - cancelWidth,
                this.buttonY, cancelWidth, buttonHeight, scale);
    }

    /**
     * @param notches wheel notches.
     * @param mouseX  pointer x.
     * @param mouseY  pointer y.
     * @return whether the wheel event was consumed by the diff list.
     */
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        if (this.plan == null || this.listHeight <= 0.0F
                || !PhiSkew.contains(mouseX, mouseY, this.listHitX, this.listTop,
                this.width, this.listHeight)) {
            return false;
        }
        this.scroll.wheelStep(notches * (this.diffRowHeight + this.diffRowGap));
        return true;
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return;
        }
        if (!isInside(mouseX, mouseY)) {
            if (this.listener != null) {
                this.listener.onCancel();
            }
            return;
        }
        this.applyButton.mouseClicked(mouseX, mouseY, mouseButton);
        this.cancelButton.mouseClicked(mouseX, mouseY, mouseButton);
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

    private static String summaryText(PhiProfilePlan plan) {
        int defaults = 0;
        for (String note : plan.getNotes()) {
            if (note.startsWith("default_")) {
                defaults++;
            }
        }
        return PhiI18n.tr("profile.diff.summary",
                Integer.valueOf(plan.getDiff().getEntries().size()),
                Integer.valueOf(plan.getIgnored().size()),
                Integer.valueOf(plan.getPreserved().size()),
                Integer.valueOf(defaults));
    }
}
