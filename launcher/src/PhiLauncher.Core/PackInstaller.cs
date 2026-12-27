using System;
using System.Collections.Concurrent;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Text;
using System.Threading;
using System.Threading.Tasks;

namespace PhiLauncher.Core
{
    /// <summary>Validates archive entry paths and symlinks before extracting a pack into staging.</summary>
    public static class SafeZipExtractor
    {
        public static void Extract(string archivePath, string stagingDirectory, PackManifest pack)
        {
            if (pack == null) throw new ArgumentNullException("pack");
            Directory.CreateDirectory(stagingDirectory);
            Dictionary<string, PackFile> expected = pack.Files.ToDictionary(
                    f => Normalize(f.Path), f => f, StringComparer.OrdinalIgnoreCase);
            HashSet<string> extracted = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
            long expectedBytes = 0L;
            foreach (PackFile file in pack.Files)
            {
                expectedBytes = checked(expectedBytes + file.Size);
            }
            if (expectedBytes > LauncherConstants.MaxZipUncompressedBytes)
                throw new InstallerException("Pack exceeds the uncompressed size safety limit.");

            try
            {
                using (ZipArchive archive = ZipFile.OpenRead(archivePath))
                {
                    if (archive.Entries.Count > LauncherConstants.MaxZipEntries)
                        throw new InstallerException("Archive contains too many entries.");
                    long declaredTotal = 0L;
                    HashSet<string> archiveFiles = new HashSet<string>(StringComparer.OrdinalIgnoreCase);

                    foreach (ZipArchiveEntry entry in archive.Entries)
                    {
                        ValidateEntryType(entry);
                        string normalized = Normalize(entry.FullName);
                        bool directoryEntry = entry.FullName.EndsWith("/", StringComparison.Ordinal)
                                || entry.FullName.EndsWith("\\", StringComparison.Ordinal);
                        string fullPath;
                        if (!PathSafety.TryResolveUnderRoot(stagingDirectory, normalized, out fullPath))
                            throw new InstallerException("Archive entry escapes the staging directory: " + entry.FullName);

                        if (directoryEntry)
                        {
                            Directory.CreateDirectory(fullPath);
                            continue;
                        }

                        PackFile manifestFile;
                        if (!expected.TryGetValue(normalized, out manifestFile))
                            throw new InstallerException("Archive contains an unlisted file: " + entry.FullName);
                        if (!archiveFiles.Add(normalized))
                            throw new InstallerException("Archive contains a duplicate entry: " + entry.FullName);
                        if (entry.Length < 0 || entry.Length != manifestFile.Size)
                            throw new InstallerException("Archive entry size does not match the manifest: " + entry.FullName);
                        declaredTotal = checked(declaredTotal + entry.Length);
                        if (declaredTotal > expectedBytes)
                            throw new InstallerException("Archive expands beyond the manifest size.");

                        string parent = Path.GetDirectoryName(fullPath);
                        if (!string.IsNullOrEmpty(parent)) Directory.CreateDirectory(parent);
                        using (Stream input = entry.Open())
                        using (FileStream output = new FileStream(fullPath, FileMode.CreateNew, FileAccess.Write,
                                FileShare.None, 64 * 1024, FileOptions.SequentialScan))
                        {
                            CopyBounded(input, output, manifestFile.Size);
                            output.Flush(true);
                        }
                        extracted.Add(normalized);
                    }

                    if (extracted.Count != expected.Count)
                    {
                        string missing = expected.Keys.FirstOrDefault(path => !extracted.Contains(path));
                        throw new InstallerException("Archive is missing a manifest file: " + (missing ?? "unknown"));
                    }
                }

                foreach (PackFile file in pack.Files)
                {
                    string fullPath;
                    if (!PathSafety.TryResolveUnderRoot(stagingDirectory, file.Path, out fullPath)
                            || !File.Exists(fullPath))
                        throw new InstallerException("Extracted pack is missing " + file.Path);
                    FileInfo info = new FileInfo(fullPath);
                    if (info.Length != file.Size
                            || !HashUtil.FixedTimeEquals(HashUtil.Sha256File(fullPath), file.Sha256))
                        throw new InstallerException("Extracted file failed SHA-256 verification: " + file.Path);
                }
            }
            catch (InstallerException) { throw; }
            catch (InvalidDataException error)
            {
                throw new InstallerException("Archive is corrupt: " + error.Message, error);
            }
            catch (IOException error)
            {
                throw new InstallerException("Could not extract archive: " + error.Message, error);
            }
            catch (UnauthorizedAccessException error)
            {
                throw new InstallerException("Archive extraction was denied: " + error.Message, error);
            }
        }

        private static void ValidateEntryType(ZipArchiveEntry entry)
        {
            int unixMode = (entry.ExternalAttributes >> 16) & 0xFFFF;
            int fileType = unixMode & 0xF000;
            if (fileType == 0xA000)
            {
                throw new InstallerException("Archive contains a symbolic link: " + entry.FullName);
            }
            if ((entry.ExternalAttributes & (int)FileAttributes.ReparsePoint) != 0)
            {
                throw new InstallerException("Archive contains a reparse point: " + entry.FullName);
            }
        }

        private static void CopyBounded(Stream input, Stream output, long expectedLength)
        {
            byte[] buffer = new byte[64 * 1024];
            long copied = 0L;
            while (true)
            {
                int read = input.Read(buffer, 0, buffer.Length);
                if (read <= 0) break;
                copied += read;
                if (copied > expectedLength || copied > LauncherConstants.MaxZipUncompressedBytes)
                    throw new InstallerException("Archive entry expanded beyond its declared size.");
                output.Write(buffer, 0, read);
            }
            if (copied != expectedLength)
                throw new InstallerException("Archive entry ended before its declared size.");
        }

        private static string Normalize(string path)
        {
            return (path ?? string.Empty).Replace('\\', '/').TrimStart('/');
        }
    }

    /// <summary>Writes append-only transaction evidence without exposing user credentials.</summary>
    public sealed class TransactionJournal
    {
        private readonly LauncherPaths paths;
        private readonly object gate = new object();
        private readonly string journalPath;

        public TransactionJournal(LauncherPaths paths, string operation)
        {
            this.paths = paths;
            Directory.CreateDirectory(paths.TransactionsDirectory);
            journalPath = System.IO.Path.Combine(paths.TransactionsDirectory,
                    DateTime.UtcNow.ToString("yyyyMMdd-HHmmss-fff", CultureInfo.InvariantCulture)
                    + "-" + (operation ?? "transaction") + ".jsonl");
        }

        public string JournalPath { get { return journalPath; } }

        public void Record(string step, string detail)
        {
            lock (gate)
            {
                try
                {
                    string line = JsonWrite.Serialize(new Dictionary<string, object>(StringComparer.Ordinal)
                    {
                        { "time", DateTimeOffset.UtcNow.ToString("o", CultureInfo.InvariantCulture) },
                        { "step", step ?? string.Empty },
                        { "detail", detail ?? string.Empty }
                    }, false);
                    File.AppendAllText(journalPath, line + "\n", new UTF8Encoding(false));
                }
                catch (IOException) { }
                catch (UnauthorizedAccessException) { }
            }
        }
    }

    /// <summary>Single transaction engine for install, update, repair, redownload, and rollback.</summary>
    public sealed class InstallTransactionEngine
    {
        private readonly LauncherPaths paths;
        private readonly FileLogger logger;
        private readonly ActiveStateStore activeStore;
        private readonly InstallationVerifier verifier;
        private readonly DownloadManager downloads;
        private readonly IClock clock;
        private readonly Func<string, long> stagingFreeSpace;

        public InstallTransactionEngine(LauncherPaths paths, FileLogger logger, DownloadManager downloads,
                ActiveStateStore activeStore, IClock clock)
            : this(paths, logger, downloads, activeStore, clock, GetFreeSpace)
        {
        }

        public InstallTransactionEngine(LauncherPaths paths, FileLogger logger, DownloadManager downloads,
                ActiveStateStore activeStore, IClock clock, Func<string, long> stagingFreeSpace)
        {
            this.paths = paths;
            this.logger = logger;
            this.downloads = downloads;
            this.activeStore = activeStore;
            this.clock = clock ?? new SystemClock();
            this.verifier = new InstallationVerifier(paths);
            this.stagingFreeSpace = stagingFreeSpace ?? GetFreeSpace;
        }

        public async Task<ActiveState> ApplyAsync(ClientFeed feed, string mirrorTemplate, bool forceRedownload,
                PauseController pause, IProgress<OperationProgress> progress, CancellationToken cancellationToken)
        {
            if (feed == null) throw new ArgumentNullException("feed");
            paths.EnsureCreated();
            pause = pause ?? new PauseController();
            TransactionJournal journal = new TransactionJournal(paths, forceRedownload ? "redownload" : "apply");
            ActiveState oldState = activeStore.Load();
            VerificationReport currentVerification = verifier.Verify(oldState);
            InstallPlan plan = PackPlanner.Plan(oldState, feed, currentVerification, forceRedownload);
            journal.Record("planned", "downloads=" + plan.PacksToAcquire.Count()
                    + "; bytes=" + plan.TotalDownloadBytes.ToString(CultureInfo.InvariantCulture));
            Report(progress, ProgressStage.Checklist, 0.0, string.Empty, 0, plan.TotalDownloadBytes, 0,
                    TimeSpan.Zero, "checked");

            List<PackManifest> acquire = plan.PacksToAcquire.ToList();
            if (acquire.Count > 0)
            {
                long stagingBytes = acquire.Sum(p => p.Files.Sum(f => f.Size));
                EnsureStagingSpace(plan.TotalDownloadBytes + stagingBytes);
                Report(progress, ProgressStage.Prepare, 4.0, acquire[0].Id, 0, plan.TotalDownloadBytes, 0,
                        TimeSpan.Zero, "preparing");
            }

            string[] archives = new string[acquire.Count];
            ConcurrentDictionary<string, long> perPackBytes = new ConcurrentDictionary<string, long>(StringComparer.Ordinal);
            foreach (PackManifest pack in acquire)
            {
                perPackBytes[pack.Id] = 0L;
            }
            using (SemaphoreSlim concurrency = new SemaphoreSlim(2, 2))
            {
                Task[] tasks = acquire.Select(delegate(PackManifest pack, int index)
                {
                    return DownloadPackWithConcurrencyAsync(pack, index, feed, mirrorTemplate, concurrency,
                            archives, perPackBytes, plan.TotalDownloadBytes, 5.0, 60.0, pause, progress,
                            cancellationToken);
                }).ToArray();
                await Task.WhenAll(tasks).ConfigureAwait(false);
            }
            journal.Record("downloaded", acquire.Count.ToString(CultureInfo.InvariantCulture) + " pack(s)");

            for (int i = 0; i < acquire.Count; i++)
            {
                cancellationToken.ThrowIfCancellationRequested();
                PackManifest pack = acquire[i];
                double verifyPercent = 65.0 + (acquire.Count == 0 ? 10.0 : 10.0 * i / acquire.Count);
                Report(progress, ProgressStage.Verify, verifyPercent, pack.Id, plan.TotalDownloadBytes,
                        plan.TotalDownloadBytes, 0, TimeSpan.Zero, "verifying");
                string archive = archives[i];
                if (!File.Exists(archive) || new FileInfo(archive).Length != pack.Size
                        || !HashUtil.FixedTimeEquals(HashUtil.Sha256File(archive), pack.Sha256))
                    throw new InstallerException("Downloaded archive failed verification: " + pack.Id);
            }

            List<string> movedTargets = new List<string>();
            Dictionary<string, string> quarantined = new Dictionary<string, string>(StringComparer.Ordinal);
            string transactionId = Guid.NewGuid().ToString("N");
            try
            {
                for (int i = 0; i < acquire.Count; i++)
                {
                    cancellationToken.ThrowIfCancellationRequested();
                    PackManifest pack = acquire[i];
                    double extractPercent = 75.0 + (acquire.Count == 0 ? 15.0 : 15.0 * i / acquire.Count);
                    Report(progress, ProgressStage.Extract, extractPercent, pack.Id, plan.TotalDownloadBytes,
                            plan.TotalDownloadBytes, 0, TimeSpan.Zero, "extracting");
                    string staging = Path.Combine(paths.StagingDirectory, pack.Id + "-" + transactionId + "-" + i);
                    if (Directory.Exists(staging)) SafeDeleteDirectory(staging);
                    SafeZipExtractor.Extract(archives[i], staging, pack);

                    string target = paths.PathForPack(pack.Id);
                    if (Directory.Exists(target))
                    {
                        PackVerification existing = verifier.VerifyPack(pack);
                        if (existing.Valid)
                        {
                            SafeDeleteDirectory(staging);
                            continue;
                        }
                        string quarantine = Path.Combine(paths.StagingDirectory,
                                "quarantine-" + pack.Id + "-" + transactionId);
                        Directory.Move(target, quarantine);
                        quarantined[pack.Id] = quarantine;
                    }
                    Directory.Move(staging, target);
                    movedTargets.Add(pack.Id);
                    journal.Record("pack-staged", pack.Id);
                }

                Report(progress, ProgressStage.Activate, 92.0, string.Empty, plan.TotalDownloadBytes,
                        plan.TotalDownloadBytes, 0, TimeSpan.Zero, "activating");
                ActiveInstall next = PackPlanner.BuildInstall(feed, clock.UtcNow);
                ActiveState newState = new ActiveState
                {
                    SchemaVersion = 1,
                    Active = next,
                    Previous = ChoosePrevious(oldState, feed)
                };
                activeStore.Save(newState);
                movedTargets.Clear();
                journal.Record("activated", feed.ClientVersion);
                CleanupUnreferencedPacks(newState);
                foreach (string quarantine in quarantined.Values)
                {
                    if (Directory.Exists(quarantine)) SafeDeleteDirectory(quarantine);
                }
                Report(progress, ProgressStage.Complete, 100.0, string.Empty, plan.TotalDownloadBytes,
                        plan.TotalDownloadBytes, 0, TimeSpan.Zero, "complete");
                return newState;
            }
            catch (Exception error)
            {
                journal.Record("failed", error.Message);
                for (int i = movedTargets.Count - 1; i >= 0; i--)
                {
                    string target;
                    try { target = paths.PathForPack(movedTargets[i]); } catch (ArgumentException) { continue; }
                    if (Directory.Exists(target)) SafeDeleteDirectory(target);
                }
                foreach (KeyValuePair<string, string> pair in quarantined)
                {
                    string target;
                    try { target = paths.PathForPack(pair.Key); } catch (ArgumentException) { continue; }
                    if (!Directory.Exists(target) && Directory.Exists(pair.Value))
                    {
                        try { Directory.Move(pair.Value, target); } catch (IOException) { }
                    }
                }
                logger.Error("Install transaction failed; previous active state was retained.", error);
                Report(progress, ProgressStage.Failed, 0.0, string.Empty, 0, plan.TotalDownloadBytes, 0,
                        TimeSpan.Zero, error.Message);
                throw;
            }
        }

        public Task<ActiveState> RepairAsync(ClientFeed feed, string mirrorTemplate, PauseController pause,
                IProgress<OperationProgress> progress, CancellationToken cancellationToken)
        {
            return ApplyAsync(feed, mirrorTemplate, false, pause, progress, cancellationToken);
        }

        public async Task PrecacheAsync(ClientFeed feed, string mirrorTemplate, PauseController pause,
                IProgress<OperationProgress> progress, CancellationToken cancellationToken)
        {
            if (feed == null) throw new ArgumentNullException("feed");
            paths.EnsureCreated();
            pause = pause ?? new PauseController();
            ActiveState oldState = activeStore.Load();
            VerificationReport currentVerification = verifier.Verify(oldState);
            InstallPlan plan = PackPlanner.Plan(oldState, feed, currentVerification, false);
            List<PackManifest> acquire = plan.PacksToAcquire.ToList();
            Report(progress, ProgressStage.Checklist, 0.0, string.Empty, 0, plan.TotalDownloadBytes,
                    0, TimeSpan.Zero, "checked");
            if (acquire.Count == 0)
            {
                Report(progress, ProgressStage.Complete, 100.0, string.Empty, 0, 0,
                        0, TimeSpan.Zero, "complete");
                return;
            }
            Report(progress, ProgressStage.Prepare, 2.0, acquire[0].Id, 0, plan.TotalDownloadBytes,
                    0, TimeSpan.Zero, "preparing");
            string[] archives = new string[acquire.Count];
            ConcurrentDictionary<string, long> perPackBytes = new ConcurrentDictionary<string, long>(StringComparer.Ordinal);
            foreach (PackManifest pack in acquire) perPackBytes[pack.Id] = 0L;
            using (SemaphoreSlim concurrency = new SemaphoreSlim(2, 2))
            {
                Task[] tasks = acquire.Select(delegate(PackManifest pack, int index)
                {
                    return DownloadPackWithConcurrencyAsync(pack, index, feed, mirrorTemplate, concurrency,
                            archives, perPackBytes, plan.TotalDownloadBytes, 2.0, 98.0, pause, progress,
                            cancellationToken);
                }).ToArray();
                await Task.WhenAll(tasks).ConfigureAwait(false);
            }
            foreach (PackManifest pack in acquire)
            {
                string archive = downloads.CachePath(pack);
                if (!File.Exists(archive) || new FileInfo(archive).Length != pack.Size
                        || !HashUtil.FixedTimeEquals(HashUtil.Sha256File(archive), pack.Sha256))
                    throw new InstallerException("Precached archive failed verification: " + pack.Id);
            }
            Report(progress, ProgressStage.Complete, 100.0, string.Empty, plan.TotalDownloadBytes,
                    plan.TotalDownloadBytes, 0, TimeSpan.Zero, "complete");
        }

        public ActiveState Rollback()
        {
            ActiveState state = activeStore.Load();
            if (state == null || state.Active == null || state.Previous == null)
                throw new InstallerException("No previous client version is available for rollback.");
            VerificationReport previousVerification = verifier.Verify(state.Previous);
            if (!previousVerification.IsValid)
                throw new InstallerException("The previous client version failed verification and was not restored.");
            ActiveInstall oldActive = state.Active;
            ActiveState swapped = new ActiveState
            {
                SchemaVersion = 1,
                Active = state.Previous.Clone(),
                Previous = oldActive == null ? null : oldActive.Clone()
            };
            activeStore.Save(swapped);
            CleanupUnreferencedPacks(swapped);
            logger.Info("Rolled back active client to " + swapped.Active.ClientVersion + ".");
            return swapped;
        }

        public void CleanupUnreferencedPacks(ActiveState state)
        {
            HashSet<string> retain = new HashSet<string>(StringComparer.Ordinal);
            if (state != null && state.Active != null)
            {
                foreach (PackManifest pack in state.Active.Packs) retain.Add(pack.Id);
            }
            if (state != null && state.Previous != null)
            {
                foreach (PackManifest pack in state.Previous.Packs) retain.Add(pack.Id);
            }
            if (!Directory.Exists(paths.PacksDirectory)) return;
            foreach (string directory in Directory.GetDirectories(paths.PacksDirectory))
            {
                string name = Path.GetFileName(directory);
                if (retain.Contains(name)) continue;
                if (!PathSafety.IsWithin(paths.PacksDirectory, directory)) continue;
                if (string.Equals(Path.GetFullPath(directory), Path.GetFullPath(paths.GameDirectory),
                        StringComparison.OrdinalIgnoreCase)) continue;
                try
                {
                    if ((File.GetAttributes(directory) & FileAttributes.ReparsePoint) != 0) continue;
                    SafeDeleteDirectory(directory);
                }
                catch (IOException error) { logger.Warn("Could not clean old pack " + name + ": " + error.Message); }
                catch (UnauthorizedAccessException error) { logger.Warn("Could not clean old pack " + name + ": " + error.Message); }
            }
        }

        private async Task DownloadPackWithConcurrencyAsync(PackManifest pack, int index, ClientFeed feed,
                string mirrorTemplate, SemaphoreSlim concurrency, string[] archives,
                ConcurrentDictionary<string, long> perPackBytes, long totalBytes, double basePercent,
                double spanPercent, PauseController pause, IProgress<OperationProgress> progress,
                CancellationToken cancellationToken)
        {
            await concurrency.WaitAsync(cancellationToken).ConfigureAwait(false);
            try
            {
                string official = FeedUrls.Resolve(feed.BaseUrl, pack.DownloadUrl);
                IProgress<DownloadProgress> packProgress = new InlineProgress<DownloadProgress>(delegate(DownloadProgress value)
                {
                    perPackBytes[pack.Id] = value.BytesReceived;
                    long aggregate = perPackBytes.Values.Sum();
                    double downloadPercent = totalBytes <= 0
                            ? spanPercent : spanPercent * Math.Min(1.0, aggregate / (double)totalBytes);
                    double speed = value.BytesPerSecond;
                    TimeSpan eta = speed > 1.0 && totalBytes > aggregate
                            ? TimeSpan.FromSeconds((totalBytes - aggregate) / speed) : TimeSpan.Zero;
                    Report(progress, ProgressStage.Download, basePercent + downloadPercent, pack.Id, aggregate,
                            totalBytes, speed, eta, "downloading");
                });
                string archive = await downloads.DownloadPackAsync(pack, official, mirrorTemplate, pause,
                        packProgress, cancellationToken).ConfigureAwait(false);
                archives[index] = archive;
                perPackBytes[pack.Id] = pack.Size;
            }
            finally
            {
                concurrency.Release();
            }
        }

        private static ActiveInstall ChoosePrevious(ActiveState oldState, ClientFeed feed)
        {
            if (oldState == null || oldState.Active == null) return null;
            bool sameVersion = string.Equals(oldState.Active.ClientVersion, feed.ClientVersion,
                    StringComparison.OrdinalIgnoreCase)
                    && oldState.Active.Packs.Select(p => p.Id + ":" + p.Sha256).SequenceEqual(
                            feed.Packs.Select(p => p.Id + ":" + p.Sha256), StringComparer.Ordinal);
            if (sameVersion)
            {
                return oldState.Previous == null ? null : oldState.Previous.Clone();
            }
            return oldState.Active.Clone();
        }

        private void EnsureStagingSpace(long requiredBytes)
        {
            string root = Path.GetPathRoot(Path.GetFullPath(paths.StagingDirectory));
            long free = stagingFreeSpace(root);
            if (free >= 0 && free < requiredBytes + LauncherConstants.MinimumFreeSpaceReserve)
                throw new InstallerException("Insufficient disk space to stage and extract the update.");
        }

        private static void Report(IProgress<OperationProgress> progress, ProgressStage stage, double percent,
                string pack, long downloaded, long total, double speed, TimeSpan eta, string message)
        {
            if (progress == null) return;
            progress.Report(new OperationProgress
            {
                Stage = stage,
                Percent = Math.Max(0.0, Math.Min(100.0, percent)),
                CurrentPack = pack ?? string.Empty,
                DownloadedBytes = downloaded,
                TotalBytes = total,
                BytesPerSecond = speed,
                Eta = eta,
                Message = message ?? string.Empty
            });
        }

        private static long GetFreeSpace(string root)
        {
            try { return new DriveInfo(root).AvailableFreeSpace; }
            catch (ArgumentException) { return -1L; }
            catch (IOException) { return -1L; }
        }

        private static void SafeDeleteDirectory(string directory)
        {
            string full = Path.GetFullPath(directory);
            if ((File.GetAttributes(full) & FileAttributes.ReparsePoint) != 0)
            {
                Directory.Delete(full, false);
                return;
            }
            Directory.Delete(full, true);
        }

        private sealed class InlineProgress<T> : IProgress<T>
        {
            private readonly Action<T> handler;
            public InlineProgress(Action<T> handler) { this.handler = handler; }
            public void Report(T value) { handler(value); }
        }
    }
}
