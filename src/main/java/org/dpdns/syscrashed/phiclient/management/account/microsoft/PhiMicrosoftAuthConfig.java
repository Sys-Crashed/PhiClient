package org.dpdns.syscrashed.phiclient.management.account.microsoft;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.net.URI;

import org.dpdns.syscrashed.phiclient.PhiClient;

/**
 * Central Microsoft/Minecraft authentication constants (package
 * {@code org.dpdns.syscrashed.phiclient.management.account.microsoft}).
 *
 * <p>The Client ID is a public identifier for PhiClient's own public-client application. No
 * client secret, redirect URI, embedded browser, Graph scope or third-party application id is
 * used.</p>
 */
public final class PhiMicrosoftAuthConfig {

    /** PhiClient's own Microsoft Entra public-client application id. */
    public static final String CLIENT_ID = "b42d534f-4ac8-4313-bc93-e965d8265819";

    /** Minimal Xbox Live and refresh-token scopes. */
    public static final String SCOPE = "XboxLive.signin offline_access";

    /** Device code endpoint for personal Microsoft accounts. */
    public static final String DEVICE_CODE_URL =
            "https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode";

    /** Token endpoint for device-code and refresh-token grants. */
    public static final String TOKEN_URL =
            "https://login.microsoftonline.com/consumers/oauth2/v2.0/token";

    /** Xbox Live user authentication endpoint. */
    public static final String XBOX_USER_URL =
            "https://user.auth.xboxlive.com/user/authenticate";

    /** Xbox Live XSTS authorization endpoint. */
    public static final String XSTS_URL =
            "https://xsts.auth.xboxlive.com/xsts/authorize";

    /**
     * Minecraft Services login endpoint. M0 allowlist testing must confirm this single contract;
     * the client never switches to a second endpoint silently.
     */
    public static final String MINECRAFT_LOGIN_URL =
            "https://api.minecraftservices.com/authentication/login_with_xbox";

    /** Minecraft entitlement endpoint. */
    public static final String ENTITLEMENTS_URL =
            "https://api.minecraftservices.com/entitlements/license";

    /** Minecraft profile endpoint. */
    public static final String PROFILE_URL =
            "https://api.minecraftservices.com/minecraft/profile";

    /** Allowed HTTPS hosts for every authentication request. */
    public static final Set<String> ALLOWED_HOSTS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList(
                    "login.microsoftonline.com",
                    "user.auth.xboxlive.com",
                    "xsts.auth.xboxlive.com",
                    "api.minecraftservices.com")));

    /** Connection timeout in milliseconds. */
    public static final int CONNECT_TIMEOUT_MS = 20000;

    /** Read timeout in milliseconds. */
    public static final int READ_TIMEOUT_MS = 30000;

    /** Maximum response body for token, Xbox, XSTS and Minecraft requests. */
    public static final int MAX_RESPONSE_BYTES = 64 * 1024;

    /** Maximum profile response body. */
    public static final int MAX_PROFILE_RESPONSE_BYTES = 1024 * 1024;

    /** User-Agent sent on authentication requests. */
    public static final String USER_AGENT =
            "PhiClient/" + PhiClient.VERSION + " (Minecraft " + PhiClient.MC_VERSION + ")";

    private PhiMicrosoftAuthConfig() {
    }

    /** @return true when the public client id is a valid UUID. */
    public static boolean isConfigured() {
        try {
            UUID.fromString(CLIENT_ID);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    /**
     * @param uri verification URI returned by Microsoft.
     * @return true when the URI is an official allowlisted device-login page.
     */
    public static boolean isAllowedVerificationUri(String uri) {
        if (uri == null) {
            return false;
        }
        try {
            URI parsed = URI.create(uri);
            String host = parsed.getHost() != null
                    ? parsed.getHost().toLowerCase(java.util.Locale.ROOT) : "";
            String path = parsed.getPath() != null ? parsed.getPath() : "";
            return "https".equalsIgnoreCase(parsed.getScheme())
                    && (parsed.getPort() == -1 || parsed.getPort() == 443)
                    && parsed.getUserInfo() == null
                    && ("www.microsoft.com".equals(host) || "microsoft.com".equals(host))
                    && ("/link".equals(path) || "/devicelogin".equals(path));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
