package org.dpdns.syscrashed.phiclient.management.cosmetic;

import net.minecraft.util.ResourceLocation;

/**
 * Immutable definition of one built-in cosmetic (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>A definition binds a stable identifier to its slot, compiled model, presentation resources,
 * localization key, render order and helmet policy. Adding another built-in cosmetic requires a
 * definition row and its resources rather than another renderer or Mixin.</p>
 */
public final class PhiCosmeticDefinition {

    private static final String COSMETIC_RESOURCE_ROOT = "/assets/phiclient/cosmetics/";
    private static final String TEXTURE_RESOURCE_ROOT = "/assets/phiclient/";
    private static final String ICON_RESOURCE_ROOT = "/assets/phiclient/images/";

    private final String id;
    private final PhiCosmeticSlot slot;
    private final String nameKey;
    private final int renderOrder;
    private final boolean hideWithHelmet;
    private final String modelResource;
    private final String iconResource;
    private final PhiCosmeticModel model;

    /**
     * Creates an immutable cosmetic definition.
     *
     * @param id stable lowercase identifier.
     * @param slot owning slot.
     * @param nameKey localization key for the display name.
     * @param renderOrder deterministic catalog and draw priority.
     * @param hideWithHelmet whether a helmet suppresses the cosmetic.
     * @param modelResource class-path model JSON resource.
     * @param iconResource class-path normalized line icon used by the catalog page.
     * @param model compiled model belonging to the slot.
     */
    public PhiCosmeticDefinition(String id, PhiCosmeticSlot slot, String nameKey, int renderOrder,
                                 boolean hideWithHelmet, String modelResource,
                                 String iconResource, PhiCosmeticModel model) {
        if (!isValidId(id)) {
            throw new IllegalArgumentException("Invalid cosmetic id: " + id);
        }
        if (slot == null || model == null || model.getAttachSlot() != slot) {
            throw new IllegalArgumentException("Cosmetic model must match its slot.");
        }
        if (nameKey == null || nameKey.trim().isEmpty()
                || !nameKey.equals(nameKey.trim())) {
            throw new IllegalArgumentException("Cosmetic name key must not be blank.");
        }
        validateResource(modelResource, "/model.json");
        validateIconResource(iconResource);

        this.id = id;
        this.slot = slot;
        this.nameKey = nameKey;
        this.renderOrder = renderOrder;
        this.hideWithHelmet = hideWithHelmet;
        this.modelResource = modelResource;
        this.iconResource = iconResource;
        this.model = model;
    }

    /** @return the stable cosmetic identifier. */
    public String getId() {
        return this.id;
    }

    /** @return the owning slot. */
    public PhiCosmeticSlot getSlot() {
        return this.slot;
    }

    /** @return the localization key for the display name. */
    public String getNameKey() {
        return this.nameKey;
    }

    /** @return the deterministic catalog and draw order. */
    public int getRenderOrder() {
        return this.renderOrder;
    }

    /** @return whether helmets suppress this cosmetic. */
    public boolean isHideWithHelmet() {
        return this.hideWithHelmet;
    }

    /** @return the class-path model JSON resource. */
    public String getModelResource() {
        return this.modelResource;
    }

    /** @return the class-path normalized SVG icon resource. */
    public String getIconResource() {
        return this.iconResource;
    }

    /** @return the compiled model. */
    public PhiCosmeticModel getModel() {
        return this.model;
    }

    /** @return the namespaced player texture location. */
    public ResourceLocation getTexture() {
        return this.model.getTexture();
    }

    /** @return the class-path texture resource used by resource integrity checks. */
    public String getTextureResource() {
        return TEXTURE_RESOURCE_ROOT + this.model.getTexture().getResourcePath();
    }

    /**
     * Checks the stable identifier syntax shared by selections, configuration and resource paths.
     *
     * @param id the candidate identifier.
     * @return true when the identifier is safe and canonical.
     */
    public static boolean isValidId(String id) {
        if (id == null || id.length() == 0 || id.length() > 48) {
            return false;
        }
        char first = id.charAt(0);
        if (!(first >= 'a' && first <= 'z') && !(first >= '0' && first <= '9')) {
            return false;
        }
        for (int index = 1; index < id.length(); index++) {
            char character = id.charAt(index);
            if (!((character >= 'a' && character <= 'z')
                    || (character >= '0' && character <= '9')
                    || character == '_' || character == '-')) {
                return false;
            }
        }
        return true;
    }

    private static void validateResource(String resource, String suffix) {
        if (resource == null || !resource.startsWith(COSMETIC_RESOURCE_ROOT)
                || !resource.endsWith(suffix) || resource.contains("..")
                || resource.contains("\\")) {
            throw new IllegalArgumentException("Invalid cosmetic resource path: " + resource);
        }
        String inner = resource.substring(COSMETIC_RESOURCE_ROOT.length(),
                resource.length() - suffix.length());
        if (!isValidId(inner)) {
            throw new IllegalArgumentException("Invalid cosmetic resource path: " + resource);
        }
    }

    private static void validateIconResource(String resource) {
        if (resource == null || !resource.startsWith(ICON_RESOURCE_ROOT)
                || !resource.endsWith(".svg") || resource.contains("..")
                || resource.contains("\\")) {
            throw new IllegalArgumentException("Invalid cosmetic icon path: " + resource);
        }
        String name = resource.substring(ICON_RESOURCE_ROOT.length(),
                resource.length() - ".svg".length());
        if (!name.startsWith("icon-") || !isValidId(name.substring("icon-".length()))) {
            throw new IllegalArgumentException("Invalid cosmetic icon path: " + resource);
        }
    }
}
