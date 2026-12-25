package org.dpdns.syscrashed.phiclient.gui.hud;

import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.module.impl.ArmorStatusModule;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/**
 * Armor status HUD renderer (package {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>This renderer uses the isolated {@link PhiHudGlPass} rather than NanoVG. It lays out the four
 * armor slots at fixed 16-pixel boundaries, reads live armor only from the local player inventory
 * and supplies a complete diamond preview set in the HUD editor. A failure in one slot is isolated
 * so the remaining slots and the runtime keep working.</p>
 */
public final class ArmorStatusHudGlRenderer implements PhiHudGlRenderer {

    private static final String LOG_PREFIX = "[HUD] ";
    private static final int SLOT_COUNT = 4;
    private static final float BASE_ITEM_SIZE = 16.0F;
    private static final float SLOT_SIZE = PhiHudStyle.PANEL_HEIGHT;
    private static final float ITEM_SCALE = SLOT_SIZE / BASE_ITEM_SIZE;
    private static final float HORIZONTAL_WIDTH = SLOT_SIZE * SLOT_COUNT;
    private static final float HORIZONTAL_HEIGHT = SLOT_SIZE;
    private static final float VERTICAL_WIDTH = SLOT_SIZE;
    private static final float VERTICAL_HEIGHT = SLOT_SIZE * SLOT_COUNT;

    private final ArmorStatusModule module;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final ItemStack[] liveArmor = new ItemStack[SLOT_COUNT];
    private final boolean[] reportedFailures = new boolean[SLOT_COUNT];

    private ItemStack[] previewArmor;

    /**
     * @param module the armor status module supplying layout and durability settings.
     */
    public ArmorStatusHudGlRenderer(ArmorStatusModule module) {
        if (module == null) {
            throw new IllegalArgumentException("Armor status module must not be null.");
        }
        this.module = module;
    }

    @Override
    public String getHudId() {
        return ArmorStatusModule.ID;
    }

    @Override
    public Size measure() {
        return measureSize(this.module.isVertical());
    }

    @Override
    public void draw(float x, float y, float width, float height, float scale,
            PhiHudRenderContext context) {
        if (!isFinite(x) || !isFinite(y) || !isPositiveFinite(width)
                || !isPositiveFinite(height)
                || !isPositiveFinite(scale)) {
            return;
        }
        if (this.mc == null) {
            return;
        }

        ItemStack[] armor = context != null && context.isPreview()
                ? this.previewArmor() : this.readLiveArmor();
        RenderItem renderItem = this.mc.getRenderItem();
        if (renderItem == null) {
            return;
        }
        FontRenderer fontRenderer = this.mc.fontRendererObj;
        float baselineZ = renderItem.zLevel;

        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y, 0.0F);
            GlStateManager.scale(scale, scale, 1.0F);
            for (int slot = 0; slot < SLOT_COUNT; slot++) {
                ItemStack stack = armor[slot];
                if (stack == null) {
                    continue;
                }

                int slotX = slotX(slot, this.module.isVertical());
                int slotY = slotY(slot, this.module.isVertical());
                GlStateManager.pushMatrix();
                try {
                    GlStateManager.translate(slotX, slotY, 0.0F);
                    GlStateManager.scale(ITEM_SCALE, ITEM_SCALE, 1.0F);
                    renderItem.zLevel = baselineZ;
                    renderItem.renderItemAndEffectIntoGUI(stack, 0, 0);
                    if (this.module.isShowDurability()) {
                        renderItem.renderItemOverlayIntoGUI(fontRenderer, stack, 0, 0, "");
                    }
                } catch (Throwable failure) {
                    this.reportSlotFailure(slot, failure);
                } finally {
                    renderItem.zLevel = baselineZ;
                    GlStateManager.popMatrix();
                }
            }
        } finally {
            renderItem.zLevel = baselineZ;
            GlStateManager.popMatrix();
        }
    }

    private ItemStack[] readLiveArmor() {
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            this.liveArmor[slot] = null;
        }

        if (this.mc == null || this.mc.theWorld == null) {
            return this.liveArmor;
        }

        EntityPlayerSP player = this.mc.thePlayer;
        if (player == null || player.inventory == null || player.inventory.armorInventory == null
                || player.inventory.armorInventory.length < SLOT_COUNT) {
            return this.liveArmor;
        }

        ItemStack[] inventoryArmor = player.inventory.armorInventory;
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            this.liveArmor[slot] = inventoryArmor[inventoryIndexForDisplaySlot(slot)];
        }
        return this.liveArmor;
    }

    private ItemStack[] previewArmor() {
        if (this.previewArmor == null) {
            this.previewArmor = new ItemStack[] {
                    new ItemStack(Items.diamond_helmet),
                    new ItemStack(Items.diamond_chestplate),
                    new ItemStack(Items.diamond_leggings),
                    new ItemStack(Items.diamond_boots)
            };
        }
        return this.previewArmor;
    }

    private void reportSlotFailure(int slot, Throwable failure) {
        if (!this.reportedFailures[slot]) {
            this.reportedFailures[slot] = true;
            PhiLogger.error(LOG_PREFIX + "armor slot " + slot
                    + " failed to render; skipping that slot.", failure);
        }
    }

    static Size measureSize(boolean vertical) {
        if (vertical) {
            return new Size(VERTICAL_WIDTH, VERTICAL_HEIGHT);
        }
        return new Size(HORIZONTAL_WIDTH, HORIZONTAL_HEIGHT);
    }

    static int inventoryIndexForDisplaySlot(int displaySlot) {
        return SLOT_COUNT - 1 - displaySlot;
    }

    static int slotX(int slot, boolean vertical) {
        return vertical ? 0 : slot * (int) SLOT_SIZE;
    }

    static int slotY(int slot, boolean vertical) {
        return vertical ? slot * (int) SLOT_SIZE : 0;
    }

    static float slotSize() {
        return SLOT_SIZE;
    }

    static float itemScale() {
        return ITEM_SCALE;
    }

    private static boolean isPositiveFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value) && value > 0.0F;
    }

    private static boolean isFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }
}
