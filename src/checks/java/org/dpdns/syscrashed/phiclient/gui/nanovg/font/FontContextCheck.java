package org.dpdns.syscrashed.phiclient.gui.nanovg.font;

/**
 * Package-level checks for per-context font registration state
 * (package {@code org.dpdns.syscrashed.phiclient.gui.nanovg.font}).
 */
public final class FontContextCheck {

    private FontContextCheck() {
    }

    /**
     * Verifies that a new NanoVG context resets font registration flags while the same context keeps
     * them.
     *
     * @return true when both invariants hold.
     */
    public static boolean run() {
        FontManager manager = new FontManager();
        manager.prepareContext(11L);
        for (Font font : Fonts.getFonts()) {
            font.setLoaded(true);
        }
        manager.prepareContext(11L);
        boolean keptForSameContext = true;
        for (Font font : Fonts.getFonts()) {
            keptForSameContext &= font.isLoaded();
        }

        manager.prepareContext(12L);
        boolean resetForNewContext = true;
        for (Font font : Fonts.getFonts()) {
            resetForNewContext &= !font.isLoaded();
        }
        return keptForSameContext && resetForNewContext;
    }
}
