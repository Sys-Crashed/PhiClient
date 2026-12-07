package org.dpdns.syscrashed.phiclient.injection.interfaces;

/**
 * Read access to the camera position of {@code RenderManager} (package
 * {@code org.dpdns.syscrashed.phiclient.injection.interfaces}).
 *
 * <p>The entity occlusion query draws an axis-aligned box in camera space, so the world-space
 * bounding box has to be offset by the render position. Vanilla keeps those fields private and
 * exposes only a setter, hence this accessor.</p>
 */
public interface IMixinRenderManager {

    /**
     * @return the camera X position used by the current render pass.
     */
    double getRenderPosX();

    /**
     * @return the camera Y position used by the current render pass.
     */
    double getRenderPosY();

    /**
     * @return the camera Z position used by the current render pass.
     */
    double getRenderPosZ();
}
