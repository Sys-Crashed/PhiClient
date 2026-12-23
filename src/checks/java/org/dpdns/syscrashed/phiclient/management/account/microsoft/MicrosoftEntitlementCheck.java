package org.dpdns.syscrashed.phiclient.management.account.microsoft;

/**
 * Contract checks for Minecraft entitlement responses (package
 * {@code org.dpdns.syscrashed.phiclient.management.account.microsoft}).
 *
 * <p>The checks pin the real {@code items[].name} response shape so Java Edition owners are not
 * rejected by launcher-local derived fields.</p>
 */
public final class MicrosoftEntitlementCheck {

    private MicrosoftEntitlementCheck() {
    }

    /**
     * Verifies accepted Java licenses, negative responses and transient classification.
     */
    public static void run() {
        assertAccepted("game_minecraft", "{\"items\":[{"
                + "\"name\":\"game_minecraft\",\"signature\":\"signed\"}]}");
        assertAccepted("product_minecraft", "{\"items\":[{"
                + "\"name\":\"product_minecraft\",\"signature\":\"signed\"}]}");
        assertAccepted("both Java licenses", "{\"items\":[{"
                + "\"name\":\"game_minecraft\"},{\"name\":\"product_minecraft\"}]}");

        assertFailure("empty Java item list", 200, "{\"items\":[]}",
                PhiMicrosoftAuthError.NO_ENTITLEMENT);
        assertFailure("bedrock-only licenses", 200, "{\"items\":[{"
                + "\"name\":\"game_minecraft_bedrock\"},"
                + "{\"name\":\"product_minecraft_bedrock\"}]}",
                PhiMicrosoftAuthError.NO_ENTITLEMENT);
        assertFailure("empty no-entitlement response", 204, "",
                PhiMicrosoftAuthError.NO_ENTITLEMENT);
        assertFailure("missing items array", 200, "{\"canPlayMinecraft\":true}",
                PhiMicrosoftAuthError.INVALID_RESPONSE);
        assertFailure("invalid item entry", 200, "{\"items\":[null]}",
                PhiMicrosoftAuthError.INVALID_RESPONSE);
        assertFailure("invalid item name", 200, "{\"items\":[{\"name\":42}]}",
                PhiMicrosoftAuthError.INVALID_RESPONSE);
        assertFailure("unauthorized token", 401, "",
                PhiMicrosoftAuthError.MINECRAFT_AUTH_FAILED);
        assertFailure("forbidden entitlement request", 403, "",
                PhiMicrosoftAuthError.MINECRAFT_AUTH_FAILED);
        assertFailure("rate limited entitlement request", 429, "",
                PhiMicrosoftAuthError.MINECRAFT_AUTH_FAILED);
        assertFailure("unavailable entitlement service", 503, "",
                PhiMicrosoftAuthError.MINECRAFT_AUTH_FAILED);
    }

    private static void assertAccepted(String label, String body) {
        PhiMicrosoftAuthError error = PhiMicrosoftAuthFlow.validateEntitlementResponse(200, body);
        if (error != null) {
            throw new AssertionError(label + ": expected success but got " + error.name());
        }
    }

    private static void assertFailure(String label, int status, String body,
                                      PhiMicrosoftAuthError expected) {
        PhiMicrosoftAuthError actual =
                PhiMicrosoftAuthFlow.validateEntitlementResponse(status, body);
        if (actual != expected) {
            throw new AssertionError(label + ": expected " + expected.name()
                    + " but got " + (actual != null ? actual.name() : "success"));
        }
    }
}
