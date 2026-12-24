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
    private static final float SLOT_SIZE = 16.0F;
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
        if (this.module.isVertical()) {
            return new Size(VERTICAL_WIDTH, VERTICAL_HEIGHT);
        }
        return new Size(HORIZONTAL_WIDTH, HORIZONTAL_HEIGHT);
    }

    @Override
    public void draw(float x, float y, float width, float height, float scale,
            PhiHudRenderContext context) {
        if (!isFinite(x) || !isFinite(y) || !isPositiveFinite(width)
                || !isPositiveFinite(height)
                || !isPositiveFinite(scale)) {
            return;
        }

        ItemStack[] armor = context != null && context.isPreview()
                ? this.previewArmor() : this.readLiveArmor();
        RenderItem renderItem = this.mc.getRenderItem();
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

                int slotX = this.module.isVertical() ? 0 : slot * (int) SLOT_SIZE;
                int slotY = this.module.isVertical() ? slot * (int) SLOT_SIZE : 0;
                renderItem.zLevel = baselineZ;
                try {
                    renderItem.renderItemAndEffectIntoGUI(stack, slotX, slotY);
                    if (this.module.isShowDurability()) {
                        renderItem.renderItemOverlayIntoGUI(fontRenderer, stack, slotX, slotY, "");
                    }
                } catch (Throwable failure) {
                    this.reportSlotFailure(slot, failure);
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

        EntityPlayerSP player = this.mc.thePlayer;
        if (player == null || player.inventory == null || player.inventory.armorInventory == null
                || player.inventory.armorInventory.length < SLOT_COUNT) {
            return this.liveArmor;
        }

        ItemStack[] inventoryArmor = player.inventory.armorInventory;
        this.liveArmor[0] = inventoryArmor[3];
        this.liveArmor[1] = inventoryArmor[2];
        this.liveArmor[2] = inventoryArmor[1];
        this.liveArmor[3] = inventoryArmor[0];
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

    private static boolean isPositiveFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value) && value > 0.0F;
    }

    private static boolean isFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }
}
