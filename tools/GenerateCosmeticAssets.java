import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

/**
 * Generates PhiClient's original built-in cosmetic texture atlases.
 *
 * <p>The source coordinates match the schema-1 model JSON regions. Each generated box combines
 * separate outline, front, top, side and highlight shades so every cosmetic keeps layered depth
 * instead of becoming one flat tint. The tool is intentionally offline and is not part of the
 * runtime build.</p>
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
    private static final MaskPalette MASK_WHITE = new MaskPalette(
            0xFFF5F8FA, 0xFFFFFFFF, 0xFFCFDAE2, 0xFF8FA2AE, 0xFFD8E3EA,
            0xFF91A3AF, 0xFFDCE6EC, 0xFFF8FBFD, 0xFFBFCDD6, 0xFFFFFFFF,
            0xFF3E627A, 0xFF6C96B1, 0xFFA9C7D9, 0xFF547A93, 0xFFD5E9F4);
    private static final MaskPalette MASK_BLACK = new MaskPalette(
            0xFF1B1F25, 0xFF2F3540, 0xFF0D1015, 0xFF05070A, 0xFF2A3039,
            0xFF090C11, 0xFF171C23, 0xFF2A323D, 0xFF0D1117, 0xFF3B4654,
            0xFF252C36, 0xFF4D5663, 0xFF8793A2, 0xFF39414C, 0xFFB7C2CE);
    private static final MaskPalette MASK_PINK = new MaskPalette(
            0xFFF7C9D9, 0xFFFFE4EE, 0xFFD993AD, 0xFF8B4A65, 0xFFE9AFC4,
            0xFF9A5D76, 0xFFF4BED0, 0xFFFFE1EC, 0xFFD48CA7, 0xFFFFFFFF,
            0xFF8A3C60, 0xFFC65A82, 0xFFF3A7C2, 0xFFA14C70, 0xFFFFD7E6);
    private static final LensPalette LENS_BLUE = new LensPalette(
            0xFF090D18, 0xFF16243B, 0xFF304C72, 0xFF0E1728, 0xFF5684B0);
    private static final LensPalette LENS_WHITE = new LensPalette(
            0xFF8B98A5, 0xFFD9E2EA, 0xFFFFFFFF, 0xFFB7C4CF, 0xFFFFFFFF);
    private static final LensPalette LENS_BLACK = new LensPalette(
            0xFF020305, 0xFF080B10, 0xFF1A212B, 0xFF05080C, 0xFF404B59);
    private static final LensPalette LENS_PINK = new LensPalette(
            0xFF5A2340, 0xFFA84D75, 0xFFFF9EC4, 0xFF7E3557, 0xFFFFD0E2);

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
        writePng(drawChristmasHatTexture(), new File(directory, "christmas_hat.png"));
        writePng(drawMaskTexture(MASK_WHITE), new File(directory, "mask.png"));
        writePng(drawMaskTexture(MASK_BLACK), new File(directory, "mask_black.png"));
        writePng(drawMaskTexture(MASK_PINK), new File(directory, "mask_pink.png"));
        writePng(drawSunglassesTexture(LENS_BLUE), new File(directory, "sunglasses.png"));
        writePng(drawSunglassesTexture(LENS_WHITE), new File(directory, "sunglasses_white.png"));
        writePng(drawSunglassesTexture(LENS_BLACK), new File(directory, "sunglasses_black.png"));
        writePng(drawSunglassesTexture(LENS_PINK), new File(directory, "sunglasses_pink.png"));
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

    private static BufferedImage drawChristmasHatTexture() {
        BufferedImage image = emptyTexture();
        int outline = 0xFF5A1420;
        int body = 0xFFC5283D;
        int top = 0xFFE44755;
        int side = 0xFF9C1C31;
        int highlight = 0xFFFF6B6B;
        drawBoxFaces(image, 0, 0, 9, 3, 9, body, top, side, highlight, outline);
        drawBoxFaces(image, 0, 12, 8, 3, 8, body, top, side, highlight, outline);
        drawBoxFaces(image, 0, 24, 6, 3, 6, body, top, side, highlight, outline);
        drawBoxFaces(image, 0, 34, 4, 2, 4, body, top, side, highlight, outline);
        drawBoxFaces(image, 18, 34, 2, 2, 2, body, top, side, highlight, outline);

        int furOutline = 0xFF8C9AA7;
        int fur = 0xFFF2F5F7;
        int furTop = 0xFFFFFFFF;
        int furSide = 0xFFD4DDE4;
        int furHighlight = 0xFFFFFFFF;
        drawBoxFaces(image, 40, 0, 3, 2, 3, fur, furTop, furSide, furHighlight, furOutline);
        drawBoxFaces(image, 36, 8, 10, 2, 1, fur, furTop, furSide, furHighlight, furOutline);
        drawBoxFaces(image, 24, 24, 1, 2, 2, fur, furTop, furSide, furHighlight, furOutline);
        drawBoxFaces(image, 40, 12, 1, 2, 4, fur, furTop, furSide, furHighlight, furOutline);
        return image;
    }

    private static BufferedImage drawMaskTexture(MaskPalette palette) {
        BufferedImage image = emptyTexture();
        drawBoxFaces(image, 0, 0, 8, 3, 1,
                palette.face, palette.top, palette.side, palette.top, palette.outline);
        fill(image, 1, 2, 8, 1, palette.pleat);
        drawBoxFaces(image, 20, 0, 4, 1, 1,
                palette.noseBody, palette.noseTop, palette.noseSide,
                palette.noseHighlight, palette.noseOutline);
        drawBoxFaces(image, 0, 6, 1, 1, 8,
                palette.strapBody, palette.strapTop, palette.strapSide,
                palette.strapHighlight, palette.strapOutline);
        return image;
    }

    private static BufferedImage drawSunglassesTexture(LensPalette lens) {
        BufferedImage image = emptyTexture();
        int frameOutline = 0xFF030508;
        int frame = 0xFF0D1117;
        int frameTop = 0xFF202832;
        int frameSide = 0xFF080B10;
        int frameHighlight = 0xFF394656;
        drawBoxFaces(image, 0, 0, 4, 1, 1,
                frame, frameTop, frameSide, frameHighlight, frameOutline);
        drawBoxFaces(image, 12, 0, 2, 1, 1,
                frame, frameTop, frameSide, frameHighlight, frameOutline);
        drawBoxFaces(image, 20, 0, 1, 2, 1,
                frame, frameTop, frameSide, frameHighlight, frameOutline);
        drawBoxFaces(image, 36, 0, 1, 4, 1,
                frame, frameTop, frameSide, frameHighlight, frameOutline);
        drawBoxFaces(image, 12, 4, 1, 1, 8,
                frame, frameTop, frameSide, frameHighlight, frameOutline);

        drawBoxFaces(image, 0, 4, 3, 2, 1,
                lens.face, lens.top, lens.side, lens.highlight, lens.outline);
        return image;
    }

    private static BufferedImage emptyTexture() {
        return new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
    }

    private static void drawBoxFaces(BufferedImage image, int u, int v, int width, int height,
                                     int depth, int face, int top, int side, int highlight,
                                     int outline) {
        int totalWidth = 2 * depth + 2 * width;
        int totalHeight = depth + height;
        fill(image, u, v, totalWidth, totalHeight, outline);

        fill(image, u + depth, v, width, depth, top);
        fill(image, u + depth + width, v, width, depth, top);

        fill(image, u + depth, v + depth, width, height, face);
        fill(image, u + depth + width, v + depth, width, height, face);
        fill(image, u + depth, v + depth, width, 1, highlight);
        fill(image, u + depth + width, v + depth, width, 1, highlight);

        fill(image, u, v + depth, depth, height, side);
        fill(image, u + depth + 2 * width, v + depth, depth, height, side);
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

    private static final class MaskPalette {

        private final int face;
        private final int top;
        private final int side;
        private final int outline;
        private final int pleat;
        private final int strapOutline;
        private final int strapBody;
        private final int strapTop;
        private final int strapSide;
        private final int strapHighlight;
        private final int noseOutline;
        private final int noseBody;
        private final int noseTop;
        private final int noseSide;
        private final int noseHighlight;

        private MaskPalette(int face, int top, int side, int outline, int pleat,
                            int strapOutline, int strapBody, int strapTop, int strapSide,
                            int strapHighlight, int noseOutline, int noseBody, int noseTop,
                            int noseSide, int noseHighlight) {
            this.face = face;
            this.top = top;
            this.side = side;
            this.outline = outline;
            this.pleat = pleat;
            this.strapOutline = strapOutline;
            this.strapBody = strapBody;
            this.strapTop = strapTop;
            this.strapSide = strapSide;
            this.strapHighlight = strapHighlight;
            this.noseOutline = noseOutline;
            this.noseBody = noseBody;
            this.noseTop = noseTop;
            this.noseSide = noseSide;
            this.noseHighlight = noseHighlight;
        }
    }

    private static final class LensPalette {

        private final int outline;
        private final int face;
        private final int top;
        private final int side;
        private final int highlight;

        private LensPalette(int outline, int face, int top, int side, int highlight) {
            this.outline = outline;
            this.face = face;
            this.top = top;
            this.side = side;
            this.highlight = highlight;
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
