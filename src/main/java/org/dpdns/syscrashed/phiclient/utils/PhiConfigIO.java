package org.dpdns.syscrashed.phiclient.utils;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

/**
 * Shared UTF-8 properties and atomic file helpers
 * (package {@code org.dpdns.syscrashed.phiclient.utils}).
 *
 * <p>All user configuration follows the same failure rules: malformed input, including an invalid
 * {@code \\uXXXX} escape that makes {@link Properties#load} throw {@link IllegalArgumentException},
 * yields a logged fallback; writes use a sibling temporary file and an atomic replacement when the
 * filesystem supports it.</p>
 */
public final class PhiConfigIO {

    private PhiConfigIO() {
    }

    /**
     * Reads a UTF-8 properties file. A missing file produces an empty table, while unreadable or
     * malformed input produces {@code null} after logging one English warning.
     *
     * @param file      the properties file.
     * @param logPrefix the English log prefix, for example {@code [Performance]}.
     * @return the loaded properties, an empty table when missing, or {@code null} on failure.
     */
    public static Properties readPropertiesOrNull(File file, String logPrefix) {
        if (file == null) {
            return null;
        }
        Properties properties = new Properties();
        if (!file.isFile()) {
            return properties;
        }

        java.io.BufferedReader reader = null;
        try {
            reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8);
            properties.load(reader);
            return properties;
        } catch (IOException exception) {
            PhiLogger.warn(logPrefix + "could not read " + file.getName() + ": "
                    + exception.getMessage());
            return null;
        } catch (IllegalArgumentException exception) {
            PhiLogger.warn(logPrefix + "malformed " + file.getName() + ": "
                    + exception.getMessage());
            return null;
        } finally {
            IoUtils.closeQuietly(reader);
        }
    }

    /**
     * Writes properties atomically as UTF-8.
     *
     * @param file       the target properties file.
     * @param properties the properties to store.
     * @param comment    the optional {@link Properties#store} comment.
     * @param logPrefix  the English log prefix.
     * @return true when the target file was replaced.
     */
    public static boolean saveProperties(File file, Properties properties, String comment,
                                         String logPrefix) {
        if (file == null || properties == null) {
            return false;
        }
        Path target = file.getAbsoluteFile().toPath();
        Path temporary = null;
        try {
            temporary = createTemporarySibling(target);
            BufferedWriter writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8);
            try {
                properties.store(writer, comment);
            } finally {
                IoUtils.closeQuietly(writer);
            }
            replaceAtomically(temporary, target, logPrefix);
            temporary = null;
            return true;
        } catch (IOException exception) {
            PhiLogger.error(logPrefix + "could not write " + file.getName() + ": "
                    + exception.getMessage());
            return false;
        } catch (IllegalArgumentException exception) {
            PhiLogger.error(logPrefix + "could not encode " + file.getName() + ": "
                    + exception.getMessage());
            return false;
        } finally {
            deleteTemporary(temporary);
        }
    }

    /**
     * Writes raw bytes atomically.
     *
     * @param file      the target file.
     * @param bytes     the bytes to write.
     * @param logPrefix the English log prefix.
     * @return true when the target file was replaced.
     */
    public static boolean writeBytesAtomic(File file, byte[] bytes, String logPrefix) {
        if (file == null || bytes == null) {
            return false;
        }
        Path target = file.getAbsoluteFile().toPath();
        Path temporary = null;
        try {
            temporary = createTemporarySibling(target);
            Files.write(temporary, bytes);
            replaceAtomically(temporary, target, logPrefix);
            temporary = null;
            return true;
        } catch (IOException exception) {
            PhiLogger.error(logPrefix + "could not write " + file.getName() + ": "
                    + exception.getMessage());
            return false;
        } finally {
            deleteTemporary(temporary);
        }
    }

    /**
     * Reads a file completely up to a hard byte limit.
     *
     * @param file  the file.
     * @param limit maximum accepted bytes.
     * @return the bytes, or {@code null} when the file is missing, larger than the limit or unreadable.
     */
    public static byte[] readBytesBounded(File file, int limit) {
        if (file == null || !file.isFile() || limit < 0 || file.length() > limit) {
            return null;
        }
        try {
            return Files.readAllBytes(file.toPath());
        } catch (IOException exception) {
            return null;
        }
    }

    private static Path createTemporarySibling(Path target) throws IOException {
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
            return Files.createTempFile(parent, target.getFileName().toString() + ".", ".tmp");
        }
        return Files.createTempFile(target.getFileName().toString() + ".", ".tmp");
    }

    private static void replaceAtomically(Path temporary, Path target, String logPrefix)
            throws IOException {
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException exception) {
            PhiLogger.warn(logPrefix + "atomic replace is not supported for "
                    + target.getFileName() + "; using a standard move");
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void deleteTemporary(Path temporary) {
        if (temporary != null) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException ignored) {
                // Best effort cleanup; the previous file remains intact.
            }
        }
    }
}
