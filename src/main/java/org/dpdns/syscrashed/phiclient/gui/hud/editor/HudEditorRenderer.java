package org.dpdns.syscrashed.phiclient.gui.hud.editor;

import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.component.PhiToggle;
import org.dpdns.syscrashed.phiclient.gui.hud.PhiHudRenderContext;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiSheen;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudShape;
import org.lwjgl.nanovg.NanoVG;

/**
 * Renderer of the HUD editor
 * (package {@code org.dpdns.syscrashed.phiclient.gui.hud.editor}).
 *
 * <p>The view draws the compact editor chrome directly over the screen that {@code GuiHudEditor}
 * has already blurred. The enabled HUD elements use the same shared renderers as the in-game
 * overlay and keep their real viewport coordinates, with selection feedback, centre guides, snap
 * guides and the empty state layered above them.</p>
 */
public final class HudEditorRenderer {

    private static final float PANEL_PADDING = 12.0F;
    private static final float TITLE_SIZE = 19.0F;
    private static final float DESCRIPTION_SIZE = 12.5F;
    private static final float CONTROL_TEXT_SIZE = 11.5F;
    private static final float HINT_SIZE = 11.0F;
    private static final float LABEL_SIZE = 10.5F;

    private final PhiSheen resetSheen = new PhiSheen();
    private final PhiSheen emptyActionSheen = new PhiSheen();

    /**
     * Draws the complete HUD editor page.
     *
     * @param nvg          the active NanoVG facade.
     * @param controller   the editor state controller.
     * @param mouseX       the pointer x.
     * @param mouseY       the pointer y.
     * @param partialTicks the render interpolation value.
     */
    public void draw(NanoVGManager nvg, HudEditorController controller, int mouseX, int mouseY,
            float partialTicks) {
        if (nvg == null || controller == null) {
            return;
        }

        HudEditorLayout geometry = controller.getGeometry();
        List<HudEditorController.Item> items = controller.getVisibleItems();
        if (geometry.viewportWidth() <= 0.0F || geometry.viewportHeight() <= 0.0F) {
            return;
        }

        if (items.isEmpty()) {
            drawEmptyState(nvg, geometry, mouseX, mouseY);
            return;
        }

        drawEditingSurface(nvg, geometry, controller, items);
        drawInfoBar(nvg, geometry, controller, mouseX, mouseY, partialTicks);
        drawFooter(nvg, geometry);
    }

    private void drawInfoBar(NanoVGManager nvg, HudEditorLayout geometry,
            HudEditorController controller, int mouseX, int mouseY, float partialTicks) {
        float scale = geometry.uiScale();
        nvg.drawSkewRect(geometry.infoX(), geometry.infoY(), geometry.infoWidth(),
                geometry.infoHeight(), geometry.barRadius(), PhiTheme.level3());

        HudEditorController.Item selected = controller.getSelectedItem();
        String selectedText = selected != null
                ? PhiI18n.tr("hud.editor.selected",
                        PhiI18n.get(selected.module.getNameKey()))
                : PhiI18n.get("hud.editor.no_selection");
        float bodySize = PhiMetrics.FONT_BODY * scale;

        FittedText.draw(nvg, selectedText, geometry.selectedTextX(), geometry.selectedTextY(),
                geometry.selectedTextWidth(),
                selected != null ? PhiTheme.textPrimary() : PhiTheme.textSecondary(),
                bodySize, Fonts.REGULAR);

        if (selected != null && selected.placement != null) {
            String scaleText = PhiI18n.tr("hud.editor.scale",
                    Integer.valueOf(Math.round(selected.placement.getScale() * 100.0F)));
            FittedText.draw(nvg, scaleText, geometry.scaleTextX(), geometry.scaleTextY(),
                    geometry.scaleTextWidth(), PhiTheme.textPrimary(), bodySize, Fonts.REGULAR);
        }

        FittedText.draw(nvg, PhiI18n.get("hud.editor.snap"), geometry.snapLabelX(),
                geometry.snapLabelY(), geometry.snapLabelWidth(), PhiTheme.textSecondary(),
                bodySize, Fonts.REGULAR);

        PhiToggle snapToggle = controller.getSnapToggle();
        snapToggle.draw(nvg, mouseX, mouseY, partialTicks);
        drawResetButton(nvg, geometry, selected, mouseX, mouseY);
    }

    private void drawResetButton(NanoVGManager nvg, HudEditorLayout geometry,
            HudEditorController.Item selected, int mouseX, int mouseY) {
        if (geometry.resetWidth() <= 0.0F || geometry.resetHeight() <= 0.0F) {
            return;
        }

        boolean hovered = selected != null && geometry.containsReset(mouseX, mouseY);
        float hoverAmount = hovered ? 1.0F : 0.0F;
        this.resetSheen.update(hovered);

        int background = PhiTheme.mix(PhiTheme.level4(), PhiTheme.level5(), hoverAmount);
        float radius = PhiMetrics.NAV_ITEM_RADIUS * geometry.uiScale();
        nvg.drawSkewRect(geometry.resetX(), geometry.resetY(), geometry.resetWidth(),
                geometry.resetHeight(), radius, background);
        this.resetSheen.drawSkew(nvg, geometry.resetX(), geometry.resetY(),
                geometry.resetWidth(), geometry.resetHeight(), radius, hoverAmount,
                PhiTheme.sheen());

        float scale = geometry.uiScale();
        float padding = geometry.resetHeight() * 0.28F;
        float contentLeft = PhiSkew.contentLeft(geometry.resetX(), geometry.resetHeight(),
                padding);
        float contentRight = PhiSkew.contentRight(geometry.resetX(), geometry.resetWidth(),
                padding);
        float iconSize = geometry.resetHeight() * 0.46F;
        float iconCenterX = contentLeft + iconSize * 0.5F;
        float centerY = geometry.resetY() + geometry.resetHeight() * 0.5F;
        int iconColor = selected != null
                ? PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.accent(), hoverAmount)
                : PhiTheme.textSecondary();
        PhiIcons.RESET.draw(nvg, iconCenterX, centerY, iconSize, iconColor);

        float textSize = CONTROL_TEXT_SIZE * scale;
        float textX = iconCenterX + iconSize * 0.5F + 6.0F * scale;
        int textColor = selected != null
                ? PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), hoverAmount)
                : PhiTheme.textSecondary();
        FittedText.draw(nvg, PhiI18n.get("hud.editor.reset"), textX,
                geometry.resetY() + (geometry.resetHeight() - textSize) * 0.5F,
                Math.max(0.0F, contentRight - textX), textColor, textSize, Fonts.REGULAR);
    }

    private void drawEditingSurface(NanoVGManager nvg, HudEditorLayout geometry,
            HudEditorController controller, List<HudEditorController.Item> items) {
        // Soar keeps the blurred game visible and marks the viewport centre, so alignment remains
        // readable without putting the editor back inside a framed preview canvas.
        drawCentreGuides(nvg, geometry);

        PhiHudRenderContext context = new PhiHudRenderContext(
                controller.areCornersRounded(), true);
        for (HudEditorController.Item item : items) {
            if (item.placement == null || item.renderer == null) {
                continue;
            }
            boolean saved = false;
            try {
                nvg.save();
                saved = true;
                item.renderer.draw(nvg, item.x, item.y, item.width, item.height,
                        item.effectiveScale, context);
            } catch (Throwable failure) {
                controller.reportRendererFailure(item.id, failure);
            } finally {
                if (saved) {
                    try {
                        nvg.restore();
                    } catch (Throwable failure) {
                        controller.reportRendererFailure(item.id, failure);
                    }
                }
            }
        }

        if (controller.isDragging()) {
            drawGuides(nvg, geometry, controller);
        }

        HudEditorController.Item selected = controller.getSelectedItem();
        if (selected != null) {
            drawSelection(nvg, geometry, selected);
        }
    }

    private static void drawCentreGuides(NanoVGManager nvg, HudEditorLayout geometry) {
        int color = PhiTheme.withAlpha(PhiTheme.textSecondary(), 0.22F);
        float thickness = Math.max(1.0F, geometry.uiScale() * 1.2F);
        float centerX = geometry.viewportWidth() * 0.5F;
        float centerY = geometry.viewportHeight() * 0.5F;
        nvg.drawLine(centerX, 0.0F, centerX, geometry.viewportHeight(), color, thickness);
        nvg.drawLine(0.0F, centerY, geometry.viewportWidth(), centerY, color, thickness);
    }

    private static void drawGuides(NanoVGManager nvg, HudEditorLayout geometry,
            HudEditorController controller) {
        float thickness = Math.max(1.0F, 1.2F * geometry.uiScale());
        int color = PhiTheme.withAlpha(PhiTheme.accent(), 0.85F);
        if (controller.hasGuideX()) {
            float x = controller.getGuideX();
            nvg.drawLine(x, 0.0F, x, geometry.canvasHeight(), color, thickness);
        }
        if (controller.hasGuideY()) {
            float y = controller.getGuideY();
            nvg.drawLine(0.0F, y, geometry.canvasWidth(), y, color, thickness);
        }
    }

    private static void drawSelection(NanoVGManager nvg, HudEditorLayout geometry,
            HudEditorController.Item item) {
        float scale = geometry.uiScale();
        float lineWidth = Math.max(1.0F, 1.5F * scale);
        float radius = Math.max(1.0F, 5.0F * scale);
        int color = PhiTheme.accent();

        if (item.entry.getShape() == PhiHudShape.SKEWED) {
            float shapeWidth = Math.max(0.0F, item.width - PhiSkew.offset(item.height));
            NvgScope.pushShape(nvg, item.x, item.y, item.height);
            try {
                nvg.drawRoundedRectOutline(0.0F, 0.0F, shapeWidth, item.height, radius,
                        lineWidth, color);
            } finally {
                NvgScope.pop(nvg);
            }
        } else {
            nvg.drawRoundedRectOutline(item.x, item.y, item.width, item.height, radius,
                    lineWidth, color);
        }

        drawSelectionLabel(nvg, geometry, item);
    }

    private static void drawSelectionLabel(NanoVGManager nvg, HudEditorLayout geometry,
            HudEditorController.Item item) {
        String text = PhiI18n.get(item.module.getNameKey());
        float scale = geometry.uiScale();
        float fontSize = LABEL_SIZE * scale;
        float padding = 6.0F * scale;
        float textWidth = nvg.textWidth(text, fontSize, Fonts.REGULAR);
        float tagHeight = fontSize + 5.0F * scale;
        float skewOffset = PhiSkew.offset(tagHeight);
        float boundingWidth = textWidth + padding * 2.0F + skewOffset;
        float shapeWidth = Math.max(0.0F, boundingWidth - skewOffset);
        float margin = 2.0F * scale;

        float tagX = item.x + item.width * 0.5F - boundingWidth * 0.5F;
        float tagY = item.y - tagHeight - 3.0F * scale;
        if (tagY < margin) {
            tagY = item.y + item.height + 3.0F * scale;
        }

        float maxX = Math.max(margin, geometry.canvasWidth() - boundingWidth - margin);
        float maxY = Math.max(margin, geometry.canvasHeight() - tagHeight - margin);
        tagX = Math.max(margin, Math.min(maxX, tagX));
        tagY = Math.max(margin, Math.min(maxY, tagY));

        nvg.drawSkewRect(tagX, tagY, shapeWidth, tagHeight, tagHeight * 0.35F,
                PhiTheme.accent());
        float contentLeft = PhiSkew.contentLeft(tagX, tagHeight, padding);
        float textY = tagY + (tagHeight - fontSize) * 0.5F;
        nvg.drawText(text, contentLeft, textY, PhiTheme.level0(), fontSize, Fonts.REGULAR);
    }

    private void drawFooter(NanoVGManager nvg, HudEditorLayout geometry) {
        nvg.drawSkewRect(geometry.footerX(), geometry.footerY(), geometry.footerWidth(),
                geometry.footerHeight(), geometry.barRadius(), PhiTheme.level2());
        FittedText.draw(nvg, PhiI18n.get("hud.editor.hint"), geometry.footerTextX(),
                geometry.footerTextY(), geometry.footerTextWidth(), PhiTheme.textSecondary(),
                HINT_SIZE * geometry.uiScale(), Fonts.REGULAR);
    }

    private void drawEmptyState(NanoVGManager nvg, HudEditorLayout geometry,
            int mouseX, int mouseY) {
        float scale = geometry.uiScale();
        nvg.drawSkewRect(geometry.emptyX(), geometry.emptyY(), geometry.emptyWidth(),
                geometry.emptyHeight(), geometry.panelRadius(), PhiTheme.level2());

        float padding = PANEL_PADDING * scale;
        float safeLeft = PhiSkew.contentLeft(geometry.emptyX(), geometry.emptyHeight(), padding);
        float safeRight = PhiSkew.contentRight(geometry.emptyX(), geometry.emptyWidth(), padding);
        float textWidth = Math.max(0.0F, safeRight - safeLeft);
        float centerX = geometry.emptyContentCenterX();

        FittedText.drawAligned(nvg, PhiI18n.get("hud.editor.empty.title"), centerX,
                geometry.emptyTitleY(), textWidth,
                NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_TOP,
                PhiTheme.textPrimary(), TITLE_SIZE * scale, Fonts.REGULAR);
        FittedText.drawAligned(nvg, PhiI18n.get("hud.editor.empty.description"), centerX,
                geometry.emptyDescriptionY(), textWidth,
                NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_TOP,
                PhiTheme.textSecondary(), DESCRIPTION_SIZE * scale, Fonts.REGULAR);

        drawEmptyAction(nvg, geometry, mouseX, mouseY);
    }

    private void drawEmptyAction(NanoVGManager nvg, HudEditorLayout geometry,
            int mouseX, int mouseY) {
        if (geometry.emptyActionWidth() <= 0.0F || geometry.emptyActionHeight() <= 0.0F) {
            return;
        }

        boolean hovered = geometry.containsEmptyAction(mouseX, mouseY);
        float hoverAmount = hovered ? 1.0F : 0.0F;
        this.emptyActionSheen.update(hovered);
        int background = PhiTheme.mix(PhiTheme.level4(), PhiTheme.level5(), hoverAmount);
        float radius = PhiMetrics.NAV_ITEM_RADIUS * geometry.uiScale();

        nvg.drawSkewRect(geometry.emptyActionX(), geometry.emptyActionY(),
                geometry.emptyActionWidth(), geometry.emptyActionHeight(), radius, background);
        this.emptyActionSheen.drawSkew(nvg, geometry.emptyActionX(), geometry.emptyActionY(),
                geometry.emptyActionWidth(), geometry.emptyActionHeight(), radius, hoverAmount,
                PhiTheme.sheen());

        float scale = geometry.uiScale();
        float padding = geometry.emptyActionHeight() * 0.28F;
        float contentLeft = PhiSkew.contentLeft(geometry.emptyActionX(),
                geometry.emptyActionHeight(), padding);
        float contentRight = PhiSkew.contentRight(geometry.emptyActionX(),
                geometry.emptyActionWidth(), padding);
        float iconSize = geometry.emptyActionHeight() * 0.44F;
        float textSize = CONTROL_TEXT_SIZE * scale;
        String text = PhiI18n.get("hud.editor.empty.modules");
        float textWidth = nvg.textWidth(text, textSize, Fonts.REGULAR);
        float gap = 6.0F * scale;
        float totalWidth = iconSize + gap + textWidth;
        float centerX = geometry.emptyActionX() + geometry.emptyActionWidth() * 0.5F
                + PhiSkew.offset(geometry.emptyActionHeight()) * 0.5F;
        float startX = centerX - totalWidth * 0.5F;
        float centerY = geometry.emptyActionY() + geometry.emptyActionHeight() * 0.5F;
        int iconColor = PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.accent(), hoverAmount);
        int textColor = PhiTheme.mix(PhiTheme.textSecondary(), PhiTheme.textPrimary(), hoverAmount);

        startX = Math.max(contentLeft, startX);
        float availableTextWidth = Math.max(0.0F,
                contentRight - (startX + iconSize + gap));
        PhiIcons.MODULES.draw(nvg, startX + iconSize * 0.5F, centerY, iconSize, iconColor);
        FittedText.draw(nvg, text, startX + iconSize + gap,
                geometry.emptyActionY() + (geometry.emptyActionHeight() - textSize) * 0.5F,
                availableTextWidth, textColor, textSize, Fonts.REGULAR);
    }
}
