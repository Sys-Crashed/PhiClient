package org.dpdns.syscrashed.phiclient.management.render;

import java.nio.ByteBuffer;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.dpdns.syscrashed.phiclient.injection.interfaces.IMixinRenderManager;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.event.EventTarget;
import org.dpdns.syscrashed.phiclient.management.event.impl.EventTick;
import org.dpdns.syscrashed.phiclient.management.settings.PhiPerformanceConfig;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GLContext;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.util.AxisAlignedBB;

/**
 * Skips living-entity rendering when an occlusion query says the entity is hidden (package
 * {@code org.dpdns.syscrashed.phiclient.management.render}).
 *
 * <p>Every visible living entity starts a cheap depth-only query for its slightly expanded bounding
 * box. The result is read a few frames later on the client thread; an entity with no passing sample
 * is treated as hidden and its {@code doRender} call is cancelled, while its name tag is still
 * rendered. Entities farther than {@value #MAX_DISTANCE} blocks are culled without a query.</p>
 *
 * <p>The manager is driven by {@link EventTick}; the render hooks only flip the per-frame
 * {@link #isCullingActive()} flag and ask {@link #shouldCull(EntityLivingBase)}. Query objects are
 * deleted after every read and stale ones are swept every {@value #CLEANUP_INTERVAL_TICKS} ticks,
 * so the map cannot grow without bound.</p>
 */
public final class PhiEntityCulling {

    /**
     * Reused render-thread buffer for the GL color-write mask. LWJGL 2's {@code glGetBoolean}
     * array overload unconditionally requires at least 16 remaining elements even though only four
     * values are read.
     */
    private static final int GL_GET_BUFFER_SIZE = 16;
    private static final ByteBuffer COLOR_MASK_BUFFER =
            BufferUtils.createByteBuffer(GL_GET_BUFFER_SIZE);

    /** Distance above which a living entity is culled without a query. */
    private static final double MAX_DISTANCE = 45.0D;

    /** Milliseconds between two queries for the same entity. */
    private static final long QUERY_DELAY_MS = 25L;

    /** Ticks between two sweeps of entities that left the world. */
    private static final int CLEANUP_INTERVAL_TICKS = 120;

    /** Expansion applied to the entity bounding box so edges are not falsely culled. */
    private static final double BOUNDING_BOX_EXPANSION = 0.2D;

    private static final class Holder {
        private static final PhiEntityCulling INSTANCE = new PhiEntityCulling();
    }

    private final Minecraft mc = Minecraft.getMinecraft();
    private final ConcurrentHashMap<UUID, OcclusionQuery> queries =
            new ConcurrentHashMap<UUID, OcclusionQuery>();

    private final boolean querySupported;
    private final int queryMode;

    private volatile boolean cullingActive;
    private int cleanupTimer;

    private PhiEntityCulling() {
        boolean supported = false;
        int mode = 0;
        try {
            if (GLContext.getCapabilities().OpenGL33) {
                supported = true;
                mode = GL33.GL_ANY_SAMPLES_PASSED;
            } else if (GLContext.getCapabilities().GL_ARB_occlusion_query) {
                supported = true;
                mode = GL15.GL_SAMPLES_PASSED;
            }
        } catch (Throwable ignored) {
            // No current context or no capability object: leave the optimization disabled.
        }
        this.querySupported = supported;
        this.queryMode = mode;
        if (!supported) {
            PhiLogger.info("Entity occlusion culling unavailable: no occlusion query support.");
        }
    }

    /**
     * @return the process-wide manager.
     */
    public static PhiEntityCulling get() {
        return Holder.INSTANCE;
    }

    /**
     * @return true while vanilla is inside {@code RenderGlobal#renderEntities}.
     */
    public boolean isCullingActive() {
        return this.cullingActive;
    }

    /**
     * Marks the entity pass as active or finished.
     *
     * @param active true at the start of {@code RenderGlobal#renderEntities}.
     */
    public void setCullingActive(boolean active) {
        this.cullingActive = active;
    }

    /**
     * Runs once per frame before the world is rendered: reads finished queries and schedules the
     * next round, then sweeps stale query objects every 120 frames.
     *
     * @param event the per-frame event.
     */
    @EventTarget
    public void onClientTick(EventTick event) {
        if (!PhiPerformanceConfig.get().isEntityOcclusionCulling()) {
            if (!this.queries.isEmpty()) {
                this.clearQueries();
            }
            return;
        }

        if (this.mc.theWorld == null) {
            if (!this.queries.isEmpty()) {
                this.clearQueries();
            }
            return;
        }

        this.checkQueries();

        if (++this.cleanupTimer >= CLEANUP_INTERVAL_TICKS) {
            this.cleanupTimer = 0;
            this.cleanupQueries();
        }
    }

    /**
     * Decides whether a living entity may be skipped this frame.
     *
     * @param entity the entity about to be rendered.
     * @return true when the entity is hidden by geometry or too far away.
     */
    public boolean shouldCull(EntityLivingBase entity) {
        if (!this.cullingActive || !this.querySupported
                || !PhiPerformanceConfig.get().isEntityOcclusionCulling()) {
            return false;
        }

        if (this.mc.thePlayer == null || this.mc.theWorld == null) {
            return false;
        }
        if (entity == null || entity == this.mc.thePlayer || entity.worldObj != this.mc.thePlayer.worldObj) {
            return false;
        }
        if (entity instanceof EntityArmorStand && ((EntityArmorStand) entity).hasMarker()) {
            return false;
        }
        if (entity.isInvisibleToPlayer(this.mc.thePlayer)) {
            return false;
        }
        if (entity.getDistanceToEntity(this.mc.thePlayer) > MAX_DISTANCE) {
            return true;
        }

        return this.checkEntity(entity);
    }

    /**
     * Reads every finished query and schedules a refresh once the delay has elapsed.
     */
    private void checkQueries() {
        long now = System.currentTimeMillis();
        for (OcclusionQuery query : this.queries.values()) {
            try {
                if (query.nextQuery != 0
                        && GL15.glGetQueryObjecti(query.nextQuery, GL15.GL_QUERY_RESULT_AVAILABLE) != 0) {
                    query.occluded = GL15.glGetQueryObjecti(query.nextQuery, GL15.GL_QUERY_RESULT) == 0;
                    deleteQuery(query.nextQuery);
                    query.nextQuery = 0;
                }
                if (query.nextQuery == 0 && now - query.executionTime >= QUERY_DELAY_MS) {
                    query.executionTime = now;
                    query.refresh = true;
                }
            } catch (Throwable ignored) {
                // A lost context or a driver hiccup must not break the tick loop.
                if (query.nextQuery != 0) {
                    deleteQuery(query.nextQuery);
                    query.nextQuery = 0;
                }
                query.executionTime = now;
            }
        }
    }

    /**
     * Starts a query for the entity when its refresh slot is due.
     *
     * @param entity the living entity being rendered.
     * @return true when the previous query reported the entity as hidden.
     */
    private boolean checkEntity(EntityLivingBase entity) {
        UUID uuid = entity.getUniqueID();
        OcclusionQuery query = this.queries.get(uuid);
        if (query == null) {
            OcclusionQuery created = new OcclusionQuery();
            OcclusionQuery existing = this.queries.putIfAbsent(uuid, created);
            query = existing == null ? created : existing;
        }

        if (query.refresh) {
            query.refresh = false;
            int id = getQuery();
            if (id == 0) {
                query.executionTime = System.currentTimeMillis();
                return query.occluded;
            }

            query.nextQuery = id;
            boolean begun = false;
            try {
                GL15.glBeginQuery(this.queryMode, id);
                begun = true;
                RenderManager renderManager = this.mc.getRenderManager();
                if (renderManager == null) {
                    throw new IllegalStateException("render manager not ready");
                }
                AxisAlignedBB box = entity.getEntityBoundingBox()
                        .expand(BOUNDING_BOX_EXPANSION, BOUNDING_BOX_EXPANSION, BOUNDING_BOX_EXPANSION)
                        .offset(-((IMixinRenderManager) renderManager).getRenderPosX(),
                                -((IMixinRenderManager) renderManager).getRenderPosY(),
                                -((IMixinRenderManager) renderManager).getRenderPosZ());
                drawSelectionBoundingBox(box);
                GL15.glEndQuery(this.queryMode);
                begun = false;
            } catch (Throwable ignored) {
                if (begun) {
                    try {
                        GL15.glEndQuery(this.queryMode);
                    } catch (Throwable ignoredEnd) {
                        // The query is deleted below either way.
                    }
                }
                deleteQuery(id);
                query.nextQuery = 0;
                query.executionTime = System.currentTimeMillis();
                return false;
            }
        }

        return query.occluded;
    }

    /**
     * Removes query objects of entities that are no longer loaded.
     */
    private void cleanupQueries() {
        WorldClient world = this.mc.theWorld;
        if (world == null) {
            this.clearQueries();
            return;
        }

        Set<UUID> loaded = new HashSet<UUID>();
        for (Entity entity : world.loadedEntityList) {
            loaded.add(entity.getUniqueID());
        }

        for (Map.Entry<UUID, OcclusionQuery> entry : this.queries.entrySet()) {
            if (!loaded.contains(entry.getKey())) {
                OcclusionQuery query = entry.getValue();
                if (query.nextQuery != 0) {
                    deleteQuery(query.nextQuery);
                    query.nextQuery = 0;
                }
                this.queries.remove(entry.getKey(), query);
            }
        }
    }

    /**
     * Deletes every outstanding query object.
     */
    private void clearQueries() {
        for (OcclusionQuery query : this.queries.values()) {
            if (query.nextQuery != 0) {
                deleteQuery(query.nextQuery);
                query.nextQuery = 0;
            }
        }
        this.queries.clear();
    }

    /**
     * Draws a depth-only box for the query; color writes are disabled so nothing reaches the
     * framebuffer, and every touched state is restored.
     *
     * @param box the camera-space box.
     */
    private static void drawSelectionBoundingBox(AxisAlignedBB box) {
        boolean alphaEnabled = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean cullEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        COLOR_MASK_BUFFER.clear();
        GL11.glGetBoolean(GL11.GL_COLOR_WRITEMASK, COLOR_MASK_BUFFER);
        boolean redMask = COLOR_MASK_BUFFER.get(0) != 0;
        boolean greenMask = COLOR_MASK_BUFFER.get(1) != 0;
        boolean blueMask = COLOR_MASK_BUFFER.get(2) != 0;
        boolean alphaMask = COLOR_MASK_BUFFER.get(3) != 0;

        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
        GlStateManager.colorMask(false, false, false, false);
        try {
            Tessellator tessellator = Tessellator.getInstance();
            WorldRenderer renderer = tessellator.getWorldRenderer();
            renderer.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION);
            renderer.pos(box.maxX, box.maxY, box.maxZ).endVertex();
            renderer.pos(box.maxX, box.maxY, box.minZ).endVertex();
            renderer.pos(box.minX, box.maxY, box.maxZ).endVertex();
            renderer.pos(box.minX, box.maxY, box.minZ).endVertex();
            renderer.pos(box.minX, box.minY, box.maxZ).endVertex();
            renderer.pos(box.minX, box.minY, box.minZ).endVertex();
            renderer.pos(box.minX, box.maxY, box.minZ).endVertex();
            renderer.pos(box.minX, box.minY, box.minZ).endVertex();
            renderer.pos(box.maxX, box.maxY, box.minZ).endVertex();
            renderer.pos(box.maxX, box.minY, box.minZ).endVertex();
            renderer.pos(box.maxX, box.maxY, box.maxZ).endVertex();
            renderer.pos(box.maxX, box.minY, box.maxZ).endVertex();
            renderer.pos(box.minX, box.maxY, box.maxZ).endVertex();
            renderer.pos(box.minX, box.minY, box.maxZ).endVertex();
            renderer.pos(box.minX, box.maxY, box.maxZ).endVertex();
            renderer.pos(box.maxX, box.minY, box.maxZ).endVertex();
            renderer.pos(box.minX, box.minY, box.minZ).endVertex();
            renderer.pos(box.maxX, box.minY, box.minZ).endVertex();
            tessellator.draw();
        } finally {
            GlStateManager.depthMask(depthMask);
            GlStateManager.colorMask(redMask, greenMask, blueMask, alphaMask);
            if (alphaEnabled) {
                GlStateManager.enableAlpha();
            } else {
                GlStateManager.disableAlpha();
            }
            if (cullEnabled) {
                GlStateManager.enableCull();
            } else {
                GlStateManager.disableCull();
            }
        }
    }

    /**
     * @return a new query id, or 0 when the driver refuses to allocate one.
     */
    private static int getQuery() {
        try {
            return GL15.glGenQueries();
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /**
     * Deletes a query id without letting a driver error escape.
     *
     * @param id the query id.
     */
    private static void deleteQuery(int id) {
        try {
            GL15.glDeleteQueries(id);
        } catch (Throwable ignored) {
            // Nothing else can be done for this id.
        }
    }

    /**
     * Per-entity query state.
     */
    private static final class OcclusionQuery {

        private int nextQuery;
        private boolean refresh = true;
        private boolean occluded;
        private long executionTime;
    }
}
