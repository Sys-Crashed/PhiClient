package org.dpdns.syscrashed.phiclient.utils;

import java.io.Closeable;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

/**
 * Shared I/O helpers (package {@code org.dpdns.syscrashed.phiclient.utils}).
 *
 * <p>Converges the {@code closeQuietly} implementations and the direct-buffer construction that were
 * previously duplicated across {@code ResourceUtils}, {@code FontManager}, the music config and the
 * native installer.</p>
 */
public final class IoUtils {

    private IoUtils() {
    }

    /**
     * Closes a closeable and swallows any failure.
     *
     * @param closeable the resource to close, may be {@code null}.
     */
    public static void closeQuietly(Closeable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (Exception ignored) {
                // best effort
            }
        }
    }

    /**
     * Reads an input stream completely while enforcing a hard byte limit.
     *
     * @param input the stream to read.
     * @param limit maximum accepted bytes.
     * @return the bytes, or {@code null} when the stream is missing, unreadable or too large.
     */
    public static byte[] readAllBytes(InputStream input, int limit) {
        if (input == null || limit < 0) {
            return null;
        }
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) >= 0) {
                total += read;
                if (total > limit) {
                    return null;
                }
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        } catch (IOException exception) {
            return null;
        }
    }

    /**
     * Wraps raw bytes into a direct, native-ordered buffer and flips it for reading.
     *
     * @param bytes the raw bytes.
     * @return a direct buffer ready to be read from the start.
     */
    public static ByteBuffer toDirectBuffer(byte[] bytes) {
        return toDirectBuffer(bytes, 0, bytes.length);
    }

    /**
     * Wraps a slice of raw bytes into a direct, native-ordered buffer and flips it for reading.
     *
     * @param bytes  the raw bytes.
     * @param offset the start offset in {@code bytes}.
     * @param length the number of bytes to copy.
     * @return a direct buffer ready to be read from the start.
     */
    public static ByteBuffer toDirectBuffer(byte[] bytes, int offset, int length) {
        ByteBuffer data = ByteBuffer.allocateDirect(length).order(ByteOrder.nativeOrder());
        data.put(bytes, offset, length);
        ((Buffer) data).flip();
        return data;
    }

    /**
     * Reads a file into a direct, native-ordered buffer (the layout NanoVG expects for
     * {@code nvgCreateFontMem}).
     *
     * @param file the file to read.
     * @return the direct buffer, or {@code null} when the read fails.
     */
    public static ByteBuffer readFileToDirectBuffer(File file) {
        InputStream in = null;
        try {
            byte[] bytes = new byte[(int) file.length()];
            in = new FileInputStream(file);
            int offset = 0;
            while (offset < bytes.length) {
                int read = in.read(bytes, offset, bytes.length - offset);
                if (read < 0) {
                    break;
                }
                offset += read;
            }
            return toDirectBuffer(bytes, 0, offset);
        } catch (IOException e) {
            PhiLogger.warn("Failed to read file into a direct buffer: " + file);
            return null;
        } finally {
            closeQuietly(in);
        }
    }
}
