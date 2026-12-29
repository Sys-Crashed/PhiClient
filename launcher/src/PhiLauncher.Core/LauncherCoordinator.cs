using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Text;
using System.Threading;
using System.Threading.Tasks;

namespace PhiLauncher.Core
{
    public static class FeedEndpoints
    {
        public const string OfficialClientFeed =
            "https://raw.githubusercontent.com/Sys-Crashed/PhiClient/launcher-feed/client/stable.json";
        public const string OfficialLauncherFeed =
            "https://raw.githubusercontent.com/Sys-Crashed/PhiClient/launcher-feed/launcher/stable.json";
        public const string ProjectHome = "https://github.com/Sys-Crashed/PhiClient";
        public const string LicenseUrl = "https://github.com/Sys-Crashed/PhiClient/blob/main/LICENSE";
    }

    public sealed class LauncherStartupOptions
    {
        public string ExecutablePath { get; set; }
        public string ExplicitReleaseDirectory { get; set; }
        public string ClientFeedUrl { get; set; }
        public string LauncherFeedUrl { get; set; }
        public string PublicKeyXml { get; set; }
        public bool ForcePortable { get; set; }
        public bool UseMockState { get; set; }

        public LauncherStartupOptions()
        {
            ExecutablePath = string.Empty;
            ExplicitReleaseDirectory = string.Empty;
            ClientFeedUrl = string.Empty;
            LauncherFeedUrl = string.Empty;
            PublicKeyXml = FeedPublicKey.ProductionXml;
        }
    }

    public sealed class UpdateCheckResult
    {
        public ClientFeed ClientFeed { get; set; }
        public LauncherFeed LauncherFeed { get; set; }
        public SelfUpdatePlan LauncherUpdate { get; set; }
        public bool UsedOfflineCache { get; set; }
        public bool Offline { get; set; }
        public string LauncherFeedError { get; set; }
    }

    /// <summary>Wires pure Core services together for the WPF view model and tests.</summary>
    public sealed class LauncherCoordinator
    {
        private readonly LauncherStartupOptions options;
        private readonly IClock clock;
        private readonly MirrorLatencyProbe mirrorProbe;
        private readonly object mirrorGate = new object();
        private readonly SemaphoreSlim mirrorProbeGate = new SemaphoreSlim(1, 1);
        private string resolvedAutomaticMirror = MirrorSources.GitHubId;
        private bool automaticMirrorResolved;
        private bool automaticMirrorProbing;
        private LauncherSettings settings;

        public LauncherPaths Paths { get; private set; }
        public FileLogger Logger { get; private set; }
        public SettingsStore SettingsStore { get; private set; }
        public ActiveStateStore ActiveStore { get; private set; }
        public InstallationVerifier Verifier { get; private set; }
        public DownloadManager Downloads { get; private set; }
        public InstallTransactionEngine Transactions { get; private set; }
        public JavaLocator Java { get; private set; }
        public GpuPreferenceService Gpu { get; private set; }
        public ProcessSupervisor Processes { get; private set; }
        public SelfUpdateService SelfUpdate { get; private set; }
        public ClientFeedClient ClientFeedClient { get; private set; }
        public LauncherFeedClient LauncherFeedClient { get; private set; }
        public string LocalReleaseDirectory { get; private set; }
        public LauncherSettings Settings { get { return settings.Clone(); } }
        public string ResolvedAutomaticMirrorId
        {
            get
            {
                lock (mirrorGate)
                {
                    return automaticMirrorResolved ? resolvedAutomaticMirror : string.Empty;
                }
            }
        }

        public bool AutomaticMirrorProbeInProgress
        {
            get
            {
                lock (mirrorGate) { return automaticMirrorProbing; }
            }
        }

        public string EffectiveMirrorSourceId
        {
            get
            {
                lock (mirrorGate)
                {
                    return automaticMirrorResolved ? resolvedAutomaticMirror : MirrorSources.GitHubId;
                }
            }
        }

        public event EventHandler<ProcessExitedEventArgs> ProcessExited;

        public LauncherCoordinator(LauncherStartupOptions options)
                : this(options, new SystemClock(), new MirrorLatencyProbe())
        {
        }

        public LauncherCoordinator(LauncherStartupOptions options, IClock clock)
                : this(options, clock, new MirrorLatencyProbe())
        {
        }

        public LauncherCoordinator(LauncherStartupOptions options, IClock clock,
                MirrorLatencyProbe mirrorProbe)
        {
            this.options = options ?? new LauncherStartupOptions();
            this.clock = clock ?? new SystemClock();
            this.mirrorProbe = mirrorProbe ?? new MirrorLatencyProbe();
            string executable = string.IsNullOrWhiteSpace(this.options.ExecutablePath)
                    ? Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "PhiLauncher.exe")
                    : Path.GetFullPath(this.options.ExecutablePath);
            this.options.ExecutablePath = executable;
            Paths = LauncherPaths.Resolve(Path.GetDirectoryName(executable),
                    Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                    this.options.ForcePortable);
            Paths.EnsureCreated();
            Logger = new FileLogger(Paths.LauncherLogFile);
            SettingsStore = new SettingsStore(Paths, Logger);
            settings = SettingsStore.Load();
            ActiveStore = new ActiveStateStore(Paths, Logger);
            Verifier = new InstallationVerifier(Paths);
            Downloads = new DownloadManager(Paths, Logger);
            Transactions = new InstallTransactionEngine(Paths, Logger, Downloads, ActiveStore, clock);
            Java = new JavaLocator(Paths, Logger);
            Gpu = new GpuPreferenceService();
            Processes = new ProcessSupervisor(Paths, Logger);
            Processes.ProcessExited += delegate(object sender, ProcessExitedEventArgs args)
            {
                EventHandler<ProcessExitedEventArgs> handler = ProcessExited;
                if (handler != null) handler(this, args);
            };
            SelfUpdate = new SelfUpdateService(Paths, Logger, Downloads, string.Empty);
            ClientFeedClient = new ClientFeedClient(Paths, Logger,
                    delegate
                    {
                        return ResolveFeedUrl(this.options.ClientFeedUrl,
                                FeedEndpoints.OfficialClientFeed);
                    },
                    this.options.PublicKeyXml);
            LauncherFeedClient = new LauncherFeedClient(Paths, Logger,
                    delegate
                    {
                        return ResolveFeedUrl(this.options.LauncherFeedUrl,
                                FeedEndpoints.OfficialLauncherFeed);
                    },
                    this.options.PublicKeyXml);
            LocalReleaseDirectory = ExistingReleaseLocator.Find(this.options.ExplicitReleaseDirectory,
                    Path.GetDirectoryName(executable));
            if (string.IsNullOrWhiteSpace(LocalReleaseDirectory)
                    && !string.IsNullOrWhiteSpace(settings.LocalReleaseDirectory)
                    && ReleaseLayoutValidator.IsReleaseDirectory(settings.LocalReleaseDirectory))
            {
                LocalReleaseDirectory = Path.GetFullPath(settings.LocalReleaseDirectory);
            }
        }

        public LauncherSettings ReloadSettings()
        {
            settings = SettingsStore.Load();
            InvalidateAutomaticMirror();
            return settings.Clone();
        }

        public bool TrySaveSettings(LauncherSettings updated, out string error)
        {
            LauncherSettings normalized = (updated ?? new LauncherSettings()).Clone();
            bool saved = SettingsStore.TrySave(normalized, out error);
            if (saved)
            {
                settings = normalized.Clone();
                if (!string.IsNullOrWhiteSpace(settings.LocalReleaseDirectory)
                        && ReleaseLayoutValidator.IsReleaseDirectory(settings.LocalReleaseDirectory))
                {
                    LocalReleaseDirectory = Path.GetFullPath(settings.LocalReleaseDirectory);
                }
            }
            return saved;
        }

        /// <summary>Resolves the runtime mirror once by probing all candidates before network use.</summary>
        public async Task<string> EnsureMirrorSourceResolvedAsync(CancellationToken cancellationToken)
        {
            lock (mirrorGate)
            {
                if (automaticMirrorResolved) return resolvedAutomaticMirror;
            }

            await mirrorProbeGate.WaitAsync(cancellationToken).ConfigureAwait(false);
            try
            {
                lock (mirrorGate)
                {
                    if (automaticMirrorResolved) return resolvedAutomaticMirror;
                    automaticMirrorProbing = true;
                }

                MirrorSelectionResult result = await mirrorProbe.SelectFastestAsync(cancellationToken)
                        .ConfigureAwait(false);
                string winner = MirrorSources.CandidateIds.Contains(result.SelectedSourceId,
                        StringComparer.Ordinal) ? result.SelectedSourceId : MirrorSources.GitHubId;
                lock (mirrorGate)
                {
                    resolvedAutomaticMirror = winner;
                    automaticMirrorResolved = true;
                    automaticMirrorProbing = false;
                }
                Logger.Info("Automatic mirror selection: " + winner + " (" + DescribeProbe(result) + ")");
                return winner;
            }
            catch
            {
                lock (mirrorGate) { automaticMirrorProbing = false; }
                throw;
            }
            finally
            {
                mirrorProbeGate.Release();
            }
        }

        private void InvalidateAutomaticMirror()
        {
            lock (mirrorGate)
            {
                resolvedAutomaticMirror = MirrorSources.GitHubId;
                automaticMirrorResolved = false;
                automaticMirrorProbing = false;
            }
        }

        private string ResolveFeedUrl(string explicitUrl, string officialUrl)
        {
            if (!string.IsNullOrWhiteSpace(explicitUrl)) return explicitUrl.Trim();
            return MirrorSources.ResolveUrl(officialUrl, EffectiveMirrorSourceId);
        }

        private static string DescribeProbe(MirrorSelectionResult result)
        {
            StringBuilder builder = new StringBuilder();
            if (result.Samples != null)
            {
                foreach (MirrorLatencySample sample in result.Samples)
                {
                    if (builder.Length > 0) builder.Append(", ");
                    builder.Append(sample.SourceId).Append('=');
                    if (sample.Succeeded)
                    {
                        builder.Append(sample.Elapsed.TotalMilliseconds.ToString("0",
                                CultureInfo.InvariantCulture)).Append("ms");
                    }
                    else
                    {
                        builder.Append("failed");
                    }
                }
            }
            return builder.ToString();
        }

        public bool RefreshLocalState(UpdateStateMachine machine)
        {
            ActiveState state = ActiveStore.Load();
            bool installed = state != null && state.Active != null;
            bool verified = false;
            if (installed)
            {
                verified = Verifier.Verify(state.Active).IsValid;
            }
            bool hasPrevious = state != null && state.Previous != null;
            string version = installed ? state.Active.ClientVersion : string.Empty;
            if (!installed && !string.IsNullOrWhiteSpace(LocalReleaseDirectory))
            {
                version = ReleaseLayoutValidator.ReadClientVersion(LocalReleaseDirectory);
            }
            machine.SetLocalState(installed, version, installed ? verified : true, hasPrevious,
                    !string.IsNullOrWhiteSpace(LocalReleaseDirectory));
            RunningProcessInfo running = Processes.GetRunningProcess();
            if (running != null)
            {
                machine.MarkRunning(running.ProcessId);
            }
            return verified;
        }

        public async Task<UpdateCheckResult> CheckUpdatesAsync(UpdateStateMachine machine,
                CancellationToken cancellationToken)
        {
            machine.BeginCheck();
            ActiveState state = ActiveStore.Load();
            bool installed = state != null && state.Active != null;
            bool verified = installed ? Verifier.Verify(state.Active).IsValid
                    : !string.IsNullOrWhiteSpace(LocalReleaseDirectory);
            UpdateCheckResult result = new UpdateCheckResult();
            try
            {
                await EnsureMirrorSourceResolvedAsync(cancellationToken).ConfigureAwait(false);
            }
            catch (OperationCanceledException)
            {
                throw;
            }
            catch (Exception error)
            {
                machine.FailOperation("Automatic mirror selection failed: " + error.Message);
                Logger.Error("Automatic mirror selection failed.", error);
                throw;
            }

            try
            {
                result.LauncherFeed = await LauncherFeedClient.GetAsync(cancellationToken).ConfigureAwait(false);
                result.UsedOfflineCache = LauncherFeedClient.LastResultUsedCache;
                try
                {
                    result.LauncherUpdate = SelfUpdate.Check(result.LauncherFeed, options.ExecutablePath);
                }
                catch (Exception launcherError)
                {
                    result.LauncherFeedError = launcherError.Message;
                    Logger.Warn("Launcher feed check reported: " + launcherError.Message);
                }
            }
            catch (OperationCanceledException)
            {
                throw;
            }
            catch (Exception launcherFeedError)
            {
                result.LauncherFeedError = launcherFeedError.Message;
                Logger.Warn("Launcher feed unavailable: " + launcherFeedError.Message);
            }

            if (result.LauncherUpdate != null && result.LauncherUpdate.UpdateAvailable)
            {
                machine.CompleteCheck(null, verified);
                return result;
            }

            try
            {
                result.ClientFeed = await ClientFeedClient.GetAsync(cancellationToken).ConfigureAwait(false);
                result.UsedOfflineCache = result.UsedOfflineCache || ClientFeedClient.LastResultUsedCache;
            }
            catch (OperationCanceledException)
            {
                throw;
            }
            catch (FeedFetchException error)
            {
                result.Offline = true;
                machine.SetOffline(error.Message, verified);
                Logger.Warn("Client update check is offline: " + error.Message);
                return result;
            }
            catch (Exception error)
            {
                machine.FailOperation("Client feed verification failed: " + error.Message);
                Logger.Error("Client feed verification failed.", error);
                throw;
            }

            machine.CompleteCheck(result.ClientFeed, verified);
            return result;
        }

        public async Task<ActiveState> ApplyClientUpdateAsync(UpdateStateMachine machine, ClientFeed feed,
                LauncherOperation operation, bool forceRedownload, PauseController pause,
                IProgress<OperationProgress> progress, CancellationToken cancellationToken)
        {
            machine.BeginOperation(operation, true);
            IProgress<OperationProgress> bridge = new OperationProgressBridge(machine, progress);
            try
            {
                string mirrorSource = await EnsureMirrorSourceResolvedAsync(cancellationToken)
                        .ConfigureAwait(false);
                ActiveState state = await Transactions.ApplyAsync(feed, mirrorSource,
                        forceRedownload, pause, bridge, cancellationToken).ConfigureAwait(false);
                bool verified = Verifier.Verify(state.Active).IsValid;
                machine.CompleteOperation(state, verified);
                return state;
            }
            catch (OperationCanceledException)
            {
                machine.CancelOperation();
                throw;
            }
            catch (Exception error)
            {
                machine.FailOperation(error.Message);
                Logger.Error("Client update operation failed.", error);
                throw;
            }
        }

        public async Task PrecacheClientUpdateAsync(UpdateStateMachine machine, ClientFeed feed,
                PauseController pause, IProgress<OperationProgress> progress, CancellationToken cancellationToken)
        {
            machine.BeginOperation(LauncherOperation.Update, true);
            IProgress<OperationProgress> bridge = new OperationProgressBridge(machine, progress);
            try
            {
                string mirrorSource = await EnsureMirrorSourceResolvedAsync(cancellationToken)
                        .ConfigureAwait(false);
                await Transactions.PrecacheAsync(feed, mirrorSource, pause, bridge,
                        cancellationToken).ConfigureAwait(false);
                machine.CompletePrecache();
            }
            catch (OperationCanceledException)
            {
                machine.CancelOperation();
                throw;
            }
            catch (Exception error)
            {
                machine.FailOperation(error.Message);
                Logger.Error("Client precache operation failed.", error);
                throw;
            }
        }

        public async Task<string> PrepareLauncherSelfUpdateAsync(UpdateStateMachine machine,
                SelfUpdatePlan plan, PauseController pause, IProgress<OperationProgress> progress,
                CancellationToken cancellationToken)
        {
            if (plan == null) throw new ArgumentNullException("plan");
            machine.BeginOperation(LauncherOperation.SelfUpdate, true);
            IProgress<OperationProgress> bridge = new OperationProgressBridge(machine, progress);
            try
            {
                string mirrorSource = await EnsureMirrorSourceResolvedAsync(cancellationToken)
                        .ConfigureAwait(false);
                IProgress<DownloadProgress> downloadProgress = new DownloadProgressBridge(bridge);
                string staged = await SelfUpdate.DownloadAsync(plan, mirrorSource, pause, downloadProgress,
                        cancellationToken).ConfigureAwait(false);
                bridge.Report(new OperationProgress
                {
                    Stage = ProgressStage.Activate,
                    Percent = 99.0,
                    CurrentPack = "PhiLauncher",
                    DownloadedBytes = plan.Feed.Size,
                    TotalBytes = plan.Feed.Size,
                    Message = "activating"
                });
                machine.CompleteSelfUpdate();
                return staged;
            }
            catch (OperationCanceledException)
            {
                machine.CancelOperation();
                throw;
            }
            catch (Exception error)
            {
                machine.FailOperation(error.Message);
                Logger.Error("Launcher self-update download failed.", error);
                throw;
            }
        }

        public void StartLauncherSelfUpdate(SelfUpdatePlan plan)
        {
            if (plan == null) throw new ArgumentNullException("plan");
            if (!plan.UpdateAvailable) return;
            if (!File.Exists(plan.StagedExecutable))
                throw new LauncherException("Staged launcher executable was not found.");
            IList<string> helperArguments = SelfUpdate.BuildHelperArguments(plan,
                    Process.GetCurrentProcess().Id);
            ProcessStartInfo start = new ProcessStartInfo
            {
                FileName = plan.StagedExecutable,
                Arguments = ProcessSupervisor.QuoteArguments(helperArguments),
                WorkingDirectory = Path.GetDirectoryName(plan.StagedExecutable),
                UseShellExecute = false,
                CreateNoWindow = true,
                WindowStyle = ProcessWindowStyle.Hidden
            };
            Process.Start(start);
            Logger.Info("Launcher self-update helper started for v" + plan.Feed.LauncherVersion + ".");
        }

        public ActiveState Rollback(UpdateStateMachine machine)
        {
            machine.BeginOperation(LauncherOperation.Rollback, false);
            try
            {
                ActiveState state = Transactions.Rollback();
                bool verified = Verifier.Verify(state.Active).IsValid;
                machine.CompleteOperation(state, verified);
                return state;
            }
            catch (Exception error)
            {
                machine.FailOperation(error.Message);
                Logger.Error("Client rollback failed.", error);
                throw;
            }
        }

        public LaunchHandle Launch(UpdateStateMachine machine)
        {
            machine.BeginLaunch();
            try
            {
                ActiveState state = ActiveStore.Load();
                bool activeUsable = state != null && state.Active != null
                        && Verifier.Verify(state.Active).IsValid;
                LaunchSpec spec;
                string gameDirectory;
                if (activeUsable)
                {
                    PackManifest javaPack = PackLookup.Find(state.Active, "java", LauncherConstants.BundledJavaId);
                    string bundledRoot = javaPack == null ? null : Paths.PathForPack(javaPack.Id);
                    JavaProbeResult java = ResolveJava(bundledRoot, settings.DebugConsole);
                    if (!java.IsUsable) throw new LaunchException(java.Error);
                    if (string.Equals(settings.GpuPreference, "enabled", StringComparison.OrdinalIgnoreCase))
                    {
                        TryApplyGpuPreference(java.ExecutablePath);
                    }
                    gameDirectory = Paths.ResolveGameDirectory(settings);
                    Paths.EnsureGameDirectory(gameDirectory);
                    spec = LaunchSpecBuilder.BuildForActive(state.Active, Paths, settings, gameDirectory,
                            java.ExecutablePath, NewClientLogPath());
                }
                else
                {
                    if (string.IsNullOrWhiteSpace(LocalReleaseDirectory))
                        throw new LaunchException("No verified Client installation is available.");
                    JavaProbeResult java = ResolveJava(Path.Combine(LocalReleaseDirectory, "java"),
                            settings.DebugConsole);
                    if (!java.IsUsable) throw new LaunchException(java.Error);
                    if (string.Equals(settings.GpuPreference, "enabled", StringComparison.OrdinalIgnoreCase))
                    {
                        TryApplyGpuPreference(java.ExecutablePath);
                    }
                    gameDirectory = !string.IsNullOrWhiteSpace(settings.GameDirectory)
                            ? Paths.ResolveGameDirectory(settings)
                            : Path.Combine(LocalReleaseDirectory, "game");
                    Paths.EnsureGameDirectory(gameDirectory);
                    spec = LaunchSpecBuilder.BuildForReleaseDirectory(LocalReleaseDirectory, settings,
                            gameDirectory, java.ExecutablePath, NewClientLogPath());
                }

                string error;
                LaunchHandle handle = Processes.Start(spec, out error);
                if (handle == null) throw new LaunchException(error);
                machine.MarkRunning(handle.ProcessId);
                return handle;
            }
            catch (Exception error)
            {
                machine.LaunchFailed(error.Message);
                Logger.Error("Client launch failed.", error);
                throw;
            }
        }

        public IList<string> OpenPaths()
        {
            return new List<string>
            {
                Paths.LogsDirectory,
                Paths.ResolveGameDirectory(settings)
            };
        }

        public string BuildDiagnostics(UpdateStateMachine machine)
        {
            StringBuilder text = new StringBuilder(2048);
            ActiveState active = ActiveStore.Load();
            text.AppendLine("PhiClient Launcher diagnostic report");
            text.AppendLine("Generated: " + clock.UtcNow.ToString("o", CultureInfo.InvariantCulture));
            text.AppendLine("Launcher: " + LauncherConstants.LauncherVersion);
            text.AppendLine("OS: " + Environment.OSVersion.VersionString);
            text.AppendLine("CLR: " + Environment.Version);
            text.AppendLine("Data root: " + Paths.Root);
            text.AppendLine("Portable: " + Paths.IsPortable);
            text.AppendLine("Game directory: " + Paths.ResolveGameDirectory(settings));
            text.AppendLine("Local release: " + (LocalReleaseDirectory ?? string.Empty));
            text.AppendLine("Language: " + settings.Language);
            text.AppendLine("Theme: " + settings.Theme);
            text.AppendLine("Memory: " + settings.MemoryGb + " GB");
            text.AppendLine("Java mode: " + settings.JavaMode);
            text.AppendLine("Debug console: " + settings.DebugConsole);
            text.AppendLine("GPU preference: " + settings.GpuPreference);
            string automaticMirror = ResolvedAutomaticMirrorId;
            text.AppendLine("Automatic mirror result: "
                    + (automaticMirror.Length == 0 ? "pending" : automaticMirror));
            text.AppendLine("Effective mirror source: " + EffectiveMirrorSourceId);
            if (active != null && active.Active != null)
            {
                text.AppendLine("Active client: " + active.Active.ClientVersion);
                text.AppendLine("Active install time: " + active.Active.InstalledAt);
                text.AppendLine("Previous client: "
                        + (active.Previous == null ? "none" : active.Previous.ClientVersion));
                VerificationReport report = Verifier.Verify(active.Active);
                text.AppendLine("Active verification: " + (report.IsValid ? "valid" : string.Join("; ", report.Issues.ToArray())));
                foreach (PackManifest pack in active.Active.Packs)
                {
                    text.AppendLine("Pack: " + pack.Id + " version=" + pack.Version + " sha256=" + pack.Sha256);
                }
            }
            else
            {
                text.AppendLine("Active client: not installed");
            }
            if (machine != null)
            {
                StateSnapshot snapshot = machine.Snapshot;
                text.AppendLine("State: " + snapshot.State);
                text.AppendLine("Status key: " + snapshot.StatusMessage);
                text.AppendLine("Error detail: " + snapshot.ErrorDetail);
            }
            return text.ToString();
        }

        private JavaProbeResult ResolveJava(string preferredBundledRoot, bool debug)
        {
            if (!string.IsNullOrWhiteSpace(preferredBundledRoot)
                    && string.Equals(settings.JavaMode, "bundled", StringComparison.OrdinalIgnoreCase))
            {
                JavaProbeResult bundled = Java.ProbeBundled(preferredBundledRoot, debug);
                if (bundled.IsUsable) return bundled;
            }
            return Java.Resolve(settings, debug, preferredBundledRoot);
        }

        private void TryApplyGpuPreference(string javaExecutable)
        {
            try { Gpu.EnableHighPerformance(javaExecutable); }
            catch (Exception error)
            {
                Logger.Warn("Could not refresh high-performance GPU preference: " + error.Message);
            }
        }

        private string NewClientLogPath()
        {
            Directory.CreateDirectory(Paths.LogsDirectory);
            return Path.Combine(Paths.LogsDirectory,
                    "client-" + clock.UtcNow.ToString("yyyyMMdd-HHmmss-fff", CultureInfo.InvariantCulture) + ".log");
        }

        private sealed class OperationProgressBridge : IProgress<OperationProgress>
        {
            private readonly UpdateStateMachine machine;
            private readonly IProgress<OperationProgress> inner;

            public OperationProgressBridge(UpdateStateMachine machine, IProgress<OperationProgress> inner)
            {
                this.machine = machine;
                this.inner = inner;
            }

            public void Report(OperationProgress value)
            {
                machine.UpdateProgress(value.Stage, value.Percent, value.Message);
                if (inner != null) inner.Report(value);
            }
        }

        private sealed class DownloadProgressBridge : IProgress<DownloadProgress>
        {
            private readonly IProgress<OperationProgress> inner;

            public DownloadProgressBridge(IProgress<OperationProgress> inner)
            {
                this.inner = inner;
            }

            public void Report(DownloadProgress value)
            {
                double percent = value.TotalBytes <= 0L ? 0.0
                        : Math.Min(98.0, value.BytesReceived * 98.0 / value.TotalBytes);
                inner.Report(new OperationProgress
                {
                    Stage = ProgressStage.Download,
                    Percent = percent,
                    CurrentPack = value.PackId,
                    DownloadedBytes = value.BytesReceived,
                    TotalBytes = value.TotalBytes,
                    BytesPerSecond = value.BytesPerSecond,
                    Eta = value.Eta,
                    Message = "downloading"
                });
            }
        }
    }
}
