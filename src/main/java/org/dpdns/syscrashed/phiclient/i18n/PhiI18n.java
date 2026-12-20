package org.dpdns.syscrashed.phiclient.i18n;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

/**
 * The central internationalization facade (package {@code org.dpdns.syscrashed.phiclient.i18n}).
 *
 * <p>The translation tables are loaded and owned by {@link LanguageTable} and validated by
 * {@link LanguageValidator}; this facade only keeps the active language, the listener registry and
 * the lookup fallback chain. Switching the language only swaps the reference of {@code current}, no
 * further I/O happens. Lookup is O(1) per draw call and argument-free calls are zero-allocation. The
 * fallback chain is {@code current language -> en_US -> the key itself} (with a de-duplicated
 * warning), so the UI can never go blank or crash on a missing key - unlike SoarClient, which
 * returns the string {@code "null"}.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #init()} - loads the tables, validates them and reads the persisted language.</li>
 *   <li>{@link #get(String)} / {@link #tr(String, Object...)} - resolve a key in the current language.</li>
 *   <li>{@link #current()} / {@link #available()} - the active and the supported languages.</li>
 *   <li>{@link #setLanguage(PhiLanguage)} - switch language, persist it and notify listeners.</li>
 *   <li>{@link #addListener(LanguageListener)} / {@link #removeListener(LanguageListener)} - manage language-change listeners.</li>
 * </ul>
 */
public final class PhiI18n {

    /**
     * Receives a notification after the language changed. Listeners must not throw; exceptions are
     * caught and logged by {@link #setLanguage(PhiLanguage)}.
     */
    public interface LanguageListener {
        void onLanguageChanged(PhiLanguage language);
    }

    private static final String WARN_CATEGORY = "PhiI18n";

    private static final List<LanguageListener> LISTENERS = new ArrayList<LanguageListener>();

    /** Keys that already produced a missing-key warning, so the log is not spammed every frame. */
    private static final Set<String> WARNED_KEYS = new HashSet<String>();

    private static PhiLanguage current = PhiLanguage.EN_US;

    private static boolean initialized;

    private PhiI18n() {
    }

    /**
     * Loads the three {@code .lang} resources into memory, validates that their key sets agree and
     * restores the persisted language. Called once from {@code PhiClient.start()} before the GUI
     * subsystem initializes, so every later draw call can resolve keys.
     */
    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        LanguageTable.load();
        LanguageValidator.validate();

        // The stored language is restored only after all tables are loaded, so the fallback chain
        // is complete from the very first lookup.
        current = PhiLanguageConfig.load();

        PhiLogger.info("PhiI18n initialized: " + PhiLanguage.EN_US + " has "
                + LanguageTable.keyCount(PhiLanguage.EN_US) + " keys, language = " + current.getId());
    }

    /**
     * Resolves a key in the current language, falling back to {@code en_US} and finally to the key
     * itself (with a de-duplicated warning).
     *
     * @param key the translation key (must not be {@code null}).
     * @return the translated text; never {@code null}.
     */
    public static String get(String key) {
        if (!initialized) {
            // Defensive: if something resolves before init, fall back to en_US so the UI still works.
            String fallback = lookup(PhiLanguage.EN_US, key);
            if (fallback == null) {
                warnMissing(key);
                return key;
            }
            return fallback;
        }
        String value = lookup(current, key);
        if (value != null) {
            return value;
        }
        value = lookup(PhiLanguage.EN_US, key);
        if (value != null) {
            return value;
        }
        warnMissing(key);
        return key;
    }

    /**
     * Resolves a key in the current language and formats it with {@link String#format}. When no
     * arguments are given this behaves exactly like {@link #get(String)} (zero allocation).
     *
     * @param key  the translation key.
     * @param args the format arguments for the {@code %s}/{@code %d} placeholders.
     * @return the translated and formatted text.
     */
    public static String tr(String key, Object... args) {
        if (args == null || args.length == 0) {
            return get(key);
        }
        try {
            return String.format(get(key), args);
        } catch (Exception e) {
            PhiLogger.error(WARN_CATEGORY + " - failed to format key '" + key + "'", e);
            return get(key);
        }
    }

    /**
     * @return the currently active language.
     */
    public static PhiLanguage current() {
        return current;
    }

    /**
     * @return all supported languages, in declaration order (en_US, zh_CN, ja_JP).
     */
    public static PhiLanguage[] available() {
        return PhiLanguage.values();
    }

    /**
     * Switches the active language, persists the choice and notifies the registered listeners.
     * The language change is reflected by the next frame: {@code GuiPhiHub} listens and forces a
     * full re-layout, which rebuilds every component and thereby refreshes all text caches.
     *
     * @param language the new language; {@code null} falls back to {@link PhiLanguage#EN_US}.
     */
    public static void setLanguage(PhiLanguage language) {
        PhiLanguage previous = current;
        if (!applyWithoutSaving(language, true)) {
            return;
        }
        PhiLanguageConfig.save(current);
        if (previous != current) {
            PhiLogger.info("PhiI18n language switched to " + current.getId());
        }
    }

    /**
     * Applies a language without writing the language file. Profile transactions use this entry to
     * keep theme, language and module changes in one controlled batch.
     *
     * @param language        the requested language; {@code null} falls back to English.
     * @param notifyListeners whether registered layout listeners receive the change now.
     * @return true when the requested language is active.
     */
    public static boolean applyWithoutSaving(PhiLanguage language, boolean notifyListeners) {
        PhiLanguage next = language != null ? language : PhiLanguage.EN_US;
        if (next == current) {
            return true;
        }
        current = next;
        if (notifyListeners) {
            notifyListeners(current);
        }
        return true;
    }

    /**
     * Persists the currently active language through its atomic config writer.
     *
     * @return true when the language file was replaced.
     */
    public static boolean persistCurrent() {
        return PhiLanguageConfig.save(current);
    }

    /**
     * Registers a language-change listener. Registrations are permanent for the session unless
     * removed via {@link #removeListener(LanguageListener)}.
     *
     * @param listener the listener, ignored if {@code null}.
     */
    public static void addListener(LanguageListener listener) {
        if (listener != null && !LISTENERS.contains(listener)) {
            LISTENERS.add(listener);
        }
    }

    /**
     * Removes a previously registered language-change listener. Safe to call with a listener that is
     * not (or no longer) registered.
     *
     * @param listener the listener, ignored if {@code null}.
     */
    public static void removeListener(LanguageListener listener) {
        if (listener != null) {
            LISTENERS.remove(listener);
        }
    }

    /**
     * Looks up a key in a single language's table.
     *
     * @param language the language.
     * @param key      the translation key.
     * @return the value, or {@code null} when the table or the key is missing.
     */
    private static String lookup(PhiLanguage language, String key) {
        Map<String, String> table = LanguageTable.getTable(language);
        return table != null ? table.get(key) : null;
    }

    /**
     * Logs a missing-key warning once per key, so per-frame lookups of an unknown key do not spam
     * the log.
     *
     * @param key the missing key.
     */
    private static void warnMissing(String key) {
        synchronized (WARNED_KEYS) {
            if (WARNED_KEYS.add(key)) {
                PhiLogger.warn(WARN_CATEGORY + " - missing translation for key '" + key
                        + "', falling back to en_US or the key itself");
            }
        }
    }

    /**
     * Notifies all listeners, isolating failures so a broken listener cannot abort the switch.
     *
     * @param language the new language.
     */
    private static void notifyListeners(PhiLanguage language) {
        for (LanguageListener listener : new ArrayList<LanguageListener>(LISTENERS)) {
            try {
                listener.onLanguageChanged(language);
            } catch (Exception e) {
                PhiLogger.error(WARN_CATEGORY + " - language listener failed", e);
            }
        }
    }
}
