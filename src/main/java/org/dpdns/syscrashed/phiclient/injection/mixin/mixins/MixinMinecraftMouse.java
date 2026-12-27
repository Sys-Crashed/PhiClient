package org.dpdns.syscrashed.phiclient.injection.mixin.mixins;

import org.dpdns.syscrashed.phiclient.management.event.impl.EventMousePress;
import org.dpdns.syscrashed.phiclient.management.event.impl.EventMouseScroll;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.client.Minecraft;

/**
 * Non-consuming physical mouse-press observation (package
 * {@code org.dpdns.syscrashed.phiclient.injection.mixin.mixins}).
 *
 * <p>Redirects the single {@link Mouse#next()} call in {@code Minecraft#runTick} to observe
 * button-down edges, and redirects {@link Mouse#getEventDWheel()} so modules may consume a wheel
 * gesture while the event is current. The event queue is never advanced or reordered, and scroll
 * values are returned unchanged unless a listener explicitly cancels the event.</p>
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

    /**
     * Dispatches the current wheel value and suppresses only explicitly cancelled scrolls.
     *
     * @return the original wheel delta, or zero when a listener cancelled it.
     */
    @Redirect(
            method = "runTick",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;getEventDWheel()I")
    )
    private int phi$observeMouseScroll() {
        int wheel = Mouse.getEventDWheel();
        // Minecraft polls the wheel for every queued mouse event, including movement. Avoid an
        // allocation and event-bus dispatch for the overwhelmingly common zero-delta case.
        if (wheel == 0) {
            return 0;
        }
        EventMouseScroll event = new EventMouseScroll(wheel);
        event.call();
        return event.isCancelled() ? 0 : wheel;
    }
}
