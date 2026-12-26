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

    private static final String LOG_PREFIX = "[Cosmetics] ";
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

    private static PhiCosmeticCatalog buildBuiltIn() {
        List<PhiCosmeticDefinition> definitions = new ArrayList<PhiCosmeticDefinition>();
        try {
            PhiCosmeticModelLoader.ResourceResolver resources =
                    PhiCosmeticModelLoader.classpathResources(PhiCosmeticCatalog.class);
            PhiCosmeticModel model = PhiCosmeticModelLoader.loadBundled(HEADPHONE_ID,
                    resources, PhiCosmeticCatalog.class);
            if (model == null) {
                return new PhiCosmeticCatalog(definitions);
            }

            String modelResource = "/assets/phiclient/cosmetics/" + HEADPHONE_ID + "/model.json";
            String previewResource = "/assets/phiclient/cosmetics/" + HEADPHONE_ID
                    + "/preview.png";
            if (!resources.exists(previewResource)) {
                PhiLogger.warn(LOG_PREFIX + "omitted cosmetic '" + HEADPHONE_ID
                        + "': missing preview resource " + previewResource);
                return new PhiCosmeticCatalog(definitions);
            }

            definitions.add(new PhiCosmeticDefinition(HEADPHONE_ID, model.getAttachSlot(),
                    HEADPHONE_NAME_KEY, HEADPHONE_RENDER_ORDER, true, modelResource,
                    previewResource, model));
        } catch (RuntimeException exception) {
            PhiLogger.warn(LOG_PREFIX + "could not register built-in cosmetics: "
                    + exception.getMessage());
        }
        return new PhiCosmeticCatalog(definitions);
    }
}
