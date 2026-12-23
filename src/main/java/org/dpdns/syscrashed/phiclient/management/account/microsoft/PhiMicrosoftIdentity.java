package org.dpdns.syscrashed.phiclient.management.account.microsoft;

/**
 * Fully verified Microsoft/Minecraft identity returned to the account authority (package
 * {@code org.dpdns.syscrashed.phiclient.management.account.microsoft}).
 */
public final class PhiMicrosoftIdentity {

    private final String name;
    private final String uuid;
    private final String accessToken;
    private final String refreshToken;
    private final String skinUrl;

    /**
     * @param name         Minecraft profile name.
     * @param uuid         canonical Minecraft UUID.
     * @param accessToken  Minecraft access token.
     * @param refreshToken Microsoft refresh token.
     * @param skinUrl      normalized active skin URL, or {@code null}.
     */
    public PhiMicrosoftIdentity(String name, String uuid, String accessToken,
                                String refreshToken, String skinUrl) {
        this.name = name;
        this.uuid = uuid;
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.skinUrl = skinUrl;
    }

    /** @return Minecraft profile name. */
    public String name() {
        return this.name;
    }

    /** @return canonical Minecraft UUID. */
    public String uuid() {
        return this.uuid;
    }

    /** @return Minecraft access token. */
    public String accessToken() {
        return this.accessToken;
    }

    /** @return Microsoft refresh token. */
    public String refreshToken() {
        return this.refreshToken;
    }

    /** @return normalized active skin URL, or {@code null} when not resolved. */
    public String skinUrl() {
        return this.skinUrl;
    }

    @Override
    public String toString() {
        return this.name + " (" + this.uuid + ")";
    }
}
