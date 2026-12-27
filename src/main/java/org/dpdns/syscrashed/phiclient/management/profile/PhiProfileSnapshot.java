package org.dpdns.syscrashed.phiclient.management.profile;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSelection;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorX;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorY;
import org.dpdns.syscrashed.phiclient.management.settings.PhiUserSettings;

/**
 * Immutable semantic Profile payload (package
 * {@code org.dpdns.syscrashed.phiclient.management.profile}).
 *
 * <p>The snapshot stores only allowlisted client preferences: theme, language, HUD corners, known
 * module/HUD states and the complete cosmetic selection. It never stores an account, token,
 * performance switch, music item, background image or raw properties file.</p>
 */
public final class PhiProfileSnapshot {

    /**
     * Immutable normalized HUD placement stored in a Profile.
     */
    public static final class Placement {

        private final PhiHudAnchorX anchorX;
        private final PhiHudAnchorY anchorY;
        private final float anchorXPosition;
        private final float anchorYPosition;
        private final float scale;

        /**
         * Creates a legacy center-anchored placement.
         *
         * @param centerX normalized horizontal center in [0, 1].
         * @param centerY normalized vertical center in [0, 1].
         * @param scale user scale in [0.5, 2.0].
         */
        public Placement(float centerX, float centerY, float scale) {
            this(PhiHudAnchorX.CENTER, PhiHudAnchorY.CENTER, centerX, centerY, scale);
        }

        /**
         * @param anchorX         horizontal gravity.
         * @param anchorY         vertical gravity.
         * @param anchorXPosition normalized horizontal anchor position in [0, 1].
         * @param anchorYPosition normalized vertical anchor position in [0, 1].
         * @param scale           user scale in [0.5, 2.0].
         */
        public Placement(PhiHudAnchorX anchorX, PhiHudAnchorY anchorY,
                float anchorXPosition, float anchorYPosition, float scale) {
            if (anchorX == null || anchorY == null
                    || !isPosition(anchorXPosition) || !isPosition(anchorYPosition)
                    || !isScale(scale)) {
                throw new IllegalArgumentException("Invalid HUD placement.");
            }
            this.anchorX = anchorX;
            this.anchorY = anchorY;
            this.anchorXPosition = anchorXPosition;
            this.anchorYPosition = anchorYPosition;
            this.scale = scale;
        }

        /** @return horizontal gravity. */
        public PhiHudAnchorX getAnchorX() {
            return this.anchorX;
        }

        /** @return vertical gravity. */
        public PhiHudAnchorY getAnchorY() {
            return this.anchorY;
        }

        /** @return normalized horizontal anchor position. */
        public float getAnchorXPosition() {
            return this.anchorXPosition;
        }

        /** @return normalized vertical anchor position. */
        public float getAnchorYPosition() {
            return this.anchorYPosition;
        }

        /** @return user scale. */
        public float getScale() {
            return this.scale;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Placement)) {
                return false;
            }
            Placement placement = (Placement) other;
            return this.anchorX == placement.anchorX
                    && this.anchorY == placement.anchorY
                    && Float.compare(this.anchorXPosition, placement.anchorXPosition) == 0
                    && Float.compare(this.anchorYPosition, placement.anchorYPosition) == 0
                    && Float.compare(this.scale, placement.scale) == 0;
        }

        @Override
        public int hashCode() {
            return Objects.hash(this.anchorX, this.anchorY,
                    Float.valueOf(this.anchorXPosition), Float.valueOf(this.anchorYPosition),
                    Float.valueOf(this.scale));
        }

        private static boolean isPosition(float value) {
            return isFinite(value) && value >= 0.0F && value <= 1.0F;
        }

        private static boolean isScale(float value) {
            return isFinite(value) && value >= 0.5F && value <= 2.0F;
        }

        private static boolean isFinite(float value) {
            return !Float.isNaN(value) && !Float.isInfinite(value);
        }
    }

    /**
     * Immutable semantic state of one known module.
     */
    public static final class ModuleState {

        private final boolean enabled;
        private final Map<String, String> settings;
        private final Placement placement;

        /**
         * @param enabled   whether the module is enabled.
         * @param settings  canonical encoded setting values keyed by stable setting id.
         * @param placement normalized HUD placement, or {@code null} for a module without a HUD.
         */
        public ModuleState(boolean enabled, Map<String, String> settings, Placement placement) {
            if (settings == null) {
                throw new IllegalArgumentException("Module settings must not be null.");
            }
            this.enabled = enabled;
            this.settings = Collections.unmodifiableMap(
                    new LinkedHashMap<String, String>(settings));
            this.placement = placement;
        }

        /** @return whether the module is enabled. */
        public boolean isEnabled() {
            return this.enabled;
        }

        /** @return canonical encoded setting values. */
        public Map<String, String> getSettings() {
            return this.settings;
        }

        /** @return normalized HUD placement, or {@code null}. */
        public Placement getPlacement() {
            return this.placement;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof ModuleState)) {
                return false;
            }
            ModuleState state = (ModuleState) other;
            return this.enabled == state.enabled
                    && this.settings.equals(state.settings)
                    && Objects.equals(this.placement, state.placement);
        }

        @Override
        public int hashCode() {
            return Objects.hash(Boolean.valueOf(this.enabled), this.settings, this.placement);
        }
    }

    private final PhiUserSettings.Snapshot settings;
    private final Map<String, ModuleState> modules;
    private final PhiCosmeticSelection cosmetics;

    /**
     * @param settings complete semantic theme/language/HUD-corner state.
     * @param modules  known module states keyed by stable module id.
     */
    public PhiProfileSnapshot(PhiUserSettings.Snapshot settings,
                              Map<String, ModuleState> modules) {
        this(settings, modules, PhiCosmeticSelection.none());
    }

    /**
     * @param settings  complete semantic theme/language/HUD-corner state.
     * @param modules   known module states keyed by stable module id.
     * @param cosmetics complete cosmetic selection and per-cosmetic settings.
     */
    public PhiProfileSnapshot(PhiUserSettings.Snapshot settings,
                              Map<String, ModuleState> modules,
                              PhiCosmeticSelection cosmetics) {
        if (settings == null || modules == null || cosmetics == null) {
            throw new IllegalArgumentException("Profile snapshot parts must not be null.");
        }
        this.settings = settings;
        this.modules = Collections.unmodifiableMap(
                new LinkedHashMap<String, ModuleState>(modules));
        this.cosmetics = cosmetics;
    }

    /** @return complete settings section. */
    public PhiUserSettings.Snapshot getSettings() {
        return this.settings;
    }

    /** @return module states keyed by stable module id. */
    public Map<String, ModuleState> getModules() {
        return this.modules;
    }

    /** @return complete cosmetic selection and per-cosmetic settings. */
    public PhiCosmeticSelection getCosmetics() {
        return this.cosmetics;
    }

    /**
     * @param moduleId stable module id.
     * @return the module state, or {@code null}.
     */
    public ModuleState getModule(String moduleId) {
        return moduleId != null ? this.modules.get(moduleId) : null;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PhiProfileSnapshot)) {
            return false;
        }
        PhiProfileSnapshot snapshot = (PhiProfileSnapshot) other;
        return this.settings.equals(snapshot.settings)
                && this.modules.equals(snapshot.modules)
                && this.cosmetics.equals(snapshot.cosmetics);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.settings, this.modules, this.cosmetics);
    }
}
