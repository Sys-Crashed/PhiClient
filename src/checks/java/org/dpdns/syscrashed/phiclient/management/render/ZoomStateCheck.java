package org.dpdns.syscrashed.phiclient.management.render;

/**
 * Dependency-free checks for the camera zoom runtime state (package
 * {@code org.dpdns.syscrashed.phiclient.management.render}).
 */
public final class ZoomStateCheck {

    private ZoomStateCheck() {
    }

    /**
     * Verifies wheel direction, step size, lower/upper clamps and inactive rejection.
     *
     * @return true when the wheel contract holds.
     */
    public static boolean scrollDirectionsAndBounds() {
        ZoomState state = new ZoomState(1.0F, 0L);
        if (state.scroll(-120) || !close(state.getCurrentFactor(), 1.0F)) {
            return false;
        }
        state.beginForDivisor(2.0F);
        if (!close(state.getCurrentFactor(), 0.5F)) {
            return false;
        }
        if (!state.scroll(-120) || !close(state.getCurrentFactor(), 0.53F)) {
            return false;
        }
        if (!state.scroll(120) || !close(state.getCurrentFactor(), 0.5F)) {
            return false;
        }

        state.setCurrentFactor(0.97F);
        if (!state.scroll(-120) || !close(state.getCurrentFactor(), ZoomState.MAX_FACTOR)
                || state.scroll(-120)
                || !close(state.getCurrentFactor(), ZoomState.MAX_FACTOR)) {
            return false;
        }

        state.setCurrentFactor(0.07F);
        if (!state.scroll(120) || !close(state.getCurrentFactor(), ZoomState.MIN_FACTOR)
                || state.scroll(120)
                || !close(state.getCurrentFactor(), ZoomState.MIN_FACTOR)) {
            return false;
        }
        return !state.scroll(0);
    }

    /**
     * Verifies injected-time smooth zoom, target snap, release recovery and immediate non-smooth
     * behavior.
     *
     * @return true when animation is monotonic, bounded and deterministic.
     */
    public static boolean smoothCurveUsesInjectedTime() {
        ZoomState state = new ZoomState(1.0F, 0L);
        state.beginForDivisor(4.0F);
        state.updateAnimation(true, 5.0F, 16000000L);
        if (!close(state.getAnimationValue(), 0.958F)
                || !close(state.getFovMultiplier(true), 0.958F)
                || !close(state.getFovMultiplier(false), 0.25F)) {
            return false;
        }
        state.updateAnimation(true, 5.0F, 32000000L);
        if (!close(state.getAnimationValue(), 0.918352F)) {
            return false;
        }

        ZoomState zoomIn = new ZoomState(1.0F, 0L);
        zoomIn.beginForDivisor(4.0F);
        float previous = zoomIn.getAnimationValue();
        for (int frame = 1; frame <= 200; frame++) {
            zoomIn.updateAnimation(true, 14.0F, frame * 16000000L);
            float value = zoomIn.getAnimationValue();
            if (value > previous + 0.00001F || value < 0.25F - 0.00001F) {
                return false;
            }
            previous = value;
        }
        if (!close(zoomIn.getAnimationValue(), 0.25F)) {
            return false;
        }

        zoomIn.release();
        previous = zoomIn.getAnimationValue();
        for (int frame = 201; frame <= 400; frame++) {
            zoomIn.updateAnimation(true, 14.0F, frame * 16000000L);
            float value = zoomIn.getAnimationValue();
            if (value < previous - 0.00001F || value > 1.0F + 0.00001F) {
                return false;
            }
            previous = value;
        }
        if (!close(zoomIn.getAnimationValue(), 1.0F)
                || !close(zoomIn.getFovMultiplier(true), 1.0F)) {
            return false;
        }

        zoomIn.beginForDivisor(4.0F);
        zoomIn.updateAnimation(false, 5.0F, 6400000000L);
        return close(zoomIn.getFovMultiplier(false), 0.25F)
                && close(zoomIn.getAnimationValue(), 0.25F);
    }

    /**
     * Verifies the reference speed cap and direct snap threshold.
     *
     * @return true when extreme speeds share the same capped curve.
     */
    public static boolean speedIsCappedAndSnaps() {
        ZoomState capped = new ZoomState(1.0F, 0L);
        ZoomState extreme = new ZoomState(1.0F, 0L);
        capped.beginForDivisor(4.0F);
        extreme.beginForDivisor(4.0F);
        capped.updateAnimation(true, ZoomState.MAX_ANIMATION_SPEED, 16000000L);
        extreme.updateAnimation(true, 100.0F, 16000000L);
        return close(capped.getAnimationValue(), extreme.getAnimationValue())
                && close(ZoomState.calculateCompensation(1.0F, 1.01F, 0.1D, 16.0D),
                1.0F)
                && close(ZoomState.calculateCompensation(1.0F, 0.5F, 0.2D, 16.0D),
                0.564F);
    }

    /**
     * Verifies release, camera override ownership and cleanup reset semantics.
     *
     * @return true when every transient value restores.
     */
    public static boolean releaseAndResetRestore() {
        ZoomState state = new ZoomState(0.0F, 10L);
        state.beginForDivisor(4.0F);
        state.setCurrentFactor(0.4F);
        if (!state.captureSmoothCamera(false)
                || state.captureSmoothCamera(true)
                || !state.hasSmoothCameraOverride()
                || state.getPreviousSmoothCamera()
                || !close(state.getCurrentFactor(), 0.4F)) {
            return false;
        }
        if (!state.release()
                || state.isActive()
                || !close(state.getCurrentFactor(), 1.0F)
                || !close(state.getFovMultiplier(false), 1.0F)) {
            return false;
        }

        state.beginForDivisor(2.0F);
        state.captureSmoothCamera(true);
        state.reset(50L);
        return !state.isActive()
                && close(state.getCurrentFactor(), 1.0F)
                && close(state.getAnimationValue(), 1.0F)
                && close(state.getFovMultiplier(true), 1.0F)
                && !state.hasSmoothCameraOverride()
                && !state.getPreviousSmoothCamera();
    }

    /**
     * Verifies sub-millisecond animation timestamps advance every rendered frame instead of
     * remaining flat until a coarse wall-clock tick arrives.
     *
     * @return true when a 500 FPS-style sequence changes smoothly on every frame.
     */
    public static boolean subMillisecondFramesAdvanceSmoothly() {
        ZoomState state = new ZoomState(1.0F, 0L);
        state.beginForDivisor(4.0F);
        float previous = state.getAnimationValue();
        for (int frame = 1; frame <= 600; frame++) {
            state.updateAnimation(true, 14.0F, frame * 2100000L);
            float value = state.getAnimationValue();
            if (!(value < previous) || value < 0.25F - 0.00001F) {
                return false;
            }
            previous = value;
        }
        return close(state.getAnimationValue(), 0.25F);
    }

    /**
     * Verifies every configured zoom divisor only narrows FOV and never crosses 180 degrees,
     * which would negate the projection axes and display the world upside down.
     *
     * @return true when all configured and wheel-adjusted multipliers keep FOV upright.
     */
    public static boolean fovStaysUprightAcrossRange() {
        float[] baseFovs = {70.0F, 110.0F};
        for (int divisor = 2; divisor <= 15; divisor++) {
            ZoomState state = new ZoomState(1.0F, 0L);
            state.beginForDivisor(divisor);
            for (int wheel = -1; wheel <= 1; wheel++) {
                state.setCurrentFactor(1.0F / divisor);
                if (wheel != 0) {
                    state.scroll(wheel * 120);
                }
                float multiplier = state.getFovMultiplier(false);
                if (!(multiplier > 0.0F) || multiplier > 1.0F) {
                    return false;
                }
                for (float baseFov : baseFovs) {
                    float fov = baseFov * multiplier;
                    if (!(fov > 1.0F) || !(fov < 180.0F)) {
                        return false;
                    }
                }
            }
        }

        ZoomState defensive = new ZoomState(1.0F, 0L);
        defensive.beginForDivisor(0.25F);
        return close(defensive.getCurrentFactor(), 1.0F);
    }

    /**
     * Verifies release and wheel-out transitions request visibility refreshes while zoom-in and
     * unchanged frames do not.
     *
     * @return true when widening decisions match the restored-chunk contract.
     */
    public static boolean wideningRefreshesVisibility() {
        ZoomState state = new ZoomState(1.0F, 0L);
        state.beginForDivisor(4.0F);
        for (int frame = 1; frame <= 200; frame++) {
            state.updateAnimation(true, 14.0F, frame * 16000000L);
        }
        state.release();
        float previous = state.getFovMultiplier(true);
        int wideningFrames = 0;
        for (int frame = 201; frame <= 400; frame++) {
            state.updateAnimation(true, 14.0F, frame * 16000000L);
            float current = state.getFovMultiplier(true);
            if (ZoomState.widensView(previous, current)) {
                wideningFrames++;
            }
            previous = current;
        }
        return wideningFrames > 0
                && ZoomState.widensView(0.25F, 0.5F)
                && !ZoomState.widensView(0.5F, 0.25F)
                && !ZoomState.widensView(0.5F, 0.5F)
                && !ZoomState.widensView(Float.NaN, 1.0F)
                && close(state.getFovMultiplier(true), 1.0F);
    }

    private static boolean close(float actual, float expected) {
        return Math.abs(actual - expected) < 0.0001F;
    }
}
