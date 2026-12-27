package org.dpdns.syscrashed.phiclient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.compat.lwjgl.Lwjgl3NativeInstaller;
import org.dpdns.syscrashed.phiclient.compat.optifine.OptiFineCompat;
import org.dpdns.syscrashed.phiclient.gui.PhiGuiManager;
import org.dpdns.syscrashed.phiclient.gui.hud.PhiHudRuntime;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccountManager;
import org.dpdns.syscrashed.phiclient.management.account.microsoft.PhiMicrosoftAuthService;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticManager;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicManager;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.i18n.PhiLanguageConfig;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.event.EventBusHolder;
import org.dpdns.syscrashed.phiclient.management.event.EventManager;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;
import org.dpdns.syscrashed.phiclient.management.perf.PhiPerfProbe;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileManager;
import org.dpdns.syscrashed.phiclient.management.render.PhiEntityCulling;
import org.dpdns.syscrashed.phiclient.management.settings.PhiPerformanceConfig;
import org.dpdns.syscrashed.phiclient.management.settings.PhiUserSettings;
import org.dpdns.syscrashed.phiclient.platform.credentials.PhiWindowsCredentialStore;

/**
 * PhiClient singleton - the orchestration center for business-logic initialization
 * (package {@code org.dpdns.syscrashed.phiclient}).
 *
 * <p>Startup chain: LaunchWrapper -&gt; {@code PhiTweaker} (Mixin bootstrap)
 * -&gt; {@code MixinMinecraft#startGame} injection -&gt; {@link #start()}.</p>
 *
 * <p>Convention: any new manager (account / module / config / GUI ...) is mounted in {@link #start()}
 * and saved / released in {@link #stop()}.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #getInstance()} - returns the singleton instance.</li>
 *   <li>{@link #getEventManager()} / {@link #getGuiManager()} - access the core managers.</li>
 *   <li>{@link #isRunning()} - whether the client has finished initialization.</li>
 *   <li>{@link #start()} - the main initialization routine (invoked by {@code MixinMinecraft#startGame}).</li>
 *   <li>{@link #stop()} - the shutdown routine (invoked by {@code MixinMinecraft#shutdownMinecraftApplet}).</li>
 * </ul>
 */
public final class PhiClient {

    public static final String NAME = "PhiClient";
    public static final String VERSION = "0.5.2";
    public static final String MC_VERSION = "1.8.9";

    /** Game window title, written to the LWJGL Display after the window is created by {@code MixinMinecraft#createDisplay}. */
    public static final String WINDOW_TITLE = NAME + " v" + VERSION + " for Minecraft " + MC_VERSION;

    private static final PhiClient INSTANCE = new PhiClient();

    private final EventManager eventManager = new EventManager();
    private final PhiGuiManager guiManager = new PhiGuiManager();
    private final PhiModuleManager moduleManager = new PhiModuleManager(this.eventManager);
    private final PhiUserSettings userSettings = new PhiUserSettings(this.moduleManager);
    private PhiCosmeticManager cosmeticManager;

    /** Managers registered for lifecycle management, in registration order. */
    private final Map<Class<?>, PhiLifecycle> services = new LinkedHashMap<Class<?>, PhiLifecycle>();

    private boolean running;

    private PhiClient() {
        // Inject the event bus before any PhiEvent.call() can run: the event package must not
        // depend on the root package (the previous PhiEvent -> PhiClient cycle).
        EventBusHolder.set(eventManager);
    }

    /**
     * @return the singleton instance.
     */
    public static PhiClient getInstance() {
        return INSTANCE;
    }

    /**
     * @return the event bus manager.
     */
    public EventManager getEventManager() {
        return eventManager;
    }

    /**
     * @return the GUI subsystem manager.
     */
    public PhiGuiManager getGuiManager() {
        return guiManager;
    }

    /**
     * @return the module registry and lifecycle manager.
     */
    public PhiModuleManager getModuleManager() {
        return this.moduleManager;
    }

    /**
     * @return the initialized cosmetic manager, or {@code null} before startup and after shutdown.
     */
    public PhiCosmeticManager getCosmeticManager() {
        return this.cosmeticManager;
    }

    /**
     * @return the semantic user settings facade.
     */
    public PhiUserSettings getUserSettings() {
        return this.userSettings;
    }

    /**
     * Registers a manager so {@link #start()} initializes it and {@link #stop()} releases it, in
     * registration order.
     *
     * @param type    the manager's key type.
     * @param service the manager.
     */
    public void registerService(Class<?> type, PhiLifecycle service) {
        services.put(type, service);
    }

    /**
     * @param type the manager's key type.
     * @return the registered manager, or {@code null} when none is registered for the type.
     */
    public <T extends PhiLifecycle> T getService(Class<T> type) {
        return type.cast(services.get(type));
    }

    /**
     * @return true once {@link #start()} has completed.
     */
    public boolean isRunning() {
        return running;
    }

    /**
     * Main client initialization, triggered by {@code MixinMinecraft#startGame} after the ingameGUI
     * is initialized.
     */
    public void start() {
        if (running) {
            return;
        }
        running = true;

        PhiLogger.bindToGameLog();
        printBanner();
        PhiLogger.info("Initializing " + NAME + " v" + VERSION + " (Minecraft " + MC_VERSION + ")...");
        logOptiFineStatus();

        // LWJGL 3 native libraries must be installed before any NanoVG class is loaded:
        //   LWJGL 3 prioritizes java.library.path when resolving lwjgl.dll, which in MC 1.8.9 points at
        //   LWJGL 2's 32-bit file; loading the wrong library corrupts the JVM heap (0xC0000374). See that class.
        Lwjgl3NativeInstaller.install();

        // i18n: language tables and the persisted selection must be ready before the GUI builds
        // its first frame, so every category/component can resolve its keys from the start.
        PhiI18n.init();

        // 0.2.0 performance switches: read before the probe so a benchmark report can record the
        // active profile, and before the first world frame so the frame-rate limits apply from the
        // start. Missing performance.properties keeps the recommended defaults.
        PhiPerformanceConfig.get().init();
        PhiPerformanceConfig.get().applyRenderSettings();

        // Phase 0 performance probe: disabled unless PhiClient/perf.properties enables it. It only
        // measures and never changes rendering behaviour; mount it before the GUI so the first
        // benchmark frame can already see the configured cap override.
        registerService(PhiPerfProbe.class, PhiPerfProbe.get());
        getService(PhiPerfProbe.class).init();

        // Accounts: the authentication worker is ready before the public account authority reads
        // schema 2 and schedules a Microsoft restore. Offline selections still apply synchronously.
        PhiMicrosoftAuthService authService = new PhiMicrosoftAuthService();
        registerService(PhiMicrosoftAuthService.class, authService);
        authService.init();
        registerService(PhiAccountManager.class, new PhiAccountManager(
                new PhiWindowsCredentialStore(), authService));
        getService(PhiAccountManager.class).init();

        // Modules: restore switches, functional settings and HUD geometry before the GUI can read
        // the registry. Active modules register their event listeners during init; no NanoVG class
        // is touched here.
        PhiHudRuntime hudRuntime = new PhiHudRuntime(eventManager, this.moduleManager, guiManager);
        // HUD shutdown must unregister its overlay listener before modules save and before the GUI
        // subsystem destroys NanoVG, so it is registered before those two services even though its
        // init runs after the GUI subsystem is ready.
        registerService(PhiHudRuntime.class, hudRuntime);
        registerService(PhiModuleManager.class, this.moduleManager);
        getService(PhiModuleManager.class).init();

        // User settings: restore the persisted theme before the GUI subsystem can draw its first
        // frame. Language and HUD corners remain owned by i18n and the module manager.
        registerService(PhiUserSettings.class, this.userSettings);
        this.userSettings.init();

        // Cosmetics: restore the local appearance selection after the other semantic owners and
        // before Profile captures the complete client snapshot. The render layer reads this manager
        // from the client thread and stays inert while it is unavailable.
        PhiCosmeticManager cosmeticManager = new PhiCosmeticManager();
        this.cosmeticManager = cosmeticManager;
        registerService(PhiCosmeticManager.class, cosmeticManager);
        cosmeticManager.init();

        // Profiles: the semantic owners are initialized, so Profile capture/apply can delegate to
        // them without creating a second source of truth. No library file is scanned until the
        // Profile page asks for it.
        PhiProfileManager profileManager =
                new PhiProfileManager(this.userSettings, this.moduleManager, cosmeticManager);
        registerService(PhiProfileManager.class, profileManager);
        profileManager.init();

        // GUI subsystem: NanoVG context + central screen (toggled with Right-Shift).
        registerService(PhiGuiManager.class, guiManager);
        guiManager.init();
        eventManager.register(guiManager);
        hudRuntime.init();

        // World-side render helpers: entity occlusion queries are serviced once per frame.
        eventManager.register(PhiEntityCulling.get());

        PhiLogger.info(NAME + " initialized successfully.");
    }

    /**
     * Client shutdown, triggered by {@code MixinMinecraft#shutdownMinecraftApplet}.
     */
    public void stop() {
        if (!running) {
            return;
        }
        running = false;

        List<PhiLifecycle> registered = new ArrayList<PhiLifecycle>(services.values());
        for (int index = registered.size() - 1; index >= 0; index--) {
            registered.get(index).shutdown();
        }
        services.clear();
        this.cosmeticManager = null;

        // Music: release the decoder process and the audio line (tick-driven stop only covers the
        // main menu, this is the net for a shutdown that skips it). Guarded so a shutdown that
        // never ran a tick does not initialize the music subsystem.
        if (PhiMusicManager.isInitialized()) {
            PhiMusicManager.get().stopAndRelease();
        }

        // Best-effort persistence: setLanguage already saves on every switch; this is the safety
        // net for a shutdown that skipped a switch (and future config state).
        PhiLanguageConfig.save(PhiI18n.current());

        PhiLogger.info(NAME + " stopped.");
    }

    private void logOptiFineStatus() {
        if (OptiFineCompat.isLoaded()) {
            PhiLogger.info("OptiFine detected: " + OptiFineCompat.getVersion());
        } else {
            PhiLogger.info("OptiFine not detected.");
        }
    }

    private void printBanner() {
        PhiLogger.info("=========================================");
        PhiLogger.info("  " + NAME + " v" + VERSION + "  /  Minecraft " + MC_VERSION);
        PhiLogger.info("  package: org.dpdns.syscrashed.phiclient");
        PhiLogger.info("=========================================");
    }
}
