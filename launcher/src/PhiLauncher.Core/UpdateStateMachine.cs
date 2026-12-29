using System;

namespace PhiLauncher.Core
{
    /// <summary>Single authority for button availability, operation stages, and error recovery.</summary>
    public sealed class UpdateStateMachine
    {
        private readonly StateSnapshot snapshot = new StateSnapshot();
        private bool installed;
        private bool activeVerified;
        private bool hasPrevious;
        private bool hasLocalRelease;
        private bool busy;
        private bool running;
        private bool pauseSupported;

        public event EventHandler StateChanged;

        public UpdateStateMachine()
        {
            snapshot.State = UpdateState.NotInstalled;
            snapshot.StatusMessage = "status.not_installed";
            ApplyFlags();
        }

        public StateSnapshot Snapshot
        {
            get { return Clone(snapshot); }
        }

        public void SetLocalState(bool isInstalled, string currentVersion, bool verified,
                bool previousAvailable, bool localReleaseAvailable)
        {
            installed = isInstalled;
            activeVerified = verified;
            hasPrevious = previousAvailable;
            hasLocalRelease = localReleaseAvailable;
            running = false;
            busy = false;
            snapshot.Operation = LauncherOperation.None;
            snapshot.IsInstalled = installed;
            snapshot.CurrentVersion = currentVersion ?? string.Empty;
            snapshot.HasPrevious = hasPrevious;
            snapshot.HasLocalRelease = hasLocalRelease;
            snapshot.ProgressPercent = 0.0;
            snapshot.ErrorDetail = string.Empty;
            snapshot.Stage = ProgressStage.Checklist;
            if (!installed)
            {
                snapshot.State = hasLocalRelease ? UpdateState.Launchable : UpdateState.NotInstalled;
                snapshot.StatusMessage = hasLocalRelease ? "status.local_release" : "status.not_installed";
            }
            else if (!verified)
            {
                snapshot.State = UpdateState.Failed;
                snapshot.StatusMessage = "status.repair_required";
            }
            else
            {
                snapshot.State = UpdateState.Launchable;
                snapshot.StatusMessage = "status.launchable";
            }
            ApplyFlags();
            Raise();
        }

        public void BeginCheck()
        {
            running = false;
            busy = true;
            snapshot.Operation = LauncherOperation.CheckUpdates;
            snapshot.State = UpdateState.Checking;
            snapshot.Stage = ProgressStage.Checklist;
            snapshot.ProgressPercent = 0.0;
            snapshot.StatusMessage = "status.checking";
            snapshot.ErrorDetail = string.Empty;
            ApplyFlags();
            Raise();
        }

        public void CompleteCheck(ClientFeed feed, bool verified)
        {
            busy = false;
            snapshot.Operation = LauncherOperation.None;
            snapshot.LatestVersion = feed == null ? string.Empty : feed.ClientVersion;
            snapshot.HasPrevious = hasPrevious;
            snapshot.HasLocalRelease = hasLocalRelease;
            if (installed)
            {
                activeVerified = verified;
                PhiVersion current = null;
                PhiVersion latest = null;
                bool currentParsed = PhiVersion.TryParse(snapshot.CurrentVersion, out current);
                bool latestParsed = PhiVersion.TryParse(snapshot.LatestVersion, out latest);
                bool parsed = currentParsed && latestParsed;
                snapshot.IsUpdateAvailable = activeVerified && parsed && latest.CompareTo(current) > 0;
                if (!activeVerified)
                {
                    snapshot.State = UpdateState.Failed;
                    snapshot.StatusMessage = "status.repair_required";
                    snapshot.ErrorDetail = "The installed client failed integrity verification.";
                }
                else if (snapshot.IsUpdateAvailable)
                {
                    snapshot.State = UpdateState.UpdateAvailable;
                    snapshot.StatusMessage = "status.update_available";
                }
                else
                {
                    snapshot.State = UpdateState.Launchable;
                    snapshot.StatusMessage = "status.up_to_date";
                }
            }
            else
            {
                snapshot.IsUpdateAvailable = false;
                snapshot.State = UpdateState.NotInstalled;
                snapshot.StatusMessage = feed == null ? "status.not_installed" : "status.install_available";
            }
            ApplyFlags();
            Raise();
        }

        public void SetOffline(string detail, bool verified)
        {
            busy = false;
            running = false;
            activeVerified = verified;
            snapshot.Operation = LauncherOperation.None;
            snapshot.State = UpdateState.Offline;
            snapshot.StatusMessage = "status.offline";
            snapshot.ErrorDetail = detail ?? string.Empty;
            snapshot.IsUpdateAvailable = false;
            snapshot.ProgressPercent = 0.0;
            ApplyFlags();
            Raise();
        }

        public void BeginOperation(LauncherOperation operation, bool canPause)
        {
            if (operation == LauncherOperation.None)
                throw new ArgumentException("An operation kind is required.", "operation");
            busy = true;
            running = false;
            snapshot.Operation = operation;
            snapshot.State = UpdateState.Preparing;
            snapshot.Stage = ProgressStage.Checklist;
            snapshot.ProgressPercent = 0.0;
            snapshot.StatusMessage = "status.preparing";
            snapshot.ErrorDetail = string.Empty;
            pauseSupported = canPause;
            ApplyFlags();
            Raise();
        }

        public void UpdateProgress(ProgressStage stage, double percent, string message)
        {
            if (!busy) return;
            snapshot.Stage = stage;
            snapshot.ProgressPercent = Math.Max(0.0, Math.Min(100.0, percent));
            switch (stage)
            {
                case ProgressStage.Checklist:
                case ProgressStage.Prepare:
                    snapshot.State = UpdateState.Preparing;
                    snapshot.StatusMessage = "status.preparing";
                    break;
                case ProgressStage.Download:
                    snapshot.State = UpdateState.Downloading;
                    snapshot.StatusMessage = "status.downloading";
                    break;
                case ProgressStage.Verify:
                    snapshot.State = UpdateState.Verifying;
                    snapshot.StatusMessage = "status.verifying";
                    break;
                case ProgressStage.Extract:
                    snapshot.State = UpdateState.Extracting;
                    snapshot.StatusMessage = "status.extracting";
                    break;
                case ProgressStage.Activate:
                    snapshot.State = UpdateState.Activating;
                    snapshot.StatusMessage = "status.activating";
                    break;
                case ProgressStage.Complete:
                    snapshot.State = UpdateState.Completed;
                    snapshot.StatusMessage = "status.completed";
                    break;
                case ProgressStage.Failed:
                    snapshot.State = UpdateState.Failed;
                    snapshot.StatusMessage = "status.operation_failed";
                    snapshot.ErrorDetail = message ?? string.Empty;
                    break;
            }
            ApplyFlags();
            Raise();
        }

        public void CompleteOperation(ActiveState state, bool verified)
        {
            busy = false;
            running = false;
            snapshot.Operation = LauncherOperation.None;
            if (state != null && state.Active != null)
            {
                installed = true;
                snapshot.IsInstalled = true;
                snapshot.CurrentVersion = state.Active.ClientVersion;
                hasPrevious = state.Previous != null;
                snapshot.HasPrevious = hasPrevious;
            }
            activeVerified = verified;
            snapshot.IsUpdateAvailable = false;
            snapshot.ProgressPercent = 100.0;
            snapshot.Stage = verified ? ProgressStage.Complete : ProgressStage.Failed;
            snapshot.State = verified ? UpdateState.Completed : UpdateState.Failed;
            snapshot.StatusMessage = verified ? "status.operation_complete" : "status.repair_required";
            snapshot.ErrorDetail = verified ? string.Empty : "The activated installation failed verification.";
            ApplyFlags();
            Raise();
        }

        public void CompletePrecache()
        {
            busy = false;
            running = false;
            pauseSupported = false;
            snapshot.Operation = LauncherOperation.None;
            snapshot.IsUpdateAvailable = true;
            snapshot.ProgressPercent = 100.0;
            snapshot.Stage = ProgressStage.Complete;
            snapshot.State = UpdateState.UpdateAvailable;
            snapshot.StatusMessage = "status.precached";
            snapshot.ErrorDetail = string.Empty;
            ApplyFlags();
            Raise();
        }

        public void CompleteSelfUpdate()
        {
            busy = false;
            running = false;
            pauseSupported = false;
            snapshot.Operation = LauncherOperation.None;
            snapshot.ProgressPercent = 100.0;
            snapshot.Stage = ProgressStage.Complete;
            snapshot.State = UpdateState.Completed;
            snapshot.StatusMessage = "status.operation_complete";
            snapshot.ErrorDetail = string.Empty;
            ApplyFlags();
            Raise();
        }

        public void FailOperation(string detail)
        {
            busy = false;
            running = false;
            snapshot.Stage = ProgressStage.Failed;
            snapshot.State = UpdateState.Failed;
            snapshot.StatusMessage = "status.operation_failed";
            snapshot.ErrorDetail = detail ?? string.Empty;
            snapshot.Operation = LauncherOperation.None;
            pauseSupported = false;
            ApplyFlags();
            Raise();
        }

        public void CancelOperation()
        {
            if (!busy) return;
            busy = false;
            snapshot.Stage = ProgressStage.Checklist;
            snapshot.ProgressPercent = 0.0;
            snapshot.Operation = LauncherOperation.None;
            snapshot.State = installed && activeVerified
                    ? (snapshot.IsUpdateAvailable ? UpdateState.UpdateAvailable : UpdateState.Launchable)
                    : installed ? UpdateState.Failed : UpdateState.NotInstalled;
            snapshot.StatusMessage = "status.cancelled";
            snapshot.ErrorDetail = string.Empty;
            pauseSupported = false;
            ApplyFlags();
            Raise();
        }

        public void BeginLaunch()
        {
            if (!snapshot.CanLaunch) return;
            running = false;
            busy = true;
            snapshot.State = UpdateState.Launching;
            snapshot.StatusMessage = "status.launching";
            snapshot.ErrorDetail = string.Empty;
            ApplyFlags();
            Raise();
        }

        public void LaunchFailed(string detail)
        {
            busy = false;
            running = false;
            snapshot.State = UpdateState.Failed;
            snapshot.StatusMessage = "status.launch_failed";
            snapshot.ErrorDetail = detail ?? string.Empty;
            ApplyFlags();
            Raise();
        }

        public void MarkRunning(int processId)
        {
            busy = false;
            running = true;
            snapshot.State = UpdateState.Running;
            snapshot.StatusMessage = "status.running";
            snapshot.ErrorDetail = string.Empty;
            snapshot.RunningExitCode = 0;
            ApplyFlags();
            Raise();
        }

        public void ProcessExited(int exitCode)
        {
            busy = false;
            running = false;
            snapshot.RunningExitCode = exitCode;
            if (exitCode == 0)
            {
                snapshot.State = installed && activeVerified ? UpdateState.Launchable : UpdateState.Completed;
                snapshot.StatusMessage = "status.game_closed";
                snapshot.ErrorDetail = string.Empty;
            }
            else
            {
                snapshot.State = UpdateState.Failed;
                snapshot.StatusMessage = "status.game_exited_error";
                snapshot.ErrorDetail = "Client exit code: " + exitCode;
            }
            ApplyFlags();
            Raise();
        }

        public void Notify(string statusKey)
        {
            snapshot.StatusMessage = statusKey ?? snapshot.StatusMessage;
            Raise();
        }

        private void ApplyFlags()
        {
            bool transitioning = busy || snapshot.State == UpdateState.Checking;
            snapshot.CanLaunch = !transitioning && !running
                    && ((installed && activeVerified) || hasLocalRelease);
            snapshot.CanInstall = !transitioning && !running && !installed
                    && snapshot.State != UpdateState.Offline;
            snapshot.CanDownloadAgain = !transitioning && !running && installed
                    && snapshot.State != UpdateState.Offline;
            snapshot.CanUpdate = !transitioning && !running && installed && activeVerified
                    && snapshot.IsUpdateAvailable && snapshot.State != UpdateState.Offline;
            snapshot.CanRepair = !transitioning && !running && installed
                    && snapshot.State != UpdateState.Offline;
            snapshot.CanRollback = !transitioning && !running && installed && hasPrevious
                    && snapshot.State != UpdateState.Offline;
            snapshot.CanCancel = transitioning && snapshot.Operation != LauncherOperation.None;
            snapshot.CanPause = transitioning && snapshot.Operation != LauncherOperation.None
                    && pauseSupported && snapshot.State == UpdateState.Downloading;
            snapshot.HasPrevious = hasPrevious;
            snapshot.HasLocalRelease = hasLocalRelease;
        }

        private void Raise()
        {
            EventHandler handler = StateChanged;
            if (handler != null) handler(this, EventArgs.Empty);
        }

        private static StateSnapshot Clone(StateSnapshot source)
        {
            return new StateSnapshot
            {
                State = source.State,
                Operation = source.Operation,
                Stage = source.Stage,
                IsInstalled = source.IsInstalled,
                IsUpdateAvailable = source.IsUpdateAvailable,
                CurrentVersion = source.CurrentVersion,
                LatestVersion = source.LatestVersion,
                StatusMessage = source.StatusMessage,
                ErrorDetail = source.ErrorDetail,
                ProgressPercent = source.ProgressPercent,
                CanLaunch = source.CanLaunch,
                CanInstall = source.CanInstall,
                CanUpdate = source.CanUpdate,
                CanRepair = source.CanRepair,
                CanRollback = source.CanRollback,
                CanDownloadAgain = source.CanDownloadAgain,
                CanCancel = source.CanCancel,
                CanPause = source.CanPause,
                HasPrevious = source.HasPrevious,
                HasLocalRelease = source.HasLocalRelease,
                RunningExitCode = source.RunningExitCode
            };
        }
    }
}
