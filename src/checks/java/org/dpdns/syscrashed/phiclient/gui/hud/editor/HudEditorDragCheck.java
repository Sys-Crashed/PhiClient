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
import org.dpdns.syscrashed.phiclient.management.event.EventManager;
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
                && (Math.abs(after.getCenterX() - before.getCenterX()) > 0.0001F
                        || Math.abs(after.getCenterY() - before.getCenterY()) > 0.0001F);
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
