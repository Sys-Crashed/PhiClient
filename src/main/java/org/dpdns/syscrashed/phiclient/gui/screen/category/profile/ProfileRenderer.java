package org.dpdns.syscrashed.phiclient.gui.screen.category.profile;

import org.dpdns.syscrashed.phiclient.gui.component.PhiIconButton;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticCatalog;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticColorScheme;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticDefinition;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSelection;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiKeybindSetting;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileDiff;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileDocument;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileManager;
import org.lwjgl.nanovg.NanoVG;

/**
 * Draws the shared header, cards, rows and semantic diff entries of the Profile category (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category.profile}).
 */
public final class ProfileRenderer {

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
        layout.header().draw(nvg, PhiIcons.FOLDER, PhiTheme.accent(), titleKey,
                descriptionKey, subpage, backButton, mouseX, mouseY, partialTicks);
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
        drawDiffRow(nvg, layout.uiScale(), entry, rowX, rowY, layout.usableWidth(),
                layout.diffRowHeight(), layout.rowRadius());
    }

    /**
     * Draws one semantic diff row with explicit geometry.
     *
     * @param nvg       NanoVG manager.
     * @param scale     design scale.
     * @param entry     diff entry.
     * @param rowX      row bounding left.
     * @param rowY      row top.
     * @param rowWidth  row bounding width.
     * @param rowHeight row height.
     * @param radius    row corner radius.
     */
    public static void drawDiffRow(NanoVGManager nvg, float scale, PhiProfileDiff.Entry entry,
                                   float rowX, float rowY, float rowWidth, float rowHeight,
                                   float radius) {
        nvg.drawSkewRect(rowX, rowY, rowWidth, rowHeight, radius,
                PhiTheme.level3());
        float padding = 12.0F * scale;
        float contentLeft = PhiSkew.contentLeft(rowX, rowHeight, padding);
        float contentRight = PhiSkew.contentRight(rowX, rowWidth, padding);
        float fontSize = 12.5F * scale;
        String label = PhiI18n.get(entry.getLabelKey());
        if (entry.getOwnerKey() != null) {
            label = PhiI18n.tr("profile.diff.qualified_label",
                    PhiI18n.get(entry.getOwnerKey()), label);
        }
        if (entry.getChangeKey() != null) {
            label = PhiI18n.tr(entry.getChangeKey(), label);
        }
        String leftText = PhiI18n.tr("profile.diff.change", label,
                formatValue(entry, entry.getBefore()));
        String rightText = formatValue(entry, entry.getAfter());
        float contentWidth = Math.max(0.0F, contentRight - contentLeft);
        float arrowSize = Math.min(fontSize, rowHeight * 0.40F);
        float arrowGap = 6.0F * scale;
        float textLimit = Math.max(0.0F, contentWidth - arrowSize - arrowGap * 2.0F);
        float rightNatural = nvg.textWidth(rightText, fontSize, Fonts.REGULAR);
        float rightReserve = Math.min(rightNatural, textLimit * 0.45F);
        String leftFitted = nvg.limitText(leftText, fontSize, Fonts.REGULAR,
                Math.max(0.0F, textLimit - rightReserve));
        float leftWidth = nvg.textWidth(leftFitted, fontSize, Fonts.REGULAR);
        String rightFitted = nvg.limitText(rightText, fontSize, Fonts.REGULAR,
                Math.max(0.0F, textLimit - leftWidth));
        float textY = rowY + (rowHeight - fontSize) * 0.5F;
        float centerY = rowY + rowHeight * 0.5F;
        int color = PhiTheme.textPrimary();

        nvg.drawTextAligned(leftFitted, contentLeft, textY,
                NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_TOP,
                color, fontSize, Fonts.REGULAR);
        float arrowCenterX = contentLeft + leftWidth + arrowGap + arrowSize * 0.5F;
        PhiIcons.ARROW_RIGHT.draw(nvg, arrowCenterX, centerY, arrowSize, color);
        nvg.drawTextAligned(rightFitted, arrowCenterX + arrowSize * 0.5F + arrowGap, textY,
                NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_TOP,
                color, fontSize, Fonts.REGULAR);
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
        float bottomLeft = layout.contentLeftAt(top + height);
        drawMessageCard(nvg, bottomLeft, top, layout.usableWidth(), height,
                layout.rowRadius(), layout.uiScale(), title, message, danger);
    }

    /**
     * Draws a message card with explicit geometry.
     *
     * @param nvg     NanoVG manager.
     * @param x       card bounding left.
     * @param y       card top.
     * @param width   card width.
     * @param height  card height.
     * @param radius  card corner radius.
     * @param scale   design scale.
     * @param title   localized title.
     * @param message localized body text.
     * @param danger  whether the body uses the danger color.
     */
    public static void drawMessageCard(NanoVGManager nvg, float x, float y, float width,
                                       float height, float radius, float scale, String title,
                                       String message, boolean danger) {
        nvg.drawSkewRect(x, y, width, height, radius, PhiTheme.level3());
        float padding = 16.0F * scale;
        float contentLeft = PhiSkew.contentLeft(x, height, padding);
        float contentRight = PhiSkew.contentRight(x, width, padding);
        float widthText = Math.max(0.0F, contentRight - contentLeft);
        float titleSize = 15.0F * scale;
        float bodySize = 12.0F * scale;
        float gap = 4.0F * scale;
        boolean hasMessage = message != null && !message.isEmpty();
        float blockHeight = titleSize + (hasMessage ? gap + bodySize : 0.0F);
        float titleY = centeredTop(y, height, blockHeight);
        FittedText.draw(nvg, title, contentLeft, titleY, widthText,
                PhiTheme.textPrimary(), titleSize, Fonts.REGULAR);
        if (hasMessage) {
            FittedText.draw(nvg, message, contentLeft, titleY + titleSize + gap,
                    widthText, danger ? PhiTheme.danger() : PhiTheme.textSecondary(),
                    bodySize, Fonts.REGULAR);
        }
    }

    /**
     * @param entry semantic diff entry carrying optional choice-value localization.
     * @param raw   raw canonical value.
     * @return localized display value.
     */
    public static String formatValue(PhiProfileDiff.Entry entry, String raw) {
        if (entry == null) {
            return raw != null ? raw : "";
        }
        if (entry.getKind() == PhiProfileDiff.ValueKind.CHOICE
                && entry.getOptionKeyPrefix() != null && raw != null) {
            return PhiI18n.get(entry.getOptionKeyPrefix() + raw);
        }
        return formatValue(entry.getKind(), raw);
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
        if (kind == PhiProfileDiff.ValueKind.HORIZONTAL_ANCHOR) {
            return PhiI18n.get("hud.anchor.horizontal." + raw);
        }
        if (kind == PhiProfileDiff.ValueKind.VERTICAL_ANCHOR) {
            return PhiI18n.get("hud.anchor.vertical." + raw);
        }
        if (kind == PhiProfileDiff.ValueKind.COSMETIC) {
            if (PhiCosmeticSelection.NONE.equals(raw)) {
                return PhiI18n.get("cosmetics.none.name");
            }
            PhiCosmeticDefinition definition =
                    PhiCosmeticCatalog.builtIn().findById(raw);
            return definition != null
                    ? PhiI18n.get(definition.getNameKey()) : (raw != null ? raw : "");
        }
        if (kind == PhiProfileDiff.ValueKind.COSMETIC_COLOR) {
            PhiCosmeticColorScheme scheme = PhiCosmeticColorScheme.fromId(raw);
            String id = scheme != null ? scheme.getId() : (raw != null ? raw : "");
            return PhiI18n.get("setting.headphone.color.option." + id);
        }
        if (kind == PhiProfileDiff.ValueKind.KEYBIND) {
            return formatKeybind(raw);
        }
        return raw != null ? raw : "";
    }

    private static String formatKeybind(String raw) {
        if (raw == null) {
            return "";
        }
        try {
            int keyCode = Integer.parseInt(raw.trim());
            if (keyCode == PhiKeybindSetting.UNBOUND) {
                return PhiI18n.get("hud.keystroke.unbound");
            }
            String keyName = PhiKeybindSetting.keyNameFor(keyCode);
            return keyName.isEmpty() ? PhiI18n.get("hud.keystroke.unbound") : keyName;
        } catch (NumberFormatException exception) {
            return raw;
        }
    }
}
