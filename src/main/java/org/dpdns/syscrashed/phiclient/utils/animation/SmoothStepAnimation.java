package org.dpdns.syscrashed.phiclient.utils.animation;

/**
 * Smoothstep interpolation (package {@code org.dpdns.syscrashed.phiclient.utils.animation}).
 *
 * <p>Maps a normalized progress in {@code [0, 1]} through {@code 3t^2 - 2t^3}. The curve starts
 * and ends with zero velocity, which gives page transitions a soft departure and a soft landing
 * without the fast initial snap of ease-out cubic.</p>
 */
public class SmoothStepAnimation extends Animation {

    public SmoothStepAnimation(int duration, double endPoint) {
        super(duration, endPoint);
    }

    @Override
    protected double getEquation(double t) {
        double squared = t * t;
        return squared * (3.0D - 2.0D * t);
    }
}
