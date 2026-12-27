using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using Microsoft.Win32;

namespace PhiLauncher.Core
{
    /// <summary>Storage abstraction for Windows per-application GPU preferences.</summary>
    public interface IGpuPreferenceStore
    {
        string GetValue(string executablePath);
        void SetValue(string executablePath, string data);
    }

    /// <summary>Reads and writes the current user's DirectX GPU preference registry values.</summary>
    public sealed class RegistryGpuPreferenceStore : IGpuPreferenceStore
    {
        public const string DefaultSubKey = @"Software\Microsoft\DirectX\UserGpuPreferences";
        private readonly string subKey;

        public RegistryGpuPreferenceStore() : this(DefaultSubKey) { }

        public RegistryGpuPreferenceStore(string subKey)
        {
            this.subKey = subKey;
        }

        public string GetValue(string executablePath)
        {
            using (RegistryKey key = Registry.CurrentUser.OpenSubKey(subKey))
            {
                if (key == null) return string.Empty;
                object value = key.GetValue(executablePath, string.Empty, RegistryValueOptions.DoNotExpandEnvironmentNames);
                return value as string ?? string.Empty;
            }
        }

        public void SetValue(string executablePath, string data)
        {
            using (RegistryKey key = Registry.CurrentUser.CreateSubKey(subKey))
            {
                if (key == null) throw new InvalidOperationException("Could not open the GPU preference key.");
                key.SetValue(executablePath, data ?? string.Empty, RegistryValueKind.String);
            }
        }
    }

    /// <summary>Merges GpuPreference without discarding unknown fields such as AutoHDREnable.</summary>
    public static class GpuPreferenceData
    {
        public static string Merge(string existing, int preference)
        {
            if (preference < 0 || preference > 2)
                throw new ArgumentOutOfRangeException("preference");
            List<string> fields = new List<string>();
            if (!string.IsNullOrWhiteSpace(existing))
            {
                foreach (string raw in existing.Split(new char[] { ';' }, StringSplitOptions.RemoveEmptyEntries))
                {
                    string field = raw.Trim();
                    if (field.Length == 0) continue;
                    int equals = field.IndexOf('=');
                    string key = equals >= 0 ? field.Substring(0, equals).Trim() : field;
                    if (string.Equals(key, "GpuPreference", StringComparison.OrdinalIgnoreCase)) continue;
                    fields.Add(field);
                }
            }
            fields.Add("GpuPreference=" + preference.ToString(CultureInfo.InvariantCulture));
            return string.Join(";", fields.ToArray()) + ";";
        }
    }

    /// <summary>Platform service that applies per-executable high-performance GPU preferences.</summary>
    public sealed class GpuPreferenceService
    {
        private readonly IGpuPreferenceStore store;

        public GpuPreferenceService() : this(new RegistryGpuPreferenceStore()) { }

        public GpuPreferenceService(IGpuPreferenceStore store)
        {
            this.store = store;
        }

        public string EnableHighPerformance(string executablePath)
        {
            string fullPath = Path.GetFullPath(executablePath);
            string merged = GpuPreferenceData.Merge(store.GetValue(fullPath), 2);
            store.SetValue(fullPath, merged);
            return merged;
        }

        public string RestoreWindowsDefault(string executablePath)
        {
            string fullPath = Path.GetFullPath(executablePath);
            string merged = GpuPreferenceData.Merge(store.GetValue(fullPath), 0);
            store.SetValue(fullPath, merged);
            return merged;
        }
    }

    /// <summary>Detects legacy releases and imports game data without moving or overwriting the source.</summary>
    public static class LegacyInstallImporter
    {
        public static LegacyInstallInfo Analyze(string directory)
        {
            LegacyInstallInfo info = new LegacyInstallInfo();
            if (string.IsNullOrWhiteSpace(directory))
            {
                info.Reason = "Directory is empty.";
                return info;
            }
            string root;
            try { root = Path.GetFullPath(Environment.ExpandEnvironmentVariables(directory.Trim())); }
            catch (Exception error)
            {
                info.Reason = "Directory path is invalid: " + error.Message;
                return info;
            }
            if (!Directory.Exists(root))
            {
                info.RootDirectory = root;
                info.Reason = "Directory does not exist.";
                return info;
            }
            if (!ReleaseLayoutValidator.IsReleaseDirectory(root))
            {
                info.RootDirectory = root;
                info.Reason = "Required release files (minecraft, libraries, natives, assets) are incomplete.";
                return info;
            }
            info.IsValid = true;
            info.RootDirectory = root;
            info.ClientVersion = ReleaseLayoutValidator.ReadClientVersion(root);
            info.GameDirectory = Path.Combine(root, "game");
            return info;
        }

        public static LegacyImportResult ImportGameData(LegacyInstallInfo source, string targetGameDirectory,
                bool copyGameData)
        {
            if (source == null || !source.IsValid)
                throw new LauncherException("The selected legacy installation is not valid.");
            string target = string.IsNullOrWhiteSpace(targetGameDirectory)
                    ? source.GameDirectory
                    : Path.GetFullPath(Environment.ExpandEnvironmentVariables(targetGameDirectory));
            LegacyImportResult result = new LegacyImportResult
            {
                CopiedGameData = copyGameData,
                GameDirectory = copyGameData ? target : source.GameDirectory
            };
            if (!copyGameData)
            {
                return result;
            }
            if (!Directory.Exists(source.GameDirectory))
            {
                result.Warnings.Add("The source game directory does not exist; no files were copied.");
                return result;
            }
            if (string.Equals(Path.GetFullPath(source.GameDirectory), target, StringComparison.OrdinalIgnoreCase))
            {
                result.GameDirectory = target;
                return result;
            }
            if (PathSafety.IsWithin(source.GameDirectory, target))
            {
                throw new LauncherException("The import target cannot be placed inside the source game directory.");
            }

            Directory.CreateDirectory(target);
            foreach (string sourceFile in EnumerateFilesSafely(source.GameDirectory))
            {
                string relative = sourceFile.Substring(source.GameDirectory.Length)
                        .TrimStart(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar);
                string targetFile;
                if (!PathSafety.TryResolveUnderRoot(target, relative, out targetFile))
                {
                    result.Warnings.Add("Skipped unsafe path: " + relative);
                    continue;
                }
                if (File.Exists(targetFile))
                {
                    result.ConflictingFilesSkipped++;
                    continue;
                }
                string parent = Path.GetDirectoryName(targetFile);
                if (!string.IsNullOrEmpty(parent)) Directory.CreateDirectory(parent);
                File.Copy(sourceFile, targetFile, false);
                result.FilesCopied++;
            }
            return result;
        }

        private static IEnumerable<string> EnumerateFilesSafely(string root)
        {
            Stack<string> pending = new Stack<string>();
            pending.Push(root);
            while (pending.Count > 0)
            {
                string directory = pending.Pop();
                string[] children;
                try { children = Directory.GetDirectories(directory); }
                catch (IOException) { throw; }
                catch (UnauthorizedAccessException) { throw; }
                foreach (string child in children)
                {
                    FileAttributes attributes = File.GetAttributes(child);
                    if ((attributes & FileAttributes.ReparsePoint) != 0)
                    {
                        continue;
                    }
                    pending.Push(child);
                }
                string[] files = Directory.GetFiles(directory);
                foreach (string file in files)
                {
                    FileAttributes attributes = File.GetAttributes(file);
                    if ((attributes & FileAttributes.ReparsePoint) == 0) yield return file;
                }
            }
        }
    }

    /// <summary>JSON record used to detect a running game across Launcher restarts.</summary>
    public sealed class RunningProcessInfo
    {
        public int ProcessId { get; set; }
        public DateTime StartUtc { get; set; }
        public string ExecutablePath { get; set; }
        public string GameDirectory { get; set; }
        public string LogPath { get; set; }
        public bool DebugConsole { get; set; }
    }

    public sealed class LaunchHandle
    {
        public int ProcessId { get; set; }
        public DateTime StartUtc { get; set; }
        public string LogPath { get; set; }
        public Process Process { get; set; }
    }

    public sealed class ProcessExitedEventArgs : EventArgs
    {
        public int ProcessId { get; set; }
        public int ExitCode { get; set; }
        public string LogPath { get; set; }
    }

    /// <summary>Starts, records, logs, and observes one Client process without daemonizing.</summary>
    public sealed class ProcessSupervisor
    {
        private readonly LauncherPaths paths;
        private readonly FileLogger logger;
        private readonly object gate = new object();

        public event EventHandler<ProcessExitedEventArgs> ProcessExited;

        public ProcessSupervisor(LauncherPaths paths, FileLogger logger)
        {
            this.paths = paths;
            this.logger = logger;
        }

        public string ProcessRecordFile
        {
            get { return Path.Combine(paths.LogsDirectory, "process.json"); }
        }

        public RunningProcessInfo GetRunningProcess()
        {
            string file = ProcessRecordFile;
            if (!File.Exists(file)) return null;
            try
            {
                Dictionary<string, object> obj = MiniJson.ParseObject(File.ReadAllBytes(file), "process record");
                RunningProcessInfo info = new RunningProcessInfo
                {
                    ProcessId = JsonAccess.OptionalInt(obj, "processId", 0),
                    StartUtc = DateTime.Parse(JsonAccess.OptionalString(obj, "startUtc", string.Empty),
                            CultureInfo.InvariantCulture, DateTimeStyles.RoundtripKind).ToUniversalTime(),
                    ExecutablePath = JsonAccess.OptionalString(obj, "executablePath", string.Empty),
                    GameDirectory = JsonAccess.OptionalString(obj, "gameDirectory", string.Empty),
                    LogPath = JsonAccess.OptionalString(obj, "logPath", string.Empty),
                    DebugConsole = JsonAccess.OptionalBool(obj, "debugConsole", false)
                };
                Process process;
                try { process = Process.GetProcessById(info.ProcessId); }
                catch (ArgumentException)
                {
                    DeleteRecordIfProcess(info.ProcessId, info.StartUtc);
                    return null;
                }
                using (process)
                {
                    if (process.HasExited || Math.Abs((process.StartTime.ToUniversalTime() - info.StartUtc).TotalSeconds) > 2.0)
                    {
                        DeleteRecordIfProcess(info.ProcessId, info.StartUtc);
                        return null;
                    }
                }
                return info;
            }
            catch (Exception)
            {
                try { File.Delete(file); } catch (IOException) { } catch (UnauthorizedAccessException) { }
                return null;
            }
        }

        public LaunchHandle Start(LaunchSpec spec, out string error)
        {
            error = string.Empty;
            if (spec == null) throw new ArgumentNullException("spec");
            using (Mutex launchGate = new Mutex(false, @"Local\PhiClient.Launcher.LaunchGate"))
            {
                bool acquired = false;
                try
                {
                    try { acquired = launchGate.WaitOne(5000); }
                    catch (AbandonedMutexException) { acquired = true; }
                    if (!acquired)
                    {
                        error = "Another launch operation is already in progress.";
                        return null;
                    }

                    RunningProcessInfo existing = GetRunningProcess();
                    if (existing != null)
                    {
                        error = "PhiClient is already running (PID " + existing.ProcessId + ").";
                        return null;
                    }

                    Directory.CreateDirectory(spec.GameDirectory);
                    Directory.CreateDirectory(Path.GetDirectoryName(spec.LogPath));
                    File.AppendAllText(spec.LogPath,
                            "[" + DateTimeOffset.Now.ToString("o", CultureInfo.InvariantCulture)
                            + "] Starting " + spec.ExecutablePath + Environment.NewLine, new UTF8Encoding(false));

                    ProcessStartInfo info = new ProcessStartInfo
                    {
                        FileName = spec.ExecutablePath,
                        Arguments = QuoteArguments(spec.Arguments),
                        WorkingDirectory = spec.WorkingDirectory,
                        UseShellExecute = false,
                        CreateNoWindow = !spec.DebugConsole,
                        RedirectStandardOutput = !spec.DebugConsole,
                        RedirectStandardError = !spec.DebugConsole
                    };
                    Process process = new Process { StartInfo = info, EnableRaisingEvents = true };
                    string logPath = spec.LogPath;
                    if (!spec.DebugConsole)
                    {
                        process.OutputDataReceived += delegate(object sender, DataReceivedEventArgs args)
                        {
                            if (args.Data != null) AppendClientLine(logPath, args.Data);
                        };
                        process.ErrorDataReceived += delegate(object sender, DataReceivedEventArgs args)
                        {
                            if (args.Data != null) AppendClientLine(logPath, args.Data);
                        };
                    }
                    process.Exited += delegate(object sender, EventArgs args)
                    {
                        HandleExited(process, logPath);
                    };
                    try
                    {
                        if (!process.Start())
                        {
                            error = "The Client process could not be started.";
                            process.Dispose();
                            return null;
                        }
                    }
                    catch (Exception startError)
                    {
                        error = "Could not start the Client: " + startError.Message;
                        process.Dispose();
                        logger.Error("Client process failed to start.", startError);
                        return null;
                    }

                    DateTime startUtc = process.StartTime.ToUniversalTime();
                    RunningProcessInfo record = new RunningProcessInfo
                    {
                        ProcessId = process.Id,
                        StartUtc = startUtc,
                        ExecutablePath = spec.ExecutablePath,
                        GameDirectory = spec.GameDirectory,
                        LogPath = spec.LogPath,
                        DebugConsole = spec.DebugConsole
                    };
                    SaveRecord(record);
                    if (!spec.DebugConsole)
                    {
                        process.BeginOutputReadLine();
                        process.BeginErrorReadLine();
                    }
                    logger.Info("Started Client PID " + process.Id + "; log: " + spec.LogPath);
                    return new LaunchHandle
                    {
                        ProcessId = process.Id,
                        StartUtc = startUtc,
                        LogPath = spec.LogPath,
                        Process = process
                    };
                }
                finally
                {
                    if (acquired)
                    {
                        try { launchGate.ReleaseMutex(); } catch (ApplicationException) { }
                    }
                }
            }
        }

        public static string QuoteArguments(IList<string> arguments)
        {
            if (arguments == null) return string.Empty;
            return string.Join(" ", arguments.Select(QuoteArgument).ToArray());
        }

        public static string QuoteArgument(string argument)
        {
            if (argument == null) return "\"\"";
            if (argument.Length == 0) return "\"\"";
            if (argument.IndexOfAny(new char[] { ' ', '\t', '\n', '\v', '"' }) < 0) return argument;
            StringBuilder builder = new StringBuilder();
            builder.Append('"');
            int backslashes = 0;
            for (int i = 0; i < argument.Length; i++)
            {
                char c = argument[i];
                if (c == '\\')
                {
                    backslashes++;
                    continue;
                }
                if (c == '"')
                {
                    builder.Append('\\', backslashes * 2 + 1);
                    builder.Append('"');
                    backslashes = 0;
                    continue;
                }
                if (backslashes > 0)
                {
                    builder.Append('\\', backslashes);
                    backslashes = 0;
                }
                builder.Append(c);
            }
            if (backslashes > 0) builder.Append('\\', backslashes * 2);
            builder.Append('"');
            return builder.ToString();
        }

        private void HandleExited(Process process, string logPath)
        {
            int exitCode = -1;
            int processId = -1;
            DateTime startUtc = DateTime.MinValue;
            try
            {
                processId = process.Id;
                startUtc = process.StartTime.ToUniversalTime();
                if (!process.HasExited) process.WaitForExit();
                exitCode = process.ExitCode;
            }
            catch (Exception) { }
            DeleteRecordIfProcess(processId, startUtc);
            logger.Info("Client PID " + processId + " exited with code " + exitCode + ".");
            try
            {
                File.AppendAllText(logPath,
                        "[" + DateTimeOffset.Now.ToString("o", CultureInfo.InvariantCulture)
                        + "] Client exited with code " + exitCode + Environment.NewLine, new UTF8Encoding(false));
            }
            catch (Exception) { }
            EventHandler<ProcessExitedEventArgs> handler = ProcessExited;
            if (handler != null)
            {
                handler(this, new ProcessExitedEventArgs
                {
                    ProcessId = processId,
                    ExitCode = exitCode,
                    LogPath = logPath
                });
            }
            try { process.Dispose(); } catch (Exception) { }
        }

        private static void AppendClientLine(string path, string line)
        {
            lock (typeof(ProcessSupervisor))
            {
                try
                {
                    File.AppendAllText(path, line + Environment.NewLine, new UTF8Encoding(false));
                }
                catch (IOException) { }
                catch (UnauthorizedAccessException) { }
            }
        }

        private void SaveRecord(RunningProcessInfo record)
        {
            string json = JsonWrite.Serialize(new Dictionary<string, object>(StringComparer.Ordinal)
            {
                { "processId", record.ProcessId },
                { "startUtc", record.StartUtc.ToString("o", CultureInfo.InvariantCulture) },
                { "executablePath", record.ExecutablePath },
                { "gameDirectory", record.GameDirectory },
                { "logPath", record.LogPath },
                { "debugConsole", record.DebugConsole }
            }, true);
            lock (gate)
            {
                AtomicFile.WriteText(ProcessRecordFile, json);
            }
        }

        private void DeleteRecordIfProcess(int processId, DateTime startUtc)
        {
            lock (gate)
            {
                try
                {
                    string file = ProcessRecordFile;
                    if (!File.Exists(file)) return;
                    Dictionary<string, object> obj = MiniJson.ParseObject(File.ReadAllBytes(file), "process record");
                    int recordedId = JsonAccess.OptionalInt(obj, "processId", 0);
                    string startText = JsonAccess.OptionalString(obj, "startUtc", string.Empty);
                    DateTime recordedStart = DateTime.MinValue;
                    DateTime.TryParse(startText, CultureInfo.InvariantCulture,
                            DateTimeStyles.RoundtripKind, out recordedStart);
                    if (recordedId == processId
                            && (startUtc == DateTime.MinValue
                                || Math.Abs((recordedStart.ToUniversalTime() - startUtc).TotalSeconds) < 2.0))
                    {
                        File.Delete(file);
                    }
                }
                catch (Exception) { }
            }
        }
    }

    /// <summary>Parsed command-line contract for the self-contained update helper mode.</summary>
    public sealed class UpdateHelperOptions
    {
        public string SourcePath { get; set; }
        public string TargetPath { get; set; }
        public int WaitProcessId { get; set; }
        public bool Restart { get; set; }

        public static bool TryParse(string[] args, out UpdateHelperOptions options)
        {
            options = new UpdateHelperOptions();
            if (args == null) return false;
            int helper = Array.IndexOf(args, "--update-helper");
            if (helper < 0) return false;
            for (int i = 0; i < args.Length; i++)
            {
                if (args[i] == "--source" && i + 1 < args.Length) options.SourcePath = args[++i];
                else if (args[i] == "--target" && i + 1 < args.Length) options.TargetPath = args[++i];
                else if (args[i] == "--wait-pid" && i + 1 < args.Length)
                {
                    int pid;
                    if (int.TryParse(args[++i], NumberStyles.Integer, CultureInfo.InvariantCulture, out pid))
                        options.WaitProcessId = pid;
                }
                else if (args[i] == "--restart") options.Restart = true;
            }
            return !string.IsNullOrWhiteSpace(options.SourcePath)
                    && !string.IsNullOrWhiteSpace(options.TargetPath);
        }
    }

    /// <summary>Checks, downloads, and swaps the Launcher executable through its hidden helper mode.</summary>
    public sealed class SelfUpdateService
    {
        private readonly LauncherPaths paths;
        private readonly FileLogger logger;
        private readonly DownloadManager downloads;
        private readonly string feedBaseUrl;

        public SelfUpdateService(LauncherPaths paths, FileLogger logger, DownloadManager downloads,
                string feedBaseUrl)
        {
            this.paths = paths;
            this.logger = logger;
            this.downloads = downloads;
            this.feedBaseUrl = feedBaseUrl ?? string.Empty;
        }

        public SelfUpdatePlan Check(LauncherFeed feed, string currentExecutable)
        {
            if (feed == null) throw new ArgumentNullException("feed");
            FeedCodec.ValidateLauncher(feed);
            PhiVersion current = PhiVersion.Parse(LauncherConstants.LauncherVersion);
            PhiVersion available = PhiVersion.Parse(feed.LauncherVersion);
            PhiVersion minimum = PhiVersion.Parse(feed.MinimumVersion);
            if (current.CompareTo(minimum) < 0)
                throw new LauncherException("This launcher version is no longer supported; update is required.");
            return new SelfUpdatePlan
            {
                Feed = feed,
                CurrentExecutable = Path.GetFullPath(currentExecutable),
                StagedExecutable = Path.Combine(paths.CacheDirectory, "updates",
                        "PhiLauncher-" + feed.LauncherVersion + ".exe"),
                UpdateAvailable = available.CompareTo(current) > 0,
                RequiresPermission = available.CompareTo(current) > 0
            };
        }

        public async Task<string> DownloadAsync(SelfUpdatePlan plan, string mirrorTemplate,
                PauseController pause, IProgress<DownloadProgress> progress, CancellationToken cancellationToken)
        {
            if (plan == null) throw new ArgumentNullException("plan");
            if (!plan.UpdateAvailable) return plan.CurrentExecutable;
            LauncherFeed feed = plan.Feed;
            PackManifest download = new PackManifest
            {
                Id = "launcher-" + feed.LauncherVersion,
                Version = feed.LauncherVersion,
                Size = feed.Size,
                Sha256 = feed.Sha256,
                DownloadUrl = feed.DownloadUrl,
                ExtractDir = "launcher"
            };
            string official = FeedUrls.Resolve(feedBaseUrl, feed.DownloadUrl);
            string cached = await downloads.DownloadPackAsync(download, official, mirrorTemplate, pause,
                    progress, cancellationToken).ConfigureAwait(false);
            Directory.CreateDirectory(Path.GetDirectoryName(plan.StagedExecutable));
            string temp = plan.StagedExecutable + "." + Guid.NewGuid().ToString("N") + ".tmp";
            try
            {
                File.Copy(cached, temp, true);
                using (FileStream stream = new FileStream(temp, FileMode.Open, FileAccess.ReadWrite, FileShare.None))
                {
                    stream.Flush(true);
                }
                if (File.Exists(plan.StagedExecutable)) File.Delete(plan.StagedExecutable);
                File.Move(temp, plan.StagedExecutable);
                return plan.StagedExecutable;
            }
            finally
            {
                try { if (File.Exists(temp)) File.Delete(temp); } catch (IOException) { }
            }
        }

        public IList<string> BuildHelperArguments(SelfUpdatePlan plan, int waitProcessId)
        {
            return new List<string>
            {
                "--update-helper",
                "--source", plan.StagedExecutable,
                "--target", plan.CurrentExecutable,
                "--wait-pid", waitProcessId.ToString(CultureInfo.InvariantCulture),
                "--restart"
            };
        }

        public static void RunHelper(UpdateHelperOptions options, FileLogger logger)
        {
            if (options == null) throw new ArgumentNullException("options");
            if (options.WaitProcessId > 0 && options.WaitProcessId != Process.GetCurrentProcess().Id)
            {
                try
                {
                    using (Process old = Process.GetProcessById(options.WaitProcessId))
                    {
                        if (!old.WaitForExit(60000))
                            throw new LauncherException("Timed out waiting for the previous launcher to exit.");
                    }
                }
                catch (ArgumentException) { }
            }
            string source = Path.GetFullPath(options.SourcePath);
            string target = Path.GetFullPath(options.TargetPath);
            if (!File.Exists(source)) throw new LauncherException("Staged launcher executable was not found.");
            Directory.CreateDirectory(Path.GetDirectoryName(target));
            string newPath = target + ".new-" + Guid.NewGuid().ToString("N");
            string backup = target + ".old-" + Guid.NewGuid().ToString("N");
            try
            {
                File.Copy(source, newPath, false);
                using (FileStream stream = new FileStream(newPath, FileMode.Open, FileAccess.ReadWrite, FileShare.None))
                {
                    stream.Flush(true);
                }
                bool hadTarget = File.Exists(target);
                if (hadTarget) File.Move(target, backup);
                try
                {
                    File.Move(newPath, target);
                }
                catch
                {
                    if (hadTarget && !File.Exists(target) && File.Exists(backup)) File.Move(backup, target);
                    throw;
                }
                if (File.Exists(backup))
                {
                    try { File.Delete(backup); } catch (IOException) { } catch (UnauthorizedAccessException) { }
                }
                if (logger != null) logger.Info("Launcher self-update replaced " + target + ".");
                if (options.Restart)
                {
                    ProcessStartInfo restart = new ProcessStartInfo
                    {
                        FileName = target,
                        WorkingDirectory = Path.GetDirectoryName(target),
                        UseShellExecute = true
                    };
                    Process.Start(restart);
                }
            }
            finally
            {
                try { if (File.Exists(newPath)) File.Delete(newPath); } catch (IOException) { }
            }
        }
    }
}
