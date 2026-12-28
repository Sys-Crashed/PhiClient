using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Text;

namespace PhiLauncher.Core
{
    /// <summary>Serializes versioned launcher settings and validates every persisted field.</summary>
    public static class SettingsCodec
    {
        public const int CurrentSchemaVersion = 2;
        private static readonly string[] Languages = new string[] { "zh_CN", "en_US", "ja_JP" };
        private static readonly string[] JavaModes = new string[] { "bundled", "custom", "system" };
        private static readonly string[] GpuModes = new string[] { "undecided", "enabled", "disabled" };
        private static readonly string[] AutoDownloadModes = new string[] { "ask", "notify", "auto" };

        public static LauncherSettings CreateDefaults()
        {
            return new LauncherSettings();
        }

        public static Dictionary<string, object> ToDictionary(LauncherSettings settings)
        {
            return new Dictionary<string, object>(StringComparer.Ordinal)
            {
                { "schemaVersion", CurrentSchemaVersion },
                { "language", settings.Language },
                { "theme", settings.Theme },
                { "memoryGb", settings.MemoryGb },
                { "javaMode", settings.JavaMode },
                { "customJavaPath", settings.CustomJavaPath },
                { "debugConsole", settings.DebugConsole },
                { "gpuPreference", settings.GpuPreference },
                { "gameDirectory", settings.GameDirectory },
                { "updateChannel", settings.UpdateChannel },
                { "checkOnStartup", settings.CheckOnStartup },
                { "autoDownload", settings.AutoDownload },
                { "autoUpdate", settings.AutoUpdate },
                { "mirrorSource", settings.MirrorSource },
                { "localReleaseDirectory", settings.LocalReleaseDirectory }
            };
        }

        public static string ToJson(LauncherSettings settings)
        {
            return JsonWrite.Serialize(ToDictionary(settings), true);
        }

        public static LauncherSettings FromJson(byte[] utf8, Action<string> warning)
        {
            Dictionary<string, object> root = MiniJson.ParseObject(utf8, "Launcher settings");
            LauncherSettings defaults = CreateDefaults();
            int schema = JsonAccess.OptionalInt(root, "schemaVersion", 0);
            if (schema == 0)
            {
                if (warning != null) warning("Settings file has no schemaVersion; migrating to schema 2.");
            }
            else if (schema == 1)
            {
                if (warning != null) warning("Settings file uses schema 1; migrating to schema 2.");
            }
            else if (schema != CurrentSchemaVersion)
            {
                throw new FormatException("Unsupported launcher settings schemaVersion " + schema + ".");
            }

            LauncherSettings result = defaults.Clone();
            result.SchemaVersion = CurrentSchemaVersion;

            string language = JsonAccess.OptionalString(root, "language", defaults.Language);
            if (Languages.Contains(language, StringComparer.Ordinal)) result.Language = language;
            else if (warning != null) warning("Invalid language '" + language + "'; using default.");

            string theme = JsonAccess.OptionalString(root, "theme", defaults.Theme).ToLowerInvariant();
            if (theme == "dark" || theme == "light") result.Theme = theme;
            else if (warning != null) warning("Invalid theme '" + theme + "'; using default.");

            int memory = JsonAccess.OptionalInt(root, "memoryGb", defaults.MemoryGb);
            if (LauncherConstants.MemoryChoices.Contains(memory)) result.MemoryGb = memory;
            else if (warning != null) warning("Invalid memory selection; using default.");

            string javaMode = JsonAccess.OptionalString(root, "javaMode", defaults.JavaMode);
            if (JavaModes.Contains(javaMode, StringComparer.Ordinal)) result.JavaMode = javaMode;
            else if (warning != null) warning("Invalid Java mode; using bundled Java.");

            result.CustomJavaPath = JsonAccess.OptionalString(root, "customJavaPath", string.Empty).Trim();
            result.DebugConsole = JsonAccess.OptionalBool(root, "debugConsole", defaults.DebugConsole);

            string gpu = JsonAccess.OptionalString(root, "gpuPreference", defaults.GpuPreference);
            if (GpuModes.Contains(gpu, StringComparer.Ordinal)) result.GpuPreference = gpu;
            else if (warning != null) warning("Invalid GPU preference state; using undecided.");

            result.GameDirectory = JsonAccess.OptionalString(root, "gameDirectory", string.Empty).Trim();

            string channel = JsonAccess.OptionalString(root, "updateChannel", LauncherConstants.StableChannel);
            if (string.Equals(channel, LauncherConstants.StableChannel, StringComparison.Ordinal))
            {
                result.UpdateChannel = LauncherConstants.StableChannel;
            }
            else if (warning != null)
            {
                warning("Unsupported update channel '" + channel + "'; using stable.");
            }

            result.CheckOnStartup = JsonAccess.OptionalBool(root, "checkOnStartup", defaults.CheckOnStartup);
            result.AutoUpdate = JsonAccess.OptionalBool(root, "autoUpdate", defaults.AutoUpdate);

            string autoDownload = JsonAccess.OptionalString(root, "autoDownload", defaults.AutoDownload);
            if (AutoDownloadModes.Contains(autoDownload, StringComparer.Ordinal))
            {
                result.AutoDownload = autoDownload;
            }
            else if (warning != null)
            {
                warning("Invalid automatic download mode; using ask.");
            }

            string mirrorSource = JsonAccess.OptionalString(root, "mirrorSource",
                    defaults.MirrorSource).Trim();
            if (MirrorSources.IsKnownSelection(mirrorSource))
            {
                result.MirrorSource = MirrorSources.NormalizeSelection(mirrorSource);
            }
            else
            {
                if (warning != null) warning("Invalid mirror source '" + mirrorSource
                        + "'; using automatic selection.");
                result.MirrorSource = MirrorSources.AutoId;
            }
            result.LocalReleaseDirectory = JsonAccess.OptionalString(root, "localReleaseDirectory",
                    string.Empty).Trim();
            return result;
        }
    }

    /// <summary>Loads and atomically saves launcher settings while keeping corrupt files as backups.</summary>
    public sealed class SettingsStore
    {
        private readonly LauncherPaths paths;
        private readonly FileLogger logger;

        public LauncherSettings Current { get; private set; }
        public bool RecoveredFromCorruption { get; private set; }
        public string CorruptBackupPath { get; private set; }

        public SettingsStore(LauncherPaths paths, FileLogger logger)
        {
            this.paths = paths;
            this.logger = logger;
            Current = SettingsCodec.CreateDefaults();
        }

        public LauncherSettings Load()
        {
            RecoveredFromCorruption = false;
            CorruptBackupPath = string.Empty;
            paths.EnsureCreated();
            if (!File.Exists(paths.SettingsFile))
            {
                Current = SettingsCodec.CreateDefaults();
                return Current.Clone();
            }

            try
            {
                Current = SettingsCodec.FromJson(File.ReadAllBytes(paths.SettingsFile),
                        message => logger.Warn("Settings: " + message));
                return Current.Clone();
            }
            catch (Exception error)
            {
                if (!(error is FormatException) && !(error is IOException)
                        && !(error is UnauthorizedAccessException))
                {
                    throw;
                }

                RecoveredFromCorruption = true;
                CorruptBackupPath = BackupCorruptSettings();
                logger.Error("Settings file was invalid; defaults are active. Backup: " + CorruptBackupPath, error);
                Current = SettingsCodec.CreateDefaults();
                return Current.Clone();
            }
        }

        public bool TrySave(LauncherSettings settings, out string error)
        {
            error = string.Empty;
            try
            {
                Save(settings);
                return true;
            }
            catch (SettingsStoreException exception)
            {
                error = exception.Message;
                return false;
            }
        }

        public void Save(LauncherSettings settings)
        {
            if (settings == null) throw new ArgumentNullException("settings");
            LauncherSettings normalized = SettingsCodec.FromJson(
                    Encoding.UTF8.GetBytes(SettingsCodec.ToJson(settings)),
                    message => logger.Warn("Settings: " + message));
            try
            {
                AtomicFile.WriteText(paths.SettingsFile, SettingsCodec.ToJson(normalized));
                Current = normalized.Clone();
            }
            catch (Exception error)
            {
                if (!(error is IOException) && !(error is UnauthorizedAccessException))
                {
                    throw;
                }
                logger.Error("Could not save launcher settings.", error);
                throw new SettingsStoreException("Could not save launcher settings: " + error.Message, error);
            }
        }

        public LauncherSettings RestoreDefaults()
        {
            LauncherSettings defaults = SettingsCodec.CreateDefaults();
            Save(defaults);
            return defaults.Clone();
        }

        private string BackupCorruptSettings()
        {
            string backup = Path.Combine(paths.Root, "launcher.corrupt-"
                    + DateTime.UtcNow.ToString("yyyyMMddTHHmmssfff", CultureInfo.InvariantCulture) + ".json.bak");
            try
            {
                File.Copy(paths.SettingsFile, backup, true);
                return backup;
            }
            catch (IOException) { return string.Empty; }
            catch (UnauthorizedAccessException) { return string.Empty; }
        }
    }
}
