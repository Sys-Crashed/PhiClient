package org.dpdns.syscrashed.phiclient.management.hud;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.dpdns.syscrashed.phiclient.management.module.impl.ArmorStatusModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.CpsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.FpsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.KeyStrokeModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.PingModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.ServerIpModule;

/**
 * Fixed catalog of editable HUD elements and their owning modules (package
 * {@code org.dpdns.syscrashed.phiclient.management.hud}).
 *
 * <p>The catalog is the single explicit association between stable HUD identifiers and built-in
 * modules and shapes. Its order is also the stable draw order shared by the real overlay and the
 * HUD editor.</p>
 */
public final class PhiHudCatalog {

    private static final List<Entry> ENTRIES = Collections.unmodifiableList(Arrays.asList(
            new Entry(ArmorStatusModule.ID, ArmorStatusModule.ID, PhiHudShape.RECTANGLE,
                    0.91F, 0.88F),
            new Entry(FpsModule.ID, FpsModule.ID, PhiHudShape.SKEWED, 0.08F, 0.08F),
            new Entry(CpsModule.ID, CpsModule.ID, PhiHudShape.SKEWED, 0.92F, 0.08F),
            new Entry(ServerIpModule.ID, ServerIpModule.ID, PhiHudShape.SKEWED,
                    0.50F, 0.18F),
            new Entry(PingModule.ID, PingModule.ID, PhiHudShape.SKEWED,
                    0.50F, 0.08F),
            new Entry(KeyStrokeModule.ID, KeyStrokeModule.ID, PhiHudShape.RECTANGLE,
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
        private final PhiHudAnchorX defaultAnchorX;
        private final PhiHudAnchorY defaultAnchorY;
        private final float defaultCenterX;
        private final float defaultCenterY;

        private Entry(String id, String moduleId, PhiHudShape shape, float defaultCenterX,
                float defaultCenterY) {
            this(id, moduleId, shape, PhiHudAnchorX.CENTER, PhiHudAnchorY.CENTER,
                    defaultCenterX, defaultCenterY);
        }

        private Entry(String id, String moduleId, PhiHudShape shape,
                PhiHudAnchorX defaultAnchorX, PhiHudAnchorY defaultAnchorY,
                float defaultCenterX, float defaultCenterY) {
            this.id = id;
            this.moduleId = moduleId;
            this.shape = shape;
            this.defaultAnchorX = defaultAnchorX;
            this.defaultAnchorY = defaultAnchorY;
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

        /** @return the default horizontal gravity. */
        public PhiHudAnchorX getDefaultAnchorX() {
            return this.defaultAnchorX;
        }

        /** @return the default vertical gravity. */
        public PhiHudAnchorY getDefaultAnchorY() {
            return this.defaultAnchorY;
        }

        /**
         * @return the default normalized horizontal anchor position.
         */
        public float getDefaultCenterX() {
            return this.defaultCenterX;
        }

        /**
         * @return the default normalized vertical anchor position.
         */
        public float getDefaultCenterY() {
            return this.defaultCenterY;
        }
    }
}
