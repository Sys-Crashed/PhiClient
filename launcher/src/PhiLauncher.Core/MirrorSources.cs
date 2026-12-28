using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Linq;
using System.Threading;
using System.Threading.Tasks;

namespace PhiLauncher.Core
{
    /// <summary>Defines the supported GitHub transports used by the Launcher.</summary>
    public static class MirrorSources
    {
        public const string GitHubId = "github";
        public const string GhProxyId = "gh-proxy";
        public const string GhProxyV4Id = "gh-proxy-v4";
        public const string GhFastId = "ghfast";

        public const string GhProxyPrefix = "https://gh-proxy.org/";
        public const string GhProxyV4Prefix = "https://v4.gh-proxy.org/";
        public const string GhFastPrefix = "https://ghfast.top/";

        private static readonly string[] CandidateOrder = new string[]
        {
            GitHubId,
            GhProxyId,
            GhProxyV4Id,
            GhFastId
        };

        /// <summary>Gets the concrete sources probed by automatic selection.</summary>
        public static IList<string> CandidateIds
        {
            get { return Array.AsReadOnly(CandidateOrder); }
        }

        /// <summary>Rewrites supported GitHub HTTPS URLs while leaving all other URLs direct.</summary>
        public static string ResolveUrl(string officialUrl, string sourceId)
        {
            if (string.IsNullOrWhiteSpace(officialUrl)) return officialUrl ?? string.Empty;
            string prefix = PrefixFor((sourceId ?? string.Empty).Trim());
            if (prefix.Length == 0 || !UsesGitHubMirror(officialUrl)) return officialUrl;
            return prefix + officialUrl;
        }

        private static string PrefixFor(string sourceId)
        {
            switch (sourceId)
            {
                case GhProxyId: return GhProxyPrefix;
                case GhProxyV4Id: return GhProxyV4Prefix;
                case GhFastId: return GhFastPrefix;
                default: return string.Empty;
            }
        }

        private static bool UsesGitHubMirror(string officialUrl)
        {
            Uri uri;
            if (!Uri.TryCreate(officialUrl, UriKind.Absolute, out uri)) return false;
            if (!string.Equals(uri.Scheme, Uri.UriSchemeHttps, StringComparison.OrdinalIgnoreCase))
                return false;
            return string.Equals(uri.Host, "github.com", StringComparison.OrdinalIgnoreCase)
                    || string.Equals(uri.Host, "raw.githubusercontent.com", StringComparison.OrdinalIgnoreCase);
        }
    }

    /// <summary>Latency observation for one candidate mirror during automatic selection.</summary>
    public sealed class MirrorLatencySample
    {
        public string SourceId { get; set; }
        public bool Succeeded { get; set; }
        public TimeSpan Elapsed { get; set; }
        public string Error { get; set; }
    }

    /// <summary>Result of probing all concrete mirrors and selecting the fastest healthy source.</summary>
    public sealed class MirrorSelectionResult
    {
        public string SelectedSourceId { get; set; }
        public bool UsedFallback { get; set; }
        public IList<MirrorLatencySample> Samples { get; set; }
    }

    /// <summary>Measures signed-feed latency across built-in mirrors and chooses the fastest success.</summary>
    public sealed class MirrorLatencyProbe
    {
        public const int DefaultTimeoutMs = 2500;
        public const int DefaultMaxBytes = 131072;

        private readonly string probeUrl;
        private readonly int timeoutMs;
        private readonly int maxBytes;
        private readonly Func<string, CancellationToken, Task<byte[]>> fetch;

        /// <summary>Creates the production probe against the small signed Launcher feed.</summary>
        public MirrorLatencyProbe()
                : this(FeedEndpoints.OfficialLauncherFeed, DefaultTimeoutMs, DefaultMaxBytes,
                        DefaultFetch)
        {
        }

        /// <summary>Creates a deterministic probe with an injected request implementation.</summary>
        public MirrorLatencyProbe(string probeUrl, int timeoutMs, int maxBytes,
                Func<string, CancellationToken, Task<byte[]>> fetch)
        {
            if (string.IsNullOrWhiteSpace(probeUrl))
                throw new ArgumentException("Probe URL is empty.", "probeUrl");
            if (timeoutMs <= 0) throw new ArgumentOutOfRangeException("timeoutMs");
            if (maxBytes <= 0) throw new ArgumentOutOfRangeException("maxBytes");
            if (fetch == null) throw new ArgumentNullException("fetch");
            this.probeUrl = probeUrl;
            this.timeoutMs = timeoutMs;
            this.maxBytes = maxBytes;
            this.fetch = fetch;
        }

        /// <summary>Probes all concrete mirrors in parallel and returns the lowest-latency success.</summary>
        public async Task<MirrorSelectionResult> SelectFastestAsync(CancellationToken cancellationToken)
        {
            cancellationToken.ThrowIfCancellationRequested();
            IList<string> candidates = MirrorSources.CandidateIds;
            Task<MirrorLatencySample>[] tasks = new Task<MirrorLatencySample>[candidates.Count];
            for (int i = 0; i < candidates.Count; i++)
            {
                string sourceId = candidates[i];
                tasks[i] = ProbeAsync(sourceId, cancellationToken);
            }
            await Task.WhenAll(tasks).ConfigureAwait(false);

            List<MirrorLatencySample> samples = tasks.Select(task => task.Result).ToList();
            MirrorLatencySample winner = samples
                    .Where(sample => sample.Succeeded)
                    .OrderBy(sample => sample.Elapsed)
                    .FirstOrDefault();
            return new MirrorSelectionResult
            {
                SelectedSourceId = winner == null ? MirrorSources.GitHubId : winner.SourceId,
                UsedFallback = winner == null,
                Samples = samples
            };
        }

        private async Task<MirrorLatencySample> ProbeAsync(string sourceId,
                CancellationToken outerCancellation)
        {
            using (CancellationTokenSource timeout = CancellationTokenSource.CreateLinkedTokenSource(
                    outerCancellation))
            {
                timeout.CancelAfter(timeoutMs);
                Stopwatch watch = Stopwatch.StartNew();
                try
                {
                    string url = MirrorSources.ResolveUrl(probeUrl, sourceId);
                    byte[] data = await fetch(url, timeout.Token).ConfigureAwait(false);
                    watch.Stop();
                    if (data != null && data.Length > maxBytes)
                        return Failed(sourceId, watch.Elapsed, "Mirror returned an oversized probe response.");
                    if (!LooksLikeJson(data)) return Failed(sourceId, watch.Elapsed,
                            "Mirror returned a non-JSON probe response.");
                    return new MirrorLatencySample
                    {
                        SourceId = sourceId,
                        Succeeded = true,
                        Elapsed = watch.Elapsed,
                        Error = string.Empty
                    };
                }
                catch (OperationCanceledException)
                {
                    if (outerCancellation.IsCancellationRequested) throw;
                    watch.Stop();
                    return Failed(sourceId, watch.Elapsed, "Latency probe timed out.");
                }
                catch (Exception error)
                {
                    watch.Stop();
                    return Failed(sourceId, watch.Elapsed, error.Message);
                }
            }
        }

        private static MirrorLatencySample Failed(string sourceId, TimeSpan elapsed, string error)
        {
            return new MirrorLatencySample
            {
                SourceId = sourceId,
                Succeeded = false,
                Elapsed = elapsed,
                Error = error ?? string.Empty
            };
        }

        private static bool LooksLikeJson(byte[] data)
        {
            if (data == null || data.Length == 0) return false;
            int index = 0;
            if (data.Length >= 3 && data[0] == 0xEF && data[1] == 0xBB && data[2] == 0xBF)
                index = 3;
            while (index < data.Length && (data[index] == (byte)' ' || data[index] == (byte)'\t'
                    || data[index] == (byte)'\r' || data[index] == (byte)'\n'))
            {
                index++;
            }
            return index < data.Length && data[index] == (byte)'{';
        }

        private static Task<byte[]> DefaultFetch(string url, CancellationToken cancellationToken)
        {
            return BoundedWebReader.ReadAllBytesAsync(url, DefaultTimeoutMs, DefaultMaxBytes,
                    cancellationToken);
        }
    }
}
