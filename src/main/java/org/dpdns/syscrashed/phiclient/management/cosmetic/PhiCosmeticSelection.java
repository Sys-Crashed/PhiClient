package org.dpdns.syscrashed.phiclient.management.cosmetic;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable cosmetic selection snapshot (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>A missing slot entry means "do not wear". The explicit {@link #NONE} token is used only at
 * persistence and Profile boundaries so serialized data remains stable while runtime snapshots
 * avoid storing action words as cosmetic identifiers.</p>
 */
public final class PhiCosmeticSelection {

    /** Stable persisted value meaning that a slot is empty. */
    public static final String NONE = "none";

    private static final PhiCosmeticSelection EMPTY = new PhiCosmeticSelection(
            Collections.<PhiCosmeticSlot, String>emptyMap(), PhiHeadphoneSettings.defaults());

    private final Map<PhiCosmeticSlot, String> selectedIds;
    private final PhiHeadphoneSettings headphoneSettings;

    private PhiCosmeticSelection(Map<PhiCosmeticSlot, String> selectedIds,
                                 PhiHeadphoneSettings headphoneSettings) {
        this.selectedIds = selectedIds;
        this.headphoneSettings = headphoneSettings != null
                ? headphoneSettings : PhiHeadphoneSettings.defaults();
    }

    /**
     * @return the empty selection snapshot.
     */
    public static PhiCosmeticSelection none() {
        return EMPTY;
    }

    /**
     * Creates a selection containing one slot. Passing {@code null} or {@link #NONE} clears it.
     *
     * @param slot the cosmetic slot.
     * @param cosmeticId the stable cosmetic identifier or {@link #NONE}.
     * @return the immutable snapshot.
     */
    public static PhiCosmeticSelection of(PhiCosmeticSlot slot, String cosmeticId) {
        if (slot == null) {
            throw new IllegalArgumentException("Cosmetic slot must not be null.");
        }
        return EMPTY.withSelection(slot, cosmeticId);
    }

    /**
     * Returns a copy with one slot replaced.
     *
     * @param slot the cosmetic slot.
     * @param cosmeticId the stable cosmetic identifier, or {@code null}/{@link #NONE} to clear.
     * @return a new immutable selection snapshot.
     */
    public PhiCosmeticSelection withSelection(PhiCosmeticSlot slot, String cosmeticId) {
        if (slot == null) {
            throw new IllegalArgumentException("Cosmetic slot must not be null.");
        }

        String normalized = normalizeId(cosmeticId);
        EnumMap<PhiCosmeticSlot, String> copy =
                new EnumMap<PhiCosmeticSlot, String>(PhiCosmeticSlot.class);
        copy.putAll(this.selectedIds);
        if (normalized == null) {
            copy.remove(slot);
        } else {
            copy.put(slot, normalized);
        }
        if (copy.isEmpty()) {
            return create(copy, this.headphoneSettings);
        }
        return new PhiCosmeticSelection(
                Collections.unmodifiableMap(copy), this.headphoneSettings);
    }

    /**
     * Returns a copy with different headphone settings while preserving every slot selection.
     *
     * @param settings the immutable headphone settings.
     * @return a new immutable selection snapshot.
     */
    public PhiCosmeticSelection withHeadphoneSettings(PhiHeadphoneSettings settings) {
        return create(this.selectedIds,
                settings != null ? settings : PhiHeadphoneSettings.defaults());
    }

    /** @return the immutable headphone settings stored with this snapshot. */
    public PhiHeadphoneSettings getHeadphoneSettings() {
        return this.headphoneSettings;
    }

    /**
     * @param slot the cosmetic slot.
     * @return the selected stable identifier, or {@code null} when the slot is empty.
     */
    public String getSelectedId(PhiCosmeticSlot slot) {
        return slot != null ? this.selectedIds.get(slot) : null;
    }

    /**
     * @param slot the cosmetic slot.
     * @return the selected identifier or the stable {@link #NONE} token.
     */
    public String getConfigValue(PhiCosmeticSlot slot) {
        String selected = this.getSelectedId(slot);
        return selected != null ? selected : NONE;
    }

    /**
     * @return true when no slot contains a selected cosmetic.
     */
    public boolean isEmpty() {
        return this.selectedIds.isEmpty();
    }

    private static String normalizeId(String cosmeticId) {
        if (cosmeticId == null) {
            return null;
        }
        String normalized = cosmeticId.trim();
        if (normalized.isEmpty() || NONE.equalsIgnoreCase(normalized)) {
            return null;
        }
        if (!PhiCosmeticDefinition.isValidId(normalized)) {
            throw new IllegalArgumentException("Invalid cosmetic identifier: " + cosmeticId);
        }
        return normalized;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PhiCosmeticSelection)) {
            return false;
        }
        PhiCosmeticSelection selection = (PhiCosmeticSelection) other;
        return this.selectedIds.equals(selection.selectedIds)
                && this.headphoneSettings.equals(selection.headphoneSettings);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.selectedIds, this.headphoneSettings);
    }

    private static PhiCosmeticSelection create(Map<PhiCosmeticSlot, String> selectedIds,
                                               PhiHeadphoneSettings settings) {
        PhiHeadphoneSettings normalized = settings != null
                ? settings : PhiHeadphoneSettings.defaults();
        if (selectedIds.isEmpty() && normalized.equals(PhiHeadphoneSettings.defaults())) {
            return EMPTY;
        }
        EnumMap<PhiCosmeticSlot, String> copy =
                new EnumMap<PhiCosmeticSlot, String>(PhiCosmeticSlot.class);
        copy.putAll(selectedIds);
        return new PhiCosmeticSelection(Collections.unmodifiableMap(copy), normalized);
    }
}
