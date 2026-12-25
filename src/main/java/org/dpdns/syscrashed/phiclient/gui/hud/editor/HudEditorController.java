package org.dpdns.syscrashed.phiclient.gui.hud.editor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.dpdns.syscrashed.phiclient.gui.hud.PhiHudGlRenderer;
import org.dpdns.syscrashed.phiclient.gui.hud.PhiHudRenderContext;
import org.dpdns.syscrashed.phiclient.gui.hud.PhiHudRenderer;
import org.dpdns.syscrashed.phiclient.gui.hud.PhiHudRendererRegistry;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.util.PhiMotionValue;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiToast;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorX;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorY;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudCatalog;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudPlacement;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudShape;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;

/**
 * Interaction state machine of the HUD editor
 * (package {@code org.dpdns.syscrashed.phiclient.gui.hud.editor}).
 *
 * <p>The controller owns the measured fullscreen HUD scene, selection, press/drag state, always-on
 * snapping, the 3x3 anchor-gravity selector, wheel scaling, keyboard nudging and persistence.
 * Entering or hovering never selects an element: only a primary click on a HUD selects it, and a
 * primary click on empty canvas clears the selection. Drags commit on release, while wheel bursts
 * and keyboard nudges share a short debounced save. A drag cancelled by Escape, leaving the editor
 * or a viewport-size change is discarded without modifying the persisted placement.</p>
 */
public final class HudEditorController {

    private static final String LOG_PREFIX = "[HUD Editor] ";
    private static final float DRAG_THRESHOLD = 3.0F;
    private static final float SNAP_THRESHOLD = 6.0F;
    private static final float SCALE_STEP = 0.1F;
    private static final long PLACEMENT_SAVE_DELAY_MS = 250L;

    private final PhiModuleManager modules;
    private final PhiHudRendererRegistry renderers;
    private final PhiToast toast;
    private final HudEditorLayout geometry = new HudEditorLayout();
    private final List<Item> allItems = new ArrayList<Item>();
    private final List<Item> visibleItems = new ArrayList<Item>();
    private final List<Item> glVisibleItems = new ArrayList<Item>();
    private final List<HudEditorSnap.Rect> snapTargets = new ArrayList<HudEditorSnap.Rect>();
    private final Set<String> failedRenderers = new HashSet<String>();

    private Runnable openModulesListener;

    private String selectedId;
    private String gestureId;
    private PhiHudPlacement workingPlacement;
    private boolean pressActive;
    private boolean dragging;
    private float pressCanvasX;
    private float pressCanvasY;
    private float dragGrabX;
    private float dragGrabY;
    private boolean pendingPlacementSave;
    private long pendingSaveDeadline;
    private boolean hasGuideX;
    private float guideX;
    private boolean hasGuideY;
    private float guideY;
    private HudEditorAnchorSelector.Geometry anchorSelector;
    private float laidOutWidth = -1.0F;
    private float laidOutHeight = -1.0F;

    /**
     * Creates the editor controller.
     *
     * @param modules   the authoritative module and placement registry.
     * @param renderers the shared HUD renderer registry.
     * @param toast     the shared toast, or {@code null}.
     */
    public HudEditorController(PhiModuleManager modules, PhiHudRendererRegistry renderers,
            PhiToast toast) {
        if (modules == null || renderers == null) {
            throw new IllegalArgumentException("HUD editor dependencies must not be null.");
        }
        this.modules = modules;
        this.renderers = renderers;
        this.toast = toast;

        for (PhiHudCatalog.Entry entry : PhiHudCatalog.getEntries()) {
            this.allItems.add(new Item(entry));
        }
    }

    /**
     * @param listener callback invoked by the empty-state action to open the Modules page.
     */
    public void setOpenModulesListener(Runnable listener) {
        this.openModulesListener = listener;
    }

    /**
     * Recomputes editor geometry for the current scaled Minecraft viewport. An in-progress drag is
     * cancelled because its screen coordinates no longer describe the same canvas.
     *
     * @param viewportWidth  the scaled viewport width.
     * @param viewportHeight the scaled viewport height.
     */
    public void updateLayout(float viewportWidth, float viewportHeight) {
        if (Float.compare(this.laidOutWidth, viewportWidth) == 0
                && Float.compare(this.laidOutHeight, viewportHeight) == 0) {
            return;
        }
        if (this.pressActive) {
            cancelActiveGesture();
        }
        this.laidOutWidth = viewportWidth;
        this.laidOutHeight = viewportHeight;
        this.geometry.update(viewportWidth, viewportHeight);
    }

    /**
     * Advances pointer gestures and refreshes the measured preview scene before drawing.
     *
     * @param nvg    the active NanoVG facade.
     * @param mouseX the current pointer x.
     * @param mouseY the current pointer y.
     */
    public void beforeFrame(NanoVGManager nvg, int mouseX, int mouseY) {
        updatePointer(mouseX, mouseY);
        flushPendingPlacementSaveIfDue();
        syncScene(nvg);
    }

    /**
     * Advances pointer gestures and refreshes only the GUI-GL preview items before their isolated
     * pass. The NanoVG frame that follows refreshes the full scene again, including selection state.
     *
     * @param mouseX the current pointer x.
     * @param mouseY the current pointer y.
     */
    public void beforeGlFrame(int mouseX, int mouseY) {
        updatePointer(mouseX, mouseY);
        flushPendingPlacementSaveIfDue();
        syncGlScene();
    }

    /**
     * @param mouseX      the click x.
     * @param mouseY      the click y.
     * @param mouseButton the mouse button.
     */
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return;
        }
        if (this.pendingPlacementSave) {
            commitPendingPlacement(true);
        }

        if (this.anchorSelector != null && mouseButton == 0
                && this.anchorSelector.contains(mouseX, mouseY)) {
            int column = this.anchorSelector.columnAt(mouseX, mouseY);
            int row = this.anchorSelector.rowAt(mouseX, mouseY);
            if (column >= 0 && row >= 0) {
                applyAnchorSelection(column, row);
            }
            return;
        }

        if (this.visibleItems.isEmpty()) {
            this.selectedId = null;
            if (this.geometry.containsEmptyAction(mouseX, mouseY)
                    && this.openModulesListener != null) {
                this.openModulesListener.run();
            }
            return;
        }

        if (!this.geometry.containsCanvas(mouseX, mouseY)) {
            this.selectedId = null;
            clearGuides();
            return;
        }

        float localX = mouseX - this.geometry.canvasX();
        float localY = mouseY - this.geometry.canvasY();
        Item hit = findTopmost(localX, localY);
        if (hit != null) {
            startPress(hit, localX, localY);
        } else {
            this.selectedId = null;
            clearGuides();
        }
    }

    /**
     * @param mouseX      the release x.
     * @param mouseY      the release y.
     * @param mouseButton the mouse button.
     */
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || !this.pressActive) {
            return;
        }

        updatePointer(mouseX, mouseY);
        if (this.dragging && this.gestureId != null && this.workingPlacement != null) {
            boolean saved = persistPlacement(this.gestureId, this.workingPlacement);
            if (!saved) {
                showSaveFailure(this.gestureId);
            }
        }
        clearGesture();
    }

    /**
     * Handles wheel scaling over the fullscreen editor. Empty screen space consumes the wheel so it
     * can never scroll any underlying interface.
     *
     * @param notches the wheel notches.
     * @param mouseX  the pointer x.
     * @param mouseY  the pointer y.
     * @return true when the wheel was over the fullscreen editor.
     */
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        if (!this.geometry.containsCanvas(mouseX, mouseY)) {
            return false;
        }
        if (this.visibleItems.isEmpty() || this.pressActive || notches == 0.0F
                || Float.isNaN(notches) || Float.isInfinite(notches)) {
            return true;
        }

        float localX = mouseX - this.geometry.canvasX();
        float localY = mouseY - this.geometry.canvasY();
        Item hit = findTopmost(localX, localY);
        Item target = hit != null ? hit : getSelectedItem();
        if (target == null) {
            return true;
        }

        if (!target.id.equals(this.gestureId) || this.workingPlacement == null) {
            if (this.pendingPlacementSave) {
                commitPendingPlacement(true);
            }
            this.gestureId = target.id;
            this.workingPlacement = this.modules.getHudPlacement(target.id);
            if (this.workingPlacement == null) {
                return true;
            }
        }

        float current = this.workingPlacement.getScale();
        float requested = Math.round((current + SCALE_STEP * notches) * 10.0F) / 10.0F;
        float next = clamp(requested, PhiHudPlacement.MIN_SCALE, PhiHudPlacement.MAX_SCALE);
        if (Math.abs(next - current) < 0.0001F) {
            return true;
        }

        this.workingPlacement = this.workingPlacement.withScale(next);
        this.pendingPlacementSave = true;
        this.pendingSaveDeadline = System.currentTimeMillis() + PLACEMENT_SAVE_DELAY_MS;
        return true;
    }

    /**
     * Moves the selected HUD by an exact number of viewport pixels without applying drag snapping.
     * The resulting anchored rectangle stays inside the viewport and valid normalized bounds.
     * Repeated calls accumulate through the same debounced placement save used by wheel scaling.
     *
     * @param deltaX the horizontal movement in viewport pixels.
     * @param deltaY the vertical movement in viewport pixels.
     * @return true when a selected HUD was available to receive the nudge.
     */
    public boolean nudgeSelected(float deltaX, float deltaY) {
        Item target = getSelectedItem();
        if (target == null || this.pressActive
                || Float.isNaN(deltaX) || Float.isInfinite(deltaX)
                || Float.isNaN(deltaY) || Float.isInfinite(deltaY)
                || this.geometry.canvasWidth() <= 0.0F
                || this.geometry.canvasHeight() <= 0.0F) {
            return false;
        }

        PhiHudPlacement current;
        if (target.id.equals(this.gestureId) && this.workingPlacement != null) {
            current = this.workingPlacement;
        } else {
            if (this.pendingPlacementSave) {
                commitPendingPlacement(true);
            }
            current = this.modules.getHudPlacement(target.id);
            if (current == null) {
                return true;
            }
            this.gestureId = target.id;
            this.workingPlacement = current;
        }

        PhiHudPlacement.Layout layout = current.layout(this.geometry.canvasWidth(),
                this.geometry.canvasHeight(), target.intrinsicWidth, target.intrinsicHeight,
                this.geometry.viewportScale());
        float maxX = Math.max(0.0F,
                this.geometry.canvasWidth() - layout.getWidth());
        float maxY = Math.max(0.0F,
                this.geometry.canvasHeight() - layout.getHeight());
        float nextX = clamp(layout.getX() + deltaX, 0.0F, maxX);
        float nextY = clamp(layout.getY() + deltaY, 0.0F, maxY);
        float anchorX = clamp((nextX + layout.getWidth() * current.getAnchorX().getFactor())
                / this.geometry.canvasWidth(), PhiHudPlacement.MIN_POSITION,
                PhiHudPlacement.MAX_POSITION);
        float anchorY = clamp((nextY + layout.getHeight() * current.getAnchorY().getFactor())
                / this.geometry.canvasHeight(), PhiHudPlacement.MIN_POSITION,
                PhiHudPlacement.MAX_POSITION);
        PhiHudPlacement updated = current.withAnchorPosition(anchorX, anchorY);
        if (updated.equals(current)) {
            return true;
        }

        this.workingPlacement = updated;
        this.pendingPlacementSave = true;
        this.pendingSaveDeadline = System.currentTimeMillis() + PLACEMENT_SAVE_DELAY_MS;
        clearGuides();
        return true;
    }

    /**
     * Cancels an active press or drag and discards its uncommitted placement.
     *
     * @return true when an active gesture was cancelled.
     */
    public boolean cancelActiveGesture() {
        if (!this.pressActive) {
            return false;
        }
        clearGesture();
        return true;
    }

    /**
     * Discards an in-progress drag and commits any pending wheel or keyboard placement change
     * before the page leaves the screen.
     */
    public void onPageHidden() {
        if (this.pressActive) {
            cancelActiveGesture();
        }
        if (this.pendingPlacementSave) {
            commitPendingPlacement(true);
        }
        clearGuides();
    }

    /**
     * @return true while the editor owns a press or drag and must receive the matching release.
     */
    public boolean capturesPointer() {
        return this.pressActive || this.dragging;
    }

    /**
     * Reports a renderer failure once so the element is skipped without spamming the log.
     *
     * @param hudId   the HUD identifier.
     * @param failure the failure.
     */
    void reportRendererFailure(String hudId, Throwable failure) {
        if (this.failedRenderers.add(hudId)) {
            PhiLogger.error(LOG_PREFIX + "renderer for HUD '" + hudId
                    + "' failed; skipping it.", failure);
        }
    }

    boolean hasVisibleGlItems() {
        return !this.glVisibleItems.isEmpty();
    }

    void drawVisibleGlItems() {
        if (this.geometry.canvasWidth() <= 0.0F || this.geometry.canvasHeight() <= 0.0F) {
            return;
        }

        PhiHudRenderContext context = new PhiHudRenderContext(
                this.modules.isHudRoundedCorners(), true);
        for (Item item : this.glVisibleItems) {
            if (item.placement == null) {
                continue;
            }
            try {
                item.glRenderer.draw(item.x, item.y, item.width, item.height,
                        item.effectiveScale, context);
            } catch (Throwable failure) {
                this.reportRendererFailure(item.id, failure);
            }
        }
    }

    private void syncGlScene() {
        this.glVisibleItems.clear();
        if (this.geometry.canvasWidth() <= 0.0F || this.geometry.canvasHeight() <= 0.0F) {
            return;
        }

        for (Item item : this.allItems) {
            String hudId = item.entry.getId();
            if (this.failedRenderers.contains(hudId)) {
                continue;
            }

            item.module = this.modules.getModule(item.entry.getModuleId());
            if (item.module == null || !item.module.isEnabled()) {
                continue;
            }
            if (item.glRenderer == null) {
                item.glRenderer = this.renderers.getGlRenderer(hudId);
            }
            if (item.glRenderer == null) {
                continue;
            }

            float intrinsicWidth;
            float intrinsicHeight;
            try {
                PhiHudGlRenderer.Size size = item.glRenderer.measure();
                if (size == null) {
                    throw new IllegalStateException("Renderer returned a null measured size.");
                }
                intrinsicWidth = size.getWidth();
                intrinsicHeight = size.getHeight();
            } catch (Throwable failure) {
                this.reportRendererFailure(hudId, failure);
                continue;
            }
            if (intrinsicWidth <= 0.0F || intrinsicHeight <= 0.0F) {
                this.reportRendererFailure(hudId,
                        new IllegalStateException("Renderer returned an invalid size."));
                continue;
            }

            PhiHudPlacement placement = placementFor(hudId);
            if (placement == null) {
                this.reportRendererFailure(hudId,
                        new IllegalStateException("HUD placement is missing."));
                continue;
            }

            PhiHudPlacement.Layout layout = placement.layout(this.geometry.canvasWidth(),
                    this.geometry.canvasHeight(), intrinsicWidth, intrinsicHeight,
                    this.geometry.viewportScale());
            item.intrinsicWidth = intrinsicWidth;
            item.intrinsicHeight = intrinsicHeight;
            item.x = layout.getX();
            item.y = layout.getY();
            item.width = layout.getWidth();
            item.height = layout.getHeight();
            item.effectiveScale = layout.getScale();
            item.placement = placement;
            this.glVisibleItems.add(item);
        }
    }

    private void syncScene(NanoVGManager nvg) {
        this.visibleItems.clear();
        if (nvg == null || this.geometry.canvasWidth() <= 0.0F
                || this.geometry.canvasHeight() <= 0.0F) {
            clearMissingSelection();
            return;
        }

        for (Item item : this.allItems) {
            item.visible = false;
            String hudId = item.entry.getId();
            if (this.failedRenderers.contains(hudId)) {
                continue;
            }

            item.module = this.modules.getModule(item.entry.getModuleId());
            if (item.module == null || !item.module.isEnabled()) {
                continue;
            }
            if (item.glRenderer == null) {
                item.glRenderer = this.renderers.getGlRenderer(hudId);
            }
            if (item.renderer == null) {
                item.renderer = this.renderers.getRenderer(hudId);
            }
            if (item.glRenderer == null && item.renderer == null) {
                this.reportRendererFailure(hudId,
                        new IllegalStateException("HUD renderer is unavailable."));
                continue;
            }

            float intrinsicWidth;
            float intrinsicHeight;
            try {
                if (item.glRenderer != null) {
                    PhiHudGlRenderer.Size size = item.glRenderer.measure();
                    if (size == null) {
                        throw new IllegalStateException("Renderer returned a null measured size.");
                    }
                    intrinsicWidth = size.getWidth();
                    intrinsicHeight = size.getHeight();
                } else {
                    PhiHudRenderer.Size size = item.renderer.measure(nvg, true);
                    if (size == null) {
                        throw new IllegalStateException("Renderer returned a null measured size.");
                    }
                    intrinsicWidth = size.getWidth();
                    intrinsicHeight = size.getHeight();
                }
            } catch (Throwable failure) {
                this.reportRendererFailure(hudId, failure);
                continue;
            }
            if (intrinsicWidth <= 0.0F || intrinsicHeight <= 0.0F) {
                this.reportRendererFailure(hudId,
                        new IllegalStateException("Renderer returned an invalid size."));
                continue;
            }

            PhiHudPlacement placement = placementFor(hudId);
            if (placement == null) {
                this.reportRendererFailure(hudId,
                        new IllegalStateException("HUD placement is missing."));
                continue;
            }

            PhiHudPlacement.Layout layout = placement.layout(this.geometry.canvasWidth(),
                    this.geometry.canvasHeight(), intrinsicWidth, intrinsicHeight,
                    this.geometry.viewportScale());
            item.intrinsicWidth = intrinsicWidth;
            item.intrinsicHeight = intrinsicHeight;
            item.x = layout.getX();
            item.y = layout.getY();
            item.width = layout.getWidth();
            item.height = layout.getHeight();
            item.effectiveScale = layout.getScale();
            item.placement = placement;
            item.visible = true;
            this.visibleItems.add(item);
        }

        clearMissingSelection();
        updateAnchorSelectorGeometry();
    }

    private void clearMissingSelection() {
        if (this.visibleItems.isEmpty()) {
            this.selectedId = null;
            this.pendingPlacementSave = false;
            this.pendingSaveDeadline = 0L;
            if (this.pressActive) {
                clearGesture();
            } else {
                this.gestureId = null;
                this.workingPlacement = null;
            }
            return;
        }

        if (this.selectedId != null && findVisible(this.selectedId) == null) {
            this.selectedId = null;
        }
        if (this.gestureId != null && findVisible(this.gestureId) == null) {
            this.pendingPlacementSave = false;
            this.pendingSaveDeadline = 0L;
            if (this.pressActive) {
                clearGesture();
            } else {
                this.gestureId = null;
                this.workingPlacement = null;
            }
        }
    }

    private PhiHudPlacement placementFor(String hudId) {
        if (hudId != null && hudId.equals(this.gestureId) && this.workingPlacement != null) {
            return this.workingPlacement;
        }
        return this.modules.getHudPlacement(hudId);
    }

    private void updatePointer(int mouseX, int mouseY) {
        if (!this.pressActive) {
            return;
        }

        float localX = mouseX - this.geometry.canvasX();
        float localY = mouseY - this.geometry.canvasY();
        if (!this.dragging) {
            float deltaX = localX - this.pressCanvasX;
            float deltaY = localY - this.pressCanvasY;
            if (deltaX * deltaX + deltaY * deltaY <= DRAG_THRESHOLD * DRAG_THRESHOLD) {
                return;
            }
            this.dragging = true;
        }

        applyDrag(localX, localY);
    }

    private void applyDrag(float localX, float localY) {
        Item active = findVisible(this.gestureId);
        if (active == null || this.workingPlacement == null
                || this.geometry.canvasWidth() <= 0.0F
                || this.geometry.canvasHeight() <= 0.0F) {
            clearGesture();
            return;
        }

        float rawX = localX - this.dragGrabX;
        float rawY = localY - this.dragGrabY;

        this.snapTargets.clear();
        for (Item item : this.visibleItems) {
            if (item != active) {
                this.snapTargets.add(new HudEditorSnap.Rect(item.x, item.y,
                        item.width, item.height));
            }
        }
        HudEditorSnap.Result result = HudEditorSnap.resolve(rawX, rawY,
                active.width, active.height, this.geometry.canvasWidth(),
                this.geometry.canvasHeight(), this.snapTargets, SNAP_THRESHOLD);
        float finalX = result.getX();
        float finalY = result.getY();
        this.hasGuideX = result.hasGuideX();
        this.guideX = result.getGuideX();
        this.hasGuideY = result.hasGuideY();
        this.guideY = result.getGuideY();

        float anchorX = clamp((finalX
                + active.width * this.workingPlacement.getAnchorX().getFactor())
                / this.geometry.canvasWidth(), 0.0F, 1.0F);
        float anchorY = clamp((finalY
                + active.height * this.workingPlacement.getAnchorY().getFactor())
                / this.geometry.canvasHeight(), 0.0F, 1.0F);
        this.workingPlacement = this.workingPlacement.withAnchorPosition(anchorX, anchorY);
    }

    private void startPress(Item item, float localX, float localY) {
        PhiHudPlacement placement = this.modules.getHudPlacement(item.id);
        if (placement == null) {
            return;
        }

        this.selectedId = item.id;
        this.gestureId = item.id;
        this.workingPlacement = placement;
        this.pressActive = true;
        this.dragging = false;
        this.pressCanvasX = localX;
        this.pressCanvasY = localY;
        this.dragGrabX = localX - item.x;
        this.dragGrabY = localY - item.y;
        clearGuides();
    }

    private void flushPendingPlacementSaveIfDue() {
        if (!this.pendingPlacementSave || this.pressActive) {
            return;
        }
        if (System.currentTimeMillis() >= this.pendingSaveDeadline) {
            commitPendingPlacement(true);
        }
    }

    private void commitPendingPlacement(boolean showFailure) {
        if (!this.pendingPlacementSave || this.gestureId == null
                || this.workingPlacement == null) {
            this.pendingPlacementSave = false;
            this.pendingSaveDeadline = 0L;
            return;
        }

        String hudId = this.gestureId;
        boolean saved = persistPlacement(hudId, this.workingPlacement);
        this.pendingPlacementSave = false;
        this.pendingSaveDeadline = 0L;
        if (!this.pressActive) {
            this.gestureId = null;
            this.workingPlacement = null;
        }
        if (!saved && showFailure) {
            showSaveFailure(hudId);
        }
    }

    private boolean persistPlacement(String hudId, PhiHudPlacement desired) {
        if (hudId == null || desired == null) {
            return false;
        }
        if (this.modules.updateHudPlacement(hudId, desired.getAnchorX(), desired.getAnchorY(),
                desired.getAnchorXPosition(), desired.getAnchorYPosition(), desired.getScale())) {
            return true;
        }
        PhiHudPlacement authoritative = this.modules.getHudPlacement(hudId);
        return authoritative != null
                && authoritative.getAnchorX() == desired.getAnchorX()
                && authoritative.getAnchorY() == desired.getAnchorY()
                && Math.abs(authoritative.getAnchorXPosition()
                - desired.getAnchorXPosition()) < 0.0001F
                && Math.abs(authoritative.getAnchorYPosition()
                - desired.getAnchorYPosition()) < 0.0001F
                && Math.abs(authoritative.getScale() - desired.getScale()) < 0.0001F;
    }

    private void applyAnchorSelection(int column, int row) {
        Item selected = getSelectedItem();
        if (selected == null || this.geometry.canvasWidth() <= 0.0F
                || this.geometry.canvasHeight() <= 0.0F) {
            return;
        }

        PhiHudPlacement current = this.modules.getHudPlacement(selected.id);
        if (current == null) {
            return;
        }
        PhiHudAnchorX nextX = HudEditorAnchorSelector.anchorX(column);
        PhiHudAnchorY nextY = HudEditorAnchorSelector.anchorY(row);
        if (current.getAnchorX() == nextX && current.getAnchorY() == nextY) {
            return;
        }

        float anchorX = clamp((selected.x + selected.width * nextX.getFactor())
                / this.geometry.canvasWidth(), 0.0F, 1.0F);
        float anchorY = clamp((selected.y + selected.height * nextY.getFactor())
                / this.geometry.canvasHeight(), 0.0F, 1.0F);
        PhiHudPlacement updated = current.withAnchor(nextX, nextY, anchorX, anchorY);
        if (!persistPlacement(selected.id, updated)) {
            showSaveFailure(selected.id);
        }
    }

    private void updateAnchorSelectorGeometry() {
        Item selected = getSelectedItem();
        if (selected == null || this.geometry.canvasWidth() <= 0.0F
                || this.geometry.canvasHeight() <= 0.0F) {
            this.anchorSelector = null;
            return;
        }
        this.anchorSelector = HudEditorAnchorSelector.layout(
                this.geometry.canvasWidth(), this.geometry.canvasHeight(),
                this.geometry.uiScale(), selected.x, selected.y,
                selected.width, selected.height);
    }

    private void clearGesture() {
        this.pressActive = false;
        this.dragging = false;
        this.gestureId = null;
        this.workingPlacement = null;
        clearGuides();
    }

    private void clearGuides() {
        this.hasGuideX = false;
        this.hasGuideY = false;
    }

    private Item findTopmost(float localX, float localY) {
        for (int index = this.visibleItems.size() - 1; index >= 0; index--) {
            Item item = this.visibleItems.get(index);
            if (contains(item, localX, localY)) {
                return item;
            }
        }
        return null;
    }

    private Item findVisible(String hudId) {
        if (hudId == null) {
            return null;
        }
        for (Item item : this.visibleItems) {
            if (hudId.equals(item.id)) {
                return item;
            }
        }
        return null;
    }

    private static boolean contains(Item item, float localX, float localY) {
        if (item.entry.getShape() == PhiHudShape.SKEWED) {
            float shapeWidth = Math.max(0.0F, item.width - PhiSkew.offset(item.height));
            return PhiSkew.contains(localX, localY, item.x, item.y, shapeWidth, item.height);
        }
        return localX >= item.x && localX <= item.x + item.width
                && localY >= item.y && localY <= item.y + item.height;
    }

    private void showSaveFailure(String hudId) {
        if (this.toast == null) {
            return;
        }
        Item item = null;
        for (Item candidate : this.allItems) {
            if (candidate.id.equals(hudId)) {
                item = candidate;
                break;
            }
        }
        String subject = item != null && item.module != null
                ? PhiI18n.get(item.module.getNameKey()) : hudId;
        this.toast.show(PhiI18n.get("hud.editor.save_failed.title"),
                PhiI18n.tr("hud.editor.save_failed.message", subject));
    }

    private static float clamp(float value, float minimum, float maximum) {
        return value < minimum ? minimum : (value > maximum ? maximum : value);
    }

    HudEditorLayout getGeometry() {
        return this.geometry;
    }

    List<Item> getVisibleItems() {
        return this.visibleItems;
    }

    Item getSelectedItem() {
        return findVisible(this.selectedId);
    }

    HudEditorAnchorSelector.Geometry getAnchorSelector() {
        return this.anchorSelector;
    }

    boolean isDragging() {
        return this.dragging;
    }

    boolean hasGuideX() {
        return this.hasGuideX;
    }

    float getGuideX() {
        return this.guideX;
    }

    boolean hasGuideY() {
        return this.hasGuideY;
    }

    float getGuideY() {
        return this.guideY;
    }

    boolean areCornersRounded() {
        return this.modules.isHudRoundedCorners();
    }

    static final class Item {

        final String id;
        final PhiHudCatalog.Entry entry;
        PhiModule module;
        PhiHudRenderer renderer;
        PhiHudGlRenderer glRenderer;
        boolean visible;
        float intrinsicWidth;
        float intrinsicHeight;
        float x;
        float y;
        float width;
        float height;
        float effectiveScale;
        PhiHudPlacement placement;
        final PhiMotionValue selectionAnimation = new PhiMotionValue();

        private Item(PhiHudCatalog.Entry entry) {
            this.id = entry.getId();
            this.entry = entry;
        }
    }
}
