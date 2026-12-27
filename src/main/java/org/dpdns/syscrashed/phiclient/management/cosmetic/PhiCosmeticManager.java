package org.dpdns.syscrashed.phiclient.management.cosmetic;

import java.io.File;
import java.util.List;

import org.dpdns.syscrashed.phiclient.PhiLifecycle;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

/**
 * Runtime authority for built-in cosmetics and the persisted cosmetic selection (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>The manager is the only owner of the active immutable selection snapshot. User selections are
 * written successfully before the runtime snapshot changes, so a failed disk write cannot report a
 * saved choice. Profile support uses the explicit no-save and persist operations on this same
 * authority rather than maintaining a second selection field.</p>
 */
public final class PhiCosmeticManager implements PhiLifecycle {

    private static final String LOG_PREFIX = "[Cosmetics] ";

    private final PhiCosmeticCatalog catalog;
    private final PhiCosmeticConfig config;

    private volatile PhiCosmeticSelection selection = PhiCosmeticSelection.none();

    private boolean initialized;
    private boolean acceptingChanges;
    private boolean shuttingDown;

    /**
     * Creates the bundled manager using {@code PhiClient/cosmetics.properties}.
     */
    public PhiCosmeticManager() {
        this(PhiCosmeticCatalog.builtIn(), new PhiCosmeticConfig());
    }

    /**
     * Creates a manager with explicit catalog and configuration ownership.
     *
     * @param catalog the built-in catalog.
     * @param config the selection store.
     */
    public PhiCosmeticManager(PhiCosmeticCatalog catalog, PhiCosmeticConfig config) {
        if (catalog == null || config == null) {
            throw new IllegalArgumentException("Cosmetic catalog and config must not be null.");
        }
        this.catalog = catalog;
        this.config = config;
    }

    @Override
    public void init() {
        if (this.initialized) {
            return;
        }
        this.initialized = true;
        this.selection = this.config.load(this.catalog.getDefinitions());
        this.acceptingChanges = true;
        PhiLogger.info(LOG_PREFIX + "initialized with " + this.catalog.getDefinitions().size()
                + " definition(s); head="
                + this.selection.getConfigValue(PhiCosmeticSlot.HEAD) + ".");
    }

    @Override
    public void shutdown() {
        if (!this.initialized || this.shuttingDown) {
            return;
        }
        this.acceptingChanges = false;
        this.shuttingDown = true;
        this.selection = PhiCosmeticSelection.none();
    }

    /**
     * @return the immutable built-in catalog.
     */
    public PhiCosmeticCatalog getCatalog() {
        return this.catalog;
    }

    /**
     * @return every built-in definition in stable catalog order.
     */
    public List<PhiCosmeticDefinition> getDefinitions() {
        return this.catalog.getDefinitions();
    }

    /**
     * @return the immutable active selection snapshot. The returned instance is replaced only when
     *         a later selection has been persisted or intentionally applied without saving.
     */
    public PhiCosmeticSelection getSelection() {
        return this.isReady() ? this.selection : PhiCosmeticSelection.none();
    }

    /**
     * @param slot the cosmetic slot.
     * @return the selected stable identifier, or {@code null} when empty or not ready.
     */
    public String getSelectedId(PhiCosmeticSlot slot) {
        return this.isReady() ? this.selection.getSelectedId(slot) : null;
    }

    /**
     * @param slot the cosmetic slot.
     * @return the selected definition, or {@code null} when empty or not ready.
     */
    public PhiCosmeticDefinition getSelectedDefinition(PhiCosmeticSlot slot) {
        String selectedId = this.getSelectedId(slot);
        if (selectedId == null) {
            return null;
        }
        PhiCosmeticDefinition definition = this.catalog.findById(selectedId);
        return definition != null && definition.getSlot() == slot ? definition : null;
    }

    /** @return the immutable headphone settings from the active snapshot. */
    public PhiHeadphoneSettings getHeadphoneSettings() {
        return this.isReady()
                ? this.selection.getHeadphoneSettings() : PhiHeadphoneSettings.defaults();
    }

    /** @return the immutable Santa hat settings from the active snapshot. */
    public PhiSantaHatSettings getSantaHatSettings() {
        return this.isReady()
                ? this.selection.getSantaHatSettings() : PhiSantaHatSettings.defaults();
    }

    /** @return the immutable face mask settings from the active snapshot. */
    public PhiFaceMaskSettings getFaceMaskSettings() {
        return this.isReady()
                ? this.selection.getFaceMaskSettings() : PhiFaceMaskSettings.defaults();
    }

    /** @return the immutable sunglasses settings from the active snapshot. */
    public PhiSunglassesSettings getSunglassesSettings() {
        return this.isReady()
                ? this.selection.getSunglassesSettings() : PhiSunglassesSettings.defaults();
    }

    /**
     * Persists a headphone color scheme before exposing it at runtime.
     *
     * @param colorScheme the requested layered color scheme.
     * @return true when the requested scheme is active or was saved successfully.
     */
    public boolean setHeadphoneColorScheme(PhiCosmeticColorScheme colorScheme) {
        if (colorScheme == null) {
            return false;
        }
        return updateHeadphoneSettings(this.getHeadphoneSettings()
                .withColorScheme(colorScheme));
    }

    /**
     * Persists the headphone microphone visibility before exposing it at runtime.
     *
     * @param enabled whether the microphone parts should render.
     * @return true when the requested state is active or was saved successfully.
     */
    public boolean setHeadphoneMicrophone(boolean enabled) {
        return updateHeadphoneSettings(this.getHeadphoneSettings()
                .withMicrophoneEnabled(enabled));
    }

    /**
     * Restores the default headphone color and microphone visibility.
     *
     * @return true when the defaults are active or were saved successfully.
     */
    public boolean resetHeadphoneSettings() {
        return updateHeadphoneSettings(PhiHeadphoneSettings.defaults());
    }

    /**
     * Persists a complete headphone settings snapshot before exposing it at runtime.
     *
     * @param settings the requested immutable settings.
     * @return true when the requested settings are active or were saved successfully.
     */
    public boolean updateHeadphoneSettings(PhiHeadphoneSettings settings) {
        if (settings == null) {
            return false;
        }
        return updateSettings(this.getSettings().withHeadphoneSettings(settings));
    }

    /**
     * Persists the requested Santa hat tilt state.
     *
     * @param tilted whether the authored skewed crown is enabled.
     * @return true when the state is active or saved successfully.
     */
    public boolean setSantaHatTilted(boolean tilted) {
        return updateSettings(getSettings().withSantaHatSettings(
                getSantaHatSettings().withTilted(tilted)));
    }

    /** @return true when the default Santa hat settings are active or were saved. */
    public boolean resetSantaHatSettings() {
        return updateSettings(getSettings().withSantaHatSettings(
                PhiSantaHatSettings.defaults()));
    }

    /**
     * Persists the requested face mask color.
     *
     * @param color requested mask color.
     * @return true when the state is active or saved successfully.
     */
    public boolean setFaceMaskColor(PhiMaskColor color) {
        if (color == null) {
            return false;
        }
        return updateSettings(getSettings().withFaceMaskSettings(
                getFaceMaskSettings().withColor(color)));
    }

    /**
     * Persists the requested face mask vertical offset in model pixels.
     *
     * @param verticalOffset negative upward, positive downward.
     * @return true when the state is active or saved successfully.
     */
    public boolean setFaceMaskVerticalOffset(float verticalOffset) {
        if (!isValidMaskOffset(verticalOffset)) {
            return false;
        }
        return updateSettings(getSettings().withFaceMaskSettings(
                getFaceMaskSettings().withVerticalOffset(verticalOffset)));
    }

    /** @return true when the default face mask settings are active or were saved. */
    public boolean resetFaceMaskSettings() {
        return updateSettings(getSettings().withFaceMaskSettings(
                PhiFaceMaskSettings.defaults()));
    }

    /**
     * Persists the requested sunglasses lens color.
     *
     * @param lensColor requested lens color.
     * @return true when the state is active or saved successfully.
     */
    public boolean setSunglassesLensColor(PhiSunglassesLensColor lensColor) {
        if (lensColor == null) {
            return false;
        }
        return updateSettings(getSettings().withSunglassesSettings(
                getSunglassesSettings().withLensColor(lensColor)));
    }

    /** @return true when the default sunglasses settings are active or were saved. */
    public boolean resetSunglassesSettings() {
        return updateSettings(getSettings().withSunglassesSettings(
                PhiSunglassesSettings.defaults()));
    }

    /**
     * Persists a complete per-cosmetic settings aggregate before exposing it at runtime.
     *
     * @param settings requested immutable settings.
     * @return true when the settings are active or were saved successfully.
     */
    public boolean updateSettings(PhiCosmeticSettings settings) {
        if (!this.acceptingChanges || settings == null) {
            return false;
        }
        if (this.selection.getSettings().equals(settings)) {
            return true;
        }
        PhiCosmeticSelection candidate = this.selection.withSettings(settings);
        if (!this.config.save(candidate)) {
            return false;
        }
        this.selection = candidate;
        return true;
    }

    /**
     * Selects one cosmetic, clears a slot with {@code null}/{@link PhiCosmeticSelection#NONE}, and
     * persists the candidate before exposing it at runtime.
     *
     * @param slot the cosmetic slot.
     * @param cosmeticId the stable identifier, or {@code null}/{@link PhiCosmeticSelection#NONE}.
     * @return true when the requested state is already active or was saved successfully.
     */
    public boolean select(PhiCosmeticSlot slot, String cosmeticId) {
        if (!this.acceptingChanges || slot == null) {
            return false;
        }

        String normalized = normalizeSelection(cosmeticId);
        if (normalized == null && cosmeticId != null
                && !PhiCosmeticSelection.NONE.equals(cosmeticId.trim())) {
            return false;
        }
        if (normalized != null && !this.isKnownSelection(slot, normalized)) {
            return false;
        }

        String current = this.selection.getSelectedId(slot);
        if (current == null ? normalized == null : current.equals(normalized)) {
            return true;
        }

        PhiCosmeticSelection candidate = this.selection.withSelection(slot, normalized);
        if (!this.config.save(candidate)) {
            return false;
        }
        this.selection = candidate;
        return true;
    }

    /**
     * Clears one slot while preserving all other slots.
     *
     * @param slot the cosmetic slot.
     * @return true when the empty state is active or was saved successfully.
     */
    public boolean clear(PhiCosmeticSlot slot) {
        return this.select(slot, null);
    }

    /**
     * Validates that every selected slot and identifier belongs to this catalog.
     *
     * @param candidate the candidate snapshot.
     * @return true when the snapshot can be applied safely.
     */
    public boolean isValidSelection(PhiCosmeticSelection candidate) {
        if (candidate == null) {
            return false;
        }
        for (PhiCosmeticSlot slot : PhiCosmeticSlot.values()) {
            String selectedId = candidate.getSelectedId(slot);
            if (selectedId != null && !this.isKnownSelection(slot, selectedId)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Replaces the runtime selection without writing the file. This entry point is reserved for
     * batched Profile application and rollback.
     *
     * @param candidate the validated immutable snapshot.
     * @return true when the runtime snapshot changed or was already active.
     */
    public boolean applySelectionWithoutSaving(PhiCosmeticSelection candidate) {
        if (!this.acceptingChanges || !this.isValidSelection(candidate)) {
            return false;
        }
        this.selection = candidate;
        return true;
    }

    /**
     * Persists the current runtime snapshot without changing it.
     *
     * @return true when the target file was replaced.
     */
    public boolean persistSelection() {
        return this.acceptingChanges && this.config.save(this.selection);
    }

    /**
     * @return the authoritative cosmetics file.
     */
    public File getConfigFile() {
        return this.config.getConfigFile();
    }

    private boolean isReady() {
        return this.initialized && !this.shuttingDown;
    }

    private PhiCosmeticSettings getSettings() {
        return this.isReady() ? this.selection.getSettings() : PhiCosmeticSettings.defaults();
    }

    private static boolean isValidMaskOffset(float offset) {
        return !Float.isNaN(offset) && !Float.isInfinite(offset)
                && offset >= PhiFaceMaskSettings.MIN_VERTICAL_OFFSET
                && offset <= PhiFaceMaskSettings.MAX_VERTICAL_OFFSET;
    }

    private boolean isKnownSelection(PhiCosmeticSlot slot, String selectedId) {
        PhiCosmeticDefinition definition = this.catalog.findById(selectedId);
        return definition != null && definition.getSlot() == slot;
    }

    private static String normalizeSelection(String cosmeticId) {
        if (cosmeticId == null) {
            return null;
        }
        String trimmed = cosmeticId.trim();
        if (trimmed.isEmpty() || PhiCosmeticSelection.NONE.equals(trimmed)) {
            return null;
        }
        if (!PhiCosmeticDefinition.isValidId(trimmed)) {
            return null;
        }
        return trimmed;
    }
}
