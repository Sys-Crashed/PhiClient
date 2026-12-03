package org.dpdns.syscrashed.phiclient.platform;

import org.lwjgl.Sys;

/**
 * Opens a URL (or a {@code file://} URI) with the operating system's default handler
 * (package {@code org.dpdns.syscrashed.phiclient.platform}).
 *
 * <p>Isolates the LWJGL 2 {@code Sys.openURL} call so the music layer no longer depends on LWJGL
 * directly; the platform package owns every LWJGL-specific call.</p>
 */
public final class UrlOpener {

    private UrlOpener() {
    }

    /**
     * Opens the given URL with the default system handler.
     *
     * @param url the URL or file URI to open.
     * @return true when the URL was handed to the system handler.
     */
    public static boolean open(String url) {
        try {
            Sys.openURL(url);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
