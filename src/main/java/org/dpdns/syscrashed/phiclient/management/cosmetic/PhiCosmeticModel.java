package org.dpdns.syscrashed.phiclient.management.cosmetic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.model.ModelRenderer;
import net.minecraft.util.ResourceLocation;

/**
 * Compiled, immutable cosmetic model tree (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>The loader compiles schema-1 model JSON into vanilla {@link ModelRenderer} nodes once. Public
 * views expose immutable geometry metadata, while the renderer remains private to the compiled
 * tree so callers cannot mutate shared model transforms during a frame.</p>
 */
public final class PhiCosmeticModel {

    private final String cosmeticId;
    private final PhiCosmeticSlot attachSlot;
    private final ResourceLocation texture;
    private final int textureWidth;
    private final int textureHeight;
    private final List<Part> rootParts;
    private final List<ModelRenderer> rootRenderers;
    private final List<ModelRenderer> rootRenderersWithoutMicrophone;
    private final List<ModelRenderer> rootRenderersStraight;
    private final int partCount;
    private final int boxCount;
    private final int boxCountWithoutMicrophone;

    PhiCosmeticModel(String cosmeticId, PhiCosmeticSlot attachSlot, ResourceLocation texture,
                     int textureWidth, int textureHeight, List<Part> rootParts,
                     List<ModelRenderer> rootRenderers,
                     List<ModelRenderer> rootRenderersWithoutMicrophone,
                     List<ModelRenderer> rootRenderersStraight, int partCount,
                     int boxCount, int boxCountWithoutMicrophone) {
        if (cosmeticId == null || attachSlot == null || texture == null || rootParts == null
                || rootRenderers == null || rootRenderersWithoutMicrophone == null
                || rootRenderersStraight == null) {
            throw new IllegalArgumentException("Compiled cosmetic model fields must not be null.");
        }
        this.cosmeticId = cosmeticId;
        this.attachSlot = attachSlot;
        this.texture = texture;
        this.textureWidth = textureWidth;
        this.textureHeight = textureHeight;
        this.rootParts = Collections.unmodifiableList(new ArrayList<Part>(rootParts));
        this.rootRenderers = Collections.unmodifiableList(
                new ArrayList<ModelRenderer>(rootRenderers));
        this.rootRenderersWithoutMicrophone = Collections.unmodifiableList(
                new ArrayList<ModelRenderer>(rootRenderersWithoutMicrophone));
        this.rootRenderersStraight = Collections.unmodifiableList(
                new ArrayList<ModelRenderer>(rootRenderersStraight));
        this.partCount = partCount;
        this.boxCount = boxCount;
        this.boxCountWithoutMicrophone = boxCountWithoutMicrophone;
    }

    /** @return the stable identifier of the cosmetic that owns this model. */
    public String getCosmeticId() {
        return this.cosmeticId;
    }

    /** @return the slot that owns this model. */
    public PhiCosmeticSlot getAttachSlot() {
        return this.attachSlot;
    }

    /** @return the namespaced texture location used by the player renderer. */
    public ResourceLocation getTexture() {
        return this.texture;
    }

    /** @return the texture atlas width in pixels. */
    public int getTextureWidth() {
        return this.textureWidth;
    }

    /** @return the texture atlas height in pixels. */
    public int getTextureHeight() {
        return this.textureHeight;
    }

    /** @return immutable root-part geometry metadata in stable model order. */
    public List<Part> getRootParts() {
        return this.rootParts;
    }

    /** @return the compiled part count. */
    public int getPartCount() {
        return this.partCount;
    }

    /** @return the compiled box count. */
    public int getBoxCount() {
        return this.boxCount;
    }

    /**
     * @param microphoneEnabled whether the microphone parts are included.
     * @return the number of boxes rendered for that state.
     */
    public int getBoxCount(boolean microphoneEnabled) {
        return microphoneEnabled ? this.boxCount : this.boxCountWithoutMicrophone;
    }

    /**
     * Renders the compiled model at the vanilla model scale. The caller owns matrix and texture
     * state; this method only delegates to the immutable renderer tree.
     *
     * @param scale the model scale, normally {@code 0.0625F}.
     */
    public void render(float scale) {
        render(scale, true);
    }

    /**
     * Renders one precompiled model variant at the vanilla model scale.
     *
     * @param scale the model scale, normally {@code 0.0625F}.
     * @param microphoneEnabled whether the microphone parts are rendered.
     */
    public void render(float scale, boolean microphoneEnabled) {
        List<ModelRenderer> renderers = microphoneEnabled
                ? this.rootRenderers : this.rootRenderersWithoutMicrophone;
        for (int index = 0; index < renderers.size(); index++) {
            renderers.get(index).render(scale);
        }
    }

    /**
     * Renders the precompiled variant selected by the complete per-cosmetic settings.
     *
     * @param scale the model scale, normally {@code 0.0625F}.
     * @param settings the active per-cosmetic settings.
     */
    public void render(float scale, PhiCosmeticSettings settings) {
        PhiCosmeticSettings normalized = settings != null
                ? settings : PhiCosmeticSettings.defaults();
        List<ModelRenderer> renderers;
        if (PhiCosmeticCatalog.HEADPHONE_ID.equals(this.cosmeticId)) {
            renderers = normalized.getHeadphoneSettings().isMicrophoneEnabled()
                    ? this.rootRenderers : this.rootRenderersWithoutMicrophone;
        } else if (PhiCosmeticCatalog.CHRISTMAS_HAT_ID.equals(this.cosmeticId)
                && !normalized.getSantaHatSettings().isTilted()) {
            renderers = this.rootRenderersStraight;
        } else {
            renderers = this.rootRenderers;
        }
        for (int index = 0; index < renderers.size(); index++) {
            renderers.get(index).render(scale);
        }
    }

    /**
     * Immutable metadata for one model part.
     */
    public static final class Part {

        private final String name;
        private final String parentName;
        private final float pivotX;
        private final float pivotY;
        private final float pivotZ;
        private final float rotationX;
        private final float rotationY;
        private final float rotationZ;
        private final List<Box> boxes;
        private final List<Part> children;

        Part(String name, String parentName, float pivotX, float pivotY, float pivotZ,
             float rotationX, float rotationY, float rotationZ, List<Box> boxes,
             List<Part> children) {
            this.name = name;
            this.parentName = parentName;
            this.pivotX = pivotX;
            this.pivotY = pivotY;
            this.pivotZ = pivotZ;
            this.rotationX = rotationX;
            this.rotationY = rotationY;
            this.rotationZ = rotationZ;
            this.boxes = Collections.unmodifiableList(new ArrayList<Box>(boxes));
            this.children = Collections.unmodifiableList(new ArrayList<Part>(children));
        }

        /** @return the stable local part name. */
        public String getName() {
            return this.name;
        }

        /** @return the parent name, or {@code null} for a root part. */
        public String getParentName() {
            return this.parentName;
        }

        /** @return the pivot X coordinate relative to the parent part or head pivot. */
        public float getPivotX() {
            return this.pivotX;
        }

        /** @return the pivot Y coordinate relative to the parent part or head pivot. */
        public float getPivotY() {
            return this.pivotY;
        }

        /** @return the pivot Z coordinate relative to the parent part or head pivot. */
        public float getPivotZ() {
            return this.pivotZ;
        }

        /** @return the rotation around X in degrees. */
        public float getRotationX() {
            return this.rotationX;
        }

        /** @return the rotation around Y in degrees. */
        public float getRotationY() {
            return this.rotationY;
        }

        /** @return the rotation around Z in degrees. */
        public float getRotationZ() {
            return this.rotationZ;
        }

        /** @return immutable boxes owned by this part. */
        public List<Box> getBoxes() {
            return this.boxes;
        }

        /** @return immutable child parts in stable model order. */
        public List<Part> getChildren() {
            return this.children;
        }
    }

    /**
     * Immutable metadata for one vanilla model box.
     */
    public static final class Box {

        private final int uvX;
        private final int uvY;
        private final float originX;
        private final float originY;
        private final float originZ;
        private final int width;
        private final int height;
        private final int depth;
        private final float inflate;
        private final boolean mirror;

        Box(int uvX, int uvY, float originX, float originY, float originZ, int width, int height,
             int depth, float inflate, boolean mirror) {
            this.uvX = uvX;
            this.uvY = uvY;
            this.originX = originX;
            this.originY = originY;
            this.originZ = originZ;
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.inflate = inflate;
            this.mirror = mirror;
        }

        /** @return the texture atlas U offset. */
        public int getUvX() {
            return this.uvX;
        }

        /** @return the texture atlas V offset. */
        public int getUvY() {
            return this.uvY;
        }

        /** @return the local box origin X. */
        public float getOriginX() {
            return this.originX;
        }

        /** @return the local box origin Y. */
        public float getOriginY() {
            return this.originY;
        }

        /** @return the local box origin Z. */
        public float getOriginZ() {
            return this.originZ;
        }

        /** @return the box width. */
        public int getWidth() {
            return this.width;
        }

        /** @return the box height. */
        public int getHeight() {
            return this.height;
        }

        /** @return the box depth. */
        public int getDepth() {
            return this.depth;
        }

        /** @return the box inflation in model pixels. */
        public float getInflate() {
            return this.inflate;
        }

        /** @return whether the box is mirrored. */
        public boolean isMirror() {
            return this.mirror;
        }
    }
}
