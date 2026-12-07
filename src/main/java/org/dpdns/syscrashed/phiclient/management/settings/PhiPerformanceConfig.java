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
 * Holds the fixed performance policy and its optional safety switches (package
 * {@code org.dpdns.syscrashed.phiclient.management.settings}).
 *
 * <p><b>Fixed policy (not configurable):</b> the client always forces {@code useVbo=true} and
 * {@code fboEnable=true}, and every open screen is capped at {@link #GUI_FPS_CAP} while the world
 * itself stays uncapped. These are optimizations of the client, not user preferences, so they are
 * deliberately absent from the settings page.</p>
 *
 * <p><b>Safety switches:</b> the low-level hooks can be turned off through
 * {@code <game dir>/PhiClient/performance.properties} when they cause trouble. Missing or malformed
 * files keep every switch enabled. The switches are intentionally not exposed in the settings
 * page.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #get()} - the shared instance.</li>
 *   <li>{@link #init()} - reads the file once (idempotent).</li>
 *   <li>{@link #load()} / {@link #save()} - explicit persistence of the safety switches.</li>
 *   <li>{@link #applyRenderSettings()} - forces VBO / FBO on the vanilla game settings.</li>
 *   <li>{@link #isDisableGlErrorChecking()} / {@link #isSkipTwitch()} /
 *       {@link #isSkipPerspectiveShaderReload()} / {@link #isGuardUpdateEffects()} - hook switches.</li>
 *   <li>{@link #isParticle60HzLimit()} / {@link #isLimitVisGraphDepth()} /
 *       {@link #isChunkUpdateDelay()} / {@link #isEntityOcclusionCulling()} - Phase 3 world
 *       switches. Entity occlusion culling passed its A/B run (world time -14% median) and is on
 *       by default; the other three stay off until a workload-specific A/B run passes.</li>
 * </ul>
 */
public final class PhiPerformanceConfig {

    private static final PhiPerformanceConfig INSTANCE = new PhiPerformanceConfig();

    /** Hard GUI frame-rate limit: every open screen is capped at this value. */
    public static final int GUI_FPS_CAP = 60;

    private static final String KEY_DISABLE_GL_ERROR_CHECKING = "performance.disableGlErrorChecking";
    private static final String KEY_SKIP_TWITCH = "performance.skipTwitch";
    private static final String KEY_SKIP_PERSPECTIVE_SHADER_RELOAD = "performance.skipPerspectiveShaderReload";
    private static final String KEY_GUARD_UPDATE_EFFECTS = "performance.guardUpdateEffects";
    private static final String KEY_PARTICLE_60HZ_LIMIT = "performance.particle60HzLimit";
    private static final String KEY_LIMIT_VIS_GRAPH_DEPTH = "performance.limitVisGraphDepth";
    private static final String KEY_CHUNK_UPDATE_DELAY = "performance.chunkUpdateDelay";
    private static final String KEY_ENTITY_OCCLUSION_CULLING = "performance.entityOcclusionCulling";

    private final File configFile;

    private boolean initialized;
    private boolean disableGlErrorChecking = true;
    private boolean skipTwitch = true;
    private boolean skipPerspectiveShaderReload = true;
    private boolean guardUpdateEffects = true;
    private boolean particle60HzLimit;
    private boolean limitVisGraphDepth;
    private boolean chunkUpdateDelay;
    private boolean entityOcclusionCulling = true;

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
        PhiLogger.info("[Performance] guiFpsCap=" + GUI_FPS_CAP + " (fixed), useVbo=true (forced)"
                + ", disableGlErrorChecking=" + disableGlErrorChecking
                + ", skipTwitch=" + skipTwitch
                + ", skipPerspectiveShaderReload=" + skipPerspectiveShaderReload
                + ", guardUpdateEffects=" + guardUpdateEffects
                + ", particle60HzLimit=" + particle60HzLimit
                + ", limitVisGraphDepth=" + limitVisGraphDepth
                + ", chunkUpdateDelay=" + chunkUpdateDelay
                + ", entityOcclusionCulling=" + entityOcclusionCulling);
    }

    /**
     * Reads the persisted safety switches. A missing or unreadable file leaves the defaults in place.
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

        this.disableGlErrorChecking = parseBoolean(properties, KEY_DISABLE_GL_ERROR_CHECKING,
                this.disableGlErrorChecking);
        this.skipTwitch = parseBoolean(properties, KEY_SKIP_TWITCH, this.skipTwitch);
        this.skipPerspectiveShaderReload = parseBoolean(properties, KEY_SKIP_PERSPECTIVE_SHADER_RELOAD,
                this.skipPerspectiveShaderReload);
        this.guardUpdateEffects = parseBoolean(properties, KEY_GUARD_UPDATE_EFFECTS, this.guardUpdateEffects);
        this.particle60HzLimit = parseBoolean(properties, KEY_PARTICLE_60HZ_LIMIT, this.particle60HzLimit);
        this.limitVisGraphDepth = parseBoolean(properties, KEY_LIMIT_VIS_GRAPH_DEPTH, this.limitVisGraphDepth);
        this.chunkUpdateDelay = parseBoolean(properties, KEY_CHUNK_UPDATE_DELAY, this.chunkUpdateDelay);
        this.entityOcclusionCulling = parseBoolean(properties, KEY_ENTITY_OCCLUSION_CULLING,
                this.entityOcclusionCulling);
    }

    /**
     * Writes the current safety switches to {@code performance.properties}.
     */
    public void save() {
        Properties properties = new Properties();
        properties.setProperty(KEY_DISABLE_GL_ERROR_CHECKING, String.valueOf(this.disableGlErrorChecking));
        properties.setProperty(KEY_SKIP_TWITCH, String.valueOf(this.skipTwitch));
        properties.setProperty(KEY_SKIP_PERSPECTIVE_SHADER_RELOAD,
                String.valueOf(this.skipPerspectiveShaderReload));
        properties.setProperty(KEY_GUARD_UPDATE_EFFECTS, String.valueOf(this.guardUpdateEffects));
        properties.setProperty(KEY_PARTICLE_60HZ_LIMIT, String.valueOf(this.particle60HzLimit));
        properties.setProperty(KEY_LIMIT_VIS_GRAPH_DEPTH, String.valueOf(this.limitVisGraphDepth));
        properties.setProperty(KEY_CHUNK_UPDATE_DELAY, String.valueOf(this.chunkUpdateDelay));
        properties.setProperty(KEY_ENTITY_OCCLUSION_CULLING, String.valueOf(this.entityOcclusionCulling));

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
     * Forces {@code useVbo=true} and {@code fboEnable=true} on the vanilla game settings.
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

        if (!minecraft.gameSettings.useVbo) {
            minecraft.gameSettings.useVbo = true;
            if (minecraft.theWorld != null && minecraft.renderGlobal != null) {
                minecraft.renderGlobal.loadRenderers();
            }
            PhiLogger.info("[Performance] forced useVbo=true");
        }

        if (!minecraft.gameSettings.fboEnable) {
            minecraft.gameSettings.fboEnable = true;
            PhiLogger.info("[Performance] forced fboEnable=true");
        }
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

    /**
     * @return true when particle updates are throttled to 60 Hz.
     */
    public boolean isParticle60HzLimit() {
        return this.particle60HzLimit;
    }

    /**
     * @return true when the VisGraph scan stops after the first visible face.
     */
    public boolean isLimitVisGraphDepth() {
        return this.limitVisGraphDepth;
    }

    /**
     * @return true when chunk render updates are paced with a short sleep.
     */
    public boolean isChunkUpdateDelay() {
        return this.chunkUpdateDelay;
    }

    /**
     * @return true when entity occlusion queries may cull hidden entities.
     */
    public boolean isEntityOcclusionCulling() {
        return this.entityOcclusionCulling;
    }

    private static boolean parseBoolean(Properties properties, String key, boolean fallback) {
        String raw = properties.getProperty(key);
        if (raw == null) {
            return fallback;
        }
        return "true".equalsIgnoreCase(raw.trim());
    }
}
