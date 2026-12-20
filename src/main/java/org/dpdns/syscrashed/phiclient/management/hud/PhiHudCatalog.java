package org.dpdns.syscrashed.phiclient.management.hud;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.dpdns.syscrashed.phiclient.management.module.impl.CpsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.FpsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.KeyStrokeModule;

/**
 * Fixed catalog of editable HUD elements and their owning modules (package
 * {@code org.dpdns.syscrashed.phiclient.management.hud}).
 *
 * <p>The catalog is the single explicit association between stable HUD identifiers and built-in
 * modules, shapes and baseline visual scales. Its order is also the stable draw order shared by
 * the real overlay and the HUD editor. The baseline scale is baked into the element's 100 percent
 * presentation so user scale {@code 1.0} always means the element's agreed default size.</p>
 */
public final class PhiHudCatalog {

    /** Baseline visual multiplier of the FPS HUD at user scale {@code 1.0}. */
    public static final float FPS_BASE_SCALE = 1.2F;

    /** Baseline visual multiplier of the CPS HUD at user scale {@code 1.0}. */
    public static final float CPS_BASE_SCALE = 1.2F;

    /** Baseline visual multiplier of the KeyStroke HUD at user scale {@code 1.0}. */
    public static final float KEYSTROKE_BASE_SCALE = 1.5F;

    private static final List<Entry> ENTRIES = Collections.unmodifiableList(Arrays.asList(
            new Entry(FpsModule.ID, FpsModule.ID, PhiHudShape.SKEWED,
                    FPS_BASE_SCALE, 0.08F, 0.08F),
            new Entry(CpsModule.ID, CpsModule.ID, PhiHudShape.SKEWED,
                    CPS_BASE_SCALE, 0.92F, 0.08F),
            new Entry(KeyStrokeModule.ID, KeyStrokeModule.ID, PhiHudShape.RECTANGLE,
                    KEYSTROKE_BASE_SCALE,
                    0.10F, 0.86F)
    ));

    private PhiHudCatalog() {
    }

    /**
     * @return every editable HUD entry in stable draw order.
     */
    public static List<Entry> getEntries() {
        return ENTRIES;
    }

    /**
     * Looks up an entry by its stable HUD identifier.
     *
     * @param id the HUD identifier.
     * @return the entry, or {@code null} when unknown.
     */
    public static Entry findById(String id) {
        if (id == null) {
            return null;
        }
        for (Entry entry : ENTRIES) {
            if (entry.getId().equals(id)) {
                return entry;
            }
        }
        return null;
    }

    /**
     * Looks up the HUD entry owned by a module.
     *
     * @param moduleId the stable module identifier.
     * @return the entry, or {@code null} when the module has no editable HUD element.
     */
    public static Entry findByModuleId(String moduleId) {
        if (moduleId == null) {
            return null;
        }
        for (Entry entry : ENTRIES) {
            if (entry.getModuleId().equals(moduleId)) {
                return entry;
            }
        }
        return null;
    }

    /**
     * One editable HUD element and its default presentation.
     */
    public static final class Entry {

        private final String id;
        private final String moduleId;
        private final PhiHudShape shape;
        private final float baseScale;
        private final float defaultCenterX;
        private final float defaultCenterY;

        private Entry(String id, String moduleId, PhiHudShape shape, float baseScale,
                float defaultCenterX, float defaultCenterY) {
            this.id = id;
            this.moduleId = moduleId;
            this.shape = shape;
            this.baseScale = baseScale;
            this.defaultCenterX = defaultCenterX;
            this.defaultCenterY = defaultCenterY;
        }

        /**
         * @return the stable HUD identifier used by configuration and rendering.
         */
        public String getId() {
            return this.id;
        }

        /**
         * @return the stable identifier of the module that enables this HUD element.
         */
        public String getModuleId() {
            return this.moduleId;
        }

        /**
         * @return the HUD shape family shared by drawing and hit testing.
         */
        public PhiHudShape getShape() {
            return this.shape;
        }

        /**
         * @return the baseline visual multiplier baked into this element's {@code 100 percent}
         *         size.
         */
        public float getBaseScale() {
            return this.baseScale;
        }

        /**
         * @return the default normalized horizontal center.
         */
        public float getDefaultCenterX() {
            return this.defaultCenterX;
        }

        /**
         * @return the default normalized vertical center.
         */
        public float getDefaultCenterY() {
            return this.defaultCenterY;
        }
    }
}
