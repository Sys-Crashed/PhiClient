package org.dpdns.syscrashed.phiclient.gui.icon;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;

/**
 * The standard icons used by the PhiClient interface
 * (package {@code org.dpdns.syscrashed.phiclient.gui.icon}).
 *
 * <p>Most standard interface icons are exported from SoarClient v7's icon font and SoarClient v8's
 * Material Symbols Rounded font; the Modules category, Cosmetics category and None icon, Motion Blur
 * and Old Animations use dedicated normalized line-round SVG assets. All live under
 * {@code /assets/phiclient/images/icon-*.svg} and render
 * through the existing {@link PhiSvgIcon} rasterizer, so the whole interface uses one proven SVG
 * pipeline. The GitHub and offline-account marks keep their dedicated SVG drawing.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #draw(NanoVGManager, float, float, float, int)} - renders the icon.</li>
 * </ul>
 */
public enum PhiIcons implements PhiIcon {

    /** Home - Soar {@code Icon.HOME}. */
    HOME("icon-home.svg"),

    /** Modules category and browser fallback - the dedicated puzzle icon. */
    MODULES("icon-modules.svg"),

    /** Cosmetics category and headphone card - normalized headphones line icon. */
    COSMETICS("icon-cosmetics.svg"),

    /** No cosmetic selection - normalized ban line icon. */
    COSMETICS_NONE("icon-cosmetics-none.svg"),

    /** Music - Soar {@code Icon.MUSIC}. */
    MUSIC("icon-music.svg"),

    /** Settings - Soar {@code Icon.SETTINGS}. */
    SETTINGS("icon-settings.svg"),

    /** Module settings - Soar {@code Icon.SETTINGS}, used by SoarClient's module settings action. */
    MORE_SETTINGS("icon-settings.svg"),

    /** Reset - Soar {@code Icon.REFRESH}, used by SoarClient's module reset action. */
    RESET("icon-refresh.svg"),

    /** HUD - Soar {@code Icon.LAYOUT}, used for SoarClient's HUD editor entry. */
    HUD("icon-hud.svg"),

    /** FPS module - SoarClient v8.0 {@code Icon.MONITOR} in Material Symbols Rounded. */
    GAUGE("icon-fps.svg"),

    /**
     * CPS module - SoarClient v8.0's Material Symbols Rounded {@code Icon.LEFT_CLICK}. Soar v8.0
     * has no CPS module of its own, so this is the closest click-counting glyph from the same set.
     */
    MOUSE("icon-cps.svg"),

    /** Fullbright module - SoarClient v8.0 {@code Icon.LIGHTBULB} in Material Symbols Rounded. */
    SUN("icon-fullbright.svg"),

    /** KeyStroke module - SoarClient v8.0 {@code Icon.KEYBOARD} in Material Symbols Rounded. */
    KEYBOARD("icon-keystroke.svg"),

    /** Armor Status module - Soar {@code Icon.SHIELD}. */
    ARMOR("icon-armor.svg"),

    /** Server IP module - Soar {@code Icon.SERVER}. */
    SERVER("icon-server.svg"),

    /** Ping module - Soar {@code Icon.BAR_CHERT}. */
    PING("icon-ping.svg"),

    /** Old Animations module - the dedicated crossed-swords icon. */
    OLD_ANIMATIONS("icon-old-animations.svg"),

    /** Motion Blur module - the dedicated motion-trails icon. */
    MOTION_BLUR("icon-motion-blur.svg"),

    /** Zoom module - exported Material Symbols Rounded {@code Icon.ZOOM_IN} glyph. */
    ZOOM("icon-zoom.svg"),

    /** Back - Soar {@code Icon.BACK}. */
    BACK("icon-back.svg"),

    /** Previous track - Soar {@code Icon.BACK}, used as the previous transport control by SoarClient. */
    PREVIOUS("icon-back.svg"),

    /** Play - Soar {@code Icon.PLAY}. */
    PLAY("icon-play.svg"),

    /** Pause - Soar {@code Icon.PAUSE}. */
    PAUSE("icon-pause.svg"),

    /** Next track - Soar {@code Icon.FORWARD}, used as the next transport control by SoarClient. */
    NEXT("icon-next.svg"),

    /**
     * Right arrow - Material Symbols Rounded {@code ARROW_FORWARD}, used between semantic diff
     * values in the Profile apply dialog.
     */
    ARROW_RIGHT("icon-arrow-right.svg"),

    /** Theme / contrast - Soar {@code Icon.MOON}. */
    CONTRAST("icon-contrast.svg"),

    /** Language settings - the dedicated languages icon. */
    LANGUAGE("icon-language.svg"),

    /**
     * GitHub - the official mark of the repository (octicons, MIT license). It is not part of the
     * icon font, so the SVG is rasterized once and tinted with the color of the state.
     */
    GITHUB(null) {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            int image = nvg.getSvgImage(GITHUB_MARK, size, color);

            if (image == 0) {
                return;
            }

            nvg.drawImage(image, centerX - size * 0.5F, centerY - size * 0.5F, size, size, 1.0F);
        }
    },

    /** Favorite - Soar {@code Icon.STAR} (the track is not favorited yet). */
    FAVORITE("icon-favorite.svg"),

    /** Favorite - Soar {@code Icon.STAR_FILL} (the track is favorited). */
    FAVORITE_FILLED("icon-favorite-filled.svg"),

    /**
     * Shuffle - the closest SoarClient reference glyph ({@code Icon.MORE_HORIZONTAL}). The reference
     * font has no dedicated shuffle glyph, so no new icon was designed for this pass.
     */
    SHUFFLE("icon-shuffle.svg"),

    /** Sequential loop - Soar {@code Icon.REFRESH}. */
    REPEAT("icon-refresh.svg"),

    /**
     * Single loop - shares Soar {@code Icon.REFRESH} with {@link #REPEAT} until a dedicated glyph is
     * available; the highlighted state still distinguishes the non-default mode.
     */
    REPEAT_ONE("icon-refresh.svg"),

    /** Volume - Soar {@code Icon.VOLUME}. */
    VOLUME("icon-volume.svg"),

    /** Plus - Soar {@code Icon.PLUS}. */
    PLUS("icon-plus.svg"),

    /** Search - Soar {@code Icon.SEARCH}. */
    SEARCH("icon-search.svg"),

    /** Folder - Soar {@code Icon.FOLDER}. */
    FOLDER("icon-folder.svg"),

    /** Playlist - Soar {@code Icon.LIST}. */
    PLAYLIST("icon-playlist.svg"),

    /** Delete - Soar {@code Icon.TRASH}. */
    DELETE("icon-delete.svg"),

    /** Play a playlist - Soar {@code Icon.PLAY}. */
    PLAY_LIST("icon-play.svg"),

    /** Edit - Soar {@code Icon.PENCIL}. */
    EDIT("icon-edit.svg"),

    /** Picture - Soar {@code Icon.IMAGE}. */
    PICTURE("icon-picture.svg"),

    /**
     * Offline account - a cloud with a diagonal bar through it. It is not part of the icon font, so
     * the Fluent SVG mark is rasterized once per size and color and tinted with the state color.
     */
    OFFLINE(null) {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            int image = nvg.getSvgImage(CLOUD_OFFLINE, size, color);

            if (image == 0) {
                return;
            }

            float opacity = ((color >>> 24) & 0xFF) / 255.0F;

            // The shapes of the mark are a square of 18 of the 24 pixels of the view box, so the
            // whole texture carries an eighth of the requested size as padding on every edge. Only
            // that square is drawn, and at the edge the shapes have when the whole texture is
            // drawn: the mark keeps the weight it has next to the other icons, but it is centred by
            // the square of its shapes instead of by the padding of the resource.
            float drawn = size * CLOUD_OFFLINE_CONTENT;

            // The shapes of the resource sit a little above the middle of the square they occupy,
            // so the mark is drawn slightly lower. The offset follows the requested size, which
            // keeps the mark centred in a row of the account panel and in the entry of the title
            // screen at the same time.
            float top = centerY - drawn * 0.5F + size * CLOUD_OFFLINE_OPTICAL_OFFSET;

            // Region and texture coordinates share normalized 0..1 units; drawImageRegion uses
            // their ratios, so no fixed 2x texture size needs to be assumed here.
            nvg.drawImageRegion(image, centerX - drawn * 0.5F, top, drawn, drawn, 0.0F,
                    CLOUD_OFFLINE_PADDING, CLOUD_OFFLINE_PADDING,
                    CLOUD_OFFLINE_CONTENT, CLOUD_OFFLINE_CONTENT,
                    1.0F, 1.0F, opacity);
        }
    };

    /** The official logo of GitHub (octicons, MIT license). */
    String GITHUB_MARK = "/assets/phiclient/images/github-mark.svg";

    /** The Fluent mark of an offline account: a cloud with a bar through it. */
    String CLOUD_OFFLINE = "/assets/phiclient/images/cloud-offline.svg";

    /** The left and top padding of the shapes of the offline mark in its 24 pixel view box. */
    float CLOUD_OFFLINE_PADDING = 3.0F / 24.0F;

    /** The edge of the square that holds the shapes of the offline mark in its view box. */
    float CLOUD_OFFLINE_CONTENT = 18.0F / 24.0F;

    /**
     * How far the shapes of the offline mark sit above the middle of their square, as a fraction of
     * the requested size. The mark is drawn lower by that amount so it reads as centred.
     */
    float CLOUD_OFFLINE_OPTICAL_OFFSET = 1.0F / 14.0F;

    private final PhiSvgIcon glyph;
    private final String resourcePath;

    PhiIcons(String resourceName) {
        this.resourcePath = resourceName != null
                ? "/assets/phiclient/images/" + resourceName : null;
        this.glyph = this.resourcePath != null ? new PhiSvgIcon(this.resourcePath) : null;
    }

    /**
     * Resolves a bundled SVG path to its shared enum icon when one exists. Matching the path
     * returns the same icon instance used by the navigation bar, so the card artwork and navigation
     * entry always share geometry, stroke weight and NanoVG raster cache entries.
     *
     * @param resourcePath absolute class-path SVG resource.
     * @return the registered icon, a generic SVG icon for an unregistered path, or {@code null}
     *         when the path is {@code null}.
     */
    public static PhiIcon iconForResource(String resourcePath) {
        if (resourcePath == null) {
            return null;
        }
        for (PhiIcons icon : values()) {
            if (resourcePath.equals(icon.resourcePath)) {
                return icon;
            }
        }
        return new PhiSvgIcon(resourcePath);
    }

    /**
     * Draws the icon centered on the requested point. SVG-backed icons fill their parsed vector
     * path; resource-backed brand marks override this method.
     *
     * @param nvg     the NanoVG drawing context.
     * @param centerX the horizontal center of the icon.
     * @param centerY the vertical center of the icon.
     * @param size    the edge length of the square icon box.
     * @param color   the ARGB color to draw the icon with.
     */
    @Override
    public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
        if (this.glyph != null) {
            this.glyph.draw(nvg, centerX, centerY, size, color);
        }
    }
}
