package org.dpdns.syscrashed.phiclient.gui.component;

/**
 * Exposes the package-private press curve to the dependency-free check runner
 * (package {@code org.dpdns.syscrashed.phiclient.gui.component}).
 */
public final class PressScaleCheck {

    private PressScaleCheck() {
    }

    /**
     * Evaluates the press scale at a known elapsed time.
     *
     * @param elapsedMillis elapsed milliseconds since the press began.
     * @return the scale at that instant.
     */
    public static float scaleAt(long elapsedMillis) {
        return PhiComponent.pressScaleForElapsed(elapsedMillis);
    }
}
