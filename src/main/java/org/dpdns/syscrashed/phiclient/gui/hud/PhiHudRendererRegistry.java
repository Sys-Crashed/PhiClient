package org.dpdns.syscrashed.phiclient.gui.hud;

import java.util.LinkedHashMap;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;
import org.dpdns.syscrashed.phiclient.management.module.impl.ArmorStatusModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.CpsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.FpsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.KeyStrokeModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.PingModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.ServerIpModule;

/**
 * Shared registry of the built-in HUD element renderers (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>Each editable HUD element owns exactly one renderer instance for the whole session, using
 * either the NanoVG contract or the isolated GUI-GL contract. The real overlay runtime and the HUD
 * editor both resolve renderers from this registry, so measuring, cached text and drawing stay
 * identical between the in-game HUD and the editor preview.</p>
 */
public final class PhiHudRendererRegistry {

    private final Map<String, PhiHudRenderer> renderers =
            new LinkedHashMap<String, PhiHudRenderer>();
    private final Map<String, PhiHudGlRenderer> glRenderers =
            new LinkedHashMap<String, PhiHudGlRenderer>();

    /**
     * Creates the renderers for every built-in HUD module that is registered in the module
     * manager. This method is idempotent and keeps an already created renderer instance so cached
     * state is not discarded.
     *
     * @param modules the authoritative module registry.
     */
    public void registerBuiltIns(PhiModuleManager modules) {
        if (modules == null) {
            return;
        }

        PhiModule fps = modules.getModule(FpsModule.ID);
        if (fps instanceof FpsModule && !this.renderers.containsKey(FpsModule.ID)) {
            registerIfMissing(FpsModule.ID, new FpsHudRenderer((FpsModule) fps));
        }

        PhiModule cps = modules.getModule(CpsModule.ID);
        if (cps instanceof CpsModule && !this.renderers.containsKey(CpsModule.ID)) {
            registerIfMissing(CpsModule.ID, new CpsHudRenderer((CpsModule) cps));
        }

        PhiModule serverIp = modules.getModule(ServerIpModule.ID);
        if (serverIp instanceof ServerIpModule && !this.renderers.containsKey(ServerIpModule.ID)) {
            registerIfMissing(ServerIpModule.ID, new ServerIpHudRenderer((ServerIpModule) serverIp));
        }

        PhiModule ping = modules.getModule(PingModule.ID);
        if (ping instanceof PingModule && !this.renderers.containsKey(PingModule.ID)) {
            registerIfMissing(PingModule.ID, new PingHudRenderer((PingModule) ping));
        }

        PhiModule keyStroke = modules.getModule(KeyStrokeModule.ID);
        if (keyStroke instanceof KeyStrokeModule
                && !this.renderers.containsKey(KeyStrokeModule.ID)) {
            registerIfMissing(KeyStrokeModule.ID,
                    new KeyStrokeHudRenderer((KeyStrokeModule) keyStroke));
        }

        PhiModule armorStatus = modules.getModule(ArmorStatusModule.ID);
        if (armorStatus instanceof ArmorStatusModule
                && !this.glRenderers.containsKey(ArmorStatusModule.ID)) {
            registerGlIfMissing(ArmorStatusModule.ID,
                    new ArmorStatusHudGlRenderer((ArmorStatusModule) armorStatus));
        }
    }

    /**
     * @param hudId the stable HUD identifier.
     * @return the shared renderer, or {@code null} when the HUD renderer is unavailable.
     */
    public PhiHudRenderer getRenderer(String hudId) {
        return hudId != null ? this.renderers.get(hudId) : null;
    }

    /**
     * @param hudId the stable HUD identifier.
     * @return the shared GUI-GL renderer, or {@code null} when the HUD renderer is unavailable.
     */
    public PhiHudGlRenderer getGlRenderer(String hudId) {
        return hudId != null ? this.glRenderers.get(hudId) : null;
    }

    private void registerIfMissing(String hudId, PhiHudRenderer renderer) {
        if (!this.renderers.containsKey(hudId)) {
            this.renderers.put(hudId, renderer);
        }
    }

    private void registerGlIfMissing(String hudId, PhiHudGlRenderer renderer) {
        if (!this.glRenderers.containsKey(hudId)) {
            this.glRenderers.put(hudId, renderer);
        }
    }
}
