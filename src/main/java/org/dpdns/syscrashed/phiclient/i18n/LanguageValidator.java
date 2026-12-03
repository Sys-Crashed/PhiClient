package org.dpdns.syscrashed.phiclient.i18n;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

/**
 * Validates the translation tables (package {@code org.dpdns.syscrashed.phiclient.i18n}).
 *
 * <p>Verifies that the key sets of {@code zh_CN} and {@code ja_JP} agree with the {@code en_US}
 * baseline (which is the source of truth). Missing keys degrade to the English text; extra keys are
 * reported so stale translations are cleaned up. Never throws.</p>
 */
public final class LanguageValidator {

    private static final String WARN_CATEGORY = "PhiI18n";

    private LanguageValidator() {
    }

    /**
     * Compares each non-English table against the English baseline and reports missing / extra keys.
     */
    public static void validate() {
        Map<String, String> baseline = LanguageTable.getTable(PhiLanguage.EN_US);
        if (baseline == null || baseline.isEmpty()) {
            PhiLogger.error("PhiI18n validation skipped: en_US table is empty.");
            return;
        }
        for (PhiLanguage language : PhiLanguage.values()) {
            if (language == PhiLanguage.EN_US) {
                continue;
            }
            Map<String, String> table = LanguageTable.getTable(language);
            if (table == null) {
                PhiLogger.error("PhiI18n validation: " + language.getId() + " table missing.");
                continue;
            }
            Set<String> missing = new HashSet<String>(baseline.keySet());
            missing.removeAll(table.keySet());
            Set<String> extra = new HashSet<String>(table.keySet());
            extra.removeAll(baseline.keySet());
            if (!missing.isEmpty()) {
                PhiLogger.error("PhiI18n validation: " + language.getId() + " misses "
                        + missing.size() + " keys: " + abbreviate(missing));
            }
            if (!extra.isEmpty()) {
                PhiLogger.warn(WARN_CATEGORY + " validation: " + language.getId() + " has "
                        + extra.size() + " extra keys: " + abbreviate(extra));
            }
        }
    }

    /**
     * Formats a set of keys for a log line, truncating long lists.
     *
     * @param keys the keys to format.
     * @return a comma-separated excerpt.
     */
    private static String abbreviate(Set<String> keys) {
        StringBuilder builder = new StringBuilder();
        int count = 0;
        for (String key : keys) {
            if (count > 0) {
                builder.append(", ");
            }
            builder.append(key);
            count++;
            if (count >= 8) {
                builder.append(", ...");
                break;
            }
        }
        return builder.toString();
    }
}
