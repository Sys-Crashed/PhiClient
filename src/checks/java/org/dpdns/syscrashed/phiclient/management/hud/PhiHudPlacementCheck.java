package org.dpdns.syscrashed.phiclient.management.hud;

/**
 * Dependency-free geometry checks for HUD anchor gravity (package
 * {@code org.dpdns.syscrashed.phiclient.management.hud}).
 */
public final class PhiHudPlacementCheck {

    private PhiHudPlacementCheck() {
    }

    /**
     * @return true when right/top gravity keeps those edges fixed while content width grows.
     */
    public static boolean rightTopEdgesStayPinned() {
        PhiHudPlacement placement = new PhiHudPlacement(PhiHudAnchorX.CENTER,
                PhiHudAnchorY.CENTER, 0.5F, 0.5F)
                .withAnchor(PhiHudAnchorX.RIGHT, PhiHudAnchorY.TOP, 0.96F, 0.16F);
        PhiHudPlacement.Layout small = placement.layout(1000.0F, 500.0F, 80.0F, 20.0F, 1.0F);
        PhiHudPlacement.Layout large = placement.layout(1000.0F, 500.0F, 140.0F, 20.0F, 1.0F);
        return near(small.getX() + small.getWidth(), 960.0F)
                && near(large.getX() + large.getWidth(), 960.0F)
                && near(small.getY(), 80.0F)
                && near(large.getY(), 80.0F);
    }

    /**
     * @return true when left/bottom gravity keeps those edges fixed while content height grows.
     */
    public static boolean leftBottomEdgesStayPinned() {
        PhiHudPlacement placement = new PhiHudPlacement(PhiHudAnchorX.CENTER,
                PhiHudAnchorY.CENTER, 0.5F, 0.5F)
                .withAnchor(PhiHudAnchorX.LEFT, PhiHudAnchorY.BOTTOM, 0.10F, 0.90F);
        PhiHudPlacement.Layout small = placement.layout(1000.0F, 500.0F, 80.0F, 20.0F, 1.0F);
        PhiHudPlacement.Layout large = placement.layout(1000.0F, 500.0F, 80.0F, 60.0F, 1.0F);
        return near(small.getX(), 100.0F)
                && near(large.getX(), 100.0F)
                && near(small.getY() + small.getHeight(), 450.0F)
                && near(large.getY() + large.getHeight(), 450.0F);
    }

    /**
     * @return true when centered gravity keeps the geometric center fixed while size changes.
     */
    public static boolean centeredEdgesRemainBalanced() {
        PhiHudPlacement placement = new PhiHudPlacement(PhiHudAnchorX.CENTER,
                PhiHudAnchorY.CENTER, 0.50F, 0.50F);
        PhiHudPlacement.Layout small = placement.layout(1000.0F, 500.0F, 80.0F, 20.0F, 1.0F);
        PhiHudPlacement.Layout large = placement.layout(1000.0F, 500.0F, 140.0F, 40.0F, 1.0F);
        return near(small.getX() + small.getWidth() * 0.5F, 500.0F)
                && near(large.getX() + large.getWidth() * 0.5F, 500.0F)
                && near(small.getY() + small.getHeight() * 0.5F, 250.0F)
                && near(large.getY() + large.getHeight() * 0.5F, 250.0F);
    }

    /**
     * @return true when scaling from a right/top anchor keeps the right and top edges fixed.
     */
    public static boolean scalingKeepsAnchoredEdgesFixed() {
        PhiHudPlacement placement = new PhiHudPlacement(PhiHudAnchorX.CENTER,
                PhiHudAnchorY.CENTER, 0.5F, 0.5F)
                .withAnchor(PhiHudAnchorX.RIGHT, PhiHudAnchorY.TOP, 0.96F, 0.16F);
        PhiHudPlacement.Layout normal = placement.layout(1000.0F, 500.0F, 80.0F, 20.0F, 1.0F);
        PhiHudPlacement.Layout scaled = placement.withScale(2.0F)
                .layout(1000.0F, 500.0F, 80.0F, 20.0F, 1.0F);
        return near(normal.getX() + normal.getWidth(), 960.0F)
                && near(scaled.getX() + scaled.getWidth(), 960.0F)
                && near(normal.getY(), 80.0F)
                && near(scaled.getY(), 80.0F);
    }

    /**
     * @return true when oversized content clamps to the viewport's left boundary.
     */
    public static boolean oversizedHudClampsInsideViewport() {
        PhiHudPlacement placement = new PhiHudPlacement(PhiHudAnchorX.CENTER,
                PhiHudAnchorY.CENTER, 0.5F, 0.5F)
                .withAnchor(PhiHudAnchorX.RIGHT, PhiHudAnchorY.TOP, 1.0F, 0.0F);
        PhiHudPlacement.Layout layout = placement.layout(100.0F, 100.0F, 140.0F, 20.0F, 1.0F);
        return near(layout.getX(), 0.0F) && near(layout.getY(), 0.0F);
    }

    private static boolean near(float actual, float expected) {
        return Math.abs(actual - expected) < 0.0001F;
    }
}
