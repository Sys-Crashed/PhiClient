using System;
using System.IO;

namespace PhiLauncher.Core
{
    /// <summary>Resolves portable or per-user data locations and owns the shared game directory.</summary>
    public sealed class LauncherPaths
    {
        public string Root { get; private set; }
        public string SettingsFile { get; private set; }
        public string ActiveFile { get; private set; }
        public string PacksDirectory { get; private set; }
        public string GameDirectory { get; private set; }
        public string LogsDirectory { get; private set; }
        public string CacheDirectory { get; private set; }
        public string StagingDirectory { get; private set; }
        public string FeedCacheDirectory { get; private set; }
        public string TransactionsDirectory { get; private set; }
        public string LauncherLogFile { get; private set; }
        public bool IsPortable { get; private set; }

        private LauncherPaths(string root, bool portable)
        {
            Root = Path.GetFullPath(root);
            IsPortable = portable;
            SettingsFile = Path.Combine(Root, "launcher.json");
            ActiveFile = Path.Combine(Root, "active.json");
            PacksDirectory = Path.Combine(Root, "packs");
            GameDirectory = Path.Combine(Root, "game");
            LogsDirectory = Path.Combine(Root, "logs");
            CacheDirectory = Path.Combine(Root, "cache");
            StagingDirectory = Path.Combine(Root, "staging");
            FeedCacheDirectory = Path.Combine(CacheDirectory, "feeds");
            TransactionsDirectory = Path.Combine(LogsDirectory, "transactions");
            LauncherLogFile = Path.Combine(LogsDirectory, "launcher.log");
        }

        public static LauncherPaths Resolve(string executableDirectory, string localAppData,
                bool forcePortable)
        {
            if (string.IsNullOrWhiteSpace(executableDirectory))
            {
                throw new ArgumentException("Executable directory is required.", "executableDirectory");
            }
            if (string.IsNullOrWhiteSpace(localAppData))
            {
                localAppData = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
            }

            string portable = Path.Combine(Path.GetFullPath(executableDirectory), "PhiClientData");
            if (forcePortable || IsWritableDirectory(portable))
            {
                return new LauncherPaths(portable, true);
            }

            return new LauncherPaths(Path.Combine(Path.GetFullPath(localAppData), "PhiClient"), false);
        }

        public static bool IsWritableDirectory(string directory)
        {
            try
            {
                Directory.CreateDirectory(directory);
                string probe = Path.Combine(directory, ".write-probe-" + Guid.NewGuid().ToString("N"));
                File.WriteAllText(probe, "ok");
                File.Delete(probe);
                return true;
            }
            catch (IOException) { return false; }
            catch (UnauthorizedAccessException) { return false; }
            catch (NotSupportedException) { return false; }
        }

        public void EnsureCreated()
        {
            Directory.CreateDirectory(Root);
            Directory.CreateDirectory(PacksDirectory);
            Directory.CreateDirectory(GameDirectory);
            Directory.CreateDirectory(LogsDirectory);
            Directory.CreateDirectory(CacheDirectory);
            Directory.CreateDirectory(StagingDirectory);
            Directory.CreateDirectory(FeedCacheDirectory);
            Directory.CreateDirectory(TransactionsDirectory);
        }

        public string ResolveGameDirectory(LauncherSettings settings)
        {
            if (settings != null && !string.IsNullOrWhiteSpace(settings.GameDirectory))
            {
                return Path.GetFullPath(Environment.ExpandEnvironmentVariables(settings.GameDirectory.Trim()));
            }
            return GameDirectory;
        }

        public void EnsureGameDirectory(string gameDirectory)
        {
            if (string.IsNullOrWhiteSpace(gameDirectory))
            {
                throw new ArgumentException("Game directory is required.", "gameDirectory");
            }
            Directory.CreateDirectory(Path.GetFullPath(gameDirectory));
        }

        public string PathForPack(string packId)
        {
            if (string.IsNullOrWhiteSpace(packId) || packId.IndexOfAny(Path.GetInvalidFileNameChars()) >= 0
                    || packId.IndexOf("..", StringComparison.Ordinal) >= 0)
            {
                throw new ArgumentException("Invalid pack identifier.", "packId");
            }
            string path = Path.Combine(PacksDirectory, packId);
            if (!PathSafety.IsWithin(PacksDirectory, path))
            {
                throw new ArgumentException("Pack path leaves the packs directory.", "packId");
            }
            return path;
        }

        public string FeedCacheFile(string channel, string product)
        {
            return Path.Combine(FeedCacheDirectory, product + "-" + channel + ".json");
        }
    }
}
