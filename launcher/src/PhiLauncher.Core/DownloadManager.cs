using System;
using System.Diagnostics;
using System.IO;
using System.Net;
using System.Security.Cryptography;
using System.Threading;

namespace PhiLauncher.Core
{
    /// <summary>Pause gate that keeps partially downloaded files resumable without losing progress.</summary>
    public sealed class PauseController
    {
        private readonly ManualResetEventSlim resumeEvent = new ManualResetEventSlim(true);

        public bool IsPaused
        {
            get { return !resumeEvent.IsSet; }
        }

        public void Pause()
        {
            resumeEvent.Reset();
        }

        public void Resume()
        {
            resumeEvent.Set();
        }

        internal void WaitIfPaused(CancellationToken cancellationToken)
        {
            if (!resumeEvent.IsSet)
            {
                resumeEvent.Wait(cancellationToken);
            }
        }
    }

    /// <summary>Range-capable downloader with resume, pause, cancellation, speed, and SHA-256 checks.</summary>
    public sealed class DownloadManager
    {
        private readonly LauncherPaths paths;
        private readonly FileLogger logger;
        private readonly Func<string, long> freeSpaceProvider;

        public DownloadManager(LauncherPaths paths, FileLogger logger)
            : this(paths, logger, GetFreeSpace)
        {
        }

        public DownloadManager(LauncherPaths paths, FileLogger logger, Func<string, long> freeSpaceProvider)
        {
            this.paths = paths;
            this.logger = logger;
            this.freeSpaceProvider = freeSpaceProvider ?? GetFreeSpace;
        }

        public string DownloadsDirectory
        {
            get { return Path.Combine(paths.CacheDirectory, "downloads"); }
        }

        public string CachePath(PackManifest pack)
        {
            string digest = (pack.Sha256 ?? string.Empty).Substring(0, Math.Min(12, (pack.Sha256 ?? string.Empty).Length));
            return Path.Combine(DownloadsDirectory, pack.Id + "-" + digest + ".zip");
        }

        public async System.Threading.Tasks.Task<string> DownloadPackAsync(PackManifest pack,
                string officialUrl, string mirrorSource, PauseController pause,
                IProgress<DownloadProgress> progress, CancellationToken cancellationToken)
        {
            if (pack == null) throw new ArgumentNullException("pack");
            if (string.IsNullOrWhiteSpace(officialUrl)) throw new DownloadException("Pack URL is empty.");
            string sourceUrl = MirrorSources.ResolveUrl(officialUrl, mirrorSource);
            Directory.CreateDirectory(DownloadsDirectory);
            string finalPath = CachePath(pack);
            string partialPath = finalPath + ".part";

            if (File.Exists(finalPath))
            {
                FileInfo existing = new FileInfo(finalPath);
                if (existing.Length == pack.Size
                        && HashUtil.FixedTimeEquals(HashUtil.Sha256File(finalPath), pack.Sha256))
                {
                    Report(progress, pack.Id, existing.Length, pack.Size, 0, TimeSpan.Zero, true);
                    return finalPath;
                }
                File.Delete(finalPath);
            }

            EnsureSpace(finalPath, pack.Size, partialPath);
            await System.Threading.Tasks.Task.Run(delegate
            {
                DownloadCore(pack, sourceUrl, finalPath, partialPath, pause, progress, cancellationToken);
            }, cancellationToken).ConfigureAwait(false);
            return finalPath;
        }

        private void DownloadCore(PackManifest pack, string sourceUrl, string finalPath, string partialPath,
                PauseController pause, IProgress<DownloadProgress> progress, CancellationToken cancellationToken)
        {
            Uri source;
            if (!Uri.TryCreate(sourceUrl, UriKind.Absolute, out source))
                throw new DownloadException("Download URL is invalid.");

            long existing = File.Exists(partialPath) ? new FileInfo(partialPath).Length : 0L;
            if (existing > pack.Size)
            {
                File.Delete(partialPath);
                existing = 0L;
            }
            if (existing == pack.Size)
            {
                if (HashUtil.FixedTimeEquals(HashUtil.Sha256File(partialPath), pack.Sha256))
                {
                    File.Move(partialPath, finalPath);
                    Report(progress, pack.Id, existing, pack.Size, 0, TimeSpan.Zero, true);
                    return;
                }
                File.Delete(partialPath);
                existing = 0L;
            }

            Stopwatch stopwatch = Stopwatch.StartNew();
            long sessionBytes = 0L;
            long lastReportedBytes = -1L;
            long lastReportTicks = 0L;
            bool supportsResume = existing > 0;

            try
            {
                if (source.IsFile)
                {
                    DownloadFileSource(pack, source.LocalPath, partialPath, existing, pause,
                            progress, cancellationToken, stopwatch, ref sessionBytes,
                            ref lastReportedBytes, ref lastReportTicks, supportsResume);
                }
                else
                {
                    DownloadHttpSource(pack, source, partialPath, existing, pause,
                            progress, cancellationToken, stopwatch, ref sessionBytes,
                            ref lastReportedBytes, ref lastReportTicks, supportsResume);
                }

                FileInfo completed = new FileInfo(partialPath);
                if (completed.Length != pack.Size)
                    throw new DownloadException("Downloaded size does not match the signed manifest.");
                string actualHash = HashUtil.Sha256File(partialPath);
                if (!HashUtil.FixedTimeEquals(actualHash, pack.Sha256))
                {
                    TryDelete(partialPath);
                    throw new DownloadException("Downloaded SHA-256 does not match the signed manifest.");
                }
                if (File.Exists(finalPath)) File.Delete(finalPath);
                File.Move(partialPath, finalPath);
                Report(progress, pack.Id, pack.Size, pack.Size, 0, TimeSpan.Zero, supportsResume);
            }
            catch (OperationCanceledException)
            {
                logger.Info("Download cancelled; partial data retained for " + pack.Id + ".");
                throw;
            }
            catch
            {
                throw;
            }
        }

        private void DownloadFileSource(PackManifest pack, string localPath, string partialPath,
                long existing, PauseController pause, IProgress<DownloadProgress> progress,
                CancellationToken cancellationToken, Stopwatch stopwatch, ref long sessionBytes,
                ref long lastReportedBytes, ref long lastReportTicks, bool supportsResume)
        {
            if (!File.Exists(localPath))
                throw new DownloadException("Local download source was not found: " + localPath);
            FileInfo sourceInfo = new FileInfo(localPath);
            if (existing > sourceInfo.Length)
            {
                TryDelete(partialPath);
                existing = 0L;
            }
            using (FileStream source = new FileStream(localPath, FileMode.Open, FileAccess.Read,
                    FileShare.Read, 128 * 1024, FileOptions.SequentialScan))
            using (FileStream target = new FileStream(partialPath, FileMode.Append, FileAccess.Write,
                    FileShare.None, 128 * 1024, FileOptions.SequentialScan))
            {
                source.Seek(existing, SeekOrigin.Begin);
                byte[] buffer = new byte[128 * 1024];
                while (true)
                {
                    pause.WaitIfPaused(cancellationToken);
                    cancellationToken.ThrowIfCancellationRequested();
                    int read = source.Read(buffer, 0, buffer.Length);
                    if (read <= 0) break;
                    target.Write(buffer, 0, read);
                    sessionBytes += read;
                    ReportThrottled(progress, pack, existing + sessionBytes, stopwatch.Elapsed, sessionBytes,
                            supportsResume, ref lastReportedBytes, ref lastReportTicks);
                }
                target.Flush(true);
            }
        }

        private void DownloadHttpSource(PackManifest pack, Uri source, string partialPath,
                long existing, PauseController pause, IProgress<DownloadProgress> progress,
                CancellationToken cancellationToken, Stopwatch stopwatch, ref long sessionBytes,
                ref long lastReportedBytes, ref long lastReportTicks, bool supportsResume)
        {
            HttpWebRequest request = CreateRequest(source, existing, cancellationToken);
            using (cancellationToken.Register(delegate { try { request.Abort(); } catch { } }))
            {
                HttpWebResponse response;
                try
                {
                    response = (HttpWebResponse)request.GetResponse();
                }
                catch (WebException error)
                {
                    if (cancellationToken.IsCancellationRequested) cancellationToken.ThrowIfCancellationRequested();
                    HttpWebResponse failed = error.Response as HttpWebResponse;
                    if (failed != null && failed.StatusCode == HttpStatusCode.RequestedRangeNotSatisfiable && existing > 0)
                    {
                        TryDelete(partialPath);
                        throw new DownloadException("Range resume was rejected; retry to start from zero.", error);
                    }
                    throw new DownloadException("Download failed: " + error.Message, error);
                }

                using (response)
                {
                    bool append = existing > 0 && response.StatusCode == HttpStatusCode.PartialContent;
                    if (existing > 0 && !append && response.StatusCode != HttpStatusCode.OK
                            && response.StatusCode != HttpStatusCode.PartialContent)
                    {
                        throw new DownloadException("Server returned unexpected HTTP status " + (int)response.StatusCode + ".");
                    }
                    if (append)
                    {
                        string contentRange = response.Headers["Content-Range"];
                        string expectedPrefix = "bytes " + existing.ToString() + "-";
                        if (string.IsNullOrEmpty(contentRange)
                                || !contentRange.StartsWith(expectedPrefix, StringComparison.OrdinalIgnoreCase))
                        {
                            throw new DownloadException("Server returned an invalid Content-Range for resume.");
                        }
                        supportsResume = true;
                    }
                    else
                    {
                        existing = 0L;
                    }

                    using (Stream input = response.GetResponseStream())
                    using (FileStream output = new FileStream(partialPath, append ? FileMode.Append : FileMode.Create,
                            FileAccess.Write, FileShare.None, 128 * 1024, FileOptions.SequentialScan))
                    {
                        byte[] buffer = new byte[128 * 1024];
                        while (true)
                        {
                            pause.WaitIfPaused(cancellationToken);
                            cancellationToken.ThrowIfCancellationRequested();
                            int read;
                            try
                            {
                                read = input.Read(buffer, 0, buffer.Length);
                            }
                            catch (IOException error)
                            {
                                if (cancellationToken.IsCancellationRequested)
                                    cancellationToken.ThrowIfCancellationRequested();
                                throw new DownloadException("Network stream was interrupted; retry to resume.", error);
                            }
                            catch (WebException error)
                            {
                                if (cancellationToken.IsCancellationRequested)
                                    cancellationToken.ThrowIfCancellationRequested();
                                throw new DownloadException("Network stream was interrupted; retry to resume.", error);
                            }
                            if (read <= 0) break;
                            output.Write(buffer, 0, read);
                            sessionBytes += read;
                            ReportThrottled(progress, pack, existing + sessionBytes, stopwatch.Elapsed,
                                    sessionBytes, supportsResume, ref lastReportedBytes, ref lastReportTicks);
                        }
                        output.Flush(true);
                    }
                }
            }
        }

        private static HttpWebRequest CreateRequest(Uri source, long existing, CancellationToken cancellationToken)
        {
            HttpWebRequest request = (HttpWebRequest)WebRequest.Create(source);
            request.Method = "GET";
            request.AllowAutoRedirect = true;
            request.Timeout = LauncherConstants.DefaultHttpTimeoutMs;
            request.ReadWriteTimeout = LauncherConstants.DefaultHttpTimeoutMs;
            request.UserAgent = "PhiClient-Launcher/" + LauncherConstants.LauncherVersion;
            request.AutomaticDecompression = DecompressionMethods.None;
            if (existing > 0)
            {
                request.AddRange(existing);
            }
            return request;
        }

        private void ReportThrottled(IProgress<DownloadProgress> progress, PackManifest pack,
                long bytesReceived, TimeSpan elapsed, long sessionBytes, bool supportsResume,
                ref long lastReportedBytes, ref long lastReportTicks)
        {
            long ticks = Stopwatch.GetTimestamp();
            if (lastReportedBytes >= 0 && ticks - lastReportTicks < Stopwatch.Frequency / 8)
            {
                return;
            }
            lastReportedBytes = bytesReceived;
            lastReportTicks = ticks;
            double speed = elapsed.TotalSeconds > 0.01 ? sessionBytes / elapsed.TotalSeconds : 0.0;
            TimeSpan eta = speed > 1.0 && pack.Size > bytesReceived
                    ? TimeSpan.FromSeconds((pack.Size - bytesReceived) / speed)
                    : TimeSpan.Zero;
            Report(progress, pack.Id, bytesReceived, pack.Size, speed, eta, supportsResume);
        }

        private static void Report(IProgress<DownloadProgress> progress, string packId, long bytes,
                long total, double speed, TimeSpan eta, bool resume)
        {
            if (progress == null) return;
            progress.Report(new DownloadProgress
            {
                PackId = packId,
                BytesReceived = bytes,
                TotalBytes = total,
                BytesPerSecond = speed,
                Eta = eta,
                SupportsResume = resume
            });
        }

        private void EnsureSpace(string finalPath, long requiredBytes, string partialPath)
        {
            string root = Path.GetPathRoot(Path.GetFullPath(finalPath));
            long free = freeSpaceProvider(root);
            long alreadyDownloaded = File.Exists(partialPath) ? new FileInfo(partialPath).Length : 0L;
            long remaining = Math.Max(0L, requiredBytes - Math.Min(requiredBytes, alreadyDownloaded));
            if (free >= 0 && free < remaining + LauncherConstants.MinimumFreeSpaceReserve)
            {
                throw new DownloadException("Insufficient disk space for " + Path.GetFileName(finalPath) + ".");
            }
        }

        private static long GetFreeSpace(string root)
        {
            try
            {
                return new DriveInfo(root).AvailableFreeSpace;
            }
            catch (ArgumentException) { return -1L; }
            catch (IOException) { return -1L; }
        }

        private static void TryDelete(string path)
        {
            try { if (File.Exists(path)) File.Delete(path); }
            catch (IOException) { }
            catch (UnauthorizedAccessException) { }
        }
    }
}
