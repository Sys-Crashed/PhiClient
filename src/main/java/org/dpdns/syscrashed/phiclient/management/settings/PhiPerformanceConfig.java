package org.dpdns.syscrashed.phiclient.management.settings;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.utils.IoUtils;
import org.dpdns.syscrashed.phiclient.utils.PhiPaths;

import net.minecraft.client.Minecraft;

/**
 * Persists the 0.2.0 performance switches (package
 * {@code org.dpdns.syscrashed.phiclient.management.settings}).
 *
 * <p>The config is a UTF-8 {@link Properties} file at
 * {@code <game dir>/PhiClient/performance.properties} (the same pattern as
 * {@code PhiMusicConfig}). Missing or malformed files fall back to the defaults below, so a fresh
 * installation always runs the recommended profile.</p>
 *
 * <p>The low-level switches ({@code disableGlErrorChecking}, {@code skipTwitch},
 * {@code skipPerspectiveShaderReload}, {@code guardUpdateEffects}) are intentionally not exposed in
 * the settings page: they exist to be turned off when they cause trouble, not as user-facing
 * preferences.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #get()} - the shared instance.</li>
 *   <li>{@link #init()} - reads the file once (idempotent).</li>
 *   <li>{@link #load()} / {@link #save()} - explicit persistence.</li>
 *   <li>{@link #applyRenderSettings()} - enforces VBO / FBO on the vanilla game settings.</li>
 *   <li>{@link #getGuiFpsCap()} / {@link #setGuiFpsCap(int)} - the GUI frame-rate limit.</li>
 *   <li>{@link #isForceVbo()} / {@link #setForceVbo(boolean)} - the VBO switch.</li>
 * </ul>
 */
public final class PhiPerformanceConfig {

    private static final PhiPerformanceConfig INSTANCE = new PhiPerformanceConfig();

    /** Default GUI frame-rate limit; the world itself stays uncapped. */
    public static final int DEFAULT_GUI_FPS_CAP = 60;

    /** Allowed GUI frame-rate range and step. */
    public static final int MIN_GUI_FPS_CAP = 30;
    public static final int MAX_GUI_FPS_CAP = 120;
    public static final int GUI_FPS_CAP_STEP = 10;

    private static final String KEY_GUI_FPS_CAP = "performance.guiFpsCap";
    private static final String KEY_FORCE_VBO = "performance.forceVbo";
    private static final String KEY_FORCE_FBO = "performance.forceFbo";
    private static final String KEY_DISABLE_GL_ERROR_CHECKING = "performance.disableGlErrorChecking";
    private static final String KEY_SKIP_TWITCH = "performance.skipTwitch";
    private static final String KEY_SKIP_PERSPECTIVE_SHADER_RELOAD = "performance.skipPerspectiveShaderReload";
    private static final String KEY_GUARD_UPDATE_EFFECTS = "performance.guardUpdateEffects";

    private final File configFile;

    private boolean initialized;
    private int guiFpsCap = DEFAULT_GUI_FPS_CAP;
    private boolean forceVbo = true;
    private boolean forceFbo = true;
    private boolean disableGlErrorChecking = true;
    private boolean skipTwitch = true;
    private boolean skipPerspectiveShaderReload = true;
    private boolean guardUpdateEffects = true;

    private PhiPerformanceConfig() {
        this.configFile = PhiPaths.configFile("performance.properties");
    }

    /**
     * @return the shared config instance.
     */
    public static PhiPerformanceConfig get() {
        return INSTANCE;
    }

    /**
     * Reads {@code performance.properties} once. Missing values keep their defaults.
     */
    public void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        load();
        PhiLogger.info("[Performance] guiFpsCap=" + guiFpsCap
                + ", forceVbo=" + forceVbo
                + ", forceFbo=" + forceFbo
                + ", disableGlErrorChecking=" + disableGlErrorChecking
                + ", skipTwitch=" + skipTwitch
                + ", skipPerspectiveShaderReload=" + skipPerspectiveShaderReload
                + ", guardUpdateEffects=" + guardUpdateEffects);
    }

    /**
     * Reads the persisted switches. A missing or unreadable file leaves the defaults in place.
     */
    public void load() {
        if (!this.configFile.isFile()) {
            return;
        }

        Properties properties = new Properties();
        Reader reader = null;
        try {
            reader = new InputStreamReader(new FileInputStream(this.configFile), StandardCharsets.UTF_8);
            properties.load(reader);
        } catch (IOException exception) {
            PhiLogger.warn("[Performance] could not read " + this.configFile.getName()
                    + ": " + exception.getMessage());
            return;
        } finally {
            IoUtils.closeQuietly(reader);
        }

        this.guiFpsCap = clampGuiFpsCap(parseInt(properties, KEY_GUI_FPS_CAP, this.guiFpsCap));
        this.forceVbo = parseBoolean(properties, KEY_FORCE_VBO, this.forceVbo);
        this.forceFbo = parseBoolean(properties, KEY_FORCE_FBO, this.forceFbo);
        this.disableGlErrorChecking = parseBoolean(properties, KEY_DISABLE_GL_ERROR_CHECKING,
                this.disableGlErrorChecking);
        this.skipTwitch = parseBoolean(properties, KEY_SKIP_TWITCH, this.skipTwitch);
        this.skipPerspectiveShaderReload = parseBoolean(properties, KEY_SKIP_PERSPECTIVE_SHADER_RELOAD,
                this.skipPerspectiveShaderReload);
        this.guardUpdateEffects = parseBoolean(properties, KEY_GUARD_UPDATE_EFFECTS, this.guardUpdateEffects);
    }

    /**
     * Writes the current switches to {@code performance.properties}.
     */
    public void save() {
        Properties properties = new Properties();
        properties.setProperty(KEY_GUI_FPS_CAP, String.valueOf(this.guiFpsCap));
        properties.setProperty(KEY_FORCE_VBO, String.valueOf(this.forceVbo));
        properties.setProperty(KEY_FORCE_FBO, String.valueOf(this.forceFbo));
        properties.setProperty(KEY_DISABLE_GL_ERROR_CHECKING, String.valueOf(this.disableGlErrorChecking));
        properties.setProperty(KEY_SKIP_TWITCH, String.valueOf(this.skipTwitch));
        properties.setProperty(KEY_SKIP_PERSPECTIVE_SHADER_RELOAD,
                String.valueOf(this.skipPerspectiveShaderReload));
        properties.setProperty(KEY_GUARD_UPDATE_EFFECTS, String.valueOf(this.guardUpdateEffects));

        File parent = this.configFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        Writer writer = null;
        try {
            writer = new OutputStreamWriter(new FileOutputStream(this.configFile), StandardCharsets.UTF_8);
            properties.store(writer, null);
        } catch (IOException exception) {
            PhiLogger.error("[Performance] could not write " + this.configFile.getName()
                    + ": " + exception.getMessage());
        } finally {
            IoUtils.closeQuietly(writer);
        }
    }

    /**
     * Enforces the configured VBO / FBO state on the vanilla game settings.
     *
     * <p>Writing {@code useVbo} directly bypasses {@code GameSettings#setOptionValue}, so the chunk
     * renderers are rebuilt manually when a world is already loaded - otherwise the existing VBO-less
     * render lists would stay in place until the next resource reload.</p>
     */
    public void applyRenderSettings() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.gameSettings == null) {
            return;
        }

        if (this.forceVbo && !minecraft.gameSettings.useVbo) {
            minecraft.gameSettings.useVbo = true;
            if (minecraft.theWorld != null && minecraft.renderGlobal != null) {
                minecraft.renderGlobal.loadRenderers();
            }
            PhiLogger.info("[Performance] forced useVbo=true");
        }

        if (this.forceFbo && !minecraft.gameSettings.fboEnable) {
            minecraft.gameSettings.fboEnable = true;
            PhiLogger.info("[Performance] forced fboEnable=true");
        }
    }

    /**
     * @return the GUI frame-rate limit in fps.
     */
    public int getGuiFpsCap() {
        return this.guiFpsCap;
    }

    /**
     * Sets and persists the GUI frame-rate limit.
     *
     * @param fps the new limit (clamped to {@value #MIN_GUI_FPS_CAP}..{@value #MAX_GUI_FPS_CAP}).
     */
    public void setGuiFpsCap(int fps) {
        this.guiFpsCap = clampGuiFpsCap(fps);
        save();
    }

    /**
     * @return true when the client forces {@code useVbo=true}.
     */
    public boolean isForceVbo() {
        return this.forceVbo;
    }

    /**
     * Sets and persists the VBO switch and applies it immediately.
     *
     * @param forceVbo true to force {@code useVbo=true}.
     */
    public void setForceVbo(boolean forceVbo) {
        this.forceVbo = forceVbo;
        save();
        applyRenderSettings();
    }

    /**
     * @return true when the client forces {@code fboEnable=true}.
     */
    public boolean isForceFbo() {
        return this.forceFbo;
    }

    /**
     * @return true when the per-frame {@code glGetError} polling is disabled.
     */
    public boolean isDisableGlErrorChecking() {
        return this.disableGlErrorChecking;
    }

    /**
     * @return true when the idle Twitch stream callbacks are skipped.
     */
    public boolean isSkipTwitch() {
        return this.skipTwitch;
    }

    /**
     * @return true when the entity shader is not reloaded on a perspective change.
     */
    public boolean isSkipPerspectiveShaderReload() {
        return this.skipPerspectiveShaderReload;
    }

    /**
     * @return true when {@code EffectRenderer#updateEffects} is wrapped in a guard.
     */
    public boolean isGuardUpdateEffects() {
        return this.guardUpdateEffects;
    }

    private static int clampGuiFpsCap(int fps) {
        int clamped = Math.max(MIN_GUI_FPS_CAP, Math.min(MAX_GUI_FPS_CAP, fps));
        int stepped = Math.round(clamped / (float) GUI_FPS_CAP_STEP) * GUI_FPS_CAP_STEP;
        return Math.max(MIN_GUI_FPS_CAP, Math.min(MAX_GUI_FPS_CAP, stepped));
    }

    private static int parseInt(Properties properties, String key, int fallback) {
        String raw = properties.getProperty(key);
        if (raw == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException exception) {
            PhiLogger.warn("[Performance] invalid " + key + "='" + raw + "', using " + fallback);
            return fallback;
        }
    }

    private static boolean parseBoolean(Properties properties, String key, boolean fallback) {
        String raw = properties.getProperty(key);
        if (raw == null) {
            return fallback;
        }
        return "true".equalsIgnoreCase(raw.trim());
    }
}
