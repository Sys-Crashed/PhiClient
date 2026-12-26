package org.dpdns.syscrashed.phiclient.gui.screen.category;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.screen.category.cosmetics.CosmeticsLayout;
import org.dpdns.syscrashed.phiclient.gui.screen.category.cosmetics.PhiCosmeticCard;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiScrollState;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiToast;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticDefinition;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticManager;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSlot;

/**
 * The Cosmetics category of the PhiHub (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category}).
 *
 * <p>The page is an independent primary destination with a responsive, clipped card grid. The
 * first card always means None; the remaining cards follow the built-in catalog order. A click
 * delegates to {@link PhiCosmeticManager} and the visible selection is read back from that same
 * authority, so a failed disk write never creates a false selected state.</p>
 */
public class CosmeticsCategory extends PhiCategory {

    private PhiCosmeticManager manager;
    private final CosmeticsLayout geometry = new CosmeticsLayout();
    private final List<PhiCosmeticCard> cards = new ArrayList<PhiCosmeticCard>();
    private final PhiScrollState scroll = new PhiScrollState();
    private final PhiCosmeticCard.SelectionListener selectionListener =
            new PhiCosmeticCard.SelectionListener() {
                @Override
                public void onSelected(PhiCosmeticCard card) {
                    CosmeticsCategory.this.selectCosmetic(card.getCosmeticId());
                }
            };

    private float uiScale = 1.0F;
    private long lastFrame = System.currentTimeMillis();

    /**
     * Creates the Cosmetics category using the runtime cosmetic authority.
     */
    public CosmeticsCategory() {
        super("Cosmetics", PhiIcons.COSMETICS);
        this.manager = PhiClient.getInstance().getCosmeticManager();
    }

    @Override
    public void layout(PhiHubLayout layout) {
        this.uiScale = layout.getUiScale();
        this.manager = PhiClient.getInstance().getCosmeticManager();
        List<PhiCosmeticDefinition> definitions = this.manager != null
                ? this.manager.getDefinitions()
                : Collections.<PhiCosmeticDefinition>emptyList();
        this.geometry.update(layout, 1 + definitions.size());

        this.cards.clear();
        PhiCosmeticCard none = new PhiCosmeticCard(null,
                PhiI18n.get("cosmetics.none.name"), PhiIcons.COSMETICS_NONE,
                this.uiScale, this.geometry);
        none.setSelectionListener(this.selectionListener);
        this.cards.add(none);
        for (PhiCosmeticDefinition definition : definitions) {
            PhiCosmeticCard card = new PhiCosmeticCard(definition.getId(),
                    PhiI18n.get(definition.getNameKey()),
                    PhiIcons.iconForResource(definition.getIconResource()),
                    this.uiScale, this.geometry);
            card.setSelectionListener(this.selectionListener);
            this.cards.add(card);
        }

        float previousScroll = this.scroll.getOffset();
        this.scroll.setContentSize(this.geometry.contentHeight(),
                this.geometry.viewportHeight());
        this.scroll.setOffset(Math.min(previousScroll, this.scroll.getMaxOffset()));
        positionCards();
    }

    @Override
    public void draw(NanoVGManager nvg, PhiHubLayout layout, int mouseX, int mouseY,
                     float partialTicks) {
        advanceScroll();
        syncSelection();

        this.geometry.header().draw(nvg, getIcon(), PhiTheme.accent(),
                "category.cosmetics.title", "cosmetics.home.summary", false, null,
                mouseX, mouseY, partialTicks);

        if (this.cards.isEmpty() || this.geometry.viewportWidth() <= 0.0F
                || this.geometry.viewportHeight() <= 0.0F) {
            return;
        }

        positionCards();
        NvgScope.pushSkewed(nvg, this.geometry.viewportX(), this.geometry.viewportTop());
        nvg.intersectScissor(0.0F, 0.0F,
                this.geometry.viewportWidth(), this.geometry.viewportHeight());
        NvgScope.popSkewed(nvg, this.geometry.viewportX(), this.geometry.viewportTop());
        try {
            for (PhiCosmeticCard card : this.cards) {
                if (card.getY() + card.getHeight() < this.geometry.viewportTop()
                        || card.getY() > this.geometry.viewportTop()
                        + this.geometry.viewportHeight()) {
                    card.clearHover();
                    continue;
                }
                card.draw(nvg, mouseX, mouseY, partialTicks);
            }
        } finally {
            NvgScope.pop(nvg);
        }
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || this.cards.isEmpty()
                || !this.geometry.containsViewport(mouseX, mouseY)) {
            return;
        }
        positionCards();
        for (PhiCosmeticCard card : this.cards) {
            card.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        if (!this.geometry.containsViewport(mouseX, mouseY)) {
            return false;
        }
        float delta = notches * PhiMetrics.WHEEL_ROWS_PER_NOTCH
                * this.geometry.rowStride();
        if (Math.abs(delta) > 0.001F) {
            this.scroll.wheelStep(delta);
        }
        return true;
    }

    private void advanceScroll() {
        long now = System.currentTimeMillis();
        float deltaMs = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;
        this.scroll.update(deltaMs);
    }

    private void positionCards() {
        int columns = Math.max(1, this.geometry.columns());
        float cardHeight = this.geometry.cardHeight();
        float top = this.geometry.viewportTop();
        float bottom = top + this.geometry.viewportHeight();
        for (int index = 0; index < this.cards.size(); index++) {
            int row = index / columns;
            int column = index % columns;
            float cardY = this.geometry.rowTopAt(row, this.scroll.getOffset());
            PhiCosmeticCard card = this.cards.get(index);
            card.setX(this.geometry.cardXAt(column, cardY));
            card.setY(cardY);
            if (cardY + cardHeight < top || cardY > bottom) {
                card.setVisibleBounds(1.0F, 0.0F);
            } else {
                card.setVisibleBounds(Math.max(cardY, top),
                        Math.min(cardY + cardHeight, bottom));
            }
        }
    }

    private void syncSelection() {
        String selectedId = this.manager != null
                ? this.manager.getSelectedId(PhiCosmeticSlot.HEAD) : null;
        for (PhiCosmeticCard card : this.cards) {
            String cardId = card.getCosmeticId();
            boolean selected = cardId == null ? selectedId == null : cardId.equals(selectedId);
            card.setSelected(selected);
        }
    }

    private void selectCosmetic(String cosmeticId) {
        if (this.manager == null) {
            showSaveFailure();
            return;
        }
        boolean saved = cosmeticId == null
                ? this.manager.clear(PhiCosmeticSlot.HEAD)
                : this.manager.select(PhiCosmeticSlot.HEAD, cosmeticId);
        if (!saved) {
            showSaveFailure();
        }
    }

    private static void showSaveFailure() {
        PhiToast toast = PhiClient.getInstance().getGuiManager().getToast();
        if (toast != null) {
            toast.show(PhiI18n.get("category.cosmetics.title"),
                    PhiI18n.get("settings.save_failed"));
        }
    }
}
