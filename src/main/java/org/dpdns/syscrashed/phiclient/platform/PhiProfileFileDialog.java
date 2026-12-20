package org.dpdns.syscrashed.phiclient.platform;

import java.io.File;
import java.lang.reflect.Constructor;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

/**
 * Native open/save dialog adapter for {@code .phiprofile} files (package
 * {@code org.dpdns.syscrashed.phiclient.platform}).
 *
 * <p>The dialog is reached through reflection following the existing platform pattern, so the
 * client does not add an AWT compile dependency. It blocks until dismissed and must therefore run
 * on the client thread.</p>
 */
public final class PhiProfileFileDialog {

    private static final int LOAD = 0;
    private static final int SAVE = 1;
    private static final String PROFILE_FILTER = "*.phiprofile";

    private PhiProfileFileDialog() {
    }

    /**
     * Opens a native Profile selection dialog.
     *
     * @param title the localized dialog title.
     * @return the chosen file, or {@code null} when cancelled or unavailable.
     */
    public static File openProfile(String title) {
        return show(title, false, null);
    }

    /**
     * Opens a native Profile save dialog.
     *
     * @param title         the localized dialog title.
     * @param suggestedName the suggested file name, without a directory.
     * @return the destination file, or {@code null} when cancelled or unavailable.
     */
    public static File saveProfile(String title, String suggestedName) {
        String fileName = suggestedName != null && !suggestedName.trim().isEmpty()
                ? suggestedName.trim() : "profile.phiprofile";
        if (!fileName.toLowerCase(java.util.Locale.ROOT).endsWith(".phiprofile")) {
            fileName = fileName + ".phiprofile";
        }
        return show(title, true, fileName);
    }

    /**
     * Builds a safe default export file name from a Profile display name.
     *
     * @param profileName the user-visible Profile name.
     * @return a path-free ASCII file name ending in {@code .phiprofile}.
     */
    public static String suggestedFileName(String profileName) {
        String source = profileName != null ? profileName.trim() : "";
        StringBuilder builder = new StringBuilder();
        for (int index = 0; index < source.length() && builder.length() < 48; index++) {
            char character = source.charAt(index);
            if ((character >= 'a' && character <= 'z')
                    || (character >= 'A' && character <= 'Z')
                    || (character >= '0' && character <= '9')
                    || character == '_' || character == '-') {
                builder.append(character);
            } else if (character == ' ') {
                builder.append('-');
            }
        }
        if (builder.length() == 0) {
            builder.append("profile");
        }
        return builder.toString() + ".phiprofile";
    }

    private static File show(String title, boolean save, String suggestedName) {
        try {
            Class<?> dialogClass = Class.forName("java.awt.FileDialog");
            Class<?> frameClass = Class.forName("java.awt.Frame");
            Constructor<?> constructor =
                    dialogClass.getConstructor(frameClass, String.class, int.class);
            Object dialog = constructor.newInstance(null,
                    title != null ? title : "Profile", save ? SAVE : LOAD);
            if (save) {
                dialogClass.getMethod("setFile", String.class)
                        .invoke(dialog, suggestedName);
            } else {
                dialogClass.getMethod("setFile", String.class)
                        .invoke(dialog, PROFILE_FILTER);
            }
            dialogClass.getMethod("setVisible", boolean.class).invoke(dialog, true);

            String directory = (String) dialogClass.getMethod("getDirectory")
                    .invoke(dialog);
            String file = (String) dialogClass.getMethod("getFile").invoke(dialog);
            if (file == null || file.trim().isEmpty()) {
                return null;
            }
            return directory != null ? new File(directory, file) : new File(file);
        } catch (Throwable throwable) {
            PhiLogger.warn("PhiProfileFileDialog - native file dialog is unavailable");
            return null;
        }
    }
}
