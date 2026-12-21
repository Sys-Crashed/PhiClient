package org.dpdns.syscrashed.phiclient.management.account;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

/**
 * An immutable public account record of the title screen (package
 * {@code org.dpdns.syscrashed.phiclient.management.account}).
 *
 * <p>The stable {@code accountId} identity is independent from the display name and account type.
 * Offline and Microsoft accounts with the same display name therefore remain distinct identities,
 * and a Minecraft name change updates only the display field. The record never contains a token,
 * credential-store value or other secret.</p>
 */
public final class PhiAccount {

    private final String accountId;
    private final String name;
    private final String uuid;
    private final PhiAccountType type;

    /**
     * Creates a public account record.
     *
     * @param accountId stable identity key.
     * @param name      display name.
     * @param uuid      player UUID.
     * @param type      account type.
     */
    public PhiAccount(String accountId, String name, String uuid, PhiAccountType type) {
        if (accountId == null || accountId.trim().isEmpty()) {
            throw new IllegalArgumentException("Account id must not be empty.");
        }
        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("Account name must not be empty.");
        }
        if (uuid == null || uuid.isEmpty()) {
            throw new IllegalArgumentException("Account UUID must not be empty.");
        }
        if (type == null) {
            throw new IllegalArgumentException("Account type must not be null.");
        }
        this.accountId = accountId;
        this.name = name;
        this.uuid = uuid;
        this.type = type;
    }

    /**
     * Creates an account with the deterministic public identity for its type and UUID. A malformed
     * legacy UUID falls back to the type/name identity defined by the migration contract.
     *
     * @param name display name.
     * @param uuid player UUID, canonical or legacy.
     * @param type account type.
     * @return the immutable account record.
     */
    public static PhiAccount of(String name, String uuid, PhiAccountType type) {
        String canonical = canonicalUuid(uuid);
        String storedUuid = canonical != null ? canonical : uuid;
        return new PhiAccount(stableId(type, canonical, name), name, storedUuid, type);
    }

    /**
     * Creates a new offline account.
     *
     * @param name the player name.
     * @return the offline account.
     */
    public static PhiAccount offline(String name) {
        return new PhiAccount(stableId(PhiAccountType.OFFLINE, offlineUuid(name), name),
                name, offlineUuid(name), PhiAccountType.OFFLINE);
    }

    /**
     * Creates a Microsoft account from a validated Minecraft profile.
     *
     * @param name display name.
     * @param uuid Minecraft profile UUID.
     * @return the Microsoft account.
     */
    public static PhiAccount microsoft(String name, String uuid) {
        String canonical = canonicalUuid(uuid);
        if (canonical == null) {
            throw new IllegalArgumentException("Microsoft account UUID must be valid.");
        }
        return new PhiAccount(stableId(PhiAccountType.MICROSOFT, canonical, name),
                name, canonical, PhiAccountType.MICROSOFT);
    }

    /**
     * Derives the deterministic account id.
     *
     * @param type          account type.
     * @param canonicalUuid canonical UUID, or {@code null} for a malformed legacy record.
     * @param fallbackName  legacy name used only when the UUID is invalid.
     * @return stable account id.
     */
    public static String stableId(PhiAccountType type, String canonicalUuid,
                                  String fallbackName) {
        if (type == null) {
            throw new IllegalArgumentException("Account type must not be null.");
        }
        if (canonicalUuid != null) {
            byte[] seed = ("PhiClientAccount:" + type.key() + ":" + canonicalUuid)
                    .getBytes(StandardCharsets.UTF_8);
            return UUID.nameUUIDFromBytes(seed).toString();
        }
        return type.key() + ":name:" + (fallbackName != null ? fallbackName : "");
    }

    /**
     * Normalizes a valid UUID into the lowercase hyphenated form. Both hyphenated and compact
     * Minecraft profile ids are accepted.
     *
     * @param raw the raw UUID.
     * @return the canonical UUID string, or {@code null} when malformed.
     */
    public static String canonicalUuid(String raw) {
        if (raw == null) {
            return null;
        }
        String compact = raw.trim().replace("-", "");
        if (!compact.matches("[0-9a-fA-F]{32}")) {
            return null;
        }
        String hyphenated = compact.substring(0, 8) + "-" + compact.substring(8, 12)
                + "-" + compact.substring(12, 16) + "-" + compact.substring(16, 20)
                + "-" + compact.substring(20, 32);
        try {
            return UUID.fromString(hyphenated).toString().toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /**
     * Derives the standard offline UUID of a player name - the same value an offline server
     * computes, so a singleplayer world and a LAN/open-to-LAN session agree on the identity.
     *
     * @param name the player name.
     * @return the offline UUID as a string.
     */
    public static String offlineUuid(String name) {
        byte[] seed = ("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8);
        return UUID.nameUUIDFromBytes(seed).toString();
    }

    /** @return stable identity key. */
    public String accountId() {
        return this.accountId;
    }

    /** @return the player name. */
    public String name() {
        return this.name;
    }

    /** @return the player UUID as a string. */
    public String uuid() {
        return this.uuid;
    }

    /** @return the type of the account. */
    public PhiAccountType type() {
        return this.type;
    }

    /**
     * @param newName the replacement display name.
     * @return a copy with the same stable id and UUID.
     */
    public PhiAccount withName(String newName) {
        return new PhiAccount(this.accountId, newName, this.uuid, this.type);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof PhiAccount
                && this.accountId.equals(((PhiAccount) other).accountId);
    }

    @Override
    public int hashCode() {
        return this.accountId.hashCode();
    }

    @Override
    public String toString() {
        return this.name + " (" + this.type.key() + ", " + this.uuid + ")";
    }
}
