package org.dpdns.syscrashed.phiclient.injection.interfaces;

import net.minecraft.util.Session;

/**
 * Accessor interface of the {@code Minecraft} mixin (package
 * {@code org.dpdns.syscrashed.phiclient.injection.interfaces}).
 *
 * <p>The vanilla {@code session} field is {@code private final}, so switching the active identity of
 * the client (the stage-3 offline accounts) needs a mixin bridge: {@code MixinMinecraft} implements
 * this interface with a {@code @Shadow @Mutable} mirror of the field, and the account manager
 * writes it through
 * {@code ((IMixinMinecraft) (Object) Minecraft.getMinecraft()).setSession(...)}.</p>
 *
 * <p>Only the setter is exposed: reading the session always goes through the vanilla
 * {@code Minecraft#getSession()}, so there is exactly one write path and no shadow state.</p>
 */
public interface IMixinMinecraft {

    /**
     * Replaces the session of the client. Everything that resolves the player identity afterwards
     * (multiplayer handshake, singleplayer playerdata, the player list, skins) reads the new value.
     *
     * @param session the session to install (never {@code null}).
     */
    void setSession(Session session);
}
