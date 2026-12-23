package org.dpdns.syscrashed.phiclient.utils;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

/**
 * Content verification and atomic installation helpers for bundled native resources
 * (package {@code org.dpdns.syscrashed.phiclient.utils}).
 *
 * <p>Files extracted from the client jar are never trusted merely because they exist. The expected
 * SHA-256 comes from the bundled bytes, an existing cache entry must match it, and a replacement is
 * written atomically before the caller may add the path to a class loader or the native path.</p>
 */
public final class PhiFileIntegrity {

    private PhiFileIntegrity() {
    }

    /**
     * Computes the lowercase SHA-256 of raw bytes.
     *
     * @param bytes the bytes to hash.
     * @return the 64-character hexadecimal digest.
     */
    public static String sha256Hex(byte[] bytes) {
        if (bytes == null) {
            throw new IllegalArgumentException("bytes");
        }
        return hex(newDigest().digest(bytes));
    }

    /**
     * Computes one digest over named content parts.
     *
     * @param names  stable labels for the parts.
     * @param parts  content bytes matching the labels.
     * @return the 64-character hexadecimal digest.
     */
    public static String combinedSha256Hex(String[] names, byte[][] parts) {
        if (names == null || parts == null || names.length != parts.length) {
            throw new IllegalArgumentException("content parts");
        }
        MessageDigest digest = newDigest();
        for (int index = 0; index < parts.length; index++) {
            String name = names[index] != null ? names[index] : "";
            digest.update(name.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            if (parts[index] == null) {
                throw new IllegalArgumentException("content part " + index);
            }
            digest.update(parts[index]);
        }
        return hex(digest.digest());
    }

    /**
     * Installs bytes atomically and returns success only when the resulting file matches their
     * SHA-256. An already matching file is reused without rewriting it.
     *
     * @param target    the final cache file.
     * @param bytes     the trusted bundled bytes.
     * @param logPrefix the English log prefix.
     * @return true when the target exists and matches the bundled content.
     */
    public static boolean installVerified(File target, byte[] bytes, String logPrefix) {
        if (target == null || bytes == null) {
            return false;
        }
        String expected = sha256Hex(bytes);
        if (target.isFile() && expected.equals(sha256Hex(target))) {
            return true;
        }
        if (!PhiConfigIO.writeBytesAtomic(target, bytes, logPrefix)) {
            return false;
        }
        if (!expected.equals(sha256Hex(target))) {
            PhiLogger.error(logPrefix + "verification failed for " + target.getAbsolutePath());
            return false;
        }
        return true;
    }

    private static String sha256Hex(File file) {
        if (file == null || !file.isFile()) {
            return "";
        }
        InputStream input = null;
        try {
            input = new FileInputStream(file);
            MessageDigest digest = newDigest();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                digest.update(buffer, 0, read);
            }
            return hex(digest.digest());
        } catch (IOException exception) {
            return "";
        } finally {
            IoUtils.closeQuietly(input);
        }
    }

    private static MessageDigest newDigest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            result.append(Character.forDigit((value >>> 4) & 0x0F, 16));
            result.append(Character.forDigit(value & 0x0F, 16));
        }
        return result.toString();
    }
}
