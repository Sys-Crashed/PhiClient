package org.dpdns.syscrashed.phiclient.gui.hud;

import org.dpdns.syscrashed.phiclient.management.hud.PhiHudPlacement;

/**
 * Exposes Armor Status layout rules to the dependency-free check runner (package
 * {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 */
public final class ArmorStatusHudCheck {

    private static final int SLOT_COUNT = 4;
    private static final float BASE_ITEM_SIZE = 16.0F;

    private ArmorStatusHudCheck() {
    }

    /**
     * @return true when display slots map from inventory helmet-to-boots order.
     */
    public static boolean mapsInventoryHelmetToBoots() {
        return ArmorStatusHudGlRenderer.inventoryIndexForDisplaySlot(0) == 3
                && ArmorStatusHudGlRenderer.inventoryIndexForDisplaySlot(1) == 2
                && ArmorStatusHudGlRenderer.inventoryIndexForDisplaySlot(2) == 1
                && ArmorStatusHudGlRenderer.inventoryIndexForDisplaySlot(3) == 0;
    }

    /**
     * @return true when Armor Status uses the same panel-height baseline as the text HUDs.
     */
    public static boolean usesSharedPanelHeight() {
        return Math.abs(ArmorStatusHudGlRenderer.slotSize() - PhiHudStyle.PANEL_HEIGHT)
                < 0.0001F;
    }

    /**
     * @return true when each 16-pixel item icon scales proportionally to the panel-height slot.
     */
    public static boolean scalesItemsProportionally() {
        float expected = PhiHudStyle.PANEL_HEIGHT / BASE_ITEM_SIZE;
        return Math.abs(ArmorStatusHudGlRenderer.itemScale() - expected) < 0.0001F;
    }

    /**
     * @return true when the horizontal layout keeps four fixed panel-height slot boundaries.
     */
    public static boolean horizontalSlotsKeepFixedBoundaries() {
        PhiHudGlRenderer.Size size = ArmorStatusHudGlRenderer.measureSize(false);
        if (Math.abs(size.getWidth() - 132.0F) > 0.0001F
                || Math.abs(size.getHeight() - 33.0F) > 0.0001F) {
            return false;
        }
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            if (ArmorStatusHudGlRenderer.slotX(slot, false) != slot * 33
                    || ArmorStatusHudGlRenderer.slotY(slot, false) != 0) {
                return false;
            }
        }
        return true;
    }

    /**
     * @return true when the vertical layout keeps four fixed panel-height slot boundaries.
     */
    public static boolean verticalSlotsKeepFixedBoundaries() {
        PhiHudGlRenderer.Size size = ArmorStatusHudGlRenderer.measureSize(true);
        if (Math.abs(size.getWidth() - 33.0F) > 0.0001F
                || Math.abs(size.getHeight() - 132.0F) > 0.0001F) {
            return false;
        }
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            if (ArmorStatusHudGlRenderer.slotX(slot, true) != 0
                    || ArmorStatusHudGlRenderer.slotY(slot, true) != slot * 33) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks that user scale and viewport scale multiply the intrinsic size while placement stays
     * inside a normal viewport.
     *
     * @return true when horizontal and vertical layouts scale and clamp correctly.
     */
    public static boolean scalesAndClampsWithinViewport() {
        PhiHudPlacement horizontalPlacement =
                new PhiHudPlacement(0.91F, 0.88F).withScale(2.0F);
        PhiHudPlacement.Layout horizontal = horizontalPlacement.layout(1280.0F, 720.0F,
                132.0F, 33.0F, 1.0F);
        if (!fits(horizontal, 1280.0F, 720.0F)
                || Math.abs(horizontal.getWidth() - 264.0F) > 0.0001F
                || Math.abs(horizontal.getHeight() - 66.0F) > 0.0001F
                || Math.abs(horizontal.getScale() - 2.0F) > 0.0001F) {
            return false;
        }

        float viewportScale = 854.0F / 1920.0F;
        PhiHudPlacement verticalPlacement =
                new PhiHudPlacement(0.91F, 0.88F).withScale(1.25F);
        PhiHudPlacement.Layout vertical = verticalPlacement.layout(854.0F, 480.0F,
                33.0F, 132.0F, viewportScale);
        float expectedScale = 1.25F * viewportScale;
        return fits(vertical, 854.0F, 480.0F)
                && Math.abs(vertical.getWidth() - 33.0F * expectedScale) < 0.0001F
                && Math.abs(vertical.getHeight() - 132.0F * expectedScale) < 0.0001F
                && Math.abs(vertical.getScale() - expectedScale) < 0.0001F;
    }

    private static boolean fits(PhiHudPlacement.Layout layout, float viewportWidth,
            float viewportHeight) {
        return layout.getX() >= 0.0F
                && layout.getY() >= 0.0F
                && layout.getX() + layout.getWidth() <= viewportWidth + 0.0001F
                && layout.getY() + layout.getHeight() <= viewportHeight + 0.0001F;
    }
}
