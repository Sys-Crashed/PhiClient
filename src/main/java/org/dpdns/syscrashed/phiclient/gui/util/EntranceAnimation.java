package org.dpdns.syscrashed.phiclient.gui.util;

/**
 * The shared entrance of the panels
 * (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 *
 * <p>A panel enters the screen by scaling up a little (94 to 100 percent), sliding up by 38 design
 * pixels and fading in. The hub window, the page that slides in after a navigation switch and the
 * modal dialogs of the music page share this entrance, so the numbers live here and not in three
 * different places.</p>
 */
public final class EntranceAnimation {

    /** The scale a panel has at the start of its entrance. */
    public static final float START_SCALE = 0.94F;

    /** How far a panel slides up while it enters (in design pixels). */
    public static final float RISE = 38.0F;

    private EntranceAnimation() {
    }

    /**
     * @param progress the progress of the entrance.
     * @return the scale of the panel at that progress.
     */
    public static float scale(float progress) {
        return START_SCALE + (1.0F - START_SCALE) * progress;
    }

    /**
     * @param progress the progress of the entrance.
     * @return the rise of the panel at that progress (in design pixels).
     */
    public static float rise(float progress) {
        return (1.0F - progress) * RISE;
    }

    /**
     * @param value a linear progress.
     * @return the easeOutCubic of that progress (the curve of the entrance).
     */
    public static float easeOutCubic(float value) {
        float v = Math.max(0.0F, Math.min(1.0F, value));
        float inverse = 1.0F - v;
        return 1.0F - inverse * inverse * inverse;
    }
}