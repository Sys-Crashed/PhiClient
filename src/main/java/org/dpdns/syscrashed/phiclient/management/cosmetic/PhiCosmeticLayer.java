package org.dpdns.syscrashed.phiclient.management.cosmetic;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;

/**
 * Single player-renderer layer for local cosmetics (package
 * {@code org.dpdns.syscrashed.phiclient.management.cosmetic}).
 *
 * <p>The layer is installed once on every wide- and slim-arm {@link RenderPlayer}. It reads the
 * immutable runtime selection from {@link PhiCosmeticManager}, mirrors the player-pose translation
 * that {@code ModelBiped#render} applies outside the head transform (including the 0.2-block sneak
 * offset), reuses the player's vanilla head transform and draws only the selected compiled model.
 * No vanilla model state is mutated and no raw attribute-stack state is pushed.</p>
 */
public final class PhiCosmeticLayer implements LayerRenderer<AbstractClientPlayer> {

    private static final float MODEL_SCALE = 0.0625F;

    private final RenderPlayer renderer;
    private final Set<String> loggedFailures = Collections.newSetFromMap(
            new ConcurrentHashMap<String, Boolean>());

    /**
     * Creates the cosmetic layer for one player renderer.
     *
     * @param renderer the owner renderer whose head transform and texture binding are reused.
     */
    public PhiCosmeticLayer(RenderPlayer renderer) {
        if (renderer == null) {
            throw new IllegalArgumentException("Player renderer must not be null.");
        }
        this.renderer = renderer;
    }

    @Override
    public void doRenderLayer(AbstractClientPlayer player, float limbSwing,
                              float limbSwingAmount, float partialTicks, float ageInTicks,
                              float netHeadYaw, float headPitch, float scale) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null) {
            return;
        }

        PhiCosmeticManager manager = PhiClient.getInstance().getCosmeticManager();
        PhiCosmeticDefinition definition = manager != null
                ? manager.getSelectedDefinition(PhiCosmeticSlot.HEAD) : null;
        PhiCosmeticSettings settings = manager != null
                ? manager.getSelection().getSettings() : PhiCosmeticSettings.defaults();
        boolean localPlayer = player != null && player == minecraft.thePlayer;
        boolean invisible = player != null && player.isInvisible();
        boolean spectator = player != null && player.isSpectator();
        boolean hasHelmet = player != null && player.getCurrentArmor(3) != null;

        if (!PhiCosmeticRenderPolicy.shouldRender(localPlayer, invisible, spectator, definition,
                hasHelmet)) {
            return;
        }

        try {
            if (!PhiCosmeticTextures.ensureLoaded(definition, settings)) {
                return;
            }
            GlStateManager.pushMatrix();
            try {
                if (player.isSneaking()) {
                    GlStateManager.translate(0.0F, 0.2F, 0.0F);
                }
                this.renderer.getMainModel().bipedHead.postRender(MODEL_SCALE);
                if (PhiCosmeticCatalog.MASK_ID.equals(definition.getId())) {
                    GlStateManager.translate(0.0F, settings.getFaceMaskSettings()
                            .getVerticalOffset() * MODEL_SCALE, 0.0F);
                }
                this.renderer.bindTexture(
                        PhiCosmeticTextures.textureLocation(definition, settings));
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                definition.getModel().render(MODEL_SCALE, settings);
            } finally {
                GlStateManager.popMatrix();
            }
        } catch (RuntimeException exception) {
            if (this.loggedFailures.add(definition.getId())) {
                PhiLogger.error("Could not render cosmetic '" + definition.getId() + "'.",
                        exception);
            }
        }
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }
}
