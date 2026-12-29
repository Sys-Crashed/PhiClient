using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using PhiLauncher.Core;

namespace PhiLauncher.Core.Tests
{
    /// <summary>Feed, signature, cache, schema, and settings persistence regression checks.</summary>
    public static class FeedAndSettingsTests
    {
        public static void Register(TestSuite suite)
        {
            suite.Run("semantic versions order stable and pre-release builds", delegate
            {
                TestSuite.True(PhiVersion.Parse("0.5.1").CompareTo(PhiVersion.Parse("0.5.0")) > 0,
                        "patch versions must sort numerically");
                TestSuite.True(PhiVersion.Parse("0.10.0").CompareTo(PhiVersion.Parse("0.9.9")) > 0,
                        "minor versions must sort numerically");
                TestSuite.True(PhiVersion.Parse("1.0.0").CompareTo(PhiVersion.Parse("1.0.0-beta")) > 0,
                        "stable builds must sort after pre-release builds");
                PhiVersion parsed;
                TestSuite.True(PhiVersion.TryParse("v0.5.1", out parsed) && parsed.ToString() == "0.5.1",
                        "leading v must parse");
                TestSuite.False(PhiVersion.TryParse("0.5", out parsed) && parsed.Patch != 0,
                        "two-part semantic version defaults patch to zero");
                TestSuite.False(PhiVersion.TryParse("bad", out parsed), "invalid version must fail");
            });

            suite.Run("signed client feed round-trips and rejects tampering", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("feed-roundtrip"))
                {
                    string served = Path.Combine(temp.Root, "served");
                    Directory.CreateDirectory(served);
                    ClientFeed feed = suite.CreateFeed("0.5.2", "https://example.invalid/feed/", "Improved zoom.");
                    PackManifest pack = suite.AddPack(feed, served, "client-0-5-2", "0.5.2", "minecraft",
                            new Dictionary<string, byte[]> { { "PhiClient.jar", Encoding.UTF8.GetBytes("jar") } });
                    feed.Classpath.Add(new ClasspathEntry { PackId = pack.Id, Path = "PhiClient.jar" });
                    feed.Signature = FeedSigner.SignClient(feed, suite.TestPrivateKeyXml);
                    string json = FeedCodec.ClientToJson(feed);
                    ClientFeed parsed = FeedCodec.ParseClient(Encoding.UTF8.GetBytes(json),
                            suite.TestPublicKeyXml, true);
                    TestSuite.Equal("0.5.2", parsed.ClientVersion, "client version must round-trip");
                    TestSuite.Equal("Improved zoom.", parsed.ReleaseNotes["en_US"], "release notes must round-trip");
                    TestSuite.Equal(pack.Sha256, parsed.Packs[0].Sha256, "pack hash must round-trip");

                    feed.ReleaseNotes["en_US"] = "Tampered.";
                    TestSuite.Throws<FeedVerificationException>(
                            delegate { FeedSigner.VerifyClient(feed, suite.TestPublicKeyXml); },
                            "modified release notes must break the signature");
                    TestSuite.Throws<FeedVerificationException>(
                            delegate
                            {
                                FeedCodec.ParseClient(Encoding.UTF8.GetBytes(FeedCodec.ClientToJson(feed)),
                                        suite.TestPublicKeyXml, true);
                            },
                            "tampered serialized feed must be rejected");
                }
            });

            suite.Run("signed launcher feed validates version and executable metadata", delegate
            {
                LauncherFeed feed = new LauncherFeed
                {
                    SchemaVersion = 1,
                    Channel = "stable",
                    LauncherVersion = "0.2.0",
                    MinimumVersion = "0.1.0",
                    PublishedAt = "2026-12-27T12:00:00Z",
                    DownloadUrl = "https://example.invalid/PhiLauncher.exe",
                    Size = 123456,
                    Sha256 = new string('a', 64),
                    ReleaseNotes = new Dictionary<string, string>
                    {
                        { "en_US", "Launcher update." },
                        { "zh_CN", "启动器更新。" },
                        { "ja_JP", "ランチャー更新。" }
                    }
                };
                feed.Signature = FeedSigner.SignLauncher(feed, suite.TestPrivateKeyXml);
                LauncherFeed parsed = FeedCodec.ParseLauncher(
                        Encoding.UTF8.GetBytes(FeedCodec.LauncherToJson(feed)),
                        suite.TestPublicKeyXml, true);
                TestSuite.Equal("0.2.0", parsed.LauncherVersion, "launcher version must round-trip");
                TestSuite.Equal(123456L, parsed.Size, "launcher size must round-trip");
                feed.Size = 1;
                TestSuite.Throws<FeedVerificationException>(
                        delegate { FeedSigner.VerifyLauncher(feed, suite.TestPublicKeyXml); },
                        "launcher size tampering must be rejected");
            });

            suite.Run("client feed schema rejects unsafe and unsupported documents", delegate
            {
                client_feed_rejects_bad_schema(suite);
                client_feed_rejects_bad_paths(suite);
                TestSuite.Throws<FormatException>(
                        delegate { MiniJson.Parse("{\"schemaVersion\":1,\"schemaVersion\":1}"); },
                        "duplicate JSON keys must be rejected");
                TestSuite.Throws<FormatException>(
                        delegate { MiniJson.Parse("{\"value\":1} trailing"); },
                        "trailing JSON content must be rejected");
                TestSuite.Throws<FormatException>(
                        delegate { MiniJson.Parse(new byte[] { 0xC3, 0x28 }); },
                        "invalid UTF-8 must be rejected");
            });

            suite.Run("client feed client caches verified offline content", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    using (TempWorkspace temp = suite.CreateWorkspace("feed-cache"))
                    {
                        string served = Path.Combine(temp.Root, "served");
                        Directory.CreateDirectory(served);
                        ClientFeed feed = suite.CreateFeed("0.5.1", "https://example.invalid/", "Cached release.");
                        PackManifest pack = suite.AddPack(feed, served, "client-cache", "0.5.1", "minecraft",
                                new Dictionary<string, byte[]> { { "PhiClient.jar", Encoding.UTF8.GetBytes("cache") } });
                        feed.Classpath.Add(new ClasspathEntry { PackId = pack.Id, Path = "PhiClient.jar" });
                        feed.Signature = FeedSigner.SignClient(feed, suite.TestPrivateKeyXml);
                        string feedFile = Path.Combine(temp.Root, "client-stable.json");
                        File.WriteAllText(feedFile, FeedCodec.ClientToJson(feed), new UTF8Encoding(false));
                        ClientFeedClient client = new ClientFeedClient(temp.Paths, temp.Logger,
                                new Uri(feedFile).AbsoluteUri, suite.TestPublicKeyXml);
                        ClientFeed first = await client.GetAsync(CancellationToken.None);
                        TestSuite.Equal("0.5.1", first.ClientVersion, "live feed must load");
                        TestSuite.False(client.LastResultUsedCache, "first read must use the network/file feed");

                        File.Delete(feedFile);
                        ClientFeed cached = await client.GetAsync(CancellationToken.None);
                        TestSuite.Equal("0.5.1", cached.ClientVersion, "offline cache must retain the verified feed");
                        TestSuite.True(client.LastResultUsedCache, "offline read must identify cache use");
                    }
                });
            });

            suite.Run("feed document reader enforces byte limits", delegate
            {
                byte[] payload = new byte[256];
                using (LoopbackHttpServer server = new LoopbackHttpServer(payload))
                {
                    TestSuite.Throws<FeedFetchException>(
                            delegate { BoundedWebReader.ReadAllBytes(server.Url, 5000, 128, CancellationToken.None); },
                            "oversized feed response must be rejected");
                }
                using (TempWorkspace temp = suite.CreateWorkspace("feed-cancel"))
                {
                    LauncherCoordinator coordinator = new LauncherCoordinator(new LauncherStartupOptions
                    {
                        ExecutablePath = Path.Combine(temp.Root, "app", "PhiLauncher.exe"),
                        ForcePortable = true,
                        ClientFeedUrl = "file:///missing-client-feed.json",
                        LauncherFeedUrl = "file:///missing-launcher-feed.json"
                    });
                    UpdateStateMachine machine = new UpdateStateMachine();
                    CancellationTokenSource cancellation = new CancellationTokenSource();
                    cancellation.Cancel();
                    TestSuite.Throws<OperationCanceledException>(
                            delegate
                            {
                                coordinator.CheckUpdatesAsync(machine, cancellation.Token)
                                        .GetAwaiter().GetResult();
                            },
                            "cancelled feed check must propagate OperationCanceledException");
                    TestSuite.True(machine.Snapshot.State != UpdateState.Failed,
                            "cancelled feed check must not become a verification failure");
                    cancellation.Dispose();
                }
            });

            suite.Run("built-in mirrors resolve GitHub URLs and keep other sources direct", delegate
            {
                TestSuite.SequenceEqual(new string[]
                        {
                            MirrorSources.GitHubId,
                            MirrorSources.GhProxyId,
                            MirrorSources.GhProxyV4Id,
                            MirrorSources.GhFastId
                        }, MirrorSources.CandidateIds, "automatic probe candidate order");
                TestSuite.False(MirrorSources.CandidateIds.Contains("jsdelivr",
                        StringComparer.Ordinal),
                        "temporarily removed jsDelivr must not remain a candidate");

                string asset = "https://github.com/Sys-Crashed/PhiClient/releases/download/v1/client.zip";
                string feed = FeedEndpoints.OfficialClientFeed;
                TestSuite.Equal(asset, MirrorSources.ResolveUrl(asset, "jsdelivr"),
                        "removed sources must leave URLs direct");
                TestSuite.Equal(asset, MirrorSources.ResolveUrl(asset, MirrorSources.GitHubId),
                        "GitHub direct must preserve release assets");
                TestSuite.Equal(feed, MirrorSources.ResolveUrl(feed, MirrorSources.GitHubId),
                        "GitHub direct must preserve raw feeds");
                TestSuite.Equal("https://gh-proxy.org/" + asset,
                        MirrorSources.ResolveUrl(asset, MirrorSources.GhProxyId),
                        "gh-proxy release prefix");
                TestSuite.Equal("https://gh-proxy.org/" + feed,
                        MirrorSources.ResolveUrl(feed, MirrorSources.GhProxyId),
                        "gh-proxy raw prefix");
                TestSuite.Equal("https://v4.gh-proxy.org/" + asset,
                        MirrorSources.ResolveUrl(asset, MirrorSources.GhProxyV4Id),
                        "gh-proxy v4 release prefix");
                TestSuite.Equal("https://v4.gh-proxy.org/" + feed,
                        MirrorSources.ResolveUrl(feed, MirrorSources.GhProxyV4Id),
                        "gh-proxy v4 raw prefix");
                TestSuite.Equal("https://ghfast.top/" + asset,
                        MirrorSources.ResolveUrl(asset, MirrorSources.GhFastId),
                        "ghfast release prefix");
                TestSuite.Equal("https://ghfast.top/" + feed,
                        MirrorSources.ResolveUrl(feed, MirrorSources.GhFastId),
                        "ghfast raw prefix");
                TestSuite.Equal("https://example.invalid/file.zip",
                        MirrorSources.ResolveUrl("https://example.invalid/file.zip", MirrorSources.GhFastId),
                        "non-GitHub sources must remain direct");
                string local = new Uri(Path.Combine(Path.GetTempPath(), "client.zip")).AbsoluteUri;
                TestSuite.Equal(local, MirrorSources.ResolveUrl(local, MirrorSources.GhProxyV4Id),
                        "local file sources must remain direct");

                LauncherStartupOptions options = new LauncherStartupOptions();
                TestSuite.Equal(string.Empty, options.ClientFeedUrl,
                        "default client feed must be resolved dynamically");
                TestSuite.Equal(string.Empty, options.LauncherFeedUrl,
                        "default launcher feed must be resolved dynamically");
            });

            suite.Run("automatic mirror probe selects the lowest latency healthy source", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    string probeUrl = "https://raw.githubusercontent.com/Sys-Crashed/PhiClient/launcher-feed/launcher/stable.json";
                    MirrorLatencyProbe probe = new MirrorLatencyProbe(probeUrl, 1000, 1024,
                            delegate(string url, CancellationToken token)
                            {
                                string source = MirrorSources.CandidateIds.First(id =>
                                        MirrorSources.ResolveUrl(probeUrl, id) == url);
                                if (source == MirrorSources.GitHubId)
                                    throw new InvalidOperationException("direct source failed");
                                int delay = source == MirrorSources.GhFastId ? 10
                                        : source == MirrorSources.GhProxyV4Id ? 60 : 30;
                                return Task.Delay(delay, token).ContinueWith(delegate
                                {
                                    return Encoding.UTF8.GetBytes("{\"probe\":true}");
                                }, token);
                            });
                    MirrorSelectionResult result = await probe.SelectFastestAsync(CancellationToken.None);
                    TestSuite.Equal(MirrorSources.GhFastId, result.SelectedSourceId,
                            "fastest successful source must win");
                    TestSuite.False(result.UsedFallback, "healthy candidate must not use fallback");
                    TestSuite.Equal(4, result.Samples.Count, "probe must measure every concrete source");

                    MirrorLatencyProbe failing = new MirrorLatencyProbe(probeUrl, 1000, 1024,
                            delegate(string url, CancellationToken token)
                            {
                                throw new InvalidOperationException("unreachable");
                            });
                    MirrorSelectionResult fallback = await failing.SelectFastestAsync(CancellationToken.None);
                    TestSuite.Equal(MirrorSources.GitHubId, fallback.SelectedSourceId,
                            "all-failed probe must fall back to GitHub direct");
                    TestSuite.True(fallback.UsedFallback, "all-failed probe must report fallback");
                });
            });

            suite.Run("automatic mirror resolution is cached for the Launcher process", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    using (TempWorkspace temp = suite.CreateWorkspace("mirror-resolution"))
                    {
                        int probeCalls = 0;
                        string probeUrl = "https://raw.githubusercontent.com/Sys-Crashed/PhiClient/launcher-feed/launcher/stable.json";
                        MirrorLatencyProbe probe = new MirrorLatencyProbe(probeUrl, 1000, 1024,
                                delegate(string url, CancellationToken token)
                                {
                                    Interlocked.Increment(ref probeCalls);
                                    if (url == MirrorSources.ResolveUrl(probeUrl, MirrorSources.GhFastId))
                                    {
                                        return Task.Delay(5, token).ContinueWith(delegate
                                        {
                                            return Encoding.UTF8.GetBytes("{\"winner\":\"ghfast\"}");
                                        }, token);
                                    }
                                    throw new InvalidOperationException("slow probe");
                                });
                        LauncherCoordinator coordinator = new LauncherCoordinator(new LauncherStartupOptions
                        {
                            ExecutablePath = Path.Combine(temp.Root, "app", "PhiLauncher.exe"),
                            ForcePortable = true
                        }, new SystemClock(), probe);
                        TestSuite.Equal(MirrorSources.GitHubId, coordinator.EffectiveMirrorSourceId,
                                "unresolved automatic route must report the direct fallback");
                        string first = await coordinator.EnsureMirrorSourceResolvedAsync(CancellationToken.None);
                        TestSuite.Equal(MirrorSources.GhFastId, first, "automatic result must be used");
                        TestSuite.Equal(MirrorSources.GhFastId, coordinator.ResolvedAutomaticMirrorId,
                                "resolved auto source must be exposed");
                        TestSuite.Equal(MirrorSources.GhFastId, coordinator.EffectiveMirrorSourceId,
                                "resolved source must become effective");
                        TestSuite.Equal(4, probeCalls, "one automatic pass probes four concrete sources");

                        string second = await coordinator.EnsureMirrorSourceResolvedAsync(CancellationToken.None);
                        TestSuite.Equal(MirrorSources.GhFastId, second,
                                "resolved route must remain stable for the process");
                        TestSuite.Equal(4, probeCalls, "cached route must not probe again");

                        coordinator.ReloadSettings();
                        TestSuite.Equal(string.Empty, coordinator.ResolvedAutomaticMirrorId,
                                "settings reload must clear the runtime route");
                        string third = await coordinator.EnsureMirrorSourceResolvedAsync(CancellationToken.None);
                        TestSuite.Equal(MirrorSources.GhFastId, third,
                                "reloaded runtime must probe automatically again");
                        TestSuite.Equal(8, probeCalls, "second automatic pass must probe four sources");
                    }
                });
            });

            suite.Run("launcher updates are checked before Minecraft client feeds", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    using (TempWorkspace temp = suite.CreateWorkspace("launcher-priority"))
                    {
                        string launcherFeedPath = Path.Combine(temp.Root, "launcher-update.json");
                        LauncherFeed launcherFeed = new LauncherFeed
                        {
                            SchemaVersion = 1,
                            Channel = "stable",
                            LauncherVersion = "0.1.3",
                            MinimumVersion = "0.1.0",
                            PublishedAt = "2026-12-29T12:00:00Z",
                            DownloadUrl = "https://example.invalid/PhiLauncher.exe",
                            Size = 1024,
                            Sha256 = new string('a', 64),
                            ReleaseNotes = new Dictionary<string, string>
                            {
                                { "en_US", "Launcher update." },
                                { "zh_CN", "Launcher update." },
                                { "ja_JP", "Launcher update." }
                            }
                        };
                        launcherFeed.Signature = FeedSigner.SignLauncher(launcherFeed,
                                suite.TestPrivateKeyXml);
                        File.WriteAllText(launcherFeedPath, FeedCodec.LauncherToJson(launcherFeed),
                                new UTF8Encoding(false));
                        MirrorLatencyProbe probe = new MirrorLatencyProbe(
                                FeedEndpoints.OfficialLauncherFeed, 1000, 1024,
                                delegate(string url, CancellationToken token)
                                {
                                    return Task.FromResult(Encoding.UTF8.GetBytes("{}"));
                                });
                        LauncherCoordinator coordinator = new LauncherCoordinator(new LauncherStartupOptions
                        {
                            ExecutablePath = Path.Combine(temp.Root, "app", "PhiLauncher.exe"),
                            ForcePortable = true,
                            PublicKeyXml = suite.TestPublicKeyXml,
                            LauncherFeedUrl = new Uri(launcherFeedPath).AbsoluteUri,
                            ClientFeedUrl = "file:///missing-client-feed.json"
                        }, new SystemClock(), probe);
                        UpdateStateMachine machine = new UpdateStateMachine();
                        UpdateCheckResult priority = await coordinator.CheckUpdatesAsync(machine,
                                CancellationToken.None);
                        TestSuite.True(priority.LauncherUpdate != null
                                && priority.LauncherUpdate.UpdateAvailable,
                                "newer Launcher feed must win before the Client feed is requested");
                        TestSuite.True(priority.ClientFeed == null,
                                "Minecraft Client feed must not be checked when Launcher updates first");
                        TestSuite.False(priority.Offline,
                                "missing client feed must not block a pending Launcher update");
                        TestSuite.Equal(UpdateState.NotInstalled, machine.Snapshot.State,
                                "Launcher-first short circuit must leave the update machine usable");

                        string clientFeedPath = Path.Combine(temp.Root, "client-current.json");
                        string served = Path.Combine(temp.Root, "served");
                        Directory.CreateDirectory(served);
                        ClientFeed clientFeed = suite.CreateFeed("0.5.2", "https://example.invalid/",
                                "Current client.");
                        PackManifest pack = suite.AddPack(clientFeed, served, "client-priority", "0.5.2",
                                "minecraft",
                                new Dictionary<string, byte[]> { { "PhiClient.jar", Encoding.UTF8.GetBytes("jar") } });
                        clientFeed.Classpath.Add(new ClasspathEntry { PackId = pack.Id, Path = "PhiClient.jar" });
                        clientFeed.Signature = FeedSigner.SignClient(clientFeed, suite.TestPrivateKeyXml);
                        File.WriteAllText(clientFeedPath, FeedCodec.ClientToJson(clientFeed),
                                new UTF8Encoding(false));
                        LauncherCoordinator fallback = new LauncherCoordinator(new LauncherStartupOptions
                        {
                            ExecutablePath = Path.Combine(temp.Root, "app2", "PhiLauncher.exe"),
                            ForcePortable = true,
                            PublicKeyXml = suite.TestPublicKeyXml,
                            LauncherFeedUrl = new Uri(Path.Combine(temp.Root, "missing-launcher.json")).AbsoluteUri,
                            ClientFeedUrl = new Uri(clientFeedPath).AbsoluteUri
                        }, new SystemClock(), probe);
                        UpdateCheckResult client = await fallback.CheckUpdatesAsync(new UpdateStateMachine(),
                                CancellationToken.None);
                        TestSuite.True(!string.IsNullOrEmpty(client.LauncherFeedError),
                                "Launcher feed failure must be recorded");
                        TestSuite.True(client.ClientFeed != null && client.ClientFeed.ClientVersion == "0.5.2",
                                "Minecraft checks must continue when no Launcher update is available");
                    }
                });
            });

            suite.Run("feed clients resolve a changing mirror provider on every request", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    using (TempWorkspace temp = suite.CreateWorkspace("feed-dynamic"))
                    {
                        string served = Path.Combine(temp.Root, "served");
                        Directory.CreateDirectory(served);
                        string firstFile = Path.Combine(temp.Root, "first.json");
                        string secondFile = Path.Combine(temp.Root, "second.json");
                        foreach (KeyValuePair<string, string> item in new Dictionary<string, string>
                                {
                                    { firstFile, "0.5.1" },
                                    { secondFile, "0.5.2" }
                                })
                        {
                            ClientFeed feed = suite.CreateFeed(item.Value, "https://example.invalid/",
                                    "Dynamic feed.");
                            PackManifest pack = suite.AddPack(feed, served, "client-" + item.Value,
                                    item.Value, "minecraft",
                                    new Dictionary<string, byte[]> { { "PhiClient.jar", Encoding.UTF8.GetBytes("jar") } });
                            feed.Classpath.Add(new ClasspathEntry { PackId = pack.Id, Path = "PhiClient.jar" });
                            feed.Signature = FeedSigner.SignClient(feed, suite.TestPrivateKeyXml);
                            File.WriteAllText(item.Key, FeedCodec.ClientToJson(feed), new UTF8Encoding(false));
                        }
                        string current = new Uri(firstFile).AbsoluteUri;
                        ClientFeedClient client = new ClientFeedClient(temp.Paths, temp.Logger,
                                delegate { return current; }, suite.TestPublicKeyXml);
                        ClientFeed first = await client.GetAsync(CancellationToken.None);
                        TestSuite.Equal("0.5.1", first.ClientVersion, "first dynamic feed version");
                        current = new Uri(secondFile).AbsoluteUri;
                        ClientFeed second = await client.GetAsync(CancellationToken.None);
                        TestSuite.Equal("0.5.2", second.ClientVersion,
                                "provider changes must take effect without rebuilding the client");
                    }
                });
            });

            suite.Run("production feed public key is valid and synchronized", delegate
            {
                string keyFile = Path.Combine(suite.RepositoryRoot, "launcher", "keys", "feed-public.xml");
                TestSuite.True(File.Exists(keyFile), "launcher public key file must exist");
                string onDisk = File.ReadAllText(keyFile).Trim();
                TestSuite.Equal(FeedPublicKey.ProductionXml.Trim(), onDisk,
                        "embedded key and published key file must stay synchronized");
                using (RSACryptoServiceProvider rsa = new RSACryptoServiceProvider())
                {
                    rsa.PersistKeyInCsp = false;
                    rsa.FromXmlString(onDisk);
                    TestSuite.True(rsa.KeySize >= 2048, "feed signing key must be at least 2048 bits");
                }
            });

            suite.Run("signed feed fixtures and schema files are present", delegate
            {
                string fixtures = Path.Combine(suite.RepositoryRoot, "launcher", "tests", "Fixtures");
                string schema = Path.Combine(suite.RepositoryRoot, "launcher", "schema");
                string[] required = new string[]
                {
                    Path.Combine(schema, "client-feed.schema.json"),
                    Path.Combine(schema, "launcher-feed.schema.json"),
                    Path.Combine(schema, "active.schema.json"),
                    Path.Combine(schema, "settings.schema.json"),
                    Path.Combine(fixtures, "client-stable.json"),
                    Path.Combine(fixtures, "launcher-stable.json"),
                    Path.Combine(fixtures, "settings-valid.json")
                };
                foreach (string file in required) TestSuite.True(File.Exists(file), "Missing contract file: " + file);
                ClientFeed client = FeedCodec.ParseClient(File.ReadAllBytes(Path.Combine(fixtures, "client-stable.json")),
                        FeedPublicKey.ProductionXml, true);
                TestSuite.True(client.Packs.Count >= 1, "fixture client feed must contain packs");
                LauncherFeed launcher = FeedCodec.ParseLauncher(
                        File.ReadAllBytes(Path.Combine(fixtures, "launcher-stable.json")),
                        FeedPublicKey.ProductionXml, true);
                TestSuite.True(PhiVersion.Parse(launcher.LauncherVersion).CompareTo(
                        PhiVersion.Parse(LauncherConstants.LauncherVersion)) >= 0,
                        "fixture launcher version must be valid");
                LauncherSettings settings = SettingsCodec.FromJson(
                        File.ReadAllBytes(Path.Combine(fixtures, "settings-valid.json")), null);
                TestSuite.Equal(2, settings.SchemaVersion, "settings fixture schema version");
                string settingsSchema = File.ReadAllText(Path.Combine(schema, "settings.schema.json"), Encoding.UTF8);
                TestSuite.False(settingsSchema.Contains("mirrorTemplate")
                        || settingsSchema.Contains("mirrorSource"),
                        "settings schema must not persist mirror routing");
            });

            suite.Run("settings defaults and atomic persistence", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("settings-save"))
                {
                    SettingsStore store = new SettingsStore(temp.Paths, temp.Logger);
                    LauncherSettings defaults = store.Load();
                    TestSuite.Equal(2, defaults.SchemaVersion, "settings schema version");
                    TestSuite.Equal(2, defaults.MemoryGb, "default memory must be 2 GB");
                    TestSuite.Equal("bundled", defaults.JavaMode, "default Java mode");
                    TestSuite.Equal(false, defaults.DebugConsole, "debug console default");
                    TestSuite.Equal("light", defaults.Theme, "theme default");
                    TestSuite.Equal("zh_CN", defaults.Language, "language default");
                    TestSuite.Equal("ask", defaults.AutoDownload, "automatic download default");
                    TestSuite.True(defaults.CheckOnStartup, "startup checks default on");
                    TestSuite.True(defaults.AutoUpdate, "automatic update defaults to enabled");

                    defaults.MemoryGb = 6;
                    defaults.DebugConsole = true;
                    defaults.Theme = "dark";
                    defaults.Language = "ja_JP";
                    defaults.AutoUpdate = false;
                    defaults.LocalReleaseDirectory = @"C:\Legacy\PhiClient";
                    store.Save(defaults);
                    TestSuite.True(File.Exists(temp.Paths.SettingsFile), "settings file must be written");
                    TestSuite.False(Directory.GetFiles(temp.Paths.Root, "launcher.json.*.tmp").Any(),
                            "atomic save must not leave a temporary sibling");
                    LauncherSettings reloaded = new SettingsStore(temp.Paths, temp.Logger).Load();
                    TestSuite.Equal(6, reloaded.MemoryGb, "memory must reload");
                    TestSuite.Equal(true, reloaded.DebugConsole, "debug flag must reload");
                    TestSuite.Equal("dark", reloaded.Theme, "theme must reload");
                    TestSuite.Equal("ja_JP", reloaded.Language, "language must reload");
                    TestSuite.Equal(false, reloaded.AutoUpdate, "auto-update flag must reload");
                    TestSuite.Equal(@"C:\Legacy\PhiClient", reloaded.LocalReleaseDirectory,
                            "legacy release path must reload");
                    string savedJson = File.ReadAllText(temp.Paths.SettingsFile, Encoding.UTF8);
                    TestSuite.False(savedJson.Contains("mirrorTemplate")
                            || savedJson.Contains("mirrorSource"),
                            "mirror routing must remain runtime-only");
                    LauncherSettings restored = store.RestoreDefaults();
                    TestSuite.Equal(2, restored.MemoryGb, "restore defaults must reset memory");
                }
            });

            suite.Run("settings migrate schema-zero and recover corrupt files", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("settings-recover"))
                {
                    List<string> warnings = new List<string>();
                    LauncherSettings migrated = SettingsCodec.FromJson(
                            Encoding.UTF8.GetBytes("{\"memoryGb\":4,\"theme\":\"dark\"}"),
                            delegate(string warning) { warnings.Add(warning); });
                    TestSuite.Equal(4, migrated.MemoryGb, "schema-zero values must migrate");
                    TestSuite.Equal(2, migrated.SchemaVersion, "schema-zero must migrate to schema 2");
                    TestSuite.True(warnings.Count > 0, "migration must emit a warning");
                    LauncherSettings arbitraryMemory = SettingsCodec.FromJson(
                            Encoding.UTF8.GetBytes("{\"schemaVersion\":1,\"memoryGb\":5,"
                                    + "\"mirrorTemplate\":\"https://mirror.example/{file}\"}"), null);
                    TestSuite.Equal(5, arbitraryMemory.MemoryGb,
                            "memory slider must accept every integer from 1 to 16 GB");
                    string migratedJson = SettingsCodec.ToJson(arbitraryMemory);
                    TestSuite.False(migratedJson.Contains("mirrorTemplate")
                            || migratedJson.Contains("mirrorSource"),
                            "migrated schema 2 output must discard mirror routing settings");

                    File.WriteAllText(temp.Paths.SettingsFile, "{not valid json", new UTF8Encoding(false));
                    SettingsStore store = new SettingsStore(temp.Paths, temp.Logger);
                    LauncherSettings loaded = store.Load();
                    TestSuite.True(store.RecoveredFromCorruption, "corrupt settings must be reported");
                    TestSuite.True(File.Exists(store.CorruptBackupPath), "corrupt settings must be backed up");
                    TestSuite.Equal(2, loaded.MemoryGb, "corrupt settings must fall back to defaults");
                    TestSuite.Throws<FormatException>(
                            delegate { SettingsCodec.FromJson(Encoding.UTF8.GetBytes("{\"schemaVersion\":99}"), null); },
                            "future settings schema must not be silently accepted");
                }
            });

            suite.Run("invalid settings fields fall back independently", delegate
            {
                List<string> warnings = new List<string>();
                string json = "{"
                        + "\"schemaVersion\":2,\"language\":\"fr_FR\",\"theme\":\"neon\",\"memoryGb\":99,"
                        + "\"javaMode\":\"remote\",\"gpuPreference\":\"always\",\"autoDownload\":\"later\","
                        + "\"updateChannel\":\"nightly\"}";
                LauncherSettings parsed = SettingsCodec.FromJson(Encoding.UTF8.GetBytes(json),
                        delegate(string warning) { warnings.Add(warning); });
                TestSuite.Equal("zh_CN", parsed.Language, "invalid language fallback");
                TestSuite.Equal("light", parsed.Theme, "invalid theme fallback");
                TestSuite.Equal(2, parsed.MemoryGb, "invalid memory fallback");
                TestSuite.Equal("bundled", parsed.JavaMode, "invalid Java mode fallback");
                TestSuite.Equal("undecided", parsed.GpuPreference, "invalid GPU state fallback");
                TestSuite.Equal("ask", parsed.AutoDownload, "invalid auto-download fallback");
                TestSuite.Equal("stable", parsed.UpdateChannel, "invalid channel fallback");
                TestSuite.True(warnings.Count >= 7, "every invalid field should emit a warning");
            });

            suite.Run("settings save failure preserves previous file and reports error", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("settings-blocked"))
                {
                    SettingsStore store = new SettingsStore(temp.Paths, temp.Logger);
                    LauncherSettings settings = store.Load();
                    settings.MemoryGb = 4;
                    store.Save(settings);
                    byte[] original = File.ReadAllBytes(temp.Paths.SettingsFile);
                    File.Move(temp.Paths.SettingsFile, temp.Paths.SettingsFile + ".saved");
                    Directory.CreateDirectory(temp.Paths.SettingsFile);
                    settings.MemoryGb = 8;
                    string error;
                    TestSuite.False(store.TrySave(settings, out error),
                            "blocked settings path must return a save failure");
                    TestSuite.True(!string.IsNullOrEmpty(error), "save failure must be reported");
                    TestSuite.True(Directory.Exists(temp.Paths.SettingsFile),
                            "failed save must not replace the blocked path");
                    TestSuite.SequenceEqual(original, File.ReadAllBytes(temp.Paths.SettingsFile + ".saved"),
                            "previous settings bytes must remain intact");
                }
            });

            suite.Run("launcher paths prefer portable storage and fall back to local app data", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("paths"))
                {
                    LauncherPaths portable = LauncherPaths.Resolve(temp.Root, Path.Combine(temp.Root, "local"), false);
                    TestSuite.True(portable.IsPortable, "writable executable directory should use portable data");
                    string blockingFile = Path.Combine(temp.Root, "blocked-executable");
                    File.WriteAllText(blockingFile, "file");
                    LauncherPaths fallback = LauncherPaths.Resolve(blockingFile, Path.Combine(temp.Root, "local"), false);
                    TestSuite.False(fallback.IsPortable, "unwritable portable directory must fall back");
                    TestSuite.Equal(Path.Combine(temp.Root, "local", "PhiClient"), fallback.Root,
                            "fallback root must live under local app data");
                }
            });
        }

        private static void client_feed_rejects_bad_schema(TestSuite suite)
        {
            using (TempWorkspace temp = suite.CreateWorkspace("bad-schema"))
            {
                string served = Path.Combine(temp.Root, "served");
                Directory.CreateDirectory(served);
                ClientFeed feed = suite.CreateFeed("0.5.1", "file:///served/", "notes");
                PackManifest pack = suite.AddPack(feed, served, "client", "0.5.1", "minecraft",
                        new Dictionary<string, byte[]> { { "PhiClient.jar", Encoding.UTF8.GetBytes("x") } });
                feed.Classpath.Add(new ClasspathEntry { PackId = pack.Id, Path = "PhiClient.jar" });
                feed.MinimumLauncherVersion = "9.0.0";
                feed.Signature = FeedSigner.SignClient(feed, suite.TestPrivateKeyXml);
                TestSuite.Throws<FormatException>(
                        delegate { FeedCodec.ParseClient(Encoding.UTF8.GetBytes(FeedCodec.ClientToJson(feed)),
                                suite.TestPublicKeyXml, true); },
                        "minimum launcher version above current must be rejected");
                feed.MinimumLauncherVersion = "0.1.0";
                feed.SchemaVersion = 2;
                TestSuite.Throws<FormatException>(
                        delegate { FeedCodec.ValidateClient(feed); }, "unknown schema must be rejected");
            }
        }

        private static void client_feed_rejects_bad_paths(TestSuite suite)
        {
            using (TempWorkspace temp = suite.CreateWorkspace("bad-paths"))
            {
                string served = Path.Combine(temp.Root, "served");
                Directory.CreateDirectory(served);
                ClientFeed feed = suite.CreateFeed("0.5.1", "file:///served/", "notes");
                PackManifest pack = suite.AddPack(feed, served, "client-path", "0.5.1", "minecraft",
                        new Dictionary<string, byte[]> { { "PhiClient.jar", Encoding.UTF8.GetBytes("x") } });
                feed.Classpath.Add(new ClasspathEntry { PackId = pack.Id, Path = "PhiClient.jar" });
                pack.Files[0].Path = "../PhiClient.jar";
                feed.Signature = FeedSigner.SignClient(feed, suite.TestPrivateKeyXml);
                TestSuite.Throws<FormatException>(
                        delegate { FeedCodec.ParseClient(Encoding.UTF8.GetBytes(FeedCodec.ClientToJson(feed)),
                                suite.TestPublicKeyXml, true); },
                        "path traversal in manifest files must be rejected");
            }
        }
    }
}
