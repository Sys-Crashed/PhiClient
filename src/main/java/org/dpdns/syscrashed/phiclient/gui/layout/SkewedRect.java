package org.dpdns.syscrashed.phiclient.gui.layout;

/**
 * The content rectangle of a slanted shape (package {@code org.dpdns.syscrashed.phiclient.gui.layout}).
 *
 * <p>Every element of the interface is a parallelogram that leans to the right (see {@link PhiSkew}).
 * Because the shape leans, its content column is not a plain axis aligned rectangle: the left edge of
 * the column follows the slanted left edge of the shape, the right edge the slanted right edge. This
 * value object bundles the shape and its padding and derives the content edges from it, so a call site
 * cannot mix up the shape's height (which the offset depends on) with its width.</p>
 *
 * <p>The object is immutable; it is meant to be built once per layout pass and then queried.</p>
 */
public final class SkewedRect {

    private final float x;
    private final float y;
    private final float width;
    private final float height;
    private final float padding;

    /**
     * @param x       the left x of the bounding box of the shape.
     * @param y       the top y of the bounding box of the shape.
     * @param width   the width of the shape.
     * @param height  the height of the shape.
     * @param padding the inset between the shape and its content.
     */
    public SkewedRect(float x, float y, float width, float height, float padding) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.padding = padding;
    }

    /**
     * @return the left x of the bounding box of the shape.
     */
    public float x() {
        return this.x;
    }

    /**
     * @return the top y of the bounding box of the shape.
     */
    public float y() {
        return this.y;
    }

    /**
     * @return the width of the shape.
     */
    public float width() {
        return this.width;
    }

    /**
     * @return the height of the shape.
     */
    public float height() {
        return this.height;
    }

    /**
     * @return the inset between the shape and its content.
     */
    public float padding() {
        return this.padding;
    }

    /**
     * @return the top y of the content column.
     */
    public float top() {
        return this.y;
    }

    /**
     * @return the bottom y of the content column.
     */
    public float bottom() {
        return this.y + this.height;
    }

    /**
     * The left edge of the content rectangle: the top left corner of the shape plus the padding.
     *
     * @return the left x of the content column.
     */
    public float contentLeft() {
        return PhiSkew.contentLeft(this.x, this.height, this.padding);
    }

    /**
     * The right edge of the content rectangle: the bottom right corner of the shape minus the padding.
     *
     * @return the right x of the content column.
     */
    public float contentRight() {
        return PhiSkew.contentRight(this.x, this.width, this.padding);
    }

    /**
     * @return the width of the content column.
     */
    public float contentWidth() {
        return contentRight() - contentLeft();
    }

    /**
     * @param pointY the absolute vertical position to evaluate.
     * @return the horizontal position of the slanted left edge of the shape.
     */
    public float leftEdgeAt(float pointY) {
        return PhiSkew.leftEdgeAt(this.x, this.y, this.height, pointY);
    }

    /**
     * @param pointY the absolute vertical position to evaluate.
     * @return the horizontal position of the slanted right edge of the shape.
     */
    public float rightEdgeAt(float pointY) {
        return PhiSkew.rightEdgeAt(this.x, this.width, this.y, this.height, pointY);
    }

    /**
     * The left edge of the content column at a given vertical position: the slanted left edge of the
     * shape plus the padding.
     *
     * @param pointY the absolute vertical position to evaluate.
     * @return the left x of the content column at that height.
     */
    public float contentLeftAt(float pointY) {
        return leftEdgeAt(pointY) + this.padding;
    }

    /**
     * The right edge of the content column at a given vertical position: the slanted right edge of the
     * shape minus the padding.
     *
     * @param pointY the absolute vertical position to evaluate.
     * @return the right x of the content column at that height.
     */
    public float contentRightAt(float pointY) {
        return rightEdgeAt(pointY) - this.padding;
    }

    /**
     * @param pointX the point x.
     * @param pointY the point y.
     * @return true if the point lies inside the shape.
     */
    public boolean contains(float pointX, float pointY) {
        return PhiSkew.contains(pointX, pointY, this.x, this.y, this.width, this.height);
    }
}
