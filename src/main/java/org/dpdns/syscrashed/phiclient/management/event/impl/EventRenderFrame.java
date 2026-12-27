package org.dpdns.syscrashed.phiclient.management.event.impl;

import org.dpdns.syscrashed.phiclient.management.event.PhiEvent;

/**
 * Per-render-frame event (package
 * {@code org.dpdns.syscrashed.phiclient.management.event.impl}).
 *
 * <p>Dispatched once at the start of {@code EntityRenderer#updateCameraAndRender}. Unlike
 * {@link EventTick}, which follows Minecraft's fixed logic tick catch-up loop, this event tracks
 * the actual rendered frame rate and is safe for render-rate interpolation that writes no world
 * state.</p>
 */
public final class EventRenderFrame extends PhiEvent {
}
