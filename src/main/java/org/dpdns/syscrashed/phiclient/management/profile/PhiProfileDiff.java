package org.dpdns.syscrashed.phiclient.management.profile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSelection;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSlot;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiFaceMaskSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiHeadphoneSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiSantaHatSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiSunglassesSettings;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudPlacement;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiChoiceSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiKeybindSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting;

/**
 * Semantic before/after difference between two complete Profile snapshots (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile}).
 *
 * <p>Entries carry stable translation keys and raw semantic values. They never contain translated
 * text, which keeps a prepared apply preview correct even when the same transaction switches the
 * interface language.</p>
 */
public final class PhiProfileDiff {

    /** Display value kind of a diff entry. */
    public enum ValueKind {
        TEXT,
        BOOLEAN,
        THEME,
        LANGUAGE,
        HORIZONTAL_ANCHOR,
        VERTICAL_ANCHOR,
        COSMETIC,
        COSMETIC_COLOR,
        KEYBIND,
        CHOICE
    }

    /**
     * One changed semantic value.
     */
    public static final class Entry {

        private final String ownerKey;
        private final String labelKey;
        private final String changeKey;
        private final String optionKeyPrefix;
        private final String before;
        private final String after;
        private final ValueKind kind;

        /**
         * @param labelKey  i18n key of the item name.
         * @param changeKey optional i18n key that wraps the label, or null.
         * @param before    canonical before value.
         * @param after     canonical after value.
         * @param kind      display value kind.
         */
        public Entry(String labelKey, String changeKey, String before, String after,
                     ValueKind kind) {
            this(null, labelKey, changeKey, null, before, after, kind);
        }

        /**
         * @param ownerKey  optional i18n key of the owning module or cosmetic.
         * @param labelKey  i18n key of the item name.
         * @param changeKey optional i18n key that wraps the label, or null.
         * @param before    canonical before value.
         * @param after     canonical after value.
         * @param kind      display value kind.
         */
        public Entry(String ownerKey, String labelKey, String changeKey, String before,
                     String after, ValueKind kind) {
            this(ownerKey, labelKey, changeKey, null, before, after, kind);
        }

        /**
         * @param ownerKey        optional i18n key of the owning module or cosmetic.
         * @param labelKey        i18n key of the item name.
         * @param changeKey       optional i18n key that wraps the label, or null.
         * @param optionKeyPrefix optional i18n prefix for localized choice values, or null.
         * @param before          canonical before value.
         * @param after           canonical after value.
         * @param kind            display value kind.
         */
        public Entry(String ownerKey, String labelKey, String changeKey,
                     String optionKeyPrefix, String before, String after, ValueKind kind) {
            this.ownerKey = ownerKey;
            this.labelKey = labelKey;
            this.changeKey = changeKey;
            this.optionKeyPrefix = optionKeyPrefix;
            this.before = before;
            this.after = after;
            this.kind = kind;
        }

        /** @return optional i18n key of the owning module or cosmetic, or {@code null}. */
        public String getOwnerKey() {
            return this.ownerKey;
        }

        /** @return i18n key of the item name. */
        public String getLabelKey() {
            return this.labelKey;
        }

        /** @return optional wrapper key, or {@code null}. */
        public String getChangeKey() {
            return this.changeKey;
        }

        /** @return optional i18n prefix for localized choice values, or {@code null}. */
        public String getOptionKeyPrefix() {
            return this.optionKeyPrefix;
        }

        /** @return canonical before value. */
        public String getBefore() {
            return this.before;
        }

        /** @return canonical after value. */
        public String getAfter() {
            return this.after;
        }

        /** @return value display kind. */
        public ValueKind getKind() {
            return this.kind;
        }
    }

    private final List<Entry> entries;

    private PhiProfileDiff(List<Entry> entries) {
        this.entries = Collections.unmodifiableList(new ArrayList<Entry>(entries));
    }

    /**
     * Computes the difference from the current complete snapshot to a candidate snapshot.
     *
     * @param before the current snapshot.
     * @param after  the candidate snapshot.
     * @return an immutable ordered diff.
     */
    public static PhiProfileDiff between(PhiProfileSnapshot before, PhiProfileSnapshot after) {
        return between(before, after, null);
    }

    /**
     * Computes the difference from the current complete snapshot to a candidate snapshot, using
     * captured module definitions to localize finite-choice values.
     *
     * @param before the current snapshot.
     * @param after  the candidate snapshot.
     * @param schema immutable module schema captured on the client thread, or {@code null}.
     * @return an immutable ordered diff.
     */
    public static PhiProfileDiff between(PhiProfileSnapshot before, PhiProfileSnapshot after,
                                         PhiProfileSchema schema) {
        List<Entry> entries = new ArrayList<Entry>();
        if (before == null || after == null) {
            return new PhiProfileDiff(entries);
        }

        if (before.getSettings().getTheme() != after.getSettings().getTheme()) {
            entries.add(new Entry("settings.theme.title", null,
                    before.getSettings().getTheme().getId(),
                    after.getSettings().getTheme().getId(), ValueKind.THEME));
        }
        if (before.getSettings().getLanguage() != after.getSettings().getLanguage()) {
            entries.add(new Entry("settings.language.title", null,
                    before.getSettings().getLanguage().getId(),
                    after.getSettings().getLanguage().getId(), ValueKind.LANGUAGE));
        }
        if (before.getSettings().isHudRoundedCorners()
                != after.getSettings().isHudRoundedCorners()) {
            entries.add(new Entry("settings.hud_rounded.title", null,
                    Boolean.toString(before.getSettings().isHudRoundedCorners()),
                    Boolean.toString(after.getSettings().isHudRoundedCorners()),
                    ValueKind.BOOLEAN));
        }

        TreeSet<String> moduleIds = new TreeSet<String>();
        moduleIds.addAll(before.getModules().keySet());
        moduleIds.addAll(after.getModules().keySet());
        for (String moduleId : moduleIds) {
            PhiProfileSnapshot.ModuleState left = before.getModule(moduleId);
            PhiProfileSnapshot.ModuleState right = after.getModule(moduleId);
            if (left == null || right == null) {
                continue;
            }
            String moduleLabel = "module." + moduleId + ".name";
            if (left.isEnabled() != right.isEnabled()) {
                entries.add(new Entry(moduleLabel, "profile.diff.module_enabled",
                        Boolean.toString(left.isEnabled()), Boolean.toString(right.isEnabled()),
                        ValueKind.BOOLEAN));
            }

            TreeSet<String> settingKeys = new TreeSet<String>();
            settingKeys.addAll(left.getSettings().keySet());
            settingKeys.addAll(right.getSettings().keySet());
            for (String settingKey : settingKeys) {
                String oldValue = left.getSettings().get(settingKey);
                String newValue = right.getSettings().get(settingKey);
                if (oldValue != null && newValue != null && !oldValue.equals(newValue)) {
                    String settingLabel =
                            "setting." + moduleId + "." + settingKey + ".name";
                    String optionPrefix =
                            choiceOptionPrefix(schema, moduleId, settingKey);
                    if (optionPrefix != null) {
                        entries.add(new Entry(moduleLabel, settingLabel, null,
                                optionPrefix, oldValue, newValue, ValueKind.CHOICE));
                    } else if (isKeybindSetting(schema, moduleId, settingKey)) {
                        entries.add(new Entry(moduleLabel, settingLabel, null,
                                oldValue, newValue, ValueKind.KEYBIND));
                    } else {
                        entries.add(new Entry(moduleLabel, settingLabel, null,
                                oldValue, newValue, valueKind(oldValue, newValue)));
                    }
                }
            }

            addPlacementDiff(entries, moduleId, moduleLabel, left.getPlacement(),
                    right.getPlacement());
        }

        addCosmeticDiff(entries, before.getCosmetics(), after.getCosmetics());

        return new PhiProfileDiff(entries);
    }

    private static void addCosmeticDiff(List<Entry> entries, PhiCosmeticSelection left,
                                        PhiCosmeticSelection right) {
        String leftHead = left.getConfigValue(PhiCosmeticSlot.HEAD);
        String rightHead = right.getConfigValue(PhiCosmeticSlot.HEAD);
        if (!leftHead.equals(rightHead)) {
            entries.add(new Entry("profile.diff.cosmetic_head", null, leftHead, rightHead,
                    ValueKind.COSMETIC));
        }

        PhiHeadphoneSettings leftHeadphone = left.getHeadphoneSettings();
        PhiHeadphoneSettings rightHeadphone = right.getHeadphoneSettings();
        if (leftHeadphone.getColorScheme() != rightHeadphone.getColorScheme()) {
            entries.add(new Entry("cosmetic.headphone.name", "setting.headphone.color.name",
                    null,
                    leftHeadphone.getColorScheme().getId(),
                    rightHeadphone.getColorScheme().getId(),
                    ValueKind.COSMETIC_COLOR));
        }
        if (leftHeadphone.isMicrophoneEnabled()
                != rightHeadphone.isMicrophoneEnabled()) {
            entries.add(new Entry("cosmetic.headphone.name",
                    "setting.headphone.microphone.name", null,
                    Boolean.toString(leftHeadphone.isMicrophoneEnabled()),
                    Boolean.toString(rightHeadphone.isMicrophoneEnabled()),
                    ValueKind.BOOLEAN));
        }

        PhiSantaHatSettings leftSantaHat = left.getSantaHatSettings();
        PhiSantaHatSettings rightSantaHat = right.getSantaHatSettings();
        if (leftSantaHat.isTilted() != rightSantaHat.isTilted()) {
            entries.add(new Entry("cosmetic.christmas_hat.name",
                    "setting.santa_hat.tilted.name", null,
                    Boolean.toString(leftSantaHat.isTilted()),
                    Boolean.toString(rightSantaHat.isTilted()),
                    ValueKind.BOOLEAN));
        }

        PhiFaceMaskSettings leftMask = left.getFaceMaskSettings();
        PhiFaceMaskSettings rightMask = right.getFaceMaskSettings();
        if (leftMask.getColor() != rightMask.getColor()) {
            entries.add(new Entry("cosmetic.mask.name", "setting.mask.color.name", null,
                    "setting.mask.color.option.", leftMask.getColor().getId(),
                    rightMask.getColor().getId(), ValueKind.CHOICE));
        }
        if (Float.compare(leftMask.getVerticalOffset(), rightMask.getVerticalOffset()) != 0) {
            entries.add(new Entry("cosmetic.mask.name", "setting.mask.offset.name", null,
                    formatFloat(leftMask.getVerticalOffset()),
                    formatFloat(rightMask.getVerticalOffset()), ValueKind.TEXT));
        }

        PhiSunglassesSettings leftSunglasses = left.getSunglassesSettings();
        PhiSunglassesSettings rightSunglasses = right.getSunglassesSettings();
        if (leftSunglasses.getLensColor() != rightSunglasses.getLensColor()) {
            entries.add(new Entry("cosmetic.sunglasses.name",
                    "setting.sunglasses.lensColor.name", null,
                    "setting.sunglasses.lensColor.option.",
                    leftSunglasses.getLensColor().getId(),
                    rightSunglasses.getLensColor().getId(), ValueKind.CHOICE));
        }
    }

    private static void addPlacementDiff(List<Entry> entries, String moduleId, String moduleLabel,
                                         PhiProfileSnapshot.Placement left,
                                         PhiProfileSnapshot.Placement right) {
        if (left == null || right == null) {
            return;
        }
        if (left.getAnchorX() != right.getAnchorX()) {
            entries.add(new Entry(moduleLabel, "profile.diff.hud_anchor_x",
                    left.getAnchorX().getId(), right.getAnchorX().getId(),
                    ValueKind.HORIZONTAL_ANCHOR));
        }
        if (left.getAnchorY() != right.getAnchorY()) {
            entries.add(new Entry(moduleLabel, "profile.diff.hud_anchor_y",
                    left.getAnchorY().getId(), right.getAnchorY().getId(),
                    ValueKind.VERTICAL_ANCHOR));
        }
        if (Float.compare(left.getAnchorXPosition(), right.getAnchorXPosition()) != 0) {
            entries.add(new Entry(moduleLabel, "profile.diff.hud_center_x",
                    formatFloat(left.getAnchorXPosition()),
                    formatFloat(right.getAnchorXPosition()),
                    ValueKind.TEXT));
        }
        if (Float.compare(left.getAnchorYPosition(), right.getAnchorYPosition()) != 0) {
            entries.add(new Entry(moduleLabel, "profile.diff.hud_center_y",
                    formatFloat(left.getAnchorYPosition()),
                    formatFloat(right.getAnchorYPosition()),
                    ValueKind.TEXT));
        }
        if (Float.compare(left.getScale(), right.getScale()) != 0) {
            entries.add(new Entry(moduleLabel, "profile.diff.hud_scale",
                    formatFloat(left.getScale()), formatFloat(right.getScale()),
                    ValueKind.TEXT));
        }
    }

    private static ValueKind valueKind(String before, String after) {
        return ("true".equals(before) || "false".equals(before))
                && ("true".equals(after) || "false".equals(after))
                ? ValueKind.BOOLEAN : ValueKind.TEXT;
    }

    private static String choiceOptionPrefix(PhiProfileSchema schema, String moduleId,
                                             String settingKey) {
        if (schema == null) {
            return null;
        }
        PhiProfileSchema.ModuleDefinition definition = schema.getModule(moduleId);
        if (definition == null) {
            return null;
        }
        PhiSetting<?> setting = definition.getSettings().get(settingKey);
        if (!(setting instanceof PhiChoiceSetting<?>)) {
            return null;
        }
        return "setting." + moduleId + "." + settingKey + ".option.";
    }

    private static boolean isKeybindSetting(PhiProfileSchema schema, String moduleId,
                                            String settingKey) {
        if (schema == null) {
            return false;
        }
        PhiProfileSchema.ModuleDefinition definition = schema.getModule(moduleId);
        if (definition == null) {
            return false;
        }
        return definition.getSettings().get(settingKey) instanceof PhiKeybindSetting;
    }

    private static String formatFloat(float value) {
        return String.format(Locale.ROOT, "%.3f", Float.valueOf(value));
    }

    /** @return immutable ordered entries. */
    public List<Entry> getEntries() {
        return this.entries;
    }

    /** @return true when no semantic value differs. */
    public boolean isEmpty() {
        return this.entries.isEmpty();
    }
}
