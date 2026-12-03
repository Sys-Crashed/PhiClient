package org.dpdns.syscrashed.phiclient.utils;

/**
 * Central constants shared across the client (package {@code org.dpdns.syscrashed.phiclient.utils}).
 *
 * <p>Collects the magic numbers that were previously duplicated across the config, music and
 * compatibility layers so they have a single source of truth.</p>
 */
public final class PhiConstants {

    /** The name of the client data folder inside the game directory (config, music, binaries). */
    public static final String CLIENT_DIR = "PhiClient";

    /** Default buffer size for I/O copy operations. */
    public static final int BUFFER_SIZE = 8192;

    /** How often the music folder is rescanned for changes (milliseconds). */
    public static final long MUSIC_RESCAN_INTERVAL_MS = 4000L;

    /** The PCM output sample rate used by the audio decoders (Hz). */
    public static final int PCM_SAMPLE_RATE = 44100;

    /** Bytes per PCM frame (16-bit stereo little-endian). */
    public static final int PCM_BYTES_PER_FRAME = 4;

    private PhiConstants() {
    }
}
