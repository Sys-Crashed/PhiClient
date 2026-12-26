import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

/**
 * Generates PhiClient's original headphone texture atlases for every color scheme.
 *
 * <p>The source coordinates match the schema-1 model JSON regions. Each palette defines separate
 * outline, body, highlight, accent, metal and badge shades so the model keeps layered depth instead
 * of becoming one flat tint. The tool is intentionally offline and is not part of the runtime
 * build.</p>
 */
public final class GenerateCosmeticAssets {

    private static final int TRANSPARENT = 0x00000000;

    private static final Palette DEFAULT = new Palette(
            0xFF17232C, 0xFF2B3742, 0xFF43515D,
            0xFF36C2C9, 0xFF8DE5E8, 0xFF1E7180,
            0xFF9EB1BC, 0xFF596C78, 0xFFD4E0E5,
            0xFFF26D4E, 0xFFFFB19A);
    private static final Palette BLACK = new Palette(
            0xFF07090D, 0xFF161A21, 0xFF2A303B,
            0xFF4F5B6D, 0xFF98A5B7, 0xFF242B36,
            0xFFB1B8C3, 0xFF4B525E, 0xFFE1E5EB,
            0xFF768291, 0xFFC1C9D4);
    private static final Palette WHITE = new Palette(
            0xFF525B6B, 0xFFD7DCE4, 0xFFF7F8FB,
            0xFF8FA4B9, 0xFFDCE7F2, 0xFFA8B6C6,
            0xFFFDFEFF, 0xFF9AA4B2, 0xFFFFFFFF,
            0xFF8593A6, 0xFFDDE4EC);
    private static final Palette PINK = new Palette(
            0xFF34202E, 0xFF7C4D6B, 0xFFBC7DA1,
            0xFFF28BB5, 0xFFFFD0E2, 0xFFA64F78,
            0xFFF6C4D8, 0xFF9D6482, 0xFFFFEAF2,
            0xFFE8608F, 0xFFFFB6D0);

    private static final Asset[] ASSETS = {
        new Asset("headphone.png", DEFAULT),
        new Asset("headphone_black.png", BLACK),
        new Asset("headphone_white.png", WHITE),
        new Asset("headphone_pink.png", PINK)
    };

    private GenerateCosmeticAssets() {
    }

    /**
     * Writes every color atlas into an output directory.
     *
     * @param args {@code <texture-output-directory>}.
     * @throws Exception when an image cannot be written.
     */
    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            throw new IllegalArgumentException(
                    "Usage: GenerateCosmeticAssets <texture-output-directory>");
        }
        File directory = new File(args[0]);
        for (Asset asset : ASSETS) {
            writePng(drawTexture(asset.palette), new File(directory, asset.fileName));
        }
    }

    private static BufferedImage drawTexture(Palette palette) {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        fill(image, 0, 0, 24, 3, TRANSPARENT);

        // Headband: UV rectangle 24x3.
        fill(image, 0, 0, 24, 1, palette.accentDark);
        fill(image, 0, 1, 24, 1, palette.accent);
        fill(image, 0, 2, 24, 1, palette.ink);
        fill(image, 2, 1, 4, 1, palette.accentLight);
        fill(image, 12, 1, 5, 1, palette.accentLight);

        // Metal hinges: UV rectangle 6x4.
        fill(image, 28, 0, 6, 4, palette.metalDark);
        fill(image, 29, 1, 4, 2, palette.metal);
        fill(image, 30, 1, 2, 1, palette.metalGlint);

        // Earcups: UV rectangle 16x12.
        fill(image, 0, 8, 16, 12, TRANSPARENT);
        fill(image, 0, 8, 16, 12, palette.body);
        fill(image, 0, 8, 16, 2, palette.ink);
        fill(image, 0, 18, 16, 2, palette.ink);
        fill(image, 1, 9, 14, 1, palette.bodyLight);
        fill(image, 0, 12, 16, 4, palette.accentDark);
        fill(image, 1, 13, 14, 2, palette.accent);
        fill(image, 2, 13, 4, 1, palette.accentLight);

        // Side badge: UV rectangle 8x6.
        fill(image, 20, 8, 8, 6, palette.ink);
        fill(image, 21, 9, 6, 4, palette.badge);
        fill(image, 22, 9, 4, 1, palette.badgeLight);

        // Microphone arm: UV rectangle 8x4.
        fill(image, 32, 8, 8, 4, palette.ink);
        fill(image, 32, 9, 8, 2, palette.metalDark);
        fill(image, 33, 9, 5, 1, palette.metal);

        // Microphone tip: UV rectangle 4x2.
        fill(image, 44, 8, 4, 2, palette.badge);
        fill(image, 44, 8, 4, 1, palette.badgeLight);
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

    private static final class Asset {

        private final String fileName;
        private final Palette palette;

        private Asset(String fileName, Palette palette) {
            this.fileName = fileName;
            this.palette = palette;
        }
    }

    private static final class Palette {

        private final int ink;
        private final int body;
        private final int bodyLight;
        private final int accent;
        private final int accentLight;
        private final int accentDark;
        private final int metal;
        private final int metalDark;
        private final int metalGlint;
        private final int badge;
        private final int badgeLight;

        private Palette(int ink, int body, int bodyLight, int accent, int accentLight,
                        int accentDark, int metal, int metalDark, int metalGlint,
                        int badge, int badgeLight) {
            this.ink = ink;
            this.body = body;
            this.bodyLight = bodyLight;
            this.accent = accent;
            this.accentLight = accentLight;
            this.accentDark = accentDark;
            this.metal = metal;
            this.metalDark = metalDark;
            this.metalGlint = metalGlint;
            this.badge = badge;
            this.badgeLight = badgeLight;
        }
    }
}
