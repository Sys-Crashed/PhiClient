package org.dpdns.syscrashed.phiclient.gui.hud.editor;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.gui.hud.PhiHudRenderContext;
import org.dpdns.syscrashed.phiclient.gui.hud.PhiHudRenderer;
import org.dpdns.syscrashed.phiclient.gui.hud.PhiHudRendererRegistry;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.util.PhiOverlayMotion;
import org.dpdns.syscrashed.phiclient.management.event.EventManager;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorX;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorY;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudPlacement;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleConfig;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;
import org.dpdns.syscrashed.phiclient.management.module.impl.ArmorStatusModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.FpsModule;

/**
 * Executable drag regressions for the HUD editor input state machine (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud.editor}).
 */
public final class HudEditorDragCheck {

    private HudEditorDragCheck() {
    }

    /**
     * Simulates one primary-button drag for a NanoVG HUD across the real editor frame order:
     * full-scene measure, GUI-GL preview pass, then NanoVG frame preparation.
     *
     * @return true when the drag remains active and persists the moved placement.
     * @throws Exception when the isolated check fixture cannot be created.
     */
    public static boolean nanoVgDragSurvivesGlPreviewPass() throws Exception {
        Fixture fixture = createFixture();
        try {
            return dragElement(fixture, FpsModule.ID, 20, 10);
        } finally {
            fixture.modules.shutdown();
        }
    }

    /**
     * Simulates the same drag sequence for the GUI-GL Armor Status HUD.
     *
     * @return true when the drag remains active and persists the moved placement.
     * @throws Exception when the isolated check fixture cannot be created.
     */
    public static boolean guiGlDragSurvivesPreviewPass() throws Exception {
        Fixture fixture = createFixture();
        try {
            return dragElement(fixture, ArmorStatusModule.ID, -20, -10);
        } finally {
            fixture.modules.shutdown();
        }
    }

    /**
     * Simulates a drag on a right/top-anchored HUD and verifies that moving it preserves gravity.
     *
     * @return true when the anchored drag survives and keeps its gravity.
     * @throws Exception when the isolated check fixture cannot be created.
     */
    public static boolean rightAnchoredDragPreservesGravity() throws Exception {
        Fixture fixture = createFixture();
        try {
            if (!fixture.modules.updateHudPlacement(FpsModule.ID, PhiHudAnchorX.RIGHT,
                    PhiHudAnchorY.TOP, 0.985F, 0.08F, 1.0F)) {
                return false;
            }
            if (!dragElement(fixture, FpsModule.ID, -20, 10)) {
                return false;
            }
            PhiHudPlacement placement = fixture.modules.getHudPlacement(FpsModule.ID);
            return placement != null
                    && placement.getAnchorX() == PhiHudAnchorX.RIGHT
                    && placement.getAnchorY() == PhiHudAnchorY.TOP;
        } finally {
            fixture.modules.shutdown();
        }
    }

    /**
     * Verifies that the 3x3 selector geometry maps every drawn cell back to the same gravity.
     *
     * @return true when all nine cells hit-test to their matching anchors.
     */
    public static boolean anchorSelectorMapsEveryCell() {
        HudEditorAnchorSelector.Geometry geometry =
                HudEditorAnchorSelector.layout(1280.0F, 720.0F, 0.6667F,
                        300.0F, 200.0F, 120.0F, 40.0F);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                float mouseX = geometry.cellX(column) + geometry.cellSize() * 0.5F;
                float mouseY = geometry.cellY(row) + geometry.cellSize() * 0.5F;
                if (!geometry.contains(mouseX, mouseY)
                        || geometry.columnAt(mouseX, mouseY) != column
                        || geometry.rowAt(mouseX, mouseY) != row) {
                    return false;
                }
            }
        }
        return HudEditorAnchorSelector.anchorX(0) == PhiHudAnchorX.LEFT
                && HudEditorAnchorSelector.anchorX(1) == PhiHudAnchorX.CENTER
                && HudEditorAnchorSelector.anchorX(2) == PhiHudAnchorX.RIGHT
                && HudEditorAnchorSelector.anchorY(0) == PhiHudAnchorY.TOP
                && HudEditorAnchorSelector.anchorY(1) == PhiHudAnchorY.CENTER
                && HudEditorAnchorSelector.anchorY(2) == PhiHudAnchorY.BOTTOM;
    }

    /**
     * Verifies the selector's square proportions, hover feedback for every cell including the
     * selected one, and whole-panel slide/fade entrance shared with replacement dialogs.
     *
     * @return true when the visual interaction contract holds.
     */
    public static boolean anchorSelectorSquareHoverAndSlideContract() {
        HudEditorAnchorSelector.Geometry rightGeometry =
                HudEditorAnchorSelector.layout(1280.0F, 720.0F, 0.6667F,
                        300.0F, 200.0F, 120.0F, 40.0F);
        HudEditorAnchorSelector.Geometry leftGeometry =
                HudEditorAnchorSelector.layout(600.0F, 720.0F, 0.6667F,
                        460.0F, 200.0F, 120.0F, 40.0F);
        float cellSize = rightGeometry.cellSize();
        float stepX = rightGeometry.cellX(1) - rightGeometry.cellX(0);
        float stepY = rightGeometry.cellY(1) - rightGeometry.cellY(0);
        float leftPadding = rightGeometry.cellX(0) - rightGeometry.getX();
        float rightPadding = rightGeometry.getX() + rightGeometry.getSize()
                - rightGeometry.cellX(2) - cellSize;
        float topPadding = rightGeometry.cellY(0) - rightGeometry.getY();
        float bottomPadding = rightGeometry.getY() + rightGeometry.getSize()
                - rightGeometry.cellY(2) - cellSize;
        boolean square = close(stepX, stepY)
                && close(leftPadding, rightPadding)
                && close(topPadding, bottomPadding)
                && close(leftPadding, topPadding);

        boolean hoverFeedback =
                HudEditorRenderer.anchorCellColor(false, false)
                        != HudEditorRenderer.anchorCellColor(false, true)
                && HudEditorRenderer.anchorCellColor(true, false)
                        != HudEditorRenderer.anchorCellColor(true, true);

        float startProgress = HudEditorRenderer.anchorSelectorEntranceProgress(0L);
        float halfProgress = HudEditorRenderer.anchorSelectorEntranceProgress(130L);
        float endProgress = HudEditorRenderer.anchorSelectorEntranceProgress(260L);
        float rightStartOffset = HudEditorRenderer.anchorSelectorEntranceOffsetX(
                0.0F, 1.0F, rightGeometry.getEntranceStartOffsetSign());
        float rightHalfOffset = HudEditorRenderer.anchorSelectorEntranceOffsetX(
                halfProgress, 1.0F, rightGeometry.getEntranceStartOffsetSign());
        float rightEndOffset = HudEditorRenderer.anchorSelectorEntranceOffsetX(
                endProgress, 1.0F, rightGeometry.getEntranceStartOffsetSign());
        float leftStartOffset = HudEditorRenderer.anchorSelectorEntranceOffsetX(
                0.0F, 1.0F, leftGeometry.getEntranceStartOffsetSign());
        float leftHalfOffset = HudEditorRenderer.anchorSelectorEntranceOffsetX(
                halfProgress, 1.0F, leftGeometry.getEntranceStartOffsetSign());
        float leftEndOffset = HudEditorRenderer.anchorSelectorEntranceOffsetX(
                endProgress, 1.0F, leftGeometry.getEntranceStartOffsetSign());
        float startAlpha = PhiOverlayMotion.replacementEntranceAlpha(startProgress);
        float staggerAlpha = PhiOverlayMotion.replacementEntranceAlpha(0.18F);
        float halfAlpha = PhiOverlayMotion.replacementEntranceAlpha(halfProgress);
        float endAlpha = PhiOverlayMotion.replacementEntranceAlpha(endProgress);
        boolean slide = close(startProgress, 0.0F)
                && close(halfProgress, 0.5F)
                && close(endProgress, 1.0F)
                && close(rightGeometry.getEntranceStartOffsetSign(), -1.0F)
                && close(leftGeometry.getEntranceStartOffsetSign(), 1.0F)
                && close(rightStartOffset, -16.0F)
                && rightHalfOffset < 0.0F
                && rightHalfOffset > -16.0F
                && close(rightEndOffset, 0.0F)
                && close(leftStartOffset, 16.0F)
                && leftHalfOffset > 0.0F
                && leftHalfOffset < 16.0F
                && close(leftEndOffset, 0.0F)
                && startAlpha <= 0.001F
                && staggerAlpha <= 0.001F
                && halfAlpha > 0.0F
                && halfAlpha < 1.0F
                && close(endAlpha, 1.0F);
        return square && hoverFeedback && slide;
    }

    /**
     * Clicks the top-right anchor cell for an already selected HUD and verifies that its visible
     * rectangle stays unchanged while its gravity changes and persists.
     *
     * @return true when the selector click changes gravity without moving the rectangle.
     * @throws Exception when the isolated check fixture cannot be created.
     */
    public static boolean anchorSelectorClickPreservesRectangle() throws Exception {
        Fixture fixture = createFixture();
        try {
            HudEditorController controller = new HudEditorController(fixture.modules,
                    fixture.renderers, null);
            controller.updateLayout(1280.0F, 720.0F);
            controller.beforeFrame(fixture.nvg, 0, 0);
            HudEditorController.Item target = find(controller.getVisibleItems(), FpsModule.ID);
            if (target == null) {
                return false;
            }

            int selectX = Math.round(target.x + target.width * 0.5F);
            int selectY = Math.round(target.y + target.height * 0.5F);
            controller.mouseClicked(selectX, selectY, 0);
            controller.mouseReleased(selectX, selectY, 0);
            controller.beforeFrame(fixture.nvg, selectX, selectY);
            HudEditorAnchorSelector.Geometry selector = controller.getAnchorSelector();
            if (selector == null) {
                return false;
            }

            float beforeX = target.x;
            float beforeY = target.y;
            float beforeWidth = target.width;
            float beforeHeight = target.height;
            int anchorX = Math.round(selector.cellX(2) + selector.cellSize() * 0.5F);
            int anchorY = Math.round(selector.cellY(0) + selector.cellSize() * 0.5F);
            controller.mouseClicked(anchorX, anchorY, 0);
            controller.beforeFrame(fixture.nvg, anchorX, anchorY);

            PhiHudPlacement placement = fixture.modules.getHudPlacement(FpsModule.ID);
            return placement != null
                    && placement.getAnchorX() == PhiHudAnchorX.RIGHT
                    && placement.getAnchorY() == PhiHudAnchorY.TOP
                    && Math.abs(target.x - beforeX) < 0.01F
                    && Math.abs(target.y - beforeY) < 0.01F
                    && Math.abs(target.width - beforeWidth) < 0.01F
                    && Math.abs(target.height - beforeHeight) < 0.01F;
        } finally {
            fixture.modules.shutdown();
        }
    }

    private static boolean dragElement(Fixture fixture, String hudId, int deltaX, int deltaY) {
        HudEditorController controller = new HudEditorController(fixture.modules,
                fixture.renderers, null);
        controller.updateLayout(1280.0F, 720.0F);

        // Populate the complete input scene as the NanoVG frame does at the end of a frame.
        controller.beforeFrame(fixture.nvg, 0, 0);
        HudEditorController.Item target = find(controller.getVisibleItems(), hudId);
        if (target == null) {
            return false;
        }

        float clickX = target.x + target.width * 0.5F;
        float clickY = target.y + target.height * 0.5F;
        int pressX = Math.round(clickX);
        int pressY = Math.round(clickY);
        controller.mouseClicked(pressX, pressY, 0);
        HudEditorController.Item selected = controller.getSelectedItem();
        if (selected == null || !hudId.equals(selected.id)) {
            return false;
        }

        PhiHudPlacement before = fixture.modules.getHudPlacement(hudId);
        int dragX = pressX + deltaX;
        int dragY = pressY + deltaY;

        // Mirrors GuiHudEditor.drawScreen: the GUI-GL channel runs first, then NanoVG.
        controller.beforeGlFrame(dragX, dragY);
        controller.beforeFrame(fixture.nvg, dragX, dragY);
        boolean stillDragging = controller.isDragging();
        controller.mouseReleased(dragX, dragY, 0);

        PhiHudPlacement after = fixture.modules.getHudPlacement(hudId);
        boolean moved = before != null && after != null
                && (Math.abs(after.getAnchorXPosition() - before.getAnchorXPosition())
                        > 0.0001F
                        || Math.abs(after.getAnchorYPosition() - before.getAnchorYPosition())
                        > 0.0001F);
        return stillDragging && moved;
    }

    private static HudEditorController.Item find(List<HudEditorController.Item> items,
            String hudId) {
        for (HudEditorController.Item item : items) {
            if (hudId.equals(item.id)) {
                return item;
            }
        }
        return null;
    }

    private static boolean close(float left, float right) {
        return Math.abs(left - right) < 0.001F;
    }

    private static Fixture createFixture() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-hud-drag").toFile();
        PhiModuleManager modules = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(new File(root, "modules.properties")));
        modules.init();
        if (!modules.setEnabled(modules.getModule(FpsModule.ID), true)
                || !modules.setEnabled(modules.getModule(ArmorStatusModule.ID), true)) {
            modules.shutdown();
            throw new IllegalStateException("Could not enable HUD drag fixtures.");
        }

        PhiHudRendererRegistry renderers = new PhiHudRendererRegistry();
        renderers.registerBuiltIns(modules);
        replaceRenderer(renderers, FpsModule.ID, new FixedRenderer(FpsModule.ID));
        return new Fixture(modules, renderers, new NanoVGManager());
    }

    @SuppressWarnings("unchecked")
    private static void replaceRenderer(PhiHudRendererRegistry registry, String hudId,
            PhiHudRenderer renderer) throws Exception {
        Field field = PhiHudRendererRegistry.class.getDeclaredField("renderers");
        field.setAccessible(true);
        Map<String, PhiHudRenderer> renderers =
                (Map<String, PhiHudRenderer>) field.get(registry);
        renderers.put(hudId, renderer);
    }

    private static final class Fixture {

        private final PhiModuleManager modules;
        private final PhiHudRendererRegistry renderers;
        private final NanoVGManager nvg;

        private Fixture(PhiModuleManager modules, PhiHudRendererRegistry renderers,
                NanoVGManager nvg) {
            this.modules = modules;
            this.renderers = renderers;
            this.nvg = nvg;
        }
    }

    private static final class FixedRenderer implements PhiHudRenderer {

        private final String hudId;

        private FixedRenderer(String hudId) {
            this.hudId = hudId;
        }

        @Override
        public String getHudId() {
            return this.hudId;
        }

        @Override
        public Size measure(NanoVGManager nvg, boolean preview) {
            return new Size(80.0F, 16.0F);
        }

        @Override
        public void draw(NanoVGManager nvg, float x, float y, float width, float height,
                float scale, PhiHudRenderContext context) {
            // No drawing is needed for the input state-machine regression.
        }
    }
}
