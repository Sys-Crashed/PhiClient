package org.dpdns.syscrashed.phiclient.gui.hud;

import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.util.PhiMotionValue;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.i18n.PhiLanguage;
import org.dpdns.syscrashed.phiclient.management.module.impl.KeyStrokeModule;
import org.lwjgl.input.Keyboard;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

/**
 * KeyStroke HUD renderer (package {@code org.dpdns.syscrashed.phiclient.gui.hud}).
 *
 * <p>Draws W above A/S/D and an optional full-width jump key. Labels come from the live
 * {@link KeyBinding} codes rather than hard-coded WASD names, and the geometry is remeasured only
 * when a binding, {@code showSpace} or the active language changes. Pressed highlights are read
 * only for the real HUD while no screen is open and are smoothed independently at Soar speed 16;
 * preview mode always targets the unpressed state.</p>
 */
public final class KeyStrokeHudRenderer implements PhiHudRenderer {

    private static final float PRESS_ANIMATION_SPEED = 16.0F;

    private final KeyStrokeModule module;
    private final float baseScale;
    private final PhiMotionValue forwardPress = new PhiMotionValue();
    private final PhiMotionValue leftPress = new PhiMotionValue();
    private final PhiMotionValue backPress = new PhiMotionValue();
    private final PhiMotionValue rightPress = new PhiMotionValue();
    private final PhiMotionValue jumpPress = new PhiMotionValue();

    private boolean geometryValid;
    private int cachedForwardCode = Integer.MIN_VALUE;
    private int cachedLeftCode = Integer.MIN_VALUE;
    private int cachedBackCode = Integer.MIN_VALUE;
    private int cachedRightCode = Integer.MIN_VALUE;
    private int cachedJumpCode = Integer.MIN_VALUE;
    private boolean cachedShowSpace;
    private PhiLanguage cachedLanguage;

    private String forwardLabel = "";
    private String leftLabel = "";
    private String backLabel = "";
    private String rightLabel = "";
    private String jumpLabel = "";

    private float geometryWidth;
    private float geometryHeight;

    /**
     * @param module the KeyStroke module supplying the space-bar setting.
     * @param baseScale the baseline visual multiplier applied at user scale {@code 1.0}.
     */
    public KeyStrokeHudRenderer(KeyStrokeModule module, float baseScale) {
        if (module == null) {
            throw new IllegalArgumentException("KeyStroke module must not be null.");
        }
        if (!isPositiveFinite(baseScale)) {
            throw new IllegalArgumentException("KeyStroke base scale must be positive and finite.");
        }
        this.module = module;
        this.baseScale = baseScale;
    }

    @Override
    public String getHudId() {
        return KeyStrokeModule.ID;
    }

    @Override
    public Size measure(NanoVGManager nvg, boolean preview) {
        this.refreshGeometry(nvg);
        return new Size(this.geometryWidth * this.baseScale,
                this.geometryHeight * this.baseScale);
    }

    @Override
    public void draw(NanoVGManager nvg, float x, float y, float width, float height,
            float scale, PhiHudRenderContext context) {
        this.refreshGeometry(nvg);
        float drawScale = scale * this.baseScale;

        boolean readPressedState = context != null
                && !context.isPreview()
                && this.shouldReadPressedState();
        GameSettings settings = this.gameSettings();
        boolean forwardDown = readPressedState && isDown(settings != null ? settings.keyBindForward : null);
        boolean leftDown = readPressedState && isDown(settings != null ? settings.keyBindLeft : null);
        boolean backDown = readPressedState && isDown(settings != null ? settings.keyBindBack : null);
        boolean rightDown = readPressedState && isDown(settings != null ? settings.keyBindRight : null);
        boolean jumpDown = readPressedState && isDown(settings != null ? settings.keyBindJump : null);
        long now = System.currentTimeMillis();
        float forwardProgress = this.forwardPress.update(forwardDown ? 1.0F : 0.0F,
                PRESS_ANIMATION_SPEED, now);
        float leftProgress = this.leftPress.update(leftDown ? 1.0F : 0.0F,
                PRESS_ANIMATION_SPEED, now);
        float backProgress = this.backPress.update(backDown ? 1.0F : 0.0F,
                PRESS_ANIMATION_SPEED, now);
        float rightProgress = this.rightPress.update(rightDown ? 1.0F : 0.0F,
                PRESS_ANIMATION_SPEED, now);
        float jumpProgress = this.jumpPress.update(jumpDown ? 1.0F : 0.0F,
                PRESS_ANIMATION_SPEED, now);

        float gap = PhiHudStyle.KEY_GAP * drawScale;
        float keyHeight = PhiHudStyle.KEY_HEIGHT * drawScale;
        float scaledCellWidth = Math.max(1.0F, (width - gap * 2.0F) / 3.0F);
        float totalWidth = width;

        float topX = x + (totalWidth - scaledCellWidth) * 0.5F;
        PhiHudStyle.drawKey(nvg, topX, y, scaledCellWidth, keyHeight, drawScale, context,
                this.forwardLabel, forwardProgress);

        float bottomY = y + keyHeight + gap;
        PhiHudStyle.drawKey(nvg, x, bottomY, scaledCellWidth, keyHeight, drawScale, context,
                this.leftLabel, leftProgress);
        PhiHudStyle.drawKey(nvg, x + scaledCellWidth + gap, bottomY, scaledCellWidth, keyHeight,
                drawScale, context, this.backLabel, backProgress);
        PhiHudStyle.drawKey(nvg, x + (scaledCellWidth + gap) * 2.0F, bottomY, scaledCellWidth,
                keyHeight, drawScale, context, this.rightLabel, rightProgress);

        if (this.module.isShowSpace()) {
            float spaceY = bottomY + keyHeight + gap;
            float spaceHeight = Math.max(1.0F, y + height - spaceY);
            PhiHudStyle.drawKey(nvg, x, spaceY, totalWidth, spaceHeight,
                    drawScale, context, this.jumpLabel, jumpProgress);
        }
    }

    private void refreshGeometry(NanoVGManager nvg) {
        GameSettings settings = this.gameSettings();
        int forwardCode = keyCode(settings != null ? settings.keyBindForward : null, Keyboard.KEY_W);
        int leftCode = keyCode(settings != null ? settings.keyBindLeft : null, Keyboard.KEY_A);
        int backCode = keyCode(settings != null ? settings.keyBindBack : null, Keyboard.KEY_S);
        int rightCode = keyCode(settings != null ? settings.keyBindRight : null, Keyboard.KEY_D);
        int jumpCode = keyCode(settings != null ? settings.keyBindJump : null, Keyboard.KEY_SPACE);
        boolean showSpace = this.module.isShowSpace();
        PhiLanguage language = PhiI18n.current();

        if (this.geometryValid
                && forwardCode == this.cachedForwardCode
                && leftCode == this.cachedLeftCode
                && backCode == this.cachedBackCode
                && rightCode == this.cachedRightCode
                && jumpCode == this.cachedJumpCode
                && showSpace == this.cachedShowSpace
                && language == this.cachedLanguage) {
            return;
        }

        this.forwardLabel = displayName(forwardCode);
        this.leftLabel = displayName(leftCode);
        this.backLabel = displayName(backCode);
        this.rightLabel = displayName(rightCode);
        this.jumpLabel = displayName(jumpCode);

        float maxCellTextWidth = Math.max(
                Math.max(nvg.textWidth(this.forwardLabel, PhiHudStyle.KEY_FONT_SIZE, Fonts.REGULAR),
                        nvg.textWidth(this.leftLabel, PhiHudStyle.KEY_FONT_SIZE, Fonts.REGULAR)),
                Math.max(nvg.textWidth(this.backLabel, PhiHudStyle.KEY_FONT_SIZE, Fonts.REGULAR),
                        nvg.textWidth(this.rightLabel, PhiHudStyle.KEY_FONT_SIZE, Fonts.REGULAR)));
        float jumpTextWidth = nvg.textWidth(this.jumpLabel, PhiHudStyle.KEY_FONT_SIZE, Fonts.REGULAR);
        Metrics metrics = computeMetrics(maxCellTextWidth, jumpTextWidth, showSpace);
        this.geometryWidth = metrics.width;
        this.geometryHeight = metrics.height;

        this.cachedForwardCode = forwardCode;
        this.cachedLeftCode = leftCode;
        this.cachedBackCode = backCode;
        this.cachedRightCode = rightCode;
        this.cachedJumpCode = jumpCode;
        this.cachedShowSpace = showSpace;
        this.cachedLanguage = language;
        this.geometryValid = true;
    }

    /**
     * Computes the intrinsic KeyStroke grid size.
     *
     * @param maxCellTextWidth the widest W/A/S/D label.
     * @param jumpTextWidth    the jump-key label width.
     * @param showSpace        whether the bottom jump row is visible.
     * @return the intrinsic width and height.
     */
    static Metrics computeMetrics(float maxCellTextWidth, float jumpTextWidth, boolean showSpace) {
        float safeCellTextWidth = Math.max(0.0F, maxCellTextWidth);
        float safeJumpTextWidth = Math.max(0.0F, jumpTextWidth);
        float candidateCellWidth = Math.max(PhiHudStyle.KEY_MIN_WIDTH,
                safeCellTextWidth + PhiHudStyle.KEY_PADDING_X * 2.0F);
        float rowWidth = candidateCellWidth * 3.0F + PhiHudStyle.KEY_GAP * 2.0F;
        float spaceRequiredWidth = showSpace
                ? safeJumpTextWidth + PhiHudStyle.KEY_PADDING_X * 2.0F
                : 0.0F;
        float width = Math.max(rowWidth, spaceRequiredWidth);
        float height = PhiHudStyle.KEY_HEIGHT * 2.0F + PhiHudStyle.KEY_GAP
                + (showSpace ? PhiHudStyle.KEY_GAP + PhiHudStyle.SPACE_HEIGHT : 0.0F);
        return new Metrics(width, height);
    }

    private boolean shouldReadPressedState() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft != null && minecraft.currentScreen == null;
    }

    private GameSettings gameSettings() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft != null ? minecraft.gameSettings : null;
    }

    private static int keyCode(KeyBinding binding, int fallbackCode) {
        return binding != null ? binding.getKeyCode() : fallbackCode;
    }

    private static String displayName(int keyCode) {
        if (keyCode == Keyboard.KEY_NONE) {
            return PhiI18n.get("hud.keystroke.unbound");
        }
        String name = GameSettings.getKeyDisplayString(keyCode);
        if (name == null || name.isEmpty()) {
            name = Keyboard.getKeyName(keyCode);
        }
        return name == null || name.isEmpty() ? PhiI18n.get("hud.keystroke.unbound") : name;
    }

    private static boolean isDown(KeyBinding binding) {
        return binding != null && binding.isKeyDown();
    }

    private static boolean isPositiveFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value) && value > 0.0F;
    }

    /**
     * Intrinsic two-row KeyStroke grid metrics.
     */
    static final class Metrics {

        final float width;
        final float height;

        private Metrics(float width, float height) {
            this.width = width;
            this.height = height;
        }
    }
}
