package org.dpdns.syscrashed.phiclient.gui.hud;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleBrowserIcons;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.i18n.PhiLanguage;
import org.dpdns.syscrashed.phiclient.management.module.impl.PingModule;
import org.dpdns.syscrashed.phiclient.platform.GameState;
import org.dpdns.syscrashed.phiclient.platform.GameStateProvider;

/**
 * Connection-latency HUD renderer (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>The displayed value follows the platform server snapshot: singleplayer, disconnected and
 * missing server data show zero milliseconds, negative or non-finite values are clamped to zero,
 * and online values keep the integer millisecond snapshot supplied by the platform. The final text
 * is cached until the normalized latency, icon setting or language changes. Reading the value is
 * passive and performs no active probe or network request.</p>
 */
public final class PingHudRenderer implements PhiHudRenderer {

    private final PingModule module;
    private final GameStateProvider gameState;

    private String cachedText;
    private long cachedLatency = Long.MIN_VALUE;
    private boolean cachedShowIcon;
    private PhiLanguage cachedLanguage;

    /**
     * @param module the Ping module supplying the icon setting.
     */
    public PingHudRenderer(PingModule module) {
        this(module, GameState.get());
    }

    PingHudRenderer(PingModule module, GameStateProvider gameState) {
        if (module == null || gameState == null) {
            throw new IllegalArgumentException("Ping HUD dependencies must not be null.");
        }
        this.module = module;
        this.gameState = gameState;
    }

    @Override
    public String getHudId() {
        return PingModule.ID;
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
        double rawLatency = (double) this.gameState.getServerPing();
        long latency = normalizeLatency(singleplayer, rawLatency);
        boolean showIcon = this.module.isShowIcon();
        PhiLanguage language = PhiI18n.current();
        if (this.cachedText != null
                && latency == this.cachedLatency
                && showIcon == this.cachedShowIcon
                && language == this.cachedLanguage) {
            return;
        }

        this.cachedText = formatNormalizedLatency(latency, PhiI18n.get("hud.ping.ms"));
        this.cachedLatency = latency;
        this.cachedShowIcon = showIcon;
        this.cachedLanguage = language;
    }

    static long normalizeLatency(boolean singleplayer, double latencyMs) {
        if (singleplayer || Double.isNaN(latencyMs) || Double.isInfinite(latencyMs)
                || latencyMs <= 0.0D) {
            return 0L;
        }
        return (long) latencyMs;
    }

    static String formatLatency(boolean singleplayer, double latencyMs, String format) {
        return formatNormalizedLatency(normalizeLatency(singleplayer, latencyMs), format);
    }

    private static String formatNormalizedLatency(long latencyMs, String format) {
        return String.format(format, Long.valueOf(latencyMs));
    }
}
