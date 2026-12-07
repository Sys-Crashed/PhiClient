package org.dpdns.syscrashed.phiclient.gui.render;

import java.lang.reflect.Field;
import java.util.List;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

import net.minecraft.client.shader.Shader;
import net.minecraft.client.shader.ShaderGroup;

/**
 * Reads the internal shader list of a {@link ShaderGroup}
 * (package {@code org.dpdns.syscrashed.phiclient.gui.render}).
 *
 * <p>MC 1.8.9's {@link ShaderGroup} has no public getter. Exposing the private {@code listShaders}
 * field through a Mixin would depend on a <b>field</b> mapping in the Mixin refmap (this project only
 * generates method / field mappings for MixinMinecraft, so a MixinShaderGroup mapping for
 * {@code listShaders} would be missing) and would fail to resolve in the obfuscated environment.</p>
 *
 * <p>Instead we reflect by <b>type</b>: iterate the {@code List}-typed fields of {@link ShaderGroup} and
 * return the first one whose elements are {@link Shader}. This depends on neither the field name nor
 * obfuscation / remapping, so it works in both dev (SRG) and release (notch) builds.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #getShaders(ShaderGroup)} - returns the shader list, or {@code null} if it cannot be located.</li>
 * </ul>
 */
final class ShaderGroupAccess {

    /** Logs the reflection failure only once (the lookup runs every frame while a blur is shown). */
    private static boolean warned;

    private static Field[] listFields;
    private static boolean fieldsResolved;
    private static ShaderGroup cachedGroup;
    private static List<Shader> cachedShaders;

    private ShaderGroupAccess() {
    }

    /**
     * Locates and returns the shader list inside a {@link ShaderGroup}.
     *
     * @param group the shader group to inspect; may be {@code null} (returns {@code null}).
     * @return the shader list, or {@code null} if none could be found (a warning is logged then).
     */
    @SuppressWarnings("unchecked")
    static List<Shader> getShaders(ShaderGroup group) {
        if (group == null) {
            return null;
        }

        if (group == cachedGroup) {
            return cachedShaders;
        }

        for (Field field : listFields()) {
            Object value;
            try {
                value = field.get(group);
            } catch (Throwable t) {
                continue;
            }

            if (!(value instanceof List)) {
                continue;
            }

            List<?> list = (List<?>) value;
            for (Object item : list) {
                if (item instanceof Shader) {
                    cachedGroup = group;
                    cachedShaders = (List<Shader>) list;
                    return cachedShaders;
                }
            }
        }

        cachedGroup = group;
        cachedShaders = null;

        if (!warned) {
            warned = true;
            PhiLogger.warn("Could not locate the shader list inside ShaderGroup; blur region uniforms are skipped, so the blur falls back to the full frame.");
        }
        return null;
    }

    private static Field[] listFields() {
        if (fieldsResolved) {
            return listFields;
        }

        Field[] declared = ShaderGroup.class.getDeclaredFields();
        int count = 0;
        for (Field field : declared) {
            if (List.class.isAssignableFrom(field.getType())) {
                count++;
            }
        }

        Field[] candidates = new Field[count];
        int index = 0;
        for (Field field : declared) {
            if (!List.class.isAssignableFrom(field.getType())) {
                continue;
            }
            try {
                field.setAccessible(true);
                candidates[index++] = field;
            } catch (Throwable ignored) {
                // Leave the slot null; the caller skips it.
            }
        }

        listFields = candidates;
        fieldsResolved = true;
        return listFields;
    }
}
