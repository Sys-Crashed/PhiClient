package org.dpdns.syscrashed.phiclient.gui.nanovg.font;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Font registry for the UI (package {@code org.dpdns.syscrashed.phiclient.gui.nanovg.font}).
 *
 * <p>Holds the fonts used by PhiClient's NanoVG-based interface: "Source Han Sans &amp; Saira
 * Hybrid" (a blend of Source Han Sans and Saira) for text, the SoarClient v7 icon glyph font for
 * standard interface icons, and SoarClient v8's Material Symbols Rounded font for module artwork.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #getFonts()} - returns a fresh list of all registered fonts.</li>
 * </ul>
 */
public final class Fonts {

    /** The single regular-weight UI font, loaded from the bundled TTF on the classpath. */
    public static final Font REGULAR = new Font("regular", "/assets/phiclient/fonts/SourceHanSansSaira-Regular.ttf");

    /** The icon glyph font used by the standard interface icon set. */
    public static final Font ICON = new Font("icon", "/assets/phiclient/fonts/Icon.ttf");

    /** The Material Symbols font used by the module browser and module settings artwork. */
    public static final Font MODULE_ICONS = new Font("module-icons",
            "/assets/phiclient/fonts/MaterialSymbolsRounded.ttf");

    private Fonts() {
    }

    /**
     * @return a new list containing every registered font (so callers can iterate without mutating the registry).
     */
    public static List<Font> getFonts() {
        return new ArrayList<Font>(Arrays.asList(REGULAR, ICON, MODULE_ICONS));
    }
}
