using System;
using System.Diagnostics;
using System.IO;
using System.Threading;
using System.Windows;
using System.Windows.Interop;
using System.Windows.Media;
using System.Windows.Threading;
using PhiLauncher.Core;

namespace PhiLauncher
{
    /// <summary>Process entry point for the WPF launcher and its hidden self-update helper mode.</summary>
    public static class Program
    {
        [STAThread]
        public static int Main(string[] args)
        {
            UpdateHelperOptions helperOptions;
            if (UpdateHelperOptions.TryParse(args, out helperOptions))
            {
                return RunUpdateHelper(helperOptions);
            }

            LauncherStartupOptions options = ParseStartupOptions(args);
            string snapshotDirectory = FindArgument(args, "--snapshot-dir");
            string smokeExitText = FindArgument(args, "--smoke-exit");
            string smokeMetricsFile = FindArgument(args, "--smoke-metrics");
            bool fpsProbe = Array.IndexOf(args, "--fps-probe") >= 0;
            int smokeExitMs;
            if (!int.TryParse(smokeExitText, out smokeExitMs)) smokeExitMs = 0;
            Stopwatch startupWatch = Stopwatch.StartNew();
            RenderOptions.ProcessRenderMode = RenderMode.Default;
            System.Windows.Application application = new System.Windows.Application();
            application.ShutdownMode = ShutdownMode.OnMainWindowClose;
            application.DispatcherUnhandledException += OnDispatcherUnhandledException;
            try
            {
                LauncherCoordinator coordinator = new LauncherCoordinator(options);
                ResourceStore.Configure(coordinator.Paths);
                LauncherSettings settings = coordinator.Settings;
                PhiStrings.SetLanguage(settings.Language);
                PhiThemeManager.SetMode(settings.Theme, true);
                LauncherWindow window = new LauncherWindow(coordinator, options);
                if (!string.IsNullOrWhiteSpace(snapshotDirectory))
                {
                    window.CaptureSnapshots(snapshotDirectory);
                    return 0;
                }
                if (smokeExitMs > 0)
                {
                    window.ConfigureSmokeExit(smokeExitMs, smokeMetricsFile, startupWatch, fpsProbe);
                }
                application.MainWindow = window;
                application.Run(window);
                return 0;
            }
            catch (Exception error)
            {
                if (!string.IsNullOrWhiteSpace(snapshotDirectory))
                {
                    try
                    {
                        Directory.CreateDirectory(snapshotDirectory);
                        File.WriteAllText(Path.Combine(snapshotDirectory, "snapshot-error.log"),
                                error.ToString());
                    }
                    catch (Exception) { }
                    return 1;
                }
                try
                {
                    string fallbackLog = Path.Combine(
                            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                            "PhiClient", "logs", "launcher-startup-error.log");
                    Directory.CreateDirectory(Path.GetDirectoryName(fallbackLog));
                    File.AppendAllText(fallbackLog, error.ToString() + Environment.NewLine);
                }
                catch (Exception) { }
                MessageBox.Show("PhiClient Launcher could not start.\n\n" + error.Message,
                        "PhiClient Launcher", MessageBoxButton.OK, MessageBoxImage.Error);
                return 1;
            }
        }

        private static int RunUpdateHelper(UpdateHelperOptions options)
        {
            FileLogger logger = null;
            try
            {
                string targetDirectory = Path.GetDirectoryName(Path.GetFullPath(options.TargetPath));
                logger = new FileLogger(Path.Combine(targetDirectory, "logs", "update-helper.log"));
                logger.Info("Update helper started: " + options.SourcePath + " -> " + options.TargetPath);
                SelfUpdateService.RunHelper(options, logger);
                return 0;
            }
            catch (Exception error)
            {
                if (logger != null) logger.Error("Update helper failed.", error);
                return 1;
            }
        }

        private static LauncherStartupOptions ParseStartupOptions(string[] args)
        {
            LauncherStartupOptions options = new LauncherStartupOptions();
            options.ExecutablePath = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "PhiLauncher.exe");
            for (int i = 0; i < args.Length; i++)
            {
                string argument = args[i];
                if (argument == "--release-dir" && i + 1 < args.Length)
                    options.ExplicitReleaseDirectory = args[++i];
                else if (argument == "--client-feed" && i + 1 < args.Length)
                    options.ClientFeedUrl = args[++i];
                else if (argument == "--launcher-feed" && i + 1 < args.Length)
                    options.LauncherFeedUrl = args[++i];
                else if (argument == "--public-key" && i + 1 < args.Length)
                {
                    string keyPath = args[++i];
                    if (File.Exists(keyPath)) options.PublicKeyXml = File.ReadAllText(keyPath);
                }
                else if (argument == "--portable")
                    options.ForcePortable = true;
                else if (argument == "--mock-state")
                    options.UseMockState = true;
            }
            return options;
        }

        private static string FindArgument(string[] args, string name)
        {
            if (args == null) return string.Empty;
            for (int i = 0; i + 1 < args.Length; i++)
            {
                if (args[i] == name) return args[i + 1];
            }
            return string.Empty;
        }

        private static void OnDispatcherUnhandledException(object sender,
                DispatcherUnhandledExceptionEventArgs args)
        {
            try
            {
                LauncherWindow window = System.Windows.Application.Current.MainWindow as LauncherWindow;
                if (window != null) window.Coordinator.Logger.Error("Unhandled UI exception.", args.Exception);
            }
            catch (Exception) { }
            MessageBox.Show("An unexpected Launcher error occurred.\n\n" + args.Exception.Message,
                    "PhiClient Launcher", MessageBoxButton.OK, MessageBoxImage.Error);
            args.Handled = true;
        }
    }
}
