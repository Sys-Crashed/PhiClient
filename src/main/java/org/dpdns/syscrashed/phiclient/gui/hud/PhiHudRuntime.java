package org.dpdns.syscrashed.phiclient.gui.hud;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.dpdns.syscrashed.phiclient.PhiLifecycle;
import org.dpdns.syscrashed.phiclient.gui.PhiGuiManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.GuiPhiHub;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.event.EventManager;
import org.dpdns.syscrashed.phiclient.management.event.EventTarget;
import org.dpdns.syscrashed.phiclient.management.event.impl.EventRenderOverlay;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudCatalog;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudPlacement;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;
import org.dpdns.syscrashed.phiclient.management.module.impl.CpsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.FpsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.KeyStrokeModule;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.shader.Framebuffer;

/**
 * Dispatches enabled HUD elements in one NanoVG frame (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>The runtime listens to {@link EventRenderOverlay} for the whole session. With no visible HUD
 * it returns without opening NanoVG; with one or more elements it opens exactly one frame, applies
 * each element's normalized placement and isolates renderer failures so one broken element cannot
 * affect the others or the main loop.</p>
 */
public final class PhiHudRuntime implements PhiLifecycle {

    private static final String LOG_PREFIX = "[HUD] ";

    private final Minecraft mc = Minecraft.getMinecraft();
    private final EventManager eventManager;
    private final PhiModuleManager modules;
    private final PhiGuiManager guiManager;
    private final List<Binding> bindings = new ArrayList<Binding>();
    private final Set<String> failedBindings = new HashSet<String>();

    private boolean initialized;
    private int failedBlurTexture;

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
    }

    @Override
    public void init() {
        if (this.initialized) {
            return;
        }
        this.initialized = true;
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
        this.failedBlurTexture = 0;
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

        boolean hasVisibleHud = false;
        for (Binding binding : this.bindings) {
            if (!this.failedBindings.contains(binding.entry.getId())
                    && binding.module.isEnabled()) {
                hasVisibleHud = true;
                break;
            }
        }
        if (!hasVisibleHud) {
            return;
        }

        ScaledResolution resolution = new ScaledResolution(this.mc);
        final float viewportWidth = resolution.getScaledWidth();
        final float viewportHeight = resolution.getScaledHeight();
        if (viewportWidth <= 0.0F || viewportHeight <= 0.0F) {
            return;
        }

        final NanoVGManager nvg = this.guiManager.getNanoVGManager();
        final Framebuffer blurFrame = this.guiManager.getBlurRenderer().captureHudGlass(
                event.getPartialTicks(), PhiHudStyle.GLASS_BLUR_RADIUS);
        nvg.setupAndDraw(new Runnable() {
            @Override
            public void run() {
                int blurImage = PhiHudRuntime.this.resolveBlurImage(nvg, blurFrame);
                PhiHudRenderContext context = new PhiHudRenderContext(
                        blurImage, viewportWidth, viewportHeight, false);
                PhiHudRuntime.this.drawVisible(nvg, viewportWidth, viewportHeight, context);
            }
        }, true);
    }

    private void registerBuiltInRenderers() {
        PhiModule fps = this.modules.getModule(FpsModule.ID);
        if (fps instanceof FpsModule) {
            this.addRenderer(FpsModule.ID, new FpsHudRenderer((FpsModule) fps));
        }
        PhiModule cps = this.modules.getModule(CpsModule.ID);
        if (cps instanceof CpsModule) {
            this.addRenderer(CpsModule.ID, new CpsHudRenderer((CpsModule) cps));
        }
        PhiModule keyStroke = this.modules.getModule(KeyStrokeModule.ID);
        if (keyStroke instanceof KeyStrokeModule) {
            this.addRenderer(KeyStrokeModule.ID,
                    new KeyStrokeHudRenderer((KeyStrokeModule) keyStroke));
        }
    }

    private void addRenderer(String hudId, PhiHudRenderer renderer) {
        PhiHudCatalog.Entry entry = PhiHudCatalog.findById(hudId);
        if (entry == null || renderer == null) {
            PhiLogger.warn(LOG_PREFIX + "cannot register renderer for unknown HUD id '" + hudId + "'.");
            return;
        }

        PhiModule module = this.modules.getModule(entry.getModuleId());
        if (module == null) {
            PhiLogger.warn(LOG_PREFIX + "cannot register HUD '" + hudId
                    + "': module '" + entry.getModuleId() + "' is missing.");
            return;
        }
        this.bindings.add(new Binding(entry, module, renderer));
    }

    private boolean canRender() {
        return this.mc != null
                && this.mc.theWorld != null
                && this.mc.thePlayer != null
                && this.mc.gameSettings != null
                && !this.mc.gameSettings.hideGUI
                && !(this.mc.currentScreen instanceof GuiPhiHub);
    }

    private int resolveBlurImage(NanoVGManager nvg, Framebuffer blurFrame) {
        if (blurFrame == null || blurFrame.framebufferTexture == 0
                || blurFrame.framebufferTexture == this.failedBlurTexture) {
            return 0;
        }

        int image;
        try {
            image = nvg.getImageFromHandle(blurFrame.framebufferTexture,
                    blurFrame.framebufferTextureWidth, -blurFrame.framebufferTextureHeight);
        } catch (Throwable failure) {
            this.failedBlurTexture = blurFrame.framebufferTexture;
            PhiLogger.error(LOG_PREFIX + "could not bind the blurred background texture; "
                    + "using opaque HUD surfaces.", failure);
            return 0;
        }
        if (image == 0) {
            this.failedBlurTexture = blurFrame.framebufferTexture;
            PhiLogger.warn(LOG_PREFIX + "could not bind the blurred background texture; "
                    + "using opaque HUD surfaces.");
            return 0;
        }
        this.failedBlurTexture = 0;
        return image;
    }

    private void drawVisible(NanoVGManager nvg, float viewportWidth, float viewportHeight,
            PhiHudRenderContext context) {
        for (Binding binding : this.bindings) {
            String hudId = binding.entry.getId();
            if (this.failedBindings.contains(hudId) || !binding.module.isEnabled()) {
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
                        size.getWidth(), size.getHeight());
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

        private Binding(PhiHudCatalog.Entry entry, PhiModule module, PhiHudRenderer renderer) {
            this.entry = entry;
            this.module = module;
            this.renderer = renderer;
        }
    }
}
