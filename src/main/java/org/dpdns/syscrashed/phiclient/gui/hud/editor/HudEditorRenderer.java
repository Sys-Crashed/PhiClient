package org.dpdns.syscrashed.phiclient.gui.hud.editor;

import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.hud.PhiHudRenderContext;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.PhiOverlayMotion;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorX;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorY;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudPlacement;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudShape;

/**
 * Renderer of the HUD editor
 * (package {@code org.dpdns.syscrashed.phiclient.gui.hud.editor}).
 *
 * <p>The view draws the compact editor chrome directly over the screen that {@code GuiHudEditor}
 * has already blurred and drawn its isolated GUI-GL previews. The NanoVG HUD elements use the same
 * shared renderers as the in-game overlay and keep their real viewport coordinates, with selection
 * feedback, anchor-gravity selector, centre guides, snap guides and the empty state layered above
 * every HUD channel using the shared modal entrance. Selection outlines fade between HUD elements
 * at speed 14, while selection information and its anchor selector follow the selected element
 * instead of occupying fixed top or bottom bars.</p>
 */
public final class HudEditorRenderer {

    private static final float LABEL_SIZE = 10.5F;
    private static final float SELECTION_ANIMATION_SPEED = 14.0F;
    private static final float ANCHOR_SELECTED_HOVER_MIX = 0.30F;
    private static final float ANCHOR_SELECTOR_SLIDE_SCALE = 0.5F;

    private final HudEditorEmptyState emptyState = new HudEditorEmptyState();
    private String anchorSelectorItemId;
    private long anchorSelectorAnimationStartMs;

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

        this.emptyState.configure(geometry);
        this.emptyState.advance(items.isEmpty());
        if (items.isEmpty()) {
            PhiOverlayMotion.draw(nvg, this.emptyState, this.emptyState.visibility(),
                    mouseX, mouseY, partialTicks, geometry.uiScale());
            return;
        }

        drawEditingSurface(nvg, geometry, controller, items, mouseX, mouseY);
    }

    private void drawEditingSurface(NanoVGManager nvg, HudEditorLayout geometry,
            HudEditorController controller, List<HudEditorController.Item> items,
            int mouseX, int mouseY) {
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

        drawSelection(nvg, geometry, controller, items, mouseX, mouseY);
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

    private void drawSelection(NanoVGManager nvg, HudEditorLayout geometry,
            HudEditorController controller, List<HudEditorController.Item> items,
            int mouseX, int mouseY) {
        HudEditorController.Item selected = controller.getSelectedItem();
        long now = System.currentTimeMillis();
        syncAnchorSelectorMotion(selected, controller.getAnchorSelector(), now);
        for (HudEditorController.Item item : items) {
            item.selectionAnimation.update(item == selected ? 1.0F : 0.0F,
                    SELECTION_ANIMATION_SPEED, now);
        }
        for (HudEditorController.Item item : items) {
            float progress = item.selectionAnimation.getValue();
            if (progress > 0.001F) {
                drawSelectionOutline(nvg, geometry, item, progress);
            }
        }
        if (selected != null) {
            drawSelectionLabel(nvg, geometry, controller, selected, mouseX, mouseY, now);
        }
    }

    private static void drawSelectionOutline(NanoVGManager nvg, HudEditorLayout geometry,
            HudEditorController.Item item, float progress) {
        float scale = geometry.uiScale();
        float lineWidth = Math.max(1.0F, 1.5F * scale);
        float radius = Math.max(1.0F, 5.0F * scale);
        int color = PhiTheme.withAlpha(PhiTheme.accent(), progress);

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
    }

    private void drawSelectionLabel(NanoVGManager nvg, HudEditorLayout geometry,
            HudEditorController controller, HudEditorController.Item item,
            int mouseX, int mouseY, long now) {
        String name = PhiI18n.get(item.module.getNameKey());
        String text = name;
        if (item.placement != null) {
            String scaleText = PhiI18n.tr("hud.editor.scale",
                    Integer.valueOf(Math.round(item.placement.getScale() * 100.0F)));
            text = name + "  " + scaleText;
        }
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
        drawAnchorSelector(nvg, controller, item, mouseX, mouseY, now);
    }

    private void drawAnchorSelector(NanoVGManager nvg, HudEditorController controller,
            HudEditorController.Item item, int mouseX, int mouseY, long now) {
        HudEditorAnchorSelector.Geometry selector = controller.getAnchorSelector();
        if (selector == null || item.placement == null) {
            clearAnchorSelectorMotion();
            return;
        }

        float progress = anchorSelectorEntranceProgress(
                now - this.anchorSelectorAnimationStartMs);
        float alpha = PhiOverlayMotion.replacementEntranceAlpha(progress);
        if (alpha <= 0.001F) {
            return;
        }

        int hoveredColumn = selector.columnAt(mouseX, mouseY);
        int hoveredRow = selector.rowAt(mouseX, mouseY);
        float panelSize = selector.getSize();
        float cellSize = selector.cellSize();
        float offsetX = anchorSelectorEntranceOffsetX(progress, selector.getScale(),
                selector.getEntranceStartOffsetSign());

        nvg.save();
        try {
            nvg.translate(offsetX, 0.0F);
            nvg.setGlobalAlpha(alpha);
            nvg.drawRoundedRect(selector.getX(), selector.getY(), panelSize, panelSize,
                    selector.getRadius(), PhiTheme.level2());

            PhiHudPlacement placement = item.placement;
            for (int row = 0; row < 3; row++) {
                PhiHudAnchorY anchorY = HudEditorAnchorSelector.anchorY(row);
                for (int column = 0; column < 3; column++) {
                    PhiHudAnchorX anchorX = HudEditorAnchorSelector.anchorX(column);
                    boolean selected = placement.getAnchorX() == anchorX
                            && placement.getAnchorY() == anchorY;
                    boolean cellHovered = column == hoveredColumn && row == hoveredRow;
                    nvg.drawRoundedRect(selector.cellX(column), selector.cellY(row),
                            cellSize, cellSize, selector.getCellRadius(),
                            anchorCellColor(selected, cellHovered));
                }
            }
        } finally {
            nvg.restore();
            nvg.resetGlobalAlpha();
        }
    }

    private void syncAnchorSelectorMotion(HudEditorController.Item selected,
            HudEditorAnchorSelector.Geometry selector, long now) {
        if (selected == null || selector == null) {
            clearAnchorSelectorMotion();
            return;
        }
        if (!selected.id.equals(this.anchorSelectorItemId)) {
            this.anchorSelectorItemId = selected.id;
            this.anchorSelectorAnimationStartMs = now;
        }
    }

    private void clearAnchorSelectorMotion() {
        this.anchorSelectorItemId = null;
        this.anchorSelectorAnimationStartMs = 0L;
    }

    static int anchorCellColor(boolean selected, boolean hovered) {
        if (selected) {
            return hovered
                    ? PhiTheme.mix(PhiTheme.accent(), PhiTheme.level5(),
                    ANCHOR_SELECTED_HOVER_MIX)
                    : PhiTheme.accent();
        }
        return hovered ? PhiTheme.level5() : PhiTheme.level4();
    }

    static float anchorSelectorEntranceProgress(long elapsedMs) {
        if (elapsedMs <= 0L) {
            return 0.0F;
        }
        return Math.min(1.0F,
                elapsedMs / PhiOverlayMotion.REPLACEMENT_DURATION_MS);
    }

    static float anchorSelectorEntranceOffsetX(float progress, float scale,
            float startOffsetSign) {
        return startOffsetSign * PhiOverlayMotion.replacementEntranceOffsetX(progress,
                scale * ANCHOR_SELECTOR_SLIDE_SCALE);
    }

}
