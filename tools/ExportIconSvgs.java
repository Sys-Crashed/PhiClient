import java.awt.Font;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Exports individual TTF glyphs as centered 1024x1024 SVG path files.
 *
 * <p>The glyph outline is flipped into SVG's downward Y axis, centered by its actual visual
 * bounds, and kept at the font's native relative size. This fixes the positioning/clipping
 * problems of a baseline-only export and produces clean assets for the game's SVG icon renderer.</p>
 */
public final class ExportIconSvgs {

    private static final float CANVAS_SIZE = 1024.0F;
    private static final DecimalFormat NUMBER_FORMAT =
            new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

    private ExportIconSvgs() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            printUsage();
            System.exit(2);
        }

        File fontFile = new File(args[0]);
        File outputDir = new File(args[1]);
        if (!fontFile.isFile()) {
            throw new IllegalArgumentException("Font file not found: " + fontFile.getAbsolutePath());
        }
        if (!outputDir.exists() && !outputDir.mkdirs()) {
            throw new IOException("Cannot create output directory: " + outputDir.getAbsolutePath());
        }

        Font font = Font.createFont(Font.TRUETYPE_FONT, fontFile).deriveFont(CANVAS_SIZE);
        FontRenderContext context = new FontRenderContext(null, true, true);
        List<Integer> codePoints = parseCodePoints(font, args);

        int exported = 0;
        int skipped = 0;
        for (Integer codePoint : codePoints) {
            String glyph = new String(Character.toChars(codePoint.intValue()));
            GlyphVector vector = font.createGlyphVector(context, glyph);
            Shape outline = vector.getOutline();
            Rectangle2D bounds = outline.getBounds2D();
            if (bounds == null || bounds.getWidth() <= 0.0D || bounds.getHeight() <= 0.0D) {
                skipped++;
                continue;
            }

            String pathData = outlineToPath(outline, bounds);
            String fileName = String.format(Locale.ROOT,
                    codePoint.intValue() <= 0xFFFF ? "U+%04X.svg" : "U+%05X.svg",
                    codePoint);
            String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 1024 1024\">\n"
                    + "  <path d=\"" + pathData + "\" fill=\"currentColor\"/>\n"
                    + "</svg>\n";
            Files.write(new File(outputDir, fileName).toPath(),
                    svg.getBytes(StandardCharsets.UTF_8));
            exported++;
        }

        System.out.println("Exported " + exported + " SVG glyph(s) to "
                + outputDir.getAbsolutePath() + (skipped > 0 ? " (" + skipped + " empty skipped)" : ""));
    }

    private static List<Integer> parseCodePoints(Font font, String[] args) {
        List<Integer> codePoints = new ArrayList<Integer>();
        for (int index = 2; index < args.length; index++) {
            String[] tokens = args[index].split(",");
            for (String rawToken : tokens) {
                String token = rawToken.trim();
                if (token.isEmpty()) {
                    continue;
                }
                if ("all".equalsIgnoreCase(token)) {
                    for (int codePoint = 0x20; codePoint <= 0xFFFF; codePoint++) {
                        if (font.canDisplay(codePoint)) {
                            codePoints.add(Integer.valueOf(codePoint));
                        }
                    }
                } else {
                    codePoints.add(Integer.valueOf(parseCodePoint(token)));
                }
            }
        }
        return codePoints;
    }

    private static int parseCodePoint(String token) {
        String normalized = token;
        if (normalized.regionMatches(true, 0, "U+", 0, 2)) {
            normalized = normalized.substring(2);
        } else if (normalized.regionMatches(true, 0, "0x", 0, 2)) {
            normalized = normalized.substring(2);
        }
        return Integer.parseInt(normalized, 16);
    }

    private static String outlineToPath(Shape outline, Rectangle2D bounds) {
        float offsetX = CANVAS_SIZE * 0.5F - (float) bounds.getCenterX();
        float offsetY = CANVAS_SIZE * 0.5F - (float) bounds.getCenterY();
        StringBuilder data = new StringBuilder(512);
        PathIterator iterator = outline.getPathIterator(null);
        float[] coords = new float[6];
        while (!iterator.isDone()) {
            int type = iterator.currentSegment(coords);
            if (type == PathIterator.SEG_MOVETO) {
                data.append('M').append(point(coords[0], coords[1], offsetX, offsetY));
            } else if (type == PathIterator.SEG_LINETO) {
                data.append('L').append(point(coords[0], coords[1], offsetX, offsetY));
            } else if (type == PathIterator.SEG_QUADTO) {
                data.append('Q').append(point(coords[0], coords[1], offsetX, offsetY))
                        .append(' ').append(point(coords[2], coords[3], offsetX, offsetY));
            } else if (type == PathIterator.SEG_CUBICTO) {
                data.append('C').append(point(coords[0], coords[1], offsetX, offsetY))
                        .append(' ').append(point(coords[2], coords[3], offsetX, offsetY))
                        .append(' ').append(point(coords[4], coords[5], offsetX, offsetY));
            } else if (type == PathIterator.SEG_CLOSE) {
                data.append('Z');
            }
            iterator.next();
        }
        return data.toString();
    }

    private static String point(float x, float y, float offsetX, float offsetY) {
        return formatNumber(x + offsetX) + " " + formatNumber(y + offsetY);
    }

    private static String formatNumber(float value) {
        String text = NUMBER_FORMAT.format(Float.valueOf(value));
        return "-0".equals(text) ? "0" : text;
    }

    private static void printUsage() {
        System.out.println("Usage: ExportIconSvgs <font.ttf> <output-dir> <all|U+XXXX[,U+XXXX...]>");
    }
}
