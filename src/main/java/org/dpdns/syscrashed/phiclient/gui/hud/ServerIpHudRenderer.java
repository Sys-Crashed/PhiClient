package org.dpdns.syscrashed.phiclient.gui.hud;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleBrowserIcons;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.i18n.PhiLanguage;
import org.dpdns.syscrashed.phiclient.management.module.impl.ServerIpModule;
import org.dpdns.syscrashed.phiclient.platform.GameState;
import org.dpdns.syscrashed.phiclient.platform.GameStateProvider;

/**
 * Server IP HUD renderer (package {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>The displayed value follows the platform connection state: an integrated singleplayer world
 * uses the localized singleplayer label, an online server keeps the raw address including any
 * port, and missing server data falls back to {@code -}. The final text is cached until the
 * address, language or singleplayer state changes. Reading the state is passive and performs no
 * DNS lookup or network request.</p>
 */
public final class ServerIpHudRenderer implements PhiHudRenderer {

    private static final String MISSING_ADDRESS = "-";

    private final ServerIpModule module;
    private final GameStateProvider gameState;

    private String cachedText;
    private String cachedServerAddress;
    private boolean cachedSingleplayer;
    private PhiLanguage cachedLanguage;

    /**
     * @param module the Server IP module supplying the icon setting.
     */
    public ServerIpHudRenderer(ServerIpModule module) {
        this(module, GameState.get());
    }

    ServerIpHudRenderer(ServerIpModule module, GameStateProvider gameState) {
        if (module == null || gameState == null) {
            throw new IllegalArgumentException("Server IP HUD dependencies must not be null.");
        }
        this.module = module;
        this.gameState = gameState;
    }

    @Override
    public String getHudId() {
        return ServerIpModule.ID;
    }

    @Override
    public Size measure(NanoVGManager nvg, boolean preview) {
        this.refreshText();
        return new Size(PhiHudStyle.panelWidth(nvg, this.cachedText, this.module.isShowIcon()),
                PhiHudStyle.PANEL_HEIGHT);
    }

    @Override
    public void draw(NanoVGManager nvg, float x, float y, float width, float height,
            float scale, PhiHudRenderContext context) {
        this.refreshText();
        PhiIcons icon = this.module.isShowIcon() ? ModuleBrowserIcons.iconFor(this.module) : null;
        PhiHudStyle.drawTextPanel(nvg, x, y, width, height, scale, context,
                this.cachedText, icon);
    }

    private void refreshText() {
        boolean singleplayer = this.gameState.isSingleplayer();
        String serverAddress = this.gameState.getServerAddress();
        PhiLanguage language = PhiI18n.current();
        if (this.cachedText != null
                && singleplayer == this.cachedSingleplayer
                && language == this.cachedLanguage
                && (serverAddress == null
                        ? this.cachedServerAddress == null
                        : serverAddress.equals(this.cachedServerAddress))) {
            return;
        }

        this.cachedText = formatAddress(singleplayer, serverAddress,
                PhiI18n.get("server.singleplayer"));
        this.cachedServerAddress = serverAddress;
        this.cachedSingleplayer = singleplayer;
        this.cachedLanguage = language;
    }

    static String formatAddress(boolean singleplayer, String serverAddress,
            String singleplayerLabel) {
        if (singleplayer) {
            return singleplayerLabel;
        }
        if (serverAddress == null || serverAddress.isEmpty()
                || MISSING_ADDRESS.equals(serverAddress)) {
            return MISSING_ADDRESS;
        }
        return serverAddress;
    }
}
