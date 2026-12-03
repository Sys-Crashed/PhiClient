package org.dpdns.syscrashed.phiclient.i18n;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.utils.ResourceUtils;

/**
 * Loads and holds the in-memory translation tables (package
 * {@code org.dpdns.syscrashed.phiclient.i18n}).
 *
 * <p>All three bundled {@code .lang} files are parsed once by {@link #load()} into one immutable
 * {@code Map} per language. The tables are owned here and consumed by the {@link PhiI18n} facade and
 * the {@link LanguageValidator}; switching the language never touches this class, so it stays
 * read-only after initialization.</p>
 */
public final class LanguageTable {

    private static final String WARN_CATEGORY = "PhiI18n";

    private static final EnumMap<PhiLanguage, Map<String, String>> TABLES =
            new EnumMap<PhiLanguage, Map<String, String>>(PhiLanguage.class);

    private LanguageTable() {
    }

    /**
     * Loads and parses every bundled {@code .lang} resource into memory.
     */
    public static void load() {
        for (PhiLanguage language : PhiLanguage.values()) {
            String content = ResourceUtils.readUtf8Text(language.getResourcePath(), LanguageTable.class);
            TABLES.put(language, parse(content, language.getId()));
        }
    }

    /**
     * @param language the language.
     * @return the parsed table for the language, or {@code null} when it has not been loaded.
     */
    public static Map<String, String> getTable(PhiLanguage language) {
        return TABLES.get(language);
    }

    /**
     * @param language the language.
     * @return the number of keys in the language's table (0 when not loaded).
     */
    public static int keyCount(PhiLanguage language) {
        Map<String, String> table = TABLES.get(language);
        return table != null ? table.size() : 0;
    }

    /**
     * Parses a {@code .lang} file body into a key-value map. Lines are {@code key=value} pairs;
     * {@code #} starts a comment and blank lines are skipped. Values may contain {@code \n} escapes
     * and the first {@code =} splits key and value, so values may contain further {@code =} signs.
     * Duplicate keys keep the first occurrence and warn.
     *
     * @param content  the file body, may be {@code null} (yields an empty map).
     * @param resource the resource name for log messages.
     * @return the parsed map, never {@code null}.
     */
    private static Map<String, String> parse(String content, String resource) {
        Map<String, String> result = new HashMap<String, String>();
        if (content == null) {
            return result;
        }
        String[] lines = content.split("\\r?\\n");
        int lineNumber = 0;
        for (String raw : lines) {
            lineNumber++;
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int separator = line.indexOf('=');
            if (separator <= 0) {
                PhiLogger.warn(WARN_CATEGORY + " - malformed line in " + resource + ":"
                        + lineNumber + ": '" + line + "'");
                continue;
            }
            String key = line.substring(0, separator).trim();
            String value = unescape(line.substring(separator + 1));
            if (result.containsKey(key)) {
                PhiLogger.warn(WARN_CATEGORY + " - duplicate key '" + key + "' in " + resource
                        + ":" + lineNumber + ", keeping the first value");
            } else {
                result.put(key, value);
            }
        }
        return result;
    }

    /**
     * Reverts the {@code \n} escapes stored in {@code .lang} files back to real newlines.
     *
     * @param value the raw value.
     * @return the value with escapes resolved.
     */
    private static String unescape(String value) {
        return value.replace("\\n", "\n");
    }
}
