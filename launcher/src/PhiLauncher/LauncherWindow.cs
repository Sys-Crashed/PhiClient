using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Threading;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Interop;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Shell;
using System.Windows.Threading;
using PhiLauncher.Core;
using Drawing = System.Drawing;
using Forms = System.Windows.Forms;

namespace PhiLauncher
{
    /// <summary>Compact macOS-style Launcher focused on memory, GPU preference, and updates.</summary>
    public sealed class LauncherWindow : Window
    {
        private const int DwmWindowCornerPreference = 33;
        private const int DwmWindowCornerRound = 2;

        [DllImport("kernel32.dll")]
        private static extern bool SetProcessWorkingSetSize(IntPtr process, IntPtr minimumWorkingSetSize,
                IntPtr maximumWorkingSetSize);

        [DllImport("dwmapi.dll")]
        private static extern int DwmSetWindowAttribute(IntPtr window, int attribute, ref int value,
                int valueSize);

        [DllImport("dwmapi.dll")]
        private static extern int DwmExtendFrameIntoClientArea(IntPtr window, ref Margins margins);

        [StructLayout(LayoutKind.Sequential)]
        private struct Margins
        {
            public int Left;
            public int Right;
            public int Top;
            public int Bottom;
        }

        private Viewbox rootViewbox;
        private Canvas designCanvas;
        private Canvas mainPage;
        private Canvas settingsPage;
        private TranslateTransform mainPageTransform;
        private TranslateTransform settingsPageTransform;
        private RoundedPanel rootBackground;
        private RoundedPanel introVeil;
        private Image logoImage;
        private CompactTextBlock titleText;
        private CompactTextBlock brandTitle;
        private CompactTextBlock brandStatus;
        private CompactTextBlock settingsTitle;
        private CompactTextBlock statusText;
        private CompactTextBlock settingsStatusText;
        private CompactTextBlock memoryLabel;
        private CompactTextBlock memoryValue;
        private CompactTextBlock gpuLabel;
        private CompactTextBlock gpuDescription;
        private CompactTextBlock autoUpdateLabel;
        private CompactTextBlock autoUpdateDescription;
        private CompactButton checkButton;
        private CompactButton launchButton;
        private CompactButton settingsButton;
        private CompactButton backButton;
        private CompactButton mirrorButton;
        private PhiNumberSlider memorySlider;
        private PhiToggleSwitch gpuToggle;
        private PhiToggleSwitch autoUpdateToggle;
        private CompactProgressBar progressBar;
        private CompactProgressBar settingsProgressBar;
        private Canvas mirrorMenuOverlay;
        private readonly Dictionary<string, CompactButton> mirrorOptionButtons =
                new Dictionary<string, CompactButton>(StringComparer.Ordinal);
        private MacTrafficLight closeLight;
        private MacTrafficLight minimizeLight;
        private Forms.NotifyIcon trayIcon;
        private Forms.ContextMenuStrip trayMenu;
        private Forms.ToolStripMenuItem trayShowItem;
        private Forms.ToolStripMenuItem trayExitItem;

        private UpdateCheckResult lastCheck;
        private OperationProgress lastProgress = new OperationProgress();
        private CancellationTokenSource activeCancellation;
        private PauseController activePause;
        private bool suppressControlEvents;
        private bool snapshotRendering;
        private bool initialLocalRefreshFinished;
        private bool startupCheckStarted;
        private bool closing;
        private bool returnAfterGameExit;
        private bool settingsOpen;
        private bool mirrorMenuOpen;
        private bool pageTransitioning;
        private bool pageFrameSubscribed;
        private double pagePosition;
        private double pageFrom;
        private double pageTo;
        private long pageTransitionStartTimestamp;
        private EventHandler pageFrameHandler;
        private bool introFrameSubscribed;
        private long introStartTimestamp;
        private EventHandler introFrameHandler;
        private DispatcherTimer readyToastTimer;
        private bool readyToastActive;
        private bool pendingReadyToastAfterIntro;
        private string transientStatus = string.Empty;
        private string transientDetail = string.Empty;
        private bool transientError;
        private bool transientShowOnMain = true;

        private Stopwatch smokeWatch;
        private string smokeMetricsPath = string.Empty;
        private double startupReadyMs;
        private bool fpsProbeEnabled;
        private DispatcherTimer fpsProbeTimer;
        private int fpsProbeFrames;
        private double fpsProbeStartMs;
        private DispatcherTimer idleTrimTimer;

        internal LauncherCoordinator Coordinator { get; private set; }
        internal UpdateStateMachine StateMachine { get; private set; }

        public LauncherWindow(LauncherCoordinator coordinator, LauncherStartupOptions options)
        {
            Coordinator = coordinator;
            StateMachine = new UpdateStateMachine();
            Title = PhiStrings.Get("app.title");
            ConfigureWindowGeometry();
            BuildDesignTree();
            InitializeFastLocalState();

            StateMachine.StateChanged += OnStateChanged;
            Coordinator.ProcessExited += OnProcessExited;
            PhiStrings.LanguageChanged += OnLanguageChanged;
            PhiThemeManager.ThemeChanged += OnThemeChanged;
            Loaded += OnLoaded;
            Closing += OnClosing;
            PreviewKeyDown += OnPreviewKeyDown;
            RefreshView();
        }

        private const double PageTransitionMs = 260.0;
        private const double IntroFadeMs = 260.0;
        private const double ReadyToastHoldMs = 1000.0;

        private void ConfigureWindowGeometry()
        {
            WindowStyle = WindowStyle.None;
            ResizeMode = ResizeMode.NoResize;
            AllowsTransparency = false;
            ShowInTaskbar = true;
            Background = PhiColors.Brush(PhiThemeManager.Current.Level1);
            UseLayoutRounding = true;
            SnapsToDevicePixels = true;
            TextOptions.SetTextFormattingMode(this, TextFormattingMode.Ideal);
            TextOptions.SetTextRenderingMode(this, TextRenderingMode.ClearType);
            WindowChrome chrome = new WindowChrome
            {
                CaptionHeight = CompactLauncherMetrics.TitleBarHeight,
                ResizeBorderThickness = new Thickness(0.0),
                GlassFrameThickness = new Thickness(0.0),
                CornerRadius = new CornerRadius(0.0),
                UseAeroCaptionButtons = false
            };
            WindowChrome.SetWindowChrome(this, chrome);
            WindowStartupLocation = WindowStartupLocation.CenterScreen;
            WindowPlacement placement = CompactLauncherMetrics.ComputeWindow(
                    SystemParameters.WorkArea.Width, SystemParameters.WorkArea.Height, 1.0);
            Width = placement.WidthDips;
            Height = placement.HeightDips;
        }

        protected override void OnSourceInitialized(EventArgs e)
        {
            base.OnSourceInitialized(e);
            try
            {
                IntPtr window = new WindowInteropHelper(this).Handle;
                int nonClientRendering = 2;
                DwmSetWindowAttribute(window, 2, ref nonClientRendering, sizeof(int));
                Margins margins = new Margins();
                DwmExtendFrameIntoClientArea(window, ref margins);
                int cornerPreference = DwmWindowCornerRound;
                DwmSetWindowAttribute(window, DwmWindowCornerPreference, ref cornerPreference, sizeof(int));
            }
            catch (DllNotFoundException) { }
            catch (EntryPointNotFoundException) { }
        }

        private void BuildDesignTree()
        {
            designCanvas = new Canvas
            {
                Width = CompactLauncherMetrics.WindowWidth,
                Height = CompactLauncherMetrics.WindowHeight,
                Background = Brushes.Transparent,
                Clip = new RectangleGeometry(new Rect(0.0, 0.0,
                        CompactLauncherMetrics.WindowWidth, CompactLauncherMetrics.WindowHeight),
                        CompactLauncherMetrics.CornerRadius, CompactLauncherMetrics.CornerRadius)
            };
            rootViewbox = new Viewbox
            {
                Stretch = Stretch.Uniform,
                StretchDirection = StretchDirection.Both,
                Child = designCanvas
            };
            Content = rootViewbox;

            rootBackground = new RoundedPanel
            {
                FillSelector = p => p.Level1,
                CornerRadius = CompactLauncherMetrics.CornerRadius,
                SurfaceOpacity = 1.0
            };
            Ui.Place(designCanvas, rootBackground, 0.0, 0.0,
                    CompactLauncherMetrics.WindowWidth, CompactLauncherMetrics.WindowHeight);
            BuildMainPage();
            BuildSettingsPage();
            BuildTitleBar();
            introVeil = new RoundedPanel
            {
                FillSelector = p => p.Level1,
                CornerRadius = CompactLauncherMetrics.CornerRadius,
                SurfaceOpacity = 1.0,
                Opacity = 1.0,
                IsHitTestVisible = false
            };
            Ui.Place(designCanvas, introVeil, 0.0, 0.0,
                    CompactLauncherMetrics.WindowWidth, CompactLauncherMetrics.WindowHeight);
            settingsOpen = false;
            pagePosition = 0.0;
            SetPageCache(false);
            ApplyPageTransforms();
            ApplySettledPageState();
        }

        private void BuildTitleBar()
        {
            titleText = Ui.TextKey("app.title", 13.0, p => p.TextPrimary);
            titleText.TextAlignment = TextAlignment.Center;
            titleText.IsHitTestVisible = false;
            Ui.Place(designCanvas, titleText, 60.0, 10.0, 204.0, 20.0);

            ThemeDivider titleDivider = new ThemeDivider();
            Ui.Place(designCanvas, titleDivider, 0.0, CompactLauncherMetrics.TitleBarHeight - 1.0,
                    CompactLauncherMetrics.WindowWidth, 1.0);

            closeLight = BuildTrafficLight(TrafficLightKind.Close, 0);
            minimizeLight = BuildTrafficLight(TrafficLightKind.Minimize, 1);
            closeLight.Clicked += delegate { Close(); };
            minimizeLight.Clicked += delegate { WindowState = WindowState.Minimized; };
        }

        private MacTrafficLight BuildTrafficLight(TrafficLightKind kind, int index)
        {
            MacTrafficLight light = new MacTrafficLight { Kind = kind };
            light.ToolTip = kind == TrafficLightKind.Close ? PhiStrings.Get("window.close")
                    : PhiStrings.Get("window.minimize");
            WindowChrome.SetIsHitTestVisibleInChrome(light, true);
            Ui.Place(designCanvas, light, CompactLauncherMetrics.TrafficLightX(index),
                    CompactLauncherMetrics.TrafficLightTop, CompactLauncherMetrics.TrafficLightDiameter,
                    CompactLauncherMetrics.TrafficLightDiameter);
            return light;
        }

        private void BuildMainPage()
        {
            mainPage = new Canvas
            {
                Width = CompactLauncherMetrics.WindowWidth,
                Height = CompactLauncherMetrics.WindowHeight,
                Background = Brushes.Transparent
            };
            mainPageTransform = new TranslateTransform();
            mainPage.RenderTransform = mainPageTransform;
            designCanvas.Children.Add(mainPage);

            logoImage = new Image
            {
                Stretch = Stretch.Uniform,
                IsHitTestVisible = false
            };
            Ui.Place(mainPage, logoImage,
                    (CompactLauncherMetrics.WindowWidth - CompactLauncherMetrics.LogoSize) * 0.5,
                    CompactLauncherMetrics.LogoTop, CompactLauncherMetrics.LogoSize,
                    CompactLauncherMetrics.LogoSize);
            UpdateLogo();

            brandTitle = Ui.Text("PhiClient", 28.0, p => p.TextPrimary);
            brandTitle.TextAlignment = TextAlignment.Center;
            Ui.Place(mainPage, brandTitle, CompactLauncherMetrics.ContentPadding,
                    CompactLauncherMetrics.BrandTitleTop, CompactLauncherMetrics.ContentWidth,
                    CompactLauncherMetrics.BrandTitleHeight);
            brandStatus = Ui.Text("", 12.0, p => p.TextSecondary);
            brandStatus.TextAlignment = TextAlignment.Center;
            brandStatus.TextTrimming = TextTrimming.CharacterEllipsis;
            Ui.Place(mainPage, brandStatus, CompactLauncherMetrics.ContentPadding,
                    CompactLauncherMetrics.BrandStatusTop, CompactLauncherMetrics.ContentWidth,
                    CompactLauncherMetrics.BrandStatusHeight);

            statusText = Ui.Text("", 12.0, p => p.TextSecondary);
            statusText.TextAlignment = TextAlignment.Center;
            statusText.TextTrimming = TextTrimming.CharacterEllipsis;
            Ui.Place(mainPage, statusText, CompactLauncherMetrics.ContentPadding,
                    CompactLauncherMetrics.MainStatusTop, CompactLauncherMetrics.ContentWidth,
                    CompactLauncherMetrics.MainStatusHeight);

            progressBar = new CompactProgressBar();
            Ui.Place(mainPage, progressBar, 52.0, CompactLauncherMetrics.MainProgressTop, 220.0,
                    CompactLauncherMetrics.MainProgressHeight);

            launchButton = new CompactButton
            {
                Text = PhiStrings.Get("home.action.launch"),
                IconName = "play",
                Primary = true,
                FontSize = 14.0,
                IconSize = 16.0,
                CornerRadius = 11.0
            };
            launchButton.Clicked += delegate { OnLaunchClicked(); };
            Ui.Place(mainPage, launchButton, CompactLauncherMetrics.MainButtonX,
                    CompactLauncherMetrics.LaunchButtonTop, CompactLauncherMetrics.MainButtonWidth,
                    CompactLauncherMetrics.LaunchButtonHeight);

            settingsButton = new CompactButton
            {
                Text = PhiStrings.Get("settings.title"),
                IconName = "settings",
                Primary = false,
                FontSize = 13.5,
                IconSize = 15.0,
                CornerRadius = 10.0
            };
            settingsButton.Clicked += delegate { OpenSettings(true, false); };
            Ui.Place(mainPage, settingsButton, CompactLauncherMetrics.MainButtonX,
                    CompactLauncherMetrics.SettingsButtonTop, CompactLauncherMetrics.MainButtonWidth,
                    CompactLauncherMetrics.SettingsButtonHeight);
        }

        private void BuildSettingsPage()
        {
            settingsPage = new Canvas
            {
                Width = CompactLauncherMetrics.WindowWidth,
                Height = CompactLauncherMetrics.WindowHeight,
                Background = Brushes.Transparent
            };
            settingsPageTransform = new TranslateTransform();
            settingsPage.RenderTransform = settingsPageTransform;
            designCanvas.Children.Add(settingsPage);

            backButton = new CompactButton
            {
                Text = PhiStrings.Get("settings.back"),
                IconName = "arrow-right",
                FlipIcon = true,
                Primary = false,
                FontSize = 12.5,
                IconSize = 14.0,
                CornerRadius = 9.0
            };
            backButton.Clicked += delegate { OpenSettings(false, false); };
            Ui.Place(settingsPage, backButton, CompactLauncherMetrics.ContentPadding,
                    CompactLauncherMetrics.SettingsHeaderTop, CompactLauncherMetrics.SettingsBackWidth,
                    CompactLauncherMetrics.SettingsHeaderHeight);

            settingsTitle = Ui.TextKey("settings.title", 18.0, p => p.TextPrimary);
            settingsTitle.TextAlignment = TextAlignment.Center;
            settingsTitle.IsHitTestVisible = false;
            Ui.Place(settingsPage, settingsTitle, 0.0, CompactLauncherMetrics.SettingsHeaderTop,
                    CompactLauncherMetrics.WindowWidth, CompactLauncherMetrics.SettingsHeaderHeight);

            BuildUpdateCard();
            BuildGameCard();

            settingsStatusText = Ui.Text("", 12.0, p => p.TextSecondary);
            settingsStatusText.TextAlignment = TextAlignment.Center;
            settingsStatusText.TextTrimming = TextTrimming.CharacterEllipsis;
            Ui.Place(settingsPage, settingsStatusText, CompactLauncherMetrics.ContentPadding,
                    CompactLauncherMetrics.SettingsStatusTop, CompactLauncherMetrics.CardWidth,
                    CompactLauncherMetrics.SettingsStatusHeight);
            settingsProgressBar = new CompactProgressBar();
            Ui.Place(settingsPage, settingsProgressBar, 32.0,
                    CompactLauncherMetrics.SettingsProgressTop, 260.0,
                    CompactLauncherMetrics.SettingsProgressHeight);
            BuildMirrorSelector();
        }

        private void BuildUpdateCard()
        {
            RoundedPanel card = new RoundedPanel
            {
                FillSelector = p => p.Level2,
                InteractiveHover = true,
                CornerRadius = CompactLauncherMetrics.CardCornerRadius,
                SurfaceOpacity = 1.0
            };
            Canvas content = new Canvas
            {
                Width = CompactLauncherMetrics.CardWidth,
                Height = CompactLauncherMetrics.UpdateCardHeight
            };
            card.Child = content;
            Ui.Place(settingsPage, card, CompactLauncherMetrics.ContentPadding,
                    CompactLauncherMetrics.UpdateCardTop, CompactLauncherMetrics.CardWidth,
                    CompactLauncherMetrics.UpdateCardHeight);

            const double innerPadding = CompactLauncherMetrics.CardInnerPadding;
            double innerWidth = CompactLauncherMetrics.CardWidth - innerPadding * 2.0;
            checkButton = new CompactButton
            {
                Text = PhiStrings.Get("home.action.check"),
                IconName = "refresh",
                Primary = false,
                FontSize = 13.0,
                IconSize = 15.0,
                CornerRadius = 9.0
            };
            checkButton.Clicked += delegate
            {
                if (activeCancellation != null)
                {
                    CancelActiveOperation();
                }
                else
                {
                    RunDetached(delegate { return CheckAndUpdateAsync(true); });
                }
            };
            Ui.Place(content, checkButton, innerPadding, 12.0, innerWidth,
                    CompactLauncherMetrics.CheckButtonHeight);

            ThemeDivider divider = new ThemeDivider();
            Ui.Place(content, divider, innerPadding, 56.0, innerWidth, 1.0);

            autoUpdateLabel = Ui.TextKey("compact.auto_update", 13.0, p => p.TextPrimary);
            Ui.Place(content, autoUpdateLabel, innerPadding, 64.0, 186.0, 20.0);
            autoUpdateDescription = Ui.TextKey("compact.auto_update.desc", 10.5, p => p.TextSecondary);
            Ui.Place(content, autoUpdateDescription, innerPadding, 84.0, 186.0, 16.0);
            autoUpdateToggle = new PhiToggleSwitch();
            autoUpdateToggle.ValueChanged += delegate { OnAutoUpdateToggled(); };
            Ui.Place(content, autoUpdateToggle,
                    CompactLauncherMetrics.CardWidth - innerPadding - 64.0, 66.0, 64.0, 24.0);
        }

        private void BuildGameCard()
        {
            RoundedPanel card = new RoundedPanel
            {
                FillSelector = p => p.Level2,
                InteractiveHover = true,
                CornerRadius = CompactLauncherMetrics.CardCornerRadius,
                SurfaceOpacity = 1.0
            };
            Canvas content = new Canvas
            {
                Width = CompactLauncherMetrics.CardWidth,
                Height = CompactLauncherMetrics.GameCardHeight
            };
            card.Child = content;
            Ui.Place(settingsPage, card, CompactLauncherMetrics.ContentPadding,
                    CompactLauncherMetrics.GameCardTop, CompactLauncherMetrics.CardWidth,
                    CompactLauncherMetrics.GameCardHeight);

            const double innerPadding = CompactLauncherMetrics.CardInnerPadding;
            double innerWidth = CompactLauncherMetrics.CardWidth - innerPadding * 2.0;
            memoryLabel = Ui.TextKey("compact.memory", 13.0, p => p.TextPrimary);
            Ui.Place(content, memoryLabel, innerPadding, 14.0, 150.0, 20.0);
            memoryValue = Ui.Text("2 GB", 13.0, p => p.TextPrimary);
            memoryValue.TextAlignment = TextAlignment.Right;
            Ui.Place(content, memoryValue, CompactLauncherMetrics.CardWidth - innerPadding - 80.0,
                    14.0, 80.0, 20.0);
            memorySlider = new PhiNumberSlider();
            memorySlider.ValueFormatter = delegate(int value) { return value + " GB"; };
            memorySlider.ValueChanged += delegate { OnMemoryChanged(); };
            Ui.Place(content, memorySlider, innerPadding, 38.0, innerWidth, 42.0);

            ThemeDivider divider = new ThemeDivider();
            Ui.Place(content, divider, innerPadding, 86.0, innerWidth, 1.0);

            gpuLabel = Ui.TextKey("settings.gpu.title", 13.0, p => p.TextPrimary);
            Ui.Place(content, gpuLabel, innerPadding, 94.0, 186.0, 20.0);
            gpuDescription = Ui.TextKey("compact.gpu.desc", 10.5, p => p.TextSecondary);
            Ui.Place(content, gpuDescription, innerPadding, 113.0, 186.0, 16.0);
            gpuToggle = new PhiToggleSwitch();
            gpuToggle.ValueChanged += delegate { OnGpuToggled(); };
            Ui.Place(content, gpuToggle, CompactLauncherMetrics.CardWidth - innerPadding - 64.0,
                    96.0, 64.0, 24.0);
        }

        private void BuildMirrorSelector()
        {
            mirrorButton = new CompactButton
            {
                Text = PhiStrings.Get("settings.mirror.current.auto_pending"),
                Primary = false,
                FontSize = 12.0,
                CornerRadius = 9.0
            };
            mirrorButton.Clicked += delegate { ToggleMirrorMenu(); };
            Ui.Place(settingsPage, mirrorButton, CompactLauncherMetrics.ContentPadding,
                    CompactLauncherMetrics.SettingsMirrorTop, CompactLauncherMetrics.CardWidth,
                    CompactLauncherMetrics.SettingsMirrorHeight);

            mirrorMenuOverlay = new Canvas
            {
                Width = CompactLauncherMetrics.WindowWidth,
                Height = CompactLauncherMetrics.WindowHeight,
                Background = Brushes.Transparent,
                Visibility = Visibility.Collapsed
            };
            mirrorMenuOverlay.MouseLeftButtonDown += delegate(object sender, MouseButtonEventArgs e)
            {
                CloseMirrorMenu();
                e.Handled = true;
            };
            settingsPage.Children.Add(mirrorMenuOverlay);

            RoundedPanel menu = new RoundedPanel
            {
                FillSelector = p => p.Level2,
                CornerRadius = CompactLauncherMetrics.CardCornerRadius,
                SurfaceOpacity = 1.0
            };
            Canvas content = new Canvas
            {
                Width = CompactLauncherMetrics.CardWidth,
                Height = CompactLauncherMetrics.MirrorMenuHeight
            };
            menu.Child = content;
            Ui.Place(mirrorMenuOverlay, menu, CompactLauncherMetrics.ContentPadding,
                    CompactLauncherMetrics.MirrorMenuTop, CompactLauncherMetrics.CardWidth,
                    CompactLauncherMetrics.MirrorMenuHeight);

            double innerWidth = CompactLauncherMetrics.CardWidth
                    - CompactLauncherMetrics.MirrorMenuPadding * 2.0;
            int index = 0;
            foreach (string sourceId in MirrorSources.SelectorIds)
            {
                string capturedId = sourceId;
                CompactButton option = new CompactButton
                {
                    Text = MirrorOptionLabel(capturedId),
                    Primary = false,
                    FontSize = 12.0,
                    CornerRadius = 8.0
                };
                option.Clicked += delegate { OnMirrorOptionSelected(capturedId); };
                double top = CompactLauncherMetrics.MirrorMenuPadding
                        + index * (CompactLauncherMetrics.MirrorMenuRowHeight
                                + CompactLauncherMetrics.MirrorMenuRowGap);
                Ui.Place(content, option, CompactLauncherMetrics.MirrorMenuPadding, top,
                        innerWidth, CompactLauncherMetrics.MirrorMenuRowHeight);
                mirrorOptionButtons[capturedId] = option;
                index++;
            }
        }

        private static string MirrorOptionLabel(string sourceId)
        {
            return PhiStrings.Get("settings.mirror.option." + sourceId);
        }

        private void ToggleMirrorMenu()
        {
            if (mirrorMenuOpen)
            {
                CloseMirrorMenu();
            }
            else
            {
                OpenMirrorMenu();
            }
        }

        private void OpenMirrorMenu()
        {
            if (mirrorMenuOpen || mirrorButton == null || !mirrorButton.IsEnabled) return;
            mirrorMenuOpen = true;
            RefreshMirrorMenu();
            mirrorMenuOverlay.Visibility = Visibility.Visible;
        }

        private void CloseMirrorMenu()
        {
            mirrorMenuOpen = false;
            if (mirrorMenuOverlay != null) mirrorMenuOverlay.Visibility = Visibility.Collapsed;
        }

        private void RefreshMirrorMenu()
        {
            string selected = MirrorSources.NormalizeSelection(Coordinator.Settings.MirrorSource);
            foreach (KeyValuePair<string, CompactButton> pair in mirrorOptionButtons)
            {
                pair.Value.Text = MirrorOptionLabel(pair.Key);
                pair.Value.Primary = string.Equals(pair.Key, selected, StringComparison.Ordinal);
            }
        }

        private void RefreshMirrorView()
        {
            if (mirrorButton == null) return;
            string selected = MirrorSources.NormalizeSelection(Coordinator.Settings.MirrorSource);
            string text;
            if (string.Equals(selected, MirrorSources.AutoId, StringComparison.Ordinal))
            {
                string resolved = Coordinator.ResolvedAutomaticMirrorId;
                if (resolved.Length > 0)
                {
                    text = PhiStrings.Format("settings.mirror.current.auto_resolved",
                            MirrorOptionLabel(resolved));
                }
                else if (Coordinator.AutomaticMirrorProbeInProgress)
                {
                    text = PhiStrings.Get("settings.mirror.current.auto_probing");
                }
                else
                {
                    text = PhiStrings.Get("settings.mirror.current.auto_pending");
                }
            }
            else
            {
                text = PhiStrings.Format("settings.mirror.current", MirrorOptionLabel(selected));
            }
            mirrorButton.SetContentAnimated(text, string.Empty);
            mirrorButton.ToolTip = PhiStrings.Get("settings.mirror.desc");
            if (mirrorMenuOpen) RefreshMirrorMenu();
        }

        private void OnMirrorOptionSelected(string sourceId)
        {
            if (suppressControlEvents) return;
            string selected = MirrorSources.NormalizeSelection(sourceId);
            string previous = MirrorSources.NormalizeSelection(Coordinator.Settings.MirrorSource);
            LauncherSettings next = Coordinator.Settings;
            next.MirrorSource = selected;
            string error;
            if (!Coordinator.TrySaveSettings(next, out error))
            {
                CloseMirrorMenu();
                RefreshMirrorView();
                SetSettingsStatus(PhiStrings.Get("toast.settings_failed"), true, error);
                return;
            }
            CloseMirrorMenu();
            if (string.Equals(selected, MirrorSources.AutoId, StringComparison.Ordinal)
                    && string.Equals(previous, MirrorSources.AutoId, StringComparison.Ordinal))
            {
                Coordinator.RefreshAutomaticMirrorSelection();
            }
            RefreshMirrorView();
            if (string.Equals(selected, MirrorSources.AutoId, StringComparison.Ordinal))
                RunDetached(PrepareAutomaticMirrorAsync);
            SetSettingsStatus(string.Empty, false, string.Empty);
        }

        private async Task PrepareAutomaticMirrorAsync()
        {
            Task<string> probe = Coordinator.EnsureMirrorSourceResolvedAsync(CancellationToken.None);
            RefreshMirrorView();
            await probe;
            if (!closing && !Dispatcher.HasShutdownStarted) RefreshMirrorView();
        }

        private void OpenSettings(bool open, bool immediate)
        {
            if (!open) CloseMirrorMenu();
            if (settingsOpen == open && !pageTransitioning
                    && Math.Abs(pagePosition - (open ? 1.0 : 0.0)) < 0.0001)
            {
                return;
            }
            settingsOpen = open;
            pageTo = open ? 1.0 : 0.0;
            if (immediate || snapshotRendering)
            {
                StopPageFrame();
                pageTransitioning = false;
                pagePosition = pageTo;
                SetPageCache(false);
                ApplyPageTransforms();
                ApplySettledPageState();
                return;
            }
            PreparePageTransition();
            pageFrom = pagePosition;
            pageTransitionStartTimestamp = Stopwatch.GetTimestamp();
            pageTransitioning = true;
            EnsurePageFrame();
        }

        private void PreparePageTransition()
        {
            if (mainPage == null || settingsPage == null) return;
            mainPage.Visibility = Visibility.Visible;
            settingsPage.Visibility = Visibility.Visible;
            mainPage.IsHitTestVisible = false;
            settingsPage.IsHitTestVisible = false;
            SetPageCache(true);
        }

        private void SetPageCache(bool enabled)
        {
            if (mainPage == null || settingsPage == null) return;
            mainPage.CacheMode = enabled ? new BitmapCache() : null;
            settingsPage.CacheMode = enabled ? new BitmapCache() : null;
        }

        private void ApplyPageTransforms()
        {
            if (mainPage == null || settingsPage == null) return;
            mainPageTransform.X = -pagePosition * CompactLauncherMetrics.WindowWidth;
            settingsPageTransform.X = (1.0 - pagePosition) * CompactLauncherMetrics.WindowWidth;
        }

        private void ApplySettledPageState()
        {
            if (mainPage == null || settingsPage == null) return;
            mainPage.Visibility = settingsOpen ? Visibility.Collapsed : Visibility.Visible;
            settingsPage.Visibility = settingsOpen ? Visibility.Visible : Visibility.Collapsed;
            mainPage.IsHitTestVisible = !settingsOpen;
            settingsPage.IsHitTestVisible = settingsOpen;
        }

        private void EnsurePageFrame()
        {
            if (pageFrameHandler == null) pageFrameHandler = OnPageFrame;
            if (pageFrameSubscribed) return;
            pageFrameSubscribed = true;
            PhiFrameClock.Subscribe(pageFrameHandler);
        }

        private void StopPageFrame()
        {
            if (!pageFrameSubscribed || pageFrameHandler == null) return;
            pageFrameSubscribed = false;
            PhiFrameClock.Unsubscribe(pageFrameHandler);
        }

        private void OnPageFrame(object sender, EventArgs args)
        {
            double elapsedMs = (Stopwatch.GetTimestamp() - pageTransitionStartTimestamp)
                    * 1000.0 / Stopwatch.Frequency;
            double progress = Math.Max(0.0, Math.Min(1.0, elapsedMs / PageTransitionMs));
            pagePosition = pageFrom + (pageTo - pageFrom) * PhiColors.EaseInOutCubic(progress);
            ApplyPageTransforms();
            if (progress < 1.0) return;
            pagePosition = pageTo;
            pageTransitioning = false;
            StopPageFrame();
            SetPageCache(false);
            ApplySettledPageState();
        }

        private void OnPreviewKeyDown(object sender, KeyEventArgs e)
        {
            if (e.Key == Key.Escape && mirrorMenuOpen)
            {
                CloseMirrorMenu();
                e.Handled = true;
                return;
            }
            if (e.Key == Key.Escape && settingsOpen && !pageTransitioning)
            {
                OpenSettings(false, false);
                e.Handled = true;
            }
        }

        private void InitializeFastLocalState()
        {
            ActiveState state = Coordinator.ActiveStore.Load();
            bool installed = state != null && state.Active != null;
            bool hasPrevious = state != null && state.Previous != null;
            string version = installed ? state.Active.ClientVersion : string.Empty;
            if (!installed && !string.IsNullOrWhiteSpace(Coordinator.LocalReleaseDirectory))
                version = ReleaseLayoutValidator.ReadClientVersion(Coordinator.LocalReleaseDirectory);
            // Treat an existing active installation as launchable until the background verifier
            // reports a real problem; declaring it unverified here would flash the repair warning
            // for the first rendered frames even when every file is intact.
            StateMachine.SetLocalState(installed, version, true, hasPrevious,
                    !string.IsNullOrWhiteSpace(Coordinator.LocalReleaseDirectory));
        }

        private async void OnLoaded(object sender, RoutedEventArgs e)
        {
            startupReadyMs = smokeWatch == null ? 0.0 : smokeWatch.Elapsed.TotalMilliseconds;
            StartIntroAnimation();
            if (fpsProbeEnabled) StartFpsProbe();
            if (!initialLocalRefreshFinished)
            {
                await Task.Run(delegate { Coordinator.RefreshLocalState(StateMachine); });
                initialLocalRefreshFinished = true;
                RefreshView();
            }
            if (string.Equals(MirrorSources.NormalizeSelection(Coordinator.Settings.MirrorSource),
                    MirrorSources.AutoId, StringComparison.Ordinal))
            {
                Task<string> probe = Coordinator.EnsureMirrorSourceResolvedAsync(CancellationToken.None);
                RefreshMirrorView();
                await probe;
                if (closing) return;
                RefreshMirrorView();
            }
            if (!startupCheckStarted && Coordinator.Settings.AutoUpdate)
            {
                startupCheckStarted = true;
                await CheckAndUpdateAsync(false);
            }
            ShowReadyToastIfReady();
            ScheduleIdleTrim();
        }

        private void OnClosing(object sender, CancelEventArgs e)
        {
            closing = true;
            returnAfterGameExit = false;
            CancelReadyToast();
            StopFpsProbe();
            StopPageFrame();
            StopIntroFrame();
            DisposeTrayIcon();
            if (activePause != null) activePause.Resume();
            if (activeCancellation != null)
            {
                try { activeCancellation.Cancel(); } catch (ObjectDisposedException) { }
            }
        }

        private void OnStateChanged(object sender, EventArgs args)
        {
            if (Dispatcher.HasShutdownStarted) return;
            Dispatcher.BeginInvoke(new Action(delegate
            {
                transientStatus = string.Empty;
                transientDetail = string.Empty;
                transientError = false;
                transientShowOnMain = true;
                RefreshView();
            }));
        }

        private void OnProcessExited(object sender, ProcessExitedEventArgs args)
        {
            if (Dispatcher.HasShutdownStarted) return;
            Dispatcher.BeginInvoke(new Action(delegate
            {
                bool restoreAfterExit = returnAfterGameExit && !closing;
                returnAfterGameExit = false;
                StateMachine.ProcessExited(args.ExitCode);
                RefreshView();
                if (restoreAfterExit) RestoreFromTray();
                if (args.ExitCode == 0) ShowReadyToastIfReady();
            }));
        }

        private void OnLanguageChanged(object sender, EventArgs args)
        {
            if (Dispatcher.HasShutdownStarted) return;
            if (snapshotRendering)
            {
                RefreshLocalizedText();
                return;
            }
            Dispatcher.BeginInvoke(new Action(delegate
            {
                RefreshLocalizedText();
                RefreshView();
            }));
        }

        private void RefreshLocalizedText()
        {
            Title = PhiStrings.Get("app.title");
            titleText.LocalizationKey = "app.title";
            titleText.RefreshLanguage();
            settingsTitle.LocalizationKey = "settings.title";
            settingsTitle.RefreshLanguage();
            settingsButton.Text = PhiStrings.Get("settings.title");
            backButton.Text = PhiStrings.Get("settings.back");
            memoryLabel.LocalizationKey = "compact.memory";
            memoryLabel.RefreshLanguage();
            gpuLabel.LocalizationKey = "settings.gpu.title";
            gpuLabel.RefreshLanguage();
            gpuDescription.LocalizationKey = "compact.gpu.desc";
            gpuDescription.RefreshLanguage();
            autoUpdateLabel.LocalizationKey = "compact.auto_update";
            autoUpdateLabel.RefreshLanguage();
            autoUpdateDescription.LocalizationKey = "compact.auto_update.desc";
            autoUpdateDescription.RefreshLanguage();
            closeLight.ToolTip = PhiStrings.Get("window.close");
            minimizeLight.ToolTip = PhiStrings.Get("window.minimize");
            if (trayIcon != null) trayIcon.Text = PhiStrings.Get("app.title");
            if (trayShowItem != null) trayShowItem.Text = PhiStrings.Get("tray.show");
            if (trayExitItem != null) trayExitItem.Text = PhiStrings.Get("tray.exit");
            RefreshView();
        }

        private void OnThemeChanged(object sender, EventArgs args)
        {
            Background = PhiColors.Brush(PhiThemeManager.Current.Level1);
            UpdateLogo();
        }

        private void UpdateLogo()
        {
            if (logoImage == null) return;
            bool dark = string.Equals(PhiThemeManager.Mode, "dark", StringComparison.OrdinalIgnoreCase);
            logoImage.Source = ResourceStore.LoadBitmap(dark ? "Images/phi_logo_dark.png" : "Images/phi_logo.png");
        }

        private void RefreshView()
        {
            if (designCanvas == null) return;
            LauncherSettings settings = Coordinator.Settings;
            StateSnapshot snapshot = StateMachine.Snapshot;
            bool operationActive = activeCancellation != null
                    || snapshot.CanCancel
                    || snapshot.State == UpdateState.Checking
                    || snapshot.State == UpdateState.Preparing
                    || snapshot.State == UpdateState.Downloading
                    || snapshot.State == UpdateState.Verifying
                    || snapshot.State == UpdateState.Extracting
                    || snapshot.State == UpdateState.Activating
                    || snapshot.State == UpdateState.Launching;
            bool running = snapshot.State == UpdateState.Running;

            suppressControlEvents = true;
            int memory = Math.Max(CompactLauncherMetrics.MemoryMinimumGb,
                    Math.Min(CompactLauncherMetrics.MemoryMaximumGb, settings.MemoryGb));
            memorySlider.SetValueSilently(memory);
            memoryValue.Text = memory.ToString() + " GB";
            memoryValue.ColorSelector = p => memory > LauncherConstants.RecommendedMemoryGb
                    ? p.Danger : p.TextPrimary;
            memoryValue.RefreshTheme();
            gpuToggle.SetValueSilently(string.Equals(settings.GpuPreference, "enabled",
                    StringComparison.OrdinalIgnoreCase));
            autoUpdateToggle.SetValueSilently(settings.AutoUpdate);
            suppressControlEvents = false;

            bool settingsEnabled = !operationActive && !running;
            memorySlider.IsEnabled = settingsEnabled;
            memorySlider.Opacity = settingsEnabled ? 1.0 : 0.48;
            gpuToggle.IsEnabled = settingsEnabled;
            gpuToggle.Opacity = settingsEnabled ? 1.0 : 0.48;
            autoUpdateToggle.IsEnabled = settingsEnabled;
            autoUpdateToggle.Opacity = settingsEnabled ? 1.0 : 0.48;
            mirrorButton.IsEnabled = settingsEnabled;
            if (!settingsEnabled) CloseMirrorMenu();
            RefreshMirrorView();

            string statusKey = string.IsNullOrEmpty(snapshot.StatusMessage)
                    ? "status.preparing" : snapshot.StatusMessage;
            string status = string.IsNullOrEmpty(transientStatus)
                    ? PhiStrings.Get(statusKey) : transientStatus;
            if (string.IsNullOrEmpty(transientStatus)
                    && (statusKey == "status.launchable" || statusKey == "status.local_release")
                    && !operationActive)
            {
                status = PhiStrings.Get("compact.ready");
            }
            if (string.IsNullOrEmpty(transientStatus) && !snapshot.IsInstalled
                    && snapshot.HasLocalRelease && statusKey == "status.install_available")
            {
                status = PhiStrings.Get("compact.ready");
            }
            string detail = string.IsNullOrEmpty(transientDetail)
                    ? (snapshot.ErrorDetail ?? string.Empty) : transientDetail;
            if (!string.IsNullOrEmpty(detail) && string.IsNullOrEmpty(transientStatus))
            {
                string mapped = MapDetail(detail);
                status += " · " + mapped;
            }
            bool error = transientError || snapshot.State == UpdateState.Failed
                    || (!string.IsNullOrEmpty(detail) && snapshot.State == UpdateState.Offline);
            if (readyToastActive && (operationActive || running || error
                    || !snapshot.CanLaunch || !transientShowOnMain
                    || !string.IsNullOrEmpty(transientStatus)
                    || !IsReadyToastState(snapshot)))
            {
                CancelReadyToast();
            }
            if (readyToastActive) status = PhiStrings.Get("compact.ready");
            bool completedOperation = snapshot.State == UpdateState.Completed
                    && snapshot.ProgressPercent > 0.0;
            bool showMainStatus = transientShowOnMain && (readyToastActive || operationActive
                    || completedOperation || error
                    || !string.IsNullOrEmpty(transientStatus));
            bool showSettingsStatus = readyToastActive || operationActive
                    || completedOperation || error
                    || !string.IsNullOrEmpty(transientStatus);
            string tooltip = readyToastActive || string.IsNullOrEmpty(detail) ? null : detail;
            statusText.ToolTip = tooltip;
            settingsStatusText.ToolTip = tooltip;
            statusText.SetVisibleAnimated(showMainStatus);
            settingsStatusText.SetVisibleAnimated(showSettingsStatus);
            statusText.SetTextAnimated(status);
            settingsStatusText.SetTextAnimated(status);
            statusText.ColorSelector = p => error ? p.Danger : p.TextSecondary;
            settingsStatusText.ColorSelector = p => error ? p.Danger : p.TextSecondary;
            statusText.RefreshTheme();
            settingsStatusText.RefreshTheme();
            bool progressState = snapshot.State == UpdateState.Downloading
                    || snapshot.State == UpdateState.Verifying
                    || snapshot.State == UpdateState.Extracting
                    || snapshot.State == UpdateState.Activating
                    || snapshot.State == UpdateState.Completed;
            bool hasProgress = !error && progressState && snapshot.ProgressPercent > 0.0;
            bool activeProgress = hasProgress && snapshot.State != UpdateState.Completed;
            double progress = hasProgress ? snapshot.ProgressPercent / 100.0 : 0.0;
            bool showMainProgress = transientShowOnMain && hasProgress;
            bool showSettingsProgress = hasProgress;
            if (showMainProgress)
            {
                progressBar.Active = activeProgress;
                progressBar.Value = progress;
            }
            else
            {
                progressBar.Active = false;
                progressBar.Reset();
            }
            if (showSettingsProgress)
            {
                settingsProgressBar.Active = activeProgress;
                settingsProgressBar.Value = progress;
            }
            else
            {
                settingsProgressBar.Active = false;
                settingsProgressBar.Reset();
            }
            progressBar.Visibility = showMainProgress ? Visibility.Visible : Visibility.Hidden;
            settingsProgressBar.Visibility = showSettingsProgress
                    ? Visibility.Visible : Visibility.Hidden;

            if (running)
            {
                brandStatus.SetTextAnimated(PhiStrings.Get("status.running"));
            }
            else if (snapshot.IsInstalled && !string.IsNullOrEmpty(snapshot.CurrentVersion))
            {
                string prefix = snapshot.State == UpdateState.Failed
                        && snapshot.StatusMessage == "status.repair_required"
                        ? PhiStrings.Get("status.repair_required") : PhiStrings.Get("home.installed");
                brandStatus.SetTextAnimated(prefix + " · v" + snapshot.CurrentVersion);
            }
            else if (snapshot.HasLocalRelease)
            {
                string version = string.IsNullOrEmpty(snapshot.CurrentVersion)
                        ? string.Empty : " · v" + snapshot.CurrentVersion;
                brandStatus.SetTextAnimated(PhiStrings.Get("home.local_release") + version);
            }
            else
            {
                brandStatus.SetTextAnimated(PhiStrings.Get("home.not_installed"));
            }

            if (activeCancellation != null)
            {
                checkButton.SetContentAnimated(PhiStrings.Get("home.action.cancel"), "pause");
                checkButton.ToolTip = null;
                checkButton.Width = CompactLauncherMetrics.CardWidth
                        - CompactLauncherMetrics.CardInnerPadding * 2.0;
                Canvas.SetLeft(checkButton, CompactLauncherMetrics.CardInnerPadding);
            }
            else
            {
                checkButton.SetContentAnimated(PhiStrings.Get("home.action.check"), "refresh");
                checkButton.ToolTip = null;
                checkButton.Width = CompactLauncherMetrics.CardWidth
                        - CompactLauncherMetrics.CardInnerPadding * 2.0;
                Canvas.SetLeft(checkButton, CompactLauncherMetrics.CardInnerPadding);
            }
            checkButton.IsEnabled = !running;
            settingsButton.IsEnabled = true;
            backButton.IsEnabled = true;

            if (running)
            {
                launchButton.SetContentAnimated(PhiStrings.Get("status.running"), "pause");
                launchButton.IsEnabled = false;
            }
            else if (snapshot.State == UpdateState.Launching)
            {
                launchButton.SetContentAnimated(PhiStrings.Get("status.launching"), "play");
                launchButton.IsEnabled = false;
            }
            else
            {
                bool canLaunchDirectly = snapshot.IsInstalled && snapshot.State != UpdateState.Failed
                        || snapshot.HasLocalRelease;
                launchButton.SetContentAnimated(canLaunchDirectly
                        ? PhiStrings.Get("home.action.launch")
                        : PhiStrings.Get("compact.download_launch"), "play");
                launchButton.IsEnabled = !operationActive;
            }
        }

        private string MapDetail(string detail)
        {
            const string exitPrefix = "Client exit code: ";
            if (!string.IsNullOrEmpty(detail) && detail.StartsWith(exitPrefix, StringComparison.Ordinal))
            {
                return PhiStrings.Format("status.exit_code", detail.Substring(exitPrefix.Length));
            }
            return string.IsNullOrEmpty(detail) ? string.Empty : detail;
        }

        private void OnMemoryChanged()
        {
            if (suppressControlEvents) return;
            LauncherSettings next = Coordinator.Settings;
            next.MemoryGb = memorySlider.Value;
            string error;
            if (!Coordinator.TrySaveSettings(next, out error))
            {
                SetSettingsStatus(PhiStrings.Get("toast.settings_failed"), true, error);
                return;
            }
            memoryValue.Text = memorySlider.Value + " GB";
            memoryValue.ColorSelector = p => memorySlider.Value > LauncherConstants.RecommendedMemoryGb
                    ? p.Danger : p.TextPrimary;
            memoryValue.RefreshTheme();
        }

        private void OnGpuToggled()
        {
            if (suppressControlEvents) return;
            bool enable = gpuToggle.Value;
            LauncherSettings current = Coordinator.Settings;
            JavaProbeResult java = ResolveConfiguredJava(current);
            try
            {
                if (java.IsUsable)
                {
                    if (enable) Coordinator.Gpu.EnableHighPerformance(java.ExecutablePath);
                    else Coordinator.Gpu.RestoreWindowsDefault(java.ExecutablePath);
                }
            }
            catch (Exception error)
            {
                gpuToggle.SetValueSilently(!enable);
                SetSettingsStatus(PhiStrings.Get("toast.gpu_failed"), true, error.Message);
                return;
            }
            LauncherSettings next = Coordinator.Settings;
            next.GpuPreference = enable ? "enabled" : "disabled";
            string saveError;
            if (!Coordinator.TrySaveSettings(next, out saveError))
            {
                gpuToggle.SetValueSilently(!enable);
                SetSettingsStatus(PhiStrings.Get("toast.settings_failed"), true, saveError);
                return;
            }
            if (enable)
            {
                SetSettingsStatus(PhiStrings.Get(java.IsUsable
                        ? "toast.gpu_enabled" : "compact.gpu.pending"), false, string.Empty);
            }
            else
            {
                SetSettingsStatus(PhiStrings.Get("settings.gpu.disabled"), false, string.Empty);
            }
        }

        private void OnAutoUpdateToggled()
        {
            if (suppressControlEvents) return;
            bool enabled = autoUpdateToggle.Value;
            LauncherSettings next = Coordinator.Settings;
            next.AutoUpdate = enabled;
            string error;
            if (!Coordinator.TrySaveSettings(next, out error))
            {
                autoUpdateToggle.SetValueSilently(!enabled);
                SetSettingsStatus(PhiStrings.Get("toast.settings_failed"), true, error);
                return;
            }
            SetSettingsStatus(string.Empty, false, string.Empty);
        }

        private JavaProbeResult ResolveConfiguredJava(LauncherSettings settings)
        {
            ActiveState active = Coordinator.ActiveStore.Load();
            if (active != null && active.Active != null)
            {
                PackManifest javaPack = PackLookup.Find(active.Active, "java",
                        LauncherConstants.BundledJavaId);
                if (javaPack != null)
                {
                    JavaProbeResult bundled = Coordinator.Java.ProbeBundled(
                            Coordinator.Paths.PathForPack(javaPack.Id), settings.DebugConsole);
                    if (bundled.IsUsable) return bundled;
                }
            }
            if (!string.IsNullOrWhiteSpace(Coordinator.LocalReleaseDirectory))
            {
                JavaProbeResult local = Coordinator.Java.ProbeBundled(
                        Path.Combine(Coordinator.LocalReleaseDirectory, "java"), settings.DebugConsole);
                if (local.IsUsable) return local;
            }
            return Coordinator.Java.Resolve(settings, settings.DebugConsole, null);
        }

        private void OnLaunchClicked()
        {
            if (activeCancellation != null || StateMachine.Snapshot.State == UpdateState.Running) return;
            RunDetached(LaunchFlowAsync);
        }

        private async Task LaunchFlowAsync()
        {
            ActiveState state = Coordinator.ActiveStore.Load();
            bool activeInstalled = state != null && state.Active != null;
            bool activeValid = activeInstalled && Coordinator.Verifier.Verify(state.Active).IsValid;
            if (activeValid || !string.IsNullOrWhiteSpace(Coordinator.LocalReleaseDirectory))
            {
                LaunchGameNow();
                return;
            }

            CancellationTokenSource cancellation = new CancellationTokenSource();
            activeCancellation = cancellation;
            activePause = new PauseController();
            transientStatus = string.Empty;
            transientDetail = string.Empty;
            transientError = false;
            transientShowOnMain = true;
            lastProgress = new OperationProgress();
            RefreshView();
            try
            {
                ClientFeed feed = await EnsureFeedAsync(cancellation.Token);
                LauncherOperation operation = activeInstalled
                        ? LauncherOperation.Repair : LauncherOperation.Install;
                await ApplyWithActiveAsync(feed, operation, false, true, cancellation.Token);
            }
            catch (OperationCanceledException)
            {
                StateMachine.CancelOperation();
            }
            catch (Exception error)
            {
                if (StateMachine.Snapshot.State != UpdateState.Failed)
                    StateMachine.FailOperation(error.Message);
                SetTransientStatus(PhiStrings.Get("toast.failed"), true, error.Message);
            }
            finally
            {
                activeCancellation = null;
                activePause = null;
                cancellation.Dispose();
                RefreshView();
                ShowReadyToastIfReady();
                ScheduleIdleTrim();
            }
        }

        private async Task CheckAndUpdateAsync(bool manual)
        {
            if (activeCancellation != null) return;
            CancellationTokenSource cancellation = new CancellationTokenSource();
            activeCancellation = cancellation;
            activePause = new PauseController();
            transientStatus = string.Empty;
            transientDetail = string.Empty;
            transientError = false;
            transientShowOnMain = true;
            lastProgress = new OperationProgress();
            RefreshView();
            try
            {
                UpdateCheckResult result = await Coordinator.CheckUpdatesAsync(StateMachine,
                        cancellation.Token);
                lastCheck = result;
                if (result.Offline || result.ClientFeed == null) return;
                StateSnapshot snapshot = StateMachine.Snapshot;
                if (snapshot.IsInstalled && snapshot.IsUpdateAvailable)
                {
                    await ApplyWithActiveAsync(result.ClientFeed, LauncherOperation.Update,
                            false, false, cancellation.Token);
                }
                else if (snapshot.IsInstalled && snapshot.State == UpdateState.Failed
                        && snapshot.StatusMessage == "status.repair_required")
                {
                    await ApplyWithActiveAsync(result.ClientFeed, LauncherOperation.Repair,
                            false, false, cancellation.Token);
                }
            }
            catch (OperationCanceledException)
            {
                StateMachine.CancelOperation();
            }
            catch (Exception error)
            {
                if (StateMachine.Snapshot.State != UpdateState.Failed)
                    StateMachine.FailOperation(error.Message);
                SetTransientStatus(PhiStrings.Get("toast.failed"), true, error.Message);
            }
            finally
            {
                activeCancellation = null;
                activePause = null;
                cancellation.Dispose();
                RefreshView();
                ShowReadyToastIfReady();
                ScheduleIdleTrim();
            }
        }

        private void ScheduleIdleTrim()
        {
            if (snapshotRendering || fpsProbeEnabled) return;
            if (idleTrimTimer != null) idleTrimTimer.Stop();
            idleTrimTimer = new DispatcherTimer();
            idleTrimTimer.Interval = TimeSpan.FromMilliseconds(1800.0);
            idleTrimTimer.Tick += delegate
            {
                idleTrimTimer.Stop();
                if (activeCancellation != null)
                {
                    ScheduleIdleTrim();
                    return;
                }
                GC.Collect();
                GC.WaitForPendingFinalizers();
                GC.Collect();
                try
                {
                    using (Process process = Process.GetCurrentProcess())
                    {
                        SetProcessWorkingSetSize(process.Handle, new IntPtr(-1), new IntPtr(-1));
                    }
                }
                catch (Exception) { }
            };
            idleTrimTimer.Start();
        }

        private async Task ApplyWithActiveAsync(ClientFeed feed, LauncherOperation operation,
                bool forceRedownload, bool launchAfter, CancellationToken cancellationToken)
        {
            IProgress<OperationProgress> progress = new Progress<OperationProgress>(
                    delegate(OperationProgress value)
                    {
                        lastProgress = value;
                        if (!Dispatcher.HasShutdownStarted) RefreshView();
                    });
            await Coordinator.ApplyClientUpdateAsync(StateMachine, feed, operation, forceRedownload,
                    activePause, progress, cancellationToken);
            if (launchAfter && StateMachine.Snapshot.CanLaunch)
            {
                LaunchGameNow();
            }
        }

        private async Task<ClientFeed> EnsureFeedAsync(CancellationToken cancellationToken)
        {
            if (lastCheck != null && lastCheck.ClientFeed != null) return lastCheck.ClientFeed;
            ClientFeed feed = await Coordinator.ClientFeedClient.GetAsync(cancellationToken);
            if (lastCheck == null) lastCheck = new UpdateCheckResult();
            lastCheck.ClientFeed = feed;
            return feed;
        }

        private void LaunchGameNow()
        {
            try
            {
                Coordinator.Launch(StateMachine);
                RefreshView();
                HideToTray();
            }
            catch (Exception error)
            {
                if (StateMachine.Snapshot.State != UpdateState.Failed)
                    StateMachine.LaunchFailed(error.Message);
                SetTransientStatus(PhiStrings.Get("toast.launch_failed"), true, error.Message);
            }
        }

        private void HideToTray()
        {
            if (closing || snapshotRendering) return;
            returnAfterGameExit = true;
            EnsureTrayIcon();
            trayIcon.Visible = true;
            ShowInTaskbar = false;
            Hide();
        }

        private void EnsureTrayIcon()
        {
            if (trayIcon != null) return;
            trayMenu = new Forms.ContextMenuStrip();
            trayShowItem = new Forms.ToolStripMenuItem(PhiStrings.Get("tray.show"));
            trayExitItem = new Forms.ToolStripMenuItem(PhiStrings.Get("tray.exit"));
            trayShowItem.Click += delegate
            {
                Dispatcher.BeginInvoke(new Action(RestoreFromTray));
            };
            trayExitItem.Click += delegate
            {
                Dispatcher.BeginInvoke(new Action(Close));
            };
            trayMenu.Items.Add(trayShowItem);
            trayMenu.Items.Add(trayExitItem);
            trayIcon = new Forms.NotifyIcon
            {
                Icon = Drawing.SystemIcons.Application,
                Text = PhiStrings.Get("app.title"),
                ContextMenuStrip = trayMenu
            };
            trayIcon.DoubleClick += delegate
            {
                Dispatcher.BeginInvoke(new Action(RestoreFromTray));
            };
        }

        private void RestoreFromTray()
        {
            bool wasHidden = !IsVisible;
            if (wasHidden) PrepareIntroAnimation();
            if (trayIcon != null) trayIcon.Visible = false;
            ShowInTaskbar = true;
            if (!IsVisible) Show();
            if (WindowState == WindowState.Minimized) WindowState = WindowState.Normal;
            Activate();
            if (wasHidden) StartIntroAnimation();
        }

        private void DisposeTrayIcon()
        {
            if (trayIcon != null)
            {
                trayIcon.Visible = false;
                trayIcon.Dispose();
                trayIcon = null;
            }
            if (trayMenu != null)
            {
                trayMenu.Dispose();
                trayMenu = null;
            }
            trayShowItem = null;
            trayExitItem = null;
        }

        private void CancelActiveOperation()
        {
            if (activePause != null) activePause.Resume();
            if (activeCancellation != null)
            {
                try { activeCancellation.Cancel(); } catch (ObjectDisposedException) { }
            }
        }

        private void ShowReadyToastIfReady()
        {
            if (closing || snapshotRendering || readyToastActive) return;
            if (introFrameSubscribed)
            {
                pendingReadyToastAfterIntro = true;
                return;
            }
            StateSnapshot snapshot = StateMachine.Snapshot;
            if (!IsReadyToastState(snapshot) || activeCancellation != null
                    || transientError || !string.IsNullOrEmpty(transientStatus))
            {
                return;
            }
            readyToastActive = true;
            if (readyToastTimer == null)
            {
                readyToastTimer = new DispatcherTimer();
                readyToastTimer.Interval = TimeSpan.FromMilliseconds(ReadyToastHoldMs);
                readyToastTimer.Tick += delegate
                {
                    readyToastTimer.Stop();
                    DismissReadyToast();
                };
            }
            readyToastTimer.Stop();
            readyToastTimer.Start();
            RefreshView();
        }

        private void DismissReadyToast()
        {
            if (!readyToastActive) return;
            readyToastActive = false;
            RefreshView();
        }

        private void CancelReadyToast()
        {
            pendingReadyToastAfterIntro = false;
            readyToastActive = false;
            if (readyToastTimer != null) readyToastTimer.Stop();
        }

        private static bool IsReadyToastState(StateSnapshot snapshot)
        {
            if (snapshot == null || !snapshot.CanLaunch) return false;
            return snapshot.State == UpdateState.Launchable
                    || snapshot.State == UpdateState.UpToDate
                    || snapshot.State == UpdateState.NotInstalled
                    || (snapshot.State == UpdateState.Completed
                            && snapshot.ProgressPercent <= 0.0
                            && snapshot.RunningExitCode == 0);
        }

        private void SetTransientStatus(string text, bool error, string detail)
        {
            CancelReadyToast();
            transientStatus = text ?? string.Empty;
            transientError = error;
            transientDetail = detail ?? string.Empty;
            transientShowOnMain = true;
            RefreshView();
        }

        private void SetSettingsStatus(string text, bool error, string detail)
        {
            CancelReadyToast();
            transientStatus = text ?? string.Empty;
            transientError = error;
            transientDetail = detail ?? string.Empty;
            transientShowOnMain = false;
            RefreshView();
        }

        private void RunDetached(Func<Task> action)
        {
            Dispatcher.BeginInvoke(new Action(async delegate
            {
                try { await action(); }
                catch (Exception error)
                {
                    if (!closing)
                    {
                        Coordinator.Logger.Error("Unhandled compact Launcher action error.", error);
                        SetTransientStatus(PhiStrings.Get("toast.failed"), true, error.Message);
                    }
                }
            }));
        }

        internal void CaptureSnapshots(string outputDirectory)
        {
            snapshotRendering = true;
            CompleteIntroAnimation();
            Directory.CreateDirectory(outputDirectory);
            string[] languages = new string[] { "zh_CN", "en_US", "ja_JP" };
            foreach (string language in languages)
            {
                PhiStrings.SetLanguage(language);
                RefreshLocalizedText();
                foreach (string theme in new string[] { "light", "dark" })
                {
                    PhiThemeManager.SetMode(theme, true);
                    UpdateLogo();
                    OpenSettings(false, true);
                    InvalidateVisualTree(designCanvas);
                    RefreshView();
                    RenderSnapshot(Path.Combine(outputDirectory,
                            "launcher-" + language + "-" + theme + "-main.png"));
                    OpenSettings(true, true);
                    InvalidateVisualTree(designCanvas);
                    RefreshView();
                    RenderSnapshot(Path.Combine(outputDirectory,
                            "launcher-" + language + "-" + theme + "-settings.png"));
                    OpenMirrorMenu();
                    InvalidateVisualTree(designCanvas);
                    RenderSnapshot(Path.Combine(outputDirectory,
                            "launcher-" + language + "-" + theme + "-settings-mirror.png"));
                    CloseMirrorMenu();
                }
            }
            OpenSettings(false, true);
            snapshotRendering = false;
        }

        private static void InvalidateVisualTree(Visual visual)
        {
            if (visual == null) return;
            UIElement element = visual as UIElement;
            if (element != null) element.InvalidateVisual();
            CompactTextBlock text = visual as CompactTextBlock;
            if (text != null) text.RefreshTheme();
            int count = VisualTreeHelper.GetChildrenCount(visual);
            for (int i = 0; i < count; i++)
            {
                Visual child = VisualTreeHelper.GetChild(visual, i) as Visual;
                if (child != null) InvalidateVisualTree(child);
            }
        }

        private void RenderSnapshot(string outputPath)
        {
            rootViewbox.Width = CompactLauncherMetrics.WindowWidth;
            rootViewbox.Height = CompactLauncherMetrics.WindowHeight;
            rootViewbox.Measure(new Size(CompactLauncherMetrics.WindowWidth,
                    CompactLauncherMetrics.WindowHeight));
            rootViewbox.Arrange(new Rect(0.0, 0.0, CompactLauncherMetrics.WindowWidth,
                    CompactLauncherMetrics.WindowHeight));
            rootViewbox.UpdateLayout();
            RenderTargetBitmap bitmap = new RenderTargetBitmap(
                    (int)CompactLauncherMetrics.WindowWidth, (int)CompactLauncherMetrics.WindowHeight,
                    96.0, 96.0, PixelFormats.Pbgra32);
            bitmap.Render(rootViewbox);
            PngBitmapEncoder encoder = new PngBitmapEncoder();
            encoder.Frames.Add(BitmapFrame.Create(bitmap));
            using (FileStream stream = new FileStream(outputPath, FileMode.Create, FileAccess.Write))
            {
                encoder.Save(stream);
            }
        }

        private void PrepareIntroAnimation()
        {
            if (introVeil == null) return;
            StopIntroFrame();
            introVeil.Opacity = 1.0;
            introVeil.Visibility = Visibility.Visible;
        }

        private void StartIntroAnimation()
        {
            if (closing || snapshotRendering)
            {
                CompleteIntroAnimation();
                return;
            }
            if (introFrameSubscribed || introVeil == null) return;
            if (introVeil.Visibility != Visibility.Visible) PrepareIntroAnimation();
            if (introFrameHandler == null) introFrameHandler = OnIntroFrame;
            introStartTimestamp = Stopwatch.GetTimestamp();
            introFrameSubscribed = true;
            PhiFrameClock.Subscribe(introFrameHandler);
        }

        private void OnIntroFrame(object sender, EventArgs args)
        {
            if (introVeil == null)
            {
                StopIntroFrame();
                return;
            }
            double elapsedMs = (Stopwatch.GetTimestamp() - introStartTimestamp)
                    * 1000.0 / Stopwatch.Frequency;
            double progress = Math.Max(0.0, Math.Min(1.0, elapsedMs / IntroFadeMs));
            double eased = PhiColors.EaseOutCubic(progress);
            introVeil.Opacity = 1.0 - eased;
            if (progress < 1.0) return;
            CompleteIntroAnimation();
        }

        private void CompleteIntroAnimation()
        {
            bool showReadyToast = pendingReadyToastAfterIntro;
            pendingReadyToastAfterIntro = false;
            StopIntroFrame();
            if (introVeil == null)
            {
                if (showReadyToast) ShowReadyToastIfReady();
                return;
            }
            introVeil.Opacity = 0.0;
            introVeil.Visibility = Visibility.Collapsed;
            if (showReadyToast) ShowReadyToastIfReady();
        }

        private void StopIntroFrame()
        {
            if (!introFrameSubscribed || introFrameHandler == null) return;
            introFrameSubscribed = false;
            PhiFrameClock.Unsubscribe(introFrameHandler);
        }

        internal void ConfigureSmokeExit(int exitAfterMs, string metricsPath, Stopwatch startupWatch,
                bool fpsProbe)
        {
            smokeMetricsPath = metricsPath ?? string.Empty;
            smokeWatch = startupWatch;
            fpsProbeEnabled = fpsProbe;
            ShowInTaskbar = false;
            ShowActivated = false;
            WindowStartupLocation = WindowStartupLocation.Manual;
            Left = -10000.0;
            Top = -10000.0;
            Loaded += delegate
            {
                DispatcherTimer timer = new DispatcherTimer();
                timer.Interval = TimeSpan.FromMilliseconds(Math.Max(500, exitAfterMs));
                timer.Tick += delegate
                {
                    timer.Stop();
                    StopFpsProbe();
                    WriteSmokeMetrics();
                    System.Windows.Application.Current.Shutdown(0);
                };
                timer.Start();
            };
        }

        private void StartFpsProbe()
        {
            OpenSettings(false, true);
            fpsProbeFrames = 0;
            fpsProbeStartMs = smokeWatch == null ? 0.0 : smokeWatch.Elapsed.TotalMilliseconds;
            CompositionTarget.Rendering += OnFpsProbeFrame;
            fpsProbeTimer = new DispatcherTimer();
            fpsProbeTimer.Interval = TimeSpan.FromMilliseconds(350.0);
            fpsProbeTimer.Tick += delegate
            {
                if (suppressControlEvents) return;
                OpenSettings(!settingsOpen, false);
            };
            fpsProbeTimer.Start();
        }

        private void OnFpsProbeFrame(object sender, EventArgs args)
        {
            fpsProbeFrames++;
        }

        private void StopFpsProbe()
        {
            CompositionTarget.Rendering -= OnFpsProbeFrame;
            if (fpsProbeTimer != null)
            {
                fpsProbeTimer.Stop();
                fpsProbeTimer = null;
            }
        }

        private void WriteSmokeMetrics()
        {
            if (string.IsNullOrWhiteSpace(smokeMetricsPath)) return;
            try
            {
                Process current = Process.GetCurrentProcess();
                current.Refresh();
                double fpsElapsed = !fpsProbeEnabled || smokeWatch == null ? 0.0
                        : Math.Max(1.0, smokeWatch.Elapsed.TotalMilliseconds - fpsProbeStartMs);
                string json = JsonWrite.Serialize(new Dictionary<string, object>(StringComparer.Ordinal)
                {
                    { "launcherVersion", LauncherConstants.LauncherVersion },
                    { "startupReadyMs", Math.Round(startupReadyMs, 1) },
                    { "workingSetBytes", current.WorkingSet64 },
                    { "peakWorkingSetBytes", current.PeakWorkingSet64 },
                    { "privateMemoryBytes", current.PrivateMemorySize64 },
                    { "managedHeapBytes", GC.GetTotalMemory(false) },
                    { "processRenderMode", (int)RenderOptions.ProcessRenderMode },
                    { "renderTier", (int)(RenderCapability.Tier >> 16) },
                    { "fpsProbeEnabled", fpsProbeEnabled },
                    { "fpsProbeFrames", fpsProbeFrames },
                    { "fpsProbeElapsedMs", Math.Round(fpsElapsed, 1) },
                    { "fpsProbeFps", !fpsProbeEnabled || fpsProbeFrames <= 0
                            ? 0.0 : Math.Round(fpsProbeFrames * 1000.0 / fpsElapsed, 1) },
                    { "portable", Coordinator.Paths.IsPortable }
                }, true);
                AtomicFile.WriteText(smokeMetricsPath, json);
            }
            catch (Exception error)
            {
                Coordinator.Logger.Warn("Could not write compact launcher metrics: " + error.Message);
            }
        }
    }
}
