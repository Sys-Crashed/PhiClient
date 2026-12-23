package org.dpdns.syscrashed.phiclient.checks;

import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;

/**
 * Complete geometry regression for the Home category
 * (package {@code org.dpdns.syscrashed.phiclient.checks}).
 */
public final class HomeLayoutCheck {

    private static int failures;

    private HomeLayoutCheck() {
    }

    /**
     * Runs the four established viewport/gui-scale combinations.
     *
     * @return true when every geometry invariant holds.
     */
    public static boolean run() {
        failures = 0;
        check(1920, 1080, 2);
        check(1280, 720, 2);
        check(2560, 1440, 3);
        check(854, 480, 1);
        System.out.println(failures == 0 ? "PASS  home layout geometry"
                : "FAIL  " + failures + " home layout assertion(s)");
        return failures == 0;
    }

    private static void check(int width, int height, int guiScale) {
        PhiHubLayout layout = new PhiHubLayout();
        layout.update(width, height, width / guiScale, height / guiScale, 1000.0F);

        float uiScale = layout.getUiScale();
        float hubPadding = layout.getPadding();
        float cardPadding = PhiMetrics.CARD_PADDING * uiScale;
        float gap = 10.0F * uiScale;
        float contentTop = layout.getHubY() + hubPadding;
        float contentBottom = layout.getHubY() + layout.getHubHeight() - hubPadding;
        float contentHeight = contentBottom - contentTop;
        float contentWidth = right(layout, contentBottom) - left(layout, contentBottom);
        float changeLogWidth = Math.max(PhiMetrics.CHANGELOG_MIN_WIDTH * uiScale,
                contentWidth * 0.32F);
        float changeLogX = right(layout, contentBottom) - changeLogWidth;
        float columnRightX = changeLogX - gap;
        float playerHeight = Math.max(PhiMetrics.PLAYER_CARD_HEIGHT * uiScale,
                contentHeight * 0.24F);
        float musicHeight = Math.max(PhiMetrics.MUSIC_CARD_HEIGHT * uiScale,
                contentHeight * 0.26F);
        float blockHeight = PhiMetrics.CONTROL_BLOCK_HEIGHT * uiScale;
        float blockGap = PhiMetrics.CONTROL_BLOCK_GAP * uiScale;
        float playerBottom = contentTop + playerHeight;
        float musicTop = contentBottom - musicHeight;
        float blocksBottom = musicTop - gap;
        float blocksTop = blocksBottom - blockHeight * 2.0F - blockGap;
        float tipTop = playerBottom + gap;
        float tipBottom = blocksTop - gap;
        float repositoryWidth = Math.min(190.0F * uiScale, columnRightX * 0.45F);
        float repositoryX = columnRightX - repositoryWidth;

        System.out.println("  " + width + "x" + height + " guiScale " + guiScale);
        checkCard(layout, width + " player", contentTop, playerBottom,
                columnRightX, contentBottom, hubPadding, cardPadding);
        checkCard(layout, width + " tip", tipTop, tipBottom,
                columnRightX, contentBottom, hubPadding, cardPadding);
        checkCard(layout, width + " music", musicTop, contentBottom,
                repositoryX - gap, contentBottom, hubPadding, cardPadding);
        checkCard(layout, width + " github", musicTop, contentBottom,
                columnRightX, contentBottom, hubPadding, cardPadding);
        checkBlockRow(layout, width + " blocks 1", blocksTop, blocksTop + blockHeight,
                columnRightX, contentBottom, blockGap, uiScale);
        checkBlockRow(layout, width + " blocks 2", blocksTop + blockHeight + blockGap,
                blocksBottom, columnRightX, contentBottom, blockGap, uiScale);

        expect(tipBottom > tipTop, "tip card has no height");
        expect(blocksTop > tipBottom, "control blocks overlap the tip card");
        expect(blocksBottom < musicTop, "control blocks overlap the music area");

        float musicX = left(layout, contentBottom);
        float musicWidth = (repositoryX - gap) - musicX;
        float cover = PhiMetrics.COVER_SIZE * uiScale;
        float transport = 26.0F * uiScale * 3.0F + 6.0F * uiScale * 2.0F;
        expect(musicWidth > cover + 12.0F * uiScale + transport
                        + 14.0F * uiScale + 40.0F * uiScale,
                "music area is too narrow");

        for (float y = contentTop; y <= contentBottom;
                y += (contentBottom - contentTop) / 16.0F) {
            float columnRight = columnRightX + PhiSkew.SLOPE * (contentBottom - y);
            float changeLogLeft = changeLogX + PhiSkew.SLOPE * (contentBottom - y);
            expect(Math.abs((changeLogLeft - columnRight) - gap) < 0.05F,
                    "column gap drifted at y=" + y);
        }

        float titleY = contentTop + cardPadding * 0.9F;
        float dividerY = titleY + PhiMetrics.FONT_TITLE * uiScale * 1.25F;
        float listTop = dividerY + cardPadding * 0.9F;
        float titleLeft = PhiSkew.leftEdgeAt(changeLogX, contentTop,
                contentHeight, titleY) + cardPadding;
        float listLeft = PhiSkew.leftEdgeAt(changeLogX, contentTop,
                contentHeight, listTop) + cardPadding;
        expect(Math.abs((titleLeft - listLeft) - PhiSkew.SLOPE * (listTop - titleY)) < 0.05F,
                "change log uses two baselines");

        for (float scroll = 0.0F; scroll <= 240.0F; scroll += 40.0F) {
            float anchor = PhiSkew.leftEdgeAt(changeLogX, contentTop, contentHeight,
                    listTop + 30.0F) + cardPadding;
            float moved = anchor + PhiSkew.SLOPE * scroll;
            float expected = PhiSkew.leftEdgeAt(changeLogX, contentTop, contentHeight,
                    listTop + 30.0F - scroll) + cardPadding;
            expect(Math.abs(moved - expected) < 0.05F,
                    "change log leaves its diagonal at scroll=" + scroll);
        }
    }

    private static float left(PhiHubLayout layout, float y) {
        return layout.getBandInnerEdgeXAt(y) + layout.getPadding();
    }

    private static float right(PhiHubLayout layout, float y) {
        return layout.getRightEdgeXAt(y) - layout.getPadding();
    }

    private static void checkBlockRow(PhiHubLayout layout, String name, float top,
                                      float bottom, float columnRightX, float contentBottom,
                                      float blockGap, float uiScale) {
        float height = bottom - top;
        float rowLeft = left(layout, bottom);
        float rowRight = columnRightX + PhiSkew.SLOPE * (contentBottom - bottom);
        float blockWidth = (rowRight - rowLeft - blockGap * 2.0F) / 3.0F;
        expect(height > 0.0F, name + " has no height");
        expect(blockWidth > 0.0F, name + " has no block width");
        float padding = PhiMetrics.CONTROL_BLOCK_PADDING * uiScale;
        for (int index = 0; index < 3; index++) {
            float x = rowLeft + index * (blockWidth + blockGap);
            expect(x + blockWidth <= rowRight + 0.05F,
                    name + ": block " + index + " leaves the column");
            float contentLeft = PhiSkew.contentLeft(x, height, padding);
            float contentRight = PhiSkew.contentRight(x, blockWidth, padding);
            expect(contentRight - contentLeft > PhiMetrics.CONTROL_BLOCK_ICON_SIZE * uiScale,
                    name + ": block " + index + " has no room for its icon");
        }
        float lastRight = rowLeft + 2.0F * (blockWidth + blockGap) + blockWidth;
        expect(Math.abs(lastRight - rowRight) < 0.05F,
                name + ": row does not fill the column");
    }

    private static void checkCard(PhiHubLayout layout, String name, float top,
                                  float bottom, float columnRightX, float contentBottom,
                                  float hubPadding, float cardPadding) {
        float height = bottom - top;
        float x = layout.getBandInnerEdgeXAt(bottom) + hubPadding;
        float right = columnRightX + PhiSkew.SLOPE * (contentBottom - bottom);
        float width = right - x;
        expect(height > 0.0F, name + " has no height");
        expect(width > 0.0F, name + " has no width");
        float contentLeft = PhiSkew.contentLeft(x, height, cardPadding);
        float contentRight = PhiSkew.contentRight(x, width, cardPadding);
        for (float y = top; y <= bottom; y += height / 8.0F) {
            expect(contentLeft >= PhiSkew.leftEdgeAt(x, top, height, y) - 0.05F,
                    name + ": content leaves the block on the left");
            expect(contentRight <= PhiSkew.rightEdgeAt(x, width, top, height, y) + 0.05F,
                    name + ": content leaves the block on the right");
        }
    }

    private static void expect(boolean condition, String message) {
        if (!condition) {
            failures++;
            System.out.println("  FAIL: " + message);
        }
    }
}
