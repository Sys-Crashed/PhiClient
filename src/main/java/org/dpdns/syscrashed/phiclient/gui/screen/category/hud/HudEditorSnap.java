package org.dpdns.syscrashed.phiclient.gui.screen.category.hud;

import java.util.List;

/**
 * Snapping math of the HUD editor
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.hud}).
 *
 * <p>The resolver compares the dragged element's leading edge, centre and trailing edge with the
 * viewport edges, viewport centre lines and the same three anchors of every other visible HUD
 * element. Each axis independently chooses the nearest valid candidate inside the threshold. The
 * calculation always starts from the raw pointer-derived position, so previous snapped positions
 * can never pull the pointer along or make the element stick to a guide.</p>
 */
public final class HudEditorSnap {

    private static final float EPSILON = 0.001F;

    private HudEditorSnap() {
    }

    /**
     * Resolves the snapped position of a dragged element in canvas-local coordinates.
     *
     * @param rawX          pointer-derived left coordinate before snapping.
     * @param rawY          pointer-derived top coordinate before snapping.
     * @param width         scaled element width.
     * @param height        scaled element height.
     * @param viewportWidth canvas width.
     * @param viewportHeight canvas height.
     * @param otherRects    bounding rectangles of the other visible HUD elements.
     * @param threshold     maximum snap distance on either axis.
     * @return the clamped snapped position and the reference lines that were used.
     */
    public static Result resolve(float rawX, float rawY, float width, float height,
            float viewportWidth, float viewportHeight, List<Rect> otherRects, float threshold) {
        float safeViewportWidth = Math.max(0.0F, viewportWidth);
        float safeViewportHeight = Math.max(0.0F, viewportHeight);
        float safeWidth = Math.max(0.0F, width);
        float safeHeight = Math.max(0.0F, height);
        float safeThreshold = Math.max(0.0F, threshold);

        float maxX = Math.max(0.0F, safeViewportWidth - safeWidth);
        float maxY = Math.max(0.0F, safeViewportHeight - safeHeight);
        float clampedX = clamp(rawX, 0.0F, maxX);
        float clampedY = clamp(rawY, 0.0F, maxY);

        AxisChoice xChoice = new AxisChoice(clampedX);
        AxisChoice yChoice = new AxisChoice(clampedY);

        considerAxis(xChoice, 0.0F, safeWidth, maxX, safeThreshold);
        considerAxis(xChoice, safeViewportWidth * 0.5F, safeWidth, maxX, safeThreshold);
        considerAxis(xChoice, safeViewportWidth, safeWidth, maxX, safeThreshold);
        considerAxis(yChoice, 0.0F, safeHeight, maxY, safeThreshold);
        considerAxis(yChoice, safeViewportHeight * 0.5F, safeHeight, maxY, safeThreshold);
        considerAxis(yChoice, safeViewportHeight, safeHeight, maxY, safeThreshold);

        if (otherRects != null) {
            for (Rect rect : otherRects) {
                if (rect == null) {
                    continue;
                }
                float centerX = rect.x + rect.width * 0.5F;
                float centerY = rect.y + rect.height * 0.5F;
                considerAxis(xChoice, rect.x, safeWidth, maxX, safeThreshold);
                considerAxis(xChoice, centerX, safeWidth, maxX, safeThreshold);
                considerAxis(xChoice, rect.x + rect.width, safeWidth, maxX, safeThreshold);
                considerAxis(yChoice, rect.y, safeHeight, maxY, safeThreshold);
                considerAxis(yChoice, centerY, safeHeight, maxY, safeThreshold);
                considerAxis(yChoice, rect.y + rect.height, safeHeight, maxY, safeThreshold);
            }
        }

        return new Result(clamp(xChoice.position, 0.0F, maxX),
                clamp(yChoice.position, 0.0F, maxY),
                xChoice.hasGuide, xChoice.guide,
                yChoice.hasGuide, yChoice.guide);
    }

    private static void considerAxis(AxisChoice choice, float candidate, float size,
            float maximumPosition, float threshold) {
        for (int anchorIndex = 0; anchorIndex < 3; anchorIndex++) {
            float anchor = choice.rawPosition + size * (anchorIndex * 0.5F);
            float delta = candidate - anchor;
            float distance = Math.abs(delta);
            if (distance > threshold + EPSILON
                    || (choice.hasGuide && distance >= choice.bestDistance)) {
                continue;
            }

            float adjusted = choice.rawPosition + delta;
            if (adjusted < -EPSILON || adjusted > maximumPosition + EPSILON) {
                continue;
            }

            choice.position = clamp(adjusted, 0.0F, maximumPosition);
            choice.bestDistance = distance;
            choice.guide = candidate;
            choice.hasGuide = true;
        }
    }

    private static float clamp(float value, float minimum, float maximum) {
        return value < minimum ? minimum : (value > maximum ? maximum : value);
    }

    private static final class AxisChoice {

        private final float rawPosition;
        private float position;
        private float bestDistance;
        private float guide;
        private boolean hasGuide;

        private AxisChoice(float rawPosition) {
            this.rawPosition = rawPosition;
            this.position = rawPosition;
            this.bestDistance = Float.POSITIVE_INFINITY;
        }
    }

    /**
     * Bounding rectangle of another visible HUD element in canvas-local coordinates.
     */
    public static final class Rect {

        private final float x;
        private final float y;
        private final float width;
        private final float height;

        /**
         * @param x      the left coordinate.
         * @param y      the top coordinate.
         * @param width  the width.
         * @param height the height.
         */
        public Rect(float x, float y, float width, float height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }

    /**
     * Resolved position and optional reference lines.
     */
    public static final class Result {

        private final float x;
        private final float y;
        private final boolean hasGuideX;
        private final float guideX;
        private final boolean hasGuideY;
        private final float guideY;

        private Result(float x, float y, boolean hasGuideX, float guideX,
                boolean hasGuideY, float guideY) {
            this.x = x;
            this.y = y;
            this.hasGuideX = hasGuideX;
            this.guideX = guideX;
            this.hasGuideY = hasGuideY;
            this.guideY = guideY;
        }

        /** @return the snapped left coordinate. */
        public float getX() {
            return this.x;
        }

        /** @return the snapped top coordinate. */
        public float getY() {
            return this.y;
        }

        /** @return true when a vertical reference line was snapped. */
        public boolean hasGuideX() {
            return this.hasGuideX;
        }

        /** @return the vertical reference line in canvas-local coordinates. */
        public float getGuideX() {
            return this.guideX;
        }

        /** @return true when a horizontal reference line was snapped. */
        public boolean hasGuideY() {
            return this.hasGuideY;
        }

        /** @return the horizontal reference line in canvas-local coordinates. */
        public float getGuideY() {
            return this.guideY;
        }
    }
}
