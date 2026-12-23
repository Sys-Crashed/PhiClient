package org.dpdns.syscrashed.phiclient.management.account;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.imageio.ImageIO;

/**
 * Protocol and image checks for cached Microsoft account skin heads (package
 * {@code org.dpdns.syscrashed.phiclient.management.account}).
 */
public final class AccountSkinCheck {

    private AccountSkinCheck() {
    }

    /**
     * Verifies skin URL extraction, official-host validation and head cropping.
     *
     * @throws Exception when the fixture cannot be built.
     */
    public static void run() throws Exception {
        String hash = "0123456789abcdef0123456789abcdef"
                + "0123456789abcdef0123456789abcdef";
        String textures = "{\"textures\":{\"SKIN\":{\"url\":"
                + "\"http://textures.minecraft.net/texture/" + hash + "\"}}}";
        String encoded = Base64.getEncoder().encodeToString(
                textures.getBytes(StandardCharsets.UTF_8));
        String profile = "{\"properties\":[{\"name\":\"textures\",\"value\":\""
                + encoded + "\"}]}";
        assertEquals("official skin URL is normalized to HTTPS",
                "https://textures.minecraft.net/texture/" + hash,
                PhiAccountSkinCache.parseSkinUrl(profile));
        assertEquals("skin hash is extracted from the normalized URL",
                hash, PhiMinecraftSkinUrl.hash(
                        "https://textures.minecraft.net/texture/" + hash));
        String untrustedTextures = textures.replace(
                "textures.minecraft.net", "example.com");
        String untrustedProfile = "{\"properties\":[{\"name\":\"textures\",\"value\":\""
                + Base64.getEncoder().encodeToString(
                        untrustedTextures.getBytes(StandardCharsets.UTF_8))
                + "\"}]}";
        assertEquals("untrusted texture host is rejected", null,
                PhiAccountSkinCache.parseSkinUrl(untrustedProfile));

        BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        int green = 0xFF00FF00;
        int blue = 0xFF0000FF;
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                skin.setRGB(x, y, green);
            }
        }
        for (int y = 8; y < 16; y++) {
            for (int x = 40; x < 48; x++) {
                skin.setRGB(x, y, 0x00000000);
            }
        }
        skin.setRGB(40, 8, blue);

        ByteArrayOutputStream skinBytes = new ByteArrayOutputStream();
        ImageIO.write(skin, "png", skinBytes);
        byte[] headBytes = PhiAccountSkinCache.cropHead(skinBytes.toByteArray());
        BufferedImage head = ImageIO.read(new ByteArrayInputStream(headBytes));
        assertEquals("3D head includes the inflated outer layer width",
                PhiAccountSkinCache.HEAD_IMAGE_SIZE, head.getWidth());
        assertEquals("3D head includes the inflated outer layer height",
                PhiAccountSkinCache.HEAD_IMAGE_SIZE, head.getHeight());
        assertEquals("hat overlay covers the matching face pixel", blue, head.getRGB(8, 8));
        assertEquals("base face remains visible", green, head.getRGB(48, 48));
        assertEquals("cached 3D head includes the 9x9 outer layer",
                144, PhiAccountSkinCache.HEAD_IMAGE_SIZE);
        assertEquals("visible 3D layer disables rounded corners", false,
                PhiAccountSkinCache.isRoundedHead(headBytes));

        for (int y = 8; y < 16; y++) {
            for (int x = 40; x < 48; x++) {
                skin.setRGB(x, y, 0x00000000);
            }
        }
        ByteArrayOutputStream flatSkinBytes = new ByteArrayOutputStream();
        ImageIO.write(skin, "png", flatSkinBytes);
        byte[] flatHeadBytes = PhiAccountSkinCache.cropHead(flatSkinBytes.toByteArray());
        assertEquals("flat skin keeps rounded corners", true,
                PhiAccountSkinCache.isRoundedHead(flatHeadBytes));

        BufferedImage invalid = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream invalidBytes = new ByteArrayOutputStream();
        ImageIO.write(invalid, "png", invalidBytes);
        assertEquals("non-skin dimensions are rejected", null,
                PhiAccountSkinCache.cropHead(invalidBytes.toByteArray()));

        BufferedImage isolated = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 8; y < 16; y++) {
            for (int x = 8; x < 16; x++) {
                isolated.setRGB(x, y, green);
            }
        }
        // The row directly below the hat region belongs to another face of the atlas. It must not
        // bleed into the transparent outer margin of the cached head.
        for (int x = 40; x < 48; x++) {
            isolated.setRGB(x, 16, 0xFFFFFFFF);
        }
        ByteArrayOutputStream isolatedBytes = new ByteArrayOutputStream();
        ImageIO.write(isolated, "png", isolatedBytes);
        BufferedImage isolatedHead = ImageIO.read(new ByteArrayInputStream(
                PhiAccountSkinCache.cropHead(isolatedBytes.toByteArray())));
        boolean cleanOuterMargin = true;
        for (int y = 0; y < isolatedHead.getHeight(); y++) {
            for (int x = 0; x < isolatedHead.getWidth(); x++) {
                boolean insideBase = x >= 8 && x < PhiAccountSkinCache.HEAD_IMAGE_SIZE - 8
                        && y >= 8 && y < PhiAccountSkinCache.HEAD_IMAGE_SIZE - 8;
                if (!insideBase && ((isolatedHead.getRGB(x, y) >>> 24) & 0xFF) != 0) {
                    cleanOuterMargin = false;
                }
            }
        }
        assertEquals("cached 3D head excludes adjacent atlas rows", true, cleanOuterMargin);
    }

    private static void assertEquals(String message, Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + ": expected " + expected + " but was " + actual);
        }
    }
}
