package org.dpdns.syscrashed.phiclient.platform;

import java.io.File;

/**
 * Resolves the single-selection result of a reflected {@code java.awt.FileDialog}
 * (package {@code org.dpdns.syscrashed.phiclient.platform}).
 *
 * <p>Java 8's {@code FileDialog.getFile()} returns a {@code String}, not a {@code File}. The
 * directory must be read separately and joined for the single-selection fallback path.</p>
 */
public final class PhiFileDialogResult {

    private PhiFileDialogResult() {
    }

    /**
     * Reads {@code getFile()} and {@code getDirectory()} from a reflected dialog.
     *
     * @param dialog the dialog instance.
     * @return the selected file, or {@code null} when the dialog was cancelled.
     * @throws Exception when the dialog does not expose the standard methods.
     */
    public static File singleFile(Object dialog) throws Exception {
        if (dialog == null) {
            return null;
        }
        Object selected = dialog.getClass().getMethod("getFile").invoke(dialog);
        if (selected instanceof File) {
            return (File) selected;
        }
        if (!(selected instanceof String)) {
            return null;
        }
        String name = ((String) selected).trim();
        if (name.isEmpty()) {
            return null;
        }
        File direct = new File(name);
        if (direct.isAbsolute()) {
            return direct;
        }
        Object directory = dialog.getClass().getMethod("getDirectory").invoke(dialog);
        if (directory instanceof String) {
            String directoryName = ((String) directory).trim();
            if (!directoryName.isEmpty()) {
                return new File(directoryName, name);
            }
        }
        return direct;
    }
}
