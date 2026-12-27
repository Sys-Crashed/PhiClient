package org.dpdns.syscrashed.phiclient.management.cosmetic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

/**
 * Built-in cosmetic catalog (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>Definitions are registered in code and sorted by {@code renderOrder} with the stable identifier
 * as the tie breaker. The catalog order is also the future UI order. Invalid built-in models are
 * omitted with one English warning so a content authoring error cannot prevent client startup.</p>
 */
public final class PhiCosmeticCatalog {

    /** Stable identifier of the first bundled cosmetic. */
    public static final String HEADPHONE_ID = "headphone";

    /** Localization key of the bundled headphone name. */
    public static final String HEADPHONE_NAME_KEY = "cosmetic.headphone.name";

    /** Render priority of the bundled headphone. */
    public static final int HEADPHONE_RENDER_ORDER = 10;

    /** Stable identifier of the bundled Santa hat. */
    public static final String CHRISTMAS_HAT_ID = "christmas_hat";

    /** Localization key of the bundled Santa hat name. */
    public static final String CHRISTMAS_HAT_NAME_KEY = "cosmetic.christmas_hat.name";

    /** Render priority of the bundled Santa hat. */
    public static final int CHRISTMAS_HAT_RENDER_ORDER = 20;

    /** Stable identifier of the bundled face mask. */
    public static final String MASK_ID = "mask";

    /** Localization key of the bundled face mask name. */
    public static final String MASK_NAME_KEY = "cosmetic.mask.name";

    /** Render priority of the bundled face mask. */
    public static final int MASK_RENDER_ORDER = 30;

    /** Stable identifier of the bundled sunglasses. */
    public static final String SUNGLASSES_ID = "sunglasses";

    /** Localization key of the bundled sunglasses name. */
    public static final String SUNGLASSES_NAME_KEY = "cosmetic.sunglasses.name";

    /** Render priority of the bundled sunglasses. */
    public static final int SUNGLASSES_RENDER_ORDER = 40;

    private static final String LOG_PREFIX = "[Cosmetics] ";
    private static final BuiltInCosmetic[] BUILT_INS = {
        new BuiltInCosmetic(HEADPHONE_ID, HEADPHONE_NAME_KEY, HEADPHONE_RENDER_ORDER,
                "/assets/phiclient/images/icon-cosmetics.svg"),
        new BuiltInCosmetic(CHRISTMAS_HAT_ID, CHRISTMAS_HAT_NAME_KEY,
                CHRISTMAS_HAT_RENDER_ORDER, "/assets/phiclient/images/icon-christmas-hat.svg"),
        new BuiltInCosmetic(MASK_ID, MASK_NAME_KEY, MASK_RENDER_ORDER,
                "/assets/phiclient/images/icon-face-mask.svg"),
        new BuiltInCosmetic(SUNGLASSES_ID, SUNGLASSES_NAME_KEY, SUNGLASSES_RENDER_ORDER,
                "/assets/phiclient/images/icon-sunglasses.svg")
    };
    private static final PhiCosmeticCatalog BUILT_IN = buildBuiltIn();

    private final List<PhiCosmeticDefinition> definitions;
    private final Map<String, PhiCosmeticDefinition> definitionsById;
    private final Map<PhiCosmeticSlot, List<PhiCosmeticDefinition>> definitionsBySlot;

    private PhiCosmeticCatalog(List<PhiCosmeticDefinition> source) {
        List<PhiCosmeticDefinition> sorted = new ArrayList<PhiCosmeticDefinition>();
        if (source != null) {
            for (PhiCosmeticDefinition definition : source) {
                if (definition == null) {
                    throw new IllegalArgumentException("Cosmetic definition must not be null.");
                }
                sorted.add(definition);
            }
        }
        Collections.sort(sorted, new Comparator<PhiCosmeticDefinition>() {
            @Override
            public int compare(PhiCosmeticDefinition left, PhiCosmeticDefinition right) {
                int byOrder = Integer.compare(left.getRenderOrder(), right.getRenderOrder());
                return byOrder != 0 ? byOrder : left.getId().compareTo(right.getId());
            }
        });

        this.definitionsById = new LinkedHashMap<String, PhiCosmeticDefinition>();
        EnumMap<PhiCosmeticSlot, List<PhiCosmeticDefinition>> bySlot =
                new EnumMap<PhiCosmeticSlot, List<PhiCosmeticDefinition>>(PhiCosmeticSlot.class);
        for (PhiCosmeticSlot slot : PhiCosmeticSlot.values()) {
            bySlot.put(slot, new ArrayList<PhiCosmeticDefinition>());
        }
        for (PhiCosmeticDefinition definition : sorted) {
            if (this.definitionsById.put(definition.getId(), definition) != null) {
                throw new IllegalArgumentException(
                        "Duplicate cosmetic identifier: " + definition.getId());
            }
            bySlot.get(definition.getSlot()).add(definition);
        }

        this.definitions = Collections.unmodifiableList(sorted);
        Map<PhiCosmeticSlot, List<PhiCosmeticDefinition>> immutableBySlot =
                new EnumMap<PhiCosmeticSlot, List<PhiCosmeticDefinition>>(PhiCosmeticSlot.class);
        for (Map.Entry<PhiCosmeticSlot, List<PhiCosmeticDefinition>> entry : bySlot.entrySet()) {
            immutableBySlot.put(entry.getKey(),
                    Collections.unmodifiableList(new ArrayList<PhiCosmeticDefinition>(
                            entry.getValue())));
        }
        this.definitionsBySlot = Collections.unmodifiableMap(immutableBySlot);
    }

    /**
     * Creates a validated catalog from explicit definitions. Primarily useful for isolated tests and
     * future content packs with a compile-time registry.
     *
     * @param definitions the definitions to sort and index.
     * @return the immutable catalog.
     */
    public static PhiCosmeticCatalog of(List<PhiCosmeticDefinition> definitions) {
        return new PhiCosmeticCatalog(definitions);
    }

    /**
     * @return the bundled client catalog.
     */
    public static PhiCosmeticCatalog builtIn() {
        return BUILT_IN;
    }

    /**
     * @return every definition in stable catalog order.
     */
    public List<PhiCosmeticDefinition> getDefinitions() {
        return this.definitions;
    }

    /**
     * @param slot the cosmetic slot.
     * @return definitions available for that slot in stable catalog order.
     */
    public List<PhiCosmeticDefinition> getDefinitions(PhiCosmeticSlot slot) {
        List<PhiCosmeticDefinition> matches = this.definitionsBySlot.get(slot);
        return matches != null ? matches : Collections.<PhiCosmeticDefinition>emptyList();
    }

    /**
     * Looks up a definition by stable identifier.
     *
     * @param id the cosmetic identifier.
     * @return the definition, or {@code null} when unknown.
     */
    public PhiCosmeticDefinition findById(String id) {
        return id != null ? this.definitionsById.get(id) : null;
    }

    /**
     * @param definition a bundled cosmetic definition.
     * @return true when the definition exposes a settings subpage.
     */
    public static boolean isConfigurable(PhiCosmeticDefinition definition) {
        if (definition == null) {
            return false;
        }
        String id = definition.getId();
        return HEADPHONE_ID.equals(id) || CHRISTMAS_HAT_ID.equals(id)
                || MASK_ID.equals(id) || SUNGLASSES_ID.equals(id);
    }

    private static PhiCosmeticCatalog buildBuiltIn() {
        List<PhiCosmeticDefinition> definitions = new ArrayList<PhiCosmeticDefinition>();
        PhiCosmeticModelLoader.ResourceResolver resources =
                PhiCosmeticModelLoader.classpathResources(PhiCosmeticCatalog.class);
        for (BuiltInCosmetic builtIn : BUILT_INS) {
            registerBuiltIn(definitions, resources, builtIn);
        }
        return new PhiCosmeticCatalog(definitions);
    }

    private static void registerBuiltIn(List<PhiCosmeticDefinition> definitions,
                                        PhiCosmeticModelLoader.ResourceResolver resources,
                                        BuiltInCosmetic builtIn) {
        try {
            PhiCosmeticModel model = PhiCosmeticModelLoader.loadBundled(builtIn.id,
                    resources, PhiCosmeticCatalog.class);
            if (model == null) {
                return;
            }

            String modelResource = "/assets/phiclient/cosmetics/" + builtIn.id + "/model.json";
            if (!resources.exists(builtIn.iconResource)) {
                PhiLogger.warn(LOG_PREFIX + "omitted cosmetic '" + builtIn.id
                        + "': missing icon resource " + builtIn.iconResource);
                return;
            }

            definitions.add(new PhiCosmeticDefinition(builtIn.id, model.getAttachSlot(),
                    builtIn.nameKey, builtIn.renderOrder, true, modelResource,
                    builtIn.iconResource, model));
        } catch (RuntimeException exception) {
            PhiLogger.warn(LOG_PREFIX + "omitted cosmetic '" + builtIn.id + "': "
                    + exception.getMessage());
        }
    }

    private static final class BuiltInCosmetic {

        private final String id;
        private final String nameKey;
        private final String iconResource;
        private final int renderOrder;

        private BuiltInCosmetic(String id, String nameKey, int renderOrder,
                                String iconResource) {
            this.id = id;
            this.nameKey = nameKey;
            this.renderOrder = renderOrder;
            this.iconResource = iconResource;
        }
    }
}
