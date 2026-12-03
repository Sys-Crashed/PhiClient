package org.dpdns.syscrashed.phiclient.gui.util;

/**
 * Formats a duration for the interface (package {@code org.dpdns.syscrashed.phiclient.gui.util}).
 *
 * <p>The interface shows durations in the {@code m:ss} format (for example {@code 0:05} or
 * {@code 12:47}). The music page shows the playback position and the length of the current track, the
 * song list shows the length of a track - and a track whose length is not known yet shows a
 * placeholder.</p>
 */
public final class TimeFormat {

    /** The placeholder for a duration that is not known (yet). */
    public static final String UNKNOWN = "--:--";

    private TimeFormat() {
    }

    /**
     * Formats a playback time as {@code m:ss}.
     *
     * <p>Negative times are clamped to zero: a position of the player is never negative, but the
     * progress can briefly be negative while the track is still loading.</p>
     *
     * @param seconds the time in seconds.
     * @return the formatted time.
     */
    public static String format(float seconds) {
        return clock(Math.max(0, (int) seconds));
    }

    /**
     * Formats the length of a track as {@code m:ss}; an unknown length shows a placeholder.
     *
     * @param seconds the length in seconds.
     * @return the formatted length.
     */
    public static String formatTrack(double seconds) {
        if (seconds <= 0.0D) {
            return UNKNOWN;
        }

        return clock((int) seconds);
    }

    /**
     * Formats a whole number of seconds as {@code m:ss}.
     */
    private static String clock(int total) {
        int minutes = total / 60;
        int rest = total % 60;

        return minutes + ":" + (rest < 10 ? "0" + rest : Integer.toString(rest));
    }
}
