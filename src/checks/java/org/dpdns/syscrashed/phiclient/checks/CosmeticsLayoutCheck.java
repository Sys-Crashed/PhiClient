package org.dpdns.syscrashed.phiclient.checks;

import java.util.ArrayList;
import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.navigation.PhiNavBar;
import org.dpdns.syscrashed.phiclient.gui.screen.category.PhiCategory;
import org.dpdns.syscrashed.phiclient.gui.screen.category.cosmetics.CosmeticsLayout;

/**
 * Geometry regression for the Cosmetics page and the six-entry navigation band
 * (package {@code org.dpdns.syscrashed.phiclient.checks}).
 */
public final class CosmeticsLayoutCheck {

    private static final float EPSILON = 0.05F;
    private static int failures;

    private CosmeticsLayoutCheck() {
    }

    /**
     * Runs nine representative window and GUI-scale combinations.
     *
     * @return true when every cosmetics and navigation invariant holds.
     */
    public static boolean run() {
        failures = 0;
        check(1920, 1080, 2);
        check(1280, 720, 2);
        check(2560, 1440, 3);
        check(854, 480, 1);
        check(1366, 768, 2);
        check(1600, 900, 2);
        check(1920, 1080, 1);
        check(1280, 1024, 2);
        check(1024, 768, 2);
        System.out.println(failures == 0 ? "PASS  cosmetics page and navigation geometry"
                : "FAIL  " + failures + " cosmetics layout assertion(s)");
        return failures == 0;
    }

    private static void check(int width, int height, int guiScale) {
        String prefix = width + "x" + height + " guiScale " + guiScale;
        PhiHubLayout hub = new PhiHubLayout();
        hub.update(width, height, width / guiScale, height / guiScale, 1000.0F);

        System.out.println("  " + prefix);
        checkPage(hub, prefix);
        checkNavigation(hub, prefix);
    }

    private static void checkPage(PhiHubLayout hub, String prefix) {
        CosmeticsLayout layout = new CosmeticsLayout();
        layout.update(hub, 5);

        expect(layout.header().height() > 0.0F, prefix + ": header has no height");
        expect(layout.header().contentLeft()
                        >= hub.getBandInnerEdgeXAt(layout.header().y())
                        + hub.getPadding() - EPSILON,
                prefix + ": header leaves the content band on the left");
        expect(layout.header().contentRight()
                        <= hub.getRightEdgeXAt(layout.header().y()
                        + layout.header().height()) - hub.getPadding() + EPSILON,
                prefix + ": header leaves the content band on the right");

        expect(layout.viewportTop() >= layout.header().y() + layout.header().height(),
                prefix + ": viewport overlaps the header");
        expect(layout.viewportWidth() > 0.0F, prefix + ": viewport has no width");
        expect(layout.viewportHeight() > 0.0F, prefix + ": viewport has no height");
        expect(layout.viewportX() >= hub.getBandInnerEdgeXAt(layout.viewportTop())
                        + hub.getPadding() - EPSILON,
                prefix + ": viewport starts outside the left content edge");
        expect(layout.viewportX() + layout.viewportWidth()
                        <= hub.getRightEdgeXAt(layout.viewportTop())
                        - hub.getPadding() + EPSILON,
                prefix + ": viewport starts outside the right content edge");

        expect(layout.columns() >= 1 && layout.columns() <= 4,
                prefix + ": responsive column count is invalid");
        expect(layout.columns() == 4,
                prefix + ": cosmetics grid should use four columns");
        expect(layout.cardWidth() > 0.0F, prefix + ": card has no width");
        expect(layout.previewWidth() > 0.0F && layout.previewHeight() > 0.0F,
                prefix + ": preview has no area");
        expect(layout.cardHeight() > layout.previewHeight(),
                prefix + ": card has no room for its label");
        expect(layout.cardRadius() > 0.0F, prefix + ": card has no corner radius");
        expect(layout.itemCount() == 5 && layout.rowCount() == 2,
                prefix + ": four bundled cosmetics plus None should form a 4+1 grid");

        float firstRowTop = layout.rowTopAt(0, 0.0F);
        float firstCardX = layout.cardXAt(0, firstRowTop);
        float firstCardLeft = firstCardX + PhiSkew.offset(layout.cardHeight());
        float leftMargin = firstCardLeft - hub.getBandInnerEdgeXAt(firstRowTop);
        float middleGap = layout.cardXAt(1, firstRowTop) - firstCardX - layout.cardWidth();
        expect(Math.abs(leftMargin - layout.hubPadding()) < EPSILON,
                prefix + ": None card does not keep the Hub content inset");
        expect(Math.abs(middleGap - leftMargin) < EPSILON,
                prefix + ": gap between cards does not match the None left margin");
        expect(Math.abs(layout.cardGap() - leftMargin) < EPSILON,
                prefix + ": card gap does not match the None left margin");

        float diagonalCenterX = (firstCardX + firstCardX + layout.cardWidth()
                + PhiSkew.offset(layout.cardHeight())) * 0.5F;
        float diagonalCenterY = firstRowTop + layout.cardHeight() * 0.5F;
        expect(Math.abs(PhiSkew.centerX(firstCardX, layout.cardWidth(),
                        layout.cardHeight()) - diagonalCenterX) < EPSILON,
                prefix + ": card artwork center X is not the parallelogram center");
        expect(Math.abs(PhiSkew.centerY(firstRowTop, layout.cardHeight())
                        - diagonalCenterY) < EPSILON,
                prefix + ": card artwork center Y is not the parallelogram center");

        for (int index = 0; index < 5; index++) {
            int row = index / layout.columns();
            int column = index % layout.columns();
            float rowTop = layout.rowTopAt(row, 0.0F);
            float cardX = layout.cardXAt(column, rowTop);
            float topLeft = cardX + PhiSkew.offset(layout.cardHeight());
            float topRight = topLeft + layout.cardWidth();
            expect(topLeft >= layout.contentLeftAt(rowTop) - EPSILON,
                    prefix + ": card " + index + " leaves the left content edge");
            expect(topRight <= layout.contentRightAt(rowTop) + EPSILON,
                    prefix + ": card " + index + " leaves the right content edge");
        }

        float insideX = layout.viewportX() + layout.viewportWidth() * 0.5F;
        float insideY = layout.viewportTop()
                + Math.min(10.0F * layout.uiScale(), layout.viewportHeight() * 0.25F);
        expect(layout.containsViewport(insideX, insideY),
                prefix + ": viewport rejects an interior point");
        expect(!layout.containsViewport(insideX, layout.viewportTop() - 1.0F),
                prefix + ": viewport accepts a point above its top edge");

        layout.update(hub, 25);
        int expectedRows = (25 + layout.columns() - 1) / layout.columns();
        expect(layout.rowCount() == expectedRows,
                prefix + ": row count does not match the responsive column count");
        expect(layout.maxScroll() > 0.0F,
                prefix + ": long catalog should become scrollable");

        float maxScroll = layout.maxScroll();
        int lastIndex = 24;
        int lastRow = lastIndex / layout.columns();
        float lastRowTop = layout.rowTopAt(lastRow, maxScroll);
        expect(Math.abs((lastRowTop + layout.cardHeight())
                        - (layout.viewportTop() + layout.viewportHeight())) < EPSILON,
                prefix + ": maximum scroll does not align the final row to the viewport bottom");

        int lastRowStart = lastRow * layout.columns();
        for (int index = lastRowStart; index <= lastIndex; index++) {
            int column = index % layout.columns();
            float cardX = layout.cardXAt(column, lastRowTop);
            float topLeft = cardX + PhiSkew.offset(layout.cardHeight());
            float topRight = topLeft + layout.cardWidth();
            expect(topLeft >= layout.contentLeftAt(lastRowTop) - EPSILON,
                    prefix + ": scrolled card " + index + " leaves the left content edge");
            expect(topRight <= layout.contentRightAt(lastRowTop) + EPSILON,
                    prefix + ": scrolled card " + index + " leaves the right content edge");
        }

        float scrolledRowTop = layout.viewportTop() - 120.0F * layout.uiScale();
        float anchoredX = layout.cardXAt(0, scrolledRowTop);
        float expectedX = layout.cardXAt(0, layout.viewportTop())
                + PhiSkew.SLOPE * (layout.viewportTop() - scrolledRowTop);
        expect(Math.abs(anchoredX - expectedX) < EPSILON,
                prefix + ": cards drift horizontally while scrolling");
    }

    private static void checkNavigation(PhiHubLayout hub, String prefix) {
        PhiNavBar navBar = new PhiNavBar();
        List<PhiCategory> categories = new ArrayList<PhiCategory>();
        String[] names = {"Home", "Modules", "Cosmetics", "Music", "Settings", "Profile"};
        for (String name : names) {
            categories.add(new DummyCategory(name));
        }
        navBar.setCategories(categories);
        navBar.layout(hub);

        expect(navBar.getItemCount() == names.length,
                prefix + ": navigation does not contain six entries");
        float itemHeight = navBar.getItemHeight();
        float actionTop = navBar.getActionTop();
        float actionHeight = navBar.getActionHeight();
        float hubBottom = hub.getHubY() + hub.getHubHeight();
        float navPadding = PhiMetrics.NAV_PADDING * hub.getUiScale();
        expect(itemHeight > 0.0F, prefix + ": navigation item has no height");
        expect(Math.abs(actionHeight - itemHeight) < EPSILON,
                prefix + ": HUD-editor action height differs from regular entries");
        expect(Math.abs((actionTop + actionHeight) - (hubBottom - navPadding)) < EPSILON,
                prefix + ": HUD-editor action does not keep the bottom padding");

        for (int index = 0; index < names.length; index++) {
            float top = navBar.getItemTop(index);
            float left = navBar.getItemLeftX(index);
            float width = navBar.getItemWidth(index);
            float expectedLeft = hub.getBandOuterEdgeXAt(top + itemHeight)
                    + navPadding;
            float topLeft = left + PhiSkew.offset(itemHeight);
            float topRight = topLeft + width;
            expect(width > 0.0F, prefix + ": navigation item " + index + " has no width");
            expect(top + itemHeight <= actionTop + EPSILON,
                    prefix + ": navigation item " + index + " overlaps the bottom action");
            expect(Math.abs(left - expectedLeft) < EPSILON,
                    prefix + ": navigation item " + index + " left edge drifted");
            expect(topLeft >= hub.getBandOuterEdgeXAt(top) + navPadding - EPSILON,
                    prefix + ": navigation item " + index + " leaves the outer band edge");
            expect(topRight <= hub.getBandInnerEdgeXAt(top) - navPadding + EPSILON,
                    prefix + ": navigation item " + index + " leaves the inner band edge");
        }

        expect(navBar.getActionWidth() > 0.0F, prefix + ": bottom action has no width");
        expect(Math.abs(navBar.getActionWidth() - navBar.getItemWidth(0)) < EPSILON,
                prefix + ": bottom action width differs from regular entries");
        expect(Math.abs(navBar.getActionLeftX()
                        - (hub.getBandOuterEdgeXAt(actionTop + actionHeight)
                        + navPadding)) < EPSILON,
                prefix + ": bottom action left edge drifted");
    }

    private static void expect(boolean condition, String message) {
        if (!condition) {
            failures++;
            System.out.println("  FAIL: " + message);
        }
    }

    private static final class DummyCategory extends PhiCategory {

        private DummyCategory(String name) {
            super(name, PhiIcons.HOME);
        }
    }
}
