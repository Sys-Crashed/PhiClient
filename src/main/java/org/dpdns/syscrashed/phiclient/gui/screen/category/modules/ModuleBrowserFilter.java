package org.dpdns.syscrashed.phiclient.gui.screen.category.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting;

/**
 * Filtering rules of the module browser
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.modules}).
 *
 * <p>The search is locale-aware at lookup time and matches the module's stable id, localized name,
 * localized description and the stable/localized names of its settings. The comparison itself is
 * case-insensitive. Category options are derived only from categories that occur in the current
 * registry, in the stable enum order.</p>
 */
public final class ModuleBrowserFilter {

    private ModuleBrowserFilter() {
    }

    /**
     * @param modules  the complete module registry.
     * @param category the selected category, or {@code null} for All.
     * @param query    the raw search query.
     * @return the modules matching both filters in registry order.
     */
    static List<PhiModule> filter(List<PhiModule> modules, PhiModuleCategory category, String query) {
        List<PhiModule> filtered = new ArrayList<PhiModule>();
        if (modules == null) {
            return filtered;
        }

        String normalized = normalize(query);
        for (PhiModule module : modules) {
            if (category != null && module.getCategory() != category) {
                continue;
            }
            if (matches(module, normalized)) {
                filtered.add(module);
            }
        }
        return filtered;
    }

    /**
     * @param modules the complete module registry.
     * @return categories present in the registry, in stable enum order.
     */
    static List<PhiModuleCategory> availableCategories(List<PhiModule> modules) {
        List<PhiModuleCategory> categories = new ArrayList<PhiModuleCategory>();
        if (modules == null) {
            return categories;
        }

        for (PhiModuleCategory category : PhiModuleCategory.values()) {
            for (PhiModule module : modules) {
                if (module.getCategory() == category) {
                    categories.add(category);
                    break;
                }
            }
        }
        return categories;
    }

    static boolean matches(PhiModule module, String normalizedQuery) {
        if (module == null) {
            return false;
        }
        if (normalizedQuery == null || normalizedQuery.isEmpty()) {
            return true;
        }
        if (contains(module.getId(), normalizedQuery)) {
            return true;
        }
        for (PhiSetting<?> setting : module.getSettings()) {
            if (contains(setting.getKey(), normalizedQuery)) {
                return true;
            }
        }
        if (contains(PhiI18n.get(module.getNameKey()), normalizedQuery)
                || contains(PhiI18n.get(module.getDescriptionKey()), normalizedQuery)) {
            return true;
        }

        for (PhiSetting<?> setting : module.getSettings()) {
            String settingKey = "setting." + module.getId() + "." + setting.getKey() + ".name";
            if (contains(PhiI18n.get(settingKey), normalizedQuery)) {
                return true;
            }
        }
        return false;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean contains(String value, String normalizedQuery) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(normalizedQuery);
    }
}
