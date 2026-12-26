package org.dpdns.syscrashed.phiclient.gui.screen.category.settings;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcon;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;

/**
 * Stable Settings groups shown on the Settings home page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.settings}).
 */
public enum SettingsGroup {

    /** Theme and HUD appearance settings. */
    APPEARANCE("appearance", PhiIcons.CONTRAST, "settings.appearance.title",
            "settings.appearance.summary"),

    /** Interface language selection. */
    LANGUAGE("language", PhiIcons.LANGUAGE, "settings.language.title", "settings.language.desc");

    private final String id;
    private final PhiIcon icon;
    private final String titleKey;
    private final String summaryKey;

    SettingsGroup(String id, PhiIcon icon, String titleKey, String summaryKey) {
        this.id = id;
        this.icon = icon;
        this.titleKey = titleKey;
        this.summaryKey = summaryKey;
    }

    /**
     * @return the stable lowercase group identifier.
     */
    public String getId() {
        return this.id;
    }

    /**
     * @return the icon shown on the group row and subpage header.
     */
    public PhiIcon getIcon() {
        return this.icon;
    }

    /**
     * @return the localization key of the group title.
     */
    public String getTitleKey() {
        return this.titleKey;
    }

    /**
     * @return the localization key of the group summary.
     */
    public String getSummaryKey() {
        return this.summaryKey;
    }
}
