package org.dpdns.syscrashed.phiclient.gui.icon;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.utils.ResourceUtils;
import org.lwjgl.nanovg.NanoVG;

/**
 * A vector icon backed by a standalone SVG asset
 * (package {@code org.dpdns.syscrashed.phiclient.gui.icon}).
 *
 * <p>The SVG path data is parsed once into NanoVG path commands and filled directly. Keeping the
 * geometry as vectors means icon color and size can animate smoothly without text-atlas
 * re-rasterization or per-frame bitmap generation.</p>
 */
final class PhiSvgPathIcon implements PhiIcon {

    private static final float DEFAULT_VIEWBOX_SIZE = 1024.0F;
    private static final int CURVE_STEPS = 12;
    private static final int COMMAND_STRIDE = 7;

    private static final int MOVE_TO = 0;
    private static final int LINE_TO = 1;
    private static final int QUAD_TO = 2;
    private static final int CUBIC_TO = 3;
    private static final int CLOSE = 4;
    private static final int WINDING = 5;

    private static final Pattern VIEW_BOX_PATTERN =
            Pattern.compile("viewBox\\s*=\\s*[\"']([^\"']+)[\"']");
    private static final Pattern PATH_DATA_PATTERN =
            Pattern.compile("\\bd\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");

    private final String resourcePath;

    private volatile float[] commands;
    private volatile boolean loaded;

    PhiSvgPathIcon(String resourcePath) {
        this.resourcePath = resourcePath;
    }

    @Override
    public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
        if (nvg == null || size <= 0.0F) {
            return;
        }

        float[] data = ensureCommands();
        if (data == null || data.length == 0) {
            return;
        }

        nvg.save();
        try {
            nvg.translate(centerX, centerY);
            nvg.scale(size, size);
            nvg.beginPath();

            for (int index = 0; index < data.length; index += COMMAND_STRIDE) {
                int type = (int) data[index];
                if (type == MOVE_TO) {
                    nvg.moveTo(data[index + 1], data[index + 2]);
                } else if (type == LINE_TO) {
                    nvg.lineTo(data[index + 1], data[index + 2]);
                } else if (type == QUAD_TO) {
                    nvg.quadTo(data[index + 1], data[index + 2],
                            data[index + 3], data[index + 4]);
                } else if (type == CUBIC_TO) {
                    nvg.bezierTo(data[index + 1], data[index + 2],
                            data[index + 3], data[index + 4],
                            data[index + 5], data[index + 6]);
                } else if (type == CLOSE) {
                    nvg.closePath();
                } else if (type == WINDING) {
                    nvg.pathWinding((int) data[index + 1]);
                }
            }

            nvg.fillPath(color);
        } finally {
            nvg.restore();
        }
    }

    private float[] ensureCommands() {
        if (!this.loaded) {
            synchronized (this) {
                if (!this.loaded) {
                    this.commands = buildCommands();
                    this.loaded = true;
                }
            }
        }
        return this.commands;
    }

    private float[] buildCommands() {
        try {
            String svg = ResourceUtils.readUtf8Text(this.resourcePath, PhiSvgPathIcon.class);
            if (svg == null) {
                return null;
            }

            String pathData = extractPathData(svg);
            if (pathData == null || pathData.trim().isEmpty()) {
                PhiLogger.error("PhiSvgPathIcon - missing path data in " + this.resourcePath);
                return null;
            }

            List<Contour> contours = parsePathData(pathData);
            if (contours.isEmpty()) {
                PhiLogger.warn("PhiSvgPathIcon - empty path in " + this.resourcePath);
                return null;
            }

            float minX = Float.POSITIVE_INFINITY;
            float minY = Float.POSITIVE_INFINITY;
            float maxX = Float.NEGATIVE_INFINITY;
            float maxY = Float.NEGATIVE_INFINITY;
            double outerArea = 0.0D;
            for (Contour contour : contours) {
                minX = Math.min(minX, contour.minX);
                minY = Math.min(minY, contour.minY);
                maxX = Math.max(maxX, contour.maxX);
                maxY = Math.max(maxY, contour.maxY);
                if (Math.abs(contour.area2) > Math.abs(outerArea)) {
                    outerArea = contour.area2;
                }
            }

            float centerX = (minX + maxX) * 0.5F;
            float centerY = (minY + maxY) * 0.5F;
            float inverseScale = 1.0F / extractViewBoxSize(svg);
            boolean outerNegative = outerArea < 0.0D;

            FloatList packed = new FloatList();
            for (Contour contour : contours) {
                packContour(contour, centerX, centerY, inverseScale, packed);
                packed.add7(CLOSE, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);

                boolean solid = Math.abs(contour.area2) <= 1.0D
                        || (contour.area2 < 0.0D) == outerNegative;
                packed.add7(WINDING, solid ? NanoVG.NVG_SOLID : NanoVG.NVG_HOLE,
                        0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
            }
            return packed.toArray();
        } catch (Throwable failure) {
            PhiLogger.error("PhiSvgPathIcon - failed to parse " + this.resourcePath, failure);
            return null;
        }
    }

    private static void packContour(Contour contour, float centerX, float centerY,
                                    float inverseScale, FloatList packed) {
        for (int index = 0; index < contour.commands.size; index += COMMAND_STRIDE) {
            int type = (int) contour.commands.values[index];
            if (type == MOVE_TO || type == LINE_TO) {
                packed.add7(type,
                        (contour.commands.values[index + 1] - centerX) * inverseScale,
                        (contour.commands.values[index + 2] - centerY) * inverseScale,
                        0.0F, 0.0F, 0.0F, 0.0F);
            } else if (type == QUAD_TO) {
                packed.add7(type,
                        (contour.commands.values[index + 1] - centerX) * inverseScale,
                        (contour.commands.values[index + 2] - centerY) * inverseScale,
                        (contour.commands.values[index + 3] - centerX) * inverseScale,
                        (contour.commands.values[index + 4] - centerY) * inverseScale,
                        0.0F, 0.0F);
            } else if (type == CUBIC_TO) {
                packed.add7(type,
                        (contour.commands.values[index + 1] - centerX) * inverseScale,
                        (contour.commands.values[index + 2] - centerY) * inverseScale,
                        (contour.commands.values[index + 3] - centerX) * inverseScale,
                        (contour.commands.values[index + 4] - centerY) * inverseScale,
                        (contour.commands.values[index + 5] - centerX) * inverseScale,
                        (contour.commands.values[index + 6] - centerY) * inverseScale);
            }
        }
    }

    private static String extractPathData(String svg) {
        Matcher matcher = PATH_DATA_PATTERN.matcher(svg);
        if (!matcher.find()) {
            return null;
        }
        return matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
    }

    private static float extractViewBoxSize(String svg) {
        Matcher matcher = VIEW_BOX_PATTERN.matcher(svg);
        if (!matcher.find()) {
            return DEFAULT_VIEWBOX_SIZE;
        }
        String[] parts = matcher.group(1).trim().split("[\\s,]+");
        if (parts.length < 4) {
            return DEFAULT_VIEWBOX_SIZE;
        }
        try {
            float width = Float.parseFloat(parts[2]);
            float height = Float.parseFloat(parts[3]);
            float size = Math.max(width, height);
            return size > 0.0F ? size : DEFAULT_VIEWBOX_SIZE;
        } catch (NumberFormatException ignored) {
            return DEFAULT_VIEWBOX_SIZE;
        }
    }

    /**
     * Parses the absolute and relative SVG path commands used by the exported glyph files.
     */
    private static List<Contour> parsePathData(String data) {
        List<Contour> contours = new ArrayList<Contour>();
        PathReader reader = new PathReader(data);
        char command = 0;
        float currentX = 0.0F;
        float currentY = 0.0F;
        float startX = 0.0F;
        float startY = 0.0F;
        Contour current = null;

        while (reader.hasMore()) {
            reader.skipSeparators();
            if (!reader.hasMore()) {
                break;
            }

            char next = reader.peek();
            if (isCommand(next)) {
                command = next;
                reader.consume();
                if (command == 'Z' || command == 'z') {
                    if (current != null) {
                        current.close();
                        contours.add(current);
                        current = null;
                    }
                    currentX = startX;
                    currentY = startY;
                    command = 0;
                    continue;
                }
            } else if (command == 0) {
                throw new IllegalArgumentException("Missing SVG path command");
            }

            if (command == 'M' || command == 'm') {
                if (current != null) {
                    current.close();
                    contours.add(current);
                }
                if (command == 'M') {
                    currentX = reader.readNumber();
                    currentY = reader.readNumber();
                } else {
                    currentX += reader.readNumber();
                    currentY += reader.readNumber();
                }
                current = new Contour();
                current.moveTo(currentX, currentY);
                startX = currentX;
                startY = currentY;
                command = command == 'm' ? 'l' : 'L';
            } else if (current == null) {
                throw new IllegalArgumentException("SVG path command before move: " + command);
            } else if (command == 'L') {
                currentX = reader.readNumber();
                currentY = reader.readNumber();
                current.lineTo(currentX, currentY);
            } else if (command == 'l') {
                currentX += reader.readNumber();
                currentY += reader.readNumber();
                current.lineTo(currentX, currentY);
            } else if (command == 'H') {
                currentX = reader.readNumber();
                current.lineTo(currentX, currentY);
            } else if (command == 'h') {
                currentX += reader.readNumber();
                current.lineTo(currentX, currentY);
            } else if (command == 'V') {
                currentY = reader.readNumber();
                current.lineTo(currentX, currentY);
            } else if (command == 'v') {
                currentY += reader.readNumber();
                current.lineTo(currentX, currentY);
            } else if (command == 'Q') {
                float controlX = reader.readNumber();
                float controlY = reader.readNumber();
                currentX = reader.readNumber();
                currentY = reader.readNumber();
                current.quadTo(controlX, controlY, currentX, currentY);
            } else if (command == 'q') {
                float controlX = currentX + reader.readNumber();
                float controlY = currentY + reader.readNumber();
                currentX += reader.readNumber();
                currentY += reader.readNumber();
                current.quadTo(controlX, controlY, currentX, currentY);
            } else if (command == 'C') {
                float control1X = reader.readNumber();
                float control1Y = reader.readNumber();
                float control2X = reader.readNumber();
                float control2Y = reader.readNumber();
                currentX = reader.readNumber();
                currentY = reader.readNumber();
                current.cubicTo(control1X, control1Y, control2X, control2Y, currentX, currentY);
            } else if (command == 'c') {
                float control1X = currentX + reader.readNumber();
                float control1Y = currentY + reader.readNumber();
                float control2X = currentX + reader.readNumber();
                float control2Y = currentY + reader.readNumber();
                currentX += reader.readNumber();
                currentY += reader.readNumber();
                current.cubicTo(control1X, control1Y, control2X, control2Y, currentX, currentY);
            } else {
                throw new IllegalArgumentException("Unsupported SVG path command: " + command);
            }
        }

        if (current != null) {
            current.close();
            contours.add(current);
        }
        return contours;
    }

    private static boolean isCommand(char value) {
        return value == 'M' || value == 'm' || value == 'L' || value == 'l'
                || value == 'H' || value == 'h' || value == 'V' || value == 'v'
                || value == 'Q' || value == 'q' || value == 'C' || value == 'c'
                || value == 'Z' || value == 'z';
    }

    /** One SVG contour with its original curves and sampled bounds/area for winding. */
    private static final class Contour {

        private final FloatList commands = new FloatList();
        private float startX;
        private float startY;
        private float lastX;
        private float lastY;
        private float minX = Float.POSITIVE_INFINITY;
        private float minY = Float.POSITIVE_INFINITY;
        private float maxX = Float.NEGATIVE_INFINITY;
        private float maxY = Float.NEGATIVE_INFINITY;
        private double area2;
        private boolean closed;

        private void moveTo(float x, float y) {
            this.commands.add7(MOVE_TO, x, y, 0.0F, 0.0F, 0.0F, 0.0F);
            this.startX = this.lastX = x;
            this.startY = this.lastY = y;
            this.include(x, y);
        }

        private void lineTo(float x, float y) {
            this.commands.add7(LINE_TO, x, y, 0.0F, 0.0F, 0.0F, 0.0F);
            this.addSegment(x, y);
        }

        private void quadTo(float controlX, float controlY, float x, float y) {
            this.commands.add7(QUAD_TO, controlX, controlY, x, y, 0.0F, 0.0F);
            float fromX = this.lastX;
            float fromY = this.lastY;
            for (int step = 1; step < CURVE_STEPS; step++) {
                float t = step / (float) CURVE_STEPS;
                float inverse = 1.0F - t;
                float sampleX = inverse * inverse * fromX + 2.0F * inverse * t * controlX
                        + t * t * x;
                float sampleY = inverse * inverse * fromY + 2.0F * inverse * t * controlY
                        + t * t * y;
                this.addSegment(sampleX, sampleY);
            }
            this.addSegment(x, y);
        }

        private void cubicTo(float control1X, float control1Y, float control2X, float control2Y,
                             float x, float y) {
            this.commands.add7(CUBIC_TO, control1X, control1Y, control2X, control2Y, x, y);
            float fromX = this.lastX;
            float fromY = this.lastY;
            for (int step = 1; step < CURVE_STEPS; step++) {
                float t = step / (float) CURVE_STEPS;
                float inverse = 1.0F - t;
                float inverse2 = inverse * inverse;
                float t2 = t * t;
                float sampleX = inverse2 * inverse * fromX
                        + 3.0F * inverse2 * t * control1X
                        + 3.0F * inverse * t2 * control2X
                        + t2 * t * x;
                float sampleY = inverse2 * inverse * fromY
                        + 3.0F * inverse2 * t * control1Y
                        + 3.0F * inverse * t2 * control2Y
                        + t2 * t * y;
                this.addSegment(sampleX, sampleY);
            }
            this.addSegment(x, y);
        }

        private void addSegment(float x, float y) {
            this.area2 += (double) this.lastX * y - (double) x * this.lastY;
            this.lastX = x;
            this.lastY = y;
            this.include(x, y);
        }

        private void close() {
            if (this.closed) {
                return;
            }
            if (this.lastX != this.startX || this.lastY != this.startY) {
                this.area2 += (double) this.lastX * this.startY
                        - (double) this.startX * this.lastY;
                this.lastX = this.startX;
                this.lastY = this.startY;
            }
            this.closed = true;
        }

        private void include(float x, float y) {
            this.minX = Math.min(this.minX, x);
            this.minY = Math.min(this.minY, y);
            this.maxX = Math.max(this.maxX, x);
            this.maxY = Math.max(this.maxY, y);
        }
    }

    /** Primitive float buffer used while building immutable path command arrays. */
    private static final class FloatList {

        private float[] values = new float[64];
        private int size;

        private void add7(int type, float x1, float y1, float x2, float y2, float x3, float y3) {
            this.ensureCapacity(this.size + COMMAND_STRIDE);
            this.values[this.size++] = type;
            this.values[this.size++] = x1;
            this.values[this.size++] = y1;
            this.values[this.size++] = x2;
            this.values[this.size++] = y2;
            this.values[this.size++] = x3;
            this.values[this.size++] = y3;
        }

        private float[] toArray() {
            return Arrays.copyOf(this.values, this.size);
        }

        private void ensureCapacity(int required) {
            if (required > this.values.length) {
                int capacity = Math.max(required, this.values.length * 2);
                this.values = Arrays.copyOf(this.values, capacity);
            }
        }
    }

    /** Minimal streaming reader for SVG path numbers and separators. */
    private static final class PathReader {

        private final String data;
        private int index;

        private PathReader(String data) {
            this.data = data;
        }

        private boolean hasMore() {
            this.skipSeparators();
            return this.index < this.data.length();
        }

        private char peek() {
            return this.data.charAt(this.index);
        }

        private void consume() {
            this.index++;
        }

        private void skipSeparators() {
            while (this.index < this.data.length()) {
                char value = this.data.charAt(this.index);
                if (value == ',' || Character.isWhitespace(value)) {
                    this.index++;
                } else {
                    break;
                }
            }
        }

        private float readNumber() {
            this.skipSeparators();
            int start = this.index;
            boolean hasDigit = false;

            if (this.index < this.data.length()) {
                char sign = this.data.charAt(this.index);
                if (sign == '+' || sign == '-') {
                    this.index++;
                }
            }
            while (this.index < this.data.length() && Character.isDigit(this.data.charAt(this.index))) {
                hasDigit = true;
                this.index++;
            }
            if (this.index < this.data.length() && this.data.charAt(this.index) == '.') {
                this.index++;
                while (this.index < this.data.length()
                        && Character.isDigit(this.data.charAt(this.index))) {
                    hasDigit = true;
                    this.index++;
                }
            }
            if (!hasDigit) {
                throw new IllegalArgumentException("Malformed SVG number at index " + start);
            }

            if (this.index < this.data.length()) {
                char exponent = this.data.charAt(this.index);
                if (exponent == 'e' || exponent == 'E') {
                    int exponentStart = this.index;
                    this.index++;
                    if (this.index < this.data.length()) {
                        char sign = this.data.charAt(this.index);
                        if (sign == '+' || sign == '-') {
                            this.index++;
                        }
                    }
                    int digitsStart = this.index;
                    while (this.index < this.data.length()
                            && Character.isDigit(this.data.charAt(this.index))) {
                        this.index++;
                    }
                    if (this.index == digitsStart) {
                        this.index = exponentStart;
                    }
                }
            }
            return Float.parseFloat(this.data.substring(start, this.index));
        }
    }
}
