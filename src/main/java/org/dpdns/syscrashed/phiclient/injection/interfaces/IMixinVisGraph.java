package org.dpdns.syscrashed.phiclient.injection.interfaces;

/**
 * Accessor interface of the {@code VisGraph} mixin (package
 * {@code org.dpdns.syscrashed.phiclient.injection.interfaces}).
 *
 * <p>{@code VisGraph} is used both for the cheap visibility query of {@code RenderGlobal} and for
 * the full chunk compilation, so the depth limit must only apply to the former. The mixin keeps a
 * per-instance flag that {@code MixinRenderGlobal} sets on the query instance.</p>
 */
public interface IMixinVisGraph {

    /**
     * Enables or disables the early-exit scan for this graph instance.
     *
     * @param limitScan true to stop after more than one visible face has been collected.
     */
    void setLimitScan(boolean limitScan);
}
