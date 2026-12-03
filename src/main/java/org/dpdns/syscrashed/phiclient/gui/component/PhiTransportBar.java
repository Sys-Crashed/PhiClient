package org.dpdns.syscrashed.phiclient.gui.component;

import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcon;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.layout.SkewedRect;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiIconFeedback;
import org.dpdns.syscrashed.phiclient.gui.util.TimeFormat;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicPlayer;
import org.lwjgl.nanovg.NanoVG;

/**
 * The shared transport bar of the interface
 * (package {@code org.dpdns.syscrashed.phiclient.gui.component}).
 *
 * <p>Two places of the interface show the transport of the music player: the card of the home page
 * and the bottom bar of the music page. Both show the same parts - the album cover, the title and the
 * artist of the current track, the three transport buttons, the progress bar and the two time labels -
 * but they arrange them differently. Instead of keeping two copies of the drawing code, this class
 * owns the shared skeleton and {@link Preset} describes the two arrangements.</p>
 *
 * <p>The presets only describe the layout; the numbers are exactly the ones the two pages used
 * before, so the bar looks the same as it always did:</p>
 * <ul>
 *   <li>{@link Preset#HOME} - the card of the home page: the transport buttons sit at the right edge
 *       of the content column, the number of tracks of the playlist ends the title row, and the texts
 *       use the full font size.</li>
 *   <li>{@link Preset#MUSIC_PAGE} - the bottom bar of the music page: the transport buttons are
 *       centred between the track info and the group of buttons on the right, the texts are slightly
 *       smaller and clipped to a fixed width.</li>
 * </ul>
 *
 * <p>The bar does not own the playback: the current track and the actions come from the
 * {@link Listener}, so the bar works with the shared player of the music manager as well as with the
 * library track that the music page shows.</p>
 */
public final class PhiTransportBar extends PhiComponent {

    /** The two arrangements of the transport bar. */
    public enum Preset {

        /** The card of the home page: the transport buttons sit at the right edge of the column. */
        HOME,

        /** The bottom bar of the music page: the transport buttons are centred in the bar. */
        MUSIC_PAGE
    }

    /** The track information and the actions of the transport bar. */
    public interface Listener {

        /**
         * @return the title of the current track.
         */
        String title();

        /**
         * @return the artist of the current track.
         */
        String artist();

        /**
         * @return the number of tracks of the playlist; 0 hides the counter.
         */
        int trackCount();

        /**
         * Switches to the previous track.
         */
        void onPrevious();

        /**
         * Starts or pauses the playback.
         */
        void onToggle();

        /**
         * Switches to the next track.
         */
        void onNext();

        /**
         * Seeks into the current track.
         *
         * @param ratio the position in the track, from 0 to 1.
         */
        void onSeek(float ratio);
    }

    /** Edge length of a transport button. */
    private static final float TRANSPORT_SIZE = 26.0F;

    /** Horizontal distance between two transport buttons on the home page. */
    private static final float HOME_TRANSPORT_GAP = 6.0F;

    /** Horizontal distance between two transport buttons on the music page. */
    private static final float MUSIC_TRANSPORT_GAP = 8.0F;

    /** Horizontal distance between the cover and the texts. */
    private static final float TEXT_GAP = 12.0F;

    /** Horizontal distance between the texts and the transport buttons on the home page. */
    private static final float HOME_CONTROL_GAP = 14.0F;

    /** The inset of the music page bar. */
    private static final float MUSIC_PADDING = 14.0F;

    /** Horizontal distance between a time label and the progress bar. */
    private static final float TIME_GAP = 10.0F;

    /** The widest the texts of the music page bar become. */
    private static final float MUSIC_TEXT_WIDTH = 150.0F;

    /** The narrowest the texts of the music page bar become. */
    private static final float MUSIC_TEXT_MIN_WIDTH = 20.0F;

    /** The space the music page reserves for the track info next to the cover. */
    private static final float MUSIC_INFO_WIDTH = 120.0F;

    /** The distance between the cover and the right group of the music page bar. */
    private static final float MUSIC_GROUP_GAP = 10.0F;

    private final Preset preset;
    private final float uiScale;
    private final PhiMusicPlayer player;
    private final Listener listener;

    private final PhiIconButton previousButton;
    private final PhiIconButton playButton;
    private final PhiIconButton nextButton;

    private final PhiProgressBar progressBar;

    /** Play / pause icon morph (Cupertino replace + damped spring), driven by the playing state. */
    private final PhiIconFeedback playFeedback = new PhiIconFeedback(PhiIcons.PLAY, PhiIcons.PAUSE, true);

    /** Adapts the feedback animator to the icon slot of the play button. */
    private final PhiIcon playIcon = new PhiIcon() {
        @Override
        public void draw(NanoVGManager nvg, float centerX, float centerY, float size, int color) {
            PhiTransportBar.this.playFeedback.draw(nvg, centerX, centerY, size, color);
        }
    };

    /**
     * @param x            the left x of the bounding box.
     * @param y            the top y of the bounding box.
     * @param width        the width of the bounding box.
     * @param height       the height of the bounding box.
     * @param uiScale      the design scale factor of the interface.
     * @param preset       the arrangement of the bar.
     * @param player       the playback engine.
     * @param listener     the track information and the actions.
     * @param groupLeft    the left edge of the group of buttons on the right of the bar; only the
     *                     music page uses it (it centres the transport buttons), the home page
     *                     places them at the right edge and ignores it.
     */
    public PhiTransportBar(float x, float y, float width, float height, float uiScale, Preset preset,
            PhiMusicPlayer player, Listener listener, float groupLeft) {
        super(x, y, width, height);

        this.preset = preset;
        this.uiScale = uiScale;
        this.player = player;
        this.listener = listener;

        float s = uiScale;
        float padding = padding(s);
        float contentLeft = PhiSkew.contentLeft(x, height, padding);
        float contentRight = PhiSkew.contentRight(x, width, padding);

        float coverSize = coverSize(s, padding);
        float coverY = y + (preset == Preset.HOME ? padding * 0.9F : padding * 0.6F);

        float transportSize = TRANSPORT_SIZE * s;
        float transportGap = (preset == Preset.HOME ? HOME_TRANSPORT_GAP : MUSIC_TRANSPORT_GAP) * s;
        float transportWidth = transportSize * 3.0F + transportGap * 2.0F;

        float transportX;
        if (preset == Preset.HOME) {
            transportX = contentRight - transportWidth;
        } else {
            // The transport buttons are centred between the track info and the group of buttons on
            // the right, but they never move into the track info.
            float infoRight = contentLeft + PhiMetrics.COVER_SIZE * s + TEXT_GAP * s + MUSIC_INFO_WIDTH * s;
            transportX = Math.max(infoRight, (infoRight + groupLeft - transportWidth) * 0.5F);
        }

        float transportY = preset == Preset.HOME
                ? coverY + (coverSize - transportSize) * 0.5F
                : coverY;

        this.previousButton = new PhiIconButton(transportX, transportY, transportSize, transportSize,
                s, PhiIcons.PREVIOUS);
        this.playButton = new PhiIconButton(transportX + transportSize + transportGap, transportY,
                transportSize, transportSize, s, this.playIcon);
        this.nextButton = new PhiIconButton(transportX + (transportSize + transportGap) * 2.0F, transportY,
                transportSize, transportSize, s, PhiIcons.NEXT);

        this.previousButton.setAction(new PhiIconButton.Action() {
            @Override
            public void onClicked() {
                PhiTransportBar.this.listener.onPrevious();
            }
        });
        this.playButton.setAction(new PhiIconButton.Action() {
            @Override
            public void onClicked() {
                PhiTransportBar.this.listener.onToggle();
            }
        });
        this.nextButton.setAction(new PhiIconButton.Action() {
            @Override
            public void onClicked() {
                PhiTransportBar.this.listener.onNext();
            }
        });

        // The progress bar runs between the two time labels at the bottom of the bar.
        float barHeight = PhiMetrics.PROGRESS_BAR_HEIGHT * s;
        float barY = y + height - padding - barHeight;

        this.progressBar = new PhiProgressBar(contentLeft, barY, contentRight - contentLeft, barHeight, s);
        this.progressBar.setSeekListener(new PhiProgressBar.SeekListener() {
            @Override
            public void onSeek(float ratio) {
                PhiTransportBar.this.listener.onSeek(ratio);
            }
        });
    }

    /**
     * @return the button that switches to the previous track.
     */
    public PhiIconButton previousButton() {
        return this.previousButton;
    }

    /**
     * @return the button that starts and pauses the playback.
     */
    public PhiIconButton playButton() {
        return this.playButton;
    }

    /**
     * @return the button that switches to the next track.
     */
    public PhiIconButton nextButton() {
        return this.nextButton;
    }

    /**
     * @return the progress bar of the transport.
     */
    public PhiProgressBar progressBar() {
        return this.progressBar;
    }

    /**
     * Draws the content of the bar: the cover, the texts, the time labels and the state of the
     * widgets. The transport buttons are drawn separately (they are components of the page).
     *
     * @param nvg the NanoVG drawing context.
     */
    public void drawContent(NanoVGManager nvg) {
        float s = this.uiScale;
        float radius = PhiMetrics.CORNER_RADIUS * s;
        float padding = padding(s);

        float titleScale = this.preset == Preset.HOME ? 1.0F : 0.92F;
        float titleSize = PhiMetrics.FONT_TITLE * s * titleScale;
        float bodySize = PhiMetrics.FONT_BODY * s * titleScale;
        float timeSize = this.preset == Preset.HOME ? bodySize * 0.9F : bodySize * 0.95F;

        // The one content column of the bar.
        SkewedRect content = new SkewedRect(this.x, this.y, this.width, this.height, padding);
        float contentLeft = content.contentLeft();
        float contentRight = content.contentRight();

        // Album cover.
        float coverSize = coverSize(s, padding);
        float coverY = this.y + (this.preset == Preset.HOME ? padding * 0.9F : padding * 0.6F);

        nvg.drawRoundedRect(contentLeft, coverY, coverSize, coverSize, radius * 0.6F, PhiTheme.level3());
        PhiIcons.MUSIC.draw(nvg, contentLeft + coverSize * 0.5F, coverY + coverSize * 0.5F,
                coverSize * 0.5F, PhiTheme.accent());

        // The column of the texts ends in front of the transport buttons, so the texts can never run
        // into them.
        float transportSize = TRANSPORT_SIZE * s;
        float transportGap = (this.preset == Preset.HOME ? HOME_TRANSPORT_GAP : MUSIC_TRANSPORT_GAP) * s;
        float transportWidth = transportSize * 3.0F + transportGap * 2.0F;

        float textX = contentLeft + coverSize + TEXT_GAP * s;
        float textWidth;
        float counterRight = 0.0F;

        if (this.preset == Preset.HOME) {
            float textRight = contentRight - transportWidth - HOME_CONTROL_GAP * s;
            textWidth = Math.max(0.0F, textRight - textX);
            counterRight = textRight;
        } else {
            textWidth = Math.max(MUSIC_TEXT_MIN_WIDTH * s,
                    Math.min(MUSIC_TEXT_WIDTH * s, this.playButton.getX() - textX - MUSIC_GROUP_GAP * s));
        }

        // The number of tracks ends the title row of the home page; the music page has no counter.
        String counter = this.preset == Preset.HOME
                ? PhiI18n.tr("music.tracks", this.listener.trackCount())
                : null;
        float counterWidth = counter == null ? 0.0F : nvg.textWidth(counter, bodySize, Fonts.REGULAR);

        float titleY = this.preset == Preset.HOME
                ? coverY + titleSize * 0.1F
                : coverY + 2.0F * s;
        float artistY = this.preset == Preset.HOME
                ? titleY + titleSize * 1.25F
                : coverY + titleSize * 1.30F;

        // On the home page the number of tracks ends the title row, so the title is shortened by it.
        float titleWidth = this.preset == Preset.HOME
                ? Math.max(0.0F, textWidth - counterWidth - bodySize)
                : textWidth;

        FittedText.draw(nvg, this.listener.title(), textX, titleY, titleWidth,
                PhiTheme.textPrimary(), titleSize, Fonts.REGULAR);
        FittedText.draw(nvg, this.listener.artist(), textX, artistY, textWidth,
                PhiTheme.textSecondary(), bodySize, Fonts.REGULAR);

        if (counter != null) {
            nvg.drawTextAligned(counter, counterRight, titleY,
                    NanoVG.NVG_ALIGN_RIGHT | NanoVG.NVG_ALIGN_TOP,
                    PhiTheme.textSecondary(), bodySize, Fonts.REGULAR);
        }

        // Progress + time labels. While a seek is pending the bar keeps showing the requested
        // position, so the time label has to show the same position - otherwise the bar and the
        // clock disagree.
        float pendingSeek = this.player.getPendingSeekRatio();
        this.progressBar.setHeldRatio(pendingSeek);
        this.progressBar.setProgress(this.player.getProgress());
        this.playFeedback.setStateTarget(this.player.isPlaying() ? 1.0F : 0.0F);
        this.playButton.setHighlighted(this.player.isPlaying());

        // Both labels get the same slot, so the bar does not move while the track plays.
        float timeSlot = nvg.textWidth("00:00", timeSize, Fonts.REGULAR);
        float timeGap = TIME_GAP * s;

        float barHeight = PhiMetrics.PROGRESS_BAR_HEIGHT * s;
        float barY = this.y + this.height - padding - barHeight;

        float barX = contentLeft + timeSlot + timeGap;
        float barRight = contentRight - timeSlot - timeGap;

        this.progressBar.setX(barX);
        this.progressBar.setY(barY);
        this.progressBar.setWidth(this.preset == Preset.HOME
                ? Math.max(1.0F, barRight - barX)
                : Math.max(10.0F, contentRight - contentLeft - (timeSlot + timeGap) * 2.0F));
        this.progressBar.setHeight(barHeight);

        float timeY = barY - (timeSize - barHeight) * 0.5F;
        if (this.preset == Preset.HOME) {
            timeY -= timeSize * 0.08F;
        }

        float duration = this.player.getDurationSeconds();
        float position = this.player.getPositionSeconds();
        if (pendingSeek >= 0.0F) {
            position = pendingSeek * duration;
        }

        nvg.drawTextAligned(TimeFormat.format(position), contentLeft + timeSlot, timeY,
                NanoVG.NVG_ALIGN_RIGHT | NanoVG.NVG_ALIGN_TOP,
                PhiTheme.textSecondary(), timeSize, Fonts.REGULAR);

        nvg.drawText(TimeFormat.format(duration), contentRight - timeSlot, timeY,
                PhiTheme.textSecondary(), timeSize, Fonts.REGULAR);
    }

    /**
     * Draws the three transport buttons.
     *
     * @param nvg          the NanoVG drawing context.
     * @param mouseX       the mouse x.
     * @param mouseY       the mouse y.
     * @param partialTicks the partial ticks of the frame.
     */
    public void drawButtons(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        this.previousButton.draw(nvg, mouseX, mouseY, partialTicks);
        this.playButton.draw(nvg, mouseX, mouseY, partialTicks);
        this.nextButton.draw(nvg, mouseX, mouseY, partialTicks);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        this.progressBar.mouseClicked(mouseX, mouseY, mouseButton);
        this.previousButton.mouseClicked(mouseX, mouseY, mouseButton);
        this.playButton.mouseClicked(mouseX, mouseY, mouseButton);
        this.nextButton.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        this.progressBar.mouseReleased(mouseX, mouseY, mouseButton);
        super.mouseReleased(mouseX, mouseY, mouseButton);
    }

    /**
     * @param s the design scale factor of the interface.
     * @return the inset between the bar and its content.
     */
    private float padding(float s) {
        return this.preset == Preset.HOME ? PhiMetrics.CARD_PADDING * s : MUSIC_PADDING * s;
    }

    /**
     * @param s       the design scale factor of the interface.
     * @param padding the inset between the bar and its content.
     * @return the edge length of the album cover.
     */
    private float coverSize(float s, float padding) {
        return this.preset == Preset.HOME
                ? Math.min(PhiMetrics.COVER_SIZE * s, this.height - padding * 2.0F)
                : PhiMetrics.COVER_SIZE * s;
    }
}
