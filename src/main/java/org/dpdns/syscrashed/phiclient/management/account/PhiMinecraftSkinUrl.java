package org.dpdns.syscrashed.phiclient.management.account;

import java.net.URI;
import java.util.Locale;

/**
 * Official Minecraft skin URL validation and identity extraction (package
 * {@code org.dpdns.syscrashed.phiclient.management.account}).
 */
public final class PhiMinecraftSkinUrl {

    private static final String TEXTURE_ORIGIN = "https://textures.minecraft.net";

    private PhiMinecraftSkinUrl() {
    }

    /**
     * Normalizes an official Mojang texture URL to HTTPS.
     *
     * @param raw URL from a profile or textures payload.
     * @return normalized official URL, or {@code null} when absent or untrusted.
     */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            URI uri = URI.create(raw);
            String scheme = uri.getScheme() != null
                    ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
            String host = uri.getHost() != null
                    ? uri.getHost().toLowerCase(Locale.ROOT) : "";
            String path = uri.getPath() != null ? uri.getPath() : "";
            if (!("http".equals(scheme) || "https".equals(scheme))
                    || uri.getUserInfo() != null || uri.getPort() != -1
                    || !"textures.minecraft.net".equals(host)
                    || uri.getRawQuery() != null || uri.getRawFragment() != null
                    || !path.matches("/texture/[0-9a-fA-F]{32,128}")) {
                return null;
            }
            return TEXTURE_ORIGIN + path;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /**
     * @param normalizedUrl normalized official texture URL.
     * @return lowercase texture hash, or {@code null}.
     */
    public static String hash(String normalizedUrl) {
        if (normalizedUrl == null) {
            return null;
        }
        int slash = normalizedUrl.lastIndexOf('/');
        String hash = slash >= 0 ? normalizedUrl.substring(slash + 1) : "";
        if (!hash.matches("[0-9a-fA-F]{32,128}")) {
            return null;
        }
        return hash.toLowerCase(Locale.ROOT);
    }
}
