import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

/**
 * Generates PhiClient's original headphone texture atlas.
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
     * Writes the texture atlas.
     *
     * @param args {@code <texture-output.png>}.
     * @throws Exception when an image cannot be written.
     */
    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            throw new IllegalArgumentException(
                    "Usage: GenerateCosmeticAssets <texture.png>");
        }
        writePng(drawTexture(), new File(args[0]));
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
