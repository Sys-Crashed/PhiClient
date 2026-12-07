package org.dpdns.syscrashed.phiclient.management.perf;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngameMenu;
import org.dpdns.syscrashed.phiclient.gui.screen.GuiPhiHub;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import org.dpdns.syscrashed.phiclient.PhiLifecycle;
import org.dpdns.syscrashed.phiclient.compat.optifine.OptiFineCompat;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.settings.PhiPerformanceConfig;
import org.dpdns.syscrashed.phiclient.utils.PhiPaths;
import org.lwjgl.opengl.Display;

/**
 * Phase 0 performance probe (package {@code org.dpdns.syscrashed.phiclient.management.perf}).
 *
 * <p>This is a measurement-only tool controlled by {@code PhiClient/perf.properties}. It is
 * disabled by default and does not change rendering behaviour. When enabled it waits for a loaded
 * single-player world, records frame / logic / render / world durations for a fixed window, and
 * writes one aggregated report to the log and to {@code PhiClient/perf/}.</p>
 *
 * <p>Public contract:</p>
 * <ul>
 *   <li>{@link #get()} - shared instance used by mixins and GUI counters.</li>
 *   <li>{@link #init()} / {@link #shutdown()} - lifecycle mounted from {@code PhiClient}.</li>
 *   <li>{@link #onTick()} - auto-load hook called from {@code Minecraft.runTick}.</li>
 *   <li>{@link #markFrameStart()} / {@link #markFrameEnd()} - whole-frame boundaries.</li>
 *   <li>{@link #markLogicStart()} / {@link #markLogicEnd()} - {@code Minecraft.runTick}.</li>
 *   <li>{@link #markRenderStart()} / {@link #markRenderEnd()} - {@code EntityRenderer.updateCameraAndRender}.</li>
 *   <li>{@link #markWorldStart()} / {@link #markWorldEnd()} - {@code EntityRenderer.renderWorld}.</li>
 *   <li>{@link #countSetupAndDraw()} / {@link #countBlur()} - NanoVG and blur counters.</li>
 * </ul>
 */
public final class PhiPerfProbe implements PhiLifecycle {

    private static final PhiPerfProbe INSTANCE = new PhiPerfProbe();

    private static final int MAX_SAMPLES = 120000;
    private static final long NANOS_PER_MILLI = 1000000L;
    private static final long DEFAULT_WINDOW_MS = 60000L;
    private static final long DEFAULT_WARMUP_MS = 3000L;
    private static final long PAUSE_TIMEOUT_MS = 15000L;

    private boolean initialized;
    private boolean enabled;
    private boolean autoExit;
    private long windowMs = DEFAULT_WINDOW_MS;
    private long warmupMs = DEFAULT_WARMUP_MS;
    private int capOverride;
    private boolean guiMode;
    private String guiScreenFilter = "";
    private long fixedWorldTime = -1L;
    private boolean fixedPose;
    private double fixedX;
    private double fixedY;
    private double fixedZ;
    private float fixedYaw;
    private float fixedPitch;
    private boolean poseApplied;
    private String autoLoadWorld = "";
    private String autoLoadWorldName = "";

    private boolean running;
    private boolean finished;
    private boolean autoLoadAttempted;
    private long eligibleSinceNanos;
    private long windowStartNanos;
    private int sampleCount;
    private long pausedTotalNanos;
    private long pauseStartNanos;
    private int pauseCount;

    private long[] frameDurations;
    private long[] logicDurations;
    private long[] renderDurations;
    private long[] worldDurations;

    private long frameStartNanos;
    private long logicStartNanos;
    private long renderStartNanos;
    private long worldStartNanos;
    private long frameLogicNanos;
    private long frameRenderNanos;
    private long frameWorldNanos;

    private long setupAndDrawCount;
    private long blurCount;
    private long frameSetupStart;
    private long frameBlurStart;
    private long setupAndDrawMaxPerFrame;
    private long blurMaxPerFrame;

    private long[] guiScreenDurations;
    private long guiScreenStartNanos;
    private long guiWindowStartNanos;
    private int guiScreenSampleCount;
    private long guiScreenTotalNanos;
    private long guiScreenMaxNanos;
    private long guiFrameSetupStart;
    private long guiFrameBlurStart;
    private long guiSetupAndDrawTotal;
    private long guiBlurTotal;
    private long guiSetupAndDrawMaxPerFrame;
    private long guiBlurMaxPerFrame;

    private long gcCountStart;
    private long gcTimeStart;
    private long gcCountEnd;
    private long gcTimeEnd;

    private double startX;
    private double startY;
    private double startZ;
    private float startYaw;
    private float startPitch;
    private int startDimension;
    private double endX;
    private double endY;
    private double endZ;

    private PhiPerfProbe() {
    }

    /**
     * @return the shared probe instance.
     */
    public static PhiPerfProbe get() {
        return INSTANCE;
    }

    /**
     * Loads {@code PhiClient/perf.properties}. Missing or malformed files leave the probe disabled.
     */
    @Override
    public void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        File file = PhiPaths.configFile("perf.properties");
        if (!file.isFile()) {
            return;
        }

        Properties properties = new Properties();
        try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException exception) {
            PhiLogger.warn("[PerfProbe] could not read perf.properties: " + exception.getMessage());
            return;
        }

        enabled = parseBoolean(properties, "perf.enabled", false);
        windowMs = parseLong(properties, "perf.windowMs", DEFAULT_WINDOW_MS, 5000L, 600000L);
        warmupMs = parseLong(properties, "perf.warmupMs", DEFAULT_WARMUP_MS, 0L, 60000L);
        capOverride = (int) parseLong(properties, "perf.capOverride", 0L, 0L, 1000L);
        guiMode = parseBoolean(properties, "perf.guiMode", false);
        guiScreenFilter = properties.getProperty("perf.guiScreen", "").trim();
        fixedWorldTime = parseLong(properties, "perf.fixedWorldTime", -1L, -1L, 24000L);
        fixedPose = parsePose(properties.getProperty("perf.fixedPlayer", "").trim(),
                properties.getProperty("perf.fixedRotation", "").trim());
        autoLoadWorld = properties.getProperty("perf.autoLoadWorld", "").trim();
        autoLoadWorldName = properties.getProperty("perf.autoLoadWorldName", "").trim();
        autoExit = parseBoolean(properties, "perf.autoExit", false);

        if (!enabled) {
            return;
        }

        if (autoLoadWorldName.isEmpty()) {
            autoLoadWorldName = autoLoadWorld;
        }

        PhiLogger.info("[PerfProbe] enabled: windowMs=" + windowMs
                + ", warmupMs=" + warmupMs
                + ", capOverride=" + capOverride
                + ", guiMode=" + guiMode
                + (guiScreenFilter.isEmpty() ? "" : ", guiScreen=" + guiScreenFilter)
                + ", fixedWorldTime=" + fixedWorldTime
                + ", fixedPose=" + fixedPose
                + ", autoLoadWorld='" + autoLoadWorld + "'"
                + ", autoExit=" + autoExit);
    }

    /**
     * Writes a partial report if the game is closed before the measurement window ends.
     */
    @Override
    public void shutdown() {
        if (running) {
            finish("shutdown");
        }
    }

    /**
     * @return true when the probe is enabled by configuration.
     */
    public boolean isEnabled() {
        ensureInitialized();
        return enabled;
    }

    /**
     * @return the configured world frame-rate override, or 0 when the vanilla setting should be used.
     */
    public int getCapOverride() {
        ensureInitialized();
        return enabled ? capOverride : 0;
    }

    private void ensureInitialized() {
        if (!initialized) {
            init();
        }
    }

    /**
     * Handles the optional auto-load of the benchmark world. Called once per client tick.
     */
    public void onTick() {
        if (!enabled || finished || autoLoadAttempted || autoLoadWorld.isEmpty()) {
            return;
        }

        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.theWorld != null || minecraft.currentScreen == null) {
            return;
        }

        String screenName = minecraft.currentScreen.getClass().getName();
        if (!(minecraft.currentScreen instanceof GuiMainMenu) && !screenName.endsWith("GuiPhiTitleScreen")) {
            return;
        }

        autoLoadAttempted = true;
        PhiLogger.info("[PerfProbe] auto-loading world folder='" + autoLoadWorld
                + "', name='" + autoLoadWorldName + "'");
        try {
            minecraft.launchIntegratedServer(autoLoadWorld, autoLoadWorldName, null);
        } catch (Throwable throwable) {
            PhiLogger.error("[PerfProbe] auto-load failed", throwable);
        }
    }

    /**
     * Marks the start of a client frame. Starts the measurement window after the warm-up period.
     */
    public void markFrameStart() {
        if (!enabled || finished) {
            return;
        }

        Minecraft minecraft = Minecraft.getMinecraft();
        long now = System.nanoTime();

        if (fixedPose && !poseApplied) {
            poseApplied = applyFixedPose(minecraft);
        }

        if (!running) {
            if (!canStart(minecraft)) {
                eligibleSinceNanos = 0L;
                return;
            }
            if (eligibleSinceNanos == 0L) {
                eligibleSinceNanos = now;
                PhiLogger.info("[PerfProbe] world ready, warming up for " + warmupMs + " ms");
            }
            if (now - eligibleSinceNanos < warmupMs * NANOS_PER_MILLI) {
                return;
            }
            startWindow(minecraft, now);
        }

        if (minecraft.theWorld == null || minecraft.thePlayer == null) {
            abort("world unloaded");
            return;
        }
        if (minecraft.currentScreen != null) {
            handleScreenOpen(minecraft, now);
            return;
        }

        if (pauseStartNanos != 0L) {
            long pauseNanos = now - pauseStartNanos;
            pausedTotalNanos += pauseNanos;
            pauseStartNanos = 0L;
            PhiLogger.info("[PerfProbe] sampling resumed, excluded " + (pauseNanos / NANOS_PER_MILLI)
                    + " ms of screen time");
        }

        frameStartNanos = now;
        frameLogicNanos = 0L;
        frameRenderNanos = 0L;
        frameWorldNanos = 0L;
        frameSetupStart = setupAndDrawCount;
        frameBlurStart = blurCount;
    }

    /**
     * Pauses sampling while a screen is open instead of aborting the run. Menu frames are dominated
     * by the pause screen, so they are dropped from the window and the excluded time is added back to
     * the deadline. The vanilla pause menu is dismissed automatically so an unattended benchmark
     * cannot stall; other screens are waited on until {@link #PAUSE_TIMEOUT_MS} elapses.
     */
    private void handleScreenOpen(Minecraft minecraft, long now) {
        if (pauseStartNanos == 0L) {
            pauseStartNanos = now;
            frameStartNanos = 0L;
            frameLogicNanos = 0L;
            frameRenderNanos = 0L;
            frameWorldNanos = 0L;
            pauseCount++;
            PhiLogger.info("[PerfProbe] sampling paused: screen opened: "
                    + minecraft.currentScreen.getClass().getName());
        }

        if (minecraft.currentScreen instanceof GuiIngameMenu) {
            try {
                PhiLogger.info("[PerfProbe] dismissing the pause menu to keep the window running");
                minecraft.displayGuiScreen(null);
            } catch (Throwable throwable) {
                PhiLogger.error("[PerfProbe] could not dismiss the pause menu", throwable);
            }
            return;
        }

        if (guiMode) {
            return;
        }

        if (now - pauseStartNanos >= PAUSE_TIMEOUT_MS * NANOS_PER_MILLI) {
            finish("paused too long: " + minecraft.currentScreen.getClass().getName());
        }
    }

    /**
     * Marks the end of a client frame and stores the sample.
     */
    public void markFrameEnd() {
        if (!enabled || finished || frameStartNanos == 0L) {
            return;
        }

        long now = System.nanoTime();
        long frameDuration = now - frameStartNanos;
        frameStartNanos = 0L;

        if (!running) {
            return;
        }

        if (Minecraft.getMinecraft().currentScreen != null) {
            return;
        }

        if (sampleCount >= MAX_SAMPLES) {
            finish("sample buffer full");
            return;
        }

        int index = sampleCount;
        frameDurations[index] = frameDuration;
        logicDurations[index] = frameLogicNanos;
        renderDurations[index] = frameRenderNanos;
        worldDurations[index] = frameWorldNanos;

        long setupDelta = setupAndDrawCount - frameSetupStart;
        long blurDelta = blurCount - frameBlurStart;
        if (setupDelta > setupAndDrawMaxPerFrame) {
            setupAndDrawMaxPerFrame = setupDelta;
        }
        if (blurDelta > blurMaxPerFrame) {
            blurMaxPerFrame = blurDelta;
        }

        sampleCount++;

        if (now - windowStartNanos - pausedTotalNanos >= windowMs * NANOS_PER_MILLI) {
            finish("window elapsed");
        }
    }

    /**
     * Marks the start of {@code Minecraft.runTick}.
     */
    public void markLogicStart() {
        if (enabled && running) {
            logicStartNanos = System.nanoTime();
        }
    }

    /**
     * Marks the end of {@code Minecraft.runTick}.
     */
    public void markLogicEnd() {
        if (enabled && running && logicStartNanos != 0L) {
            frameLogicNanos += System.nanoTime() - logicStartNanos;
            logicStartNanos = 0L;
        }
    }

    /**
     * Marks the start of {@code EntityRenderer.updateCameraAndRender}.
     */
    public void markRenderStart() {
        if (enabled && running) {
            renderStartNanos = System.nanoTime();
        }
    }

    /**
     * Marks the end of {@code EntityRenderer.updateCameraAndRender}.
     */
    public void markRenderEnd() {
        if (enabled && running && renderStartNanos != 0L) {
            frameRenderNanos += System.nanoTime() - renderStartNanos;
            renderStartNanos = 0L;
        }
    }

    /**
     * Marks the start of {@code EntityRenderer.renderWorld}.
     */
    public void markWorldStart() {
        if (enabled && running) {
            worldStartNanos = System.nanoTime();
        }
    }

    /**
     * Marks the end of {@code EntityRenderer.renderWorld}.
     */
    public void markWorldEnd() {
        if (enabled && running && worldStartNanos != 0L) {
            frameWorldNanos += System.nanoTime() - worldStartNanos;
            worldStartNanos = 0L;
        }
    }

    /**
     * Counts one NanoVG {@code setupAndDraw} invocation in the current frame.
     */
    public void countSetupAndDraw() {
        if (enabled && running) {
            setupAndDrawCount++;
        }
    }

    /**
     * Counts one blur invocation in the current frame.
     */
    public void countBlur() {
        if (enabled && running) {
            blurCount++;
        }
    }

    /**
     * Whether GUI-only sampling is enabled. Kept separate from the world window so opening PhiHub
     * never changes the existing world benchmark behaviour.
     */
    public boolean isGuiMode() {
        ensureInitialized();
        return enabled && guiMode && running;
    }

    /**
     * Marks the start of one {@code GuiPhiHub.drawScreen} call. Called from a mixin so the draw
     * order itself is untouched.
     */
    public void markGuiScreenStart() {
        if (!enabled || !guiMode || !running || finished || guiScreenStartNanos != 0L) {
            return;
        }
        guiFrameSetupStart = setupAndDrawCount;
        guiFrameBlurStart = blurCount;
        guiScreenStartNanos = System.nanoTime();
    }

    /**
     * Marks the end of one {@code GuiPhiHub.drawScreen} call and stores the sample.
     */
    public void markGuiScreenEnd() {
        if (!enabled || !guiMode || !running || finished || guiScreenStartNanos == 0L) {
            return;
        }

        long now = System.nanoTime();
        long duration = now - guiScreenStartNanos;
        guiScreenStartNanos = 0L;

        long setupPerFrame = Math.max(0L, setupAndDrawCount - guiFrameSetupStart);
        long blurPerFrame = Math.max(0L, blurCount - guiFrameBlurStart);
        guiSetupAndDrawTotal += setupPerFrame;
        guiBlurTotal += blurPerFrame;
        if (setupPerFrame > guiSetupAndDrawMaxPerFrame) {
            guiSetupAndDrawMaxPerFrame = setupPerFrame;
        }
        if (blurPerFrame > guiBlurMaxPerFrame) {
            guiBlurMaxPerFrame = blurPerFrame;
        }

        if (guiWindowStartNanos == 0L) {
            guiWindowStartNanos = now;
        }

        if (guiScreenSampleCount < MAX_SAMPLES) {
            guiScreenDurations[guiScreenSampleCount++] = duration;
            guiScreenTotalNanos += duration;
            if (duration > guiScreenMaxNanos) {
                guiScreenMaxNanos = duration;
            }
        }

        if (guiScreenSampleCount >= MAX_SAMPLES) {
            accountPause(now);
            finish("gui sample buffer full");
            return;
        }

        if (guiWindowStartNanos != 0L
                && now - guiWindowStartNanos >= windowMs * NANOS_PER_MILLI) {
            accountPause(now);
            finish("gui window elapsed");
        }
    }

    private void accountPause(long now) {
        if (pauseStartNanos != 0L) {
            pausedTotalNanos += now - pauseStartNanos;
            pauseStartNanos = 0L;
        }
    }

    /**
     * Moves the client and the integrated-server player to the configured benchmark pose. Both
     * sides are written because the server owns the authoritative position and would otherwise drag
     * the client back to the saved pose on the next tick.
     *
     * @param minecraft the game instance.
     * @return true once the client player was moved.
     */
    private boolean applyFixedPose(Minecraft minecraft) {
        EntityPlayer player = minecraft.thePlayer;
        if (player == null) {
            return false;
        }

        IntegratedServer server = minecraft.getIntegratedServer();
        if (server != null) {
            WorldServer worldServer = server.worldServerForDimension(player.dimension);
            if (worldServer != null) {
                for (EntityPlayer serverPlayer : worldServer.playerEntities) {
                    if (!(serverPlayer instanceof EntityPlayerMP)) {
                        continue;
                    }
                    EntityPlayerMP serverPlayerMp = (EntityPlayerMP) serverPlayer;
                    serverPlayerMp.setPositionAndRotation(fixedX, fixedY, fixedZ, fixedYaw, fixedPitch);
                    serverPlayerMp.motionX = 0.0D;
                    serverPlayerMp.motionY = 0.0D;
                    serverPlayerMp.motionZ = 0.0D;
                    serverPlayerMp.fallDistance = 0.0F;
                    serverPlayerMp.setPositionAndUpdate(fixedX, fixedY, fixedZ);
                }
            }
        }

        player.setPositionAndRotation(fixedX, fixedY, fixedZ, fixedYaw, fixedPitch);
        player.motionX = 0.0D;
        player.motionY = 0.0D;
        player.motionZ = 0.0D;
        player.fallDistance = 0.0F;
        player.prevPosX = fixedX;
        player.prevPosY = fixedY;
        player.prevPosZ = fixedZ;
        player.lastTickPosX = fixedX;
        player.lastTickPosY = fixedY;
        player.lastTickPosZ = fixedZ;
        PhiLogger.info("[PerfProbe] benchmark pose applied: " + fixedX + "," + fixedY + "," + fixedZ
                + " yaw=" + fixedYaw + " pitch=" + fixedPitch);
        return true;
    }

    private boolean canStart(Minecraft minecraft) {
        if (minecraft.theWorld == null || minecraft.thePlayer == null) {
            return false;
        }
        if (minecraft.currentScreen != null) {
            return false;
        }
        if (minecraft.displayWidth <= 0 || minecraft.displayHeight <= 0) {
            return false;
        }
        return minecraft.thePlayer.ticksExisted >= 20;
    }

    private void startWindow(Minecraft minecraft, long now) {
        ensureBuffers();
        sampleCount = 0;
        setupAndDrawCount = 0L;
        blurCount = 0L;
        setupAndDrawMaxPerFrame = 0L;
        blurMaxPerFrame = 0L;
        frameSetupStart = 0L;
        frameBlurStart = 0L;
        guiScreenStartNanos = 0L;
        guiWindowStartNanos = 0L;
        guiScreenSampleCount = 0;
        guiScreenTotalNanos = 0L;
        guiScreenMaxNanos = 0L;
        guiFrameSetupStart = 0L;
        guiFrameBlurStart = 0L;
        guiSetupAndDrawTotal = 0L;
        guiBlurTotal = 0L;
        guiSetupAndDrawMaxPerFrame = 0L;
        guiBlurMaxPerFrame = 0L;
        windowStartNanos = now;
        pausedTotalNanos = 0L;
        pauseStartNanos = 0L;
        pauseCount = 0;
        running = true;

        // Re-apply the pose at the very start of the window: the pointer can still rotate the view
        // during the warm-up, and the recorded start pose must match the configured benchmark pose.
        if (fixedPose) {
            applyFixedPose(minecraft);
        }

        if (guiMode && "hub".equalsIgnoreCase(guiScreenFilter)) {
            PhiLogger.info("[PerfProbe] opening GuiPhiHub for GUI sampling");
            minecraft.displayGuiScreen(new GuiPhiHub());
        }

        if (fixedWorldTime >= 0L && minecraft.theWorld != null) {
            // The integrated server owns the authoritative time and syncs it to the client every
            // tick, so a client-side write alone would be overwritten immediately.
            IntegratedServer integratedServer = minecraft.getIntegratedServer();
            if (integratedServer != null) {
                WorldServer overworld = integratedServer.worldServerForDimension(0);
                if (overworld != null) {
                    overworld.setWorldTime(fixedWorldTime);
                }
            }
            minecraft.theWorld.setWorldTime(fixedWorldTime);
            PhiLogger.info("[PerfProbe] world time fixed to " + fixedWorldTime);
        }

        GcSnapshot snapshot = readGc();
        gcCountStart = snapshot.count;
        gcTimeStart = snapshot.time;

        EntityPlayer player = minecraft.thePlayer;
        startX = player.posX;
        startY = player.posY;
        startZ = player.posZ;
        startYaw = player.rotationYaw;
        startPitch = player.rotationPitch;
        startDimension = player.dimension;

        PhiLogger.info("[PerfProbe] window started: world='" + minecraft.theWorld.getWorldInfo().getWorldName()
                + "', pos=" + format(startX) + "," + format(startY) + "," + format(startZ)
                + ", yaw=" + format(startYaw) + ", pitch=" + format(startPitch)
                + ", dimension=" + startDimension
                + ", windowMs=" + windowMs
                + ", capOverride=" + capOverride);
    }

    private void ensureBuffers() {
        if (frameDurations != null) {
            return;
        }
        frameDurations = new long[MAX_SAMPLES];
        logicDurations = new long[MAX_SAMPLES];
        renderDurations = new long[MAX_SAMPLES];
        worldDurations = new long[MAX_SAMPLES];
        guiScreenDurations = new long[MAX_SAMPLES];
    }

    private void abort(String reason) {
        if (finished) {
            return;
        }
        running = false;
        finished = true;
        PhiLogger.warn("[PerfProbe] aborted: " + reason + " (no benchmark report)");
        if (autoExit) {
            PhiLogger.info("[PerfProbe] autoExit enabled, shutting down Minecraft");
            Minecraft.getMinecraft().shutdown();
        }
    }

    private void finish(String reason) {
        if (finished) {
            return;
        }
        running = false;
        finished = true;
        writeReport(reason);
        if (autoExit) {
            PhiLogger.info("[PerfProbe] autoExit enabled, shutting down Minecraft");
            Minecraft.getMinecraft().shutdown();
        }
    }

    private void writeReport(String reason) {
        try {
            if (sampleCount == 0) {
                PhiLogger.warn("[PerfProbe] no samples collected, report skipped");
                return;
            }

            Minecraft minecraft = Minecraft.getMinecraft();
            EntityPlayer player = minecraft.thePlayer;
            World world = minecraft.theWorld;
            endX = player != null ? player.posX : startX;
            endY = player != null ? player.posY : startY;
            endZ = player != null ? player.posZ : startZ;

            GcSnapshot snapshot = readGc();
            gcCountEnd = snapshot.count;
            gcTimeEnd = snapshot.time;

            int count = sampleCount;
            long[] sortedFrames = Arrays.copyOf(frameDurations, count);
            Arrays.sort(sortedFrames);

            long activeNanos = 0L;
            for (int index = 0; index < count; index++) {
                activeNanos += frameDurations[index];
            }
            double elapsedSeconds = activeNanos / 1.0E9D;
            double averageFps = elapsedSeconds > 0.0D ? count / elapsedSeconds : 0.0D;
            double averageFrameMs = activeNanos / (count * 1.0E6D);
            double minFrameMs = sortedFrames[0] / 1.0E6D;
            double maxFrameMs = sortedFrames[count - 1] / 1.0E6D;
            int p95Index = Math.min(count - 1, (int) Math.ceil(count * 0.95D) - 1);
            double p95FrameMs = sortedFrames[p95Index] / 1.0E6D;

            int lowCount = Math.max(1, count / 100);
            long slowestSum = 0L;
            for (int index = count - lowCount; index < count; index++) {
                slowestSum += sortedFrames[index];
            }
            double onePercentLowFps = slowestSum > 0L ? lowCount * 1.0E9D / slowestSum : 0.0D;

            double averageLogicMs = average(logicDurations, count) / 1.0E6D;
            double averageRenderMs = average(renderDurations, count) / 1.0E6D;
            double averageWorldMs = average(worldDurations, count) / 1.0E6D;
            double averageGuiMs = Math.max(0.0D, averageRenderMs - averageWorldMs);
            double averageUnaccountedMs = averageFrameMs - averageLogicMs - averageRenderMs;

            long gcCount = Math.max(0L, gcCountEnd - gcCountStart);
            long gcTimeMs = Math.max(0L, gcTimeEnd - gcTimeStart);
            double gcAveragePauseMs = gcCount > 0L ? (double) gcTimeMs / gcCount : 0.0D;

            double setupAverage = count > 0 ? (double) setupAndDrawCount / count : 0.0D;
            double blurAverage = count > 0 ? (double) blurCount / count : 0.0D;
            double moved = distance(startX, startY, startZ, endX, endY, endZ);

            StringBuilder report = new StringBuilder(4096);
            line(report, "=== PHASE 0 PERF PROBE REPORT ===");
            line(report, "finishReason=" + reason);
            line(report, "timestamp=" + new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(new Date()));
            line(report, "optifine=" + (OptiFineCompat.isLoaded() ? OptiFineCompat.getVersion() : "not detected"));
            line(report, "os=" + System.getProperty("os.name") + " " + System.getProperty("os.arch"));
            line(report, "java=" + System.getProperty("java.version") + " (" + System.getProperty("java.vm.name") + ")");
            line(report, "cpuCores=" + Runtime.getRuntime().availableProcessors());
            line(report, "maxMemoryMb=" + (Runtime.getRuntime().maxMemory() / (1024L * 1024L)));
            line(report, "display=" + minecraft.displayWidth + "x" + minecraft.displayHeight
                    + " fullscreen=" + Display.isFullscreen()
                    + " guiScale=" + minecraft.gameSettings.guiScale
                    + " renderDistance=" + minecraft.gameSettings.renderDistanceChunks);
            line(report, "settings=fpsCapSetting=" + minecraft.gameSettings.limitFramerate
                    + " vsync=" + minecraft.gameSettings.enableVsync
                    + " vbo=" + minecraft.gameSettings.useVbo
                    + " fbo=" + minecraft.gameSettings.fboEnable
                    + " fancyGraphics=" + minecraft.gameSettings.fancyGraphics);
            PhiPerformanceConfig performance = PhiPerformanceConfig.get();
            line(report, "performance=guiFpsCap=" + PhiPerformanceConfig.GUI_FPS_CAP + " (fixed)"
                    + " forceVbo=forced forceFbo=forced"
                    + " disableGlErrorChecking=" + performance.isDisableGlErrorChecking()
                    + " skipTwitch=" + performance.isSkipTwitch()
                    + " skipPerspectiveShaderReload=" + performance.isSkipPerspectiveShaderReload()
                    + " guardUpdateEffects=" + performance.isGuardUpdateEffects());
            line(report, "scene.worldFolder=" + autoLoadWorld);
            if (world != null) {
                String worldName = autoLoadWorldName.isEmpty()
                        ? world.getWorldInfo().getWorldName() : autoLoadWorldName;
                long seed = world.getWorldInfo().getSeed();
                IntegratedServer integratedServer = minecraft.getIntegratedServer();
                if (integratedServer != null) {
                    WorldServer overworld = integratedServer.worldServerForDimension(0);
                    if (overworld != null) {
                        seed = overworld.getWorldInfo().getSeed();
                    }
                }
                line(report, "scene.worldName=" + worldName
                        + " seed=" + seed
                        + " gameType=" + world.getWorldInfo().getGameType().getID()
                        + " worldTime=" + world.getWorldInfo().getWorldTime()
                        + " raining=" + world.getWorldInfo().isRaining()
                        + " thundering=" + world.getWorldInfo().isThundering());
            }
            line(report, "scene.startPos=" + format(startX) + "," + format(startY) + "," + format(startZ)
                    + " yaw=" + format(startYaw) + " pitch=" + format(startPitch)
                    + " dimension=" + startDimension);
            line(report, "scene.endPos=" + format(endX) + "," + format(endY) + "," + format(endZ)
                    + " movedBlocks=" + format(moved));
            line(report, "windowMs=" + windowMs + " samples=" + count
                    + " activeMs=" + (activeNanos / NANOS_PER_MILLI)
                    + " pausedMs=" + (pausedTotalNanos / NANOS_PER_MILLI)
                    + " pauseCount=" + pauseCount
                    + " fixedWorldTime=" + fixedWorldTime);
            line(report, "frame.avgFps=" + format(averageFps));
            line(report, "frame.avgMs=" + format(averageFrameMs)
                    + " p95Ms=" + format(p95FrameMs)
                    + " minMs=" + format(minFrameMs)
                    + " maxMs=" + format(maxFrameMs));
            line(report, "frame.1pctLowFps=" + format(onePercentLowFps));
            line(report, "logic.avgMs=" + format(averageLogicMs));
            line(report, "render.avgMs=" + format(averageRenderMs));
            line(report, "world.avgMs=" + format(averageWorldMs));
            line(report, "gui.avgMs=" + format(averageGuiMs));
            line(report, "frame.unaccountedAvgMs=" + format(averageUnaccountedMs));
            line(report, "gui.setupAndDrawAvg=" + format(setupAverage)
                    + " max=" + setupAndDrawMaxPerFrame);
            line(report, "gui.blurAvg=" + format(blurAverage)
                    + " max=" + blurMaxPerFrame);
            if (guiMode) {
                line(report, "gui.screen=GuiPhiHub");
                if (guiScreenSampleCount > 0) {
                    long[] sortedGuiFrames = Arrays.copyOf(guiScreenDurations, guiScreenSampleCount);
                    Arrays.sort(sortedGuiFrames);
                    int guiP95Index = Math.min(guiScreenSampleCount - 1,
                            (int) Math.ceil(guiScreenSampleCount * 0.95D) - 1);
                    line(report, "gui.screenFrames=" + guiScreenSampleCount
                            + " avgMs=" + format(guiScreenTotalNanos / (guiScreenSampleCount * 1.0E6D))
                            + " p95Ms=" + format(sortedGuiFrames[guiP95Index] / 1.0E6D)
                            + " maxMs=" + format(guiScreenMaxNanos / 1.0E6D));
                } else {
                    line(report, "gui.screenFrames=0 avgMs=0.000 p95Ms=0.000 maxMs=0.000");
                }
                line(report, "gui.screenSetupAvg="
                        + format(guiScreenSampleCount > 0
                                ? (double) guiSetupAndDrawTotal / guiScreenSampleCount : 0.0D)
                        + " max=" + guiSetupAndDrawMaxPerFrame);
                line(report, "gui.screenBlurAvg="
                        + format(guiScreenSampleCount > 0
                                ? (double) guiBlurTotal / guiScreenSampleCount : 0.0D)
                        + " max=" + guiBlurMaxPerFrame);
            }
            line(report, "gc.count=" + gcCount + " gc.timeMs=" + gcTimeMs
                    + " gc.avgPauseMs=" + format(gcAveragePauseMs));
            line(report, "note=frame durations include the fps limiter wait; logic/render/world/gui are active sections;"
                    + " screen/paused time is dropped from the window and reported as pausedMs.");
            line(report, "=== END PHASE 0 REPORT ===");

            String text = report.toString();
            for (String reportLine : text.split("\\r?\\n")) {
                PhiLogger.info("[PerfProbe] " + reportLine);
            }

            File directory = new File(PhiPaths.clientDir(), "perf");
            if (!directory.isDirectory() && !directory.mkdirs()) {
                PhiLogger.warn("[PerfProbe] could not create report directory: " + directory.getAbsolutePath());
                return;
            }
            String suffix = capOverride > 0 ? "cap" + capOverride : "default";
            String fileName = "phase0-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date())
                    + "-" + suffix + ".txt";
            File reportFile = new File(directory, fileName);
            try (Writer writer = new OutputStreamWriter(new FileOutputStream(reportFile), StandardCharsets.UTF_8)) {
                writer.write(text);
            }
            PhiLogger.info("[PerfProbe] report written to " + reportFile.getAbsolutePath());
        } catch (Throwable throwable) {
            PhiLogger.error("[PerfProbe] failed to write report", throwable);
        }
    }

    private static long average(long[] values, int count) {
        if (count <= 0) {
            return 0L;
        }
        long sum = 0L;
        for (int index = 0; index < count; index++) {
            sum += values[index];
        }
        return sum / count;
    }

    private static double distance(double x1, double y1, double z1, double x2, double y2, double z2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double dz = z2 - z1;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static void line(StringBuilder builder, String text) {
        builder.append(text).append('\n');
    }

    private static String format(double value) {
        return String.format(Locale.US, "%.3f", value);
    }

    private static GcSnapshot readGc() {
        long count = 0L;
        long time = 0L;
        List<GarbageCollectorMXBean> beans = ManagementFactory.getGarbageCollectorMXBeans();
        for (GarbageCollectorMXBean bean : beans) {
            count += Math.max(0L, bean.getCollectionCount());
            time += Math.max(0L, bean.getCollectionTime());
        }
        return new GcSnapshot(count, time);
    }

    private static boolean parseBoolean(Properties properties, String key, boolean fallback) {
        String raw = properties.getProperty(key);
        if (raw == null) {
            return fallback;
        }
        return "true".equalsIgnoreCase(raw.trim());
    }

    /**
     * Parses {@code perf.fixedPlayer=x,y,z} and the optional {@code perf.fixedRotation=yaw,pitch}.
     *
     * @param position the position string.
     * @param rotation the rotation string (may be empty).
     * @return true when a complete position was parsed.
     */
    private boolean parsePose(String position, String rotation) {
        if (position.isEmpty()) {
            return false;
        }

        try {
            String[] positionParts = position.split(",");
            if (positionParts.length != 3) {
                PhiLogger.warn("[PerfProbe] invalid perf.fixedPlayer='" + position + "', ignored");
                return false;
            }

            this.fixedX = Double.parseDouble(positionParts[0].trim());
            this.fixedY = Double.parseDouble(positionParts[1].trim());
            this.fixedZ = Double.parseDouble(positionParts[2].trim());

            if (!rotation.isEmpty()) {
                String[] rotationParts = rotation.split(",");
                if (rotationParts.length != 2) {
                    PhiLogger.warn("[PerfProbe] invalid perf.fixedRotation='" + rotation + "', ignored");
                    return false;
                }
                this.fixedYaw = Float.parseFloat(rotationParts[0].trim());
                this.fixedPitch = Float.parseFloat(rotationParts[1].trim());
            }
            return true;
        } catch (NumberFormatException exception) {
            PhiLogger.warn("[PerfProbe] invalid perf.fixedPlayer/fixedRotation, ignored");
            return false;
        }
    }

    private static long parseLong(Properties properties, String key, long fallback, long min, long max) {
        String raw = properties.getProperty(key);
        if (raw == null) {
            return fallback;
        }
        try {
            long value = Long.parseLong(raw.trim());
            return Math.max(min, Math.min(max, value));
        } catch (NumberFormatException exception) {
            PhiLogger.warn("[PerfProbe] invalid " + key + "='" + raw + "', using " + fallback);
            return fallback;
        }
    }

    private static final class GcSnapshot {
        private final long count;
        private final long time;

        private GcSnapshot(long count, long time) {
            this.count = count;
            this.time = time;
        }
    }
}
