package org.dpdns.syscrashed.phiclient.management.module.impl;

import java.util.ArrayDeque;
import java.util.Deque;

import org.dpdns.syscrashed.phiclient.management.event.EventTarget;
import org.dpdns.syscrashed.phiclient.management.event.impl.EventMousePress;
import org.dpdns.syscrashed.phiclient.management.module.PhiModule;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiBooleanSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting;

import net.minecraft.client.Minecraft;

/**
 * Built-in CPS display module definition (package
 * {@code org.dpdns.syscrashed.phiclient.management.module.impl}).
 *
 * <p>Each mouse button owns a bounded queue of monotonic press timestamps. Querying the count
 * expires timestamps from the one-second sliding window, so no background thread or tick cleanup
 * is needed. Physical press events are counted only during active gameplay without any open
 * screen; releasing a button never adds an entry.</p>
 */
public final class CpsModule extends PhiModule {

    /** Stable module identifier. */
    public static final String ID = "cps";

    /** Setting key controlling right-click inclusion. */
    public static final String SETTING_SHOW_RIGHT_CLICK = "showRightClick";

    /** Setting key controlling the module icon on the left side of the HUD panel. */
    public static final String SETTING_SHOW_ICON = "showIcon";

    private static final long WINDOW_NANOS = 1000000000L;

    /** Upper bound of distinct press events retained per button inside one second. */
    static final int MAX_TRACKED_CLICKS = 1024;

    private final PhiBooleanSetting showRightClick;
    private final PhiBooleanSetting showIcon;
    private final ClickWindow leftClicks = new ClickWindow(MAX_TRACKED_CLICKS);
    private final ClickWindow rightClicks = new ClickWindow(MAX_TRACKED_CLICKS);

    /**
     * Creates the CPS module with its default settings.
     */
    public CpsModule() {
        super(ID, PhiModuleCategory.HUD);
        this.showRightClick = addSetting(new PhiBooleanSetting(SETTING_SHOW_RIGHT_CLICK, true));
        this.showIcon = addSetting(new PhiBooleanSetting(SETTING_SHOW_ICON, true));
    }

    /**
     * @return whether right clicks are included in the CPS count.
     */
    public boolean isShowRightClick() {
        return this.showRightClick.getValue().booleanValue();
    }

    /**
     * @return whether the module icon should appear on the left side of the HUD panel.
     */
    public boolean isShowIcon() {
        return this.showIcon.getValue().booleanValue();
    }

    /**
     * Records a physical button-down edge while the player is actively in the world.
     *
     * @param event the observed mouse press.
     */
    @EventTarget
    public void onMousePress(EventMousePress event) {
        if (!this.isGameplayClick()) {
            return;
        }

        int button = event.getButton();
        long now = System.nanoTime();
        if (button == 0) {
            this.leftClicks.add(now);
        } else if (button == 1 && this.isShowRightClick()) {
            this.rightClicks.add(now);
        }
    }

    @Override
    protected void onPrepare() {
        this.clearQueues();
    }

    @Override
    protected void onCleanup() {
        this.clearQueues();
    }

    @Override
    protected void onSettingChanged(PhiSetting<?> setting) {
        if (SETTING_SHOW_RIGHT_CLICK.equals(setting.getKey())) {
            this.rightClicks.clear();
        }
    }

    /**
     * @return left-button physical presses inside the current one-second window.
     */
    public int getLeftClicks() {
        return this.leftClicks.count(System.nanoTime());
    }

    /**
     * @return right-button physical presses inside the current one-second window.
     */
    public int getRightClicks() {
        return this.rightClicks.count(System.nanoTime());
    }

    private boolean isGameplayClick() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft != null
                && minecraft.theWorld != null
                && minecraft.thePlayer != null
                && minecraft.currentScreen == null
                && minecraft.inGameHasFocus;
    }

    private void clearQueues() {
        this.leftClicks.clear();
        this.rightClicks.clear();
    }

    /**
     * Bounded monotonic timestamp queue for one mouse button.
     */
    static final class ClickWindow {

        private final Deque<Long> timestamps = new ArrayDeque<Long>();
        private final int capacity;

        ClickWindow(int capacity) {
            if (capacity <= 0) {
                throw new IllegalArgumentException("Click window capacity must be positive.");
            }
            this.capacity = capacity;
        }

        void add(long nowNanos) {
            this.prune(nowNanos);
            while (this.timestamps.size() >= this.capacity) {
                this.timestamps.removeFirst();
            }
            this.timestamps.addLast(Long.valueOf(nowNanos));
        }

        int count(long nowNanos) {
            this.prune(nowNanos);
            return this.timestamps.size();
        }

        void clear() {
            this.timestamps.clear();
        }

        private void prune(long nowNanos) {
            while (!this.timestamps.isEmpty()) {
                long oldest = this.timestamps.peekFirst().longValue();
                if (nowNanos - oldest < WINDOW_NANOS) {
                    break;
                }
                this.timestamps.removeFirst();
            }
        }
    }
}
