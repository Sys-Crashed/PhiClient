package org.dpdns.syscrashed.phiclient.gui.screen.category.profile;

import org.dpdns.syscrashed.phiclient.gui.component.PhiIconButton;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileDiff;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileDocument;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileManager;

/**
 * Draws the shared header, cards, rows and semantic diff entries of the Profile category (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category.profile}).
 */
public final class ProfileRenderer {

    private static final float TITLE_SIZE = 17.0F;
    private static final float DESCRIPTION_SIZE = 11.5F;
    private static final float TITLE_GAP = 3.0F;
    private static final float ROW_PADDING = 14.0F;
    private static final float ROW_TITLE_SIZE = 15.0F;
    private static final float ROW_BODY_SIZE = 11.5F;

    private ProfileRenderer() {
    }

    /**
     * Centers one content block vertically inside a container and clamps an overflowing block to
     * the top edge.
     *
     * @param containerTop    top of the container.
     * @param containerHeight height of the container.
     * @param contentHeight   height of the centered block.
     * @return the top of the centered block.
     */
    public static float centeredTop(float containerTop, float containerHeight,
                                    float contentHeight) {
        return containerTop + Math.max(0.0F,
                (containerHeight - contentHeight) * 0.5F);
    }

    /**
     * Draws the category header and optional back button.
     *
     * @param nvg           NanoVG manager.
     * @param layout        Profile geometry.
     * @param titleKey      localized title key.
     * @param descriptionKey localized description key.
     * @param subpage       whether the back button is shown.
     * @param backButton    configured back button.
     * @param mouseX        pointer x.
     * @param mouseY        pointer y.
     * @param partialTicks  interpolation factor.
     */
    public static void drawHeader(NanoVGManager nvg, ProfileLayout layout, String titleKey,
                                  String descriptionKey, boolean subpage,
                                  PhiIconButton backButton, int mouseX, int mouseY,
                                  float partialTicks) {
        float scale = layout.uiScale();
        float titleSize = TITLE_SIZE * scale;
        float descriptionSize = DESCRIPTION_SIZE * scale;
        float totalHeight = titleSize + TITLE_GAP * scale + descriptionSize;
        float titleY = layout.headerY() + (layout.headerHeight() - totalHeight) * 0.5F;
        float descriptionY = titleY + titleSize + TITLE_GAP * scale;

        if (subpage && backButton != null) {
            backButton.draw(nvg, mouseX, mouseY, partialTicks);
        }

        float iconCenterX = subpage ? layout.headerIconCenterXSubpage()
                : layout.headerIconCenterXHome();
        PhiIcons.FOLDER.draw(nvg, iconCenterX, layout.headerIconCenterY(),
                layout.headerIconSize(), PhiTheme.accent());

        float textX = subpage ? layout.headerTextXSubpage() : layout.headerTextXHome();
        float textWidth = subpage ? layout.headerTextWidthSubpage()
                : layout.headerTextWidthHome();
        FittedText.draw(nvg, PhiI18n.get(titleKey), textX, titleY, textWidth,
                PhiTheme.textPrimary(), titleSize, Fonts.REGULAR);
        FittedText.draw(nvg, PhiI18n.get(descriptionKey), textX, descriptionY, textWidth,
                PhiTheme.textSecondary(), descriptionSize, Fonts.REGULAR);
    }

    /**
     * Draws one Profile card background and text. The category draws the row buttons on top.
     *
     * @param nvg           NanoVG manager.
     * @param layout        geometry.
     * @param document      Profile document.
     * @param status        Active/Modified status.
     * @param rowX          row left.
     * @param rowY          row top.
     * @param textRight     right edge reserved for the text column.
     * @param mouseX        pointer x.
     * @param mouseY        pointer y.
     */
    public static void drawProfileRow(NanoVGManager nvg, ProfileLayout layout,
                                      PhiProfileDocument document,
                                      PhiProfileManager.ProfileStatus status,
                                      float rowX, float rowY, float textRight,
                                      int mouseX, int mouseY) {
        float scale = layout.uiScale();
        float height = layout.rowHeight();
        nvg.drawSkewRect(rowX, rowY, layout.usableWidth(), height, layout.rowRadius(),
                PhiTheme.level3());

        float padding = ROW_PADDING * scale;
        float contentLeft = PhiSkew.contentLeft(rowX, height, padding);
        float fontSize = ROW_TITLE_SIZE * scale;
        float bodySize = ROW_BODY_SIZE * scale;
        float textGap = 4.0F * scale;
        float blockHeight = fontSize + textGap + bodySize;
        float titleY = centeredTop(rowY, height, blockHeight);
        float bodyY = titleY + fontSize + textGap;

        String statusKey = status == PhiProfileManager.ProfileStatus.ACTIVE
                ? "profile.status.active"
                : status == PhiProfileManager.ProfileStatus.MODIFIED
                ? "profile.status.modified" : null;
        float statusWidth = statusKey != null
                ? nvg.textWidth(PhiI18n.get(statusKey), bodySize, Fonts.REGULAR) : 0.0F;
        float titleRight = Math.max(contentLeft,
                textRight - (statusKey != null ? statusWidth + padding * 0.7F : 0.0F));

        FittedText.draw(nvg, document.getManifest().getName(), contentLeft, titleY,
                Math.max(0.0F, titleRight - contentLeft), PhiTheme.textPrimary(),
                fontSize, Fonts.REGULAR);

        if (statusKey != null) {
            int statusColor = status == PhiProfileManager.ProfileStatus.ACTIVE
                    ? PhiTheme.accent() : PhiTheme.textSecondary();
            float statusY = titleY + (fontSize - bodySize) * 0.5F;
            nvg.drawTextAligned(PhiI18n.get(statusKey), textRight, statusY,
                    org.lwjgl.nanovg.NanoVG.NVG_ALIGN_RIGHT
                            | org.lwjgl.nanovg.NanoVG.NVG_ALIGN_TOP,
                    statusColor, bodySize, Fonts.REGULAR);
        }

        String description = document.getManifest().getDescription();
        String body = description != null && !description.isEmpty()
                ? description : document.getManifest().getProfileId();
        FittedText.draw(nvg, body, contentLeft, bodyY,
                Math.max(0.0F, textRight - contentLeft), PhiTheme.textSecondary(),
                bodySize, Fonts.REGULAR);
    }

    /**
     * Draws one semantic diff row.
     *
     * @param nvg    NanoVG manager.
     * @param layout geometry.
     * @param entry  diff entry.
     * @param rowX   row left.
     * @param rowY   row top.
     */
    public static void drawDiffRow(NanoVGManager nvg, ProfileLayout layout,
                                   PhiProfileDiff.Entry entry, float rowX, float rowY) {
        float scale = layout.uiScale();
        float height = layout.diffRowHeight();
        nvg.drawSkewRect(rowX, rowY, layout.usableWidth(), height, layout.rowRadius(),
                PhiTheme.level3());
        float padding = 12.0F * scale;
        float contentLeft = PhiSkew.contentLeft(rowX, height, padding);
        float contentRight = PhiSkew.contentRight(rowX, layout.usableWidth(), padding);
        float fontSize = 12.5F * scale;
        String text = formatDiffEntry(entry);
        FittedText.draw(nvg, text, contentLeft, rowY + (height - fontSize) * 0.5F,
                Math.max(0.0F, contentRight - contentLeft), PhiTheme.textPrimary(),
                fontSize, Fonts.REGULAR);
    }

    /**
     * Draws one invalid-file row discovered by the library scan.
     *
     * @param nvg      NanoVG manager.
     * @param layout   geometry.
     * @param fileName invalid file name.
     * @param error    validation error.
     * @param rowX     row left.
     * @param rowY     row top.
     */
    public static void drawIssueRow(NanoVGManager nvg, ProfileLayout layout, String fileName,
                                    String errorKey, float rowX, float rowY) {
        float scale = layout.uiScale();
        float height = layout.issueHeight();
        nvg.drawSkewRect(rowX, rowY, layout.usableWidth(), height, layout.rowRadius(),
                PhiTheme.level3());
        float padding = 12.0F * scale;
        float contentLeft = PhiSkew.contentLeft(rowX, height, padding);
        float contentRight = PhiSkew.contentRight(rowX, layout.usableWidth(), padding);
        float width = Math.max(0.0F, contentRight - contentLeft);
        float titleSize = 12.0F * scale;
        float bodySize = 10.5F * scale;
        float gap = 2.0F * scale;
        float blockHeight = titleSize + gap + bodySize;
        float titleY = centeredTop(rowY, height, blockHeight);
        FittedText.draw(nvg, fileName, contentLeft, titleY, width,
                PhiTheme.textPrimary(), titleSize, Fonts.REGULAR);
        FittedText.draw(nvg, PhiI18n.get(errorKey), contentLeft,
                titleY + titleSize + gap, width,
                PhiTheme.danger(), bodySize, Fonts.REGULAR);
    }

    /**
     * Draws a simple message card used by importing, confirmation and result pages.
     *
     * @param nvg     NanoVG manager.
     * @param layout  geometry.
     * @param top     card top.
     * @param height  card height.
     * @param title   localized title.
     * @param message localized body text.
     * @param danger  whether the body uses the danger color.
     */
    public static void drawMessageCard(NanoVGManager nvg, ProfileLayout layout,
                                       float top, float height, String title, String message,
                                       boolean danger) {
        float scale = layout.uiScale();
        float left = layout.contentLeftAt(top + height);
        float width = layout.usableWidth();
        nvg.drawSkewRect(left - PhiSkew.offset(height), top, width, height,
                layout.rowRadius(), PhiTheme.level3());
        float padding = 16.0F * scale;
        float contentLeft = PhiSkew.contentLeft(left - PhiSkew.offset(height), height, padding);
        float contentRight = PhiSkew.contentRight(left - PhiSkew.offset(height), width, padding);
        float widthText = Math.max(0.0F, contentRight - contentLeft);
        float titleSize = 15.0F * scale;
        float bodySize = 12.0F * scale;
        float gap = 4.0F * scale;
        boolean hasMessage = message != null && !message.isEmpty();
        float blockHeight = titleSize + (hasMessage ? gap + bodySize : 0.0F);
        float titleY = centeredTop(top, height, blockHeight);
        FittedText.draw(nvg, title, contentLeft, titleY, widthText,
                PhiTheme.textPrimary(), titleSize, Fonts.REGULAR);
        if (hasMessage) {
            FittedText.draw(nvg, message, contentLeft, titleY + titleSize + gap,
                    widthText, danger ? PhiTheme.danger() : PhiTheme.textSecondary(),
                    bodySize, Fonts.REGULAR);
        }
    }

    /**
     * Draws a static text field used only while an outgoing form page slides away.
     *
     * @param nvg         NanoVG manager.
     * @param layout      Profile geometry.
     * @param x           bounding left.
     * @param y           bounding top.
     * @param width       bounding width.
     * @param height      bounding height.
     * @param text        current text.
     * @param placeholder placeholder text.
     */
    public static void drawStaticField(NanoVGManager nvg, ProfileLayout layout,
                                       float x, float y, float width, float height,
                                       String text, String placeholder) {
        nvg.drawSkewRect(x, y, width, height, height * 0.34F, PhiTheme.level3());
        float padding = height * 0.28F;
        float contentLeft = PhiSkew.contentLeft(x, height, padding);
        float contentRight = PhiSkew.contentRight(x, width, padding);
        float fontSize = Math.min(13.0F * layout.uiScale(), height * 0.46F);
        boolean empty = text == null || text.isEmpty();
        String display = empty ? placeholder : text;
        FittedText.draw(nvg, display, contentLeft, y + (height - fontSize) * 0.5F,
                Math.max(0.0F, contentRight - contentLeft),
                empty ? PhiTheme.textSecondary() : PhiTheme.textPrimary(),
                fontSize, Fonts.REGULAR);
    }

    /**
     * @param entry semantic diff entry.
     * @return localized single-line description of the change.
     */
    public static String formatDiffEntry(PhiProfileDiff.Entry entry) {
        String label = PhiI18n.get(entry.getLabelKey());
        if (entry.getChangeKey() != null) {
            label = PhiI18n.tr(entry.getChangeKey(), label);
        }
        String before = formatValue(entry.getKind(), entry.getBefore());
        String after = formatValue(entry.getKind(), entry.getAfter());
        return PhiI18n.tr("profile.diff.change", label, before, after);
    }

    /**
     * @param kind semantic value kind.
     * @param raw  raw canonical value.
     * @return localized display value.
     */
    public static String formatValue(PhiProfileDiff.ValueKind kind, String raw) {
        if (kind == PhiProfileDiff.ValueKind.BOOLEAN) {
            return PhiI18n.get("true".equals(raw) ? "profile.value.on" : "profile.value.off");
        }
        if (kind == PhiProfileDiff.ValueKind.THEME) {
            return PhiI18n.get("theme." + raw);
        }
        if (kind == PhiProfileDiff.ValueKind.LANGUAGE) {
            return PhiI18n.get("language." + raw.toLowerCase(java.util.Locale.ROOT));
        }
        return raw != null ? raw : "";
    }
}
