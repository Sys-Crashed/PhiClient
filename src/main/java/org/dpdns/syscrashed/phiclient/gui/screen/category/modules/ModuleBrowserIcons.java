package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;

/**
 * Maps module identities to their browser artwork
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The mapping lives in the UI layer so the module definitions stay independent from NanoVG. The
 * stable module id is the key; a future module gets a generic fallback until it receives its own
 * icon.</p>
 */
public final class ModuleBrowserIcons {

    private ModuleBrowserIcons() {
    }

    /**
     * @param module the module to draw.
     * @return the icon that represents the module.
     */
    public static PhiIcons iconFor(PhiModule module) {
        if (module == null) {
            return PhiIcons.MODULES;
        }

        String id = module.getId();
        if ("fps".equals(id)) {
            return PhiIcons.GAUGE;
        }
        if ("cps".equals(id)) {
            return PhiIcons.MOUSE;
        }
        if ("fullbright".equals(id)) {
            return PhiIcons.SUN;
        }
        if ("keystroke".equals(id)) {
            return PhiIcons.KEYBOARD;
        }
        if ("armor-status".equals(id)) {
            return PhiIcons.ARMOR;
        }
        if ("server-ip".equals(id)) {
            return PhiIcons.SERVER;
        }
        if ("ping".equals(id)) {
            return PhiIcons.PING;
        }
        if ("old-animations".equals(id)) {
            return PhiIcons.OLD_ANIMATIONS;
        }
        if ("motion-blur".equals(id)) {
            return PhiIcons.MOTION_BLUR;
        }
        if ("zoom".equals(id)) {
            return PhiIcons.ZOOM;
        }
        return PhiIcons.MODULES;
    }
}
