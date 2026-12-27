package org.dpdns.syscrashed.phiclient.management.cosmetic;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.util.ResourceLocation;

/**
 * Strict loader and compiler for schema-1 cosmetic model JSON (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>The loader bounds file size, UTF-8 validity, JSON depth, node count, collection size, string
 * length, part count, box count and every numeric coordinate. Duplicate keys, unknown fields and
 * texture paths outside {@code phiclient:textures/cosmetics/} are rejected. Accepted models compile
 * once into an immutable tree backed by vanilla {@link ModelRenderer} instances.</p>
 *
 * <p>Root-part pivots are expressed relative to the head pivot. A child pivot is expressed relative
 * to its parent pivot, and box origins are expressed relative to their owning part pivot. All
 * coordinates use player-model pixels, where sixteen pixels equal one block.</p>
 */
public final class PhiCosmeticModelLoader {

    /** Maximum accepted model JSON size. */
    public static final int MAX_FILE_BYTES = 64 * 1024;

    /** Maximum accepted JSON nesting depth. */
    public static final int MAX_JSON_DEPTH = 12;

    /** Maximum members in one JSON array or object. */
    public static final int MAX_COLLECTION_MEMBERS = 128;

    /** Maximum nodes in one JSON document. */
    public static final int MAX_JSON_NODES = 4096;

    /** Maximum accepted length of one JSON string. */
    public static final int MAX_STRING_LENGTH = 256;

    /** Maximum parts in one cosmetic model. */
    public static final int MAX_PARTS = 32;

    /** Maximum boxes in one cosmetic model. */
    public static final int MAX_BOXES = 128;

    /** Minimum accepted texture dimension. */
    public static final int MIN_TEXTURE_SIZE = 16;

    /** Maximum accepted texture dimension. */
    public static final int MAX_TEXTURE_SIZE = 512;

    /** Maximum absolute pivot or box-origin coordinate in model pixels. */
    public static final float MAX_COORDINATE = 64.0F;

    /** Maximum absolute part rotation in degrees. */
    public static final float MAX_ROTATION = 360.0F;

    /** Minimum box edge length in model pixels. */
    public static final int MIN_BOX_SIZE = 1;

    /** Maximum box edge length in model pixels. */
    public static final int MAX_BOX_SIZE = 64;

    /** Maximum additive box inflation in model pixels. */
    public static final float MAX_INFLATE = 4.0F;

    private static final String LOG_PREFIX = "[Cosmetics] ";
    private static final String MODEL_ROOT = "/assets/phiclient/cosmetics/";
    private static final String TEXTURE_PREFIX = "textures/cosmetics/";
    private static final Set<String> ROOT_KEYS = keySet(
            "schemaVersion", "attach", "texture", "textureWidth", "textureHeight", "parts");
    private static final Set<String> PART_KEYS = keySet(
            "name", "parent", "pivot", "rotation", "boxes");
    private static final Set<String> REQUIRED_PART_KEYS = keySet(
            "name", "pivot", "rotation", "boxes");
    private static final Set<String> BOX_KEYS = keySet(
            "uv", "origin", "size", "inflate", "mirror");

    private PhiCosmeticModelLoader() {
    }

    /**
     * Resolves whether a class-path resource exists. Isolated checks can provide an in-memory
     * resolver without touching the game resource system.
     */
    public interface ResourceResolver {

        /**
         * @param classpathPath the absolute class-path resource path, starting with {@code /}.
         * @return true when the resource exists.
         */
        boolean exists(String classpathPath);
    }

    /**
     * Creates a resolver that follows the client's owning-class-first class-path convention.
     *
     * @param owner the class used to resolve resources, or {@code null} for this loader.
     * @return the resolver.
     */
    public static ResourceResolver classpathResources(final Class<?> owner) {
        return new ResourceResolver() {
            @Override
            public boolean exists(String classpathPath) {
                if (classpathPath == null) {
                    return false;
                }
                Class<?> source = owner != null ? owner : PhiCosmeticModelLoader.class;
                if (source.getResource(classpathPath) != null) {
                    return true;
                }
                String systemPath = classpathPath.startsWith("/")
                        ? classpathPath.substring(1) : classpathPath;
                return ClassLoader.getSystemResource(systemPath) != null;
            }
        };
    }

    /**
     * Loads a bundled model from {@code /assets/phiclient/cosmetics/<id>/model.json}.
     *
     * @param cosmeticId the stable cosmetic identifier.
     * @param resolver the texture resource resolver.
     * @param owner the class used to open resources, or {@code null} for this loader.
     * @return the compiled model, or {@code null} after one English warning when rejected.
     */
    public static PhiCosmeticModel loadBundled(String cosmeticId, ResourceResolver resolver,
                                               Class<?> owner) {
        if (!PhiCosmeticDefinition.isValidId(cosmeticId)) {
            logRejected(cosmeticId, "invalid cosmetic identifier");
            return null;
        }

        String path = MODEL_ROOT + cosmeticId + "/model.json";
        Class<?> source = owner != null ? owner : PhiCosmeticModelLoader.class;
        InputStream input = openResource(path, source);
        if (input == null) {
            logRejected(cosmeticId, "missing model resource " + path);
            return null;
        }

        try {
            ResourceResolver effectiveResolver = resolver != null
                    ? resolver : classpathResources(source);
            return load(input, cosmeticId, effectiveResolver);
        } finally {
            try {
                input.close();
            } catch (IOException ignored) {
                // Class-path streams do not retain external state; the read already completed.
            }
        }
    }

    /**
     * Parses and compiles one model JSON stream.
     *
     * @param input the JSON stream. The caller retains ownership and closes it.
     * @param cosmeticId the stable identifier used in diagnostics.
     * @param textureResolver checks that the declared texture exists in the allowed domain.
     * @return the compiled model, or {@code null} after one English warning when rejected.
     */
    public static PhiCosmeticModel load(InputStream input, String cosmeticId,
                                        ResourceResolver textureResolver) {
        if (input == null) {
            logRejected(cosmeticId, "model stream must not be null");
            return null;
        }
        if (textureResolver == null) {
            logRejected(cosmeticId, "texture resolver must not be null");
            return null;
        }

        try {
            return parseAndCompile(input, cosmeticId, textureResolver);
        } catch (ModelParseException exception) {
            logRejected(cosmeticId, exception.getMessage());
            return null;
        } catch (RuntimeException exception) {
            logRejected(cosmeticId, "model compilation failed: " + exception.getClass().getSimpleName());
            return null;
        }
    }

    private static PhiCosmeticModel parseAndCompile(InputStream input, String cosmeticId,
                                                    ResourceResolver textureResolver)
            throws ModelParseException {
        byte[] bytes = readBounded(input, MAX_FILE_BYTES);
        String text = decodeUtf8(bytes);
        JsonReader reader = new JsonReader(new StringReader(text));
        reader.setLenient(false);
        try {
            JsonValue root = readValue(reader, 0, new ParseCounter());
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new ModelParseException("trailing JSON content");
            }
            return compile(parseModel(root, textureResolver), cosmeticId);
        } catch (IOException exception) {
            throw new ModelParseException("invalid JSON");
        } catch (RuntimeException exception) {
            throw new ModelParseException("invalid JSON value");
        } finally {
            try {
                reader.close();
            } catch (IOException ignored) {
                // String-backed readers do not retain external state.
            }
        }
    }

    private static byte[] readBounded(InputStream input, int limit) throws ModelParseException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int total = 0;
        try {
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > limit) {
                    throw new ModelParseException("model exceeds " + limit + " bytes");
                }
                output.write(buffer, 0, read);
            }
        } catch (IOException exception) {
            throw new ModelParseException("model stream could not be read");
        }
        return output.toByteArray();
    }

    private static String decodeUtf8(byte[] bytes) throws ModelParseException {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException exception) {
            throw new ModelParseException("model is not valid UTF-8");
        }
    }

    private static JsonValue readValue(JsonReader reader, int depth, ParseCounter counter)
            throws IOException, ModelParseException {
        if (depth > MAX_JSON_DEPTH) {
            throw new ModelParseException("JSON nesting exceeds " + MAX_JSON_DEPTH);
        }
        if (++counter.nodes > MAX_JSON_NODES) {
            throw new ModelParseException("JSON node count exceeds " + MAX_JSON_NODES);
        }

        JsonToken token = reader.peek();
        if (token == JsonToken.BEGIN_OBJECT) {
            reader.beginObject();
            Set<String> names = new HashSet<String>();
            Map<String, JsonValue> object = new LinkedHashMap<String, JsonValue>();
            int members = 0;
            while (reader.hasNext()) {
                if (++members > MAX_COLLECTION_MEMBERS) {
                    throw new ModelParseException("JSON object has too many members");
                }
                String name = reader.nextName();
                if (name.length() > MAX_STRING_LENGTH) {
                    throw new ModelParseException("JSON string exceeds " + MAX_STRING_LENGTH);
                }
                if (!names.add(name)) {
                    throw new ModelParseException("duplicate JSON key '" + name + "'");
                }
                object.put(name, readValue(reader, depth + 1, counter));
            }
            reader.endObject();
            return JsonValue.object(object);
        }
        if (token == JsonToken.BEGIN_ARRAY) {
            reader.beginArray();
            List<JsonValue> array = new ArrayList<JsonValue>();
            int members = 0;
            while (reader.hasNext()) {
                if (++members > MAX_COLLECTION_MEMBERS) {
                    throw new ModelParseException("JSON array has too many members");
                }
                array.add(readValue(reader, depth + 1, counter));
            }
            reader.endArray();
            return JsonValue.array(array);
        }
        if (token == JsonToken.STRING) {
            String text = reader.nextString();
            if (text.length() > MAX_STRING_LENGTH) {
                throw new ModelParseException("JSON string exceeds " + MAX_STRING_LENGTH);
            }
            return JsonValue.string(text);
        }
        if (token == JsonToken.NUMBER) {
            double number = reader.nextDouble();
            if (Double.isNaN(number) || Double.isInfinite(number)) {
                throw new ModelParseException("non-finite JSON number");
            }
            return JsonValue.number(number);
        }
        if (token == JsonToken.BOOLEAN) {
            return JsonValue.bool(reader.nextBoolean());
        }
        if (token == JsonToken.NULL) {
            reader.nextNull();
            return JsonValue.nullValue();
        }
        throw new ModelParseException("unexpected JSON token " + token);
    }

    private static RawModel parseModel(JsonValue rootValue, ResourceResolver textureResolver)
            throws ModelParseException {
        Map<String, JsonValue> root = requireObject(rootValue, "root");
        requireAllowedKeys(root, ROOT_KEYS, "root");
        requireKeys(root, ROOT_KEYS, "root");

        int schemaVersion = requireInteger(root.get("schemaVersion"), "schemaVersion",
                Integer.MIN_VALUE, Integer.MAX_VALUE);
        if (schemaVersion != 1) {
            throw new ModelParseException("unsupported schemaVersion " + schemaVersion);
        }

        String attach = requireString(root.get("attach"), "attach");
        PhiCosmeticSlot slot = PhiCosmeticSlot.fromId(attach);
        if (slot != PhiCosmeticSlot.HEAD || !"head".equals(attach)) {
            throw new ModelParseException("unsupported attach point '" + attach + "'");
        }

        int textureWidth = requireInteger(root.get("textureWidth"), "textureWidth",
                MIN_TEXTURE_SIZE, MAX_TEXTURE_SIZE);
        int textureHeight = requireInteger(root.get("textureHeight"), "textureHeight",
                MIN_TEXTURE_SIZE, MAX_TEXTURE_SIZE);
        if (textureWidth % 16 != 0 || textureHeight % 16 != 0) {
            throw new ModelParseException("texture dimensions must be multiples of 16");
        }

        ResourceLocation texture = parseTexture(requireString(root.get("texture"), "texture"),
                textureResolver);
        List<RawPart> parts = parseParts(root.get("parts"), textureWidth, textureHeight);
        validateParents(parts);

        RawModel model = new RawModel();
        model.slot = slot;
        model.texture = texture;
        model.textureWidth = textureWidth;
        model.textureHeight = textureHeight;
        model.parts = parts;
        return model;
    }

    private static List<RawPart> parseParts(JsonValue value, int textureWidth, int textureHeight)
            throws ModelParseException {
        List<JsonValue> partValues = requireArray(value, "parts", 1, MAX_PARTS);
        List<RawPart> parts = new ArrayList<RawPart>();
        Set<String> names = new HashSet<String>();
        int totalBoxes = 0;

        for (int partIndex = 0; partIndex < partValues.size(); partIndex++) {
            String context = "parts[" + partIndex + "]";
            Map<String, JsonValue> partObject = requireObject(partValues.get(partIndex), context);
            requireAllowedKeys(partObject, PART_KEYS, context);
            requireKeys(partObject, REQUIRED_PART_KEYS, context);

            String name = requireString(partObject.get("name"), context + ".name");
            if (!isLocalName(name)) {
                throw new ModelParseException(context + ".name is not a valid local name");
            }
            if (!names.add(name)) {
                throw new ModelParseException("duplicate part name '" + name + "'");
            }

            String parent = null;
            if (partObject.containsKey("parent")) {
                parent = requireString(partObject.get("parent"), context + ".parent");
                if (!isLocalName(parent)) {
                    throw new ModelParseException(context + ".parent is not a valid local name");
                }
            }

            float[] pivot = requireFloatArray(partObject.get("pivot"), context + ".pivot",
                    3, -MAX_COORDINATE, MAX_COORDINATE);
            float[] rotation = requireFloatArray(partObject.get("rotation"),
                    context + ".rotation", 3, -MAX_ROTATION, MAX_ROTATION);
            List<RawBox> boxes = parseBoxes(partObject.get("boxes"), context + ".boxes",
                    textureWidth, textureHeight);
            totalBoxes += boxes.size();
            if (totalBoxes > MAX_BOXES) {
                throw new ModelParseException("model exceeds " + MAX_BOXES + " boxes");
            }

            RawPart part = new RawPart();
            part.name = name;
            part.parent = parent;
            part.pivot = pivot;
            part.rotation = rotation;
            part.boxes = boxes;
            parts.add(part);
        }

        if (totalBoxes == 0) {
            throw new ModelParseException("model must contain at least one box");
        }
        return parts;
    }

    private static List<RawBox> parseBoxes(JsonValue value, String context, int textureWidth,
                                           int textureHeight) throws ModelParseException {
        List<JsonValue> boxValues = requireArray(value, context, 0, MAX_BOXES);
        List<RawBox> boxes = new ArrayList<RawBox>();
        for (int boxIndex = 0; boxIndex < boxValues.size(); boxIndex++) {
            String boxContext = context + "[" + boxIndex + "]";
            Map<String, JsonValue> boxObject = requireObject(boxValues.get(boxIndex), boxContext);
            requireAllowedKeys(boxObject, BOX_KEYS, boxContext);
            requireKeys(boxObject, keySet("uv", "origin", "size"), boxContext);

            int[] uv = requireIntegerArray(boxObject.get("uv"), boxContext + ".uv", 2,
                    Integer.MIN_VALUE, Integer.MAX_VALUE);
            float[] origin = requireFloatArray(boxObject.get("origin"), boxContext + ".origin",
                    3, -MAX_COORDINATE, MAX_COORDINATE);
            int[] size = requireIntegerArray(boxObject.get("size"), boxContext + ".size", 3,
                    MIN_BOX_SIZE, MAX_BOX_SIZE);

            if (uv[0] < 0 || uv[0] >= textureWidth || uv[1] < 0 || uv[1] >= textureHeight) {
                throw new ModelParseException(boxContext + ".uv is outside the texture");
            }
            long uvRight = (long) uv[0] + 2L * (long) size[2] + 2L * (long) size[0];
            long uvBottom = (long) uv[1] + (long) size[2] + (long) size[1];
            if (uvRight > textureWidth || uvBottom > textureHeight) {
                throw new ModelParseException(boxContext + " UV layout exceeds the texture");
            }

            float inflate = 0.0F;
            if (boxObject.containsKey("inflate")) {
                inflate = requireFloat(boxObject.get("inflate"), boxContext + ".inflate",
                        0.0F, MAX_INFLATE);
            }
            boolean mirror = false;
            if (boxObject.containsKey("mirror")) {
                mirror = requireBoolean(boxObject.get("mirror"), boxContext + ".mirror");
            }

            RawBox box = new RawBox();
            box.uvX = uv[0];
            box.uvY = uv[1];
            box.origin = origin;
            box.size = size;
            box.inflate = inflate;
            box.mirror = mirror;
            boxes.add(box);
        }
        return boxes;
    }

    private static void validateParents(List<RawPart> parts) throws ModelParseException {
        Map<String, RawPart> byName = new HashMap<String, RawPart>();
        for (RawPart part : parts) {
            byName.put(part.name, part);
        }
        for (RawPart part : parts) {
            if (part.parent != null && !byName.containsKey(part.parent)) {
                throw new ModelParseException(
                        "part '" + part.name + "' has unknown parent '" + part.parent + "'");
            }
        }
        for (RawPart part : parts) {
            Set<String> path = new HashSet<String>();
            RawPart cursor = part;
            while (cursor != null) {
                if (!path.add(cursor.name)) {
                    throw new ModelParseException("part hierarchy contains a cycle");
                }
                cursor = cursor.parent != null ? byName.get(cursor.parent) : null;
            }
        }
    }

    private static PhiCosmeticModel compile(RawModel raw, String cosmeticId) {
        ModelBase base = new ModelBase() {
        };
        base.textureWidth = raw.textureWidth;
        base.textureHeight = raw.textureHeight;

        Map<String, RawPart> rawByName = new LinkedHashMap<String, RawPart>();
        Map<String, ModelRenderer> renderersByName = new LinkedHashMap<String, ModelRenderer>();
        Map<String, List<RawPart>> childrenByParent =
                new LinkedHashMap<String, List<RawPart>>();
        List<ModelRenderer> rootRenderers = new ArrayList<ModelRenderer>();

        for (RawPart part : raw.parts) {
            rawByName.put(part.name, part);
            ModelRenderer renderer = new ModelRenderer(base, 0, 0);
            renderer.setTextureSize(raw.textureWidth, raw.textureHeight);
            renderer.setRotationPoint(part.pivot[0], part.pivot[1], part.pivot[2]);
            renderer.rotateAngleX = (float) Math.toRadians(part.rotation[0]);
            renderer.rotateAngleY = (float) Math.toRadians(part.rotation[1]);
            renderer.rotateAngleZ = (float) Math.toRadians(part.rotation[2]);
            renderersByName.put(part.name, renderer);
        }

        int boxCount = 0;
        for (RawPart part : raw.parts) {
            ModelRenderer partRenderer = renderersByName.get(part.name);
            for (RawBox box : part.boxes) {
                ModelRenderer boxRenderer = new ModelRenderer(base, box.uvX, box.uvY);
                boxRenderer.setTextureSize(raw.textureWidth, raw.textureHeight);
                boxRenderer.mirror = box.mirror;
                boxRenderer.addBox(box.origin[0], box.origin[1], box.origin[2],
                        box.size[0], box.size[1], box.size[2], box.inflate);
                partRenderer.addChild(boxRenderer);
                boxCount++;
            }
        }

        for (RawPart part : raw.parts) {
            ModelRenderer renderer = renderersByName.get(part.name);
            if (part.parent == null) {
                rootRenderers.add(renderer);
            } else {
                renderersByName.get(part.parent).addChild(renderer);
                List<RawPart> children = childrenByParent.get(part.parent);
                if (children == null) {
                    children = new ArrayList<RawPart>();
                    childrenByParent.put(part.parent, children);
                }
                children.add(part);
            }
        }

        List<PhiCosmeticModel.Part> rootParts = new ArrayList<PhiCosmeticModel.Part>();
        for (RawPart part : raw.parts) {
            if (part.parent == null) {
                rootParts.add(buildMetadata(part, renderersByName, childrenByParent));
            }
        }

        List<RawPart> withoutMicrophone = new ArrayList<RawPart>();
        int boxCountWithoutMicrophone = 0;
        for (RawPart part : raw.parts) {
            if ("microphone_arm".equals(part.name) || "microphone_tip".equals(part.name)) {
                continue;
            }
            withoutMicrophone.add(part);
            boxCountWithoutMicrophone += part.boxes.size();
        }
        List<ModelRenderer> rootRenderersWithoutMicrophone =
                compileRenderers(raw, withoutMicrophone);
        List<ModelRenderer> rootRenderersStraight =
                compileRenderers(raw, raw.parts, true);

        return new PhiCosmeticModel(cosmeticId, raw.slot, raw.texture, raw.textureWidth,
                raw.textureHeight, rootParts, rootRenderers,
                rootRenderersWithoutMicrophone, rootRenderersStraight, rawByName.size(),
                boxCount, boxCountWithoutMicrophone);
    }

    private static List<ModelRenderer> compileRenderers(RawModel raw, List<RawPart> parts) {
        return compileRenderers(raw, parts, false);
    }

    private static List<ModelRenderer> compileRenderers(RawModel raw, List<RawPart> parts,
                                                        boolean zeroRotations) {
        ModelBase base = new ModelBase() {
        };
        base.textureWidth = raw.textureWidth;
        base.textureHeight = raw.textureHeight;

        Map<String, ModelRenderer> renderersByName = new LinkedHashMap<String, ModelRenderer>();
        List<ModelRenderer> roots = new ArrayList<ModelRenderer>();
        for (RawPart part : parts) {
            ModelRenderer renderer = new ModelRenderer(base, 0, 0);
            renderer.setTextureSize(raw.textureWidth, raw.textureHeight);
            renderer.setRotationPoint(part.pivot[0], part.pivot[1], part.pivot[2]);
            renderer.rotateAngleX = zeroRotations
                    ? 0.0F : (float) Math.toRadians(part.rotation[0]);
            renderer.rotateAngleY = zeroRotations
                    ? 0.0F : (float) Math.toRadians(part.rotation[1]);
            renderer.rotateAngleZ = zeroRotations
                    ? 0.0F : (float) Math.toRadians(part.rotation[2]);
            for (RawBox box : part.boxes) {
                ModelRenderer boxRenderer = new ModelRenderer(base, box.uvX, box.uvY);
                boxRenderer.setTextureSize(raw.textureWidth, raw.textureHeight);
                boxRenderer.mirror = box.mirror;
                boxRenderer.addBox(box.origin[0], box.origin[1], box.origin[2],
                        box.size[0], box.size[1], box.size[2], box.inflate);
                renderer.addChild(boxRenderer);
            }
            renderersByName.put(part.name, renderer);
        }
        for (RawPart part : parts) {
            ModelRenderer renderer = renderersByName.get(part.name);
            if (part.parent == null) {
                roots.add(renderer);
            } else {
                renderersByName.get(part.parent).addChild(renderer);
            }
        }
        return roots;
    }

    private static PhiCosmeticModel.Part buildMetadata(
            RawPart rawPart, Map<String, ModelRenderer> renderersByName,
            Map<String, List<RawPart>> childrenByParent) {
        List<PhiCosmeticModel.Box> boxes = new ArrayList<PhiCosmeticModel.Box>();
        for (RawBox box : rawPart.boxes) {
            boxes.add(new PhiCosmeticModel.Box(box.uvX, box.uvY, box.origin[0], box.origin[1],
                    box.origin[2], box.size[0], box.size[1], box.size[2], box.inflate,
                    box.mirror));
        }
        List<PhiCosmeticModel.Part> children = new ArrayList<PhiCosmeticModel.Part>();
        List<RawPart> rawChildren = childrenByParent.get(rawPart.name);
        if (rawChildren != null) {
            for (RawPart child : rawChildren) {
                children.add(buildMetadata(child, renderersByName, childrenByParent));
            }
        }
        return new PhiCosmeticModel.Part(rawPart.name, rawPart.parent, rawPart.pivot[0],
                rawPart.pivot[1], rawPart.pivot[2], rawPart.rotation[0], rawPart.rotation[1],
                rawPart.rotation[2], boxes, children);
    }

    private static ResourceLocation parseTexture(String rawTexture,
                                                 ResourceResolver textureResolver)
            throws ModelParseException {
        if (rawTexture == null || !rawTexture.startsWith("phiclient:")) {
            throw new ModelParseException("texture must use the phiclient resource domain");
        }
        String path = rawTexture.substring("phiclient:".length());
        if (!path.startsWith(TEXTURE_PREFIX) || !path.endsWith(".png")
                || path.contains("..") || path.contains("\\") || path.contains("//")) {
            throw new ModelParseException("texture is outside textures/cosmetics");
        }
        for (int index = 0; index < path.length(); index++) {
            char character = path.charAt(index);
            if (!((character >= 'a' && character <= 'z')
                    || (character >= '0' && character <= '9')
                    || character == '/' || character == '.' || character == '_'
                    || character == '-')) {
                throw new ModelParseException("texture path contains unsupported characters");
            }
        }

        ResourceLocation location;
        try {
            location = new ResourceLocation("phiclient", path);
        } catch (RuntimeException exception) {
            throw new ModelParseException("texture path is not a valid resource location");
        }
        String classpath = "/assets/phiclient/" + location.getResourcePath();
        if (!textureResolver.exists(classpath)) {
            throw new ModelParseException("missing texture resource " + classpath);
        }
        return location;
    }

    private static Map<String, JsonValue> requireObject(JsonValue value, String context)
            throws ModelParseException {
        if (value == null || value.kind != JsonKind.OBJECT) {
            throw new ModelParseException(context + " must be a JSON object");
        }
        return value.object;
    }

    private static List<JsonValue> requireArray(JsonValue value, String context, int minSize,
                                                int maxSize) throws ModelParseException {
        if (value == null || value.kind != JsonKind.ARRAY) {
            throw new ModelParseException(context + " must be a JSON array");
        }
        if (value.array.size() < minSize || value.array.size() > maxSize) {
            throw new ModelParseException(context + " must contain "
                    + (minSize == maxSize ? String.valueOf(minSize)
                    : minSize + " to " + maxSize) + " entries");
        }
        return value.array;
    }

    private static String requireString(JsonValue value, String context)
            throws ModelParseException {
        if (value == null || value.kind != JsonKind.STRING) {
            throw new ModelParseException(context + " must be a string");
        }
        return value.text;
    }

    private static boolean requireBoolean(JsonValue value, String context)
            throws ModelParseException {
        if (value == null || value.kind != JsonKind.BOOLEAN) {
            throw new ModelParseException(context + " must be a boolean");
        }
        return value.bool;
    }

    private static float requireFloat(JsonValue value, String context, float minimum,
                                      float maximum) throws ModelParseException {
        if (value == null || value.kind != JsonKind.NUMBER) {
            throw new ModelParseException(context + " must be a number");
        }
        double number = value.number;
        if (Double.isNaN(number) || Double.isInfinite(number)
                || number < minimum || number > maximum) {
            throw new ModelParseException(context + " is outside [" + minimum + ", "
                    + maximum + "]");
        }
        float result = (float) number;
        if (Float.isNaN(result) || Float.isInfinite(result)) {
            throw new ModelParseException(context + " is not a finite float");
        }
        return result;
    }

    private static int requireInteger(JsonValue value, String context, int minimum, int maximum)
            throws ModelParseException {
        if (value == null || value.kind != JsonKind.NUMBER) {
            throw new ModelParseException(context + " must be an integer");
        }
        double number = value.number;
        if (Double.isNaN(number) || Double.isInfinite(number) || number != Math.rint(number)
                || number < minimum || number > maximum) {
            throw new ModelParseException(context + " must be an integer in ["
                    + minimum + ", " + maximum + "]");
        }
        return (int) number;
    }

    private static float[] requireFloatArray(JsonValue value, String context, int size,
                                             float minimum, float maximum)
            throws ModelParseException {
        List<JsonValue> array = requireArray(value, context, size, size);
        float[] result = new float[size];
        for (int index = 0; index < size; index++) {
            result[index] = requireFloat(array.get(index), context + "[" + index + "]",
                    minimum, maximum);
        }
        return result;
    }

    private static int[] requireIntegerArray(JsonValue value, String context, int size,
                                             int minimum, int maximum)
            throws ModelParseException {
        List<JsonValue> array = requireArray(value, context, size, size);
        int[] result = new int[size];
        for (int index = 0; index < size; index++) {
            result[index] = requireInteger(array.get(index), context + "[" + index + "]",
                    minimum, maximum);
        }
        return result;
    }

    private static void requireAllowedKeys(Map<String, JsonValue> object, Set<String> allowed,
                                           String context) throws ModelParseException {
        for (String key : object.keySet()) {
            if (!allowed.contains(key)) {
                throw new ModelParseException(context + " contains unknown field '" + key + "'");
            }
        }
    }

    private static void requireKeys(Map<String, JsonValue> object, Set<String> required,
                                    String context) throws ModelParseException {
        for (String key : required) {
            if (!object.containsKey(key)) {
                throw new ModelParseException(context + " is missing field '" + key + "'");
            }
        }
    }

    private static boolean isLocalName(String value) {
        if (value == null || value.length() == 0 || value.length() > 48) {
            return false;
        }
        char first = value.charAt(0);
        if (!(first >= 'a' && first <= 'z') && !(first >= '0' && first <= '9')) {
            return false;
        }
        for (int index = 1; index < value.length(); index++) {
            char character = value.charAt(index);
            if (!((character >= 'a' && character <= 'z')
                    || (character >= '0' && character <= '9')
                    || character == '_' || character == '-')) {
                return false;
            }
        }
        return true;
    }

    private static Set<String> keySet(String... keys) {
        return new HashSet<String>(Arrays.asList(keys));
    }

    private static InputStream openResource(String path, Class<?> owner) {
        InputStream input = owner.getResourceAsStream(path);
        if (input != null) {
            return input;
        }
        String systemPath = path.startsWith("/") ? path.substring(1) : path;
        return ClassLoader.getSystemResourceAsStream(systemPath);
    }

    private static void logRejected(String cosmeticId, String reason) {
        String safeId = sanitizeId(cosmeticId);
        PhiLogger.warn(LOG_PREFIX + "rejected model '" + safeId + "': " + reason);
    }

    private static String sanitizeId(String value) {
        if (value == null || value.isEmpty()) {
            return "<invalid>";
        }
        StringBuilder result = new StringBuilder(Math.min(value.length(), 48));
        for (int index = 0; index < value.length() && result.length() < 48; index++) {
            char character = value.charAt(index);
            result.append(character >= 0x20 && character < 0x7F ? character : '?');
        }
        return result.toString();
    }

    private enum JsonKind {
        OBJECT,
        ARRAY,
        STRING,
        NUMBER,
        BOOLEAN,
        NULL
    }

    private static final class JsonValue {

        private final JsonKind kind;
        private final Map<String, JsonValue> object;
        private final List<JsonValue> array;
        private final String text;
        private final double number;
        private final boolean bool;

        private JsonValue(JsonKind kind, Map<String, JsonValue> object, List<JsonValue> array,
                          String text, double number, boolean bool) {
            this.kind = kind;
            this.object = object;
            this.array = array;
            this.text = text;
            this.number = number;
            this.bool = bool;
        }

        private static JsonValue object(Map<String, JsonValue> value) {
            return new JsonValue(JsonKind.OBJECT, value, null, null, 0.0D, false);
        }

        private static JsonValue array(List<JsonValue> value) {
            return new JsonValue(JsonKind.ARRAY, null, value, null, 0.0D, false);
        }

        private static JsonValue string(String value) {
            return new JsonValue(JsonKind.STRING, null, null, value, 0.0D, false);
        }

        private static JsonValue number(double value) {
            return new JsonValue(JsonKind.NUMBER, null, null, null, value, false);
        }

        private static JsonValue bool(boolean value) {
            return new JsonValue(JsonKind.BOOLEAN, null, null, null, 0.0D, value);
        }

        private static JsonValue nullValue() {
            return new JsonValue(JsonKind.NULL, null, null, null, 0.0D, false);
        }
    }

    private static final class ParseCounter {

        private int nodes;
    }

    private static final class RawModel {

        private PhiCosmeticSlot slot;
        private ResourceLocation texture;
        private int textureWidth;
        private int textureHeight;
        private List<RawPart> parts;
    }

    private static final class RawPart {

        private String name;
        private String parent;
        private float[] pivot;
        private float[] rotation;
        private List<RawBox> boxes;
    }

    private static final class RawBox {

        private int uvX;
        private int uvY;
        private float[] origin;
        private int[] size;
        private float inflate;
        private boolean mirror;
    }

    private static final class ModelParseException extends Exception {

        private ModelParseException(String message) {
            super(message);
        }
    }
}
