package org.dpdns.syscrashed.phiclient.management.music;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.utils.PhiConfigIO;
import org.dpdns.syscrashed.phiclient.utils.PhiPaths;

/**
 * Persists the music subsystem settings and the user data (package
 * {@code org.dpdns.syscrashed.phiclient.management.music}).
 *
 * <p>The config is a UTF-8 {@link Properties} file at {@code <game dir>/PhiClient/music.properties}
 * (the same pattern as {@code PhiLanguageConfig}). It stores the volume, the repeat mode, the library
 * view, the favorite identifiers, the named playlists with their track order and the last played
 * track. Track identifiers are {@code ;} separated; the playlist names never appear as property keys,
 * so arbitrary display names stay round-trip safe.</p>
 */
public final class PhiMusicConfig {

    /** Legacy separator between track identifiers inside a property value. */
    private static final String SEPARATOR = ";";

    /** Prefix used by the escaped identifier encoding written by current versions. */
    private static final String ENCODED_PREFIX = "v2:";

    /** Upper bound protecting startup from a forged playlist count. */
    private static final int MAX_PLAYLIST_COUNT = 1024;

    private final File configFile;

    /**
     * Creates the config access for the {@code PhiClient/music.properties} file inside the game
     * directory (the directory convention lives in {@link PhiPaths}).
     */
    public PhiMusicConfig() {
        this(PhiPaths.configFile("music.properties"));
    }

    /**
     * Creates a config access for an explicit file. Primarily used by isolated validation.
     *
     * @param configFile the properties file.
     */
    public PhiMusicConfig(File configFile) {
        if (configFile == null) {
            throw new IllegalArgumentException("Music config file must not be null.");
        }
        this.configFile = configFile.getAbsoluteFile();
    }

    /**
     * A snapshot of the persisted state.
     */
    public static final class State {

        /** The volume in percent {@code [0, 100]}. */
        public int volume = 100;

        /** The repeat mode. */
        public PlayMode playMode = PlayMode.SEQUENTIAL_LOOP;

        /** The library view. */
        public LibraryView view = LibraryView.ALL;

        /** The selected playlist name (empty when the view is not a playlist). */
        public String playlistName = "";

        /** The favorite track identifiers. */
        public final Set<String> favorites = new LinkedHashSet<String>();

        /** The named playlists in stored order. */
        public final List<PhiPlaylist> playlists = new ArrayList<PhiPlaylist>();

        /** The identifier of the last played track (empty when none). */
        public String lastTrackId = "";
    }

    /**
     * Reads the persisted state. Missing or broken files yield the defaults.
     *
     * @return the persisted state (never null).
     */
    public State load() {
        State state = new State();
        if (!this.configFile.isFile()) {
            return state;
        }

        Properties properties = PhiConfigIO.readPropertiesOrNull(this.configFile,
                "PhiMusicConfig - ");
        if (properties == null) {
            return state;
        }

        state.volume = parseInt(properties.getProperty("music.volume"), state.volume);
        state.volume = Math.max(0, Math.min(100, state.volume));
        state.playMode = parseMode(properties.getProperty("music.playmode"), state.playMode);
        state.view = parseView(properties.getProperty("music.view"), state.view);
        state.playlistName = properties.getProperty("music.playlistname", "");
        state.lastTrackId = properties.getProperty("music.lasttrack", "");
        readFavorites(properties, state.favorites);
        readPlaylists(properties, state.playlists);
        return state;
    }

    /**
     * Writes the persisted state.
     *
     * @param volume       the volume in percent.
     * @param mode         the repeat mode.
     * @param view         the library view.
     * @param playlistName the selected playlist name.
     * @param favorites    the favorite track identifiers.
     * @param playlists    the named playlists.
     * @param lastTrackId  the identifier of the last played track.
     */
    public void save(int volume, PlayMode mode, LibraryView view, String playlistName,
                     Set<String> favorites, List<PhiPlaylist> playlists, String lastTrackId) {
        Properties properties = new Properties();
        properties.setProperty("music.volume", String.valueOf(Math.max(0, Math.min(100, volume))));
        properties.setProperty("music.playmode", mode != null ? mode.name() : PlayMode.SEQUENTIAL_LOOP.name());
        properties.setProperty("music.view", view != null ? view.name() : LibraryView.ALL.name());
        properties.setProperty("music.playlistname", playlistName != null ? playlistName : "");
        properties.setProperty("music.lasttrack", lastTrackId != null ? lastTrackId : "");
        properties.setProperty("music.favorites", encodeIds(favorites));
        properties.setProperty("music.playlist.count", String.valueOf(playlists.size()));
        for (int i = 0; i < playlists.size(); i++) {
            PhiPlaylist playlist = playlists.get(i);
            properties.setProperty("music.playlist." + i + ".name", playlist.getName());
            properties.setProperty("music.playlist." + i + ".tracks",
                    encodeIds(playlist.getTracks()));
        }

        PhiConfigIO.saveProperties(this.configFile, properties, "PhiClient music settings",
                "PhiMusicConfig - ");
    }

    /**
     * Reads the favorite identifiers.
     */
    private void readFavorites(Properties properties, Set<String> target) {
        String value = properties.getProperty("music.favorites", "");
        target.addAll(decodeIds(value));
    }

    /**
     * Reads the playlists by index.
     */
    private void readPlaylists(Properties properties, List<PhiPlaylist> target) {
        int count = parseInt(properties.getProperty("music.playlist.count"), 0);
        if (count < 0 || count > MAX_PLAYLIST_COUNT) {
            PhiLogger.warn("PhiMusicConfig - invalid playlist count " + count
                    + "; ignoring playlist entries");
            return;
        }
        for (int i = 0; i < count; i++) {
            String name = properties.getProperty("music.playlist." + i + ".name", "");
            if (name.isEmpty()) {
                continue;
            }
            PhiPlaylist playlist = new PhiPlaylist(name);
            String value = properties.getProperty("music.playlist." + i + ".tracks", "");
            for (String id : decodeIds(value)) {
                playlist.addTrack(id);
            }
            target.add(playlist);
        }
    }

    /**
     * Escapes identifiers and joins them with the separator. The version prefix distinguishes the
     * new format from legacy unescaped values.
     */
    private static String encodeIds(Iterable<String> ids) {
        StringBuilder builder = new StringBuilder(ENCODED_PREFIX);
        boolean first = true;
        for (String id : ids) {
            if (!first) {
                builder.append(SEPARATOR);
            }
            first = false;
            builder.append(escapeId(id));
        }
        return builder.toString();
    }

    private static String escapeId(String id) {
        if (id == null) {
            return "";
        }
        return id.replace("%", "%25").replace(SEPARATOR, "%3B");
    }

    /**
     * Decodes either the escaped v2 format or the legacy semicolon-separated format.
     */
    private static List<String> decodeIds(String value) {
        List<String> result = new ArrayList<String>();
        if (value == null || value.isEmpty()) {
            return result;
        }
        boolean encoded = value.startsWith(ENCODED_PREFIX);
        String payload = encoded ? value.substring(ENCODED_PREFIX.length()) : value;
        String[] parts = payload.split(SEPARATOR, -1);
        for (String part : parts) {
            String id = encoded ? unescapeId(part) : part.trim();
            if (!id.isEmpty()) {
                result.add(id);
            }
        }
        return result;
    }

    private static String unescapeId(String value) {
        StringBuilder result = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char current = value.charAt(index);
            if (current == '%' && index + 2 < value.length()) {
                String code = value.substring(index + 1, index + 3);
                if ("25".equals(code)) {
                    result.append('%');
                    index += 2;
                    continue;
                }
                if ("3B".equalsIgnoreCase(code)) {
                    result.append(';');
                    index += 2;
                    continue;
                }
            }
            result.append(current);
        }
        return result.toString();
    }

    private static int parseInt(String value, int fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static PlayMode parseMode(String value, PlayMode fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return PlayMode.valueOf(value.trim());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static LibraryView parseView(String value, LibraryView fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return LibraryView.valueOf(value.trim());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
