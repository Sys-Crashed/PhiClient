package org.dpdns.syscrashed.phiclient.management.account;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import net.minecraft.util.Session;

/**
 * An immutable account of the title screen (package
 * {@code org.dpdns.syscrashed.phiclient.management.account}).
 *
 * <p>An account is a player identity: the name shown everywhere and the UUID the game uses for the
 * playerdata of singleplayer worlds. Two accounts with the same name are the same account
 * ({@link #equals(Object)} compares names only), which is also why the manager refuses duplicate
 * names.</p>
 *
 * <p>Offline accounts get the standard offline UUID of the game -
 * {@code UUID.nameUUIDFromBytes("OfflinePlayer:" + name)} - instead of a constant like some other
 * clients use: a constant UUID would make every offline account share one playerdata file, so
 * switching the account would leak the inventory and position into the next identity.</p>
 */
public final class PhiAccount {

    private final String name;
    private final String uuid;
    private final PhiAccountType type;

    /**
     * @param name the player name (the display name and the identity key).
     * @param uuid the player UUID as a string.
     * @param type the type of the account.
     */
    public PhiAccount(String name, String uuid, PhiAccountType type) {
        this.name = name;
        this.uuid = uuid;
        this.type = type;
    }

    /**
     * Creates a new offline account: the standard offline UUID is derived from the name.
     *
     * @param name the player name.
     * @return the offline account.
     */
    public static PhiAccount offline(String name) {
        return new PhiAccount(name, offlineUuid(name), PhiAccountType.OFFLINE);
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

    /**
     * Seeds an account from the session the launcher passed in (the {@code --username} /
     * {@code --uuid} command line). The UUID is kept exactly as the launcher delivered it, so the
     * playerdata of existing singleplayer worlds stays attached to the identity.
     *
     * @param session the launcher session.
     * @return the seeded account (always typed {@link PhiAccountType#OFFLINE} at this stage).
     */
    public static PhiAccount fromLauncher(Session session) {
        String id = session.getPlayerID();

        if (id == null || id.isEmpty()) {
            id = offlineUuid(session.getUsername());
        }

        return new PhiAccount(session.getUsername(), id, PhiAccountType.OFFLINE);
    }

    /**
     * @return the player name.
     */
    public String name() {
        return this.name;
    }

    /**
     * @return the player UUID as a string.
     */
    public String uuid() {
        return this.uuid;
    }

    /**
     * @return the type of the account.
     */
    public PhiAccountType type() {
        return this.type;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }

        if (!(other instanceof PhiAccount)) {
            return false;
        }

        return this.name.equals(((PhiAccount) other).name);
    }

    @Override
    public int hashCode() {
        return this.name.hashCode();
    }

    @Override
    public String toString() {
        return this.name + " (" + this.type.key() + ", " + this.uuid + ")";
    }
}
