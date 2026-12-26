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
import org.dpdns.syscrashed.phiclient.gui.screen.category.cosmetics.CosmeticsSettingsView;
import org.dpdns.syscrashed.phiclient.gui.screen.category.cosmetics.PhiCosmeticCard;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.PhiPageTransition;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiScrollState;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiToast;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticCatalog;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticDefinition;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticManager;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSlot;
import org.dpdns.syscrashed.phiclient.utils.animation.Direction;

/**
 * The Cosmetics category of the PhiHub (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category}).
 *
 * <p>The page is an independent primary destination with a responsive, clipped card grid. The
 * first card always means None; the remaining cards follow the built-in catalog order. Configurable
 * cards expose a settings action that opens a non-modal row subpage using the shared category
 * transition, matching the Modules experience.</p>
 */
public class CosmeticsCategory extends PhiCategory {

    private enum Page {
        BROWSER,
        SETTINGS
    }

    private final CosmeticsSettingsView settingsView;
    private final PhiPageTransition<Page> settingsTransition = new PhiPageTransition<Page>();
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
    private final PhiCosmeticCard.SettingsListener settingsListener =
            new PhiCosmeticCard.SettingsListener() {
                @Override
                public void onSettingsRequested(PhiCosmeticCard card) {
                    CosmeticsCategory.this.openSettings(card.getCosmeticId());
                }
            };

    private PhiCosmeticManager manager;
    private float uiScale = 1.0F;
    private long lastFrame = System.currentTimeMillis();
    private boolean settingsVisible;

    /**
     * Creates the Cosmetics category using the runtime cosmetic authority.
     */
    public CosmeticsCategory() {
        super("Cosmetics", PhiIcons.COSMETICS);
        this.manager = PhiClient.getInstance().getCosmeticManager();
        PhiToast toast = PhiClient.getInstance().getGuiManager().getToast();
        this.settingsView = new CosmeticsSettingsView(toast);
        this.settingsView.setBackListener(new CosmeticsSettingsView.BackListener() {
            @Override
            public void onBackRequested() {
                CosmeticsCategory.this.closeSettings();
            }
        });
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
                PhiI18n.get("cosmetics.none.name"), PhiIcons.COSMETICS_NONE, false,
                this.uiScale, this.geometry);
        none.setSelectionListener(this.selectionListener);
        this.cards.add(none);
        for (PhiCosmeticDefinition definition : definitions) {
            PhiCosmeticCard card = new PhiCosmeticCard(definition.getId(),
                    PhiI18n.get(definition.getNameKey()),
                    PhiIcons.iconForResource(definition.getIconResource()),
                    isConfigurable(definition), this.uiScale, this.geometry);
            card.setSelectionListener(this.selectionListener);
            card.setSettingsListener(this.settingsListener);
            this.cards.add(card);
        }

        float previousScroll = this.scroll.getOffset();
        this.scroll.setContentSize(this.geometry.contentHeight(),
                this.geometry.viewportHeight());
        this.scroll.setOffset(Math.min(previousScroll, this.scroll.getMaxOffset()));
        positionCards();

        this.settingsView.setManager(this.manager);
        this.settingsView.layout(layout);
    }

    @Override
    public void draw(NanoVGManager nvg, PhiHubLayout layout, int mouseX, int mouseY,
                     float partialTicks) {
        this.settingsTransition.advance();
        if (this.settingsTransition.isRunning()) {
            Page outgoing = this.settingsVisible ? Page.BROWSER : Page.SETTINGS;
            Page incoming = this.settingsVisible ? Page.SETTINGS : Page.BROWSER;
            this.settingsTransition.draw(nvg, layout, outgoing, incoming,
                    new PhiPageTransition.PageDrawer<Page>() {
                        @Override
                        public void draw(NanoVGManager target, Page page,
                                         float framePartialTicks) {
                            if (page == Page.SETTINGS) {
                                CosmeticsCategory.this.settingsView.draw(target, -1, -1,
                                        framePartialTicks);
                            } else {
                                CosmeticsCategory.this.drawBrowser(target, -1, -1,
                                        framePartialTicks);
                            }
                        }
                    }, partialTicks);
            return;
        }
        if (this.settingsVisible) {
            this.settingsView.draw(nvg, mouseX, mouseY, partialTicks);
        } else {
            drawBrowser(nvg, mouseX, mouseY, partialTicks);
        }
    }

    private void drawBrowser(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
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
        if (this.settingsTransition.isRunning()) {
            return;
        }
        if (this.settingsVisible) {
            this.settingsView.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }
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
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        if (this.settingsTransition.isRunning()) {
            return;
        }
        if (this.settingsVisible) {
            this.settingsView.mouseReleased(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    public boolean handleBack() {
        if (this.settingsTransition.isRunning()) {
            return true;
        }
        if (this.settingsVisible) {
            closeSettings();
            return true;
        }
        return false;
    }

    @Override
    public void onPageHidden() {
        this.settingsView.finishInteractions();
    }

    @Override
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        if (this.settingsTransition.isRunning()) {
            return false;
        }
        if (this.settingsVisible) {
            return this.settingsView.onWheel(notches, mouseX, mouseY);
        }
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

    private void openSettings(String cosmeticId) {
        if (this.manager == null || cosmeticId == null || this.settingsVisible
                || this.settingsTransition.isRunning()) {
            return;
        }
        PhiCosmeticDefinition definition = this.manager.getCatalog() != null
                ? this.manager.getCatalog().findById(cosmeticId) : null;
        if (definition == null || !isConfigurable(definition)) {
            return;
        }
        this.settingsView.setManager(this.manager);
        this.settingsView.open(definition);
        this.settingsVisible = true;
        this.settingsTransition.start(Direction.FORWARDS);
    }

    private void closeSettings() {
        if (!this.settingsVisible) {
            return;
        }
        this.settingsView.finishInteractions();
        this.settingsVisible = false;
        this.settingsTransition.start(Direction.BACKWARDS);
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

    private static boolean isConfigurable(PhiCosmeticDefinition definition) {
        return definition != null
                && PhiCosmeticCatalog.HEADPHONE_ID.equals(definition.getId());
    }

    private static void showSaveFailure() {
        PhiToast toast = PhiClient.getInstance().getGuiManager().getToast();
        if (toast != null) {
            toast.show(PhiI18n.get("category.cosmetics.title"),
                    PhiI18n.get("settings.save_failed"));
        }
    }
}
