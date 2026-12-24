package org.dpdns.syscrashed.phiclient.gui.hud;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.dpdns.syscrashed.phiclient.PhiLifecycle;
import org.dpdns.syscrashed.phiclient.gui.PhiGuiManager;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.GuiHudEditor;
import org.dpdns.syscrashed.phiclient.gui.screen.GuiPhiHub;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.event.EventManager;
import org.dpdns.syscrashed.phiclient.management.event.EventTarget;
import org.dpdns.syscrashed.phiclient.management.event.impl.EventRenderOverlay;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudCatalog;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudPlacement;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

/**
 * Dispatches enabled HUD elements through isolated rendering channels (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>The runtime listens to {@link EventRenderOverlay} for the whole session. GUI-GL elements run in
 * one isolated {@link PhiHudGlPass}; NanoVG elements then share at most one NanoVG frame. A
 * GUI-GL-only HUD returns before touching NanoVG, so it opens zero NanoVG frames. Each element uses
 * its normalized placement and renderer failures are isolated so one broken element cannot affect
 * the others or the main loop. While PhiHub or the fullscreen HUD editor owns the screen, the real
 * overlay is suppressed so the editor can draw the shared renderers exactly once.</p>
 */
public final class PhiHudRuntime implements PhiLifecycle {

    private static final String LOG_PREFIX = "[HUD] ";

    private final Minecraft mc = Minecraft.getMinecraft();
    private final EventManager eventManager;
    private final PhiModuleManager modules;
    private final PhiGuiManager guiManager;
    private final PhiHudRendererRegistry renderers;
    private final PhiHudGlPass glPass = new PhiHudGlPass();
    private final List<Binding> bindings = new ArrayList<Binding>();
    private final Set<String> failedBindings = new HashSet<String>();

    private boolean initialized;

    /**
     * @param eventManager the client event bus.
     * @param modules      the module registry.
     * @param guiManager   the GUI subsystem providing the NanoVG facade.
     */
    public PhiHudRuntime(EventManager eventManager, PhiModuleManager modules, PhiGuiManager guiManager) {
        if (eventManager == null || modules == null || guiManager == null) {
            throw new IllegalArgumentException("HUD runtime dependencies must not be null.");
        }
        this.eventManager = eventManager;
        this.modules = modules;
        this.guiManager = guiManager;
        this.renderers = guiManager.getHudRendererRegistry();
    }

    @Override
    public void init() {
        if (this.initialized) {
            return;
        }
        this.initialized = true;
        this.renderers.registerBuiltIns(this.modules);
        this.registerBuiltInRenderers();
        this.eventManager.register(this);
    }

    @Override
    public void shutdown() {
        if (!this.initialized) {
            return;
        }
        this.initialized = false;
        this.eventManager.unregister(this);
        this.bindings.clear();
        this.failedBindings.clear();
    }

    /**
     * Draws the enabled HUD elements after the vanilla game overlay.
     *
     * @param event the overlay render notification.
     */
    @EventTarget
    public void onRenderOverlay(EventRenderOverlay event) {
        if (!this.initialized || !this.canRender()) {
            return;
        }

        boolean hasVisibleGlHud = false;
        boolean hasVisibleNanoVgHud = false;
        for (Binding binding : this.bindings) {
            if (!this.failedBindings.contains(binding.entry.getId())
                    && binding.module.isEnabled()) {
                if (binding.glRenderer != null) {
                    hasVisibleGlHud = true;
                }
                if (binding.renderer != null) {
                    hasVisibleNanoVgHud = true;
                }
            }
        }
        if (!hasVisibleGlHud && !hasVisibleNanoVgHud) {
            return;
        }

        ScaledResolution resolution = new ScaledResolution(this.mc);
        final float viewportWidth = resolution.getScaledWidth();
        final float viewportHeight = resolution.getScaledHeight();
        if (viewportWidth <= 0.0F || viewportHeight <= 0.0F) {
            return;
        }

        final PhiHudRenderContext context = new PhiHudRenderContext(
                this.modules.isHudRoundedCorners(), false);

        if (hasVisibleGlHud) {
            this.glPass.draw(viewportWidth, viewportHeight, new Runnable() {
                @Override
                public void run() {
                    PhiHudRuntime.this.drawVisibleGl(viewportWidth, viewportHeight, context);
                }
            });
        }

        if (!hasVisibleNanoVgHud) {
            return;
        }

        final NanoVGManager nvg = this.guiManager.getNanoVGManager();
        nvg.setupAndDraw(new Runnable() {
            @Override
            public void run() {
                PhiHudRuntime.this.drawVisibleNanoVg(nvg, viewportWidth, viewportHeight, context);
            }
        }, true);
    }

    private void registerBuiltInRenderers() {
        for (PhiHudCatalog.Entry entry : PhiHudCatalog.getEntries()) {
            PhiHudRenderer renderer = this.renderers.getRenderer(entry.getId());
            PhiHudGlRenderer glRenderer = this.renderers.getGlRenderer(entry.getId());
            if (renderer == null && glRenderer == null) {
                PhiLogger.warn(LOG_PREFIX + "renderer for HUD '" + entry.getId()
                        + "' is unavailable.");
                continue;
            }
            this.addRenderer(entry.getId(), renderer, glRenderer);
        }
    }

    private void addRenderer(String hudId, PhiHudRenderer renderer,
            PhiHudGlRenderer glRenderer) {
        PhiHudCatalog.Entry entry = PhiHudCatalog.findById(hudId);
        if (entry == null || (renderer == null && glRenderer == null)) {
            PhiLogger.warn(LOG_PREFIX + "cannot register renderer for unknown HUD id '" + hudId + "'.");
            return;
        }

        PhiModule module = this.modules.getModule(entry.getModuleId());
        if (module == null) {
            PhiLogger.warn(LOG_PREFIX + "cannot register HUD '" + hudId
                    + "': module '" + entry.getModuleId() + "' is missing.");
            return;
        }
        this.bindings.add(new Binding(entry, module, renderer, glRenderer));
    }

    private boolean canRender() {
        return this.mc != null
                && this.mc.theWorld != null
                && this.mc.thePlayer != null
                && this.mc.gameSettings != null
                && !this.mc.gameSettings.hideGUI
                && !(this.mc.currentScreen instanceof GuiPhiHub)
                && !(this.mc.currentScreen instanceof GuiHudEditor);
    }

    private void drawVisibleGl(float viewportWidth, float viewportHeight,
            PhiHudRenderContext context) {
        for (Binding binding : this.bindings) {
            String hudId = binding.entry.getId();
            if (binding.glRenderer == null || this.failedBindings.contains(hudId)
                    || !binding.module.isEnabled()) {
                continue;
            }

            PhiHudPlacement placement = this.modules.getHudPlacement(hudId);
            if (placement == null) {
                this.failBinding(binding, new IllegalStateException("HUD placement is missing."));
                continue;
            }

            try {
                PhiHudGlRenderer.Size size = binding.glRenderer.measure();
                if (size == null || size.getWidth() <= 0.0F || size.getHeight() <= 0.0F) {
                    throw new IllegalStateException("Renderer returned an invalid measured size.");
                }

                PhiHudPlacement.Layout layout = placement.layout(viewportWidth, viewportHeight,
                        size.getWidth(), size.getHeight(), viewportScale(viewportWidth));
                binding.glRenderer.draw(layout.getX(), layout.getY(), layout.getWidth(),
                        layout.getHeight(), layout.getScale(), context);
            } catch (Throwable failure) {
                this.failBinding(binding, failure);
            }
        }
    }

    private void drawVisibleNanoVg(NanoVGManager nvg, float viewportWidth, float viewportHeight,
            PhiHudRenderContext context) {
        for (Binding binding : this.bindings) {
            String hudId = binding.entry.getId();
            if (binding.renderer == null || this.failedBindings.contains(hudId)
                    || !binding.module.isEnabled()) {
                continue;
            }

            PhiHudPlacement placement = this.modules.getHudPlacement(hudId);
            if (placement == null) {
                this.failBinding(binding, new IllegalStateException("HUD placement is missing."));
                continue;
            }

            boolean saved = false;
            try {
                nvg.save();
                saved = true;
                PhiHudRenderer.Size size = binding.renderer.measure(nvg, false);
                if (size == null || size.getWidth() <= 0.0F || size.getHeight() <= 0.0F) {
                    throw new IllegalStateException("Renderer returned an invalid measured size.");
                }

                PhiHudPlacement.Layout layout = placement.layout(viewportWidth, viewportHeight,
                        size.getWidth(), size.getHeight(), viewportScale(viewportWidth));
                binding.renderer.draw(nvg, layout.getX(), layout.getY(), layout.getWidth(),
                        layout.getHeight(), layout.getScale(), context);
            } catch (Throwable failure) {
                this.failBinding(binding, failure);
            } finally {
                if (saved) {
                    try {
                        nvg.restore();
                    } catch (Throwable failure) {
                        this.failBinding(binding, failure);
                    }
                }
            }
        }
    }

    /**
     * Converts the GUI-scaled viewport width into the same design-space scale used by PhiHub.
     * Applying it to both axes keeps every HUD element's proportions fixed while its on-screen
     * size follows the window width.
     *
     * @param viewportWidth the GUI-scaled viewport width.
     * @return the non-negative uniform viewport scale.
     */
    static float viewportScale(float viewportWidth) {
        if (Float.isNaN(viewportWidth) || Float.isInfinite(viewportWidth) || viewportWidth <= 0.0F) {
            return 0.0F;
        }
        return viewportWidth / PhiMetrics.DESIGN_WIDTH;
    }

    private void failBinding(Binding binding, Throwable failure) {
        if (this.failedBindings.add(binding.entry.getId())) {
            PhiLogger.error(LOG_PREFIX + "renderer for module '" + binding.entry.getModuleId()
                    + "' failed; skipping it.", failure);
        }
    }

    private static final class Binding {

        private final PhiHudCatalog.Entry entry;
        private final PhiModule module;
        private final PhiHudRenderer renderer;
        private final PhiHudGlRenderer glRenderer;

        private Binding(PhiHudCatalog.Entry entry, PhiModule module, PhiHudRenderer renderer,
                PhiHudGlRenderer glRenderer) {
            this.entry = entry;
            this.module = module;
            this.renderer = renderer;
            this.glRenderer = glRenderer;
        }
    }
}
