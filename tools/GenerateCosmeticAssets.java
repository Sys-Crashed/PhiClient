import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

/**
 * Generates PhiClient's original headphone texture atlas and static Hub preview.
 *
 * <p>The source coordinates are authored here and match the schema-1 model JSON regions. The tool is
 * intentionally offline and is not part of the runtime build.</p>
 */
public final class GenerateCosmeticAssets {

    private static final int TRANSPARENT = 0x00000000;
    private static final int INK = 0xFF17232C;
    private static final int SLATE = 0xFF2B3742;
    private static final int SLATE_LIGHT = 0xFF43515D;
    private static final int TEAL = 0xFF36C2C9;
    private static final int TEAL_LIGHT = 0xFF8DE5E8;
    private static final int TEAL_DARK = 0xFF1E7180;
    private static final int STEEL = 0xFF9EB1BC;
    private static final int STEEL_DARK = 0xFF596C78;
    private static final int CORAL = 0xFFF26D4E;
    private static final int CORAL_LIGHT = 0xFFFFB19A;

    private GenerateCosmeticAssets() {
    }

    /**
     * Writes the texture atlas and preview image.
     *
     * @param args {@code <texture-output.png> <preview-output.png>}.
     * @throws Exception when an image cannot be written.
     */
    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException(
                    "Usage: GenerateCosmeticAssets <texture.png> <preview.png>");
        }
        writePng(drawTexture(), new File(args[0]));
        writePng(drawPreview(), new File(args[1]));
    }

    private static BufferedImage drawTexture() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        fill(image, 0, 0, 24, 3, TRANSPARENT);

        // Headband: UV rectangle 24x3.
        fill(image, 0, 0, 24, 1, TEAL_DARK);
        fill(image, 0, 1, 24, 1, TEAL);
        fill(image, 0, 2, 24, 1, INK);
        fill(image, 2, 1, 4, 1, TEAL_LIGHT);
        fill(image, 12, 1, 5, 1, TEAL_LIGHT);

        // Steel hinges: UV rectangle 6x4.
        fill(image, 28, 0, 6, 4, STEEL_DARK);
        fill(image, 29, 1, 4, 2, STEEL);
        fill(image, 30, 1, 2, 1, 0xFFD4E0E5);

        // Earcups: UV rectangle 16x12.
        fill(image, 0, 8, 16, 12, TRANSPARENT);
        fill(image, 0, 8, 16, 12, SLATE);
        fill(image, 0, 8, 16, 2, INK);
        fill(image, 0, 18, 16, 2, INK);
        fill(image, 1, 9, 14, 1, SLATE_LIGHT);
        fill(image, 0, 12, 16, 4, TEAL_DARK);
        fill(image, 1, 13, 14, 2, TEAL);
        fill(image, 2, 13, 4, 1, TEAL_LIGHT);

        // Side badge: UV rectangle 8x6.
        fill(image, 20, 8, 8, 6, INK);
        fill(image, 21, 9, 6, 4, CORAL);
        fill(image, 22, 9, 4, 1, CORAL_LIGHT);

        // Microphone arm: UV rectangle 8x4.
        fill(image, 32, 8, 8, 4, INK);
        fill(image, 32, 9, 8, 2, STEEL_DARK);
        fill(image, 33, 9, 5, 1, STEEL);

        // Microphone tip: UV rectangle 4x2.
        fill(image, 44, 8, 4, 2, CORAL);
        fill(image, 44, 8, 4, 1, CORAL_LIGHT);
        return image;
    }

    private static BufferedImage drawPreview() {
        BufferedImage image = new BufferedImage(512, 320, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,
                    RenderingHints.VALUE_STROKE_PURE);

            graphics.setColor(new Color(4, 13, 20, 74));
            graphics.fill(new Ellipse2D.Float(128.0F, 258.0F, 256.0F, 34.0F));

            GeneralPath arch = new GeneralPath();
            arch.moveTo(142.0D, 194.0D);
            arch.curveTo(146.0D, 98.0D, 200.0D, 42.0D, 256.0D, 42.0D);
            arch.curveTo(312.0D, 42.0D, 366.0D, 98.0D, 370.0D, 194.0D);
            stroke(graphics, arch, 46.0F, INK);
            stroke(graphics, arch, 36.0F, SLATE);
            stroke(graphics, arch, 11.0F, TEAL);
            stroke(graphics, arch, 3.0F, TEAL_LIGHT);

            drawSideBand(graphics, 137.0F, 144.0F, -7.0F);
            drawSideBand(graphics, 347.0F, 144.0F, 7.0F);
            drawCup(graphics, 104.0F, 152.0F, -8.0F, true);
            drawCup(graphics, 336.0F, 152.0F, 8.0F, false);

            GeneralPath boom = new GeneralPath();
            boom.moveTo(145.0D, 240.0D);
            boom.curveTo(172.0D, 274.0D, 222.0D, 276.0D, 260.0D, 250.0D);
            stroke(graphics, boom, 15.0F, INK);
            stroke(graphics, boom, 8.0F, STEEL_DARK);
            stroke(graphics, boom, 2.5F, STEEL);

            Graphics2D tip = (Graphics2D) graphics.create();
            try {
                tip.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                tip.setColor(new Color(CORAL));
                tip.fill(new RoundRectangle2D.Float(248.0F, 240.0F, 34.0F, 18.0F, 18.0F, 18.0F));
                tip.setColor(new Color(CORAL_LIGHT));
                tip.fill(new RoundRectangle2D.Float(252.0F, 242.0F, 18.0F, 4.0F, 4.0F, 4.0F));
            } finally {
                tip.dispose();
            }
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static void drawSideBand(Graphics2D graphics, float centerX, float y, float rotation) {
        Graphics2D copy = (Graphics2D) graphics.create();
        try {
            copy.rotate(Math.toRadians(rotation), centerX, y + 34.0D);
            copy.setColor(new Color(INK));
            copy.fill(new RoundRectangle2D.Float(centerX - 17.0F, y, 34.0F, 68.0F, 18.0F, 18.0F));
            copy.setColor(new Color(STEEL_DARK));
            copy.fill(new RoundRectangle2D.Float(centerX - 10.0F, y + 8.0F, 20.0F, 52.0F,
                    12.0F, 12.0F));
            copy.setColor(new Color(STEEL));
            copy.fill(new RoundRectangle2D.Float(centerX - 4.0F, y + 12.0F, 8.0F, 44.0F,
                    8.0F, 8.0F));
        } finally {
            copy.dispose();
        }
    }

    private static void drawCup(Graphics2D graphics, float x, float y, float rotation,
                                boolean left) {
        Graphics2D copy = (Graphics2D) graphics.create();
        try {
            AffineTransform transform = new AffineTransform();
            transform.rotate(Math.toRadians(rotation), x + 40.0D, y + 56.0D);
            copy.transform(transform);
            copy.setColor(new Color(INK));
            copy.fill(new RoundRectangle2D.Float(x, y, 80.0F, 112.0F, 28.0F, 28.0F));
            copy.setColor(new Color(SLATE));
            copy.fill(new RoundRectangle2D.Float(x + 7.0F, y + 7.0F, 66.0F, 98.0F, 22.0F, 22.0F));
            copy.setColor(new Color(SLATE_LIGHT));
            copy.fill(new RoundRectangle2D.Float(x + 13.0F, y + 14.0F, 54.0F, 14.0F, 12.0F, 12.0F));
            copy.setColor(new Color(TEAL_DARK));
            copy.fill(new RoundRectangle2D.Float(x + 8.0F, y + 47.0F, 64.0F, 24.0F, 16.0F, 16.0F));
            copy.setColor(new Color(TEAL));
            copy.fill(new RoundRectangle2D.Float(x + 11.0F, y + 51.0F, 58.0F, 14.0F, 11.0F, 11.0F));
            copy.setColor(new Color(TEAL_LIGHT));
            copy.fill(new RoundRectangle2D.Float(x + 15.0F, y + 53.0F, 16.0F, 4.0F, 4.0F, 4.0F));

            float badgeX = left ? x + 5.0F : x + 61.0F;
            copy.setColor(new Color(INK));
            copy.fill(new RoundRectangle2D.Float(badgeX, y + 35.0F, 14.0F, 46.0F, 10.0F, 10.0F));
            copy.setColor(new Color(CORAL));
            copy.fill(new RoundRectangle2D.Float(badgeX + 3.0F, y + 39.0F, 8.0F, 38.0F, 6.0F, 6.0F));
            copy.setColor(new Color(CORAL_LIGHT));
            copy.fill(new RoundRectangle2D.Float(badgeX + 4.0F, y + 41.0F, 3.0F, 10.0F, 3.0F, 3.0F));
        } finally {
            copy.dispose();
        }
    }

    private static void stroke(Graphics2D graphics, GeneralPath path, float width, int argb) {
        graphics.setColor(new Color(argb, true));
        graphics.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.draw(path);
    }

    private static void fill(BufferedImage image, int x, int y, int width, int height, int argb) {
        for (int row = y; row < y + height; row++) {
            for (int column = x; column < x + width; column++) {
                image.setRGB(column, row, argb);
            }
        }
    }

    private static void writePng(BufferedImage image, File target) throws IOException {
        File parent = target.getAbsoluteFile().getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Cannot create directory: " + parent.getAbsolutePath());
        }
        if (!ImageIO.write(image, "png", target)) {
            throw new IOException("PNG writer is unavailable.");
        }
    }
}
