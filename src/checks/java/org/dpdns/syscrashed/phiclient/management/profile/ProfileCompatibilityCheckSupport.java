package org.dpdns.syscrashed.phiclient.management.profile;

import java.nio.charset.StandardCharsets;

import org.dpdns.syscrashed.phiclient.PhiClient;

/**
 * Regression-check bridge that exposes the package-private legacy Profile encoder to the check
 * suite (package {@code org.dpdns.syscrashed.phiclient.management.profile}).
 */
public final class ProfileCompatibilityCheckSupport {

    private ProfileCompatibilityCheckSupport() {
    }

    /**
     * Encodes a v0.4.x-compatible Profile without the cosmetics section.
     *
     * @param document the legacy document.
     * @return UTF-8 encoded Profile bytes.
     * @throws PhiProfileException when the document is invalid.
     */
    public static byte[] encodeLegacy(PhiProfileDocument document) throws PhiProfileException {
        return new PhiProfileCodec(PhiClient.VERSION).encodeLegacy(document)
                .getBytes(StandardCharsets.UTF_8);
    }
}
