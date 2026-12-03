package org.dpdns.syscrashed.phiclient.gui.screen.category.music;

import org.dpdns.syscrashed.phiclient.gui.component.PhiIconButton;
import org.dpdns.syscrashed.phiclient.gui.component.PhiSongCard;
import org.dpdns.syscrashed.phiclient.gui.component.PhiTransportBar;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiTooltip;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicManager;
import org.dpdns.syscrashed.phiclient.management.music.PlayMode;
import org.lwjgl.nanovg.NanoVG;

/**
 * The drawing of the music page
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.music}).
 *
 * <p>The renderer draws the parts of the page that are not widgets: the panel of the control bar,
 * the headline, the empty state of the list and the tooltip of the hovered song. The widgets
 * themselves are components and are drawn by the base class of the page.</p>
 *
 * <p>Every number it uses comes from the {@link MusicLayout} of the page, so the drawn content and
 * the widgets always share one geometry.</p>
 */
public final class MusicRenderer {

    /** The music facade. */
    private final PhiMusicManager manager;

    /** The geometry of the page. */
    private final MusicLayout geometry;

    /** The state of the song list (the rows the tooltip reads). */
    private final MusicStateMapper stateMapper;

    /** The tooltip of the hovered song (the row itself truncates the title). */
    private final PhiTooltip songTooltip = new PhiTooltip();

    /** The anchor of the song tooltip (it keeps its place while it fades out). */
    private float tooltipAnchorX;
    private float tooltipAnchorY;

    /** The design scale factor of the interface. */
    private float uiScale = 1.0F;

    /**
     * @param manager     the music facade.
     * @param geometry    the geometry of the page.
     * @param stateMapper the state of the song list.
     */
    public MusicRenderer(PhiMusicManager manager, MusicLayout geometry, MusicStateMapper stateMapper) {
        this.manager = manager;
        this.geometry = geometry;
        this.stateMapper = stateMapper;
    }

    /**
     * @param uiScale the design scale factor of the interface.
     */
    public void setUiScale(float uiScale) {
        this.uiScale = uiScale;
    }

    /**
     * Draws the panel of the control bar and the headline. Both are drawn BEFORE the components, so
     * the transport buttons and the sliders land on top of the panel instead of being covered by it.
     *
     * @param nvg   the NanoVG drawing context.
     * @param title the headline of the page.
     */
    public void drawFrame(NanoVGManager nvg, String title) {
        nvg.drawSkewRect(this.geometry.barX(), this.geometry.barY(), this.geometry.barWidth(),
                this.geometry.barHeight(), PhiMetrics.CORNER_RADIUS * this.uiScale, PhiTheme.level2());

        // Headline, measured at the bottom of its own row (never at the bottom of the page).
        nvg.drawText(title, this.geometry.titleX(), this.geometry.titleY(),
                PhiTheme.textPrimary(), this.geometry.titleSize(), Fonts.REGULAR);
    }

    /**
     * Draws the empty state of the list, centered on the content band: the mid point between its two
     * slanted edges at the vertical centre of the viewport. (The bounding box of the list is not the
     * band - the band leans to the left towards the bottom.)
     *
     * @param nvg    the NanoVG drawing context.
     * @param layout the current geometry of the hub.
     */
    public void drawEmptyState(NanoVGManager nvg, PhiHubLayout layout) {
        if (!this.stateMapper.isEmpty()) {
            return;
        }

        String empty = this.manager.getTracks().isEmpty()
                ? PhiI18n.get("music.empty") : PhiI18n.get("music.search.empty");
        float textSize = PhiMetrics.FONT_BODY * this.uiScale;
        float midY = this.geometry.listTop() + this.geometry.listHeight() * 0.5F;
        float centerX = (layout.getBandInnerEdgeXAt(midY) + layout.getRightEdgeXAt(midY)) * 0.5F;
        nvg.drawTextAligned(empty, centerX, midY,
                NanoVG.NVG_ALIGN_CENTER | NanoVG.NVG_ALIGN_MIDDLE,
                PhiTheme.textSecondary(), textSize, Fonts.REGULAR);
    }

    /**
     * Draws the tooltip of the hovered song: the row truncates a long title, the tooltip shows it
     * in full. The tooltip clamps itself against the game window, so it never leaves the screen.
     *
     * @param nvg          the NanoVG drawing context.
     * @param layout       the current geometry of the hub.
     * @param partialTicks the partial ticks of the frame.
     * @param blocked      true while a modal layer covers the page (the tooltip stays hidden then).
     */
    public void drawSongTooltip(NanoVGManager nvg, PhiHubLayout layout, float partialTicks, boolean blocked) {
        float deltaMs = partialTicks * 50.0F;
        PhiSongCard hovered = null;

        if (!blocked) {
            for (PhiSongCard card : this.stateMapper.cards()) {
                if (card.isHovered()) {
                    hovered = card;
                    break;
                }
            }
        }

        if (hovered != null) {
            String artist = hovered.getTrack().getArtist() != null
                    ? hovered.getTrack().getArtist() : PhiI18n.get("music.local");
            this.tooltipAnchorX = hovered.getX() + hovered.getWidth() * 0.5F;
            this.tooltipAnchorY = hovered.getY() + hovered.getHeight() * 0.5F;
            this.songTooltip.update(hovered.getTrack().getTitle() + " - " + artist, true, deltaMs);
        } else {
            this.songTooltip.update("", false, deltaMs);
        }

        if (this.songTooltip.isVisible()) {
            this.songTooltip.draw(nvg, this.tooltipAnchorX, this.tooltipAnchorY,
                    layout.getDisplayWidth(), layout.getDisplayHeight(), this.uiScale);
        }
    }

    /**
     * Draws the content of the bottom control bar: the current track and the times. The panel
     * itself is drawn earlier (before the components), the buttons are components.
     *
     * @param nvg          the NanoVG drawing context.
     * @param transportBar the transport bar of the page.
     * @param modeButton   the button that shows the repeat mode.
     * @param playMode     the repeat mode of the player.
     */
    public void drawControlBar(NanoVGManager nvg, PhiTransportBar transportBar, PhiIconButton modeButton,
                               PlayMode playMode) {
        // The mode button shows the play mode of the player.
        modeButton.setIcon(modeIcon(playMode));
        modeButton.setHighlighted(playMode != PlayMode.SEQUENTIAL_LOOP);

        // The cover, the texts, the time labels and the state of the widgets. The transport
        // buttons are components and are drawn by the base class of the page.
        transportBar.drawContent(nvg);
    }

    /**
     * @param mode a repeat mode.
     * @return the icon of the mode button.
     */
    private static PhiIcons modeIcon(PlayMode mode) {
        switch (mode) {
            case PSEUDO_RANDOM:
                return PhiIcons.SHUFFLE;
            case SINGLE_LOOP:
                return PhiIcons.REPEAT_ONE;
            case SEQUENTIAL_LOOP:
            default:
                return PhiIcons.REPEAT;
        }
    }
}
