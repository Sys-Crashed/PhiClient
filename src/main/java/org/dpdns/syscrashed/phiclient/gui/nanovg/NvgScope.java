package org.dpdns.syscrashed.phiclient.gui.nanovg;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;

/**
 * The sheared coordinate system of the interface
 * (package {@code org.dpdns.syscrashed.phiclient.gui.nanovg}).
 *
 * <p>The whole interface leans to the right, so nearly every drawing operation happens in a sheared
 * coordinate system: the y axis is tilted by {@link PhiSkew#SHEAR_DEGREES}, which turns an axis
 * aligned rectangle into the parallelogram of the design. The scope bundles the three steps that always
 * belong together - {@code save}, {@code translate} and {@code skewX} - and their counterparts, so a
 * call site cannot leave the shear unbalanced.</p>
 *
 * <p>Two entry points exist, because the origin of the sheared system is chosen differently:</p>
 * <ul>
 *   <li>{@link #pushSkewed(State, float, float)} - the origin is the top left corner of the
 *       shape. The scissor rectangles of the interface are expressed in this system (a scissor is
 *       axis aligned, so under the shear it loses {@code SLOPE * height} on the slanted sides).</li>
 *   <li>{@link #pushShape(State, float, float, float)} - the origin is the top left corner of
 *       the <em>content</em> rectangle, that is the top left corner of the shape shifted by the shear
 *       offset. Everything that is drawn directly in the shape (its background, its text) uses this
 *       system, so that all of it shares one column.</li>
 * </ul>
 */
public final class NvgScope {

    /**
     * The state operations of the NanoVG canvas.
     *
     * <p>The sheared coordinate system of the interface needs the save / restore pair and the two
     * transformations. Both the facade and the shape renderer can enter that system, so the
     * operations live in an interface instead of in one concrete class - the scope does not have to
     * know which of them it is driving.</p>
     */
    public interface State {

        /** Saves the current NanoVG state (push). */
        void save();

        /** Restores the last saved NanoVG state (pop). */
        void restore();

        /**
         * @param x the x of the translation.
         * @param y the y of the translation.
         */
        void translate(float x, float y);

        /**
         * @param degrees the angle of the shear.
         */
        void skewX(float degrees);
    }

    private NvgScope() {
    }

    /**
     * Enters the sheared coordinate system of a shape, saving the previous state.
     *
     * @param nvg the NanoVG drawing context.
     * @param x   the left x of the shape.
     * @param y   the top y of the shape.
     */
    public static void pushSkewed(State nvg, float x, float y) {
        nvg.save();
        skewTo(nvg, x, y);
    }

    /**
     * Enters the sheared coordinate system of the content rectangle of a shape, saving the previous
     * state.
     *
     * @param nvg    the NanoVG drawing context.
     * @param x      the left x of the shape.
     * @param y      the top y of the shape.
     * @param height the height of the shape (the shear offset depends on it).
     */
    public static void pushShape(State nvg, float x, float y, float height) {
        nvg.save();
        skewTo(nvg, x + PhiSkew.offset(height), y);
    }

    /**
     * Leaves the sheared coordinate system again; the saved state stays active.
     *
     * @param nvg the NanoVG drawing context.
     * @param x   the left x the system was entered with.
     * @param y   the top y the system was entered with.
     */
    public static void popSkewed(State nvg, float x, float y) {
        unskewFrom(nvg, x, y);
    }

    /**
     * Leaves the saved state.
     *
     * @param nvg the NanoVG drawing context.
     */
    public static void pop(State nvg) {
        nvg.restore();
    }

    /**
     * Moves the origin to the given point and tilts the axes.
     *
     * @param nvg the NanoVG drawing context.
     * @param x   the new origin x.
     * @param y   the new origin y.
     */
    public static void skewTo(State nvg, float x, float y) {
        nvg.translate(x, y);
        nvg.skewX(PhiSkew.SHEAR_DEGREES);
    }

    /**
     * Tilt the axes back and restores the previous origin.
     *
     * @param nvg the NanoVG drawing context.
     * @param x   the origin x the system was entered with.
     * @param y   the origin y the system was entered with.
     */
    public static void unskewFrom(State nvg, float x, float y) {
        nvg.skewX(-PhiSkew.SHEAR_DEGREES);
        nvg.translate(-x, -y);
    }
}
