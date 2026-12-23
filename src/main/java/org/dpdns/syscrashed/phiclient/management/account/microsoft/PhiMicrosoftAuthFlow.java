package org.dpdns.syscrashed.phiclient.management.account.microsoft;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import javax.net.ssl.SSLException;

import org.dpdns.syscrashed.phiclient.management.account.PhiAccount;
import org.dpdns.syscrashed.phiclient.management.account.PhiMinecraftSkinUrl;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Device-code, Xbox Live, XSTS, Minecraft Services, entitlement and profile protocol
 * implementation (package
 * {@code org.dpdns.syscrashed.phiclient.management.account.microsoft}).
 *
 * <p>The flow emits no tokens to callers other than the final internal result consumed by the
 * account authority. Responses are bounded by the transport and parsed strictly; no response body
 * or server error description is logged or exposed to UI state.</p>
 */
public final class PhiMicrosoftAuthFlow {

    /** Receives stage changes without secrets. */
    interface PhaseListener {
        void onPhase(PhiMicrosoftAuthState.Phase phase);
    }

    /** Device-code response kept only inside the authentication service thread. */
    static final class DeviceCode {

        final String deviceCode;
        final String userCode;
        final String verificationUri;
        final int expiresInSeconds;
        final int intervalSeconds;

        private DeviceCode(String deviceCode, String userCode, String verificationUri,
                           int expiresInSeconds, int intervalSeconds) {
            this.deviceCode = deviceCode;
            this.userCode = userCode;
            this.verificationUri = verificationUri;
            this.expiresInSeconds = expiresInSeconds;
            this.intervalSeconds = intervalSeconds;
        }
    }

    /** One device-token poll outcome. */
    static final class TokenPoll {

        enum Status {
            PENDING,
            SLOW_DOWN,
            SUCCESS
        }

        final Status status;
        final MicrosoftTokens tokens;

        private TokenPoll(Status status, MicrosoftTokens tokens) {
            this.status = status;
            this.tokens = tokens;
        }
    }

    /** Internal access/refresh pair. */
    static final class MicrosoftTokens {

        final String accessToken;
        final String refreshToken;

        MicrosoftTokens(String accessToken, String refreshToken) {
            this.accessToken = accessToken;
            this.refreshToken = refreshToken;
        }
    }

    private static final String FORM_TYPE =
            "application/x-www-form-urlencoded; charset=UTF-8";
    private static final String JSON_TYPE = "application/json; charset=UTF-8";
    private static final String DEVICE_GRANT =
            "urn:ietf:params:oauth:grant-type:device_code";
    private static final int MAX_TOKEN_LENGTH = 16384;
    private static final int IDEMPOTENT_ATTEMPTS = 2;

    private final PhiAuthTransport transport;

    /**
     * @param transport bounded HTTPS transport.
     */
    public PhiMicrosoftAuthFlow(PhiAuthTransport transport) {
        if (transport == null) {
            throw new IllegalArgumentException("Authentication transport must not be null.");
        }
        this.transport = transport;
    }

    DeviceCode requestDeviceCode() throws PhiMicrosoftAuthException {
        requireConfigured();
        Map<String, String> form = new LinkedHashMap<String, String>();
        form.put("client_id", PhiMicrosoftAuthConfig.CLIENT_ID);
        form.put("scope", PhiMicrosoftAuthConfig.SCOPE);
        PhiAuthTransport.Response response = sendRetryable(new PhiAuthTransport.Request(
                "POST", PhiMicrosoftAuthConfig.DEVICE_CODE_URL, form(form), FORM_TYPE,
                PhiMicrosoftAuthConfig.MAX_RESPONSE_BYTES,
                Collections.<String, String>emptyMap()));
        if (response.getStatus() == 429 || response.getStatus() >= 500) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.HTTP);
        }
        if (response.getStatus() != 200) {
            throw new PhiMicrosoftAuthException(mapOAuthError(response));
        }

        JsonObject json = parseObject(response.getBody());
        String deviceCode = string(json, "device_code", MAX_TOKEN_LENGTH, true);
        String userCode = string(json, "user_code", 64, true);
        String verificationUri = string(json, "verification_uri", 512, true);
        int expires = integer(json, "expires_in", 1, 3600);
        int interval = integer(json, "interval", 1, 120);
        if (!userCode.matches("[A-Za-z0-9-]{4,32}")
                || !PhiMicrosoftAuthConfig.isAllowedVerificationUri(verificationUri)) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        return new DeviceCode(deviceCode, userCode, verificationUri, expires, interval);
    }

    TokenPoll pollDeviceToken(String deviceCode) throws PhiMicrosoftAuthException {
        requireConfigured();
        Map<String, String> form = new LinkedHashMap<String, String>();
        form.put("grant_type", DEVICE_GRANT);
        form.put("client_id", PhiMicrosoftAuthConfig.CLIENT_ID);
        form.put("device_code", deviceCode);
        PhiAuthTransport.Response response = send(new PhiAuthTransport.Request(
                "POST", PhiMicrosoftAuthConfig.TOKEN_URL, form(form), FORM_TYPE,
                PhiMicrosoftAuthConfig.MAX_RESPONSE_BYTES,
                Collections.<String, String>emptyMap()));
        if (response.getStatus() >= 500) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.HTTP);
        }
        if (response.getStatus() == 200) {
            return new TokenPoll(TokenPoll.Status.SUCCESS,
                    parseTokens(response, true, null));
        }

        String error = responseError(response);
        if ("authorization_pending".equals(error)) {
            return new TokenPoll(TokenPoll.Status.PENDING, null);
        }
        if ("slow_down".equals(error)) {
            return new TokenPoll(TokenPoll.Status.SLOW_DOWN, null);
        }
        if ("authorization_declined".equals(error)) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.DECLINED);
        }
        if ("expired_token".equals(error)) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.EXPIRED);
        }
        if ("invalid_client".equals(error)) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.CLIENT_REJECTED);
        }
        if ("invalid_scope".equals(error)) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_SCOPE);
        }
        throw new PhiMicrosoftAuthException(response.getStatus() >= 500
                ? PhiMicrosoftAuthError.HTTP : PhiMicrosoftAuthError.INVALID_RESPONSE);
    }

    PhiMicrosoftIdentity refresh(String refreshToken, String knownName, String knownUuid,
                                 PhaseListener listener) throws PhiMicrosoftAuthException {
        requireConfigured();
        if (knownName == null || knownName.isEmpty()
                || PhiAccount.canonicalUuid(knownUuid) == null) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        Map<String, String> form = new LinkedHashMap<String, String>();
        form.put("grant_type", "refresh_token");
        form.put("client_id", PhiMicrosoftAuthConfig.CLIENT_ID);
        form.put("refresh_token", refreshToken);
        form.put("scope", PhiMicrosoftAuthConfig.SCOPE);
        PhiAuthTransport.Response response = send(new PhiAuthTransport.Request(
                "POST", PhiMicrosoftAuthConfig.TOKEN_URL, form(form), FORM_TYPE,
                PhiMicrosoftAuthConfig.MAX_RESPONSE_BYTES,
                Collections.<String, String>emptyMap()));
        if (response.getStatus() >= 500) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.HTTP);
        }
        if (response.getStatus() != 200) {
            String error = responseError(response);
            if ("invalid_grant".equals(error)) {
                throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.REFRESH_REVOKED);
            }
            throw new PhiMicrosoftAuthException(response.getStatus() >= 500
                    ? PhiMicrosoftAuthError.HTTP : PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        MicrosoftTokens tokens = parseTokens(response, false, refreshToken);
        String minecraftAccessToken = exchangeMinecraftAccessToken(tokens.accessToken, listener);
        return new PhiMicrosoftIdentity(knownName, knownUuid, minecraftAccessToken,
                tokens.refreshToken, null, null);
    }

    PhiMicrosoftIdentity completeTokens(MicrosoftTokens tokens, String expectedUuid,
                                        PhaseListener listener)
            throws PhiMicrosoftAuthException {
        String minecraftAccessToken = exchangeMinecraftAccessToken(tokens.accessToken, listener);
        notifyPhase(listener, PhiMicrosoftAuthState.Phase.VERIFYING_ENTITLEMENT);
        verifyEntitlement(minecraftAccessToken);
        notifyPhase(listener, PhiMicrosoftAuthState.Phase.LOADING_PROFILE);
        Profile profile = loadProfile(minecraftAccessToken);
        if (expectedUuid != null && !expectedUuid.equals(profile.uuid)) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.ACCOUNT_MISMATCH);
        }
        return new PhiMicrosoftIdentity(profile.name, profile.uuid,
                minecraftAccessToken, tokens.refreshToken, profile.skinUrl, null);
    }

    private String exchangeMinecraftAccessToken(String microsoftAccessToken,
                                                PhaseListener listener)
            throws PhiMicrosoftAuthException {
        notifyPhase(listener, PhiMicrosoftAuthState.Phase.EXCHANGING_XBOX);
        XboxToken xbox = authenticateXbox(microsoftAccessToken);
        notifyPhase(listener, PhiMicrosoftAuthState.Phase.EXCHANGING_XSTS);
        XboxToken xsts = authorizeXsts(xbox.token);
        notifyPhase(listener, PhiMicrosoftAuthState.Phase.EXCHANGING_MINECRAFT);
        return loginMinecraft(xsts.token, xsts.userHash);
    }

    private XboxToken authenticateXbox(String microsoftAccessToken)
            throws PhiMicrosoftAuthException {
        JsonObject properties = new JsonObject();
        properties.addProperty("AuthMethod", "RPS");
        properties.addProperty("SiteName", "user.auth.xboxlive.com");
        properties.addProperty("RpsTicket", "d=" + microsoftAccessToken);
        JsonObject body = new JsonObject();
        body.add("Properties", properties);
        body.addProperty("RelyingParty", "http://auth.xboxlive.com");
        body.addProperty("TokenType", "JWT");

        PhiAuthTransport.Response response = sendJson(
                PhiMicrosoftAuthConfig.XBOX_USER_URL, body.toString());
        if (response.getStatus() != 200) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        JsonObject json = parseObject(response.getBody());
        return new XboxToken(string(json, "Token", MAX_TOKEN_LENGTH, true),
                displayClaimsUhs(json));
    }

    private XboxToken authorizeXsts(String xboxToken)
            throws PhiMicrosoftAuthException {
        JsonObject properties = new JsonObject();
        properties.addProperty("SandboxId", "RETAIL");
        JsonArray tokens = new JsonArray();
        tokens.add(new com.google.gson.JsonPrimitive(xboxToken));
        properties.add("UserTokens", tokens);
        JsonObject body = new JsonObject();
        body.add("Properties", properties);
        body.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
        body.addProperty("TokenType", "JWT");

        PhiAuthTransport.Response response = sendJson(
                PhiMicrosoftAuthConfig.XSTS_URL, body.toString());
        if (response.getStatus() != 200) {
            long xerr = parseXerr(response.getBody());
            throw new PhiMicrosoftAuthException(xstsError(xerr), xerr);
        }
        JsonObject json = parseObject(response.getBody());
        return new XboxToken(string(json, "Token", MAX_TOKEN_LENGTH, true),
                displayClaimsUhs(json));
    }

    private String loginMinecraft(String xstsToken, String userHash)
            throws PhiMicrosoftAuthException {
        JsonObject body = new JsonObject();
        body.addProperty("xtoken", "XBL3.0 x=" + userHash + ";" + xstsToken);
        body.addProperty("platform", "PC_LAUNCHER");
        PhiAuthTransport.Response response = sendJson(
                PhiMicrosoftAuthConfig.MINECRAFT_LOGIN_URL, body.toString());
        if (response.getStatus() == 403) {
            throw new PhiMicrosoftAuthException(
                    PhiMicrosoftAuthError.MINECRAFT_APP_NOT_APPROVED);
        }
        if (response.getStatus() == 429 || response.getStatus() >= 500) {
            throw new PhiMicrosoftAuthException(
                    PhiMicrosoftAuthError.MINECRAFT_AUTH_FAILED);
        }
        if (response.getStatus() != 200) {
            throw new PhiMicrosoftAuthException(
                    PhiMicrosoftAuthError.MINECRAFT_AUTH_FAILED);
        }
        JsonObject json = parseObject(response.getBody());
        String access = string(json, "access_token", MAX_TOKEN_LENGTH, true);
        String type = string(json, "token_type", 32, false);
        if (type != null && !"bearer".equalsIgnoreCase(type)) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        return access;
    }

    private void verifyEntitlement(String accessToken)
            throws PhiMicrosoftAuthException {
        String url = PhiMicrosoftAuthConfig.ENTITLEMENTS_URL + "?requestId="
                + UUID.randomUUID().toString();
        Map<String, String> headers = bearerHeaders(accessToken);
        PhiAuthTransport.Response response = sendRetryable(new PhiAuthTransport.Request(
                "GET", url, null, null, PhiMicrosoftAuthConfig.MAX_RESPONSE_BYTES,
                headers));
        PhiMicrosoftAuthError error = validateEntitlementResponse(response.getStatus(),
                response.getBody());
        if (error != null) {
            throw new PhiMicrosoftAuthException(error);
        }
    }

    /**
     * Evaluates one bounded Minecraft entitlement response.
     *
     * @param status HTTP status.
     * @param body   response body.
     * @return {@code null} when the account owns Java Edition, otherwise a stable failure.
     */
    static PhiMicrosoftAuthError validateEntitlementResponse(int status, String body) {
        if (status == 204) {
            return PhiMicrosoftAuthError.NO_ENTITLEMENT;
        }
        if (status == 401 || status == 403 || status == 429 || status >= 500) {
            return PhiMicrosoftAuthError.MINECRAFT_AUTH_FAILED;
        }
        if (status != 200) {
            return PhiMicrosoftAuthError.INVALID_RESPONSE;
        }
        try {
            JsonObject json = parseObject(body);
            return ownsJavaEdition(json)
                    ? null : PhiMicrosoftAuthError.NO_ENTITLEMENT;
        } catch (PhiMicrosoftAuthException exception) {
            return exception.getError();
        }
    }

    private static boolean ownsJavaEdition(JsonObject json)
            throws PhiMicrosoftAuthException {
        JsonElement itemsElement = json.get("items");
        if (itemsElement == null || !itemsElement.isJsonArray()) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }

        boolean ownsJava = false;
        JsonArray items = itemsElement.getAsJsonArray();
        for (JsonElement element : items) {
            if (element == null || !element.isJsonObject()) {
                throw new PhiMicrosoftAuthException(
                        PhiMicrosoftAuthError.INVALID_RESPONSE);
            }
            String name = string(element.getAsJsonObject(), "name", 128, true);
            if ("game_minecraft".equals(name) || "product_minecraft".equals(name)) {
                ownsJava = true;
            }
        }
        return ownsJava;
    }

    private Profile loadProfile(String accessToken) throws PhiMicrosoftAuthException {
        PhiAuthTransport.Response response = sendRetryable(new PhiAuthTransport.Request(
                "GET", PhiMicrosoftAuthConfig.PROFILE_URL, null, null,
                PhiMicrosoftAuthConfig.MAX_PROFILE_RESPONSE_BYTES,
                bearerHeaders(accessToken)));
        if (response.getStatus() == 404) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.PROFILE_NOT_FOUND);
        }
        if (response.getStatus() == 403) {
            throw new PhiMicrosoftAuthException(
                    PhiMicrosoftAuthError.MINECRAFT_APP_NOT_APPROVED);
        }
        if (response.getStatus() != 200) {
            throw new PhiMicrosoftAuthException(
                    PhiMicrosoftAuthError.MINECRAFT_AUTH_FAILED);
        }
        JsonObject json = parseObject(response.getBody());
        String uuid = PhiAccount.canonicalUuid(string(json, "id", 64, true));
        String name = string(json, "name", 48, true);
        if (uuid == null || !isValidProfileName(name)) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        return new Profile(name, uuid, activeSkinUrl(json));
    }

    private static String activeSkinUrl(JsonObject profile) {
        JsonElement skinsElement = profile.get("skins");
        if (skinsElement == null || !skinsElement.isJsonArray()) {
            return null;
        }

        String fallback = null;
        for (JsonElement element : skinsElement.getAsJsonArray()) {
            if (element == null || !element.isJsonObject()) {
                continue;
            }
            JsonObject skin = element.getAsJsonObject();
            JsonElement urlElement = skin.get("url");
            if (urlElement == null || !urlElement.isJsonPrimitive()
                    || !urlElement.getAsJsonPrimitive().isString()) {
                continue;
            }
            String url = PhiMinecraftSkinUrl.normalize(urlElement.getAsString());
            if (url == null) {
                continue;
            }
            JsonElement state = skin.get("state");
            if (state != null && state.isJsonPrimitive()
                    && "ACTIVE".equalsIgnoreCase(state.getAsString())) {
                return url;
            }
            if (fallback == null) {
                fallback = url;
            }
        }
        return fallback;
    }

    private MicrosoftTokens parseTokens(PhiAuthTransport.Response response,
                                         boolean requireRefresh, String fallbackRefresh)
            throws PhiMicrosoftAuthException {
        JsonObject json = parseObject(response.getBody());
        String access = string(json, "access_token", MAX_TOKEN_LENGTH, true);
        String refresh = string(json, "refresh_token", MAX_TOKEN_LENGTH, false);
        if (refresh == null || refresh.isEmpty()) {
            if (requireRefresh) {
                throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
            }
            refresh = fallbackRefresh;
        }
        if (refresh == null || refresh.isEmpty()) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        if (!isValidTokenValue(access) || !isValidTokenValue(refresh)) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        return new MicrosoftTokens(access, refresh);
    }

    private PhiAuthTransport.Response sendJson(String url, String body)
            throws PhiMicrosoftAuthException {
        Map<String, String> headers = new LinkedHashMap<String, String>();
        headers.put("x-xbl-contract-version", "1");
        return sendRetryable(new PhiAuthTransport.Request("POST", url, body, JSON_TYPE,
                PhiMicrosoftAuthConfig.MAX_RESPONSE_BYTES, headers));
    }

    private PhiAuthTransport.Response sendRetryable(PhiAuthTransport.Request request)
            throws PhiMicrosoftAuthException {
        return send(request, IDEMPOTENT_ATTEMPTS);
    }

    private PhiAuthTransport.Response send(PhiAuthTransport.Request request)
            throws PhiMicrosoftAuthException {
        return send(request, 1);
    }

    private PhiAuthTransport.Response send(PhiAuthTransport.Request request, int attempts)
            throws PhiMicrosoftAuthException {
        for (int attempt = 0; attempt < attempts; attempt++) {
            try {
                PhiAuthTransport.Response response = this.transport.execute(request);
                if (response == null) {
                    throw new PhiMicrosoftAuthException(
                            PhiMicrosoftAuthError.INVALID_RESPONSE);
                }
                return response;
            } catch (PhiAuthTransport.OversizedResponseException exception) {
                throw new PhiMicrosoftAuthException(
                        PhiMicrosoftAuthError.INVALID_RESPONSE);
            } catch (SocketTimeoutException exception) {
                if (attempt + 1 < attempts) {
                    continue;
                }
                throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.TIMEOUT);
            } catch (SSLException exception) {
                throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.TLS);
            } catch (IOException exception) {
                if (attempt + 1 < attempts) {
                    continue;
                }
                throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.NETWORK);
            }
        }
        throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.NETWORK);
    }

    private static Map<String, String> bearerHeaders(String accessToken) {
        Map<String, String> headers = new LinkedHashMap<String, String>();
        headers.put("Authorization", "Bearer " + accessToken);
        return headers;
    }

    private static String form(Map<String, String> values) {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            if (builder.length() > 0) {
                builder.append('&');
            }
            try {
                builder.append(URLEncoder.encode(entry.getKey(), "UTF-8"))
                        .append('=')
                        .append(URLEncoder.encode(entry.getValue(), "UTF-8"));
            } catch (java.io.UnsupportedEncodingException exception) {
                throw new IllegalStateException("UTF-8 is unavailable");
            }
        }
        return builder.toString();
    }

    private static JsonObject parseObject(String body) throws PhiMicrosoftAuthException {
        try {
            JsonElement root = new JsonParser().parse(body);
            if (root == null || !root.isJsonObject()) {
                throw new PhiMicrosoftAuthException(
                        PhiMicrosoftAuthError.INVALID_RESPONSE);
            }
            return root.getAsJsonObject();
        } catch (PhiMicrosoftAuthException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
    }

    private static String string(JsonObject object, String name, int maxLength,
                                 boolean required) throws PhiMicrosoftAuthException {
        JsonElement element = object.get(name);
        if (element == null || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isString()) {
            if (required) {
                throw new PhiMicrosoftAuthException(
                        PhiMicrosoftAuthError.INVALID_RESPONSE);
            }
            return null;
        }
        String value = element.getAsString();
        if (value.length() > maxLength
                || (required && value.trim().isEmpty())) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        return value;
    }

    private static int integer(JsonObject object, String name, int min, int max)
            throws PhiMicrosoftAuthException {
        JsonElement element = object.get(name);
        if (element == null || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isNumber()) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        try {
            int value = element.getAsInt();
            if (value < min || value > max) {
                throw new PhiMicrosoftAuthException(
                        PhiMicrosoftAuthError.INVALID_RESPONSE);
            }
            return value;
        } catch (RuntimeException exception) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
    }

    private static String displayClaimsUhs(JsonObject object)
            throws PhiMicrosoftAuthException {
        JsonElement claims = object.get("DisplayClaims");
        if (claims == null || !claims.isJsonObject()) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        JsonElement xui = claims.getAsJsonObject().get("xui");
        if (xui == null || !xui.isJsonArray() || xui.getAsJsonArray().size() == 0) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        JsonElement first = xui.getAsJsonArray().get(0);
        if (first == null || !first.isJsonObject()) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        return string(first.getAsJsonObject(), "uhs", 128, true);
    }

    private static String responseError(PhiAuthTransport.Response response)
            throws PhiMicrosoftAuthException {
        if (response.getBody().length() > 65536) {
            throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.INVALID_RESPONSE);
        }
        JsonObject json = parseObject(response.getBody());
        String error = string(json, "error", 128, false);
        return error != null ? error : "";
    }

    private static PhiMicrosoftAuthError mapOAuthError(PhiAuthTransport.Response response)
            throws PhiMicrosoftAuthException {
        String error = responseError(response);
        if ("invalid_client".equals(error)) {
            return PhiMicrosoftAuthError.CLIENT_REJECTED;
        }
        if ("invalid_scope".equals(error)) {
            return PhiMicrosoftAuthError.INVALID_SCOPE;
        }
        return response.getStatus() >= 500
                ? PhiMicrosoftAuthError.HTTP : PhiMicrosoftAuthError.INVALID_RESPONSE;
    }

    private static long parseXerr(String body) {
        try {
            JsonElement root = new JsonParser().parse(body);
            if (root == null || !root.isJsonObject()) {
                return 0L;
            }
            JsonElement value = root.getAsJsonObject().get("XErr");
            if (value == null || !value.isJsonPrimitive()) {
                return 0L;
            }
            return value.getAsLong();
        } catch (RuntimeException exception) {
            return 0L;
        }
    }

    private static PhiMicrosoftAuthError xstsError(long xerr) {
        if (xerr == 2148916227L) {
            return PhiMicrosoftAuthError.XSTS_BANNED;
        }
        if (xerr == 2148916229L) {
            return PhiMicrosoftAuthError.XSTS_PARENTAL;
        }
        if (xerr == 2148916233L) {
            return PhiMicrosoftAuthError.XSTS_NO_XBOX;
        }
        if (xerr == 2148916235L) {
            return PhiMicrosoftAuthError.XSTS_REGION;
        }
        if (xerr == 2148916236L || xerr == 2148916237L) {
            return PhiMicrosoftAuthError.XSTS_ADULT_VERIFICATION;
        }
        if (xerr == 2148916238L) {
            return PhiMicrosoftAuthError.XSTS_CHILD_FAMILY;
        }
        return PhiMicrosoftAuthError.XSTS_UNKNOWN;
    }

    private static boolean isValidProfileName(String name) {
        if (name == null || name.isEmpty() || name.length() > 32) {
            return false;
        }
        for (int index = 0; index < name.length(); index++) {
            char character = name.charAt(index);
            if (Character.isISOControl(character)
                    || Character.isWhitespace(character)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isValidTokenValue(String token) {
        if (token == null || token.isEmpty() || token.length() > MAX_TOKEN_LENGTH) {
            return false;
        }
        for (int index = 0; index < token.length(); index++) {
            char character = token.charAt(index);
            if (Character.isISOControl(character)
                    || Character.isWhitespace(character)) {
                return false;
            }
        }
        return true;
    }

    private static void notifyPhase(PhaseListener listener,
                                    PhiMicrosoftAuthState.Phase phase) {
        if (listener != null) {
            listener.onPhase(phase);
        }
    }

    private static void requireConfigured() throws PhiMicrosoftAuthException {
        if (!PhiMicrosoftAuthConfig.isConfigured()) {
            throw new PhiMicrosoftAuthException(
                    PhiMicrosoftAuthError.NOT_CONFIGURED);
        }
    }

    private static final class XboxToken {

        private final String token;
        private final String userHash;

        private XboxToken(String token, String userHash) {
            this.token = token;
            this.userHash = userHash;
        }
    }

    private static final class Profile {

        private final String name;
        private final String uuid;
        private final String skinUrl;

        private Profile(String name, String uuid, String skinUrl) {
            this.name = name;
            this.uuid = uuid;
            this.skinUrl = skinUrl;
        }
    }
}
