using System;
using System.Collections.Generic;
using System.Linq;

namespace PhiLauncher.Core
{
    /// <summary>Defines product-wide constants and immutable launcher metadata.</summary>
    public static class LauncherConstants
    {
        public const string ProductName = "PhiClient Launcher";
        public const string LauncherVersion = "0.1.0";
        public const string ClientVersion = "0.6.0";
        public const string MinecraftVersion = "1.8.9";
        public const string StableChannel = "stable";
        public const string BundledJavaId = "java8-win64";
        public const string AssetsPackId = "assets-1.8";
        public const string NativesPackId = "natives-1.8.9-win64";
        public const string LibrariesPackId = "libraries-1.8.9";
        public const string BasePackId = "base-1.8.9";
        public const string ClientPackId = "client";
        public const string TweakClass = "org.dpdns.syscrashed.phiclient.injection.mixin.PhiTweaker";
        public const string MainClass = "net.minecraft.launchwrapper.Launch";
        public const string PlaceholderUsername = "PhiClient User";
        public const string PlaceholderToken = "0";
        public const string PlaceholderUuid = "0";
        public const string AssetIndex = "1.8";
        public static readonly int[] MemoryChoices = Enumerable.Range(1, 16).ToArray();
        public const int RecommendedMemoryGb = 8;
        public const long MinimumFreeSpaceReserve = 64L * 1024L * 1024L;
        public const int MaxZipEntries = 20000;
        public const long MaxZipUncompressedBytes = 3L * 1024L * 1024L * 1024L;
        public const int DefaultHttpTimeoutMs = 15000;
        public const int MaxFeedBytes = 4 * 1024 * 1024;
    }

    /// <summary>Semantic version value used for launcher and feed comparisons.</summary>
    public sealed class PhiVersion : IComparable<PhiVersion>, IEquatable<PhiVersion>
    {
        public int Major { get; private set; }
        public int Minor { get; private set; }
        public int Patch { get; private set; }
        public string PreRelease { get; private set; }

        public PhiVersion(int major, int minor, int patch, string preRelease)
        {
            if (major < 0 || minor < 0 || patch < 0)
            {
                throw new ArgumentOutOfRangeException("Version components must be non-negative.");
            }

            Major = major;
            Minor = minor;
            Patch = patch;
            PreRelease = string.IsNullOrEmpty(preRelease) ? string.Empty : preRelease.Trim();
        }

        public static bool TryParse(string text, out PhiVersion version)
        {
            version = null;
            if (string.IsNullOrWhiteSpace(text))
            {
                return false;
            }

            string value = text.Trim();
            if (value.StartsWith("v", StringComparison.OrdinalIgnoreCase))
            {
                value = value.Substring(1);
            }

            string core = value;
            string preRelease = string.Empty;
            int dash = value.IndexOf('-');
            if (dash >= 0)
            {
                core = value.Substring(0, dash);
                preRelease = value.Substring(dash + 1);
                if (preRelease.Length == 0)
                {
                    return false;
                }
            }

            string[] parts = core.Split('.');
            if (parts.Length < 2 || parts.Length > 3)
            {
                return false;
            }

            int major;
            int minor;
            int patch = 0;
            if (!int.TryParse(parts[0], out major) || major < 0
                    || !int.TryParse(parts[1], out minor) || minor < 0)
            {
                return false;
            }

            if (parts.Length == 3 && (!int.TryParse(parts[2], out patch) || patch < 0))
            {
                return false;
            }

            version = new PhiVersion(major, minor, patch, preRelease);
            return true;
        }

        public static PhiVersion Parse(string text)
        {
            PhiVersion version;
            if (!TryParse(text, out version))
            {
                throw new FormatException("Invalid semantic version: " + text);
            }
            return version;
        }

        public int CompareTo(PhiVersion other)
        {
            if (other == null)
            {
                return 1;
            }

            int result = Major.CompareTo(other.Major);
            if (result != 0) return result;
            result = Minor.CompareTo(other.Minor);
            if (result != 0) return result;
            result = Patch.CompareTo(other.Patch);
            if (result != 0) return result;

            bool leftStable = string.IsNullOrEmpty(PreRelease);
            bool rightStable = string.IsNullOrEmpty(other.PreRelease);
            if (leftStable && rightStable) return 0;
            if (leftStable) return 1;
            if (rightStable) return -1;
            return StringComparer.OrdinalIgnoreCase.Compare(PreRelease, other.PreRelease);
        }

        public override int GetHashCode()
        {
            unchecked
            {
                int hash = Major;
                hash = (hash * 397) ^ Minor;
                hash = (hash * 397) ^ Patch;
                hash = (hash * 397) ^ StringComparer.OrdinalIgnoreCase.GetHashCode(PreRelease ?? string.Empty);
                return hash;
            }
        }

        public override bool Equals(object obj)
        {
            return Equals(obj as PhiVersion);
        }

        public bool Equals(PhiVersion other)
        {
            return other != null && CompareTo(other) == 0;
        }

        public override string ToString()
        {
            string value = Major + "." + Minor + "." + Patch;
            return string.IsNullOrEmpty(PreRelease) ? value : value + "-" + PreRelease;
        }
    }

    /// <summary>Base exception for recoverable launcher failures shown to the user.</summary>
    public class LauncherException : Exception
    {
        public LauncherException(string message) : base(message) { }
        public LauncherException(string message, Exception inner) : base(message, inner) { }
    }

    public sealed class FeedVerificationException : LauncherException
    {
        public FeedVerificationException(string message) : base(message) { }
        public FeedVerificationException(string message, Exception inner) : base(message, inner) { }
    }

    public sealed class DownloadException : LauncherException
    {
        public DownloadException(string message) : base(message) { }
        public DownloadException(string message, Exception inner) : base(message, inner) { }
    }

    public sealed class InstallerException : LauncherException
    {
        public InstallerException(string message) : base(message) { }
        public InstallerException(string message, Exception inner) : base(message, inner) { }
    }

    public sealed class SettingsStoreException : LauncherException
    {
        public SettingsStoreException(string message) : base(message) { }
        public SettingsStoreException(string message, Exception inner) : base(message, inner) { }
    }

    public enum LauncherOperation
    {
        None,
        CheckUpdates,
        Install,
        Update,
        Redownload,
        Repair,
        Rollback,
        SelfUpdate
    }

    public enum UpdateState
    {
        NotInstalled,
        Offline,
        Checking,
        UpdateAvailable,
        UpToDate,
        Preparing,
        Downloading,
        Verifying,
        Extracting,
        Activating,
        Completed,
        Launchable,
        Launching,
        Running,
        Failed
    }

    public enum ProgressStage
    {
        Checklist,
        Prepare,
        Download,
        Verify,
        Extract,
        Activate,
        Complete,
        Failed
    }

    /// <summary>User settings persisted in launcher.json with an explicit schema version.</summary>
    public sealed class LauncherSettings
    {
        public int SchemaVersion { get; set; }
        public string Language { get; set; }
        public string Theme { get; set; }
        public int MemoryGb { get; set; }
        public string JavaMode { get; set; }
        public string CustomJavaPath { get; set; }
        public bool DebugConsole { get; set; }
        public string GpuPreference { get; set; }
        public string GameDirectory { get; set; }
        public string UpdateChannel { get; set; }
        public bool CheckOnStartup { get; set; }
        public string AutoDownload { get; set; }
        public bool AutoUpdate { get; set; }
        public string MirrorSource { get; set; }
        public string LocalReleaseDirectory { get; set; }

        public LauncherSettings()
        {
            SchemaVersion = SettingsCodec.CurrentSchemaVersion;
            Language = "zh_CN";
            Theme = "light";
            MemoryGb = 2;
            JavaMode = "bundled";
            CustomJavaPath = string.Empty;
            DebugConsole = false;
            GpuPreference = "undecided";
            GameDirectory = string.Empty;
            UpdateChannel = LauncherConstants.StableChannel;
            CheckOnStartup = true;
            AutoDownload = "ask";
            AutoUpdate = true;
            MirrorSource = MirrorSources.AutoId;
            LocalReleaseDirectory = string.Empty;
        }

        public LauncherSettings Clone()
        {
            return new LauncherSettings
            {
                SchemaVersion = SchemaVersion,
                Language = Language,
                Theme = Theme,
                MemoryGb = MemoryGb,
                JavaMode = JavaMode,
                CustomJavaPath = CustomJavaPath,
                DebugConsole = DebugConsole,
                GpuPreference = GpuPreference,
                GameDirectory = GameDirectory,
                UpdateChannel = UpdateChannel,
                CheckOnStartup = CheckOnStartup,
                AutoDownload = AutoDownload,
                AutoUpdate = AutoUpdate,
                MirrorSource = MirrorSource,
                LocalReleaseDirectory = LocalReleaseDirectory
            };
        }
    }

    /// <summary>Describes one file stored inside an immutable pack archive.</summary>
    public sealed class PackFile
    {
        public string Path { get; set; }
        public long Size { get; set; }
        public string Sha256 { get; set; }
    }

    /// <summary>Immutable downloadable content pack described by the signed client feed.</summary>
    public sealed class PackManifest
    {
        public string Id { get; set; }
        public string Version { get; set; }
        public long Size { get; set; }
        public string Sha256 { get; set; }
        public string DownloadUrl { get; set; }
        public string ExtractDir { get; set; }
        public IList<PackFile> Files { get; set; }

        public PackManifest()
        {
            Id = string.Empty;
            Version = string.Empty;
            Sha256 = string.Empty;
            DownloadUrl = string.Empty;
            ExtractDir = string.Empty;
            Files = new List<PackFile>();
        }

        public PackManifest Clone()
        {
            PackManifest copy = new PackManifest
            {
                Id = Id,
                Version = Version,
                Size = Size,
                Sha256 = Sha256,
                DownloadUrl = DownloadUrl,
                ExtractDir = ExtractDir,
                Files = new List<PackFile>()
            };
            foreach (PackFile file in Files ?? new List<PackFile>())
            {
                copy.Files.Add(new PackFile { Path = file.Path, Size = file.Size, Sha256 = file.Sha256 });
            }
            return copy;
        }
    }

    public sealed class ClasspathEntry
    {
        public string PackId { get; set; }
        public string Path { get; set; }

        public ClasspathEntry()
        {
            PackId = string.Empty;
            Path = string.Empty;
        }
    }

    /// <summary>Resolves immutable pack roles even when their identifiers include content digests.</summary>
    public static class PackLookup
    {
        public static PackManifest Find(ActiveInstall install, string extractDir, string fallbackId)
        {
            if (install == null || install.Packs == null) return null;
            PackManifest byDirectory = install.Packs.FirstOrDefault(p =>
                    string.Equals(p.ExtractDir, extractDir, StringComparison.OrdinalIgnoreCase));
            if (byDirectory != null) return byDirectory;
            return install.Packs.FirstOrDefault(p => string.Equals(p.Id, fallbackId, StringComparison.Ordinal));
        }
    }

    /// <summary>Signed manifest for one stable client release.</summary>
    public sealed class ClientFeed
    {
        public int SchemaVersion { get; set; }
        public string Channel { get; set; }
        public string ClientVersion { get; set; }
        public string MinimumLauncherVersion { get; set; }
        public string PublishedAt { get; set; }
        public string BaseUrl { get; set; }
        public IDictionary<string, string> ReleaseNotes { get; set; }
        public IList<PackManifest> Packs { get; set; }
        public IList<ClasspathEntry> Classpath { get; set; }
        public string Signature { get; set; }

        public ClientFeed()
        {
            SchemaVersion = 1;
            Channel = LauncherConstants.StableChannel;
            ClientVersion = string.Empty;
            MinimumLauncherVersion = string.Empty;
            PublishedAt = string.Empty;
            BaseUrl = string.Empty;
            ReleaseNotes = new Dictionary<string, string>();
            Packs = new List<PackManifest>();
            Classpath = new List<ClasspathEntry>();
            Signature = string.Empty;
        }
    }

    /// <summary>Signed manifest describing the latest launcher executable.</summary>
    public sealed class LauncherFeed
    {
        public int SchemaVersion { get; set; }
        public string Channel { get; set; }
        public string LauncherVersion { get; set; }
        public string MinimumVersion { get; set; }
        public string PublishedAt { get; set; }
        public string DownloadUrl { get; set; }
        public long Size { get; set; }
        public string Sha256 { get; set; }
        public IDictionary<string, string> ReleaseNotes { get; set; }
        public string Signature { get; set; }

        public LauncherFeed()
        {
            SchemaVersion = 1;
            Channel = LauncherConstants.StableChannel;
            LauncherVersion = string.Empty;
            MinimumVersion = string.Empty;
            PublishedAt = string.Empty;
            DownloadUrl = string.Empty;
            Sha256 = string.Empty;
            ReleaseNotes = new Dictionary<string, string>();
            Signature = string.Empty;
        }
    }

    /// <summary>Active installed client version with its immutable pack directories.</summary>
    public sealed class ActiveInstall
    {
        public string ClientVersion { get; set; }
        public string GameVersion { get; set; }
        public string Channel { get; set; }
        public string InstalledAt { get; set; }
        public IList<PackManifest> Packs { get; set; }
        public IList<ClasspathEntry> Classpath { get; set; }
        public IDictionary<string, string> ReleaseNotes { get; set; }

        public ActiveInstall()
        {
            ClientVersion = string.Empty;
            GameVersion = LauncherConstants.MinecraftVersion;
            Channel = LauncherConstants.StableChannel;
            InstalledAt = string.Empty;
            Packs = new List<PackManifest>();
            Classpath = new List<ClasspathEntry>();
            ReleaseNotes = new Dictionary<string, string>();
        }

        public ActiveInstall Clone()
        {
            ActiveInstall copy = new ActiveInstall
            {
                ClientVersion = ClientVersion,
                GameVersion = GameVersion,
                Channel = Channel,
                InstalledAt = InstalledAt,
                Packs = new List<PackManifest>(),
                Classpath = new List<ClasspathEntry>(),
                ReleaseNotes = new Dictionary<string, string>(ReleaseNotes ?? new Dictionary<string, string>())
            };
            foreach (PackManifest pack in Packs ?? new List<PackManifest>())
            {
                copy.Packs.Add(pack.Clone());
            }
            foreach (ClasspathEntry entry in Classpath ?? new List<ClasspathEntry>())
            {
                copy.Classpath.Add(new ClasspathEntry { PackId = entry.PackId ?? string.Empty, Path = entry.Path ?? string.Empty });
            }
            return copy;
        }
    }

    /// <summary>Atomic pointer file containing the active and rollback installations.</summary>
    public sealed class ActiveState
    {
        public int SchemaVersion { get; set; }
        public ActiveInstall Active { get; set; }
        public ActiveInstall Previous { get; set; }

        public ActiveState()
        {
            SchemaVersion = 1;
        }
    }

    public enum PackActionKind
    {
        Download,
        Repair,
        Keep,
        Remove
    }

    public sealed class PlannedPackAction
    {
        public PackManifest Pack { get; set; }
        public PackActionKind Kind { get; set; }
    }

    /// <summary>Minimal change plan produced by comparing local state with a target feed.</summary>
    public sealed class InstallPlan
    {
        public ActiveState CurrentState { get; set; }
        public ClientFeed TargetFeed { get; set; }
        public IList<PlannedPackAction> Actions { get; set; }
        public IList<string> PackIdsToRemove { get; set; }
        public long TotalDownloadBytes { get; set; }
        public bool IsRepair { get; set; }

        public InstallPlan()
        {
            Actions = new List<PlannedPackAction>();
            PackIdsToRemove = new List<string>();
        }

        public IEnumerable<PackManifest> PacksToAcquire
        {
            get
            {
                return Actions
                    .Where(a => a.Kind == PackActionKind.Download || a.Kind == PackActionKind.Repair)
                    .Select(a => a.Pack);
            }
        }
    }

    public sealed class PackVerification
    {
        public string PackId { get; set; }
        public bool Exists { get; set; }
        public bool Valid { get; set; }
        public IList<string> MissingFiles { get; set; }
        public IList<string> CorruptFiles { get; set; }

        public PackVerification()
        {
            PackId = string.Empty;
            MissingFiles = new List<string>();
            CorruptFiles = new List<string>();
        }
    }

    public sealed class VerificationReport
    {
        public bool IsValid { get; set; }
        public IList<PackVerification> Packs { get; set; }
        public IList<string> Issues { get; set; }

        public VerificationReport()
        {
            Packs = new List<PackVerification>();
            Issues = new List<string>();
        }
    }

    public sealed class DownloadProgress
    {
        public string PackId { get; set; }
        public long BytesReceived { get; set; }
        public long TotalBytes { get; set; }
        public double BytesPerSecond { get; set; }
        public TimeSpan Eta { get; set; }
        public bool SupportsResume { get; set; }
    }

    public sealed class OperationProgress
    {
        public ProgressStage Stage { get; set; }
        public double Percent { get; set; }
        public string CurrentPack { get; set; }
        public long DownloadedBytes { get; set; }
        public long TotalBytes { get; set; }
        public double BytesPerSecond { get; set; }
        public TimeSpan Eta { get; set; }
        public string Message { get; set; }

        public OperationProgress()
        {
            CurrentPack = string.Empty;
            Message = string.Empty;
        }
    }

    /// <summary>Immutable launch description equivalent to the manual start.bat contract.</summary>
    public sealed class LaunchSpec
    {
        public string ExecutablePath { get; set; }
        public IList<string> Arguments { get; set; }
        public string WorkingDirectory { get; set; }
        public string GameDirectory { get; set; }
        public string LogPath { get; set; }
        public bool DebugConsole { get; set; }
        public string ReleaseRoot { get; set; }
        public string ClientVersion { get; set; }

        public LaunchSpec()
        {
            ExecutablePath = string.Empty;
            Arguments = new List<string>();
            WorkingDirectory = string.Empty;
            GameDirectory = string.Empty;
            LogPath = string.Empty;
            ReleaseRoot = string.Empty;
            ClientVersion = string.Empty;
        }

        public string ClasspathArgument
        {
            get
            {
                int index = Arguments.IndexOf("-cp");
                return index >= 0 && index + 1 < Arguments.Count ? Arguments[index + 1] : string.Empty;
            }
        }
    }

    public sealed class JavaProbeResult
    {
        public string ExecutablePath { get; set; }
        public bool IsUsable { get; set; }
        public bool IsJava8 { get; set; }
        public string VersionText { get; set; }
        public string Error { get; set; }

        public JavaProbeResult()
        {
            ExecutablePath = string.Empty;
            VersionText = string.Empty;
            Error = string.Empty;
        }
    }

    public sealed class LegacyInstallInfo
    {
        public bool IsValid { get; set; }
        public string RootDirectory { get; set; }
        public string ClientVersion { get; set; }
        public string GameDirectory { get; set; }
        public string Reason { get; set; }

        public LegacyInstallInfo()
        {
            RootDirectory = string.Empty;
            ClientVersion = string.Empty;
            GameDirectory = string.Empty;
            Reason = string.Empty;
        }
    }

    public sealed class LegacyImportResult
    {
        public bool CopiedGameData { get; set; }
        public string GameDirectory { get; set; }
        public int FilesCopied { get; set; }
        public int ConflictingFilesSkipped { get; set; }
        public IList<string> Warnings { get; set; }

        public LegacyImportResult()
        {
            GameDirectory = string.Empty;
            Warnings = new List<string>();
        }
    }

    public sealed class SelfUpdatePlan
    {
        public LauncherFeed Feed { get; set; }
        public string CurrentExecutable { get; set; }
        public string StagedExecutable { get; set; }
        public bool UpdateAvailable { get; set; }
        public bool RequiresPermission { get; set; }
    }

    /// <summary>All data the UI needs to enable controls and render update status.</summary>
    public sealed class StateSnapshot
    {
        public UpdateState State { get; set; }
        public LauncherOperation Operation { get; set; }
        public ProgressStage Stage { get; set; }
        public bool IsInstalled { get; set; }
        public bool IsUpdateAvailable { get; set; }
        public string CurrentVersion { get; set; }
        public string LatestVersion { get; set; }
        public string StatusMessage { get; set; }
        public string ErrorDetail { get; set; }
        public double ProgressPercent { get; set; }
        public bool CanLaunch { get; set; }
        public bool CanInstall { get; set; }
        public bool CanUpdate { get; set; }
        public bool CanRepair { get; set; }
        public bool CanRollback { get; set; }
        public bool CanDownloadAgain { get; set; }
        public bool CanCancel { get; set; }
        public bool CanPause { get; set; }
        public bool HasPrevious { get; set; }
        public bool HasLocalRelease { get; set; }
        public int RunningExitCode { get; set; }

        public StateSnapshot()
        {
            CurrentVersion = string.Empty;
            LatestVersion = string.Empty;
            StatusMessage = string.Empty;
            ErrorDetail = string.Empty;
        }
    }
}
