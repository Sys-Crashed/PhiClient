package org.dpdns.syscrashed.phiclient.gui.component;

import java.io.File;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccount;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccountManager;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccountSkinCache;

/**
 * Shared renderer for one Microsoft account skin head (package
 * {@code org.dpdns.syscrashed.phiclient.gui.component}).
 *
 * <p>The cache holds a smooth 144x144 head whose 128x128 base face is surrounded by the inflated
 * outer layer. The account-row and IAC slots keep a 14-pixel footprint while the complete head
 * silhouette renders at 14 pixels, leaving a subtle inset around the 12.4-pixel base face.</p>
 */
public final class PhiAccountHeadRenderer {

    /** Edge length of the account-row and IAC icon slot. */
    public static final int SIZE = 14;

    private static final float OUTER_SIZE = 14.0F;
    private static final int SOURCE_SIZE = PhiAccountSkinCache.HEAD_IMAGE_SIZE;

    private PhiAccountHeadRenderer() {
    }

    /**
     * Draws one cached skin head, or a quiet rounded placeholder while it is unavailable.
     *
     * @param nvg     drawing context.
     * @param manager account manager owning the skin cache.
     * @param account Microsoft account.
     * @param x       left edge.
     * @param y       top edge.
     * @param radius  corner radius.
     * @param alpha   opacity.
     */
    public static void draw(NanoVGManager nvg, PhiAccountManager manager, PhiAccount account,
                            float x, float y, float radius, float alpha) {
        File cached = manager != null ? manager.skinHeadFile(account) : null;
        if (cached != null) {
            int image = nvg.getFileImage(cached, SOURCE_SIZE);
            if (image != 0) {
                boolean roundedSkin = manager.isSkinHeadRounded(account);
                float outerInset = (SIZE - OUTER_SIZE) * 0.5F;
                nvg.drawImageRegion(image, x + outerInset, y + outerInset,
                        OUTER_SIZE, OUTER_SIZE,
                        roundedSkin ? radius + 1.0F : 0.0F,
                        0.0F, 0.0F, SOURCE_SIZE, SOURCE_SIZE,
                        SOURCE_SIZE, SOURCE_SIZE, alpha);
                return;
            }
        }

        nvg.drawRoundedRect(x, y, SIZE, SIZE, radius,
                PhiTheme.withAlpha(PhiTheme.level4(), alpha));
    }
}
