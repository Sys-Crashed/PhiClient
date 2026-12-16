package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.event.impl.EventMousePress;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.client.Minecraft;

/**
 * Non-consuming physical mouse-press observation (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>Redirects the single {@link Mouse#next()} call in {@code Minecraft#runTick}. The redirect
 * invokes the original method exactly once, dispatches {@link EventMousePress} for button-down
 * edges and returns the original boolean unchanged. It never cancels, replaces or reorders the
 * LWJGL event queue.</p>
 */
@Mixin(Minecraft.class)
public abstract class MixinMinecraftMouse {

    /**
     * Observes one mouse event and preserves the original iteration result.
     *
     * @return the unchanged result of {@link Mouse#next()}.
     */
    @Redirect(
            method = "runTick",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;next()Z")
    )
    private boolean phi$observeMousePress() {
        boolean hasNext = Mouse.next();
        if (hasNext && Mouse.getEventButtonState()) {
            int button = Mouse.getEventButton();
            if (button >= 0) {
                new EventMousePress(button).call();
            }
        }
        return hasNext;
    }
}
