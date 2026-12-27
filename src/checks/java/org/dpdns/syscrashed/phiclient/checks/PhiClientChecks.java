package org.dpdns.syscrashed.phiclient.checks;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.Buffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.zip.CRC32;

import javax.imageio.ImageIO;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.component.PressScaleCheck;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.hud.ArmorStatusHudCheck;
import org.dpdns.syscrashed.phiclient.gui.hud.PingHudCheck;
import org.dpdns.syscrashed.phiclient.gui.hud.ServerIpHudCheck;
import org.dpdns.syscrashed.phiclient.gui.hud.PhiHudGlRenderer;
import org.dpdns.syscrashed.phiclient.gui.hud.PhiHudRendererRegistry;
import org.dpdns.syscrashed.phiclient.gui.hud.editor.HudEditorDragCheck;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgDensityCheck;
import org.dpdns.syscrashed.phiclient.gui.nanovg.TextBoundaryCheck;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.FontContextCheck;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleBrowserIcons;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleSettingControlMotionCheck;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ModuleSettingsLayout;
import org.dpdns.syscrashed.phiclient.gui.screen.category.modules.ZoomKeybindCheck;
import org.dpdns.syscrashed.phiclient.gui.screen.category.profile.ProfileRenderer;
import org.dpdns.syscrashed.phiclient.gui.screen.category.settings.SettingsGroup;
import org.dpdns.syscrashed.phiclient.gui.util.PhiMotionValueCheck;
import org.dpdns.syscrashed.phiclient.gui.util.PhiPageTransition;
import org.dpdns.syscrashed.phiclient.gui.util.TextWrapCheck;
import org.dpdns.syscrashed.phiclient.management.account.AccountSkinCheck;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccount;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccountManager;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccountType;
import org.dpdns.syscrashed.phiclient.management.account.microsoft.MicrosoftAuthServiceRaceCheck;
import org.dpdns.syscrashed.phiclient.management.account.microsoft.MicrosoftEntitlementCheck;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticCatalog;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticColorScheme;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticConfig;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticDefinition;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticManager;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticModel;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticModelLoader;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticRenderPolicy;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSelection;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticSlot;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiCosmeticTextures;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiFaceMaskSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiHeadphoneSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiMaskColor;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiSantaHatSettings;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiSunglassesLensColor;
import org.dpdns.syscrashed.phiclient.management.cosmetic.PhiSunglassesSettings;
import org.dpdns.syscrashed.phiclient.management.event.EventManager;
import org.dpdns.syscrashed.phiclient.management.event.EventTarget;
import org.dpdns.syscrashed.phiclient.management.event.impl.EventMouseScroll;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorX;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudAnchorY;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudCatalog;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudPlacement;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudPlacementCheck;
import org.dpdns.syscrashed.phiclient.management.hud.PhiHudShape;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleConfig;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleCategory;
import org.dpdns.syscrashed.phiclient.management.module.PhiModuleManager;
import org.dpdns.syscrashed.phiclient.management.module.impl.ArmorStatusModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.FpsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.MotionBlurModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.OldAnimationsModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.PingModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.ServerIpModule;
import org.dpdns.syscrashed.phiclient.management.module.impl.ZoomModule;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiChoiceSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiKeybindSetting;
import org.dpdns.syscrashed.phiclient.management.module.setting.PhiNumberSetting;
import org.dpdns.syscrashed.phiclient.management.music.LibraryView;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicConfig;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicLibrary;
import org.dpdns.syscrashed.phiclient.management.music.PhiMusicPlayer;
import org.dpdns.syscrashed.phiclient.management.music.PhiPlaylist;
import org.dpdns.syscrashed.phiclient.management.music.PhiTrack;
import org.dpdns.syscrashed.phiclient.management.music.PlayMode;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileApplicationResult;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileCodec;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileDiff;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileDocument;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileError;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileException;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileManifest;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileManager;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileOperationResult;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfilePlan;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileSchema;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileSnapshot;
import org.dpdns.syscrashed.phiclient.management.profile.ProfileCompatibilityCheckSupport;
import org.dpdns.syscrashed.phiclient.management.render.OldAnimationStateCheck;
import org.dpdns.syscrashed.phiclient.management.render.ZoomStateCheck;
import org.dpdns.syscrashed.phiclient.management.settings.PhiThemeConfig;
import org.dpdns.syscrashed.phiclient.management.settings.PhiUserSettings;
import org.dpdns.syscrashed.phiclient.management.settings.PerformanceBooleanCheck;
import org.dpdns.syscrashed.phiclient.management.title.PhiTitleBackgroundLibrary;
import org.dpdns.syscrashed.phiclient.platform.credentials.PhiMemoryCredentialStore;
import org.dpdns.syscrashed.phiclient.platform.credentials.PhiCredentialStore;
import org.dpdns.syscrashed.phiclient.platform.credentials.WindowsCredentialStoreCheck;
import org.dpdns.syscrashed.phiclient.platform.PhiFileDialogResult;
import org.dpdns.syscrashed.phiclient.utils.PhiConfigIO;
import org.dpdns.syscrashed.phiclient.utils.PhiFileIntegrity;
import org.dpdns.syscrashed.phiclient.utils.PhiProcessRunner;
import org.dpdns.syscrashed.phiclient.utils.RasterImages;
import org.dpdns.syscrashed.phiclient.utils.IoUtils;
import org.dpdns.syscrashed.phiclient.utils.animation.Direction;
import org.lwjgl.BufferChecks;
import org.lwjgl.input.Keyboard;

import net.minecraft.client.model.ModelRenderer;
import net.minecraft.util.Session;

/**
 * Dependency-free regression checks for the PhiClient v0.4.0 code-quality work
 * (package {@code org.dpdns.syscrashed.phiclient.checks}).
 *
 * <p>The suite is compiled by Gradle and run through {@code checkAll}. It intentionally avoids
 * JUnit because the supported Gradle 4.7 offline environment has no cached JUnit dependency.</p>
 */
public final class PhiClientChecks {

    private static final List<String> FAILURES = new ArrayList<String>();
    private static int checkCount;

    private PhiClientChecks() {
    }

    /**
     * Runs every version-controlled check.
     *
     * @param args ignored command-line arguments.
     * @throws Exception when a temporary check workspace cannot be created.
     */
    public static void main(String[] args) throws Exception {
        if (args.length > 0) {
            runProcessFixture(args[0]);
            return;
        }

        section("Version and localization");
        checkVersion();
        checkLanguages();

        section("External process boundary");
        checkProcessRunner();

        section("Configuration I/O");
        checkConfigIO();

        section("Cosmetics domain");
        checkCosmeticDomain();

        section("Cosmetics rendering");
        checkCosmeticRendering();

        section("Cosmetics page");
        checkCosmeticsPage();

        section("Persistence rollback");
        checkModulePersistenceRollback();

        section("HUD integration");
        checkHudIntegration();

        section("HUD anchor gravity");
        checkHudAnchors();

        section("Old Animations");
        checkOldAnimations();

        section("Motion Blur");
        checkMotionBlur();

        section("Zoom model");
        checkZoomModel();

        section("Zoom runtime");
        checkZoomRuntime();

        section("Music library safety");
        checkMusicLibrarySafety();

        section("Render-thread work");
        checkRenderThreadWork();

        section("Account consistency");
        checkAccountConsistency();

        section("Windows credential persistence");
        checkWindowsCredentialPersistence();

        section("Microsoft authentication");
        checkMicrosoftAuthRaces();
        checkMicrosoftEntitlements();
        checkAccountSkins();

        section("Interaction motion");
        checkPressFeedback();
        checkModuleSettingControlMotion();

        section("UI lifecycle");
        checkHubListenerLifecycle();

        section("Page transitions");
        checkSharedPageTransition();

        section("Fonts, text and textures");
        checkFontsAndText();

        section("NanoVG pixel density");
        checkNanoVgPixelDensity();

        section("Icon normalization workflow");
        checkIconWorkflow();

        section("IME safety");
        checkImeSafety();

        section("Title screen input lifecycle");
        checkTitleScreenInputLifecycle();

        section("Native file dialog fallback");
        checkFileDialogFallback();

        section("Render state and performance config");
        checkRenderStateAndPerformanceConfig();

        section("Lifecycle cleanup");
        checkLifecycleCleanup();

        section("NanoVG frame safety");
        checkNanoVgClipping();

        section("Raster image limits");
        checkRasterImageLimits();

        section("Bundled resource integrity");
        checkBundledResourceIntegrity();

        section("Profile codec");
        checkProfileCodec();

        section("Profile boundaries");
        checkProfileBoundaries();

        section("Account schema");
        checkAccountSchema();

        section("Hub layout");
        checkHubLayout();

        if (FAILURES.isEmpty()) {
            System.out.println("ALL CHECKS PASSED (" + checkCount + " assertions)");
            return;
        }

        System.out.println(FAILURES.size() + " CHECK(S) FAILED");
        for (String failure : FAILURES) {
            System.out.println("  - " + failure);
        }
        System.exit(1);
    }

    private static void runProcessFixture(String mode) throws Exception {
        if ("--sleep".equals(mode)) {
            Thread.sleep(10000L);
        } else if ("--noisy".equals(mode)) {
            byte[] block = new byte[1024];
            Arrays.fill(block, (byte) 'x');
            for (int i = 0; i < 64; i++) {
                System.out.write(block);
                System.err.write(block);
            }
            System.out.flush();
            System.err.flush();
        }
    }

    private static void checkProcessRunner() throws Exception {
        String executable = new File(System.getProperty("java.home"),
                "bin/java" + (System.getProperty("os.name").toLowerCase().contains("windows")
                        ? ".exe" : "")).getAbsolutePath();
        String classpath = System.getProperty("java.class.path");

        Process sleeping = new ProcessBuilder(executable, "-cp", classpath,
                PhiClientChecks.class.getName(), "--sleep").start();
        long started = System.currentTimeMillis();
        PhiProcessRunner.Result timeout = PhiProcessRunner.run(sleeping, 150L, 1024);
        check("external process timeout is enforced", timeout.isTimedOut()
                && timeout.getExitCode() == -1);
        check("timed-out process is terminated promptly",
                System.currentTimeMillis() - started < 3000L);

        Process noisy = new ProcessBuilder(executable, "-cp", classpath,
                PhiClientChecks.class.getName(), "--noisy").start();
        PhiProcessRunner.Result bounded = PhiProcessRunner.run(noisy, 5000L, 1024);
        check("external process output is drained", bounded.isSuccessful());
        check("external process output is capped",
                bounded.getOutput().length == 1024);

        String decoder = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "management/music/codec/PhiAudioDecoder.java");
        String metadata = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "management/music/codec/PhiTrackMetadata.java");
        check("audio open/seek has no synchronous ffprobe",
                !decoder.contains("readTotalFrames")
                        && !decoder.contains("PhiTrackMetadata.probe"));
        check("track metadata uses bounded process runner",
                metadata.contains("PhiProcessRunner.run")
                        && !metadata.contains("process.waitFor()"));
    }

    private static void checkConfigIO() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-config").toFile();
        File malformed = new File(root, "malformed.properties");
        write(malformed, "bad=\\u12ZZ\n");
        check("malformed Unicode escape falls back without throwing",
                PhiConfigIO.readPropertiesOrNull(malformed, "[Checks] ") == null);

        File atomic = new File(root, "atomic.bin");
        byte[] first = "first".getBytes(StandardCharsets.UTF_8);
        byte[] second = "second".getBytes(StandardCharsets.UTF_8);
        check("atomic byte write creates target",
                PhiConfigIO.writeBytesAtomic(atomic, first, "[Checks] ")
                        && Arrays.equals(first, Files.readAllBytes(atomic.toPath())));
        check("atomic byte write replaces target",
                PhiConfigIO.writeBytesAtomic(atomic, second, "[Checks] ")
                        && Arrays.equals(second, Files.readAllBytes(atomic.toPath())));

        File musicFile = new File(root, "music.properties");
        PhiMusicConfig music = new PhiMusicConfig(musicFile);
        String escapedId = "folder/a;b%25.mp3";
        Set<String> favorites = new LinkedHashSet<String>();
        favorites.add(escapedId);
        PhiPlaylist playlist = new PhiPlaylist("Escaped");
        playlist.addTrack(escapedId);
        music.save(80, PlayMode.SINGLE_LOOP, LibraryView.PLAYLIST, "Escaped", favorites,
                Arrays.asList(playlist), escapedId);
        PhiMusicConfig.State musicState = music.load();
        check("music config round-trips semicolon and percent identifiers",
                musicState.favorites.contains(escapedId)
                        && musicState.playlists.size() == 1
                        && musicState.playlists.get(0).getTracks().contains(escapedId));

        File overLimitFile = new File(root, "music-over-limit.properties");
        Properties overLimit = new Properties();
        overLimit.setProperty("music.playlist.count", "1025");
        PhiConfigIO.saveProperties(overLimitFile, overLimit, null, "[Checks] ");
        check("forged playlist count is ignored",
                new PhiMusicConfig(overLimitFile).load().playlists.isEmpty());

        File accounts = new File(root, "accounts-over-limit.properties");
        write(accounts, "version=2\ncount=5000\napplied=true\nname.0=Ignored\n");
        PhiAccountManager accountManager = new PhiAccountManager(accounts,
                new PhiMemoryCredentialStore());
        accountManager.init();
        check("forged account count is ignored", accountManager.accounts().isEmpty());
        accountManager.shutdown();

        String configSource = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "management/settings/PhiPerformanceConfig.java")
                + readSource("src/main/java/org/dpdns/syscrashed/phiclient/management/perf/"
                + "PhiPerfProbe.java")
                + readSource("src/main/java/org/dpdns/syscrashed/phiclient/management/music/"
                + "PhiMusicConfig.java")
                + readSource("src/main/java/org/dpdns/syscrashed/phiclient/management/title/"
                + "PhiTitleBackgroundLibrary.java")
                + readSource("src/main/java/org/dpdns/syscrashed/phiclient/management/cosmetic/"
                + "PhiCosmeticConfig.java");
        check("runtime config readers use shared guarded I/O",
                !configSource.contains("properties.load"));
    }

    private static void checkCosmeticDomain() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-cosmetics").toFile();
        PhiCosmeticCatalog builtIn = PhiCosmeticCatalog.builtIn();
        List<PhiCosmeticDefinition> definitions = builtIn.getDefinitions();
        check("built-in cosmetic catalog registers all four cosmetics in stable order",
                definitions.size() == 4
                        && cosmeticIds(builtIn).equals(Arrays.asList(
                        PhiCosmeticCatalog.HEADPHONE_ID,
                        PhiCosmeticCatalog.CHRISTMAS_HAT_ID,
                        PhiCosmeticCatalog.MASK_ID,
                        PhiCosmeticCatalog.SUNGLASSES_ID)));

        PhiCosmeticDefinition headphone =
                builtIn.findById(PhiCosmeticCatalog.HEADPHONE_ID);
        check("headphone definition keeps its stable metadata",
                headphone != null
                        && headphone.getSlot() == PhiCosmeticSlot.HEAD
                        && PhiCosmeticCatalog.HEADPHONE_NAME_KEY.equals(headphone.getNameKey())
                        && headphone.getRenderOrder() == PhiCosmeticCatalog.HEADPHONE_RENDER_ORDER
                        && headphone.isHideWithHelmet()
                        && "headphone".equals(headphone.getTexture().getResourcePath()
                        .replace("textures/cosmetics/", "").replace(".png", "")));
        check("headphone definition uses the bundled texture and normalized icon",
                headphone != null
                        && "phiclient".equals(headphone.getTexture().getResourceDomain())
                        && "textures/cosmetics/headphone.png".equals(
                        headphone.getTexture().getResourcePath())
                        && "/assets/phiclient/textures/cosmetics/headphone.png".equals(
                        headphone.getTextureResource())
                        && "/assets/phiclient/images/icon-cosmetics.svg".equals(
                        headphone.getIconResource()));

        PhiCosmeticDefinition christmasHat =
                builtIn.findById(PhiCosmeticCatalog.CHRISTMAS_HAT_ID);
        PhiCosmeticDefinition mask =
                builtIn.findById(PhiCosmeticCatalog.MASK_ID);
        PhiCosmeticDefinition sunglasses =
                builtIn.findById(PhiCosmeticCatalog.SUNGLASSES_ID);
        check("Santa hat definition keeps its stable metadata",
                bundledCosmeticMatches(christmasHat,
                        PhiCosmeticCatalog.CHRISTMAS_HAT_ID,
                        PhiCosmeticCatalog.CHRISTMAS_HAT_NAME_KEY,
                        PhiCosmeticCatalog.CHRISTMAS_HAT_RENDER_ORDER,
                        "icon-christmas-hat.svg"));
        check("face mask definition keeps its stable metadata",
                bundledCosmeticMatches(mask,
                        PhiCosmeticCatalog.MASK_ID,
                        PhiCosmeticCatalog.MASK_NAME_KEY,
                        PhiCosmeticCatalog.MASK_RENDER_ORDER,
                        "icon-face-mask.svg"));
        check("sunglasses definition keeps its stable metadata",
                bundledCosmeticMatches(sunglasses,
                        PhiCosmeticCatalog.SUNGLASSES_ID,
                        PhiCosmeticCatalog.SUNGLASSES_NAME_KEY,
                        PhiCosmeticCatalog.SUNGLASSES_RENDER_ORDER,
                        "icon-sunglasses.svg"));
        check("all four built-in cosmetics expose a settings subpage",
                PhiCosmeticCatalog.isConfigurable(headphone)
                        && PhiCosmeticCatalog.isConfigurable(christmasHat)
                        && PhiCosmeticCatalog.isConfigurable(mask)
                        && PhiCosmeticCatalog.isConfigurable(sunglasses)
                        && !PhiCosmeticCatalog.isConfigurable(null));

        PhiCosmeticModel model = headphone != null ? headphone.getModel() : null;
        check("headphone model compiles to the expected part and box counts",
                model != null
                        && model.getAttachSlot() == PhiCosmeticSlot.HEAD
                        && model.getTextureWidth() == 64
                        && model.getTextureHeight() == 64
                        && model.getPartCount() == 9
                        && model.getBoxCount() == 9
                        && model.getRootParts().size() == 3);
        check("headphone model compiles a microphone-free variant",
                model != null
                        && model.getBoxCount(true) == 9
                        && model.getBoxCount(false) == 7
                        && headphoneNoMicrophoneRendererTreeMatches(model));
        check("headphone model keeps the designed parent-child hierarchy",
                model != null && headphoneHierarchyMatches(model));
        check("headphone box geometry maps UV, inflation and mirror fields",
                model != null && headphoneBoxFieldsMatch(model));
        check("headphone model compiles into the expected vanilla renderer tree",
                model != null && headphoneRendererTreeMatches(model));
        check("Santa hat model compiles as an independent static head cosmetic",
                staticCosmeticModelMatches(christmasHat, 6, 14, 2));
        check("face mask model compiles as an independent static head cosmetic",
                staticCosmeticModelMatches(mask, 1, 6, 1));
        check("sunglasses model compiles as an independent static head cosmetic",
                staticCosmeticModelMatches(sunglasses, 3, 11, 3));
        check("new cosmetic geometry follows the approved visual placement",
                approvedStaticCosmeticGeometryMatches(
                        christmasHat, mask, sunglasses));
        check("Santa hat compiles tilted and straight crown variants",
                christmasHat != null
                        && cosmeticRendererTreeMatches(christmasHat.getModel(),
                        "rootRenderers", true)
                        && cosmeticRendererTreeMatches(christmasHat.getModel(),
                        "rootRenderersStraight", false));
        String modelSettingsSource = readSource(
                "src/main/java/org/dpdns/syscrashed/phiclient/management/cosmetic/"
                        + "PhiCosmeticModel.java");
        check("cosmetic model selects straight Santa and microphone-free variants from settings",
                modelSettingsSource.contains(
                        "normalized.getHeadphoneSettings().isMicrophoneEnabled()")
                        && modelSettingsSource.contains(
                        "normalized.getSantaHatSettings().isTilted()")
                        && modelSettingsSource.contains("this.rootRenderersStraight"));

        BufferedImage texture = ImageIO.read(new File(projectRoot()
                .resolve("src/main/resources/assets/phiclient/textures/cosmetics/headphone.png")
                .toString()));
        check("bundled headphone texture is a non-empty 64x64 RGBA atlas",
                texture != null && texture.getWidth() == 64 && texture.getHeight() == 64
                        && texture.getRGB(63, 63) == 0x00000000
                        && ((texture.getRGB(0, 1) >>> 24) & 0xFF) == 0xFF);
        BufferedImage bridged = PhiCosmeticTextures.readImage(headphone);
        check("cosmetic texture bridge decodes the bundled atlas from the classpath",
                bridged != null && bridged.getWidth() == 64 && bridged.getHeight() == 64
                        && bridged.getRGB(0, 1) == texture.getRGB(0, 1));
        boolean layeredSchemes = true;
        for (PhiCosmeticColorScheme scheme : PhiCosmeticColorScheme.values()) {
            BufferedImage variant = PhiCosmeticTextures.readImage(headphone, scheme);
            if (variant == null || variant.getWidth() != 64 || variant.getHeight() != 64
                    || distinctOpaqueColors(variant) < 8) {
                layeredSchemes = false;
            }
        }
        check("every headphone color scheme keeps layered light and dark shades",
                layeredSchemes);
        boolean staticTexturesLayered = true;
        boolean staticTexturesIgnoreHeadphoneSettings = true;
        for (PhiCosmeticDefinition definition :
                Arrays.asList(christmasHat, mask, sunglasses)) {
            BufferedImage staticTexture = PhiCosmeticTextures.readImage(definition);
            if (staticTexture == null || staticTexture.getWidth() != 64
                    || staticTexture.getHeight() != 64
                    || staticTexture.getRGB(63, 63) != 0x00000000
                    || distinctOpaqueColors(staticTexture) < 8) {
                staticTexturesLayered = false;
            }
            for (PhiCosmeticColorScheme scheme : PhiCosmeticColorScheme.values()) {
                if (!definition.getTextureResource().equals(
                        PhiCosmeticTextures.textureResource(definition,
                                new PhiHeadphoneSettings(scheme, false)))) {
                    staticTexturesIgnoreHeadphoneSettings = false;
                }
            }
        }
        check("the three static cosmetics keep non-empty layered 64x64 atlases",
                staticTexturesLayered);
        check("headphone color and microphone settings never retarget static cosmetics",
                staticTexturesIgnoreHeadphoneSettings);
        PhiFaceMaskSettings maskBlack = new PhiFaceMaskSettings(PhiMaskColor.BLACK, 0.0F);
        PhiFaceMaskSettings maskPink = new PhiFaceMaskSettings(PhiMaskColor.PINK, 0.0F);
        BufferedImage maskWhiteImage = PhiCosmeticTextures.readImage(mask,
                PhiCosmeticSettings.defaults());
        BufferedImage maskBlackImage = PhiCosmeticTextures.readImage(mask,
                PhiCosmeticSettings.defaults().withFaceMaskSettings(maskBlack));
        BufferedImage maskPinkImage = PhiCosmeticTextures.readImage(mask,
                PhiCosmeticSettings.defaults().withFaceMaskSettings(maskPink));
        check("face mask color settings route to three layered 64x64 atlases",
                mask != null
                        && "/assets/phiclient/textures/cosmetics/mask.png".equals(
                        PhiCosmeticTextures.textureResource(mask,
                                PhiCosmeticSettings.defaults()))
                        && "/assets/phiclient/textures/cosmetics/mask_black.png".equals(
                        PhiCosmeticTextures.textureResource(mask,
                                PhiCosmeticSettings.defaults()
                                        .withFaceMaskSettings(maskBlack)))
                        && "/assets/phiclient/textures/cosmetics/mask_pink.png".equals(
                        PhiCosmeticTextures.textureResource(mask,
                                PhiCosmeticSettings.defaults()
                                        .withFaceMaskSettings(maskPink)))
                        && layeredTextureVariant(maskWhiteImage)
                        && layeredTextureVariant(maskBlackImage)
                        && layeredTextureVariant(maskPinkImage));
        int[] maskWhiteRgb = averageOpaqueRgb(maskWhiteImage);
        int[] maskBlackRgb = averageOpaqueRgb(maskBlackImage);
        int[] maskPinkRgb = averageOpaqueRgb(maskPinkImage);
        check("face mask textures keep white, black and pink palette intent",
                brightness(maskWhiteRgb) > brightness(maskBlackRgb)
                        && maskPinkRgb[0] > maskPinkRgb[1]);

        BufferedImage sunglassesBlueImage = PhiCosmeticTextures.readImage(sunglasses,
                PhiCosmeticSettings.defaults());
        BufferedImage sunglassesWhiteImage = PhiCosmeticTextures.readImage(sunglasses,
                PhiCosmeticSettings.defaults().withSunglassesSettings(
                        new PhiSunglassesSettings(PhiSunglassesLensColor.WHITE)));
        BufferedImage sunglassesBlackImage = PhiCosmeticTextures.readImage(sunglasses,
                PhiCosmeticSettings.defaults().withSunglassesSettings(
                        new PhiSunglassesSettings(PhiSunglassesLensColor.BLACK)));
        BufferedImage sunglassesPinkImage = PhiCosmeticTextures.readImage(sunglasses,
                PhiCosmeticSettings.defaults().withSunglassesSettings(
                        new PhiSunglassesSettings(PhiSunglassesLensColor.PINK)));
        check("sunglasses lens settings route to four layered 64x64 atlases",
                sunglasses != null
                        && "/assets/phiclient/textures/cosmetics/sunglasses.png".equals(
                        PhiCosmeticTextures.textureResource(sunglasses,
                                PhiCosmeticSettings.defaults()))
                        && "/assets/phiclient/textures/cosmetics/sunglasses_white.png".equals(
                        PhiCosmeticTextures.textureResource(sunglasses,
                                PhiCosmeticSettings.defaults().withSunglassesSettings(
                                        new PhiSunglassesSettings(
                                                PhiSunglassesLensColor.WHITE))))
                        && "/assets/phiclient/textures/cosmetics/sunglasses_black.png".equals(
                        PhiCosmeticTextures.textureResource(sunglasses,
                                PhiCosmeticSettings.defaults().withSunglassesSettings(
                                        new PhiSunglassesSettings(
                                                PhiSunglassesLensColor.BLACK))))
                        && "/assets/phiclient/textures/cosmetics/sunglasses_pink.png".equals(
                        PhiCosmeticTextures.textureResource(sunglasses,
                                PhiCosmeticSettings.defaults().withSunglassesSettings(
                                        new PhiSunglassesSettings(
                                                PhiSunglassesLensColor.PINK))))
                        && layeredTextureVariant(sunglassesBlueImage)
                        && layeredTextureVariant(sunglassesWhiteImage)
                        && layeredTextureVariant(sunglassesBlackImage)
                        && layeredTextureVariant(sunglassesPinkImage));
        int[] sunglassesBlueRgb = averageOpaqueRgb(sunglassesBlueImage);
        int[] sunglassesWhiteRgb = averageOpaqueRgb(sunglassesWhiteImage);
        int[] sunglassesBlackRgb = averageOpaqueRgb(sunglassesBlackImage);
        int[] sunglassesPinkRgb = averageOpaqueRgb(sunglassesPinkImage);
        check("sunglasses textures keep blue, white, black and pink lens intent",
                sunglassesBlueRgb[2] > sunglassesBlueRgb[0]
                        && brightness(sunglassesWhiteRgb) > brightness(sunglassesBlackRgb)
                        && sunglassesPinkRgb[0] > sunglassesPinkRgb[1]);

        String modelSource = readSource(
                "src/main/resources/assets/phiclient/cosmetics/headphone/model.json");
        check("valid schema-1 cosmetic model compiles in isolation",
                loadCosmeticModel(modelSource, true) != null);
        check("cosmetic model rejects an unsupported schema version",
                loadCosmeticModel(modelSource.replace("\"schemaVersion\": 1",
                        "\"schemaVersion\": 2"), true) == null);
        check("cosmetic model rejects non-head attachment",
                loadCosmeticModel(modelSource.replace("\"attach\": \"head\"",
                        "\"attach\": \"body\""), true) == null);
        check("cosmetic model rejects duplicate keys",
                loadCosmeticModel(modelSource.replace("\"schemaVersion\": 1,",
                        "\"schemaVersion\": 1,\n  \"schemaVersion\": 1,"), true) == null);
        check("cosmetic model rejects unknown fields",
                loadCosmeticModel(modelSource.replace("\"attach\": \"head\",",
                        "\"attach\": \"head\",\n  \"unexpected\": true,"), true) == null);
        check("cosmetic model rejects unknown parents",
                loadCosmeticModel(modelSource.replace("\"parent\": \"band_top\",",
                        "\"parent\": \"missing_parent\","), true) == null);
        check("cosmetic model rejects cyclic parent hierarchies",
                loadCosmeticModel(modelSource.replaceFirst("\"parent\": \"band_top\",",
                        "\"parent\": \"band_left\","), true) == null);
        check("cosmetic model rejects oversized box dimensions",
                loadCosmeticModel(modelSource.replace("\"size\": [10, 1, 2]",
                        "\"size\": [10, 65, 2]"), true) == null);
        check("cosmetic model rejects UV layouts outside the texture",
                loadCosmeticModel(modelSource.replace("\"uv\": [0, 0]",
                        "\"uv\": [61, 0]"), true) == null);
        check("cosmetic model rejects missing texture resources",
                loadCosmeticModel(modelSource, false) == null);
        check("cosmetic model rejects texture paths outside the cosmetic domain",
                loadCosmeticModel(modelSource.replace(
                        "phiclient:textures/cosmetics/headphone.png",
                        "minecraft:textures/cosmetics/headphone.png"), true) == null);
        StringBuilder deepValue = new StringBuilder();
        for (int index = 0; index < 14; index++) {
            deepValue.append('[');
        }
        for (int index = 0; index < 14; index++) {
            deepValue.append(']');
        }
        int rootEnd = modelSource.lastIndexOf('}');
        String deepModel = modelSource.substring(0, rootEnd)
                + ",\n  \"tooDeep\": " + deepValue + "\n}\n";
        check("cosmetic model rejects JSON deeper than the configured limit",
                loadCosmeticModel(deepModel, true) == null);
        check("cosmetic model rejects malformed JSON",
                loadCosmeticModel(modelSource.replace("  ]\n}", "  ],\n}"), true) == null);
        byte[] invalidUtf8 = new byte[] { '{', '"', 'x', '"', ':', '"', (byte) 0xC3, '"', '}' };
        check("cosmetic model rejects invalid UTF-8",
                PhiCosmeticModelLoader.load(new ByteArrayInputStream(invalidUtf8), "invalid",
                        alwaysExistingCosmeticResources()) == null);

        PhiCosmeticDefinition alpha = new PhiCosmeticDefinition("alpha",
                PhiCosmeticSlot.HEAD, "cosmetic.alpha.name", 10, true,
                headphone.getModelResource(), headphone.getIconResource(),
                headphone.getModel());
        PhiCosmeticDefinition zulu = new PhiCosmeticDefinition("zulu",
                PhiCosmeticSlot.HEAD, "cosmetic.zulu.name", 20, true,
                headphone.getModelResource(), headphone.getIconResource(),
                headphone.getModel());
        PhiCosmeticCatalog sorted = PhiCosmeticCatalog.of(
                Arrays.asList(zulu, headphone, alpha));
        check("cosmetic catalog sorts by render order then stable identifier",
                cosmeticIds(sorted).equals(Arrays.asList("alpha", "headphone", "zulu")));
        boolean duplicateRejected = false;
        try {
            PhiCosmeticCatalog.of(Arrays.asList(alpha, alpha));
        } catch (IllegalArgumentException expected) {
            duplicateRejected = true;
        }
        check("cosmetic catalog rejects duplicate identifiers", duplicateRejected);

        PhiCosmeticSelection empty = PhiCosmeticSelection.none();
        PhiCosmeticSelection selected =
                empty.withSelection(PhiCosmeticSlot.HEAD, PhiCosmeticCatalog.HEADPHONE_ID);
        check("cosmetic selection snapshots remain immutable",
                empty.isEmpty()
                        && PhiCosmeticCatalog.HEADPHONE_ID.equals(
                        selected.getSelectedId(PhiCosmeticSlot.HEAD))
                        && PhiCosmeticSelection.none().equals(
                        selected.withSelection(PhiCosmeticSlot.HEAD,
                                PhiCosmeticSelection.NONE)));
        PhiCosmeticSelection styledSelection = selected.withHeadphoneSettings(
                new PhiHeadphoneSettings(PhiCosmeticColorScheme.PINK, false));
        check("headphone settings snapshots remain immutable",
                selected.getHeadphoneSettings().equals(PhiHeadphoneSettings.defaults())
                        && styledSelection.getHeadphoneSettings().getColorScheme()
                        == PhiCosmeticColorScheme.PINK
                        && !styledSelection.getHeadphoneSettings().isMicrophoneEnabled()
                        && PhiCosmeticCatalog.HEADPHONE_ID.equals(
                        styledSelection.getSelectedId(PhiCosmeticSlot.HEAD)));
        PhiCosmeticSelection styledNone = empty.withHeadphoneSettings(
                new PhiHeadphoneSettings(PhiCosmeticColorScheme.BLACK, false));
        check("empty cosmetic selection keeps headphone settings without a slot",
                styledNone.isEmpty()
                        && styledNone.getSelectedId(PhiCosmeticSlot.HEAD) == null
                        && styledNone.getHeadphoneSettings().getColorScheme()
                        == PhiCosmeticColorScheme.BLACK
                        && !styledNone.getHeadphoneSettings().isMicrophoneEnabled());

        PhiCosmeticSettings defaultSettings = PhiCosmeticSettings.defaults();
        check("new cosmetic settings use the requested defaults",
                defaultSettings.getSantaHatSettings().isTilted()
                        && defaultSettings.getFaceMaskSettings().getColor() == PhiMaskColor.WHITE
                        && near(defaultSettings.getFaceMaskSettings().getVerticalOffset(), 0.0F)
                        && defaultSettings.getSunglassesSettings().getLensColor()
                        == PhiSunglassesLensColor.BLUE);
        PhiSantaHatSettings straightSanta = new PhiSantaHatSettings(false);
        PhiFaceMaskSettings styledMask = new PhiFaceMaskSettings(PhiMaskColor.BLACK, -1.5F);
        PhiSunglassesSettings styledSunglasses =
                new PhiSunglassesSettings(PhiSunglassesLensColor.PINK);
        PhiCosmeticSettings styledAll = defaultSettings
                .withSantaHatSettings(straightSanta)
                .withFaceMaskSettings(styledMask)
                .withSunglassesSettings(styledSunglasses);
        check("per-cosmetic settings remain immutable and independent",
                defaultSettings.getSantaHatSettings().isTilted()
                        && !styledAll.getSantaHatSettings().isTilted()
                        && styledAll.getFaceMaskSettings().getColor() == PhiMaskColor.BLACK
                        && near(styledAll.getFaceMaskSettings().getVerticalOffset(), -1.5F)
                        && styledAll.getSunglassesSettings().getLensColor()
                        == PhiSunglassesLensColor.PINK
                        && styledAll.withFaceMaskSettings(styledMask).equals(styledAll)
                        && styledAll.hashCode()
                        == defaultSettings.withSantaHatSettings(straightSanta)
                        .withFaceMaskSettings(styledMask)
                        .withSunglassesSettings(styledSunglasses).hashCode());
        check("face mask colors and sunglasses lens colors expose stable identifiers",
                PhiMaskColor.values().length == 3
                        && PhiMaskColor.fromId("white") == PhiMaskColor.WHITE
                        && PhiMaskColor.fromId("black") == PhiMaskColor.BLACK
                        && PhiMaskColor.fromId("pink") == PhiMaskColor.PINK
                        && PhiSunglassesLensColor.values().length == 4
                        && PhiSunglassesLensColor.fromId("blue")
                        == PhiSunglassesLensColor.BLUE
                        && PhiSunglassesLensColor.fromId("white")
                        == PhiSunglassesLensColor.WHITE
                        && PhiSunglassesLensColor.fromId("black")
                        == PhiSunglassesLensColor.BLACK
                        && PhiSunglassesLensColor.fromId("pink")
                        == PhiSunglassesLensColor.PINK);
        boolean maskRangeRejected = false;
        boolean maskNanRejected = false;
        try {
            new PhiFaceMaskSettings(PhiMaskColor.WHITE, 2.5F);
        } catch (IllegalArgumentException expected) {
            maskRangeRejected = true;
        }
        try {
            new PhiFaceMaskSettings(PhiMaskColor.WHITE, Float.NaN);
        } catch (IllegalArgumentException expected) {
            maskNanRejected = true;
        }
        check("face mask vertical offset stays in range with half-pixel slider steps",
                maskRangeRejected
                        && maskNanRejected
                        && near(PhiFaceMaskSettings.MIN_VERTICAL_OFFSET, -2.0F)
                        && near(PhiFaceMaskSettings.MAX_VERTICAL_OFFSET, 2.0F)
                        && near(PhiFaceMaskSettings.VERTICAL_OFFSET_STEP, 0.5F)
                        && near(PhiFaceMaskSettings.defaults().withVerticalOffset(1.5F)
                        .getVerticalOffset(), 1.5F));
        PhiCosmeticSelection styledEmpty = empty
                .withSantaHatSettings(straightSanta)
                .withFaceMaskSettings(styledMask)
                .withSunglassesSettings(styledSunglasses);
        check("empty selections retain every cosmetic settings group",
                styledEmpty.isEmpty()
                        && !styledEmpty.getSantaHatSettings().isTilted()
                        && styledEmpty.getFaceMaskSettings().equals(styledMask)
                        && styledEmpty.getSunglassesSettings().equals(styledSunglasses));

        File missingConfig = new File(root, "missing.properties");
        check("missing cosmetic config defaults to no cosmetic",
                new PhiCosmeticConfig(missingConfig).load(definitions).isEmpty());

        File validConfig = new File(root, "valid.properties");
        write(validConfig, "schemaVersion=1\nslot.head=headphone\n");
        PhiCosmeticSelection migrated =
                new PhiCosmeticConfig(validConfig).load(definitions);
        check("schema-1 cosmetic config migrates with every setting at its default",
                PhiCosmeticCatalog.HEADPHONE_ID.equals(
                        migrated.getSelectedId(PhiCosmeticSlot.HEAD))
                        && migrated.getSettings().equals(PhiCosmeticSettings.defaults()));

        File settingsConfig = new File(root, "settings.properties");
        write(settingsConfig, "schemaVersion=2\nslot.head=headphone\n"
                + "headphone.color=pink\nheadphone.microphone=false\n");
        PhiCosmeticSelection styled =
                new PhiCosmeticConfig(settingsConfig).load(definitions);
        check("schema-2 cosmetic config restores headphone settings and defaults new groups",
                PhiCosmeticCatalog.HEADPHONE_ID.equals(
                        styled.getSelectedId(PhiCosmeticSlot.HEAD))
                        && styled.getHeadphoneSettings().getColorScheme()
                        == PhiCosmeticColorScheme.PINK
                        && !styled.getHeadphoneSettings().isMicrophoneEnabled()
                        && styled.getSantaHatSettings()
                        .equals(PhiSantaHatSettings.defaults())
                        && styled.getFaceMaskSettings()
                        .equals(PhiFaceMaskSettings.defaults())
                        && styled.getSunglassesSettings()
                        .equals(PhiSunglassesSettings.defaults()));

        File fullSettingsConfig = new File(root, "settings-schema3.properties");
        write(fullSettingsConfig, "schemaVersion=3\nslot.head=mask\n"
                + "headphone.color=black\nheadphone.microphone=false\n"
                + "santa_hat.tilted=false\nmask.color=pink\nmask.offset=-1.5\n"
                + "sunglasses.lensColor=white\n");
        PhiCosmeticSelection fullSettings =
                new PhiCosmeticConfig(fullSettingsConfig).load(definitions);
        check("schema-3 cosmetic config restores every per-cosmetic setting",
                PhiCosmeticCatalog.MASK_ID.equals(
                        fullSettings.getSelectedId(PhiCosmeticSlot.HEAD))
                        && fullSettings.getHeadphoneSettings().getColorScheme()
                        == PhiCosmeticColorScheme.BLACK
                        && !fullSettings.getHeadphoneSettings().isMicrophoneEnabled()
                        && !fullSettings.getSantaHatSettings().isTilted()
                        && fullSettings.getFaceMaskSettings().getColor() == PhiMaskColor.PINK
                        && near(fullSettings.getFaceMaskSettings().getVerticalOffset(), -1.5F)
                        && fullSettings.getSunglassesSettings().getLensColor()
                        == PhiSunglassesLensColor.WHITE);

        boolean newSelectionsRoundTrip = true;
        for (PhiCosmeticDefinition definition :
                Arrays.asList(christmasHat, mask, sunglasses)) {
            File selectionConfig = new File(root, definition.getId() + ".properties");
            write(selectionConfig, "schemaVersion=2\nslot.head=" + definition.getId()
                    + "\nheadphone.color=default\nheadphone.microphone=true\n");
            PhiCosmeticSelection loaded =
                    new PhiCosmeticConfig(selectionConfig).load(definitions);
            if (!definition.getId().equals(
                    loaded.getSelectedId(PhiCosmeticSlot.HEAD))) {
                newSelectionsRoundTrip = false;
            }
        }
        check("schema-2 config persists every new head cosmetic",
                newSelectionsRoundTrip);

        File badSettings = new File(root, "bad-settings.properties");
        write(badSettings, "schemaVersion=2\nslot.head=headphone\n"
                + "headphone.color=missing\nheadphone.microphone=maybe\n");
        PhiCosmeticSelection badSettingsSelection =
                new PhiCosmeticConfig(badSettings).load(definitions);
        check("invalid headphone settings fall back to defaults without clearing selection",
                PhiCosmeticCatalog.HEADPHONE_ID.equals(
                        badSettingsSelection.getSelectedId(PhiCosmeticSlot.HEAD))
                        && badSettingsSelection.getHeadphoneSettings()
                        .equals(PhiHeadphoneSettings.defaults()));

        File badNewSettings = new File(root, "bad-new-settings.properties");
        write(badNewSettings, "schemaVersion=3\nslot.head=mask\n"
                + "headphone.color=default\nheadphone.microphone=true\n"
                + "santa_hat.tilted=false\nmask.color=purple\nmask.offset=1.5\n"
                + "sunglasses.lensColor=green\n");
        PhiCosmeticSelection badNewSelection =
                new PhiCosmeticConfig(badNewSettings).load(definitions);
        check("invalid new settings fall back individually without clearing the selection",
                PhiCosmeticCatalog.MASK_ID.equals(
                        badNewSelection.getSelectedId(PhiCosmeticSlot.HEAD))
                        && !badNewSelection.getSantaHatSettings().isTilted()
                        && badNewSelection.getFaceMaskSettings().getColor() == PhiMaskColor.WHITE
                        && near(badNewSelection.getFaceMaskSettings().getVerticalOffset(), 1.5F)
                        && badNewSelection.getSunglassesSettings().getLensColor()
                        == PhiSunglassesLensColor.BLUE);

        File badMaskOffset = new File(root, "bad-mask-offset.properties");
        write(badMaskOffset, "schemaVersion=3\nslot.head=mask\n"
                + "headphone.color=default\nheadphone.microphone=true\n"
                + "santa_hat.tilted=true\nmask.color=pink\nmask.offset=9.0\n"
                + "sunglasses.lensColor=black\n");
        PhiCosmeticSelection badOffsetSelection =
                new PhiCosmeticConfig(badMaskOffset).load(definitions);
        check("out-of-range face mask offset falls back without disturbing other settings",
                badOffsetSelection.getFaceMaskSettings().getColor() == PhiMaskColor.PINK
                        && near(badOffsetSelection.getFaceMaskSettings().getVerticalOffset(), 0.0F)
                        && badOffsetSelection.getSunglassesSettings().getLensColor()
                        == PhiSunglassesLensColor.BLACK);

        File noneConfig = new File(root, "none.properties");
        write(noneConfig, "schemaVersion=1\nslot.head=none\n");
        check("explicit none cosmetic config remains empty",
                new PhiCosmeticConfig(noneConfig).load(definitions).isEmpty());

        File badSchema = new File(root, "bad-schema.properties");
        write(badSchema, "schemaVersion=4\nslot.head=headphone\n");
        check("unsupported cosmetic config schema falls back to no cosmetic",
                new PhiCosmeticConfig(badSchema).load(definitions).isEmpty());

        File badSchemaText = new File(root, "bad-schema-text.properties");
        write(badSchemaText, "schemaVersion=one\nslot.head=headphone\n");
        check("malformed cosmetic config schema falls back to no cosmetic",
                new PhiCosmeticConfig(badSchemaText).load(definitions).isEmpty());

        File unknownId = new File(root, "unknown-id.properties");
        write(unknownId, "schemaVersion=1\nslot.head=missing_cosmetic\n");
        check("unknown cosmetic identifier falls back to no cosmetic",
                new PhiCosmeticConfig(unknownId).load(definitions).isEmpty());

        File unknownSlot = new File(root, "unknown-slot.properties");
        write(unknownSlot, "schemaVersion=2\nslot.arm=headphone\n");
        check("unknown cosmetic slot falls back to no cosmetic",
                new PhiCosmeticConfig(unknownSlot).load(definitions).isEmpty());

        File malformedConfig = new File(root, "malformed.properties");
        write(malformedConfig, "schemaVersion=2\nslot.head=\\u12ZZ\n");
        check("malformed cosmetic properties fall back to no cosmetic",
                new PhiCosmeticConfig(malformedConfig).load(definitions).isEmpty());

        File atomicFile = new File(root, "atomic-cosmetics.properties");
        PhiCosmeticManager manager = new PhiCosmeticManager(builtIn,
                new PhiCosmeticConfig(atomicFile));
        manager.init();
        check("new cosmetic manager starts with no cosmetic", manager.getSelection().isEmpty());
        check("cosmetic selection saves through the manager",
                manager.select(PhiCosmeticSlot.HEAD, PhiCosmeticCatalog.HEADPHONE_ID));
        String atomicText = new String(Files.readAllBytes(atomicFile.toPath()),
                StandardCharsets.UTF_8);
        check("cosmetic config writes schema and stable identifier",
                atomicText.contains("schemaVersion=3")
                        && atomicText.contains("slot.head=headphone")
                        && atomicText.contains("headphone.color=default")
                        && atomicText.contains("headphone.microphone=true")
                        && atomicText.contains("santa_hat.tilted=true")
                        && atomicText.contains("mask.color=white")
                        && atomicText.contains("mask.offset=0.0")
                        && atomicText.contains("sunglasses.lensColor=blue"));
        boolean noTemporary = true;
        File[] siblings = root.listFiles();
        if (siblings != null) {
            for (File sibling : siblings) {
                if (sibling.getName().startsWith(atomicFile.getName() + ".")
                        && sibling.getName().endsWith(".tmp")) {
                    noTemporary = false;
                }
            }
        }
        check("cosmetic config atomic save leaves no temporary sibling", noTemporary);
        PhiCosmeticManager reload = new PhiCosmeticManager(builtIn,
                new PhiCosmeticConfig(atomicFile));
        reload.init();
        check("saved cosmetic selection survives a fresh manager",
                PhiCosmeticCatalog.HEADPHONE_ID.equals(
                        reload.getSelectedId(PhiCosmeticSlot.HEAD)));

        File switchFile = new File(root, "new-cosmetics.properties");
        PhiCosmeticManager switchManager = new PhiCosmeticManager(builtIn,
                new PhiCosmeticConfig(switchFile));
        switchManager.init();
        boolean switchedThroughNewCatalog = true;
        for (String id : Arrays.asList(PhiCosmeticCatalog.CHRISTMAS_HAT_ID,
                PhiCosmeticCatalog.MASK_ID, PhiCosmeticCatalog.SUNGLASSES_ID)) {
            switchedThroughNewCatalog &= switchManager.select(PhiCosmeticSlot.HEAD, id)
                    && id.equals(switchManager.getSelectedId(PhiCosmeticSlot.HEAD));
        }
        PhiCosmeticManager switchReload = new PhiCosmeticManager(builtIn,
                new PhiCosmeticConfig(switchFile));
        switchReload.init();
        check("manager switches across the new head cosmetics and persists the last choice",
                switchedThroughNewCatalog
                        && PhiCosmeticCatalog.SUNGLASSES_ID.equals(
                        switchReload.getSelectedId(PhiCosmeticSlot.HEAD)));

        File settingsFile = new File(root, "settings-persistence.properties");
        PhiCosmeticManager settingsManager = new PhiCosmeticManager(builtIn,
                new PhiCosmeticConfig(settingsFile));
        settingsManager.init();
        settingsManager.select(PhiCosmeticSlot.HEAD, PhiCosmeticCatalog.HEADPHONE_ID);
        check("headphone color saves through the manager",
                settingsManager.setHeadphoneColorScheme(PhiCosmeticColorScheme.PINK));
        check("headphone microphone saves through the manager",
                settingsManager.setHeadphoneMicrophone(false));
        String settingsText = new String(Files.readAllBytes(settingsFile.toPath()),
                StandardCharsets.UTF_8);
        check("cosmetic config writes multi-tone headphone settings",
                settingsText.contains("headphone.color=pink")
                        && settingsText.contains("headphone.microphone=false"));
        PhiCosmeticManager settingsReload = new PhiCosmeticManager(builtIn,
                new PhiCosmeticConfig(settingsFile));
        settingsReload.init();
        check("headphone settings survive a fresh manager",
                settingsReload.getHeadphoneSettings().getColorScheme()
                        == PhiCosmeticColorScheme.PINK
                        && !settingsReload.getHeadphoneSettings().isMicrophoneEnabled());
        check("headphone settings reset restores defaults",
                settingsReload.resetHeadphoneSettings()
                        && settingsReload.getHeadphoneSettings()
                        .equals(PhiHeadphoneSettings.defaults()));

        File newSettingsFile = new File(root, "new-settings-persistence.properties");
        PhiCosmeticManager newSettingsManager = new PhiCosmeticManager(builtIn,
                new PhiCosmeticConfig(newSettingsFile));
        newSettingsManager.init();
        check("new cosmetic settings manager fixture selects the mask",
                newSettingsManager.select(PhiCosmeticSlot.HEAD, PhiCosmeticCatalog.MASK_ID));
        check("Santa hat tilt saves through the manager",
                newSettingsManager.setSantaHatTilted(false)
                        && !newSettingsManager.getSantaHatSettings().isTilted());
        check("face mask color and offset save through the manager",
                newSettingsManager.setFaceMaskColor(PhiMaskColor.PINK)
                        && newSettingsManager.setFaceMaskVerticalOffset(-1.5F)
                        && newSettingsManager.getFaceMaskSettings().getColor()
                        == PhiMaskColor.PINK
                        && near(newSettingsManager.getFaceMaskSettings()
                        .getVerticalOffset(), -1.5F));
        check("face mask offset rejects values outside the slider range",
                !newSettingsManager.setFaceMaskVerticalOffset(2.5F)
                        && !newSettingsManager.setFaceMaskVerticalOffset(Float.NaN)
                        && !newSettingsManager.setFaceMaskVerticalOffset(
                        Float.POSITIVE_INFINITY)
                        && near(newSettingsManager.getFaceMaskSettings()
                        .getVerticalOffset(), -1.5F));
        check("sunglasses lens color saves through the manager",
                newSettingsManager.setSunglassesLensColor(PhiSunglassesLensColor.PINK)
                        && newSettingsManager.getSunglassesSettings().getLensColor()
                        == PhiSunglassesLensColor.PINK);
        String newSettingsText = new String(Files.readAllBytes(newSettingsFile.toPath()),
                StandardCharsets.UTF_8);
        check("cosmetic config writes every new setting in schema 3",
                newSettingsText.contains("schemaVersion=3")
                        && newSettingsText.contains("slot.head=mask")
                        && newSettingsText.contains("santa_hat.tilted=false")
                        && newSettingsText.contains("mask.color=pink")
                        && newSettingsText.contains("mask.offset=-1.5")
                        && newSettingsText.contains("sunglasses.lensColor=pink"));

        PhiCosmeticManager newSettingsReload = new PhiCosmeticManager(builtIn,
                new PhiCosmeticConfig(newSettingsFile));
        newSettingsReload.init();
        check("new cosmetic settings survive a fresh manager",
                PhiCosmeticCatalog.MASK_ID.equals(
                        newSettingsReload.getSelectedId(PhiCosmeticSlot.HEAD))
                        && !newSettingsReload.getSantaHatSettings().isTilted()
                        && newSettingsReload.getFaceMaskSettings().getColor()
                        == PhiMaskColor.PINK
                        && near(newSettingsReload.getFaceMaskSettings()
                        .getVerticalOffset(), -1.5F)
                        && newSettingsReload.getSunglassesSettings().getLensColor()
                        == PhiSunglassesLensColor.PINK);
        check("each new cosmetic reset restores only its own defaults",
                newSettingsReload.resetSantaHatSettings()
                        && newSettingsReload.getSantaHatSettings()
                        .equals(PhiSantaHatSettings.defaults())
                        && newSettingsReload.getFaceMaskSettings().getColor()
                        == PhiMaskColor.PINK
                        && newSettingsReload.resetFaceMaskSettings()
                        && newSettingsReload.getFaceMaskSettings()
                        .equals(PhiFaceMaskSettings.defaults())
                        && newSettingsReload.getSunglassesSettings().getLensColor()
                        == PhiSunglassesLensColor.PINK
                        && newSettingsReload.resetSunglassesSettings()
                        && newSettingsReload.getSunglassesSettings()
                        .equals(PhiSunglassesSettings.defaults()));

        check("profile-style no-save apply changes only runtime state",
                reload.applySelectionWithoutSaving(PhiCosmeticSelection.none())
                        && reload.getSelection().isEmpty()
                        && new String(Files.readAllBytes(atomicFile.toPath()),
                        StandardCharsets.UTF_8).contains("slot.head=headphone"));
        check("profile-style persist writes the runtime snapshot", reload.persistSelection());
        PhiCosmeticManager persistedReload = new PhiCosmeticManager(builtIn,
                new PhiCosmeticConfig(atomicFile));
        persistedReload.init();
        check("persisted runtime snapshot reloads as no cosmetic",
                persistedReload.getSelection().isEmpty());

        File blockedFile = new File(root, "blocked-cosmetics.properties");
        write(blockedFile, "schemaVersion=1\nslot.head=headphone\n");
        PhiCosmeticManager blocked = new PhiCosmeticManager(builtIn,
                new PhiCosmeticConfig(blockedFile));
        blocked.init();
        Files.deleteIfExists(blockedFile.toPath());
        check("blocked cosmetic config path is created", blockedFile.mkdir());
        check("failed cosmetic save keeps the previous runtime selection",
                !blocked.select(PhiCosmeticSlot.HEAD, PhiCosmeticSelection.NONE)
                        && PhiCosmeticCatalog.HEADPHONE_ID.equals(
                        blocked.getSelectedId(PhiCosmeticSlot.HEAD)));
        check("failed headphone setting save keeps the previous runtime settings",
                !blocked.setHeadphoneColorScheme(PhiCosmeticColorScheme.BLACK)
                        && blocked.getHeadphoneSettings()
                        .equals(PhiHeadphoneSettings.defaults()));
        check("failed new setting saves keep the previous runtime settings",
                !blocked.setSantaHatTilted(false)
                        && !blocked.setFaceMaskColor(PhiMaskColor.BLACK)
                        && !blocked.setFaceMaskVerticalOffset(1.0F)
                        && !blocked.setSunglassesLensColor(PhiSunglassesLensColor.PINK)
                        && blocked.getSantaHatSettings().isTilted()
                        && blocked.getFaceMaskSettings().equals(PhiFaceMaskSettings.defaults())
                        && blocked.getSunglassesSettings()
                        .equals(PhiSunglassesSettings.defaults()));
        check("unknown cosmetic selection requests are rejected",
                !blocked.select(PhiCosmeticSlot.HEAD, "not_registered"));
    }

    private static void checkCosmeticRendering() throws Exception {
        PhiCosmeticDefinition headphone =
                PhiCosmeticCatalog.builtIn().findById(PhiCosmeticCatalog.HEADPHONE_ID);
        check("cosmetic render policy accepts the local headphone without a helmet",
                headphone != null
                        && PhiCosmeticRenderPolicy.shouldRender(true, false, false,
                        headphone, false));
        check("cosmetic render policy stays on the local player",
                headphone != null
                        && !PhiCosmeticRenderPolicy.shouldRender(false, false, false,
                        headphone, false));
        check("cosmetic render policy hides invisible players",
                headphone != null
                        && !PhiCosmeticRenderPolicy.shouldRender(true, true, false,
                        headphone, false));
        check("cosmetic render policy hides spectator players",
                headphone != null
                        && !PhiCosmeticRenderPolicy.shouldRender(true, false, true,
                        headphone, false));
        check("cosmetic render policy ignores an empty selection",
                !PhiCosmeticRenderPolicy.shouldRender(true, false, false, null, false));
        check("cosmetic render policy hides helmet-conflicting headwear",
                headphone != null
                        && !PhiCosmeticRenderPolicy.shouldRender(true, false, false,
                        headphone, true));
        boolean newHeadCosmeticsFollowTheSamePolicy = true;
        for (String id : Arrays.asList(PhiCosmeticCatalog.CHRISTMAS_HAT_ID,
                PhiCosmeticCatalog.MASK_ID, PhiCosmeticCatalog.SUNGLASSES_ID)) {
            PhiCosmeticDefinition definition =
                    PhiCosmeticCatalog.builtIn().findById(id);
            newHeadCosmeticsFollowTheSamePolicy &=
                    definition != null
                            && PhiCosmeticRenderPolicy.shouldRender(true, false, false,
                            definition, false)
                            && !PhiCosmeticRenderPolicy.shouldRender(true, false, false,
                            definition, true)
                            && !PhiCosmeticRenderPolicy.shouldRender(true, true, false,
                            definition, false)
                            && !PhiCosmeticRenderPolicy.shouldRender(false, false, false,
                            definition, false);
        }
        check("all three new head cosmetics share the local visibility and helmet policy",
                newHeadCosmeticsFollowTheSamePolicy);

        PhiCosmeticDefinition helmetSafe = new PhiCosmeticDefinition("helmet_safe",
                PhiCosmeticSlot.HEAD, "cosmetic.helmet_safe.name", 30, false,
                headphone.getModelResource(), headphone.getIconResource(),
                headphone.getModel());
        check("cosmetic render policy preserves definitions that allow helmets",
                PhiCosmeticRenderPolicy.shouldRender(true, false, false,
                        helmetSafe, true));
        check("cosmetic render policy supports only implemented slots",
                PhiCosmeticRenderPolicy.isSupportedSlot(PhiCosmeticSlot.HEAD)
                        && !PhiCosmeticRenderPolicy.isSupportedSlot(null));

        String mixinConfig = readSource("src/main/resources/mixins.phiclient.json");
        check("cosmetic render mixins are registered",
                mixinConfig.contains("\"MixinRendererLivingEntityLayers\"")
                        && mixinConfig.contains("\"MixinRenderPlayer\""));

        String playerMixin = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "injection/mixin/mixins/MixinRenderPlayer.java");
        check("player renderer installs one cosmetic layer for both arm models",
                playerMixin.contains(
                        "\"<init>(Lnet/minecraft/client/renderer/entity/RenderManager;Z)V\"")
                        && playerMixin.contains("at = @At(\"RETURN\")")
                        && playerMixin.contains("new PhiCosmeticLayer(renderer)")
                        && playerMixin.contains("phi$addLayer"));

        String layerInvoker = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "injection/mixin/mixins/MixinRendererLivingEntityLayers.java");
        check("cosmetic invoker targets vanilla addLayer",
                layerInvoker.contains("@Invoker(\"addLayer\")")
                        && layerInvoker.contains("MixinRendererLivingEntityLayers")
                        && layerInvoker.contains("RendererLivingEntity"));

        String layer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "management/cosmetic/PhiCosmeticLayer.java");
        int sneakingOffset = layer.indexOf(
                "GlStateManager.translate(0.0F, 0.2F, 0.0F)");
        int headTransform = layer.indexOf("bipedHead.postRender(MODEL_SCALE)");
        check("cosmetic layer follows vanilla player poses and offsets the face mask",
                layer.contains("if (player.isSneaking())")
                        && sneakingOffset >= 0
                        && headTransform > sneakingOffset
                        && layer.contains("MODEL_SCALE = 0.0625F")
                        && layer.contains(
                        "definition.getModel().render(MODEL_SCALE, settings)")
                        && layer.contains("PhiCosmeticCatalog.MASK_ID.equals(definition.getId())")
                        && layer.contains("settings.getFaceMaskSettings()")
                        && layer.contains(".getVerticalOffset() * MODEL_SCALE"));
        check("cosmetic layer preserves GL state through the shared manager",
                layer.contains("GlStateManager.pushMatrix()")
                        && layer.contains("GlStateManager.popMatrix()")
                        && layer.contains("finally")
                        && layer.contains("PhiCosmeticTextures.textureLocation(definition, settings)")
                        && layer.contains("GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F)")
                        && !layer.contains("glPushAttrib")
                        && !layer.contains("glPopAttrib"));
        int texturePrepare =
                layer.indexOf("PhiCosmeticTextures.ensureLoaded(definition, settings)");
        int textureBind =
                layer.indexOf("PhiCosmeticTextures.textureLocation(definition, settings)");
        check("cosmetic layer registers the classpath texture before binding",
                texturePrepare >= 0 && textureBind > texturePrepare);

        String textureBridge = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "management/cosmetic/PhiCosmeticTextures.java");
        check("cosmetic texture bridge bypasses the limited vanilla resource domains",
                textureBridge.contains("new DynamicTexture(image)")
                        && textureBridge.contains("textures.loadTexture(location")
                        && textureBridge.contains("ResourceUtils.openStream(")
                        && textureBridge.contains("textureResource(definition")
                        && textureBridge.contains("TextureUtil.missingTexture")
                        && !textureBridge.contains("new SimpleTexture(")
                        && !textureBridge.contains("getResource(location)"));
        check("cosmetic layer isolates rendering failures per cosmetic",
                layer.contains("catch (RuntimeException exception)")
                        && layer.contains("loggedFailures.add(definition.getId())")
                        && layer.contains("PhiLogger.error("));
        check("cosmetic layer applies local-player, visibility and helmet policies",
                layer.contains("player == minecraft.thePlayer")
                        && layer.contains("player.isInvisible()")
                        && layer.contains("player.isSpectator()")
                        && layer.contains("getCurrentArmor(3)")
                        && layer.contains("PhiCosmeticRenderPolicy.shouldRender("));

        String client = readSource(
                "src/main/java/org/dpdns/syscrashed/phiclient/PhiClient.java");
        int cosmeticInit = client.indexOf("new PhiCosmeticManager()");
        int profileInit = client.indexOf("new PhiProfileManager(");
        check("cosmetic manager initializes before profile capture",
                cosmeticInit >= 0
                        && profileInit > cosmeticInit
                        && client.contains("registerService(PhiCosmeticManager.class")
                        && client.contains("cosmeticManager.init();"));
    }

    private static void checkCosmeticsPage() throws Exception {
        check("complete Cosmetics page geometry regression", CosmeticsLayoutCheck.run());

        String icon = readSource(
                "src/main/resources/assets/phiclient/images/icon-cosmetics.svg");
        String noneIcon = readSource(
                "src/main/resources/assets/phiclient/images/icon-cosmetics-none.svg");
        String christmasHatIcon = readSource(
                "src/main/resources/assets/phiclient/images/icon-christmas-hat.svg");
        String maskIcon = readSource(
                "src/main/resources/assets/phiclient/images/icon-face-mask.svg");
        String sunglassesIcon = readSource(
                "src/main/resources/assets/phiclient/images/icon-sunglasses.svg");
        String icons = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/icon/"
                + "PhiIcons.java");
        check("cosmetics navigation icon uses the normalized headphones SVG",
                icon.contains("lucide-headphones")
                        && icon.contains("viewBox=\"0 0 24 24\"")
                        && icon.contains("stroke-width=\"1.98\"")
                        && icon.contains("stroke-linecap=\"round\"")
                        && icon.contains("stroke-linejoin=\"round\"")
                        && icons.contains("COSMETICS(\"icon-cosmetics.svg\")"));
        check("cosmetic None icon uses the normalized ban SVG",
                noneIcon.contains("lucide-ban")
                        && noneIcon.contains("<circle")
                        && noneIcon.contains("stroke-width=\"1.98\"")
                        && icons.contains("COSMETICS_NONE(\"icon-cosmetics-none.svg\")")
                        && icons.contains("public static PhiIcon iconForResource("));
        check("new cosmetic icons use the approved 24px vector assets",
                normalizedFilledIcon(christmasHatIcon)
                        && christmasHatIcon.contains("M14.997 19H5.96")
                        && normalizedLineIcon(maskIcon) && simpleMaskOutline(maskIcon)
                        && normalizedLineIcon(sunglassesIcon)
                        && sunglassesIcon.contains("lucide-glasses")
                        && sunglassesIcon.contains("<circle cx=\"6\" cy=\"15\" r=\"4\"/>")
                        && sunglassesIcon.contains("<circle cx=\"18\" cy=\"15\" r=\"4\"/>")
                        && icons.contains("iconForResource(String resourcePath)"));

        String hub = readSource(
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/GuiPhiHub.java");
        int home = hub.indexOf("this.categories.add(home);");
        int modules = hub.indexOf("this.categories.add(modules);");
        int cosmetics = hub.indexOf("this.categories.add(new CosmeticsCategory());");
        int music = hub.indexOf("this.categories.add(new MusicCategory());");
        int settings = hub.indexOf("this.categories.add(new SettingsCategory());");
        int profile = hub.indexOf("this.categories.add(new ProfileCategory());");
        check("cosmetics is an independent primary navigation category",
                home >= 0 && modules > home && cosmetics > modules && music > cosmetics
                        && settings > music && profile > settings);

        String category = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "screen/category/CosmeticsCategory.java");
        check("cosmetics page uses its own icon and stable page name",
                category.contains("extends PhiCategory")
                        && category.contains("super(\"Cosmetics\", PhiIcons.COSMETICS)")
                        && !category.contains("PhiModule"));
        check("cosmetics page clips its responsive grid inside the content band",
                category.contains("CosmeticsLayout")
                        && category.contains("NvgScope.pushSkewed(")
                        && category.contains("nvg.intersectScissor(")
                        && category.contains("PhiScrollState")
                        && category.contains("new CosmeticsSettingsView")
                        && category.contains("settingsTransition"));
        check("cosmetics page saves choices through the manager before selection changes",
                category.contains("manager.select(PhiCosmeticSlot.HEAD")
                        && category.contains("manager.clear(PhiCosmeticSlot.HEAD")
                        && category.contains("if (!saved)")
                        && category.contains("settings.save_failed")
                        && category.contains("syncSelection()"));
        check("cosmetics page draws directly on the Hub content area",
                !category.contains("PhiTheme.level2()"));
        check("cosmetics page asks the catalog which definitions are configurable",
                category.contains("PhiCosmeticCatalog.isConfigurable(definition)")
                        && !category.contains("HEADPHONE_ID.equals(definition.getId())"));

        String card = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/"
                + "category/cosmetics/PhiCosmeticCard.java");
        check("cosmetic cards reuse shared line icons with hover and selected state",
                card.contains("this.artworkIcon.draw(")
                        && card.contains("PhiTheme.level5()")
                        && card.contains("CHECK_ICON.draw(")
                        && card.contains("PhiSkew.leftEdgeAt(")
                        && card.contains("PhiSkew.rightEdgeAt(")
                        && card.contains("PhiIcons.MORE_SETTINGS.draw(")
                        && card.contains("insideGear(")
                        && !card.contains("getPressScale(")
                        && !card.contains("drawSkewBackground")
                        && !card.contains("getRasterImage(")
                        && !card.contains("previewResource")
                        && !card.contains("PhiCrossIcon"));
        check("cosmetic artwork is centered on the whole card",
                card.contains("PhiSkew.centerX(this.x, this.width, this.height)")
                        && card.contains("PhiSkew.centerY(this.y, this.height)"));
        check("cosmetics page maps catalog and None entries to shared icons",
                category.contains("PhiIcons.COSMETICS_NONE")
                        && category.contains(
                        "PhiIcons.iconForResource(definition.getIconResource())"));
        String catalog = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "management/cosmetic/PhiCosmeticCatalog.java");
        String definition = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "management/cosmetic/PhiCosmeticDefinition.java");
        check("cartoon headphone preview asset and references are removed",
                !Files.exists(projectRoot().resolve(
                        "src/main/resources/assets/phiclient/cosmetics/headphone/preview.png"))
                        && !catalog.contains("preview.png")
                        && !definition.contains("previewResource")
                        && !category.contains("preview.png"));
        check("catalog registers the approved Santa hat, face mask and sunglasses",
                catalog.contains("CHRISTMAS_HAT_ID = \"christmas_hat\"")
                        && catalog.contains("MASK_ID = \"mask\"")
                        && catalog.contains("SUNGLASSES_ID = \"sunglasses\"")
                        && catalog.contains("HEADPHONE_ID.equals(id)")
                        && catalog.contains("CHRISTMAS_HAT_ID.equals(id)")
                        && catalog.contains("MASK_ID.equals(id)")
                        && catalog.contains("SUNGLASSES_ID.equals(id)"));

        String settingsView = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "screen/category/cosmetics/CosmeticsSettingsView.java");
        check("headphone settings reuse module controls and manager persistence",
                settingsView.contains(
                        "new ModuleChoiceSettingRow<PhiCosmeticColorScheme>")
                        && settingsView.contains("new ModuleSettingsRow(HEADPHONE_NAMESPACE")
                        && settingsView.contains("setHeadphoneColorScheme(")
                        && settingsView.contains("setHeadphoneMicrophone(")
                        && settingsView.contains("resetHeadphoneSettings()")
                        && settingsView.contains("cosmetics.settings.summary"));
        check("new cosmetic settings expose the requested controls and manager actions",
                settingsView.contains("new ModuleSettingsRow(SANTA_HAT_NAMESPACE")
                        && settingsView.contains(
                        "new ModuleChoiceSettingRow<PhiMaskColor>")
                        && settingsView.contains("new ModuleNumberSettingRow(MASK_NAMESPACE")
                        && settingsView.contains(
                        "new ModuleChoiceSettingRow<PhiSunglassesLensColor>")
                        && settingsView.contains("setSantaHatTilted(")
                        && settingsView.contains("setFaceMaskColor(")
                        && settingsView.contains("setFaceMaskVerticalOffset(")
                        && settingsView.contains("setSunglassesLensColor(")
                        && settingsView.contains("resetSantaHatSettings()")
                        && settingsView.contains("resetFaceMaskSettings()")
                        && settingsView.contains("resetSunglassesSettings()"));
        check("headphone exposes four named layered color schemes",
                PhiCosmeticColorScheme.values().length == 4
                        && PhiCosmeticColorScheme.fromId("default")
                        == PhiCosmeticColorScheme.DEFAULT
                        && PhiCosmeticColorScheme.fromId("black")
                        == PhiCosmeticColorScheme.BLACK
                        && PhiCosmeticColorScheme.fromId("white")
                        == PhiCosmeticColorScheme.WHITE
                        && PhiCosmeticColorScheme.fromId("pink")
                        == PhiCosmeticColorScheme.PINK);

        String[] languageFiles = {"en_US.lang", "zh_CN.lang", "ja_JP.lang"};
        boolean keysPresent = true;
        for (String languageFile : languageFiles) {
            String table = readSource("src/main/resources/assets/phiclient/lang/" + languageFile);
            keysPresent &= table.contains("category.cosmetics.title=")
                    && table.contains("cosmetics.home.summary=")
                    && table.contains("cosmetics.none.name=")
                    && table.contains("cosmetic.headphone.name=")
                    && table.contains("cosmetic.christmas_hat.name=")
                    && table.contains("cosmetic.mask.name=")
                    && table.contains("cosmetic.sunglasses.name=")
                    && table.contains("cosmetics.settings.summary=")
                    && table.contains("cosmetics.settings.reset=")
                    && table.contains("setting.headphone.color.name=")
                    && table.contains("setting.headphone.color.option.pink=")
                    && table.contains("setting.headphone.microphone.name=")
                    && table.contains("setting.santa_hat.tilted.name=")
                    && table.contains("setting.santa_hat.tilted.description=")
                    && table.contains("setting.mask.color.name=")
                    && table.contains("setting.mask.color.description=")
                    && table.contains("setting.mask.color.option.white=")
                    && table.contains("setting.mask.color.option.black=")
                    && table.contains("setting.mask.color.option.pink=")
                    && table.contains("setting.mask.offset.name=")
                    && table.contains("setting.mask.offset.description=")
                    && table.contains("setting.sunglasses.lensColor.name=")
                    && table.contains("setting.sunglasses.lensColor.description=")
                    && table.contains("setting.sunglasses.lensColor.option.blue=")
                    && table.contains("setting.sunglasses.lensColor.option.white=")
                    && table.contains("setting.sunglasses.lensColor.option.black=")
                    && table.contains("setting.sunglasses.lensColor.option.pink=");
        }
        check("cosmetics language keys are defined in all three languages", keysPresent);
        check("cosmetics navigation uses the planned localized display names",
                readSource("src/main/resources/assets/phiclient/lang/en_US.lang")
                        .contains("category.cosmetics.title=Cosmetics")
                        && readSource("src/main/resources/assets/phiclient/lang/zh_CN.lang")
                        .contains("category.cosmetics.title=饰品")
                        && readSource("src/main/resources/assets/phiclient/lang/ja_JP.lang")
                        .contains("category.cosmetics.title=コスメティック"));
        check("new cosmetic names are localized in all three languages",
                readSource("src/main/resources/assets/phiclient/lang/en_US.lang")
                        .contains("cosmetic.christmas_hat.name=Santa Hat")
                        && readSource("src/main/resources/assets/phiclient/lang/en_US.lang")
                        .contains("cosmetic.mask.name=Face Mask")
                        && readSource("src/main/resources/assets/phiclient/lang/en_US.lang")
                        .contains("cosmetic.sunglasses.name=Sunglasses")
                        && readSource("src/main/resources/assets/phiclient/lang/zh_CN.lang")
                        .contains("cosmetic.christmas_hat.name=圣诞帽")
                        && readSource("src/main/resources/assets/phiclient/lang/zh_CN.lang")
                        .contains("cosmetic.mask.name=口罩")
                        && readSource("src/main/resources/assets/phiclient/lang/zh_CN.lang")
                        .contains("cosmetic.sunglasses.name=墨镜")
                        && readSource("src/main/resources/assets/phiclient/lang/ja_JP.lang")
                        .contains("cosmetic.christmas_hat.name=サンタハット")
                        && readSource("src/main/resources/assets/phiclient/lang/ja_JP.lang")
                        .contains("cosmetic.mask.name=フェイスマスク")
                        && readSource("src/main/resources/assets/phiclient/lang/ja_JP.lang")
                        .contains("cosmetic.sunglasses.name=サングラス"));
    }

    private static PhiCosmeticModel loadCosmeticModel(String json, boolean textureExists) {
        final boolean resourceExists = textureExists;
        PhiCosmeticModelLoader.ResourceResolver resolver =
                new PhiCosmeticModelLoader.ResourceResolver() {
                    @Override
                    public boolean exists(String classpathPath) {
                        return resourceExists;
                    }
                };
        return PhiCosmeticModelLoader.load(
                new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)),
                "check", resolver);
    }

    private static PhiCosmeticModelLoader.ResourceResolver alwaysExistingCosmeticResources() {
        return new PhiCosmeticModelLoader.ResourceResolver() {
            @Override
            public boolean exists(String classpathPath) {
                return true;
            }
        };
    }

    private static boolean bundledCosmeticMatches(PhiCosmeticDefinition definition,
                                                  String id, String nameKey, int renderOrder,
                                                  String iconName) {
        return definition != null
                && id.equals(definition.getId())
                && definition.getSlot() == PhiCosmeticSlot.HEAD
                && nameKey.equals(definition.getNameKey())
                && definition.getRenderOrder() == renderOrder
                && definition.isHideWithHelmet()
                && ("/assets/phiclient/cosmetics/" + id + "/model.json").equals(
                definition.getModelResource())
                && "phiclient".equals(definition.getTexture().getResourceDomain())
                && ("textures/cosmetics/" + id + ".png").equals(
                definition.getTexture().getResourcePath())
                && ("/assets/phiclient/textures/cosmetics/" + id + ".png").equals(
                definition.getTextureResource())
                && ("/assets/phiclient/images/" + iconName).equals(
                definition.getIconResource());
    }

    private static boolean normalizedLineIcon(String source) {
        return source.contains("viewBox=\"0 0 24 24\"")
                && source.contains("stroke=\"currentColor\"")
                && source.contains("stroke-width=\"1.98\"")
                && source.contains("stroke-linecap=\"round\"")
                && source.contains("stroke-linejoin=\"round\"");
    }

    private static boolean normalizedFilledIcon(String source) {
        return source.contains("viewBox=\"0 0 24 24\"")
                && source.contains("fill=\"currentColor\"")
                && source.contains("<path");
    }

    private static boolean simpleMaskOutline(String source) {
        int firstPath = source.indexOf("<path");
        int secondPath = source.indexOf("<path", firstPath + 1);
        return firstPath >= 0 && secondPath < 0
                && !source.contains("<circle")
                && !source.contains("<line")
                && !source.contains("<polyline")
                && !source.contains("<polygon")
                && !source.contains("<ellipse")
                && source.contains(
                "M5 8.5C8 7.5 9.5 7 12 7s4 .5 7 1.5v5c0 3-3.5 5.5-7 5.5"
                        + "s-7-2.5-7-5.5Z")
                && source.contains("M5 9a3 3 0 0 0 0 5.5")
                && source.contains("M19 9a3 3 0 0 1 0 5.5")
                && source.contains("m-10-3h6m-6 3h6");
    }

    private static boolean staticCosmeticModelMatches(PhiCosmeticDefinition definition,
                                                      int parts, int boxes, int roots)
            throws Exception {
        PhiCosmeticModel model = definition != null ? definition.getModel() : null;
        if (model == null || model.getAttachSlot() != PhiCosmeticSlot.HEAD
                || model.getTextureWidth() != 64 || model.getTextureHeight() != 64
                || model.getPartCount() != parts || model.getBoxCount() != boxes
                || model.getRootParts().size() != roots
                || model.getBoxCount(false) != boxes) {
            return false;
        }
        Field rootField = PhiCosmeticModel.class.getDeclaredField("rootRenderers");
        rootField.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<ModelRenderer> renderers = (List<ModelRenderer>) rootField.get(model);
        if (renderers == null || renderers.size() != roots) {
            return false;
        }
        int renderedBoxes = 0;
        for (ModelRenderer renderer : renderers) {
            renderedBoxes += rendererBoxCount(renderer);
        }
        return renderedBoxes == boxes;
    }

    private static boolean cosmeticRendererTreeMatches(PhiCosmeticModel model,
                                                       String fieldName,
                                                       boolean expectRotation)
            throws Exception {
        if (model == null) {
            return false;
        }
        Field rootsField = PhiCosmeticModel.class.getDeclaredField(fieldName);
        rootsField.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<ModelRenderer> roots = (List<ModelRenderer>) rootsField.get(model);
        if (roots == null || roots.isEmpty()) {
            return false;
        }
        int renderedBoxes = 0;
        boolean allZero = true;
        boolean anyRotated = false;
        for (ModelRenderer root : roots) {
            renderedBoxes += rendererBoxCount(root);
            allZero &= rendererTreeAllRotationsZero(root);
            anyRotated |= rendererTreeHasNonZeroRotation(root);
        }
        return renderedBoxes == model.getBoxCount()
                && (expectRotation ? anyRotated : allZero);
    }

    private static boolean rendererTreeAllRotationsZero(ModelRenderer renderer) {
        if (renderer == null) {
            return true;
        }
        if (Math.abs(renderer.rotateAngleX) > 0.0001F
                || Math.abs(renderer.rotateAngleY) > 0.0001F
                || Math.abs(renderer.rotateAngleZ) > 0.0001F) {
            return false;
        }
        if (renderer.childModels != null) {
            for (ModelRenderer child : renderer.childModels) {
                if (!rendererTreeAllRotationsZero(child)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean rendererTreeHasNonZeroRotation(ModelRenderer renderer) {
        if (renderer == null) {
            return false;
        }
        if (Math.abs(renderer.rotateAngleX) > 0.0001F
                || Math.abs(renderer.rotateAngleY) > 0.0001F
                || Math.abs(renderer.rotateAngleZ) > 0.0001F) {
            return true;
        }
        if (renderer.childModels != null) {
            for (ModelRenderer child : renderer.childModels) {
                if (rendererTreeHasNonZeroRotation(child)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean approvedStaticCosmeticGeometryMatches(
            PhiCosmeticDefinition christmasHat, PhiCosmeticDefinition mask,
            PhiCosmeticDefinition sunglasses) {
        if (christmasHat == null || mask == null || sunglasses == null) {
            return false;
        }

        List<PhiCosmeticModel.Part> santaRoots =
                christmasHat.getModel().getRootParts();
        PhiCosmeticModel.Part brim =
                findCosmeticPart(santaRoots, "brim");
        boolean santaLayeredModel = brim != null
                && near(brim.getRotationZ(), 0.0F)
                && near(brim.getPivotY(), -8.0F)
                && santaBrimCoversHeadShell(brim)
                && santaTaperedCrownMatches(santaRoots);

        boolean maskMatches = maskModelMatches(mask);

        List<PhiCosmeticModel.Part> glassesRoots =
                sunglasses.getModel().getRootParts();
        PhiCosmeticModel.Part front =
                findCosmeticPart(glassesRoots, "front");
        PhiCosmeticModel.Part leftTemple =
                findCosmeticPart(glassesRoots, "left_temple");
        PhiCosmeticModel.Part rightTemple =
                findCosmeticPart(glassesRoots, "right_temple");
        boolean foreheadGlasses = front != null && leftTemple != null && rightTemple != null
                && glassesRoots.size() == 3
                && front.getBoxes().size() == 7
                && near(front.getPivotY(), -7.8F)
                && near(front.getPivotZ(), -4.5F)
                && near(front.getRotationX(), -18.0F)
                && near(front.getRotationZ(), 0.0F)
                && glassesTempleRestsOnEar(leftTemple, -5.0F)
                && glassesTempleRestsOnEar(rightTemple, 4.0F);
        if (foreheadGlasses) {
            PhiCosmeticModel.Box leftLens = front.getBoxes().get(5);
            float lensTop = front.getPivotY() + leftLens.getOriginY();
            float lensBottom = lensTop + leftLens.getHeight();
            foreheadGlasses = near(lensTop, -8.4F)
                    && near(lensBottom, -6.4F)
                    && near(leftLens.getOriginZ(), -0.35F)
                    && glassesLowerEdgeStaysOnForehead(front);
        }
        return santaLayeredModel && maskMatches && foreheadGlasses;
    }

    private static boolean santaBrimCoversHeadShell(PhiCosmeticModel.Part brim) {
        if (brim.getBoxes().size() != 8) {
            return false;
        }
        PhiCosmeticModel.Box front = brim.getBoxes().get(0);
        PhiCosmeticModel.Box back = brim.getBoxes().get(1);
        PhiCosmeticModel.Box leftFront = brim.getBoxes().get(2);
        PhiCosmeticModel.Box leftMiddle = brim.getBoxes().get(3);
        PhiCosmeticModel.Box leftBack = brim.getBoxes().get(4);
        PhiCosmeticModel.Box rightFront = brim.getBoxes().get(5);
        PhiCosmeticModel.Box rightMiddle = brim.getBoxes().get(6);
        PhiCosmeticModel.Box rightBack = brim.getBoxes().get(7);
        float worldTop = brim.getPivotY() + front.getOriginY();
        float worldBottom = worldTop + front.getHeight();
        return near(front.getOriginX(), -5.0F)
                && near(front.getOriginY(), -1.0F)
                && near(front.getOriginZ(), -5.0F)
                && front.getWidth() == 10 && front.getHeight() == 2
                && front.getDepth() == 1
                && near(back.getOriginX(), -5.0F)
                && near(back.getOriginZ(), 4.0F)
                && back.getWidth() == 10 && back.getHeight() == 2
                && back.getDepth() == 1
                && sideSegmentMatches(leftFront, -5.0F, -4.0F, 2)
                && sideSegmentMatches(leftMiddle, -5.0F, -2.0F, 4)
                && sideSegmentMatches(leftBack, -5.0F, 2.0F, 2)
                && sideSegmentMatches(rightFront, 4.0F, -4.0F, 2)
                && sideSegmentMatches(rightMiddle, 4.0F, -2.0F, 4)
                && sideSegmentMatches(rightBack, 4.0F, 2.0F, 2)
                && worldTop <= -8.5F && near(worldBottom, -7.0F);
    }

    private static boolean sideSegmentMatches(PhiCosmeticModel.Box box, float originX,
                                              float originZ, int depth) {
        return near(box.getOriginX(), originX)
                && near(box.getOriginY(), -1.0F)
                && near(box.getOriginZ(), originZ)
                && box.getWidth() == 1 && box.getHeight() == 2
                && box.getDepth() == depth;
    }

    private static boolean santaTaperedCrownMatches(List<PhiCosmeticModel.Part> roots) {
        PhiCosmeticModel.Part capBase = findCosmeticPart(roots, "cap_base");
        PhiCosmeticModel.Part lower = findCosmeticPart(roots, "crown_lower");
        PhiCosmeticModel.Part middle = findCosmeticPart(roots, "crown_middle");
        PhiCosmeticModel.Part upper = findCosmeticPart(roots, "crown_upper");
        PhiCosmeticModel.Part pom = findCosmeticPart(roots, "pom");
        if (capBase == null || lower == null || middle == null
                || upper == null || pom == null
                || capBase.getBoxes().size() != 1
                || lower.getBoxes().size() != 1
                || middle.getBoxes().size() != 1
                || upper.getBoxes().size() != 2
                || pom.getBoxes().size() != 1) {
            return false;
        }
        PhiCosmeticModel.Box shell = capBase.getBoxes().get(0);
        float outerHalf = 4.5F + shell.getInflate();
        boolean shellMatches = near(shell.getOriginX(), -4.5F)
                && near(shell.getOriginY(), -10.0F)
                && near(shell.getOriginZ(), -4.5F)
                && shell.getWidth() == 9 && shell.getHeight() == 3 && shell.getDepth() == 9
                && near(shell.getInflate(), 0.1F) && outerHalf > 4.5F
                && capBase.getPivotY() + shell.getOriginY() <= -8.5F;

        PhiCosmeticModel.Box lowerBox = lower.getBoxes().get(0);
        PhiCosmeticModel.Box middleBox = middle.getBoxes().get(0);
        PhiCosmeticModel.Box upperBox = upper.getBoxes().get(0);
        PhiCosmeticModel.Box tipBox = upper.getBoxes().get(1);
        PhiCosmeticModel.Box pomBox = pom.getBoxes().get(0);
        boolean lowerMatches = "cap_base".equals(lower.getParentName())
                && near(lower.getPivotY(), -10.0F)
                && near(lower.getRotationZ(), -5.0F)
                && boxMatches(lowerBox, -4.0F, -3.0F, -4.0F, 8, 3, 8);
        boolean middleMatches = "crown_lower".equals(middle.getParentName())
                && near(middle.getPivotY(), -3.0F)
                && near(middle.getRotationZ(), -10.0F)
                && boxMatches(middleBox, -3.0F, -3.0F, -3.0F, 6, 3, 6);
        boolean upperMatches = "crown_middle".equals(upper.getParentName())
                && near(upper.getPivotY(), -3.0F)
                && near(upper.getRotationZ(), -16.0F)
                && boxMatches(upperBox, -2.0F, -2.0F, -2.0F, 4, 2, 4)
                && boxMatches(tipBox, -1.0F, -4.0F, -1.0F, 2, 2, 2);
        boolean pomMatches = "crown_upper".equals(pom.getParentName())
                && near(pom.getPivotY(), -4.0F)
                && near(pom.getRotationZ(), -12.0F)
                && boxMatches(pomBox, -1.5F, -2.0F, -1.5F, 3, 2, 3);
        return shellMatches && lowerMatches && middleMatches && upperMatches && pomMatches
                && near(lower.getRotationZ() + middle.getRotationZ()
                + upper.getRotationZ(), -31.0F)
                && near(lower.getRotationZ() + middle.getRotationZ()
                + upper.getRotationZ() + pom.getRotationZ(), -43.0F);
    }

    private static boolean boxMatches(PhiCosmeticModel.Box box, float x, float y, float z,
                                      int width, int height, int depth) {
        return near(box.getOriginX(), x) && near(box.getOriginY(), y)
                && near(box.getOriginZ(), z)
                && box.getWidth() == width && box.getHeight() == height
                && box.getDepth() == depth;
    }

    private static boolean maskModelMatches(PhiCosmeticDefinition mask) {
        List<PhiCosmeticModel.Part> roots = mask.getModel().getRootParts();
        PhiCosmeticModel.Part part = findCosmeticPart(roots, "face_mask");
        if (roots.size() != 1 || part == null || part.getBoxes().size() != 6
                || !near(part.getRotationZ(), 0.0F)) {
            return false;
        }
        List<PhiCosmeticModel.Box> boxes = part.getBoxes();
        return boxMatches(boxes.get(0), -4.0F, -2.0F, -4.8F, 8, 3, 1)
                && boxMatches(boxes.get(1), -2.0F, -2.0F, -5.0F, 4, 1, 1)
                && boxMatches(boxes.get(2), -5.0F, -2.0F, -4.6F, 1, 1, 8)
                && boxMatches(boxes.get(3), -5.0F, 0.0F, -4.6F, 1, 1, 8)
                && boxMatches(boxes.get(4), 4.0F, -2.0F, -4.6F, 1, 1, 8)
                && boxMatches(boxes.get(5), 4.0F, 0.0F, -4.6F, 1, 1, 8);
    }

    private static boolean glassesTempleRestsOnEar(PhiCosmeticModel.Part temple,
                                                  float expectedX) {
        if (temple.getBoxes().size() != 2
                || !near(temple.getPivotX(), 0.0F)
                || !near(temple.getPivotY(), 0.0F)
                || !near(temple.getRotationZ(), 0.0F)) {
            return false;
        }
        PhiCosmeticModel.Box arm = temple.getBoxes().get(0);
        PhiCosmeticModel.Box hinge = temple.getBoxes().get(1);
        return near(arm.getOriginX(), expectedX)
                && near(arm.getOriginY(), -5.5F)
                && near(arm.getOriginZ(), -4.4F)
                && arm.getWidth() == 1 && arm.getHeight() == 1 && arm.getDepth() == 8
                && near(hinge.getOriginX(), expectedX)
                && near(hinge.getOriginY(), -8.5F)
                && near(hinge.getOriginZ(), -4.4F)
                && hinge.getWidth() == 1 && hinge.getHeight() == 4
                && hinge.getDepth() == 1
                && hinge.getUvX() == 36 && hinge.getUvY() == 0;
    }

    private static boolean glassesLowerEdgeStaysOnForehead(PhiCosmeticModel.Part glasses) {
        float radians = (float) Math.toRadians(glasses.getRotationX());
        float sin = (float) Math.sin(radians);
        float cos = (float) Math.cos(radians);
        float lowestEdge = Float.NEGATIVE_INFINITY;
        for (int index = 5; index <= 6; index++) {
            PhiCosmeticModel.Box lens = glasses.getBoxes().get(index);
            float top = lens.getOriginY();
            float bottom = top + lens.getHeight();
            float[] yValues = {top, bottom};
            float front = lens.getOriginZ();
            float back = front + lens.getDepth();
            float[] zValues = {front, back};
            for (float y : yValues) {
                for (float z : zValues) {
                    float rotatedBottom = glasses.getPivotY() + y * cos - z * sin;
                    lowestEdge = Math.max(lowestEdge, rotatedBottom);
                }
            }
        }
        return lowestEdge <= -5.6F;
    }

    private static boolean near(float left, float right) {
        return Math.abs(left - right) < 0.001F;
    }

    private static boolean headphoneHierarchyMatches(PhiCosmeticModel model) {
        List<PhiCosmeticModel.Part> roots = model.getRootParts();
        PhiCosmeticModel.Part band = findCosmeticPart(roots, "band_top");
        PhiCosmeticModel.Part leftCup = findCosmeticPart(roots, "earcup_left");
        PhiCosmeticModel.Part rightCup = findCosmeticPart(roots, "earcup_right");
        PhiCosmeticModel.Part arm = findCosmeticPart(roots, "microphone_arm");
        return roots.size() == 3
                && band != null && "band_top".equals(roots.get(0).getName())
                && leftCup != null && "earcup_left".equals(roots.get(1).getName())
                && rightCup != null && "earcup_right".equals(roots.get(2).getName())
                && partNames(band.getChildren()).equals(Arrays.asList("band_left", "band_right"))
                && partNames(leftCup.getChildren()).equals(Arrays.asList("badge_left",
                "microphone_arm"))
                && partNames(rightCup.getChildren()).equals(Arrays.asList("badge_right"))
                && arm != null
                && partNames(arm.getChildren()).equals(Arrays.asList("microphone_tip"));
    }

    private static boolean headphoneBoxFieldsMatch(PhiCosmeticModel model) {
        PhiCosmeticModel.Part arm = findCosmeticPart(model.getRootParts(), "microphone_arm");
        PhiCosmeticModel.Part badge = findCosmeticPart(model.getRootParts(), "badge_left");
        if (arm == null || badge == null || arm.getBoxes().size() != 1
                || badge.getBoxes().size() != 1) {
            return false;
        }
        PhiCosmeticModel.Box armBox = arm.getBoxes().get(0);
        PhiCosmeticModel.Box badgeBox = badge.getBoxes().get(0);
        return armBox.getUvX() == 32 && armBox.getUvY() == 8
                && armBox.getOriginX() == -0.5F && armBox.getOriginY() == -0.5F
                && armBox.getOriginZ() == -3.0F
                && armBox.getWidth() == 1 && armBox.getHeight() == 1
                && armBox.getDepth() == 3 && !armBox.isMirror()
                && badgeBox.getUvX() == 20 && badgeBox.getUvY() == 8
                && badgeBox.getWidth() == 1 && badgeBox.getHeight() == 3
                && badgeBox.getDepth() == 3;
    }

    private static boolean headphoneRendererTreeMatches(PhiCosmeticModel model) throws Exception {
        Field rootField = PhiCosmeticModel.class.getDeclaredField("rootRenderers");
        rootField.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<ModelRenderer> roots = (List<ModelRenderer>) rootField.get(model);
        if (roots == null || roots.size() != 3) {
            return false;
        }
        ModelRenderer band = roots.get(0);
        ModelRenderer leftCup = roots.get(1);
        ModelRenderer rightCup = roots.get(2);
        return band.cubeList.isEmpty()
                && leftCup.cubeList.isEmpty()
                && rightCup.cubeList.isEmpty()
                && band.textureWidth == 64.0F && band.textureHeight == 64.0F
                && band.childModels != null && band.childModels.size() == 3
                && leftCup.childModels != null && leftCup.childModels.size() == 3
                && rightCup.childModels != null && rightCup.childModels.size() == 2
                && rendererBoxCount(band) == 3
                && rendererBoxCount(leftCup) == 4
                && rendererBoxCount(rightCup) == 2;
    }

    private static boolean headphoneNoMicrophoneRendererTreeMatches(PhiCosmeticModel model)
            throws Exception {
        Field rootsField = PhiCosmeticModel.class.getDeclaredField(
                "rootRenderersWithoutMicrophone");
        rootsField.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<ModelRenderer> roots =
                (List<ModelRenderer>) rootsField.get(model);
        if (roots == null || roots.size() != 3) {
            return false;
        }
        int boxes = 0;
        for (ModelRenderer root : roots) {
            boxes += rendererBoxCount(root);
        }
        return boxes == 7;
    }

    private static int distinctOpaqueColors(BufferedImage image) {
        Set<Integer> colors = new HashSet<Integer>();
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                if (((argb >>> 24) & 0xFF) != 0) {
                    colors.add(Integer.valueOf(argb));
                }
            }
        }
        return colors.size();
    }

    private static boolean layeredTextureVariant(BufferedImage image) {
        return image != null
                && image.getWidth() == 64
                && image.getHeight() == 64
                && image.getRGB(63, 63) == 0x00000000
                && distinctOpaqueColors(image) >= 8;
    }

    private static int[] averageOpaqueRgb(BufferedImage image) {
        if (image == null) {
            return new int[] {0, 0, 0};
        }
        long red = 0L;
        long green = 0L;
        long blue = 0L;
        long count = 0L;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                if (((argb >>> 24) & 0xFF) == 0) {
                    continue;
                }
                red += (argb >>> 16) & 0xFF;
                green += (argb >>> 8) & 0xFF;
                blue += argb & 0xFF;
                count++;
            }
        }
        if (count == 0L) {
            return new int[] {0, 0, 0};
        }
        return new int[] {
            (int) Math.round((double) red / count),
            (int) Math.round((double) green / count),
            (int) Math.round((double) blue / count)
        };
    }

    private static double brightness(int[] rgb) {
        if (rgb == null || rgb.length < 3) {
            return 0.0D;
        }
        return (rgb[0] + rgb[1] + rgb[2]) / 3.0D;
    }

    private static int rendererBoxCount(ModelRenderer renderer) {
        int count = renderer.cubeList.size();
        if (renderer.childModels != null) {
            for (ModelRenderer child : renderer.childModels) {
                count += rendererBoxCount(child);
            }
        }
        return count;
    }

    private static PhiCosmeticModel.Part findCosmeticPart(List<PhiCosmeticModel.Part> parts,
                                                           String name) {
        for (PhiCosmeticModel.Part part : parts) {
            if (name.equals(part.getName())) {
                return part;
            }
            PhiCosmeticModel.Part nested =
                    findCosmeticPart(part.getChildren(), name);
            if (nested != null) {
                return nested;
            }
        }
        return null;
    }

    private static List<String> partNames(List<PhiCosmeticModel.Part> parts) {
        List<String> names = new ArrayList<String>();
        for (PhiCosmeticModel.Part part : parts) {
            names.add(part.getName());
        }
        return names;
    }

    private static List<String> cosmeticIds(PhiCosmeticCatalog catalog) {
        List<String> ids = new ArrayList<String>();
        for (PhiCosmeticDefinition definition : catalog.getDefinitions()) {
            ids.add(definition.getId());
        }
        return ids;
    }

    private static void checkModulePersistenceRollback() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-modules").toFile();
        File blocked = new File(root, "blocked-modules");
        check("blocked module path is created", blocked.mkdir());

        PhiModuleManager manager = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(blocked));
        manager.init();
        org.dpdns.syscrashed.phiclient.management.module.PhiModule fps =
                manager.getModule("fps");
        check("failed enable is rolled back",
                !manager.setEnabled(fps, true) && !fps.isEnabled());
        check("failed setting write is rolled back",
                !manager.setSettingValue("fps", "showLabel", "false")
                        && "true".equals(manager.getSetting("fps", "showLabel").encode()));
        PhiHudPlacement before = manager.getHudPlacement("fps");
        check("failed HUD placement write is rolled back",
                !manager.updateHudPlacement("fps", 0.25F, 0.25F, 1.2F)
                        && before.equals(manager.getHudPlacement("fps")));
        manager.shutdown();

        File configFile = new File(root, "modules.properties");
        PhiModuleManager resetManager = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(configFile));
        resetManager.init();
        check("module setting initially persists",
                resetManager.setSettingValue("fps", "showLabel", "false"));
        Files.deleteIfExists(configFile.toPath());
        check("blocked reset path is created", configFile.mkdir());
        check("failed reset is rolled back",
                !resetManager.resetSettings("fps")
                        && "false".equals(resetManager.getSetting("fps", "showLabel").encode()));
        resetManager.shutdown();

        String editor = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/hud/"
                + "editor/HudEditorController.java");
        check("HUD editor propagates the persistence result",
                editor.contains("if (this.modules.updateHudPlacement("));
    }

    private static void checkHudIntegration() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-hud").toFile();
        File modulesFile = new File(root, "modules.properties");
        PhiModuleManager modules = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(modulesFile));
        modules.init();

        List<String> registeredIds = new ArrayList<String>();
        for (org.dpdns.syscrashed.phiclient.management.module.PhiModule module
                : modules.getModules()) {
            registeredIds.add(module.getId());
        }
        check("built-in module registry keeps ten modules in stable order",
                registeredIds.equals(Arrays.asList("fps", "cps", "fullbright", "keystroke",
                        ServerIpModule.ID, PingModule.ID, ArmorStatusModule.ID,
                        OldAnimationsModule.ID, MotionBlurModule.ID, ZoomModule.ID)));
        String modulesIcon = readSource(
                "src/main/resources/assets/phiclient/images/icon-modules.svg");
        check("modules category uses the puzzle icon resource",
                modulesIcon.contains("viewBox=\"0 0 16 16\"")
                        && modulesIcon.contains("fill=\"currentColor\"")
                        && modulesIcon.contains("stroke-width=\"0.32\"")
                        && ModuleBrowserIcons.iconFor(null) == PhiIcons.MODULES);
        List<String> hudIds = new ArrayList<String>();
        for (PhiHudCatalog.Entry catalogEntry : PhiHudCatalog.getEntries()) {
            hudIds.add(catalogEntry.getId());
        }
        check("HUD catalog keeps six entries in stable draw order",
                hudIds.equals(Arrays.asList(ArmorStatusModule.ID, "fps", "cps",
                        ServerIpModule.ID, PingModule.ID, "keystroke")));

        org.dpdns.syscrashed.phiclient.management.module.PhiModule registered =
                modules.getModule(ArmorStatusModule.ID);
        check("armor status module is registered", registered instanceof ArmorStatusModule);
        check("armor status belongs to the HUD category",
                registered != null && registered.getCategory() == PhiModuleCategory.HUD);
        check("armor status starts disabled", registered != null && !registered.isEnabled());

        ArmorStatusModule armorModule = (ArmorStatusModule) registered;
        check("armor status defaults to horizontal layout", !armorModule.isVertical());
        check("armor status hides durability by default", !armorModule.isShowDurability());
        check("armor status maps inventory slots helmet to boots",
                ArmorStatusHudCheck.mapsInventoryHelmetToBoots());
        check("armor status horizontal slots keep fixed boundaries",
                ArmorStatusHudCheck.horizontalSlotsKeepFixedBoundaries());
        check("armor status vertical slots keep fixed boundaries",
                ArmorStatusHudCheck.verticalSlotsKeepFixedBoundaries());
        check("armor status scales and clamps within the viewport",
                ArmorStatusHudCheck.scalesAndClampsWithinViewport());
        check("armor status uses the shared panel-height baseline",
                ArmorStatusHudCheck.usesSharedPanelHeight());
        check("armor status item icons scale proportionally with the panel height",
                ArmorStatusHudCheck.scalesItemsProportionally());

        PhiHudCatalog.Entry entry = PhiHudCatalog.findById(ArmorStatusModule.ID);
        check("armor status has a HUD catalog entry", entry != null
                && ArmorStatusModule.ID.equals(entry.getModuleId()));
        check("armor status uses the rectangle HUD shape",
                entry != null && entry.getShape() == PhiHudShape.RECTANGLE);
        check("armor status defaults to the lower-right placement", entry != null
                && Math.abs(entry.getDefaultCenterX() - 0.91F) < 0.0001F
                && Math.abs(entry.getDefaultCenterY() - 0.88F) < 0.0001F);
        check("armor status leads the HUD draw order",
                !PhiHudCatalog.getEntries().isEmpty()
                        && ArmorStatusModule.ID.equals(
                        PhiHudCatalog.getEntries().get(0).getId()));
        PhiHudPlacement armorPlacement = modules.getHudPlacement(ArmorStatusModule.ID);
        check("armor status placement is available to the HUD editor",
                armorPlacement != null
                        && armorPlacement.getAnchorX() == PhiHudAnchorX.CENTER
                        && armorPlacement.getAnchorY() == PhiHudAnchorY.CENTER
                        && Math.abs(armorPlacement.getAnchorXPosition() - 0.91F) < 0.0001F
                        && Math.abs(armorPlacement.getAnchorYPosition() - 0.88F) < 0.0001F
                        && Math.abs(armorPlacement.getScale() - 1.0F) < 0.0001F);

        PhiHudRendererRegistry renderers = new PhiHudRendererRegistry();
        renderers.registerBuiltIns(modules);
        PhiHudGlRenderer glRenderer = renderers.getGlRenderer(ArmorStatusModule.ID);
        check("armor status registers a GUI-GL renderer", glRenderer != null);
        check("armor status does not register a NanoVG renderer",
                renderers.getRenderer(ArmorStatusModule.ID) == null);
        check("armor status maps to the shield icon",
                ModuleBrowserIcons.iconFor(armorModule) == PhiIcons.ARMOR);
        check("armor icon resource is bundled",
                Files.isRegularFile(projectRoot().resolve(
                        "src/main/resources/assets/phiclient/images/icon-armor.svg")));

        PhiHudGlRenderer.Size horizontal = glRenderer != null ? glRenderer.measure() : null;
        check("armor status horizontal geometry is 132 by 33", horizontal != null
                && Math.abs(horizontal.getWidth() - 132.0F) < 0.0001F
                && Math.abs(horizontal.getHeight() - 33.0F) < 0.0001F);

        check("armor status vertical setting persists",
                modules.setSettingValue(ArmorStatusModule.ID,
                        ArmorStatusModule.SETTING_VERTICAL, "true"));
        PhiHudGlRenderer.Size vertical = glRenderer != null ? glRenderer.measure() : null;
        check("armor status vertical geometry is 33 by 132", vertical != null
                && Math.abs(vertical.getWidth() - 33.0F) < 0.0001F
                && Math.abs(vertical.getHeight() - 132.0F) < 0.0001F);
        check("armor status durability setting persists",
                modules.setSettingValue(ArmorStatusModule.ID,
                        ArmorStatusModule.SETTING_SHOW_DURABILITY, "true")
                        && armorModule.isShowDurability());
        check("armor status HUD placement persists",
                modules.updateHudPlacement(ArmorStatusModule.ID, 0.86F, 0.82F, 1.3F));

        org.dpdns.syscrashed.phiclient.management.module.PhiModule registeredServerIp =
                modules.getModule(ServerIpModule.ID);
        check("server ip module is registered", registeredServerIp instanceof ServerIpModule);
        check("server ip belongs to the HUD category", registeredServerIp != null
                && registeredServerIp.getCategory() == PhiModuleCategory.HUD);
        check("server ip starts disabled", registeredServerIp != null
                && !registeredServerIp.isEnabled());

        ServerIpModule serverIpModule = (ServerIpModule) registeredServerIp;
        check("server ip shows its icon by default", serverIpModule != null
                && serverIpModule.isShowIcon());

        PhiHudCatalog.Entry serverIpEntry = PhiHudCatalog.findById(ServerIpModule.ID);
        check("server ip has a HUD catalog entry", serverIpEntry != null
                && ServerIpModule.ID.equals(serverIpEntry.getModuleId()));
        check("server ip uses the skewed HUD shape", serverIpEntry != null
                && serverIpEntry.getShape() == PhiHudShape.SKEWED);
        check("server ip defaults to the upper-centre placement", serverIpEntry != null
                && Math.abs(serverIpEntry.getDefaultCenterX() - 0.50F) < 0.0001F
                && Math.abs(serverIpEntry.getDefaultCenterY() - 0.18F) < 0.0001F);

        int cpsIndex = -1;
        int serverIpIndex = -1;
        int keyStrokeIndex = -1;
        List<PhiHudCatalog.Entry> entries = PhiHudCatalog.getEntries();
        for (int index = 0; index < entries.size(); index++) {
            String id = entries.get(index).getId();
            if ("cps".equals(id)) {
                cpsIndex = index;
            } else if (ServerIpModule.ID.equals(id)) {
                serverIpIndex = index;
            } else if ("keystroke".equals(id)) {
                keyStrokeIndex = index;
            }
        }
        check("server ip sits between CPS and KeyStroke in HUD draw order",
                cpsIndex >= 0 && serverIpIndex > cpsIndex && keyStrokeIndex > serverIpIndex);

        check("server ip registers a NanoVG renderer",
                renderers.getRenderer(ServerIpModule.ID) != null);
        check("server ip does not register a GUI-GL renderer",
                renderers.getGlRenderer(ServerIpModule.ID) == null);
        check("server ip maps to the server icon",
                serverIpModule != null
                        && ModuleBrowserIcons.iconFor(serverIpModule) == PhiIcons.SERVER);
        check("server icon resource is bundled",
                Files.isRegularFile(projectRoot().resolve(
                        "src/main/resources/assets/phiclient/images/icon-server.svg")));

        Set<String> englishKeys = readLanguageKeys(projectRoot().resolve(
                "src/main/resources/assets/phiclient/lang/en_US.lang"));
        check("server ip language keys are defined",
                englishKeys.contains("module.server-ip.name")
                        && englishKeys.contains("module.server-ip.description")
                        && englishKeys.contains("setting.server-ip.showIcon.name")
                        && englishKeys.contains("setting.server-ip.showIcon.description"));
        check("armor status language keys are defined",
                englishKeys.contains("module.armor-status.name")
                        && englishKeys.contains("module.armor-status.description")
                        && englishKeys.contains("setting.armor-status.vertical.name")
                        && englishKeys.contains("setting.armor-status.vertical.description")
                        && englishKeys.contains("setting.armor-status.showDurability.name")
                        && englishKeys.contains("setting.armor-status.showDurability.description"));

        check("server ip formats singleplayer with the localized label",
                "单人游戏".equals(ServerIpHudCheck.formatAddress(true, "Singleplayer",
                        "单人游戏")));
        check("server ip preserves online address and port",
                "play.example.com:25565".equals(ServerIpHudCheck.formatAddress(false,
                        "play.example.com:25565", "单人游戏")));
        check("server ip treats an online address named Singleplayer literally",
                "Singleplayer".equals(ServerIpHudCheck.formatAddress(false, "Singleplayer",
                        "单人游戏")));
        check("server ip uses the placeholder for missing server data",
                "-".equals(ServerIpHudCheck.formatAddress(false, null, "单人游戏"))
                        && "-".equals(ServerIpHudCheck.formatAddress(false, "", "单人游戏"))
                        && "-".equals(ServerIpHudCheck.formatAddress(false, "-", "单人游戏")));

        PhiHudPlacement serverIpPlacement = modules.getHudPlacement(ServerIpModule.ID);
        check("server ip placement is available to the HUD editor", serverIpPlacement != null
                && serverIpPlacement.getAnchorX() == PhiHudAnchorX.CENTER
                && serverIpPlacement.getAnchorY() == PhiHudAnchorY.CENTER
                && Math.abs(serverIpPlacement.getAnchorXPosition() - 0.50F) < 0.0001F
                && Math.abs(serverIpPlacement.getAnchorYPosition() - 0.18F) < 0.0001F
                && Math.abs(serverIpPlacement.getScale() - 1.0F) < 0.0001F);
        check("server ip icon setting persists", modules.setSettingValue(ServerIpModule.ID,
                ServerIpModule.SETTING_SHOW_ICON, "false")
                && serverIpModule != null && !serverIpModule.isShowIcon());
        check("server ip HUD placement persists",
                modules.updateHudPlacement(ServerIpModule.ID, 0.50F, 0.25F, 1.2F));
        check("server ip anchor gravity persists",
                modules.updateHudPlacement(ServerIpModule.ID, PhiHudAnchorX.RIGHT,
                        PhiHudAnchorY.TOP, 0.96F, 0.16F, 1.2F));

        org.dpdns.syscrashed.phiclient.management.module.PhiModule registeredPing =
                modules.getModule(PingModule.ID);
        check("ping module is registered", registeredPing instanceof PingModule);
        check("ping belongs to the HUD category", registeredPing != null
                && registeredPing.getCategory() == PhiModuleCategory.HUD);
        check("ping starts disabled", registeredPing != null && !registeredPing.isEnabled());

        PingModule pingModule = (PingModule) registeredPing;
        check("ping shows its icon by default", pingModule != null && pingModule.isShowIcon());

        PhiHudCatalog.Entry pingEntry = PhiHudCatalog.findById(PingModule.ID);
        check("ping has a HUD catalog entry", pingEntry != null
                && PingModule.ID.equals(pingEntry.getModuleId()));
        check("ping uses the skewed HUD shape",
                pingEntry != null && pingEntry.getShape() == PhiHudShape.SKEWED);
        check("ping defaults to the top-centre placement", pingEntry != null
                && Math.abs(pingEntry.getDefaultCenterX() - 0.50F) < 0.0001F
                && Math.abs(pingEntry.getDefaultCenterY() - 0.08F) < 0.0001F);

        int pingIndex = -1;
        for (int index = 0; index < entries.size(); index++) {
            if (PingModule.ID.equals(entries.get(index).getId())) {
                pingIndex = index;
            }
        }
        check("ping sits between Server IP and KeyStroke in HUD draw order",
                serverIpIndex >= 0 && pingIndex > serverIpIndex && keyStrokeIndex > pingIndex);

        check("ping registers a NanoVG renderer",
                renderers.getRenderer(PingModule.ID) != null);
        check("ping does not register a GUI-GL renderer",
                renderers.getGlRenderer(PingModule.ID) == null);
        check("ping maps to the latency icon",
                pingModule != null
                        && ModuleBrowserIcons.iconFor(pingModule) == PhiIcons.PING);
        check("ping icon resource is bundled",
                Files.isRegularFile(projectRoot().resolve(
                        "src/main/resources/assets/phiclient/images/icon-ping.svg")));

        check("ping language keys are defined",
                englishKeys.contains("module.ping.name")
                        && englishKeys.contains("module.ping.description")
                        && englishKeys.contains("setting.ping.showIcon.name")
                        && englishKeys.contains("setting.ping.showIcon.description")
                        && englishKeys.contains("hud.ping.ms"));

        check("ping formats singleplayer as zero milliseconds",
                "0 ms".equals(PingHudCheck.formatLatency(true, 123.0D, "%d ms")));
        check("ping clamps negative and zero latency to zero milliseconds",
                "0 ms".equals(PingHudCheck.formatLatency(false, -5.0D, "%d ms"))
                        && "0 ms".equals(PingHudCheck.formatLatency(false, 0.0D, "%d ms")));
        check("ping formats online latency as integer milliseconds",
                "27 ms".equals(PingHudCheck.formatLatency(false, 27.0D, "%d ms")));
        check("ping rejects non-finite latency values",
                "0 ms".equals(PingHudCheck.formatLatency(false, Double.NaN, "%d ms"))
                        && "0 ms".equals(PingHudCheck.formatLatency(false,
                                Double.POSITIVE_INFINITY, "%d ms"))
                        && "0 ms".equals(PingHudCheck.formatLatency(false,
                                Double.NEGATIVE_INFINITY, "%d ms")));

        PhiHudPlacement pingPlacement = modules.getHudPlacement(PingModule.ID);
        check("ping placement is available to the HUD editor", pingPlacement != null
                && pingPlacement.getAnchorX() == PhiHudAnchorX.CENTER
                && pingPlacement.getAnchorY() == PhiHudAnchorY.CENTER
                && Math.abs(pingPlacement.getAnchorXPosition() - 0.50F) < 0.0001F
                && Math.abs(pingPlacement.getAnchorYPosition() - 0.08F) < 0.0001F
                && Math.abs(pingPlacement.getScale() - 1.0F) < 0.0001F);
        check("ping icon setting persists", modules.setSettingValue(PingModule.ID,
                PingModule.SETTING_SHOW_ICON, "false")
                && pingModule != null && !pingModule.isShowIcon());
        check("ping HUD placement persists",
                modules.updateHudPlacement(PingModule.ID, 0.50F, 0.12F, 1.25F));

        PhiModuleManager reloaded = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(modulesFile));
        reloaded.init();
        org.dpdns.syscrashed.phiclient.management.module.PhiModule reloadedServerIp =
                reloaded.getModule(ServerIpModule.ID);
        PhiHudPlacement reloadedPlacement = reloaded.getHudPlacement(ServerIpModule.ID);
        check("server ip settings and placement survive reload",
                reloadedServerIp instanceof ServerIpModule
                        && !((ServerIpModule) reloadedServerIp).isShowIcon()
                        && !reloadedServerIp.isEnabled()
                        && reloadedPlacement != null
                        && reloadedPlacement.getAnchorX() == PhiHudAnchorX.RIGHT
                        && reloadedPlacement.getAnchorY() == PhiHudAnchorY.TOP
                        && Math.abs(reloadedPlacement.getAnchorXPosition() - 0.96F) < 0.0001F
                        && Math.abs(reloadedPlacement.getAnchorYPosition() - 0.16F) < 0.0001F
                        && Math.abs(reloadedPlacement.getScale() - 1.2F) < 0.0001F);
        org.dpdns.syscrashed.phiclient.management.module.PhiModule reloadedPing =
                reloaded.getModule(PingModule.ID);
        PhiHudPlacement reloadedPingPlacement = reloaded.getHudPlacement(PingModule.ID);
        check("ping settings and placement survive reload",
                reloadedPing instanceof PingModule
                        && !((PingModule) reloadedPing).isShowIcon()
                        && !reloadedPing.isEnabled()
                        && reloadedPingPlacement != null
                        && reloadedPingPlacement.getAnchorX() == PhiHudAnchorX.CENTER
                        && reloadedPingPlacement.getAnchorY() == PhiHudAnchorY.CENTER
                        && Math.abs(reloadedPingPlacement.getAnchorXPosition() - 0.50F) < 0.0001F
                        && Math.abs(reloadedPingPlacement.getAnchorYPosition() - 0.12F) < 0.0001F
                        && Math.abs(reloadedPingPlacement.getScale() - 1.25F) < 0.0001F);
        org.dpdns.syscrashed.phiclient.management.module.PhiModule reloadedArmor =
                reloaded.getModule(ArmorStatusModule.ID);
        PhiHudPlacement reloadedArmorPlacement =
                reloaded.getHudPlacement(ArmorStatusModule.ID);
        check("armor status settings and placement survive reload",
                reloadedArmor instanceof ArmorStatusModule
                        && ((ArmorStatusModule) reloadedArmor).isVertical()
                        && ((ArmorStatusModule) reloadedArmor).isShowDurability()
                        && !reloadedArmor.isEnabled()
                        && reloadedArmorPlacement != null
                        && reloadedArmorPlacement.getAnchorX() == PhiHudAnchorX.CENTER
                        && reloadedArmorPlacement.getAnchorY() == PhiHudAnchorY.CENTER
                        && Math.abs(reloadedArmorPlacement.getAnchorXPosition() - 0.86F) < 0.0001F
                        && Math.abs(reloadedArmorPlacement.getAnchorYPosition() - 0.82F) < 0.0001F
                        && Math.abs(reloadedArmorPlacement.getScale() - 1.3F) < 0.0001F);
        reloaded.shutdown();
        modules.shutdown();

        File schemaTwoFile = new File(root, "legacy-schema2.properties");
        Files.write(schemaTwoFile.toPath(), Arrays.asList(
                "schemaVersion=2",
                "hud.fps.centerX=0.25",
                "hud.fps.centerY=0.75",
                "hud.fps.scale=1.1"), StandardCharsets.UTF_8);
        PhiModuleManager schemaTwo = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(schemaTwoFile));
        schemaTwo.init();
        PhiHudPlacement migratedFps = schemaTwo.getHudPlacement("fps");
        check("legacy HUD placements default to centered anchor gravity",
                migratedFps != null
                        && migratedFps.getAnchorX() == PhiHudAnchorX.CENTER
                        && migratedFps.getAnchorY() == PhiHudAnchorY.CENTER
                        && Math.abs(migratedFps.getAnchorXPosition() - 0.25F) < 0.0001F
                        && Math.abs(migratedFps.getAnchorYPosition() - 0.75F) < 0.0001F
                        && Math.abs(migratedFps.getScale() - 1.1F) < 0.0001F);
        schemaTwo.shutdown();

        String runtime = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/hud/"
                + "PhiHudRuntime.java");
        int glPassIndex = runtime.indexOf("this.glPass.draw(");
        int nvgReturnIndex = runtime.indexOf("if (!hasVisibleNanoVgHud)");
        int nvgFrameIndex = runtime.indexOf("nvg.setupAndDraw(");
        check("HUD runtime requests at most one NanoVG frame",
                occurrences(runtime, "nvg.setupAndDraw(") == 1);
        check("HUD runtime draws the GUI-GL pass before NanoVG",
                glPassIndex >= 0 && nvgReturnIndex > glPassIndex
                        && nvgFrameIndex > nvgReturnIndex);
        check("HUD runtime uses one GUI-GL pass",
                occurrences(runtime, "this.glPass.draw(") == 1);
        check("armor-only HUD returns before requesting NanoVG",
                nvgReturnIndex >= 0
                        && runtime.indexOf("getNanoVGManager()") > nvgReturnIndex);

        String editorScreen = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "screen/GuiHudEditor.java");
        int editorBlurIndex = editorScreen.indexOf("gui.getBlurRenderer().render(");
        int editorGlIndex = editorScreen.indexOf("this.glRenderer.draw(");
        int editorNvgIndex = editorScreen.indexOf("nvg.setupAndDraw(");
        check("HUD editor orders blur, GUI-GL preview and one NanoVG frame",
                editorBlurIndex >= 0 && editorGlIndex > editorBlurIndex
                        && editorNvgIndex > editorGlIndex
                        && occurrences(editorScreen, "nvg.setupAndDraw(") == 1);

        String glPass = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/hud/"
                + "PhiHudGlPass.java");
        check("GUI-GL HUD pass saves and restores GL attributes",
                glPass.contains("glPushAttrib(GL11.GL_ALL_ATTRIB_BITS)")
                        && glPass.contains("glPushClientAttrib(")
                        && glPass.contains("glPopClientAttrib()")
                        && glPass.contains("glPopAttrib()"));
        check("GUI-GL HUD pass preserves matrices and RenderItem.zLevel",
                glPass.contains("glPushMatrix()")
                        && glPass.contains("glPopMatrix()")
                        && glPass.contains("savedZLevel")
                        && glPass.contains("getRenderItem().zLevel")
                        && glPass.contains("GL20.glUseProgram(previousProgram)")
                        && glPass.contains("GlStateManager.setActiveTexture(previousActiveTexture)"));
        check("GUI-GL HUD pass resynchronizes cached lighting, depth and blend state",
                glPass.contains("StateSnapshot.capture()")
                        && glPass.contains("snapshot.restore()")
                        && glPass.contains("GlStateManager.enableLighting()")
                        && glPass.contains("GlStateManager.enableDepth()")
                        && glPass.contains("GlStateManager.tryBlendFuncSeparate("));
        checkGlGetBufferCapacity("org.dpdns.syscrashed.phiclient.gui.hud.PhiHudGlPass",
                "ALPHA_REFERENCE_BUFFER");
        checkGlGetBufferCapacity("org.dpdns.syscrashed.phiclient.gui.hud.PhiHudGlPass",
                "CURRENT_COLOR_BUFFER");
        checkGlGetBufferCapacity("org.dpdns.syscrashed.phiclient.gui.hud.PhiHudGlPass",
                "COLOR_MASK_BUFFER");

        List<String> nanoVgHudSources = Arrays.asList(
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/hud/FpsHudRenderer.java",
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/hud/CpsHudRenderer.java",
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/hud/ServerIpHudRenderer.java",
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/hud/PingHudRenderer.java",
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/hud/KeyStrokeHudRenderer.java",
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/hud/editor/HudEditorRenderer.java");
        boolean renderItemIsolated = true;
        for (String path : nanoVgHudSources) {
            String source = readSource(path);
            if (source.contains("RenderItem") || source.contains("renderItemAndEffectIntoGUI")
                    || source.contains("renderItemOverlayIntoGUI")) {
                renderItemIsolated = false;
            }
        }
        check("RenderItem is absent from the NanoVG HUD renderer chain", renderItemIsolated);

        String serverIpRenderer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/hud/ServerIpHudRenderer.java");
        check("server ip HUD caches address, language and connection state",
                serverIpRenderer.contains("cachedServerAddress")
                        && serverIpRenderer.contains("cachedLanguage")
                        && serverIpRenderer.contains("cachedSingleplayer")
                        && serverIpRenderer.contains("PhiI18n.get(\"server.singleplayer\")"));
        check("server ip HUD reads only platform game state",
                !serverIpRenderer.contains("net.minecraft")
                        && serverIpRenderer.contains("GameState.get()"));
        String pingRenderer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/hud/PingHudRenderer.java");
        check("ping HUD caches latency, icon and language state",
                pingRenderer.contains("cachedLatency")
                        && pingRenderer.contains("cachedShowIcon")
                        && pingRenderer.contains("cachedLanguage")
                        && pingRenderer.contains("PhiI18n.get(\"hud.ping.ms\")"));
        check("ping HUD reads only platform game state",
                !pingRenderer.contains("net.minecraft")
                        && pingRenderer.contains("GameState.get()"));
        String gameState = readSource("src/main/java/org/dpdns/syscrashed/phiclient/platform/"
                + "GameState.java");
        check("game state reads the passive server ping snapshot",
                gameState.contains("getCurrentServerData()")
                        && gameState.contains("pingToServer"));
        String armorRenderer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/hud/ArmorStatusHudGlRenderer.java");
        check("armor status preview uses the complete diamond armor set",
                armorRenderer.contains("context != null && context.isPreview()")
                        && armorRenderer.contains("this.previewArmor()")
                        && armorRenderer.contains("new ItemStack(Items.diamond_helmet)")
                        && armorRenderer.contains("new ItemStack(Items.diamond_chestplate)")
                        && armorRenderer.contains("new ItemStack(Items.diamond_leggings)")
                        && armorRenderer.contains("new ItemStack(Items.diamond_boots)"));
        check("armor status skips empty slots without changing fixed boundaries",
                armorRenderer.contains("if (stack == null)")
                        && armorRenderer.contains("continue;")
                        && ArmorStatusHudCheck.horizontalSlotsKeepFixedBoundaries()
                        && ArmorStatusHudCheck.verticalSlotsKeepFixedBoundaries());
        check("armor status reads live armor in helmet-to-boots order",
                armorRenderer.contains("player.inventory.armorInventory")
                        && armorRenderer.contains("inventoryIndexForDisplaySlot(slot)"));
        check("armor status uses the vanilla durability overlay without a count",
                armorRenderer.contains("if (this.module.isShowDurability())")
                        && armorRenderer.contains("renderItemOverlayIntoGUI(fontRenderer, "
                                + "stack, 0, 0, \"\")"));
        check("armor status isolates individual slot failures",
                armorRenderer.contains("catch (Throwable failure)")
                        && armorRenderer.contains("this.reportSlotFailure(slot, failure)")
                        && armorRenderer.contains("if (!this.reportedFailures[slot])"));
        check("armor status restores local matrices and RenderItem.zLevel",
                armorRenderer.contains("GlStateManager.pushMatrix()")
                        && armorRenderer.contains("GlStateManager.popMatrix()")
                        && armorRenderer.contains("GlStateManager.scale(ITEM_SCALE, ITEM_SCALE")
                        && armorRenderer.contains("renderItem.zLevel = baselineZ")
                        && armorRenderer.contains("finally"));
        check("armor status safely skips missing player or world data",
                armorRenderer.contains("this.mc == null || this.mc.theWorld == null")
                        && armorRenderer.contains("player == null || player.inventory == null"));
        String fpsRenderer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/hud/FpsHudRenderer.java");
        String cpsRenderer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/hud/CpsHudRenderer.java");
        check("FPS, CPS, Server IP and Ping HUD heights share the panel baseline",
                fpsRenderer.contains("PhiHudStyle.PANEL_HEIGHT")
                        && cpsRenderer.contains("PhiHudStyle.PANEL_HEIGHT")
                        && serverIpRenderer.contains("PhiHudStyle.PANEL_HEIGHT")
                        && pingRenderer.contains("PhiHudStyle.PANEL_HEIGHT"));
        check("HUD editor NanoVG drag survives the GUI-GL preview pass",
                HudEditorDragCheck.nanoVgDragSurvivesGlPreviewPass());
        check("HUD editor GUI-GL drag survives the preview pass",
                HudEditorDragCheck.guiGlDragSurvivesPreviewPass());
        check("HUD editor right-anchored drag preserves anchor gravity",
                HudEditorDragCheck.rightAnchoredDragPreservesGravity());
        check("HUD editor anchor selector maps every cell",
                HudEditorDragCheck.anchorSelectorMapsEveryCell());
        check("HUD editor anchor selector is square with full hover and slide entrance",
                HudEditorDragCheck.anchorSelectorSquareHoverAndSlideContract());
        check("HUD editor anchor selector preserves the selected rectangle",
                HudEditorDragCheck.anchorSelectorClickPreservesRectangle());

        String editorRenderer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/hud/"
                + "editor/HudEditorRenderer.java");
        int itemDrawIndex = editorRenderer.indexOf("item.renderer.draw(");
        int selectionIndex = editorRenderer.indexOf(
                "drawSelection(nvg, geometry, controller, items, mouseX, mouseY)");
        check("HUD editor selection layer draws after the HUD items",
                itemDrawIndex >= 0 && selectionIndex > itemDrawIndex);
    }

    private static void checkOldAnimations() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-old-animations").toFile();
        File configFile = new File(root, "modules.properties");
        PhiModuleManager modules = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(configFile));
        modules.init();

        org.dpdns.syscrashed.phiclient.management.module.PhiModule registered =
                modules.getModule(OldAnimationsModule.ID);
        check("old animations module is registered",
                registered instanceof OldAnimationsModule);
        check("old animations belongs to the RENDER category", registered != null
                && registered.getCategory() == PhiModuleCategory.RENDER);
        check("old animations starts disabled", registered != null && !registered.isEnabled());
        check("old animations is not a HUD catalog entry",
                PhiHudCatalog.findByModuleId(OldAnimationsModule.ID) == null);
        check("old animations maps to the crossed-swords icon",
                ModuleBrowserIcons.iconFor(registered) == PhiIcons.OLD_ANIMATIONS);
        check("old animations icon resource is bundled",
                readSource("src/main/resources/assets/phiclient/images/"
                        + "icon-old-animations.svg").contains("stroke-width=\"0.32\""));

        OldAnimationsModule module = (OldAnimationsModule) registered;
        check("old animations defaults match the legacy feature set",
                module != null
                        && module.isBlockHit()
                        && module.isPushing()
                        && module.isPushingParticles()
                        && module.isSneak()
                        && module.isHealth()
                        && !module.isArmorDamage()
                        && !module.isItemSwitch()
                        && !module.isRod());
        check("old sneak eye-height state follows the legacy curve",
                OldAnimationStateCheck.followsLegacySneakCurve());

        Set<String> englishKeys = readLanguageKeys(projectRoot().resolve(
                "src/main/resources/assets/phiclient/lang/en_US.lang"));
        check("old animations language keys are defined",
                englishKeys.contains("module.old-animations.name")
                        && englishKeys.contains("module.old-animations.description")
                        && englishKeys.contains("setting.old-animations.blockHit.name")
                        && englishKeys.contains("setting.old-animations.blockHit.description")
                        && englishKeys.contains("setting.old-animations.pushing.name")
                        && englishKeys.contains("setting.old-animations.pushing.description")
                        && englishKeys.contains("setting.old-animations.pushingParticles.name")
                        && englishKeys.contains(
                        "setting.old-animations.pushingParticles.description")
                        && englishKeys.contains("setting.old-animations.sneak.name")
                        && englishKeys.contains("setting.old-animations.sneak.description")
                        && englishKeys.contains("setting.old-animations.health.name")
                        && englishKeys.contains("setting.old-animations.health.description")
                        && englishKeys.contains("setting.old-animations.armorDamage.name")
                        && englishKeys.contains(
                        "setting.old-animations.armorDamage.description")
                        && englishKeys.contains("setting.old-animations.itemSwitch.name")
                        && englishKeys.contains(
                        "setting.old-animations.itemSwitch.description")
                        && englishKeys.contains("setting.old-animations.rod.name")
                        && englishKeys.contains("setting.old-animations.rod.description"));

        check("old animations block-hit setting persists",
                modules.setSettingValue(OldAnimationsModule.ID,
                        OldAnimationsModule.SETTING_BLOCK_HIT, "false")
                        && !module.isBlockHit());
        check("old animations pushing setting persists",
                modules.setSettingValue(OldAnimationsModule.ID,
                        OldAnimationsModule.SETTING_PUSHING, "false")
                        && !module.isPushing());
        check("old animations pushing particles setting persists",
                modules.setSettingValue(OldAnimationsModule.ID,
                        OldAnimationsModule.SETTING_PUSHING_PARTICLES, "false")
                        && !module.isPushingParticles());
        check("old animations sneak setting persists",
                modules.setSettingValue(OldAnimationsModule.ID,
                        OldAnimationsModule.SETTING_SNEAK, "false")
                        && !module.isSneak());
        check("old animations health setting persists",
                modules.setSettingValue(OldAnimationsModule.ID,
                        OldAnimationsModule.SETTING_HEALTH, "false")
                        && !module.isHealth());
        check("old animations armor damage setting persists",
                modules.setSettingValue(OldAnimationsModule.ID,
                        OldAnimationsModule.SETTING_ARMOR_DAMAGE, "true")
                        && module.isArmorDamage());
        check("old animations item switch setting persists",
                modules.setSettingValue(OldAnimationsModule.ID,
                        OldAnimationsModule.SETTING_ITEM_SWITCH, "true")
                        && module.isItemSwitch());
        check("old animations rod setting persists",
                modules.setSettingValue(OldAnimationsModule.ID,
                        OldAnimationsModule.SETTING_ROD, "true")
                        && module.isRod());
        check("old animations module can be enabled",
                modules.setEnabled(module, true) && module.isEnabled());

        PhiModuleManager reloaded = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(configFile));
        reloaded.init();
        org.dpdns.syscrashed.phiclient.management.module.PhiModule reloadedModule =
                reloaded.getModule(OldAnimationsModule.ID);
        check("old animations module and settings survive reload",
                reloadedModule instanceof OldAnimationsModule
                        && reloadedModule.isEnabled()
                        && !((OldAnimationsModule) reloadedModule).isBlockHit()
                        && !((OldAnimationsModule) reloadedModule).isPushing()
                        && !((OldAnimationsModule) reloadedModule).isPushingParticles()
                        && !((OldAnimationsModule) reloadedModule).isSneak()
                        && !((OldAnimationsModule) reloadedModule).isHealth()
                        && ((OldAnimationsModule) reloadedModule).isArmorDamage()
                        && ((OldAnimationsModule) reloadedModule).isItemSwitch()
                        && ((OldAnimationsModule) reloadedModule).isRod());
        reloaded.shutdown();
        modules.shutdown();

        String mixinConfig = readSource("src/main/resources/mixins.phiclient.json");
        check("old animation mixins are registered",
                mixinConfig.contains("\"MixinEntityLivingBase\"")
                        && mixinConfig.contains("\"MixinItemRenderer\"")
                        && mixinConfig.contains("\"MixinLayerArmorBase\"")
                        && mixinConfig.contains("\"MixinLayerHeldItem\"")
                        && mixinConfig.contains("\"MixinPlayerControllerMP\""));

        String minecraftMixin = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "injection/mixin/mixins/MixinMinecraft.java");
        check("old animations hooks legacy block pushing interaction",
                minecraftMixin.contains("method = \"sendClickBlockToController\"")
                        && minecraftMixin.contains("keyBindUseItem.isKeyDown()")
                        && minecraftMixin.contains("getArmSwingAnimation()")
                        && minecraftMixin.contains("addBlockHitEffects"));
        String playerControllerMixin = readSource("src/main/java/org/dpdns/syscrashed/"
                + "phiclient/injection/mixin/mixins/MixinPlayerControllerMP.java");
        check("old pushing bypasses the modern hitting-block gate",
                playerControllerMixin.contains("method = \"getIsHittingBlock\"")
                        && playerControllerMixin.contains("Boolean.FALSE"));

        String itemRendererMixin = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "injection/mixin/mixins/MixinItemRenderer.java");
        check("old animations cover first-person block hit, flat items and item switching",
                itemRendererMixin.contains("method = \"renderItemInFirstPerson\"")
                        && itemRendererMixin.contains("floatValue = 0.0F")
                        && itemRendererMixin.contains("TransformType.FIRST_PERSON")
                        && itemRendererMixin.contains("TransformType.NONE")
                        && itemRendererMixin.contains("0.58800083F")
                        && itemRendererMixin.contains("method = \"updateEquippedItem\""));

        String heldItemMixin = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "injection/mixin/mixins/MixinLayerHeldItem.java");
        check("old animations cover third-person sneak and blocking poses",
                heldItemMixin.contains("ModelBiped;postRenderArm(F)V")
                        && heldItemMixin.contains("floatValue = 0.203125F")
                        && heldItemMixin.contains("getItemInUseCount() > 0")
                        && heldItemMixin.contains("EnumAction.BLOCK")
                        && heldItemMixin.contains("-60.0F"));
        String armorMixin = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "injection/mixin/mixins/MixinLayerArmorBase.java");
        check("old armor damage uses combined hurt-flash brightness",
                armorMixin.contains("method = \"shouldCombineTextures\"")
                        && armorMixin.contains("module.isArmorDamage()"));

        String entityRendererMixin = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "injection/mixin/mixins/MixinEntityRenderer.java");
        check("old sneak camera state updates camera and debug directions",
                entityRendererMixin.contains("method = \"updateRenderer\"")
                        && entityRendererMixin.contains("method = \"orientCamera\"")
                        && entityRendererMixin.contains("method = \"renderWorldDirections\"")
                        && entityRendererMixin.contains("OldAnimationSneakState"));
        String guiMixin = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "injection/mixin/mixins/MixinGuiIngame.java");
        check("old health blink suppresses only the legacy flash layer",
                guiMixin.contains("method = \"renderPlayerStats\"")
                        && guiMixin.contains("endStartSection")
                        && guiMixin.contains("drawTexturedModalRect")
                        && guiMixin.contains("+ 54")
                        && guiMixin.contains("Potion.poison"));
    }

    private static void checkMotionBlur() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-motion-blur").toFile();
        File configFile = new File(root, "modules.properties");
        PhiModuleManager modules = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(configFile));
        modules.init();

        org.dpdns.syscrashed.phiclient.management.module.PhiModule registered =
                modules.getModule(MotionBlurModule.ID);
        check("motion blur module is registered",
                registered instanceof MotionBlurModule);
        check("motion blur belongs to the RENDER category", registered != null
                && registered.getCategory() == PhiModuleCategory.RENDER);
        check("motion blur starts disabled", registered != null && !registered.isEnabled());
        check("motion blur is not a HUD catalog entry",
                PhiHudCatalog.findByModuleId(MotionBlurModule.ID) == null);
        check("motion blur maps to the motion-trails icon",
                ModuleBrowserIcons.iconFor(registered) == PhiIcons.MOTION_BLUR);
        check("motion blur icon resource is bundled",
                readSource("src/main/resources/assets/phiclient/images/"
                        + "icon-motion-blur.svg").contains("stroke-width=\"0.32\""));
        MotionBlurModule module = registered instanceof MotionBlurModule
                ? (MotionBlurModule) registered : null;
        check("motion blur exposes Soar type and amount settings",
                module != null
                        && module.getSettings().size() == 2
                        && module.getSetting(MotionBlurModule.SETTING_TYPE)
                        instanceof PhiChoiceSetting
                        && module.getSetting(MotionBlurModule.SETTING_AMOUNT)
                        instanceof PhiNumberSetting);
        check("motion blur defaults to Shader with amount 0.5",
                module != null
                        && module.getMode() == MotionBlurModule.Mode.SHADER
                        && Math.abs(module.getAmount() - 0.5F) < 0.0001F);

        PhiNumberSetting amount = (PhiNumberSetting) module.getSetting(
                MotionBlurModule.SETTING_AMOUNT);
        check("motion blur amount uses the Soar range and step",
                Math.abs(amount.getMinimum() - 0.1F) < 0.0001F
                        && Math.abs(amount.getMaximum() - 0.9F) < 0.0001F
                        && Math.abs(amount.getStep() - 0.01F) < 0.0001F
                        && Math.abs(amount.snap(0.65F) - 0.65F) < 0.0001F
                        && Math.abs(amount.snap(-1.0F) - 0.1F) < 0.0001F
                        && Math.abs(amount.snap(2.0F) - 0.9F) < 0.0001F);
        @SuppressWarnings("unchecked")
        PhiChoiceSetting<MotionBlurModule.Mode> type =
                (PhiChoiceSetting<MotionBlurModule.Mode>) module.getSetting(
                        MotionBlurModule.SETTING_TYPE);
        MotionBlurModule.Mode[] options = type.getOptions();
        check("motion blur type options are Accum then Shader",
                options.length == 2
                        && options[0] == MotionBlurModule.Mode.ACCUM
                        && options[1] == MotionBlurModule.Mode.SHADER);
        check("motion blur setting codecs normalize canonical values",
                "shader".equals(type.normalizeEncoded("SHADER"))
                        && "accum".equals(type.normalizeEncoded("accum"))
                        && "0.65".equals(amount.normalizeEncoded("0.65"))
                        && amount.normalizeEncoded("0.95") == null);

        Set<String> englishKeys = readLanguageKeys(projectRoot().resolve(
                "src/main/resources/assets/phiclient/lang/en_US.lang"));
        check("motion blur language keys are defined",
                englishKeys.contains("module.motion-blur.name")
                        && englishKeys.contains("module.motion-blur.description")
                        && englishKeys.contains("setting.motion-blur.type.name")
                        && englishKeys.contains("setting.motion-blur.type.description")
                        && englishKeys.contains("setting.motion-blur.type.option.accum")
                        && englishKeys.contains("setting.motion-blur.type.option.shader")
                        && englishKeys.contains("setting.motion-blur.amount.name")
                        && englishKeys.contains("setting.motion-blur.amount.description"));

        check("motion blur module can be enabled",
                modules.setEnabled(registered, true) && registered.isEnabled());
        check("motion blur type setting persists",
                modules.setSettingValue(MotionBlurModule.ID,
                        MotionBlurModule.SETTING_TYPE, "accum")
                        && module.getMode() == MotionBlurModule.Mode.ACCUM);
        check("motion blur amount setting persists",
                modules.setSettingValue(MotionBlurModule.ID,
                        MotionBlurModule.SETTING_AMOUNT, "0.65")
                        && Math.abs(module.getAmount() - 0.65F) < 0.0001F);
        PhiModuleManager reloaded = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(configFile));
        reloaded.init();
        org.dpdns.syscrashed.phiclient.management.module.PhiModule reloadedModule =
                reloaded.getModule(MotionBlurModule.ID);
        check("motion blur module state survives reload",
                reloadedModule instanceof MotionBlurModule
                        && reloadedModule.isEnabled()
                        && ((MotionBlurModule) reloadedModule).getMode()
                        == MotionBlurModule.Mode.ACCUM
                        && Math.abs(((MotionBlurModule) reloadedModule).getAmount() - 0.65F)
                        < 0.0001F);
        check("motion blur reset restores Soar defaults",
                reloaded.resetSettings(MotionBlurModule.ID)
                        && ((MotionBlurModule) reloadedModule).getMode()
                        == MotionBlurModule.Mode.SHADER
                        && Math.abs(((MotionBlurModule) reloadedModule).getAmount() - 0.5F)
                        < 0.0001F);
        reloaded.shutdown();
        modules.shutdown();

        String mixin = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "injection/mixin/mixins/MixinEntityRenderer.java");
        check("motion blur hooks after world rendering and before HUD",
                mixin.contains("method = \"updateCameraAndRender\"")
                        && mixin.contains(
                        "Lnet/minecraft/client/shader/Framebuffer;bindFramebuffer(Z)V")
                        && mixin.contains("MotionBlurModule.getActive()")
                        && mixin.contains("module.getMode() == MotionBlurModule.Mode.SHADER")
                        && mixin.contains(
                        "MotionBlurRenderer.get().render(partialTicks, module.getAmount())"));
        String minecraftMixin = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "injection/mixin/mixins/MixinMinecraft.java");
        check("motion blur hooks Accum mode at the Soar display boundary",
                minecraftMixin.contains("method = \"updateDisplay\"")
                        && minecraftMixin.contains(
                        "module.getMode() == MotionBlurModule.Mode.ACCUM")
                        && minecraftMixin.contains(
                        "MotionBlurRenderer.get().renderAccum(module.getAmount())"));

        String postPipeline = readSource("src/main/resources/assets/minecraft/shaders/"
                + "post/motion_blur.json");
        check("motion blur keeps Soar three-pass post pipeline",
                postPipeline.contains("\"minecraft:main\"")
                        && postPipeline.contains("\"PrevSampler\"")
                        && postPipeline.contains("\"previous\"")
                        && postPipeline.contains("\"blit\""));
        String fragmentShader = readSource("src/main/resources/assets/minecraft/shaders/"
                + "program/motion_blur.fsh");
        check("motion blur shader mixes current and previous frames",
                fragmentShader.contains("mix(texture2D(DiffuseSampler")
                        && fragmentShader.contains("PrevSampler")
                        && fragmentShader.contains("BlurFactor"));
        String programDefinition = readSource("src/main/resources/assets/minecraft/shaders/"
                + "program/motion_blur.json");
        check("motion blur shader exposes BlurFactor",
                programDefinition.contains("\"BlurFactor\""));

        String renderer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "management/render/MotionBlurRenderer.java");
        check("motion blur uses the SoarClient ShaderGroup pipeline",
                renderer.contains("shaders/post/motion_blur.json")
                        && renderer.contains("new ShaderGroup(")
                        && renderer.contains(
                        "createBindFramebuffers(minecraft.displayWidth, minecraft.displayHeight)")
                        && renderer.contains("loadShaderGroup(partialTicks)")
                        && renderer.contains("GlStateManager.matrixMode(GL11.GL_TEXTURE)")
                        && renderer.contains("GlStateManager.loadIdentity()"));
        check("motion blur shader uses the configured amount without time scaling",
                renderer.contains("render(float partialTicks, float amount)")
                        && renderer.contains("clamp(amount, 0.0F, 1.0F)")
                        && renderer.contains("\"BlurFactor\"")
                        && !renderer.contains("retentionForDelta")
                        && !renderer.contains("MotionBlurTiming"));
        check("motion blur keeps Soar Accum mode as an explicit alternative",
                renderer.contains("renderAccum(float amount)")
                        && renderer.contains("GL11.glAccum(GL11.GL_MULT")
                        && renderer.contains("GL11.glAccum(GL11.GL_ACCUM")
                        && renderer.contains("GL11.glAccum(GL11.GL_RETURN")
                        && renderer.contains("GL11.GL_INVALID_OPERATION")
                        && renderer.contains("accumFailed"));
        check("motion blur does not restore the rejected fixed-pipeline copy path",
                !renderer.contains("glCopyTexSubImage2D")
                        && !renderer.contains("GL_CONSTANT_ALPHA")
                        && !renderer.contains("GL11.glBegin"));

        String settingsView = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/screen/category/modules/ModuleSettingsView.java");
        check("module settings page renders Number and Choice controls",
                settingsView.contains("new ModuleNumberSettingRow")
                        && settingsView.contains("new ModuleChoiceSettingRow"));
        String modulesCategory = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/screen/category/ModulesCategory.java");
        check("module settings page receives release and hide commits",
                modulesCategory.contains("this.settings.mouseReleased")
                        && modulesCategory.contains("this.settings.finishInteractions()"));
        boolean controlsFit = true;
        int[][] viewports = {
                {1920, 1080, 2},
                {1280, 720, 2},
                {2560, 1440, 3},
                {854, 480, 1}
        };
        for (int[] viewport : viewports) {
            PhiHubLayout hub = new PhiHubLayout();
            hub.update(viewport[0], viewport[1], viewport[0] / viewport[2],
                    viewport[1] / viewport[2], 1000.0F);
            ModuleSettingsLayout layout = new ModuleSettingsLayout();
            layout.update(hub);
            float scale = layout.uiScale();
            float usableWidth = layout.rowWidth() - 2.0F * 14.0F * scale;
            float reservedWidth = (126.0F + 12.0F) * scale;
            controlsFit = controlsFit
                    && usableWidth - reservedWidth >= 40.0F * scale
                    && layout.rowHeight() >= 26.0F * scale;
        }
        check("motion blur setting controls fit every supported row layout", controlsFit);
    }

    private static void checkZoomModel() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-zoom-model").toFile();
        File configFile = new File(root, "modules.properties");
        PhiModuleManager modules = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(configFile));
        modules.init();

        org.dpdns.syscrashed.phiclient.management.module.PhiModule registered =
                modules.getModule(ZoomModule.ID);
        check("zoom module is registered", registered instanceof ZoomModule);
        check("zoom belongs to the PLAYER category", registered != null
                && registered.getCategory() == PhiModuleCategory.PLAYER);
        check("zoom starts disabled", registered != null && !registered.isEnabled());
        check("zoom is not a HUD catalog entry",
                PhiHudCatalog.findByModuleId(ZoomModule.ID) == null);
        check("zoom maps to the zoom-in icon",
                ModuleBrowserIcons.iconFor(registered) == PhiIcons.ZOOM);
        String zoomIcon = readSource("src/main/resources/assets/phiclient/images/"
                + "icon-zoom.svg");
        check("zoom icon uses the normalized Lucide zoom-in glyph",
                zoomIcon.contains("viewBox=\"0 0 24 24\"")
                        && zoomIcon.contains("stroke=\"currentColor\"")
                        && zoomIcon.contains("stroke-width=\"1.98\"")
                        && zoomIcon.contains("<circle cx=\"11\" cy=\"11\" r=\"8\"")
                        && zoomIcon.contains("x1=\"21\" x2=\"16.65\"")
                        && zoomIcon.contains("x1=\"11\" x2=\"11\" y1=\"8\" y2=\"14\"")
                        && zoomIcon.contains("x1=\"8\" x2=\"14\" y1=\"11\" y2=\"11\"")
                        && !zoomIcon.contains("fill=\"currentColor\""));

        ZoomModule zoom = registered instanceof ZoomModule ? (ZoomModule) registered : null;
        List<String> settingKeys = new ArrayList<String>();
        if (zoom != null) {
            for (org.dpdns.syscrashed.phiclient.management.module.setting.PhiSetting<?> setting
                    : zoom.getSettings()) {
                settingKeys.add(setting.getKey());
            }
        }
        check("zoom exposes six settings in approved order",
                settingKeys.equals(Arrays.asList(ZoomModule.SETTING_SCROLL,
                        ZoomModule.SETTING_SMOOTH_ZOOM, ZoomModule.SETTING_ZOOM_SPEED,
                        ZoomModule.SETTING_FACTOR, ZoomModule.SETTING_SMOOTH_CAMERA,
                        ZoomModule.SETTING_KEYBIND)));
        check("zoom defaults match the approved values",
                zoom != null
                        && !zoom.isScroll()
                        && !zoom.isSmoothZoom()
                        && Math.abs(zoom.getZoomSpeed() - 14.0F) < 0.0001F
                        && Math.abs(zoom.getFactor() - 4.0F) < 0.0001F
                        && zoom.isSmoothCamera()
                        && zoom.getKeybindSetting().getKeyCode() == Keyboard.KEY_C);

        PhiNumberSetting zoomSpeed = zoom != null
                ? (PhiNumberSetting) zoom.getSetting(ZoomModule.SETTING_ZOOM_SPEED) : null;
        PhiNumberSetting factor = zoom != null
                ? (PhiNumberSetting) zoom.getSetting(ZoomModule.SETTING_FACTOR) : null;
        check("zoom speed uses the integer 5-20 range",
                zoomSpeed != null
                        && Math.abs(zoomSpeed.getMinimum() - 5.0F) < 0.0001F
                        && Math.abs(zoomSpeed.getMaximum() - 20.0F) < 0.0001F
                        && Math.abs(zoomSpeed.getStep() - 1.0F) < 0.0001F
                        && Math.abs(zoomSpeed.snap(14.0F) - 14.0F) < 0.0001F);
        check("zoom factor uses the integer 2-15 range",
                factor != null
                        && Math.abs(factor.getMinimum() - 2.0F) < 0.0001F
                        && Math.abs(factor.getMaximum() - 15.0F) < 0.0001F
                        && Math.abs(factor.getStep() - 1.0F) < 0.0001F
                        && Math.abs(factor.snap(4.0F) - 4.0F) < 0.0001F);

        check("keybind codec, invalid fallback and capture routing hold",
                ZoomKeybindCheck.keybindCodecAndCapture());
        check("whole zoom settings format as integers", ZoomKeybindCheck.wholeNumberFormatting());
        check("zoom setting controls fit nine viewport groups",
                ZoomKeybindCheck.settingsGeometryFitsViewports());

        Set<String> englishKeys = readLanguageKeys(projectRoot().resolve(
                "src/main/resources/assets/phiclient/lang/en_US.lang"));
        Set<String> chineseKeys = readLanguageKeys(projectRoot().resolve(
                "src/main/resources/assets/phiclient/lang/zh_CN.lang"));
        Set<String> japaneseKeys = readLanguageKeys(projectRoot().resolve(
                "src/main/resources/assets/phiclient/lang/ja_JP.lang"));
        List<String> requiredZoomKeys = Arrays.asList(
                "module.zoom.name",
                "module.zoom.description",
                "setting.zoom.scroll.name",
                "setting.zoom.scroll.description",
                "setting.zoom.smoothZoom.name",
                "setting.zoom.smoothZoom.description",
                "setting.zoom.zoomSpeed.name",
                "setting.zoom.zoomSpeed.description",
                "setting.zoom.factor.name",
                "setting.zoom.factor.description",
                "setting.zoom.smoothCamera.name",
                "setting.zoom.smoothCamera.description",
                "setting.zoom.keybind.name",
                "setting.zoom.keybind.description",
                "modules.settings.keybind.capture",
                "modules.settings.keybind.reserved");
        check("zoom language keys are defined in all three languages",
                englishKeys.containsAll(requiredZoomKeys)
                        && chineseKeys.containsAll(requiredZoomKeys)
                        && japaneseKeys.containsAll(requiredZoomKeys));

        PhiProfileSchema schema = PhiProfileSchema.capture(modules,
                PhiCosmeticCatalog.builtIn());
        PhiProfileSnapshot defaultSnapshot = captureSnapshot(modules);
        check("invalid keybind updates do not change the zoom setting",
                !modules.setSettingValue(ZoomModule.ID, ZoomModule.SETTING_KEYBIND,
                        Integer.toString(Keyboard.KEY_RSHIFT))
                        && zoom != null
                        && zoom.getKeybindSetting().getKeyCode() == Keyboard.KEY_C);
        boolean configured = modules.setEnabled(registered, true)
                && modules.setSettingValue(ZoomModule.ID, ZoomModule.SETTING_SCROLL, "true")
                && modules.setSettingValue(ZoomModule.ID,
                ZoomModule.SETTING_SMOOTH_ZOOM, "true")
                && modules.setSettingValue(ZoomModule.ID,
                ZoomModule.SETTING_ZOOM_SPEED, "18")
                && modules.setSettingValue(ZoomModule.ID, ZoomModule.SETTING_FACTOR, "6")
                && modules.setSettingValue(ZoomModule.ID,
                ZoomModule.SETTING_SMOOTH_CAMERA, "false")
                && modules.setSettingValue(ZoomModule.ID, ZoomModule.SETTING_KEYBIND,
                Integer.toString(Keyboard.KEY_B));
        check("zoom settings update and persist through the module manager",
                configured && zoom != null && zoom.isScroll() && zoom.isSmoothZoom()
                        && Math.abs(zoom.getZoomSpeed() - 18.0F) < 0.0001F
                        && Math.abs(zoom.getFactor() - 6.0F) < 0.0001F
                        && !zoom.isSmoothCamera()
                        && zoom.getKeybindSetting().getKeyCode() == Keyboard.KEY_B);

        PhiProfileSnapshot configuredSnapshot = captureSnapshot(modules);
        PhiProfileDiff zoomDiff = PhiProfileDiff.between(
                defaultSnapshot, configuredSnapshot, schema);
        boolean keybindDiff = false;
        for (PhiProfileDiff.Entry entry : zoomDiff.getEntries()) {
            if ("setting.zoom.keybind.name".equals(entry.getLabelKey())
                    && "module.zoom.name".equals(entry.getOwnerKey())
                    && entry.getKind() == PhiProfileDiff.ValueKind.KEYBIND
                    && Integer.toString(Keyboard.KEY_C).equals(entry.getBefore())
                    && Integer.toString(Keyboard.KEY_B).equals(entry.getAfter())
                    && "B".equals(ProfileRenderer.formatValue(entry, entry.getAfter()))) {
                keybindDiff = true;
            }
        }
        check("Profile diff renders keybinds with readable key names", keybindDiff);

        PhiProfileCodec codec = new PhiProfileCodec(PhiClient.VERSION);
        PhiProfileDocument document = new PhiProfileDocument(
                PhiProfileManifest.create("Zoom Profile", "Zoom model check",
                        PhiClient.VERSION, PhiClient.VERSION),
                configuredSnapshot);
        String encoded = codec.encode(document);
        List<String> notes = new ArrayList<String>();
        PhiProfileDocument decoded = codec.decode(
                encoded.getBytes(StandardCharsets.UTF_8), schema, notes);
        PhiProfileSnapshot.ModuleState decodedZoom =
                decoded.getSnapshot().getModule(ZoomModule.ID);
        check("Profile stores Zoom keybind as a stable integer",
                encoded.contains("\"keybind\": \""
                        + Integer.toString(Keyboard.KEY_B) + "\""));
        check("Profile round-trips every Zoom setting",
                decodedZoom != null
                        && decodedZoom.isEnabled()
                        && "true".equals(decodedZoom.getSettings().get(
                        ZoomModule.SETTING_SCROLL))
                        && "true".equals(decodedZoom.getSettings().get(
                        ZoomModule.SETTING_SMOOTH_ZOOM))
                        && "18.0".equals(decodedZoom.getSettings().get(
                        ZoomModule.SETTING_ZOOM_SPEED))
                        && "6.0".equals(decodedZoom.getSettings().get(ZoomModule.SETTING_FACTOR))
                        && "false".equals(decodedZoom.getSettings().get(
                        ZoomModule.SETTING_SMOOTH_CAMERA))
                        && Integer.toString(Keyboard.KEY_B).equals(
                        decodedZoom.getSettings().get(ZoomModule.SETTING_KEYBIND))
                        && notes.isEmpty());

        modules.shutdown();
        PhiModuleManager reloaded = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(configFile));
        reloaded.init();
        org.dpdns.syscrashed.phiclient.management.module.PhiModule reloadedRegistered =
                reloaded.getModule(ZoomModule.ID);
        ZoomModule reloadedZoom = reloadedRegistered instanceof ZoomModule
                ? (ZoomModule) reloadedRegistered : null;
        check("zoom module and settings survive reload",
                reloadedZoom != null
                        && reloadedRegistered.isEnabled()
                        && reloadedZoom.isScroll()
                        && reloadedZoom.isSmoothZoom()
                        && Math.abs(reloadedZoom.getZoomSpeed() - 18.0F) < 0.0001F
                        && Math.abs(reloadedZoom.getFactor() - 6.0F) < 0.0001F
                        && !reloadedZoom.isSmoothCamera()
                        && reloadedZoom.getKeybindSetting().getKeyCode() == Keyboard.KEY_B);
        check("zoom reset restores every default",
                reloaded.resetSettings(ZoomModule.ID)
                        && reloadedZoom != null
                        && !reloadedZoom.isScroll()
                        && !reloadedZoom.isSmoothZoom()
                        && Math.abs(reloadedZoom.getZoomSpeed() - 14.0F) < 0.0001F
                        && Math.abs(reloadedZoom.getFactor() - 4.0F) < 0.0001F
                        && reloadedZoom.isSmoothCamera()
                        && reloadedZoom.getKeybindSetting().getKeyCode() == Keyboard.KEY_C);
        reloaded.shutdown();

        String settingsView = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/screen/category/modules/ModuleSettingsView.java");
        String modulesCategory = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/screen/category/ModulesCategory.java");
        String guiHub = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/screen/GuiPhiHub.java");
        check("settings page renders keybind rows and routes capture input",
                settingsView.contains("new ModuleKeybindSettingRow")
                        && settingsView.contains("public boolean keyTyped(")
                        && settingsView.contains("isCapturingKeybind()")
                        && modulesCategory.contains("this.settings.keyTyped(")
                        && modulesCategory.contains("this.settings.cancelKeybindCapture()")
                        && modulesCategory.contains("claimsKeyPress(int keyCode)")
                        && guiHub.contains("this.currentCategory.claimsKeyPress(key)"));
        String renderer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/screen/category/profile/ProfileRenderer.java");
        check("Profile renderer formats keybind values from numeric codes",
                renderer.contains("ValueKind.KEYBIND")
                        && renderer.contains("formatKeybind(raw)")
                        && renderer.contains("PhiKeybindSetting.keyNameFor(keyCode)"));
    }

    private static void checkZoomRuntime() throws Exception {
        check("zoom wheel direction, step and bounds hold",
                ZoomStateCheck.scrollDirectionsAndBounds());
        check("zoom smooth animation uses injected time and target snap",
                ZoomStateCheck.smoothCurveUsesInjectedTime());
        check("zoom animation speed is capped", ZoomStateCheck.speedIsCappedAndSnaps());
        check("zoom release and reset restore transient state",
                ZoomStateCheck.releaseAndResetRestore());
        check("zoom FOV stays upright across the configured divisor range",
                ZoomStateCheck.fovStaysUprightAcrossRange());
        check("zoom sub-millisecond frames advance smoothly",
                ZoomStateCheck.subMillisecondFramesAdvanceSmoothly());
        check("zoom widening frames refresh visible chunks",
                ZoomStateCheck.wideningRefreshesVisibility());

        final boolean[] observed = {false};
        final int[] wheel = {0};
        final Object listener = new Object() {
            @EventTarget
            public void onMouseScroll(EventMouseScroll event) {
                observed[0] = true;
                wheel[0] = event.getWheel();
                event.cancel();
            }
        };
        EventManager eventManager = PhiClient.getInstance().getEventManager();
        eventManager.register(listener);
        EventMouseScroll scrollEvent = new EventMouseScroll(120);
        try {
            scrollEvent.call();
        } finally {
            eventManager.unregister(listener);
        }
        check("mouse scroll event dispatches and carries raw cancellation",
                observed[0] && wheel[0] == 120 && scrollEvent.isCancelled());

        File root = Files.createTempDirectory("phiclient-check-zoom-runtime").toFile();
        PhiModuleManager modules = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(new File(root, "modules.properties")));
        modules.init();
        org.dpdns.syscrashed.phiclient.management.module.PhiModule registered =
                modules.getModule(ZoomModule.ID);
        boolean lifecycle = modules.setEnabled(registered, true)
                && registered.isEnabled()
                && modules.setEnabled(registered, false)
                && !registered.isEnabled()
                && registered instanceof ZoomModule
                && Math.abs(((ZoomModule) registered).getCurrentFactor() - 1.0F) < 0.0001F;
        modules.shutdown();
        check("zoom lifecycle registers, prepares and cleans up", lifecycle);

        String zoomModule = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "management/module/impl/ZoomModule.java");
        check("zoom runtime connects key state, render frames and wheel input",
                zoomModule.contains("@EventTarget")
                        && zoomModule.contains(
                        "public void onRenderFrame(EventRenderFrame event)")
                        && !zoomModule.contains("public void onTick(EventTick event)")
                        && zoomModule.contains("this.keybind.isKeyDown()")
                        && zoomModule.contains(
                        "this.state.beginForDivisor(this.factor.getFloatValue())")
                        && !zoomModule.contains("this.state.beginForDivisor(1.0F /")
                        && zoomModule.contains("this.state.release()")
                        && zoomModule.contains("public void onScroll(EventMouseScroll event)")
                        && zoomModule.contains("event.cancel()")
                        && zoomModule.contains("this.state.updateAnimation(")
                        && zoomModule.contains("System.nanoTime()")
                        && !zoomModule.contains("System.currentTimeMillis()")
                        && zoomModule.contains(
                        "ZoomState.widensView(this.lastRenderedFactor, multiplier)")
                        && zoomModule.contains("this.lastRenderedFactor = multiplier"));
        check("zoom runtime temporarily owns and restores smooth camera",
                zoomModule.contains("captureSmoothCamera(minecraft.gameSettings.smoothCamera)")
                        && zoomModule.contains("minecraft.gameSettings.smoothCamera = true")
                        && zoomModule.contains("minecraft.gameSettings.smoothCamera = "
                        + "this.state.getPreviousSmoothCamera()")
                        && zoomModule.contains("protected void onSettingChanged(")
                        && zoomModule.contains("protected void onCleanup()")
                        && zoomModule.contains("this.state.reset(System.nanoTime())")
                        && occurrences(zoomModule, "restoreSmoothCamera(") >= 4
                        && !zoomModule.contains("saveGameSettings"));
        check("zoom FOV widening marks world entity lists dirty",
                zoomModule.contains("minecraft.renderGlobal.setDisplayListEntitiesDirty()")
                        && zoomModule.contains(
                        "if (ZoomState.widensView(this.lastRenderedFactor, multiplier))")
                        && zoomModule.contains("this.lastRenderedFactor = multiplier"));

        String mouseMixin = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "injection/mixin/mixins/MixinMinecraftMouse.java");
        check("mouse mixin adds wheel cancellation while preserving CPS observation",
                mouseMixin.contains("target = \"Lorg/lwjgl/input/Mouse;getEventDWheel()I\"")
                        && mouseMixin.contains("new EventMouseScroll(wheel)")
                        && mouseMixin.contains("event.isCancelled() ? 0 : wheel")
                        && mouseMixin.contains("if (wheel == 0)")
                        && mouseMixin.indexOf("if (wheel == 0)")
                        < mouseMixin.indexOf("new EventMouseScroll(wheel)")
                        && mouseMixin.contains("new EventMousePress(button)")
                        && occurrences(mouseMixin, "Mouse.next()") == 1);
        String rendererMixin = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "injection/mixin/mixins/MixinEntityRenderer.java");
        check("entity renderer applies the active zoom multiplier at FOV return",
                rendererMixin.contains("method = \"getFOVModifier\"")
                        && rendererMixin.contains("new EventRenderFrame().call()")
                        && rendererMixin.contains("ZoomModule.getActive()")
                        && rendererMixin.contains("module.getFovMultiplier()")
                        && rendererMixin.contains("cir.setReturnValue("));
        String mixinConfig = readSource("src/main/resources/mixins.phiclient.json");
        check("zoom mixins remain registered",
                mixinConfig.contains("\"MixinMinecraftMouse\"")
                        && mixinConfig.contains("\"MixinEntityRenderer\""));
    }

    private static void checkHudAnchors() throws Exception {
        check("right/top HUD anchors keep pinned edges fixed",
                PhiHudPlacementCheck.rightTopEdgesStayPinned());
        check("left/bottom HUD anchors keep pinned edges fixed",
                PhiHudPlacementCheck.leftBottomEdgesStayPinned());
        check("center HUD anchors keep the geometric center fixed",
                PhiHudPlacementCheck.centeredEdgesRemainBalanced());
        check("HUD scaling keeps the anchored edge fixed",
                PhiHudPlacementCheck.scalingKeepsAnchoredEdgesFixed());
        check("oversized HUD content clamps to the viewport edge",
                PhiHudPlacementCheck.oversizedHudClampsInsideViewport());
        String controller = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/hud/"
                + "editor/HudEditorController.java");
        String renderer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/hud/"
                + "editor/HudEditorRenderer.java");
        check("HUD editor owns the anchor selector input and persistence path",
                controller.contains("this.anchorSelector.contains(mouseX, mouseY)")
                        && controller.contains("applyAnchorSelection(column, row)")
                        && controller.contains("updateAnchorSelectorGeometry()")
                        && renderer.contains("drawAnchorSelector("));
        String selector = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/hud/"
                + "editor/HudEditorAnchorSelector.java");
        check("HUD editor anchor selector is a larger axis-aligned square without sheen",
                selector.contains("CELL_SIZE = 14.0F")
                        && selector.contains("PANEL_SIZE = GRID_SIZE + PADDING * 2.0F")
                        && selector.contains("private final float size;")
                        && !selector.contains("private final float width;")
                        && !selector.contains("private final float height;")
                        && !selector.contains("PhiSkew")
                        && renderer.contains("panelSize, panelSize")
                        && renderer.contains("cellSize, cellSize")
                        && renderer.contains("nvg.translate(offsetX, 0.0F)")
                        && renderer.contains("nvg.setGlobalAlpha(alpha)")
                        && renderer.contains("nvg.resetGlobalAlpha()")
                        && renderer.contains("ANCHOR_SELECTOR_SLIDE_SCALE = 0.5F")
                        && renderer.contains("anchorSelectorEntranceOffsetX(")
                        && renderer.contains("selector.getEntranceStartOffsetSign()")
                        && renderer.contains("PhiOverlayMotion.REPLACEMENT_DURATION_MS")
                        && renderer.contains("PhiOverlayMotion.replacementEntranceOffsetX")
                        && renderer.contains("PhiOverlayMotion.replacementEntranceAlpha")
                        && !renderer.contains("anchorSheen")
                        && !renderer.contains("PhiSheen"));
    }

    private static void checkAccountConsistency() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-accounts").toFile();
        PhiAccount offline = PhiAccount.offline("NoSession");
        File failedSessionFile = new File(root, "offline-failed.properties");
        writeAccountConfig(failedSessionFile, offline, Arrays.asList(offline));
        PhiAccountManager failedSession = new PhiAccountManager(failedSessionFile,
                new PhiMemoryCredentialStore(), null, new FixedSessionApplier(false));
        failedSession.init();
        check("offline session failure has explicit state",
                failedSession.sessionState()
                        == PhiAccountManager.SessionState.OFFLINE_SESSION_FAILED);
        check("offline session failure blocks game entry", !failedSession.canEnterGame());

        File createFailedFile = new File(root, "create-failed.properties");
        PhiAccountManager createFailed = new PhiAccountManager(createFailedFile,
                new PhiMemoryCredentialStore(), null, new FixedSessionApplier(false));
        createFailed.init();
        check("offline creation with failed session is not enterable",
                createFailed.create("Created") == null
                        && createFailed.sessionState()
                        == PhiAccountManager.SessionState.OFFLINE_SESSION_FAILED
                        && !createFailed.canEnterGame());

        UUIDHolder ids = new UUIDHolder();
        File blockedFile = new File(root, "blocked-delete.properties");
        PhiCredentialStore blockedCredentials = new PhiMemoryCredentialStore();
        blockedCredentials.store(ids.microsoft.accountId(), "refresh-token");
        writeAccountConfig(blockedFile, offline, Arrays.asList(offline, ids.microsoft));
        PhiAccountManager blocked = new PhiAccountManager(blockedFile, blockedCredentials, null,
                new FixedSessionApplier(true));
        blocked.init();
        Files.deleteIfExists(blockedFile.toPath());
        check("blocked account path is created", blockedFile.mkdir());
        check("config write failure leaves account and credential",
                !blocked.delete(ids.microsoft)
                        && blocked.accounts().contains(ids.microsoft)
                        && blockedCredentials.load(ids.microsoft.accountId()).getStatus()
                        == PhiCredentialStore.LoadStatus.FOUND);

        File rollbackFile = new File(root, "credential-delete-failed.properties");
        RefusingDeleteCredentialStore refusingStore = new RefusingDeleteCredentialStore();
        refusingStore.store(ids.microsoft.accountId(), "refresh-token");
        writeAccountConfig(rollbackFile, offline, Arrays.asList(offline, ids.microsoft));
        PhiAccountManager rollback = new PhiAccountManager(rollbackFile, refusingStore, null,
                new FixedSessionApplier(true));
        rollback.init();
        check("credential delete failure rolls back public record",
                !rollback.delete(ids.microsoft)
                        && rollback.accounts().contains(ids.microsoft)
                        && readProperties(rollbackFile).getProperty("id.1", "")
                        .equals(ids.microsoft.accountId()));
        check("credential delete failure restores refresh token",
                refusingStore.load(ids.microsoft.accountId()).getStatus()
                        == PhiCredentialStore.LoadStatus.FOUND);

        File readyFile = new File(root, "microsoft-ready.properties");
        PhiCredentialStore readyCredentials = new PhiMemoryCredentialStore();
        readyCredentials.store(ids.microsoft.accountId(), "refresh-token");
        writeAccountConfig(readyFile, ids.microsoft, Arrays.asList(ids.microsoft));
        final Session[] localMicrosoftSession = new Session[1];
        PhiAccountManager ready = new PhiAccountManager(readyFile, readyCredentials, null,
                new PhiAccountManager.SessionApplier() {
                    @Override
                    public boolean apply(Session session) {
                        localMicrosoftSession[0] = session;
                        return true;
                    }
                });
        ready.init();
        check("verified Microsoft account is immediately enterable",
                ready.sessionState() == PhiAccountManager.SessionState.MICROSOFT_READY
                        && ready.canEnterGame());
        check("local Microsoft session uses the 1.8.9 mojang session type",
                localMicrosoftSession[0] != null
                        && localMicrosoftSession[0].getSessionType() == Session.Type.MOJANG);

        File missingFile = new File(root, "microsoft-missing-credential.properties");
        writeAccountConfig(missingFile, ids.microsoft, Arrays.asList(ids.microsoft));
        PhiAccountManager missing = new PhiAccountManager(missingFile,
                new PhiMemoryCredentialStore(), null, new FixedSessionApplier(true));
        missing.init();
        check("missing Microsoft credential requires sign-in",
                missing.sessionState()
                        == PhiAccountManager.SessionState.MICROSOFT_RELOGIN_REQUIRED
                        && !missing.canEnterGame());
    }

    private static void checkMusicLibrarySafety() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-music").toFile();
        File music = new File(root, "music");
        check("music fixture root is created", music.mkdir());
        File supported = new File(music, "playable.ogg");
        File ignored = new File(music, "notes.txt");
        write(supported, "ogg");
        write(ignored, "not audio");

        File nested = music;
        for (int depth = 1; depth <= 8; depth++) {
            nested = new File(nested, "level" + depth);
            check("music fixture depth " + depth + " is created", nested.mkdir());
        }
        File limitFile = new File(nested, "limit.ogg");
        write(limitFile, "ogg");
        File tooDeepDir = new File(nested, "level9");
        check("music fixture depth 9 is created", tooDeepDir.mkdir());
        File tooDeepFile = new File(tooDeepDir, "deep.ogg");
        write(tooDeepFile, "ogg");

        PhiMusicLibrary library = new PhiMusicLibrary(music);
        library.rescanNow();
        Set<String> names = new HashSet<String>();
        for (PhiTrack track : library.getAllTracks()) {
            names.add(track.getFile().getName());
        }
        check("music scan accepts supported audio", names.contains("playable.ogg"));
        check("music scan rejects non-audio files", !names.contains("notes.txt"));
        check("music scan enforces recursive depth", names.contains("limit.ogg")
                && !names.contains("deep.ogg"));

        library.setFavorite("playable.ogg", true);
        check("music favorites view is immutable", !canAdd(library.getFavorites(), "mutated"));
        library.shutdown();
        library.shutdown();

        PhiPlaylist playlist = new PhiPlaylist("Check");
        playlist.addTrack("playable.ogg");
        check("playlist tracks view is immutable",
                !canAdd(playlist.getTracks(), "mutated"));

        PhiMusicPlayer player = new PhiMusicPlayer();
        player.replaceTracks(Arrays.asList(supported, ignored));
        check("managed player filters unsupported files", player.getTrackCount() == 1);
        check("player track view is immutable", !canAdd(player.getTracks(), ignored));
    }

    private static void checkRenderThreadWork() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-backgrounds").toFile();
        File backgrounds = new File(root, "backgrounds");
        check("background fixture root is created", backgrounds.mkdir());
        File config = new File(root, "title.properties");
        PhiTitleBackgroundLibrary library = new PhiTitleBackgroundLibrary(backgrounds, config);
        library.load();

        File added = new File(backgrounds, "new.png");
        write(added, "png");
        List<File> changed = new ArrayList<File>();
        long deadline = System.currentTimeMillis() + 3000L;
        while (changed.isEmpty() && System.currentTimeMillis() < deadline) {
            changed = library.poll();
            if (changed.isEmpty()) {
                Thread.sleep(50L);
            }
        }
        check("background polling discovers external changes",
                changed.contains(added) && library.entries().size() == 2);
        library.shutdown();
        library.shutdown();

        String pollSource = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "management/title/PhiTitleBackgroundLibrary.java");
        check("background polling scans on the executor",
                pollSource.contains("scanExecutor.submit")
                        && pollSource.contains("applySnapshot(latest)"));

        String mapper = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/"
                + "category/music/MusicStateMapper.java");
        int cacheKeyCall = mapper.indexOf("cacheKey()");
        int visibleCall = mapper.indexOf("visibleTracks()", cacheKeyCall);
        check("Music card rebuild is gated by cache key",
                cacheKeyCall >= 0 && visibleCall > cacheKeyCall
                        && mapper.contains("getLibrary().getRevision()"));

        String profileCategory = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/screen/category/ProfileCategory.java");
        String profileManager = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "management/profile/PhiProfileManager.java");
        check("Profile statuses use one live snapshot",
                profileCategory.contains("this.manager.statuses()")
                        && !profileCategory.contains("this.manager.statusOf(")
                        && profileManager.contains("public Map<String, ProfileStatus> statuses()"));

        String titleScreen = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "screen/GuiPhiTitleScreen.java");
        check("title screen stops the background scanner on close",
                titleScreen.contains("this.library.shutdown()"));
    }

    private static <T> boolean canAdd(java.util.Collection<T> collection, T value) {
        try {
            collection.add(value);
            return true;
        } catch (UnsupportedOperationException expected) {
            return false;
        }
    }

    private static void checkMicrosoftAuthRaces() throws Exception {
        try {
            MicrosoftAuthServiceRaceCheck.run();
            check("Microsoft restore skips verification and stale results are discarded", true);
        } catch (Throwable failure) {
            fail("Microsoft restore skips verification and stale results are discarded: "
                    + failure.getMessage());
        }

        String accountManager = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "management/account/PhiAccountManager.java");
        check("account manager validates successful attempt ids",
                accountManager.contains("getAttemptId() != result.getAttemptId()"));
    }

    private static void checkWindowsCredentialPersistence() {
        try {
            check("Windows credential survives a fresh store instance",
                    WindowsCredentialStoreCheck.run());
        } catch (Throwable failure) {
            fail("Windows credential survives a fresh store instance: "
                    + failure.getMessage());
        }
    }

    private static void checkMicrosoftEntitlements() {
        try {
            MicrosoftEntitlementCheck.run();
            check("Minecraft entitlement responses use the Java item contract", true);
        } catch (Throwable failure) {
            fail("Minecraft entitlement responses use the Java item contract: "
                    + failure.getMessage());
        }
    }

    private static void checkAccountSkins() throws Exception {
        try {
            AccountSkinCheck.run();
            check("Microsoft account skin heads use the official texture contract", true);
        } catch (Throwable failure) {
            fail("Microsoft account skin heads use the official texture contract: "
                    + failure.getMessage());
        }

        String accountScene = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "screen/title/scene/AccountScene.java");
        String titleScreen = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "screen/GuiPhiTitleScreen.java");
        String headRenderer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "component/PhiAccountHeadRenderer.java");
        String skinCache = readSource("src/main/java/org/dpdns/syscrashed/phiclient/management/"
                + "account/PhiAccountSkinCache.java");
        String mixinConfig = readSource("src/main/resources/mixins.phiclient.json");
        String playerSkinMixin = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "injection/mixin/mixins/MixinAbstractClientPlayer.java");
        String localPlayerSkin = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/render/PhiLocalPlayerSkin.java");
        String homeHeadRenderer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/render/PlayerHeadRenderer.java");
        check("account rows and IAC draw smooth rounded skin heads",
                accountScene.contains("PhiAccountHeadRenderer.draw(nvg, manager, account")
                        && titleScreen.contains(
                        "PhiAccountHeadRenderer.draw(nvg, accountManager, selected")
                        && headRenderer.contains("getFileImage(cached, SOURCE_SIZE)")
                        && headRenderer.contains("drawImageRegion(")
                        && skinCache.contains("Image.SCALE_SMOOTH")
                        && !accountScene.contains("drawTextCentered(\"M\"")
                        && !titleScreen.contains("drawTextCentered(\"M\""));
        check("title IAC uses the offline mark when no account is selected",
                titleScreen.contains(
                        "if (selected == null || selected.type() == PhiAccountType.OFFLINE)")
                        && titleScreen.contains(
                        "PhiIcons.OFFLINE.draw(nvg, accountIconX, accountIconY, ACCOUNT_ICON_SIZE")
                        && !titleScreen.contains(
                        "getRasterImage(\"/assets/phiclient/images/phi_logo.png\")"));
        check("local Microsoft player uses the cached full skin",
                mixinConfig.contains("\"MixinAbstractClientPlayer\"")
                        && playerSkinMixin.contains("PhiLocalPlayerSkin.locationFor")
                        && localPlayerSkin.contains("new DynamicTexture(image)"));
        check("Home player avatar renders the inflated outer skin layer",
                homeHeadRenderer.contains("HAT_X")
                        && homeHeadRenderer.contains("PhiLocalPlayerSkin.hasOuterLayer()")
                        && homeHeadRenderer.contains("effectiveRadius + border"));
        check("IAC skin head previews are slightly smaller inside their icon slots",
                headRenderer.contains("public static final int SIZE = 14;")
                        && headRenderer.contains("private static final float OUTER_SIZE = 14.0F;")
                        && headRenderer.contains(
                        "float outerInset = (SIZE - OUTER_SIZE) * 0.5F;")
                        && headRenderer.contains("x + outerInset, y + outerInset,")
                        && titleScreen.contains(
                        "accountIconLeft = accountX + (ACCOUNT_SIZE")
                        && accountScene.contains(
                        "iconTop = rowTop + (ROW_HEIGHT - ICON_SIZE) * 0.5F"));
        check("Home Microsoft avatar uses the standalone cropped head",
                homeHeadRenderer.contains("manager.skinHeadFile(account)")
                        && homeHeadRenderer.contains(
                        "nvg.getFileImage(cached, PhiAccountSkinCache.HEAD_IMAGE_SIZE)")
                        && homeHeadRenderer.contains("manager.isSkinHeadRounded(account)"));
        check("3D skins disable avatar rounding",
                homeHeadRenderer.contains("outerLayer ? 0.0F : radius")
                        && headRenderer.contains("manager.isSkinHeadRounded(account)")
                        && headRenderer.contains("roundedSkin ? radius + 1.0F : 0.0F"));
    }

    private static void writeAccountConfig(File file, PhiAccount current,
                                           List<PhiAccount> accounts) {
        Properties properties = new Properties();
        properties.setProperty("version", "2");
        properties.setProperty("count", String.valueOf(accounts.size()));
        properties.setProperty("applied", "true");
        properties.setProperty("current", current.accountId());
        for (int index = 0; index < accounts.size(); index++) {
            PhiAccount account = accounts.get(index);
            properties.setProperty("id." + index, account.accountId());
            properties.setProperty("name." + index, account.name());
            properties.setProperty("uuid." + index, account.uuid());
            properties.setProperty("type." + index, account.type().key());
        }
        PhiConfigIO.saveProperties(file, properties, "check accounts", "[Checks] ");
    }

    private static void checkPressFeedback() {
        float start = PressScaleCheck.scaleAt(0L);
        float halfwayUp = PressScaleCheck.scaleAt(60L);
        float peak = PressScaleCheck.scaleAt(120L);
        float halfwayDown = PressScaleCheck.scaleAt(210L);
        float end = PressScaleCheck.scaleAt(300L);
        check("press feedback starts at rest", close(start, 1.0F));
        check("press feedback rises smoothly", halfwayUp > start && halfwayUp < peak);
        check("press feedback peaks continuously at 120ms", close(peak, 1.06F));
        check("press feedback shrinks smoothly", halfwayDown > end && halfwayDown < peak);
        check("press feedback returns to rest at 300ms", close(end, 1.0F));
    }

    private static void checkModuleSettingControlMotion() throws Exception {
        check("continuous slider motion eases small steps",
                PhiMotionValueCheck.continuousSmallStepEases());
        check("discrete control motion keeps snap behavior",
                PhiMotionValueCheck.discreteSmallStepSnaps());
        check("continuous control motion converges monotonically",
                PhiMotionValueCheck.continuousMotionConvergesMonotonically());
        check("immediate motion positioning clamps and replaces the value",
                PhiMotionValueCheck.immediatePositionClampsAndReplacesValue());
        check("numeric slider matches the Soar track and thumb geometry",
                ModuleSettingControlMotionCheck.sliderMetricsMatchDesign());
        check("numeric slider keeps the Soar-style inset thumb travel",
                ModuleSettingControlMotionCheck.sliderTravelMatchesDesign());
        check("numeric slider gradient fill follows the thumb",
                ModuleSettingControlMotionCheck.sliderFillMatchesDesign());
        check("choice selector label enters from the click direction",
                ModuleSettingControlMotionCheck.choiceLabelMatchesDesign());
        check("choice selector arrow feedback matches the design",
                ModuleSettingControlMotionCheck.choiceArrowFeedbackMatchesDesign());

        String numberRow = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/screen/category/modules/ModuleNumberSettingRow.java");
        String choiceRow = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/screen/category/modules/ModuleChoiceSettingRow.java");
        check("module setting controls use frame-time shared motion",
                numberRow.contains("PhiMotionValue")
                        && numberRow.contains("updateContinuous")
                        && numberRow.contains("MOTION_SPEED = 16.0F")
                        && numberRow.contains("nvg.drawRoundedRect(trackX")
                        && numberRow.contains("nvg.drawGradientRoundedRect(trackX")
                        && numberRow.contains("nvg.drawGradientRoundedRect(handleX")
                        && numberRow.contains("nvg.drawTextCentered(value, handleCenterX")
                        && numberRow.contains("TRACK_HEIGHT = 4.0F")
                        && numberRow.contains("THUMB_DIAMETER = 8.0F")
                        && !numberRow.contains("drawSkewRect")
                        && choiceRow.contains("PhiMotionValue")
                        && choiceRow.contains("LABEL_SPEED = 16.0F")
                        && choiceRow.contains("ARROW_SPEED = 20.0F"));
        check("slider motion does not change its snapped commit value",
                numberRow.contains("float requested = this.setting.snap(this.previewValue);")
                        && numberRow.contains("requestValue(Float.toString(requested))")
                        && !numberRow.contains("requestValue(Float.toString(visual"));
        check("choice animation leaves selection and commit ownership intact",
                choiceRow.contains("selectOption(this.setting.previous(), 1)")
                        && choiceRow.contains("selectOption(this.setting.next(), -1)")
                        && choiceRow.contains("requestValue(optionId)")
                        && choiceRow.contains("clearPendingTransition()"));
    }

    private static void checkHubListenerLifecycle() throws Exception {
        String hub = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/"
                + "GuiPhiHub.java");
        check("Hub language listener is registered on entry and removed on close",
                hub.contains("PhiI18n.addListener(this.languageListener)")
                        && hub.contains("PhiI18n.removeListener(this.languageListener)")
                        && !hub.contains("PhiI18n.addListener(new PhiI18n.LanguageListener"));
    }

    private static void checkSharedPageTransition() throws Exception {
        PhiPageTransition<String> transition = new PhiPageTransition<String>(5);
        check("page transition starts idle", !transition.isRunning());
        transition.start(Direction.FORWARDS);
        check("page transition starts running", transition.isRunning());
        transition.stop();
        check("page transition can stop", !transition.isRunning());

        transition.start(Direction.BACKWARDS);
        Thread.sleep(20L);
        transition.advance();
        check("page transition completes", !transition.isRunning());

        List<String> categories = Arrays.asList(
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/category/"
                        + "ProfileCategory.java",
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/category/"
                        + "SettingsCategory.java",
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/category/"
                        + "ModulesCategory.java");
        for (String path : categories) {
            String source = readSource(path);
            check(path + " uses the shared page transition",
                    source.contains("PhiPageTransition<")
                            && !source.contains("drawTransitionPage"));
        }

        String shared = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/util/"
                + "PhiPageTransition.java");
        check("shared transition owns clipping and motion",
                shared.contains("NvgScope.skewTo")
                        && shared.contains("nvg.intersectScissor")
                        && shared.contains("setGlobalAlpha"));

        String settings = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/"
                + "category/SettingsCategory.java");
        int settingsOutgoing = settings.indexOf("this.transitionOutgoing = currentView();");
        int settingsMutation = settings.indexOf("this.currentGroup = nextGroup;");
        check("settings transition snapshots the outgoing page before changing group",
                settingsOutgoing >= 0 && settingsMutation > settingsOutgoing);
        check("settings transition draws distinct outgoing and incoming pages",
                settings.contains("this.transition.draw(nvg, layout, this.transitionOutgoing, "
                        + "this.transitionIncoming,")
                        && !settings.contains("transitionTarget"));

        String modules = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/"
                + "category/ModulesCategory.java");
        check("modules transition keeps browser and settings pages distinct",
                modules.contains("ModulesPage outgoing = this.settingsVisible "
                        + "? ModulesPage.BROWSER : ModulesPage.SETTINGS;")
                        && modules.contains("ModulesPage incoming = this.settingsVisible "
                        + "? ModulesPage.SETTINGS : ModulesPage.BROWSER;")
                        && modules.contains("this.settingsTransition.draw(nvg, layout, "
                        + "outgoing, incoming,"));

        String profile = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/"
                + "category/ProfileCategory.java");
        int profileSnapshot = profile.indexOf("this.outgoingState = this.lastDrawnState;");
        int profileMutation = profile.indexOf("this.page = next;", profileSnapshot);
        check("profile transition snapshots the last drawn page before switching",
                profileSnapshot >= 0
                        && profileMutation > profileSnapshot
                        && profile.contains("this.transition.draw(nvg, layout, "
                        + "this.outgoingState, incoming,"));
        int dialogNotice = profile.indexOf("private void showDialogNotice");
        int dialogCopy = profile.indexOf("copyContentFrom(this.dialogOverlay);", dialogNotice);
        int dialogReset = profile.indexOf("this.dialogVisibility = 0.0F;", dialogCopy);
        check("profile modal replacement preserves the outgoing dialog before resetting",
                dialogNotice >= 0 && dialogCopy > dialogNotice
                        && dialogReset > dialogCopy
                        && profile.contains("PhiOverlayMotion.drawReplacementExit"));
        int exportStart = profile.indexOf("private void export(String profileId)");
        int exportNotice = profile.indexOf(
                "this.showDialogNotice(\"profile.result.exported_title\"", exportStart);
        int openDelete = profile.indexOf("private void openDelete(", exportNotice);
        check("profile export success uses the shared modal notice",
                exportStart >= 0 && exportNotice > exportStart && openDelete > exportNotice
                        && !profile.contains("private void showSuccess("));

        String musicOverlay = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "screen/category/music/MusicOverlayController.java");
        int confirmation = musicOverlay.indexOf("private void beginConfirmation()");
        int outgoingVisible = musicOverlay.indexOf("this.overlayVisibility = 1.0F;",
                confirmation);
        int incomingHidden = musicOverlay.indexOf("this.confirmVisibility = 0.0F;",
                outgoingVisible);
        check("music modal replacement preserves outgoing visibility and hides incoming",
                confirmation >= 0 && outgoingVisible > confirmation
                        && incomingHidden > outgoingVisible
                        && musicOverlay.contains("PhiOverlayMotion.drawReplacementExit")
                        && musicOverlay.contains("PhiOverlayMotion.drawReplacementEntrance"));

        String hub = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/"
                + "GuiPhiHub.java");
        String frame = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/render/"
                + "HubFrameRenderer.java");
        check("hub category transition starts hidden and offset below the content",
                hub.contains("this.categoryTransition.reset();")
                        && hub.contains("this.categoryTransition.getValueFloat()")
                        && frame.contains("nvg.setGlobalAlpha(pageProgress);")
                        && frame.contains("float pageShift = EntranceAnimation.rise(pageProgress)"));

        String moduleBrowser = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "screen/category/modules/ModuleBrowserView.java");
        check("module carousel transition starts from the previous visual position",
                moduleBrowser.contains("this.carouselFrom = this.carouselPosition;")
                        && moduleBrowser.contains("this.carouselTo = selectedIndex;")
                        && moduleBrowser.contains("this.carouselStart = now;")
                        && moduleBrowser.contains("this.carouselPosition = this.carouselFrom"));
    }

    private static void checkFontsAndText() throws Exception {
        check("font registration follows the active NanoVG context", FontContextCheck.run());
        check("text truncation keeps UTF-16 boundaries safe", TextBoundaryCheck.run());
        check("Latin and CJK text wraps without truncation", TextWrapCheck.run());

        String scrollable = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "component/text/PhiScrollableTextPanel.java");
        check("ChangeLog text reuses the shared CJK-aware wrapper",
                scrollable.contains(
                        "PhiTextWrap.wrap(nvg, text, size, Fonts.REGULAR, width)"));

        String shapes = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/nanovg/"
                + "NvgShapeRenderer.java");
        check("external texture wrappers use a bounded typed cache",
                shapes.contains("IMAGE_CACHE_LIMIT")
                        && shapes.contains("glTexture + \"|\" + width + \"|\" + height"));

        String accountScene = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "screen/title/scene/AccountScene.java");
        check("Microsoft authentication errors wrap without truncation",
                accountScene.contains("PhiTextWrap.wrap(nvg, text, AUTH_ERROR_SIZE,"
                        + " Fonts.REGULAR, width)")
                        && !accountScene.contains("FittedText.draw(nvg, this"
                        + ".microsoftErrorText("));
    }

    private static void checkNanoVgPixelDensity() throws Exception {
        check("icon texture density matches physical draw size across GUI scales",
                NvgDensityCheck.iconDensityMatchesPhysicalDraw());
        check("NanoVG keeps high-density glyph scale out of the four-times transform cap",
                NvgDensityCheck.highDensityAvoidsTransformFontCap());
        check("vector check and cross strokes keep physical thickness across GUI scales",
                NvgDensityCheck.vectorStrokeWidthsStayPhysical());
        check("density epoch advances for framebuffer and GUI scale changes",
                NvgDensityCheck.densityEpochAdvances());
        String shapes = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/nanovg/"
                + "NvgShapeRenderer.java");
        check("SVG cache key includes texture edge and density epoch",
                NvgDensityCheck.svgCacheKeysSeparateDensity()
                        && shapes.contains("this.lifecycle.getContentScale()")
                        && shapes.contains("this.lifecycle.getDensityEpoch()")
                        && shapes.contains(
                        "svgCacheKey(resourcePath, textureEdge, densityEpoch, rgb)"));

        String lifecycle = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "nanovg/NvgContextLifecycle.java");
        check("NanoVG frame uses the shared effective content scale",
                lifecycle.contains("public float getContentScale()")
                        && lifecycle.contains("public int getDensityEpoch()")
                        && lifecycle.contains(
                        "GL11.glViewport(0, 0, this.mc.displayWidth, this.mc.displayHeight)")
                        && lifecycle.contains(
                        "NanoVG.nvgBeginFrame(this.context, frameWidth, frameHeight,"
                                + " devicePixelRatio)")
                        && !lifecycle.contains("NanoVG.nvgScale("));

        String icon = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/icon/"
                + "PhiSvgIcon.java");
        String icons = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/icon/"
                + "PhiIcons.java");
        check("SVG icon callers keep logical sizes without fixed oversampling",
                !icon.contains("OVERSAMPLE")
                        && icon.contains("getSvgImage(this.resourcePath, size, color)")
                        && !icons.contains("size * 2.0F")
                        && icons.contains("getSvgImage(GITHUB_MARK, size, color)")
                        && icons.contains("getSvgImage(CLOUD_OFFLINE, size, color)"));

        String text = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/nanovg/"
                + "NvgTextRenderer.java");
        check("NanoVG text caches reset when the density epoch changes",
                occurrences(text, "this.syncDensityEpoch();") >= 3
                        && text.contains("int currentEpoch = this.lifecycle.getDensityEpoch();")
                        && text.contains("this.warmGlyphs.clear();")
                        && text.contains("this.widthCache.clear();")
                        && text.contains("this.limitCache.clear();"));

        String checkIcon = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/icon/"
                + "PhiCheckIcon.java");
        String crossIcon = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/icon/"
                + "PhiCrossIcon.java");
        String playlistRows = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "component/overlay/PlaylistRowRenderer.java");
        check("vector check and cross paths share the physical stroke-width resolver",
                checkIcon.contains("nvg.resolveStrokeWidth(size * 0.11F)")
                        && crossIcon.contains("nvg.resolveStrokeWidth(size * 0.11F)")
                        && playlistRows.contains("nvg.resolveStrokeWidth(size * 0.13F)")
                        && playlistRows.contains("nvg.resolveStrokeWidth(size * 0.10F)")
                        && !checkIcon.contains("Math.max(1.0F")
                        && !crossIcon.contains("Math.max(1.0F"));
    }

    private static void checkIconWorkflow() throws Exception {
        String tool = readSource("tools/NormalizeIconSvgs.java");
        String script = readSource("tools/normalize-icon-svgs.ps1");
        check("icon workflow targets the existing icon stroke weight",
                tool.contains("SOURCE_LINEROUND_STROKE_RATIO = 0.0625D")
                        && tool.contains("TARGET_STROKE_RATIO = 0.0825D")
                        && tool.contains("FILLED_OUTLINE_DELTA_RATIO")
                        && tool.contains("stroke-linecap")
                        && tool.contains("stroke-linejoin"));
        check("icon workflow handles filled outlines and stroke-only SVGs",
                tool.contains("applyFilledOutlineStrokes")
                        && tool.contains("applyStrokeWidths")
                        && tool.contains("containsStrokeOnlyShape")
                        && tool.contains("FILLED_OUTLINE_DELTA_RATIO * canvas"));
        check("icon workflow writes new files and supports recursive batching",
                tool.contains("Output already exists; pass --force")
                        && tool.contains("Files.walk(input)")
                        && tool.contains("Output directory must not be inside the input directory")
                        && script.contains("Test-Java8Home")
                        && script.contains("-Recursive")
                        && script.contains("-Force"));
    }

    private static void checkImeSafety() throws Exception {
        String input = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/util/"
                + "ImeInput.java");
        String bridge = readSource("src/main/java/org/dpdns/syscrashed/phiclient/platform/"
                + "win32/Win32ImeBridge.java");
        check("IME input requires an active game display",
                input.contains("Display.isActive()"));
        int focusGate = input.indexOf("Win32ImeBridge.hasCaret()");
        int poll = input.indexOf("Win32ImeBridge.pollCommittedText()");
        check("IME polling requires a focused text field",
                focusGate >= 0 && poll > focusGate);
        check("IME bridge verifies the foreground process",
                bridge.contains("GetWindowThreadProcessId")
                        && bridge.contains("GetCurrentProcessId")
                        && bridge.contains("FOREGROUND_PROCESS_ID"));
        check("IME result memory is reused",
                bridge.contains("ReusableMemory")
                        && !bridge.contains("new Memory(Math.max"));
        check("IME bridge exposes focused caret state",
                bridge.contains("public static boolean hasCaret()"));
    }

    private static void checkTitleScreenInputLifecycle() throws Exception {
        String title = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/"
                + "GuiPhiTitleScreen.java");
        check("title screen keeps global shortcut dispatch through GuiScreen",
                title.contains("super.handleInput();")
                        && !title.contains("Keyboard.next()")
                        && !title.contains("dispatchKeypresses"));
        check("title screen does not duplicate mouse event iteration",
                title.contains("public void handleMouseInput()")
                        && !title.contains("while (Mouse.next())"));
        int standardInput = title.indexOf("super.handleInput();");
        int imeDispatch = title.indexOf("this.dispatchImeInput();");
        check("title screen polls IME after standard input completes",
                standardInput >= 0 && imeDispatch > standardInput);
        check("title screen skips IME without text focus",
                title.contains("!Win32ImeBridge.hasCaret()"));
        check("title screen skips IME on fullscreen and resize frames",
                title.contains("Display.isFullscreen()")
                        && title.contains("this.imeSkipPending = true")
                        && title.contains("this.resolution = null;"));
        int initStart = title.indexOf("public void initGui()");
        String initBody = initStart >= 0 ? title.substring(initStart) : "";
        int initializedGuard = initBody.indexOf("if (this.initialized)");
        int openedAt = initBody.indexOf("this.openedAt = System.currentTimeMillis();");
        check("title screen initGui keeps fade and scene state on re-entry",
                initializedGuard >= 0 && openedAt > initializedGuard
                        && initBody.indexOf("this.imeSkipPending = true") > initializedGuard);
        check("title screen clears IME caret when closed",
                title.contains("Win32ImeBridge.setCaretGuiPosition(-1, -1)")
                        && title.contains(
                        "Win32ImeBridge.setCaretScreenPosition(Integer.MIN_VALUE, Integer.MIN_VALUE)"));
    }

    private static void checkFileDialogFallback() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-dialog").toFile();
        File relative = PhiFileDialogResult.singleFile(
                new FakeFileDialog(root.getAbsolutePath(), "song.ogg"));
        File absolute = PhiFileDialogResult.singleFile(
                new FakeFileDialog(root.getAbsolutePath(), new File(root, "absolute.ogg")
                        .getAbsolutePath()));
        check("single file dialog joins its directory",
                new File(root, "song.ogg").equals(relative));
        check("single file dialog preserves absolute names",
                new File(root, "absolute.ogg").equals(absolute));
        check("single file dialog treats empty selection as cancel",
                PhiFileDialogResult.singleFile(new FakeFileDialog(root.getAbsolutePath(), ""))
                        == null);

        String importer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/management/"
                + "music/PhiMusicImporter.java");
        String library = readSource("src/main/java/org/dpdns/syscrashed/phiclient/management/"
                + "title/PhiTitleBackgroundLibrary.java");
        check("music and background import use the String fallback",
                importer.contains("PhiFileDialogResult.singleFile")
                        && library.contains("PhiFileDialogResult.singleFile")
                        && !importer.contains("single instanceof File")
                        && !library.contains("single instanceof File"));
    }

    private static void checkRenderStateAndPerformanceConfig() throws Exception {
        check("performance booleans reject malformed text", PerformanceBooleanCheck.run());
        String culling = readSource("src/main/java/org/dpdns/syscrashed/phiclient/management/"
                + "render/PhiEntityCulling.java");
        check("entity culling restores prior GL state",
                culling.contains("GL11.glIsEnabled(GL11.GL_ALPHA_TEST)")
                        && culling.contains("GL11.glIsEnabled(GL11.GL_CULL_FACE)")
                        && culling.contains("GL11.GL_DEPTH_WRITEMASK")
                        && culling.contains("GL11.GL_COLOR_WRITEMASK")
                        && culling.contains("GlStateManager.depthMask(depthMask)")
                        && culling.contains("GlStateManager.colorMask(redMask"));
        checkGlGetBufferCapacity(
                "org.dpdns.syscrashed.phiclient.management.render.PhiEntityCulling",
                "COLOR_MASK_BUFFER");
    }

    private static void checkLifecycleCleanup() throws Exception {
        String client = readSource("src/main/java/org/dpdns/syscrashed/phiclient/PhiClient.java");
        String tweaker = readSource("src/main/java/org/dpdns/syscrashed/phiclient/injection/"
                + "mixin/PhiTweaker.java");
        String logger = readSource("src/main/java/org/dpdns/syscrashed/phiclient/logger/"
                + "PhiLogger.java");
        String accounts = readSource("src/main/java/org/dpdns/syscrashed/phiclient/management/"
                + "account/PhiAccountManager.java");
        check("client lifecycle shuts services down in reverse order",
                client.contains("registered.size() - 1")
                        && client.contains("registered.get(index).shutdown()")
                        && client.contains("services.clear()"));
        check("client startup has no stale TODO", !client.contains("TODO"));
        check("unused offline alias is removed",
                !accounts.contains("isOfflineApplied"));

        String launcher = readSource("launcher/start.bat");
        check("launcher keeps only the validated JVM baseline",
                launcher.contains("-Xmx%MEMORY%G")
                        && launcher.contains("-Djava.library.path=")
                        && !launcher.contains("UseConcMarkSweepGC")
                        && !launcher.contains("UseGCOverheadLimit")
                        && !launcher.contains("ReservedCodeCacheSize")
                        && !launcher.contains("ignoreInvalidMinecraftCertificates"));
        check("launcher bootstrap session remains an explicit placeholder",
                launcher.contains("set ACCESS_TOKEN=0")
                        && launcher.contains("--accessToken %ACCESS_TOKEN%"));
        check("PhiLogger routes in-game output through Minecraft's Log4j logger",
                logger.contains("LogManager.getLogger(\"PhiClient\")")
                        && logger.contains("logger.error(PREFIX + message, throwable)")
                        && logger.contains("System.err.println(PREFIX + \"[ERROR] \" + message)"));
        check("game launch binds PhiLogger before startup logs",
                tweaker.contains("PhiLogger.bindToGameLog()")
                        && client.contains("PhiLogger.bindToGameLog()"));
    }

    private static void checkGlGetBufferCapacity(String className, String fieldName)
            throws Exception {
        Class<?> owner = Class.forName(className);
        Field field = owner.getDeclaredField(fieldName);
        field.setAccessible(true);
        Object value = field.get(null);
        boolean largeEnough = value instanceof Buffer && ((Buffer) value).capacity() >= 16;
        check(owner.getSimpleName() + "." + fieldName + " holds at least 16 elements",
                largeEnough);

        boolean acceptsLwjglCheck = false;
        if (largeEnough) {
            Buffer buffer = (Buffer) value;
            buffer.clear();
            try {
                BufferChecks.checkBuffer(buffer, 16);
                acceptsLwjglCheck = true;
            } catch (RuntimeException ignored) {
                // The assertion below reports the LWJGL 2 buffer contract regression.
            }
        }
        check(owner.getSimpleName() + "." + fieldName + " passes LWJGL 2 glGet checks",
                acceptsLwjglCheck);
    }

    private static boolean close(float left, float right) {
        return Math.abs(left - right) < 0.0001F;
    }

    private static void checkNanoVgClipping() throws Exception {
        List<String> nestedClippers = Arrays.asList(
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/component/PhiSongList.java",
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/component/PhiChangeLogPanel.java",
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/component/PhiMusicTabBar.java",
                "src/main/java/org/dpdns/syscrashed/phiclient/gui/component/PhiPlaylistOverlay.java");
        for (String path : nestedClippers) {
            String source = readSource(path);
            check(path + " intersects the parent scissor",
                    source.contains("nvg.intersectScissor(")
                            && !source.contains("nvg.scissor("));
        }

        String account = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/"
                + "title/scene/AccountScene.java");
        String background = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/screen/"
                + "title/PhiBackgroundPanel.java");
        check("account list restores the previous clip",
                account.contains("nvg.save()")
                        && account.contains("nvg.intersectScissor(")
                        && !account.contains("nvg.resetScissor()"));
        check("background list restores the previous clip",
                background.contains("nvg.save()")
                        && background.contains("nvg.intersectScissor(")
                        && !background.contains("nvg.resetScissor()"));

        String lifecycle = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "nanovg/NvgContextLifecycle.java");
        int finallyIndex = lifecycle.indexOf("} finally {");
        int endFrameIndex = lifecycle.indexOf("NanoVG.nvgEndFrame(this.context)",
                finallyIndex);
        check("NanoVG frame ends on the exception path",
                finallyIndex >= 0 && endFrameIndex > finallyIndex);
    }

    private static void checkRasterImageLimits() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-images").toFile();
        File oversized = new File(root, "oversized.png");
        writePngHeader(oversized, 5000, 4000);
        check("oversized image is rejected before full decode",
                RasterImages.loadPng(oversized, RasterImages.DEFAULT_MAX_EDGE) == null);

        String rasterSource = readSource("src/main/java/org/dpdns/syscrashed/phiclient/utils/"
                + "RasterImages.java");
        check("image readers check source dimensions before decode",
                rasterSource.contains("ImageIO.getImageReaders")
                        && rasterSource.contains("DEFAULT_MAX_SOURCE_PIXELS"));

        String titleBackground = readSource("src/main/java/org/dpdns/syscrashed/phiclient/gui/"
                + "screen/title/PhiTitleBackground.java");
        check("title background reuses uploaded texture dimensions",
                titleBackground.contains("getFileImageSize")
                        && !titleBackground.contains("RasterImages.loadPng(this.activeFile"));
    }

    private static void writePngHeader(File file, int width, int height) throws Exception {
        ByteArrayOutputStream chunks = new ByteArrayOutputStream();
        DataOutputStream output = new DataOutputStream(chunks);
        output.write(new byte[] { (byte) 137, 80, 78, 71, 13, 10, 26, 10 });
        writeChunk(output, "IHDR", new byte[] {
                (byte) (width >>> 24), (byte) (width >>> 16), (byte) (width >>> 8), (byte) width,
                (byte) (height >>> 24), (byte) (height >>> 16), (byte) (height >>> 8), (byte) height,
                8, 2, 0, 0, 0
        });
        writeChunk(output, "IEND", new byte[0]);
        output.flush();
        Files.write(file.toPath(), chunks.toByteArray());
    }

    private static void writeChunk(DataOutputStream output, String type, byte[] data)
            throws Exception {
        output.writeInt(data.length);
        byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
        output.write(typeBytes);
        output.write(data);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        output.writeInt((int) crc.getValue());
    }

    private static void checkBundledResourceIntegrity() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-integrity").toFile();
        File target = new File(root, "native.bin");
        byte[] trusted = "trusted-native".getBytes(StandardCharsets.UTF_8);
        check("verified installer creates cache entry",
                PhiFileIntegrity.installVerified(target, trusted, "[Checks] ")
                        && Arrays.equals(trusted, Files.readAllBytes(target.toPath())));

        byte[] replacement = "forged!-native".getBytes(StandardCharsets.UTF_8);
        Files.write(target.toPath(), replacement);
        check("tampered cache entry is replaced, not trusted",
                PhiFileIntegrity.installVerified(target, trusted, "[Checks] ")
                        && Arrays.equals(trusted, Files.readAllBytes(target.toPath())));

        byte[] larger = new byte[16];
        check("bounded stream reader enforces its limit",
                IoUtils.readAllBytes(new ByteArrayInputStream(larger), 15) == null);

        String optifine = readSource("src/main/java/org/dpdns/syscrashed/phiclient/compat/"
                + "optifine/OptiFineProvisioner.java");
        String lwjgl = readSource("src/main/java/org/dpdns/syscrashed/phiclient/compat/"
                + "lwjgl/Lwjgl3NativeInstaller.java");
        check("bundled native resources use verified installation",
                optifine.contains("PhiFileIntegrity.installVerified")
                        && lwjgl.contains("PhiFileIntegrity.installVerified")
                        && !optifine.contains("new FileOutputStream")
                        && !lwjgl.contains("new FileOutputStream"));
    }

    private static void checkVersion() {
        check("client version is 0.6.0", "0.6.0".equals(PhiClient.VERSION));
        check("Microsoft user agent follows client version",
                org.dpdns.syscrashed.phiclient.management.account.microsoft.PhiMicrosoftAuthConfig.USER_AGENT
                        .startsWith("PhiClient/" + PhiClient.VERSION + " "));
    }

    private static void checkLanguages() throws Exception {
        Path root = projectRoot().resolve("src/main/resources/assets/phiclient/lang");
        Map<String, Set<String>> tables = new LinkedHashMap<String, Set<String>>();
        for (String file : Arrays.asList("en_US.lang", "zh_CN.lang", "ja_JP.lang")) {
            tables.put(file, readLanguageKeys(root.resolve(file)));
        }
        Set<String> baseline = tables.get("en_US.lang");
        check("English language table is non-empty", baseline.size() > 250);
        for (Map.Entry<String, Set<String>> entry : tables.entrySet()) {
            check(entry.getKey() + " key set matches English",
                    baseline.equals(entry.getValue()));
        }
        String languageIcon = readSource(
                "src/main/resources/assets/phiclient/images/icon-language.svg");
        check("settings language group uses the normalized language icon",
                SettingsGroup.LANGUAGE.getIcon() == PhiIcons.LANGUAGE
                        && languageIcon.contains("stroke-width=\"1.98\"")
                        && languageIcon.contains("stroke-linecap=\"round\"")
                        && languageIcon.contains("stroke-linejoin=\"round\""));
    }

    private static Set<String> readLanguageKeys(Path file) {
        Set<String> keys = new LinkedHashSet<String>();
        try {
            for (String raw : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String line = raw.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int separator = line.indexOf('=');
                if (separator <= 0) {
                    fail(file.getFileName() + " has malformed line: " + line);
                    continue;
                }
                String key = line.substring(0, separator).trim();
                if (!keys.add(key)) {
                    fail(file.getFileName() + " has duplicate key: " + key);
                }
            }
        } catch (Exception exception) {
            fail("cannot read " + file + ": " + exception.getMessage());
        }
        return keys;
    }

    private static void checkProfileCodec() throws Exception {
        File temporaryDirectory = Files.createTempDirectory("phiclient-check-profile").toFile();
        PhiModuleManager manager = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(new File(temporaryDirectory, "modules.properties")));
        manager.init();
        manager.updateHudPlacement(ServerIpModule.ID, PhiHudAnchorX.RIGHT,
                PhiHudAnchorY.TOP, 0.96F, 0.16F, 1.2F);

        PhiCosmeticCatalog cosmeticCatalog = PhiCosmeticCatalog.builtIn();
        PhiCosmeticManager cosmetics = new PhiCosmeticManager(cosmeticCatalog,
                new PhiCosmeticConfig(new File(temporaryDirectory, "cosmetics.properties")));
        cosmetics.init();
        check("codec cosmetic fixture selects the headphone",
                cosmetics.select(PhiCosmeticSlot.HEAD, PhiCosmeticCatalog.HEADPHONE_ID)
                        && cosmetics.setHeadphoneColorScheme(PhiCosmeticColorScheme.PINK)
                        && cosmetics.setHeadphoneMicrophone(false)
                        && cosmetics.setSantaHatTilted(false)
                        && cosmetics.setFaceMaskColor(PhiMaskColor.BLACK)
                        && cosmetics.setFaceMaskVerticalOffset(-1.5F)
                        && cosmetics.setSunglassesLensColor(PhiSunglassesLensColor.PINK));

        PhiProfileSchema schema = PhiProfileSchema.capture(manager, cosmeticCatalog);
        PhiProfileSnapshot baseSnapshot = captureSnapshot(manager);
        PhiProfileSnapshot snapshot = new PhiProfileSnapshot(baseSnapshot.getSettings(),
                baseSnapshot.getModules(), cosmetics.getSelection());
        PhiProfileManifest manifest = PhiProfileManifest.create("Check Profile",
                "Dependency-free codec check", PhiClient.VERSION, PhiClient.VERSION);
        PhiProfileDocument document = new PhiProfileDocument(manifest, snapshot);
        PhiProfileCodec codec = new PhiProfileCodec(PhiClient.VERSION);

        String encoded = codec.encode(document);
        check("Profile format marker", encoded.contains("\"formatId\": \"phiclient-profile\""));
        check("Profile checksum present", encoded.contains("\"checksum\": \""));
        check("Profile encoding is deterministic", encoded.equals(codec.encode(document)));
        check("Profile encoding stores HUD anchor gravity",
                encoded.contains("\"horizontalAnchor\": \"right\"")
                        && encoded.contains("\"verticalAnchor\": \"top\""));
        check("Profile encoding stores the complete cosmetics section",
                encoded.contains("\"cosmetics\": {")
                        && encoded.contains("\"slot.head\": \"headphone\"")
                        && encoded.contains("\"headphone.color\": \"pink\"")
                        && encoded.contains("\"headphone.microphone\": false")
                        && encoded.contains("\"santa_hat.tilted\": false")
                        && encoded.contains("\"mask.color\": \"black\"")
                        && encoded.contains("\"mask.offset\": -1.5")
                        && encoded.contains("\"sunglasses.lensColor\": \"pink\"")
                        && encoded.contains(
                        "\"minimumClientVersion\": \"" + PhiClient.VERSION + "\""));

        List<String> notes = new ArrayList<String>();
        PhiProfileDocument decoded = codec.decode(
                encoded.getBytes(StandardCharsets.UTF_8), schema, notes);
        check("Profile manifest round-trips",
                decoded.getManifest().getProfileId().equals(manifest.getProfileId()));
        check("Profile snapshot round-trips", decoded.getSnapshot().equals(snapshot));
        check("Profile round-trips the cosmetic selection and settings",
                decoded.getSnapshot().getCosmetics().equals(cosmetics.getSelection())
                        && PhiCosmeticCatalog.HEADPHONE_ID.equals(
                        decoded.getSnapshot().getCosmetics()
                                .getSelectedId(PhiCosmeticSlot.HEAD))
                        && decoded.getSnapshot().getCosmetics().getHeadphoneSettings()
                        .getColorScheme() == PhiCosmeticColorScheme.PINK
                        && !decoded.getSnapshot().getCosmetics().getHeadphoneSettings()
                        .isMicrophoneEnabled()
                        && !decoded.getSnapshot().getCosmetics().getSantaHatSettings()
                        .isTilted()
                        && decoded.getSnapshot().getCosmetics().getFaceMaskSettings()
                        .getColor() == PhiMaskColor.BLACK
                        && near(decoded.getSnapshot().getCosmetics().getFaceMaskSettings()
                        .getVerticalOffset(), -1.5F)
                        && decoded.getSnapshot().getCosmetics().getSunglassesSettings()
                        .getLensColor() == PhiSunglassesLensColor.PINK);
        PhiProfileSnapshot.ModuleState decodedServerIp =
                decoded.getSnapshot().getModule(ServerIpModule.ID);
        check("Profile preserves HUD anchor gravity",
                decodedServerIp != null && decodedServerIp.getPlacement() != null
                        && decodedServerIp.getPlacement().getAnchorX() == PhiHudAnchorX.RIGHT
                        && decodedServerIp.getPlacement().getAnchorY() == PhiHudAnchorY.TOP
                        && Math.abs(decodedServerIp.getPlacement().getAnchorXPosition()
                        - 0.96F) < 0.0001F
                        && Math.abs(decodedServerIp.getPlacement().getAnchorYPosition()
                        - 0.16F) < 0.0001F);

        boolean newCosmeticProfilesRoundTrip = true;
        for (String id : Arrays.asList(PhiCosmeticCatalog.CHRISTMAS_HAT_ID,
                PhiCosmeticCatalog.MASK_ID, PhiCosmeticCatalog.SUNGLASSES_ID)) {
            PhiProfileSnapshot cosmeticSnapshot = new PhiProfileSnapshot(
                    baseSnapshot.getSettings(), baseSnapshot.getModules(),
                    PhiCosmeticSelection.of(PhiCosmeticSlot.HEAD, id));
            PhiProfileDocument cosmeticDocument =
                    new PhiProfileDocument(manifest, cosmeticSnapshot);
            List<String> newNotes = new ArrayList<String>();
            PhiProfileDocument newDecoded = codec.decode(
                    codec.encode(cosmeticDocument).getBytes(StandardCharsets.UTF_8),
                    schema, newNotes);
            newCosmeticProfilesRoundTrip &= newDecoded != null
                    && id.equals(newDecoded.getSnapshot().getCosmetics()
                    .getSelectedId(PhiCosmeticSlot.HEAD))
                    && newNotes.isEmpty();
        }
        check("Profile round-trips Santa hat, face mask and sunglasses selections",
                newCosmeticProfilesRoundTrip);

        PhiProfileSnapshot noCosmetics = new PhiProfileSnapshot(baseSnapshot.getSettings(),
                baseSnapshot.getModules(), PhiCosmeticSelection.none());
        PhiProfileDiff cosmeticDiff = PhiProfileDiff.between(noCosmetics, snapshot);
        boolean diffHead = false;
        boolean diffColor = false;
        boolean diffMicrophone = false;
        boolean diffSantaTilt = false;
        boolean diffMaskColor = false;
        boolean diffMaskOffset = false;
        boolean diffLensColor = false;
        for (PhiProfileDiff.Entry entry : cosmeticDiff.getEntries()) {
            if ("profile.diff.cosmetic_head".equals(entry.getLabelKey())
                    && entry.getKind() == PhiProfileDiff.ValueKind.COSMETIC
                    && "none".equals(entry.getBefore())
                    && "headphone".equals(entry.getAfter())) {
                diffHead = true;
            } else if ("setting.headphone.color.name".equals(entry.getLabelKey())
                    && "cosmetic.headphone.name".equals(entry.getOwnerKey())
                    && entry.getKind() == PhiProfileDiff.ValueKind.COSMETIC_COLOR
                    && "default".equals(entry.getBefore())
                    && "pink".equals(entry.getAfter())) {
                diffColor = true;
            } else if ("setting.headphone.microphone.name".equals(entry.getLabelKey())
                    && "cosmetic.headphone.name".equals(entry.getOwnerKey())
                    && entry.getKind() == PhiProfileDiff.ValueKind.BOOLEAN
                    && "true".equals(entry.getBefore())
                    && "false".equals(entry.getAfter())) {
                diffMicrophone = true;
            } else if ("setting.santa_hat.tilted.name".equals(entry.getLabelKey())
                    && "cosmetic.christmas_hat.name".equals(entry.getOwnerKey())
                    && entry.getKind() == PhiProfileDiff.ValueKind.BOOLEAN
                    && "true".equals(entry.getBefore())
                    && "false".equals(entry.getAfter())) {
                diffSantaTilt = true;
            } else if ("setting.mask.color.name".equals(entry.getLabelKey())
                    && "cosmetic.mask.name".equals(entry.getOwnerKey())
                    && entry.getKind() == PhiProfileDiff.ValueKind.CHOICE
                    && "setting.mask.color.option.".equals(entry.getOptionKeyPrefix())
                    && "white".equals(entry.getBefore())
                    && "black".equals(entry.getAfter())) {
                diffMaskColor = true;
            } else if ("setting.mask.offset.name".equals(entry.getLabelKey())
                    && "cosmetic.mask.name".equals(entry.getOwnerKey())
                    && entry.getKind() == PhiProfileDiff.ValueKind.TEXT
                    && "0.000".equals(entry.getBefore())
                    && "-1.500".equals(entry.getAfter())) {
                diffMaskOffset = true;
            } else if ("setting.sunglasses.lensColor.name".equals(entry.getLabelKey())
                    && "cosmetic.sunglasses.name".equals(entry.getOwnerKey())
                    && entry.getKind() == PhiProfileDiff.ValueKind.CHOICE
                    && "setting.sunglasses.lensColor.option.".equals(
                    entry.getOptionKeyPrefix())
                    && "blue".equals(entry.getBefore())
                    && "pink".equals(entry.getAfter())) {
                diffLensColor = true;
            }
        }
        check("Profile diff reports cosmetic selection and headphone settings changes",
                diffHead && diffColor && diffMicrophone);
        check("Profile diff reports Santa hat, face mask and sunglasses settings",
                diffSantaTilt && diffMaskColor && diffMaskOffset && diffLensColor);

        Map<String, PhiProfileSnapshot.ModuleState> changedModules =
                new LinkedHashMap<String, PhiProfileSnapshot.ModuleState>(
                        baseSnapshot.getModules());
        PhiProfileSnapshot.ModuleState fpsState =
                baseSnapshot.getModule(FpsModule.ID);
        Map<String, String> changedFpsSettings =
                new LinkedHashMap<String, String>(fpsState.getSettings());
        changedFpsSettings.put(FpsModule.SETTING_SHOW_LABEL, "false");
        changedModules.put(FpsModule.ID, new PhiProfileSnapshot.ModuleState(
                fpsState.isEnabled(), changedFpsSettings, fpsState.getPlacement()));
        PhiProfileSnapshot settingChanged = new PhiProfileSnapshot(
                baseSnapshot.getSettings(), changedModules, PhiCosmeticSelection.none());
        PhiProfileDiff moduleSettingDiff =
                PhiProfileDiff.between(noCosmetics, settingChanged);
        boolean qualifiedModuleSetting = false;
        for (PhiProfileDiff.Entry entry : moduleSettingDiff.getEntries()) {
            if ("setting.fps.showLabel.name".equals(entry.getLabelKey())
                    && "module.fps.name".equals(entry.getOwnerKey())
                    && "true".equals(entry.getBefore())
                    && "false".equals(entry.getAfter())) {
                qualifiedModuleSetting = true;
            }
        }
        check("Profile diff qualifies module settings with their module name",
                qualifiedModuleSetting);

        Map<String, PhiProfileSnapshot.ModuleState> motionModules =
                new LinkedHashMap<String, PhiProfileSnapshot.ModuleState>(
                        baseSnapshot.getModules());
        PhiProfileSnapshot.ModuleState motionState =
                baseSnapshot.getModule(MotionBlurModule.ID);
        Map<String, String> motionSettings =
                new LinkedHashMap<String, String>(motionState.getSettings());
        motionSettings.put(MotionBlurModule.SETTING_TYPE, "accum");
        motionModules.put(MotionBlurModule.ID, new PhiProfileSnapshot.ModuleState(
                motionState.isEnabled(), motionSettings, motionState.getPlacement()));
        PhiProfileSnapshot motionChanged = new PhiProfileSnapshot(
                baseSnapshot.getSettings(), motionModules, PhiCosmeticSelection.none());
        PhiProfileDiff motionDiff =
                PhiProfileDiff.between(noCosmetics, motionChanged, schema);
        boolean choiceEntry = false;
        for (PhiProfileDiff.Entry entry : motionDiff.getEntries()) {
            if ("setting.motion-blur.type.name".equals(entry.getLabelKey())
                    && "module.motion-blur.name".equals(entry.getOwnerKey())
                    && entry.getKind() == PhiProfileDiff.ValueKind.CHOICE
                    && "setting.motion-blur.type.option.".equals(
                    entry.getOptionKeyPrefix())
                    && "shader".equals(entry.getBefore())
                    && "accum".equals(entry.getAfter())) {
                choiceEntry = true;
            }
        }
        check("Profile diff localizes finite-choice setting values", choiceEntry);

        String profileRenderer = readSource("src/main/java/org/dpdns/syscrashed/phiclient/"
                + "gui/screen/category/profile/ProfileRenderer.java");
        check("Profile diff renders qualified labels and localized cosmetic values",
                profileRenderer.contains("profile.diff.qualified_label")
                        && profileRenderer.contains("entry.getOwnerKey()")
                        && profileRenderer.contains("getOptionKeyPrefix()")
                        && profileRenderer.contains("ValueKind.COSMETIC")
                        && profileRenderer.contains("cosmetics.none.name")
                        && profileRenderer.contains("setting.headphone.color.option."));
        String englishDiff = readSource(
                "src/main/resources/assets/phiclient/lang/en_US.lang");
        String chineseDiff = readSource(
                "src/main/resources/assets/phiclient/lang/zh_CN.lang");
        String japaneseDiff = readSource(
                "src/main/resources/assets/phiclient/lang/ja_JP.lang");
        check("Profile diff labels name their owner and HUD context",
                englishDiff.contains("profile.diff.qualified_label=%s (%s)")
                        && englishDiff.contains(
                        "profile.diff.hud_anchor_x=%s HUD horizontal anchor")
                        && chineseDiff.contains("profile.diff.qualified_label=%s（%s）")
                        && chineseDiff.contains(
                        "profile.diff.hud_anchor_x=%s HUD 水平锚点")
                        && japaneseDiff.contains(
                        "profile.diff.qualified_label=%s（%s）")
                        && japaneseDiff.contains(
                        "profile.diff.hud_anchor_x=%s HUD 水平アンカー"));

        expectProfileError("Profile duplicate key is rejected", codec, schema,
                encoded.replaceFirst("\\{", "{\n  \"name\": \"Other\",")
                        .getBytes(StandardCharsets.UTF_8), PhiProfileError.DUPLICATE_KEY);
        expectProfileError("Profile invalid UTF-8 is rejected", codec, schema,
                new byte[] { '{', (byte) 0xC3, (byte) 0x28, '}' },
                PhiProfileError.INVALID_UTF8);
        expectProfileError("Profile size limit is enforced", codec, schema,
                new byte[PhiProfileCodec.MAX_FILE_BYTES + 1],
                PhiProfileError.FILE_TOO_LARGE);
        expectProfileError("Profile checksum is verified", codec, schema,
                corruptChecksum(encoded).getBytes(StandardCharsets.UTF_8),
                PhiProfileError.INVALID_CHECKSUM);
        expectProfileError("Profile checksum covers the cosmetics section", codec, schema,
                encoded.replace("\"headphone.color\": \"pink\"",
                        "\"headphone.color\": \"black\"")
                        .getBytes(StandardCharsets.UTF_8),
                PhiProfileError.INVALID_CHECKSUM);
        expectProfileError("Profile checksum covers the new cosmetic settings", codec, schema,
                encoded.replace("\"mask.offset\": -1.5",
                        "\"mask.offset\": -1.0")
                        .getBytes(StandardCharsets.UTF_8),
                PhiProfileError.INVALID_CHECKSUM);
        expectProfileError("Profile newer client requirement is rejected",
                new PhiProfileCodec("0.3.3"), schema,
                encoded.getBytes(StandardCharsets.UTF_8),
                PhiProfileError.CLIENT_TOO_OLD);
        expectProfileError("Profile with cosmetics is rejected by v0.4.1 clients",
                new PhiProfileCodec("0.4.1"), schema,
                encoded.getBytes(StandardCharsets.UTF_8),
                PhiProfileError.CLIENT_TOO_OLD);
        expectProfileError("Profile cosmetics section requires minimum client 0.5.0",
                codec, schema,
                encoded.replace(
                        "\"minimumClientVersion\": \"" + PhiClient.VERSION + "\"",
                        "\"minimumClientVersion\": \"0.4.0\"")
                        .getBytes(StandardCharsets.UTF_8),
                PhiProfileError.INVALID_VERSION);
        expectProfileError("Profile invalid cosmetic color is rejected", codec, schema,
                encoded.replace("\"headphone.color\": \"pink\"",
                        "\"headphone.color\": \"rainbow\"")
                        .getBytes(StandardCharsets.UTF_8),
                PhiProfileError.INVALID_COSMETICS);
        expectProfileError("Profile invalid microphone value is rejected", codec, schema,
                encoded.replace("\"headphone.microphone\": false",
                        "\"headphone.microphone\": \"no\"")
                        .getBytes(StandardCharsets.UTF_8),
                PhiProfileError.INVALID_COSMETICS);
        expectProfileError("Profile invalid Santa hat tilt value is rejected", codec, schema,
                encoded.replace("\"santa_hat.tilted\": false",
                        "\"santa_hat.tilted\": \"no\"")
                        .getBytes(StandardCharsets.UTF_8),
                PhiProfileError.INVALID_COSMETICS);
        expectProfileError("Profile invalid mask color is rejected", codec, schema,
                encoded.replace("\"mask.color\": \"black\"",
                        "\"mask.color\": \"purple\"")
                        .getBytes(StandardCharsets.UTF_8),
                PhiProfileError.INVALID_COSMETICS);
        expectProfileError("Profile out-of-range mask offset is rejected", codec, schema,
                encoded.replace("\"mask.offset\": -1.5",
                        "\"mask.offset\": 2.5")
                        .getBytes(StandardCharsets.UTF_8),
                PhiProfileError.INVALID_COSMETICS);
        expectProfileError("Profile invalid sunglasses lens color is rejected", codec, schema,
                encoded.replace("\"sunglasses.lensColor\": \"pink\"",
                        "\"sunglasses.lensColor\": \"green\"")
                        .getBytes(StandardCharsets.UTF_8),
                PhiProfileError.INVALID_COSMETICS);
        expectProfileError("Profile cosmetics section requires every field", codec, schema,
                encoded.replace("      \"slot.head\": \"headphone\",\n", "")
                        .getBytes(StandardCharsets.UTF_8),
                PhiProfileError.INVALID_COSMETICS);

        List<String> preSettingsNotes = new ArrayList<String>();
        PhiCosmeticSelection preSettings = decodeCosmeticSectionForCheck(
                "{\"slot.head\":\"mask\",\"headphone.color\":\"pink\","
                        + "\"headphone.microphone\":false}",
                schema, preSettingsNotes);
        check("pre-setting v0.5.0 Profiles default new cosmetic fields",
                preSettings != null
                        && PhiCosmeticCatalog.MASK_ID.equals(
                        preSettings.getSelectedId(PhiCosmeticSlot.HEAD))
                        && preSettings.getHeadphoneSettings().getColorScheme()
                        == PhiCosmeticColorScheme.PINK
                        && !preSettings.getHeadphoneSettings().isMicrophoneEnabled()
                        && preSettings.getSantaHatSettings().isTilted()
                        && preSettings.getFaceMaskSettings().getColor() == PhiMaskColor.WHITE
                        && near(preSettings.getFaceMaskSettings().getVerticalOffset(), 0.0F)
                        && preSettings.getSunglassesSettings().getLensColor()
                        == PhiSunglassesLensColor.BLUE
                        && preSettingsNotes.isEmpty());

        PhiProfileManifest oldMinimum = PhiProfileManifest.create("Invalid Legacy Version",
                "Cosmetics require 0.5.0", "0.4.0", "0.4.0");
        PhiProfileError encodeError = null;
        try {
            codec.encode(new PhiProfileDocument(oldMinimum, snapshot));
        } catch (PhiProfileException exception) {
            encodeError = exception.getError();
        }
        check("Profile encoding requires a client version compatible with cosmetics",
                encodeError == PhiProfileError.INVALID_VERSION);

        PhiCosmeticSelection unknownSelection = PhiCosmeticSelection.of(
                PhiCosmeticSlot.HEAD, "missing_cosmetic");
        PhiProfileSnapshot unknownSnapshot = new PhiProfileSnapshot(
                snapshot.getSettings(), snapshot.getModules(), unknownSelection);
        String unknownEncoded = codec.encode(new PhiProfileDocument(
                PhiProfileManifest.create("Unknown Cosmetic", "",
                        PhiClient.VERSION, PhiClient.VERSION),
                unknownSnapshot));
        List<String> unknownNotes = new ArrayList<String>();
        PhiProfileDocument decodedUnknown = codec.decode(
                unknownEncoded.getBytes(StandardCharsets.UTF_8), schema, unknownNotes);
        check("unknown cosmetic identifiers fall back to none with a warning",
                decodedUnknown.getSnapshot().getCosmetics().isEmpty()
                        && unknownNotes.contains("unknown_cosmetic:missing_cosmetic"));

        cosmetics.shutdown();
        manager.shutdown();
    }

    private static void checkProfileBoundaries() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-profile-plan").toFile();
        PhiModuleManager modules = new PhiModuleManager(new EventManager(),
                new PhiModuleConfig(new File(root, "modules.properties")));
        modules.init();
        PhiUserSettings settings = new PhiUserSettings(modules,
                new PhiThemeConfig(new File(root, "settings.properties")));
        settings.init();
        PhiCosmeticCatalog cosmeticCatalog = PhiCosmeticCatalog.builtIn();
        File cosmeticsFile = new File(root, "cosmetics.properties");
        PhiCosmeticManager cosmetics = new PhiCosmeticManager(cosmeticCatalog,
                new PhiCosmeticConfig(cosmeticsFile));
        cosmetics.init();
        File profilesDir = new File(root, "profiles");
        check("profile fixture directory is created", profilesDir.mkdir());
        File languageFile = new File(root, "language.properties");
        PhiProfileManager manager = new PhiProfileManager(settings, modules, cosmetics,
                profilesDir, new File(root, "profiles.properties"), languageFile,
                new PhiProfileCodec(PhiClient.VERSION));
        manager.init();

        PhiProfileOperationResult created = manager.createProfile("Stale Plan", "");
        check("profile creation succeeds for plan fixture",
                created.isSuccess() && created.getDocument() != null);
        String profileId = created.getDocument().getManifest().getProfileId();
        PhiProfilePlan plan = manager.prepareApply(profileId);
        check("local plan carries its complete base snapshot",
                plan.getBase().getSettings().equals(settings.snapshot())
                        && plan.getBase().getModules().equals(
                        captureSnapshot(modules).getModules()));
        check("profile setting changes",
                modules.setSettingValue("fps", "showLabel", "false"));
        org.dpdns.syscrashed.phiclient.management.profile.PhiProfileApplicationResult stale =
                manager.apply(plan);
        check("stale apply plan is rejected",
                !stale.isSuccess() && stale.getError() == PhiProfileError.INVALID_FORMAT);

        check("profile anchor fixture changes",
                modules.updateHudPlacement(ServerIpModule.ID, PhiHudAnchorX.RIGHT,
                        PhiHudAnchorY.TOP, 0.96F, 0.16F, 1.2F));
        PhiProfileOperationResult anchorCreated =
                manager.createProfile("Anchor Profile", "");
        check("profile anchor creation succeeds",
                anchorCreated.isSuccess() && anchorCreated.getDocument() != null);
        String anchorProfileId = anchorCreated.getDocument().getManifest().getProfileId();
        check("profile anchor state changes locally",
                modules.updateHudPlacement(ServerIpModule.ID, PhiHudAnchorX.LEFT,
                        PhiHudAnchorY.BOTTOM, 0.10F, 0.90F, 1.0F));
        PhiProfilePlan anchorPlan = manager.prepareApply(anchorProfileId);
        org.dpdns.syscrashed.phiclient.management.profile.PhiProfileApplicationResult anchorApplied =
                manager.apply(anchorPlan);
        PhiHudPlacement appliedAnchor = modules.getHudPlacement(ServerIpModule.ID);
        check("profile apply restores HUD anchor gravity",
                anchorApplied.isSuccess() && appliedAnchor != null
                        && appliedAnchor.getAnchorX() == PhiHudAnchorX.RIGHT
                        && appliedAnchor.getAnchorY() == PhiHudAnchorY.TOP
                        && Math.abs(appliedAnchor.getAnchorXPosition() - 0.96F) < 0.0001F
                        && Math.abs(appliedAnchor.getAnchorYPosition() - 0.16F) < 0.0001F);

        String source = readSource("src/main/java/org/dpdns/syscrashed/phiclient/management/"
                + "profile/PhiProfileManager.java");
        check("profile apply compares the full base snapshot",
                source.contains("!base.equals(current)"));
        int createStart = source.indexOf("public PhiProfileOperationResult createProfile");
        int decodeIndex = source.indexOf("decodeStored(target, encoded", createStart);
        int writeIndex = source.indexOf("writeAtomic(target, encoded)", createStart);
        check("profile creation validates bytes before committing the file",
                createStart >= 0 && decodeIndex > createStart
                        && writeIndex > decodeIndex);

        check("legacy profile fixture state is set",
                modules.setSettingValue(ServerIpModule.ID,
                        ServerIpModule.SETTING_SHOW_ICON, "false")
                        && modules.setSettingValue(PingModule.ID,
                        PingModule.SETTING_SHOW_ICON, "false")
                        && modules.setSettingValue(ArmorStatusModule.ID,
                        ArmorStatusModule.SETTING_VERTICAL, "true")
                        && modules.setSettingValue(OldAnimationsModule.ID,
                        OldAnimationsModule.SETTING_ROD, "true")
                        && modules.setEnabled(modules.getModule(OldAnimationsModule.ID), true)
                        && modules.setSettingValue(MotionBlurModule.ID,
                        MotionBlurModule.SETTING_TYPE, "accum")
                        && modules.setSettingValue(MotionBlurModule.ID,
                        MotionBlurModule.SETTING_AMOUNT, "0.65")
                        && modules.setEnabled(modules.getModule(MotionBlurModule.ID), true)
                        && modules.setSettingValue(ZoomModule.ID,
                        ZoomModule.SETTING_SMOOTH_ZOOM, "true")
                        && modules.setSettingValue(ZoomModule.ID,
                        ZoomModule.SETTING_FACTOR, "6")
                        && modules.setSettingValue(ZoomModule.ID,
                        ZoomModule.SETTING_KEYBIND, Integer.toString(Keyboard.KEY_B))
                        && modules.setEnabled(modules.getModule(ZoomModule.ID), true));
        PhiProfileSnapshot current = captureSnapshot(modules);
        Map<String, PhiProfileSnapshot.ModuleState> legacyModules =
                new LinkedHashMap<String, PhiProfileSnapshot.ModuleState>();
        for (String moduleId : Arrays.asList("fps", "cps", "fullbright", "keystroke")) {
            PhiProfileSnapshot.ModuleState state = current.getModule(moduleId);
            if ("fps".equals(moduleId)) {
                Map<String, String> fpsSettings = new LinkedHashMap<String, String>(
                        state.getSettings());
                fpsSettings.put("showLabel", "true");
                state = new PhiProfileSnapshot.ModuleState(state.isEnabled(), fpsSettings,
                        state.getPlacement());
            }
            legacyModules.put(moduleId, state);
        }
        PhiProfileSnapshot legacySnapshot = new PhiProfileSnapshot(current.getSettings(),
                legacyModules);
        PhiProfileCodec codec = new PhiProfileCodec(PhiClient.VERSION);
        PhiProfileManifest legacyManifest = PhiProfileManifest.create("Legacy v0.4.0",
                "Four-module compatibility fixture", "0.4.0", "0.4.0");
        byte[] legacyBytes = ProfileCompatibilityCheckSupport.encodeLegacy(
                new PhiProfileDocument(legacyManifest, legacySnapshot));
        List<String> legacyNotes = new ArrayList<String>();
        PhiProfileDocument decodedLegacy = codec.decode(legacyBytes,
                PhiProfileSchema.capture(modules, cosmeticCatalog), legacyNotes);
        check("v0.4.0 profile decodes under the current module schema",
                decodedLegacy.getSnapshot().getModules().keySet().equals(
                        legacyModules.keySet()));
        check("v0.4.0 profile defaults cosmetics to none with a note",
                decodedLegacy.getSnapshot().getCosmetics().equals(
                        PhiCosmeticSelection.none())
                        && legacyNotes.contains("default_cosmetics"));

        check("profile cosmetic fixture selects the headphone",
                cosmetics.select(PhiCosmeticSlot.HEAD, PhiCosmeticCatalog.HEADPHONE_ID)
                        && cosmetics.setHeadphoneColorScheme(PhiCosmeticColorScheme.PINK)
                        && cosmetics.setHeadphoneMicrophone(false));

        File legacyFile = new File(root, "legacy-v0.4.0.phiprofile");
        Files.write(legacyFile.toPath(), legacyBytes);
        check("legacy profile import validation starts",
                manager.startImport(legacyFile).isSuccess());
        long deadline = System.nanoTime() + 5000000000L;
        while (manager.isBusy() && System.nanoTime() < deadline) {
            manager.pollBackground();
            if (manager.isBusy()) {
                Thread.sleep(10L);
            }
        }
        manager.pollBackground();
        PhiProfilePlan legacyPlan = manager.takeImportPlan();
        PhiProfileError legacyError = manager.takeImportError();
        check("legacy profile produces an import plan",
                legacyError == null && legacyPlan != null);
        if (legacyPlan != null) {
            PhiProfileSnapshot currentNow = captureSnapshot(modules);
            Set<String> expectedPreserved = new LinkedHashSet<String>(
                    currentNow.getModules().keySet());
            expectedPreserved.removeAll(legacyModules.keySet());
            check("legacy profile reports missing modules as preserved",
                    expectedPreserved.equals(
                            new LinkedHashSet<String>(legacyPlan.getPreserved())));

            boolean complete = legacyPlan.getCandidate().getModules().keySet().equals(
                    currentNow.getModules().keySet());
            for (Map.Entry<String, PhiProfileSnapshot.ModuleState> entry
                    : currentNow.getModules().entrySet()) {
                PhiProfileSnapshot.ModuleState expected = legacyModules.containsKey(
                        entry.getKey()) ? legacyModules.get(entry.getKey()) : entry.getValue();
                complete = complete && expected.equals(
                        legacyPlan.getCandidate().getModule(entry.getKey()));
            }
            check("legacy profile candidate preserves current new module state", complete);
            PhiProfileSnapshot.ModuleState serverIpState =
                    legacyPlan.getCandidate().getModule(ServerIpModule.ID);
            check("legacy profile preserves current server ip setting", serverIpState != null
                    && "false".equals(serverIpState.getSettings().get(
                            ServerIpModule.SETTING_SHOW_ICON)));
            PhiProfileSnapshot.ModuleState pingState =
                    legacyPlan.getCandidate().getModule(PingModule.ID);
            check("legacy profile preserves current ping setting", pingState != null
                    && "false".equals(pingState.getSettings().get(
                            PingModule.SETTING_SHOW_ICON)));
            PhiProfileSnapshot.ModuleState oldAnimationsState =
                    legacyPlan.getCandidate().getModule(OldAnimationsModule.ID);
            check("legacy profile preserves current old animations state",
                    oldAnimationsState != null
                            && oldAnimationsState.isEnabled()
                            && "true".equals(oldAnimationsState.getSettings().get(
                            OldAnimationsModule.SETTING_ROD)));
            PhiProfileSnapshot.ModuleState motionBlurState =
                    legacyPlan.getCandidate().getModule(MotionBlurModule.ID);
            check("legacy profile preserves current motion blur state",
                    motionBlurState != null
                            && motionBlurState.isEnabled()
                            && "accum".equals(motionBlurState.getSettings().get(
                            MotionBlurModule.SETTING_TYPE))
                            && "0.65".equals(motionBlurState.getSettings().get(
                            MotionBlurModule.SETTING_AMOUNT)));
            PhiProfileSnapshot.ModuleState zoomState =
                    legacyPlan.getCandidate().getModule(ZoomModule.ID);
            check("legacy profile preserves current zoom state",
                    zoomState != null
                            && zoomState.isEnabled()
                            && "true".equals(zoomState.getSettings().get(
                            ZoomModule.SETTING_SMOOTH_ZOOM))
                            && "6.0".equals(zoomState.getSettings().get(
                            ZoomModule.SETTING_FACTOR))
                            && Integer.toString(Keyboard.KEY_B).equals(
                            zoomState.getSettings().get(ZoomModule.SETTING_KEYBIND)));
            check("legacy profile candidate defaults cosmetics to none",
                    legacyPlan.getCandidate().getCosmetics().equals(
                            PhiCosmeticSelection.none())
                            && legacyPlan.getNotes().contains("default_cosmetics"));
            boolean cosmeticClearVisible = false;
            for (PhiProfileDiff.Entry entry : legacyPlan.getDiff().getEntries()) {
                if ("profile.diff.cosmetic_head".equals(entry.getLabelKey())
                        && entry.getKind() == PhiProfileDiff.ValueKind.COSMETIC
                        && "headphone".equals(entry.getBefore())
                        && "none".equals(entry.getAfter())) {
                    cosmeticClearVisible = true;
                }
            }
            check("legacy profile diff makes the cosmetic clear visible",
                    cosmeticClearVisible);
        }

        PhiProfileSnapshot unknownSnapshot = new PhiProfileSnapshot(
                legacySnapshot.getSettings(), legacySnapshot.getModules(),
                PhiCosmeticSelection.of(PhiCosmeticSlot.HEAD, "missing_cosmetic"));
        File unknownFile = new File(root, "unknown-cosmetic.phiprofile");
        Files.write(unknownFile.toPath(), codec.encodeBytes(new PhiProfileDocument(
                PhiProfileManifest.create("Unknown Cosmetic", "Unknown id fixture",
                        PhiClient.VERSION, PhiClient.VERSION),
                unknownSnapshot)));
        check("unknown cosmetic import validation starts",
                manager.startImport(unknownFile).isSuccess());
        long unknownDeadline = System.nanoTime() + 5000000000L;
        while (manager.isBusy() && System.nanoTime() < unknownDeadline) {
            manager.pollBackground();
            if (manager.isBusy()) {
                Thread.sleep(10L);
            }
        }
        manager.pollBackground();
        PhiProfilePlan unknownPlan = manager.takeImportPlan();
        PhiProfileError unknownError = manager.takeImportError();
        check("unknown cosmetic id is ignored and falls back to none",
                unknownError == null && unknownPlan != null
                        && unknownPlan.getCandidate().getCosmetics().isEmpty()
                        && unknownPlan.getIgnored().contains(
                        "unknown_cosmetic:missing_cosmetic"));

        PhiProfileOperationResult cosmeticCreated =
                manager.createProfile("Cosmetic Profile", "");
        boolean cosmeticProfileRecorded = cosmeticCreated.isSuccess()
                && cosmeticCreated.getDocument() != null
                && cosmeticCreated.getDocument().getSnapshot().getCosmetics()
                .equals(cosmetics.getSelection())
                && PhiCosmeticCatalog.HEADPHONE_ID.equals(
                cosmeticCreated.getDocument().getSnapshot().getCosmetics()
                        .getSelectedId(PhiCosmeticSlot.HEAD));
        check("profile creation captures the cosmetic selection", cosmeticProfileRecorded);
        if (cosmeticProfileRecorded) {
            String cosmeticProfileId =
                    cosmeticCreated.getDocument().getManifest().getProfileId();
            check("profile cosmetic state changes locally",
                    cosmetics.select(PhiCosmeticSlot.HEAD, PhiCosmeticSelection.NONE)
                            && cosmetics.setHeadphoneColorScheme(
                            PhiCosmeticColorScheme.BLACK)
                            && cosmetics.setHeadphoneMicrophone(true)
                            && cosmetics.setSantaHatTilted(true)
                            && cosmetics.setFaceMaskColor(PhiMaskColor.PINK)
                            && cosmetics.setFaceMaskVerticalOffset(1.5F)
                            && cosmetics.setSunglassesLensColor(
                            PhiSunglassesLensColor.BLACK));
            PhiProfilePlan cosmeticPlan = manager.prepareApply(cosmeticProfileId);
            PhiProfileApplicationResult cosmeticApplied = manager.apply(cosmeticPlan);
            check("profile apply restores the cosmetic selection and every setting",
                    cosmeticApplied.isSuccess()
                            && cosmetics.getSelection().equals(
                            cosmeticCreated.getDocument().getSnapshot().getCosmetics()));
            check("profile apply persists cosmetics.properties",
                    new PhiCosmeticConfig(cosmeticsFile).load(
                            cosmeticCatalog.getDefinitions())
                            .equals(cosmetics.getSelection()));

            check("profile cosmetic rollback fixture changes",
                    cosmetics.select(PhiCosmeticSlot.HEAD, PhiCosmeticSelection.NONE)
                            && cosmetics.setHeadphoneColorScheme(
                            PhiCosmeticColorScheme.WHITE)
                            && cosmetics.setHeadphoneMicrophone(true)
                            && cosmetics.setSantaHatTilted(false)
                            && cosmetics.setFaceMaskColor(PhiMaskColor.WHITE)
                            && cosmetics.setFaceMaskVerticalOffset(-2.0F)
                            && cosmetics.setSunglassesLensColor(
                            PhiSunglassesLensColor.WHITE));
            PhiCosmeticSelection rollbackBefore = cosmetics.getSelection();
            PhiProfilePlan rollbackPlan = manager.prepareApply(cosmeticProfileId);
            File metadataFile = new File(root, "profiles.properties");
            Files.delete(metadataFile.toPath());
            check("blocked profile metadata path is created", metadataFile.mkdir());
            PhiProfileApplicationResult rollbackResult = manager.apply(rollbackPlan);
            check("profile apply fails when metadata cannot be written",
                    !rollbackResult.isSuccess()
                            && rollbackResult.getError() == PhiProfileError.WRITE_FAILED);
            check("failed profile apply restores runtime cosmetics",
                    cosmetics.getSelection().equals(rollbackBefore));
            check("failed profile apply restores cosmetics.properties",
                    new PhiCosmeticConfig(cosmeticsFile).load(
                            cosmeticCatalog.getDefinitions()).equals(rollbackBefore));
        }

        cosmetics.shutdown();
        manager.shutdown();
        settings.shutdown();
        modules.shutdown();
    }

    private static PhiProfileSnapshot captureSnapshot(PhiModuleManager manager) {
        PhiModuleManager.BatchState batch = manager.captureBatchState();
        Map<String, PhiProfileSnapshot.ModuleState> modules =
                new LinkedHashMap<String, PhiProfileSnapshot.ModuleState>();
        for (Map.Entry<String, PhiModuleManager.BatchModuleState> entry
                : batch.getModules().entrySet()) {
            String moduleId = entry.getKey();
            PhiHudPlacement placement = batch.getHudPlacements().get(moduleId);
            PhiProfileSnapshot.Placement profilePlacement = placement != null
                    ? new PhiProfileSnapshot.Placement(placement.getAnchorX(),
                    placement.getAnchorY(), placement.getAnchorXPosition(),
                    placement.getAnchorYPosition(), placement.getScale())
                    : null;
            modules.put(moduleId, new PhiProfileSnapshot.ModuleState(
                    entry.getValue().isEnabled(), entry.getValue().getSettings(),
                    profilePlacement));
        }
        return new PhiProfileSnapshot(
                PhiUserSettings.Snapshot.of(org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme.Mode.DARK,
                        org.dpdns.syscrashed.phiclient.i18n.PhiLanguage.ZH_CN, true),
                modules);
    }

    private static String corruptChecksum(String encoded) {
        String marker = "\"checksum\": \"";
        int start = encoded.indexOf(marker) + marker.length();
        char replacement = encoded.charAt(start) == '0' ? '1' : '0';
        return encoded.substring(0, start) + replacement + encoded.substring(start + 1);
    }

    private static void expectProfileError(String name, PhiProfileCodec codec,
                                           PhiProfileSchema schema, byte[] input,
                                           PhiProfileError expected) {
        try {
            codec.decode(input, schema, new ArrayList<String>());
            fail(name);
        } catch (PhiProfileException exception) {
            check(name, exception.getError() == expected);
        }
    }

    private static PhiCosmeticSelection decodeCosmeticSectionForCheck(
            String json, PhiProfileSchema schema, List<String> notes) throws Exception {
        Method parseStrict = PhiProfileCodec.class.getDeclaredMethod(
                "parseStrict", String.class);
        parseStrict.setAccessible(true);
        Object value = parseStrict.invoke(null, json);
        Method decodeCosmetics = PhiProfileCodec.class.getDeclaredMethod(
                "decodeCosmetics", parseStrict.getReturnType(), PhiProfileSchema.class,
                List.class);
        decodeCosmetics.setAccessible(true);
        return (PhiCosmeticSelection) decodeCosmetics.invoke(
                null, value, schema, notes);
    }

    private static void checkAccountSchema() throws Exception {
        File root = Files.createTempDirectory("phiclient-check-account").toFile();
        String steveUuid = PhiAccount.offlineUuid("Steve");
        String alexUuid = PhiAccount.offlineUuid("Alex");
        File config = new File(root, "accounts.properties");
        write(config, "version=1\ncount=2\napplied=true\ncurrent=Steve\n"
                + "name.0=Steve\nuuid.0=" + steveUuid + "\ntype.0=offline\n"
                + "name.1=Alex\nuuid.1=" + alexUuid + "\ntype.1=offline\n");

        PhiAccountManager manager = new PhiAccountManager(config, new PhiMemoryCredentialStore());
        manager.init();
        check("schema-1 account list loads", manager.accounts().size() == 2);
        check("schema-1 selection migrates by name",
                manager.current() != null && "Steve".equals(manager.current().name()));

        Properties migrated = readProperties(config);
        check("account config migrates to schema 2",
                "2".equals(migrated.getProperty("version")));
        check("account config stores stable current id",
                manager.current().accountId().equals(migrated.getProperty("current")));
        check("public account config contains no tokens",
                !migrated.containsKey("refreshToken")
                        && !migrated.containsKey("accessToken"));

        PhiAccount alex = manager.find("Alex");
        manager.select(alex);
        check("account selection persists by id",
                alex.accountId().equals(readProperties(config).getProperty("current")));
        check("same name across account types stays distinct",
                !PhiAccount.offline("Same").equals(
                        PhiAccount.microsoft("Same",
                                "11111111-2222-3333-4444-555555555555")));
    }

    private static void checkHubLayout() {
        check("complete Home geometry regression", HomeLayoutCheck.run());
        checkLayout(1920, 1080, 2);
        checkLayout(1280, 720, 2);
        checkLayout(2560, 1440, 3);
        checkLayout(854, 480, 1);
    }

    private static void checkLayout(int width, int height, int guiScale) {
        String prefix = width + "x" + height + " ";
        PhiHubLayout layout = new PhiHubLayout();
        layout.update(width, height, width / guiScale, height / guiScale, 1000.0F);

        float scale = layout.getUiScale();
        float top = layout.getHubY() + layout.getPadding();
        float bottom = layout.getHubY() + layout.getHubHeight() - layout.getPadding();
        float left = layout.getBandInnerEdgeXAt(bottom) + layout.getPadding();
        float right = layout.getRightEdgeXAt(bottom) - layout.getPadding();
        float contentWidth = right - left;
        float contentHeight = bottom - top;
        float gap = 10.0F * scale;
        float changeLogWidth = Math.max(PhiMetrics.CHANGELOG_MIN_WIDTH * scale,
                contentWidth * 0.32F);
        float changeLogX = right - changeLogWidth;
        float columnRightX = changeLogX - gap;

        check(prefix + "content has positive width", contentWidth > 0.0F);
        check(prefix + "content has positive height", contentHeight > 0.0F);
        check(prefix + "columns keep the configured gap",
                Math.abs((changeLogX - columnRightX) - gap) < 0.05F);
        check(prefix + "change log stays inside content",
                changeLogX >= left - 0.05F
                        && changeLogX + changeLogWidth <= right + 0.05F);
        check(prefix + "sloped content helper is finite",
                Float.isFinite(PhiSkew.contentLeft(left, contentHeight, 12.0F * scale))
                        && Float.isFinite(PhiSkew.contentRight(left, contentWidth, 12.0F * scale)));
    }

    private static Properties readProperties(File file) throws Exception {
        Properties properties = new Properties();
        java.io.Reader reader = Files.newBufferedReader(file.toPath(),
                StandardCharsets.UTF_8);
        try {
            properties.load(reader);
        } finally {
            reader.close();
        }
        return properties;
    }

    private static void write(File file, String text) throws Exception {
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    private static Path projectRoot() {
        String configured = System.getProperty("phiclient.projectDir");
        return configured != null ? Paths.get(configured).toAbsolutePath()
                : Paths.get("").toAbsolutePath();
    }

    private static String readSource(String relativePath) throws Exception {
        return new String(Files.readAllBytes(projectRoot().resolve(relativePath)),
                StandardCharsets.UTF_8);
    }

    private static int occurrences(String source, String needle) {
        if (source == null || needle == null || needle.isEmpty()) {
            return 0;
        }
        int count = 0;
        int index = 0;
        while ((index = source.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }

    private static void section(String name) {
        System.out.println("== " + name + " ==");
    }

    private static void check(String name, boolean passed) {
        checkCount++;
        if (passed) {
            System.out.println("PASS  " + name);
        } else {
            fail(name);
        }
    }

    private static void fail(String name) {
        FAILURES.add(name);
        System.out.println("FAIL  " + name);
    }

    private static final class UUIDHolder {
        private final PhiAccount microsoft = PhiAccount.microsoft("Microsoft",
                "01234567-89ab-cdef-0123-456789abcdef");
    }

    private static final class FixedSessionApplier
            implements PhiAccountManager.SessionApplier {
        private final boolean accepted;

        private FixedSessionApplier(boolean accepted) {
            this.accepted = accepted;
        }

        @Override
        public boolean apply(Session session) {
            return this.accepted;
        }
    }

    private static final class RefusingDeleteCredentialStore implements PhiCredentialStore {
        private final PhiMemoryCredentialStore delegate = new PhiMemoryCredentialStore();

        @Override
        public LoadResult load(String accountId) {
            return this.delegate.load(accountId);
        }

        @Override
        public StoreStatus store(String accountId, String refreshToken) {
            return this.delegate.store(accountId, refreshToken);
        }

        @Override
        public boolean delete(String accountId) {
            return false;
        }

        @Override
        public boolean isPersistent() {
            return this.delegate.isPersistent();
        }
    }

    public static final class FakeFileDialog {
        private final String directory;
        private final String file;

        private FakeFileDialog(String directory, String file) {
            this.directory = directory;
            this.file = file;
        }

        public String getDirectory() {
            return this.directory;
        }

        public String getFile() {
            return this.file;
        }
    }
}
