package org.dpdns.syscrashed.phiclient.gui.icon;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.lwjgl.nanovg.NanoVG;

/**
 * The vector icons used by the PhiClient navigation bar
 * (package {@code org.dpdns.syscrashed.phiclient.gui.icon}).
 *
 * <p>Every icon is a pure vector drawing - there is no image resource involved. The icons are built
 * from strokes and filled shapes so that they inherit the color of the current state (dim by default,
 * accent when the entry is selected).</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #draw(NanoVGManager, float, float, float, int)} - renders the icon (implemented by every
 *       constant).</li>
 * </ul>
 */
public enum PhiIcons implements PhiIcon {

    /** Home - a simple house outline. */
    HOME {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = size * 0.085F;

            // Roof.
            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.46F, centerY - size * 0.02F);
            nvg.lineTo(centerX, centerY - size * 0.46F);
            nvg.lineTo(centerX + size * 0.46F, centerY - size * 0.02F);
            nvg.strokePath(color, w);

            // Body.
            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.28F, centerY - size * 0.12F);
            nvg.lineTo(centerX - size * 0.28F, centerY + size * 0.40F);
            nvg.lineTo(centerX + size * 0.28F, centerY + size * 0.40F);
            nvg.lineTo(centerX + size * 0.28F, centerY - size * 0.12F);
            nvg.closePath();
            nvg.strokePath(color, w);

            // Door.
            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.09F, centerY + size * 0.40F);
            nvg.lineTo(centerX - size * 0.09F, centerY + size * 0.14F);
            nvg.lineTo(centerX + size * 0.09F, centerY + size * 0.14F);
            nvg.lineTo(centerX + size * 0.09F, centerY + size * 0.40F);
            nvg.strokePath(color, w);
        }
    },

    /** Module - three stacked slanted bars (the shape family of the UI). */
    MODULES {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float barHeight = size * 0.16F;
            float gap = size * 0.10F;

            for (int i = 0; i < 3; i++) {
                float top = centerY - size * 0.34F + i * (barHeight + gap);
                float width = size * 0.72F - i * size * 0.14F;
                nvg.drawSkewRect(centerX - width * 0.5F, top, width, barHeight, size * 0.10F, color);
            }
        }
    },

    /** Music - a single eighth note. */
    MUSIC {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = size * 0.085F;

            // Note head.
            nvg.drawCircle(centerX - size * 0.18F, centerY + size * 0.28F, size * 0.16F, color);

            // Stem.
            nvg.drawLine(centerX - size * 0.02F, centerY + size * 0.28F,
                    centerX - size * 0.02F, centerY - size * 0.40F, color, w);

            // Flag.
            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.02F, centerY - size * 0.40F);
            nvg.lineTo(centerX + size * 0.30F, centerY - size * 0.26F);
            nvg.lineTo(centerX + size * 0.30F, centerY - size * 0.02F);
            nvg.strokePath(color, w);
        }
    },

    /** Settings - three sliders with knobs. */
    SETTINGS {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = size * 0.085F;
            float half = size * 0.40F;

            for (int i = 0; i < 3; i++) {
                float y = centerY - size * 0.28F + i * size * 0.28F;
                float knob = centerX + (i == 1 ? size * 0.16F : (i == 0 ? -size * 0.12F : -size * 0.04F));

                nvg.drawLine(centerX - half, y, centerX + half, y, color, w);
                nvg.drawCircle(knob, y, size * 0.11F, color);
            }
        }
    },

    /**
     * More settings - a gear wheel. It marks the modules whose parameters can be adjusted: the wheel
     * is drawn as eight teeth around a ring with a hole in the middle.
     */
    MORE_SETTINGS {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float ringRadius = size * 0.25F;
            float ringWidth = Math.max(1.2F, size * 0.13F);
            float toothStart = size * 0.29F;
            float toothEnd = size * 0.40F;
            float toothWidth = Math.max(1.1F, size * 0.11F);
            float toothCap = size * 0.055F;

            // Thick ring and rounded teeth form one compact cog instead of a thin sun-like outline.
            nvg.beginPath();
            nvg.arc(centerX, centerY, ringRadius, 0.0F, (float) (Math.PI * 2.0D), NanoVG.NVG_CW);
            nvg.strokePath(color, ringWidth);

            for (int i = 0; i < 8; i++) {
                float angle = (float) (i * Math.PI / 4.0D);
                float cos = (float) Math.cos(angle);
                float sin = (float) Math.sin(angle);
                nvg.drawLine(centerX + cos * toothStart, centerY + sin * toothStart,
                        centerX + cos * toothEnd, centerY + sin * toothEnd, color, toothWidth);
                nvg.drawCircle(centerX + cos * toothEnd, centerY + sin * toothEnd, toothCap, color);
            }
        }
    },

    /** Reset - a circular arrow that restores the default values of a module. */
    RESET {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = size * 0.085F;
            float radius = size * 0.30F;

            // The open ring (most of a circle).
            nvg.beginPath();
            nvg.arc(centerX, centerY, radius, (float) (Math.PI * 0.2D), (float) (Math.PI * 1.7D), NanoVG.NVG_CW);
            nvg.strokePath(color, w);

            // The arrow head at the end of the ring.
            nvg.beginPath();
            nvg.moveTo(centerX + radius * 0.98F, centerY - radius * 0.20F);
            nvg.lineTo(centerX + radius * 0.62F, centerY - radius * 0.40F);
            nvg.lineTo(centerX + radius * 0.84F, centerY + radius * 0.14F);
            nvg.closePath();
            nvg.fillPath(color);
        }
    },

    /** HUD - a layout box with a widget inside. */
    HUD {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = size * 0.085F;
            float halfWidth = size * 0.42F;
            float halfHeight = size * 0.32F;

            // Frame.
            nvg.beginPath();
            nvg.moveTo(centerX - halfWidth, centerY - halfHeight);
            nvg.lineTo(centerX + halfWidth, centerY - halfHeight);
            nvg.lineTo(centerX + halfWidth, centerY + halfHeight);
            nvg.lineTo(centerX - halfWidth, centerY + halfHeight);
            nvg.closePath();
            nvg.strokePath(color, w);

            // Divider.
            nvg.drawLine(centerX - halfWidth, centerY - size * 0.04F, centerX + halfWidth, centerY - size * 0.04F, color, w);

            // Widget.
            nvg.drawSkewRect(centerX - halfWidth + size * 0.08F, centerY + size * 0.04F,
                    size * 0.30F, size * 0.20F, size * 0.08F, color);
        }
    },

    /** Frame rate - a speedometer arc with a needle. */
    GAUGE {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float centerYOffset = size * 0.10F;
            float radius = size * 0.35F;
            float lineWidth = Math.max(1.2F, size * 0.085F);
            int soft = PhiTheme.withAlpha(color, 0.14F);
            int secondary = PhiTheme.withAlpha(color, 0.48F);

            nvg.drawCircle(centerX, centerY, size * 0.46F, soft);

            nvg.beginPath();
            nvg.arc(centerX, centerY + centerYOffset, radius,
                    (float) (Math.PI * 0.80D), (float) (Math.PI * 2.20D), NanoVG.NVG_CW);
            nvg.strokePath(color, lineWidth);

            if (size >= 26.0F) {
                for (int i = 0; i < 5; i++) {
                    double angle = Math.PI * (0.88D + i * 0.31D);
                    float cos = (float) Math.cos(angle);
                    float sin = (float) Math.sin(angle);
                    float inner = radius * 0.78F;
                    float outer = radius * 0.92F;
                    nvg.drawLine(centerX + cos * inner, centerY + centerYOffset + sin * inner,
                            centerX + cos * outer, centerY + centerYOffset + sin * outer,
                            secondary, Math.max(1.0F, size * 0.035F));
                }
            }

            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.05F, centerY + centerYOffset + size * 0.025F);
            nvg.lineTo(centerX + size * 0.06F, centerY + centerYOffset - size * 0.015F);
            nvg.lineTo(centerX + size * 0.25F, centerY - size * 0.21F);
            nvg.closePath();
            nvg.fillPath(color);
            nvg.drawCircle(centerX, centerY + centerYOffset, size * 0.095F, color);
            nvg.drawCircle(centerX, centerY + centerYOffset, size * 0.038F, soft);
        }
    },

    /** Clicks per second - a mouse with its two primary buttons. */
    MOUSE {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float lineWidth = Math.max(1.0F, size * 0.08F);
            float halfWidth = size * 0.28F;
            float halfHeight = size * 0.40F;
            float radius = size * 0.24F;
            int soft = PhiTheme.withAlpha(color, 0.16F);
            int button = PhiTheme.withAlpha(color, 0.58F);

            nvg.drawRoundedRect(centerX - halfWidth, centerY - halfHeight,
                    halfWidth * 2.0F, halfHeight * 2.0F, radius, soft);
            nvg.drawRoundedRectVarying(centerX - halfWidth + lineWidth, centerY - halfHeight + lineWidth,
                    halfWidth - lineWidth * 1.2F, size * 0.28F, radius * 0.72F, radius * 0.45F,
                    size * 0.04F, size * 0.04F, button);

            nvg.beginPath();
            nvg.addRoundedRect(centerX - halfWidth, centerY - halfHeight,
                    halfWidth * 2.0F, halfHeight * 2.0F, radius);
            nvg.strokePath(color, lineWidth);

            nvg.drawLine(centerX, centerY - halfHeight, centerX, centerY - size * 0.04F, color, lineWidth);
            nvg.drawLine(centerX - halfWidth, centerY - size * 0.04F,
                    centerX + halfWidth, centerY - size * 0.04F, color, lineWidth);
            nvg.drawRoundedRect(centerX - size * 0.04F, centerY - size * 0.26F,
                    size * 0.08F, size * 0.16F, size * 0.04F, color);
        }
    },

    /** Fullbright - a sun with short rays. */
    SUN {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float lineWidth = Math.max(1.2F, size * 0.075F);
            int soft = PhiTheme.withAlpha(color, 0.13F);
            int ring = PhiTheme.withAlpha(color, 0.42F);

            nvg.drawCircle(centerX, centerY, size * 0.47F, soft);
            nvg.drawCircle(centerX, centerY, size * 0.17F, color);
            nvg.beginPath();
            nvg.arc(centerX, centerY, size * 0.25F, 0.0F, (float) (Math.PI * 2.0D), NanoVG.NVG_CW);
            nvg.strokePath(ring, Math.max(1.0F, size * 0.038F));

            for (int i = 0; i < 8; i++) {
                float angle = (float) (i * Math.PI / 4.0D);
                float cos = (float) Math.cos(angle);
                float sin = (float) Math.sin(angle);
                float start = size * 0.31F;
                float end = size * 0.42F;
                nvg.drawLine(centerX + cos * start, centerY + sin * start,
                        centerX + cos * end, centerY + sin * end,
                        color, lineWidth);
                nvg.drawCircle(centerX + cos * end, centerY + sin * end,
                        Math.max(0.9F, size * 0.0375F), color);
            }
        }
    },

    /** Keystrokes - a compact keyboard with two key rows and a space bar. */
    KEYBOARD {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float lineWidth = Math.max(1.0F, size * 0.075F);
            float halfWidth = size * 0.44F;
            float halfHeight = size * 0.31F;
            float radius = size * 0.09F;
            int soft = PhiTheme.withAlpha(color, 0.15F);
            int key = PhiTheme.withAlpha(color, 0.90F);

            nvg.drawRoundedRect(centerX - halfWidth, centerY - halfHeight,
                    halfWidth * 2.0F, halfHeight * 2.0F, radius, soft);
            nvg.beginPath();
            nvg.addRoundedRect(centerX - halfWidth, centerY - halfHeight,
                    halfWidth * 2.0F, halfHeight * 2.0F, radius);
            nvg.strokePath(color, lineWidth);

            float keyWidth = size * 0.13F;
            float keyHeight = size * 0.085F;
            float keyGap = size * 0.04F;
            float rowWidth = keyWidth * 3.0F + keyGap * 2.0F;
            float keyLeft = centerX - rowWidth * 0.5F;
            for (int row = 0; row < 2; row++) {
                float y = centerY - size * 0.16F + row * (keyHeight + keyGap * 0.7F);
                for (int column = 0; column < 3; column++) {
                    float x = keyLeft + column * (keyWidth + keyGap);
                    nvg.drawRoundedRect(x, y, keyWidth, keyHeight,
                            Math.max(0.8F, size * 0.025F), key);
                }
            }
            nvg.drawRoundedRect(centerX - size * 0.20F, centerY + size * 0.12F, size * 0.40F,
                    keyHeight, Math.max(0.8F, size * 0.025F), key);
        }
    },

    /** Previous track - a bar at the left and a triangle pointing left. */
    PREVIOUS {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            nvg.drawRect(centerX - size * 0.40F, centerY - size * 0.30F, size * 0.12F, size * 0.60F, color);

            nvg.beginPath();
            nvg.moveTo(centerX + size * 0.06F, centerY - size * 0.30F);
            nvg.lineTo(centerX + size * 0.06F, centerY + size * 0.30F);
            nvg.lineTo(centerX - size * 0.36F, centerY);
            nvg.closePath();
            nvg.fillPath(color);
        }
    },

    /** Play - a triangle pointing right. */
    PLAY {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.30F, centerY - size * 0.36F);
            nvg.lineTo(centerX - size * 0.30F, centerY + size * 0.36F);
            nvg.lineTo(centerX + size * 0.36F, centerY);
            nvg.closePath();
            nvg.fillPath(color);
        }
    },

    /** Pause - two vertical bars. */
    PAUSE {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            nvg.drawRect(centerX - size * 0.28F, centerY - size * 0.34F, size * 0.20F, size * 0.68F, color);
            nvg.drawRect(centerX + size * 0.08F, centerY - size * 0.34F, size * 0.20F, size * 0.68F, color);
        }
    },

    /** Next track - a triangle pointing right and a bar at the right. */
    NEXT {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.06F, centerY - size * 0.30F);
            nvg.lineTo(centerX - size * 0.06F, centerY + size * 0.30F);
            nvg.lineTo(centerX + size * 0.36F, centerY);
            nvg.closePath();
            nvg.fillPath(color);

            nvg.drawRect(centerX + size * 0.28F, centerY - size * 0.30F, size * 0.12F, size * 0.60F, color);
        }
    },

    /** Contrast - a circle with a diagonal bar (the symbol of the theme switch). */
    CONTRAST {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float radius = size * 0.38F;
            float thickness = Math.max(1.0F, size * 0.09F);

            nvg.beginPath();
            nvg.arc(centerX, centerY, radius, 0.0F, (float) (Math.PI * 2.0D), NanoVG.NVG_CW);
            nvg.strokePath(color, thickness);

            nvg.drawLine(centerX - radius * 0.72F, centerY + radius * 0.72F,
                    centerX + radius * 0.72F, centerY - radius * 0.72F, color, thickness);
        }
    },

    /**
     * GitHub - the official mark of the repository (octicons, MIT license). In contrast to the other
     * icons it is a resource: the SVG is rasterized once and tinted with the color of the state.
     */
    GITHUB {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            int image = nvg.getSvgImage(GITHUB_MARK, size * 2.0F, color);

            if (image == 0) {
                return;
            }

            nvg.drawImage(image, centerX - size * 0.5F, centerY - size * 0.5F, size, size, 1.0F);
        }
    },

    /** Favorite - the outline of a five pointed star (the track is not favorited yet). */
    FAVORITE {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float outer = size * 0.46F;

            nvg.beginPath();
            starPoints(nvg, centerX, centerY, outer, outer * 0.40F);
            nvg.closePath();
            nvg.strokePath(color, Math.max(1.0F, size * 0.085F));
        }
    },

    /** Favorite - a filled five pointed star (the track is favorited). */
    FAVORITE_FILLED {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            // Fill the star as a fan of convex triangles. The trimmed renderer can reduce a concave
            // polygon to its bounding box; ten triangles preserve the exact same five-point shape.
            float outer = size * 0.46F;
            float inner = outer * 0.40F;
            for (int i = 0; i < 10; i++) {
                double angleA = -Math.PI / 2.0D + i * Math.PI / 5.0D;
                double angleB = -Math.PI / 2.0D + (i + 1) * Math.PI / 5.0D;
                float radiusA = (i % 2 == 0) ? outer : inner;
                float radiusB = (i % 2 == 0) ? inner : outer;
                float ax = centerX + (float) Math.cos(angleA) * radiusA;
                float ay = centerY + (float) Math.sin(angleA) * radiusA;
                float bx = centerX + (float) Math.cos(angleB) * radiusB;
                float by = centerY + (float) Math.sin(angleB) * radiusB;
                nvg.beginPath();
                nvg.moveTo(centerX, centerY);
                nvg.lineTo(ax, ay);
                nvg.lineTo(bx, by);
                nvg.closePath();
                nvg.fillPath(color);
            }
        }
    },

    /** Shuffle - two crossing paths with arrow heads (pseudo random order). */
    SHUFFLE {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = size * 0.085F;

            // Upper path: left low to right high, then bends down.
            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.42F, centerY - size * 0.22F);
            nvg.lineTo(centerX - size * 0.12F, centerY - size * 0.22F);
            nvg.lineTo(centerX + size * 0.12F, centerY + size * 0.22F);
            nvg.lineTo(centerX + size * 0.30F, centerY + size * 0.22F);
            nvg.strokePath(color, w);

            // Lower path: left high to right low, then bends up.
            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.42F, centerY + size * 0.22F);
            nvg.lineTo(centerX - size * 0.12F, centerY + size * 0.22F);
            nvg.lineTo(centerX + size * 0.12F, centerY - size * 0.22F);
            nvg.lineTo(centerX + size * 0.30F, centerY - size * 0.22F);
            nvg.strokePath(color, w);

            // Arrow heads at the two right ends.
            nvg.beginPath();
            nvg.moveTo(centerX + size * 0.16F, centerY - size * 0.36F);
            nvg.lineTo(centerX + size * 0.42F, centerY - size * 0.22F);
            nvg.lineTo(centerX + size * 0.16F, centerY - size * 0.08F);
            nvg.strokePath(color, w);

            nvg.beginPath();
            nvg.moveTo(centerX + size * 0.16F, centerY + size * 0.08F);
            nvg.lineTo(centerX + size * 0.42F, centerY + size * 0.22F);
            nvg.lineTo(centerX + size * 0.16F, centerY + size * 0.36F);
            nvg.strokePath(color, w);
        }
    },

    /** Sequential loop - a rectangular cycle with an arrow head. */
    REPEAT {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = size * 0.085F;
            float halfW = size * 0.38F;
            float halfH = size * 0.26F;

            // The open rectangle (three sides).
            nvg.beginPath();
            nvg.moveTo(centerX + halfW, centerY - halfH);
            nvg.lineTo(centerX - halfW, centerY - halfH);
            nvg.lineTo(centerX - halfW, centerY + halfH);
            nvg.lineTo(centerX + halfW, centerY + halfH);
            nvg.strokePath(color, w);

            // Right side up to the arrow.
            nvg.drawLine(centerX + halfW, centerY + halfH, centerX + halfW, centerY - size * 0.06F, color, w);

            // Arrow head pointing up.
            nvg.beginPath();
            nvg.moveTo(centerX + halfW - size * 0.14F, centerY - size * 0.06F);
            nvg.lineTo(centerX + halfW, centerY - halfH - size * 0.06F);
            nvg.lineTo(centerX + halfW + size * 0.14F, centerY - size * 0.06F);
            nvg.strokePath(color, w);
        }
    },

    /** Single loop - the cycle of {@link #REPEAT} with a "1" bar in the middle. */
    REPEAT_ONE {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            PhiIcons.REPEAT.draw(nvg, centerX, centerY, size, color);

            // The small "1": a stem with a foot and a flag.
            nvg.drawLine(centerX, centerY - size * 0.10F, centerX, centerY + size * 0.16F, color, size * 0.075F);
            nvg.drawLine(centerX - size * 0.08F, centerY - size * 0.02F, centerX, centerY - size * 0.10F,
                    color, size * 0.075F);
        }
    },

    /** Volume - a speaker with one sound wave. */
    VOLUME {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = Math.max(1.0F, size * 0.09F);

            // The speaker: an upright box plus two convex triangles for the cone. Splitting the
            // concave outline keeps the small icon from collapsing into a solid rectangle.
            nvg.drawRect(centerX - size * 0.42F, centerY - size * 0.13F,
                    size * 0.18F, size * 0.26F, color);

            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.24F, centerY - size * 0.13F);
            nvg.lineTo(centerX - size * 0.02F, centerY - size * 0.34F);
            nvg.lineTo(centerX - size * 0.02F, centerY + size * 0.34F);
            nvg.closePath();
            nvg.fillPath(color);

            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.24F, centerY - size * 0.13F);
            nvg.lineTo(centerX - size * 0.02F, centerY + size * 0.34F);
            nvg.lineTo(centerX - size * 0.24F, centerY + size * 0.13F);
            nvg.closePath();
            nvg.fillPath(color);

            // A single sound wave - more waves only blur into a block at the small icon size.
            nvg.beginPath();
            nvg.arc(centerX - size * 0.02F, centerY, size * 0.24F,
                    (float) (-Math.PI * 0.36D), (float) (Math.PI * 0.36D), NanoVG.NVG_CW);
            nvg.strokePath(color, w);
        }
    },

    /** Plus - a cross (add a song / create a playlist). */
    PLUS {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = size * 0.10F;
            float half = size * 0.34F;

            nvg.drawLine(centerX - half, centerY, centerX + half, centerY, color, w);
            nvg.drawLine(centerX, centerY - half, centerX, centerY + half, color, w);
        }
    },

    /** Search - a magnifying glass. */
    SEARCH {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = size * 0.09F;

            nvg.beginPath();
            nvg.arc(centerX - size * 0.08F, centerY - size * 0.08F, size * 0.28F,
                    0.0F, (float) (Math.PI * 2.0D), NanoVG.NVG_CW);
            nvg.strokePath(color, w);

            nvg.drawLine(centerX + size * 0.12F, centerY + size * 0.12F,
                    centerX + size * 0.40F, centerY + size * 0.40F, color, w);
        }
    },

    /** Folder - opens the music folder in the system file manager. */
    FOLDER {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = size * 0.085F;

            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.42F, centerY + size * 0.32F);
            nvg.lineTo(centerX - size * 0.42F, centerY - size * 0.30F);
            nvg.lineTo(centerX - size * 0.08F, centerY - size * 0.30F);
            nvg.lineTo(centerX + size * 0.04F, centerY - size * 0.16F);
            nvg.lineTo(centerX + size * 0.42F, centerY - size * 0.16F);
            nvg.lineTo(centerX + size * 0.42F, centerY + size * 0.32F);
            nvg.closePath();
            nvg.strokePath(color, w);
        }
    },

    /** Playlist - three lines with a small note on the last one. */
    PLAYLIST {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = size * 0.085F;
            float left = centerX - size * 0.40F;
            float right = centerX + size * 0.40F;

            nvg.drawLine(left, centerY - size * 0.26F, right, centerY - size * 0.26F, color, w);
            nvg.drawLine(left, centerY, right, centerY, color, w);
            nvg.drawLine(left, centerY + size * 0.26F, centerX + size * 0.10F, centerY + size * 0.26F, color, w);

            // Small note head on the last line.
            nvg.drawCircle(centerX + size * 0.28F, centerY + size * 0.26F, size * 0.10F, color);
        }
    },

    /** Delete - a trash can. */
    DELETE {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = Math.max(1.0F, size * 0.085F);

            // The handle above the lid.
            nvg.drawLine(centerX - size * 0.12F, centerY - size * 0.24F, centerX - size * 0.12F,
                    centerY - size * 0.36F, color, w);
            nvg.drawLine(centerX - size * 0.12F, centerY - size * 0.36F, centerX + size * 0.12F,
                    centerY - size * 0.36F, color, w);
            nvg.drawLine(centerX + size * 0.12F, centerY - size * 0.36F, centerX + size * 0.12F,
                    centerY - size * 0.24F, color, w);

            // The lid.
            nvg.drawLine(centerX - size * 0.34F, centerY - size * 0.24F, centerX + size * 0.34F,
                    centerY - size * 0.24F, color, w);

            // The body.
            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.24F, centerY - size * 0.14F);
            nvg.lineTo(centerX - size * 0.17F, centerY + size * 0.34F);
            nvg.lineTo(centerX + size * 0.17F, centerY + size * 0.34F);
            nvg.lineTo(centerX + size * 0.24F, centerY - size * 0.14F);
            nvg.closePath();
            nvg.strokePath(color, w);
        }
    },

    /** Play a playlist - three lines of a list with a play triangle. */
    PLAY_LIST {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = Math.max(1.0F, size * 0.085F);

            nvg.drawLine(centerX - size * 0.42F, centerY - size * 0.28F, centerX + size * 0.18F,
                    centerY - size * 0.28F, color, w);
            nvg.drawLine(centerX - size * 0.42F, centerY, centerX + size * 0.18F, centerY, color, w);
            nvg.drawLine(centerX - size * 0.42F, centerY + size * 0.28F, centerX + size * 0.02F,
                    centerY + size * 0.28F, color, w);

            // The play triangle in front of the lines.
            nvg.beginPath();
            nvg.moveTo(centerX + size * 0.18F, centerY - size * 0.16F);
            nvg.lineTo(centerX + size * 0.18F, centerY + size * 0.16F);
            nvg.lineTo(centerX + size * 0.44F, centerY);
            nvg.closePath();
            nvg.fillPath(color);
        }
    },

    /** Edit - a pencil. */
    EDIT {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = Math.max(1.0F, size * 0.085F);

            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.36F, centerY + size * 0.34F);
            nvg.lineTo(centerX - size * 0.27F, centerY + size * 0.14F);
            nvg.lineTo(centerX + size * 0.18F, centerY - size * 0.31F);
            nvg.lineTo(centerX + size * 0.38F, centerY - size * 0.11F);
            nvg.lineTo(centerX - size * 0.07F, centerY + size * 0.34F);
            nvg.closePath();
            nvg.strokePath(color, w);
        }
    },

    /** Picture - a framed landscape; it marks the background picker of the title screen. */
    PICTURE {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            float w = Math.max(1.0F, size * 0.085F);
            float halfWidth = size * 0.44F;
            float halfHeight = size * 0.34F;

            // Frame.
            nvg.beginPath();
            nvg.addRoundedRect(centerX - halfWidth, centerY - halfHeight,
                    halfWidth * 2.0F, halfHeight * 2.0F, size * 0.10F);
            nvg.strokePath(color, w);

            // Sun.
            nvg.drawCircle(centerX + size * 0.20F, centerY - size * 0.14F, size * 0.085F, color);

            // Two peaks.
            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.34F, centerY + size * 0.20F);
            nvg.lineTo(centerX - size * 0.08F, centerY - size * 0.12F);
            nvg.lineTo(centerX + size * 0.10F, centerY + size * 0.20F);
            nvg.strokePath(color, w);

            nvg.beginPath();
            nvg.moveTo(centerX - size * 0.02F, centerY + size * 0.20F);
            nvg.lineTo(centerX + size * 0.14F, centerY + size * 0.02F);
            nvg.lineTo(centerX + size * 0.30F, centerY + size * 0.20F);
            nvg.strokePath(color, w);
        }
    },

    /**
     * Offline account - a cloud with a diagonal bar through it. It marks an identity that is not
     * backed by a premium session, the way the offline mode of the game does.
     *
     * <p>In contrast to the other icons it is a resource: the Fluent mark is rasterized once per
     * size and color and tinted with the color of the state it is drawn in.</p>
     */
    OFFLINE {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            int image = nvg.getSvgImage(CLOUD_OFFLINE, size * 2.0F, color);

            if (image == 0) {
                return;
            }

            float texture = size * 2.0F;
            float opacity = ((color >>> 24) & 0xFF) / 255.0F;

            // The shapes of the mark are a square of 18 of the 24 pixels of the view box, so the
            // whole texture carries an eighth of the requested size as padding on every edge. Only
            // that square is drawn, and at the edge the shapes have when the whole texture is
            // drawn: the mark keeps the weight it has next to the other icons, but it is centred by
            // the square of its shapes instead of by the padding of the resource.
            float drawn = size * CLOUD_OFFLINE_CONTENT;

            // The shapes of the resource sit a little above the middle of the square they occupy,
            // so the mark is drawn slightly lower. The offset follows the requested size, which
            // keeps the mark centred in a row of the account panel and in the entry of the title
            // screen at the same time.
            float top = centerY - drawn * 0.5F + size * CLOUD_OFFLINE_OPTICAL_OFFSET;

            nvg.drawImageRegion(image, centerX - drawn * 0.5F, top, drawn, drawn, 0.0F,
                    texture * CLOUD_OFFLINE_PADDING, texture * CLOUD_OFFLINE_PADDING,
                    texture * CLOUD_OFFLINE_CONTENT, texture * CLOUD_OFFLINE_CONTENT,
                    texture, texture, opacity);
        }
    };

    /** The official logo of GitHub (octicons, MIT license). */
    String GITHUB_MARK = "/assets/phiclient/images/github-mark.svg";

    /** The Fluent mark of an offline account: a cloud with a bar through it. */
    String CLOUD_OFFLINE = "/assets/phiclient/images/cloud-offline.svg";

    /** The left and top padding of the shapes of the offline mark in its 24 pixel view box. */
    float CLOUD_OFFLINE_PADDING = 3.0F / 24.0F;

    /** The edge of the square that holds the shapes of the offline mark in its view box. */
    float CLOUD_OFFLINE_CONTENT = 18.0F / 24.0F;

    /**
     * How far the shapes of the offline mark sit above the middle of their square, as a fraction of
     * the requested size. The mark is drawn lower by that amount so it reads as centred.
     */
    float CLOUD_OFFLINE_OPTICAL_OFFSET = 1.0F / 14.0F;

    /**
     * Appends the ten points of a five pointed star to the current path.
     *
     * @param nvg      the NanoVG drawing context.
     * @param centerX  the horizontal center of the star.
     * @param centerY  the vertical center of the star.
     * @param outer    the radius of the five outer points.
     * @param inner    the radius of the five inner points.
     */
    private static void starPoints(NanoVGManager nvg, float centerX, float centerY,
                                   float outer, float inner) {
        for (int i = 0; i < 10; i++) {
            double angle = -Math.PI / 2.0D + i * Math.PI / 5.0D;
            float radius = (i % 2 == 0) ? outer : inner;
            float px = centerX + (float) Math.cos(angle) * radius;
            float py = centerY + (float) Math.sin(angle) * radius;

            if (i == 0) {
                nvg.moveTo(px, py);
            } else {
                nvg.lineTo(px, py);
            }
        }
    }
}
