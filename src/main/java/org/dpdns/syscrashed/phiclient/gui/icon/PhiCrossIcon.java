package org.dpdns.syscrashed.phiclient.gui.icon;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;

/**
 * A vector cross used for disabled, close and remove states
 * (package {@code org.dpdns.syscrashed.phiclient.gui.icon}).
 *
 * <p>The icon is drawn as two crossing strokes, so it stays crisp at every GUI scale and uses the
 * caller's ARGB state color.</p>
 */
public final class PhiCrossIcon implements PhiIcon {

    @Override
    public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
        if (size <= 0.0F) {
            return;
        }

        float half = size * 0.5F;
        float lineWidth = nvg.resolveStrokeWidth(size * 0.11F);
        nvg.drawLine(centerX - half, centerY - half,
                centerX + half, centerY + half, color, lineWidth);
        nvg.drawLine(centerX - half, centerY + half,
                centerX + half, centerY - half, color, lineWidth);
    }
}
