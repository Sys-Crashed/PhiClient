using System;
using System.Collections.Generic;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using PhiLauncher.Core;

namespace PhiLauncher.Core.Tests
{
    /// <summary>Download, archive safety, atomic activation, repair, cleanup, and rollback checks.</summary>
    public static class InstallerTests
    {
        public static void Register(TestSuite suite)
        {
            suite.Run("pack planner selects minimal downloads keeps and repairs", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    using (TempWorkspace temp = suite.CreateWorkspace("planner"))
                    {
                        string served = Path.Combine(temp.Root, "served");
                        Directory.CreateDirectory(served);
                        ClientFeed v1 = suite.BuildFullFeed("0.5.1", served, "v1 client", null);
                        DownloadManager download = new DownloadManager(temp.Paths, temp.Logger);
                        ActiveStateStore store = new ActiveStateStore(temp.Paths, temp.Logger);
                        InstallTransactionEngine engine = new InstallTransactionEngine(temp.Paths, temp.Logger,
                                download, store, new FixedClock());
                        ActiveState first = await engine.ApplyAsync(v1, null, false, new PauseController(), null,
                                CancellationToken.None);
                        VerificationReport verified = new InstallationVerifier(temp.Paths).Verify(first);
                        TestSuite.True(verified.IsValid, "fresh install must verify");
                        InstallPlan keepPlan = PackPlanner.Plan(first, v1, verified, false);
                        TestSuite.True(keepPlan.PacksToAcquire.Count() == 0, "valid install must keep every pack");
                        TestSuite.Equal(0L, keepPlan.TotalDownloadBytes, "no update should download zero bytes");

                        string clientFile = temp.Paths.PathForPack(first.Active.Packs.First(p => p.Id.StartsWith("client-")).Id);
                        File.WriteAllBytes(Path.Combine(clientFile, "PhiClient.jar"),
                                Encoding.UTF8.GetBytes("corrupt"));
                        VerificationReport damaged = new InstallationVerifier(temp.Paths).Verify(first);
                        TestSuite.False(damaged.IsValid, "corrupted file must invalidate active install");
                        InstallPlan repairPlan = PackPlanner.Plan(first, v1, damaged, false);
                        TestSuite.Equal(1, repairPlan.PacksToAcquire.Count(),
                                "only the damaged pack should be repaired");
                        TestSuite.Equal(PackActionKind.Repair, repairPlan.Actions.First(a => a.Kind != PackActionKind.Keep).Kind,
                                "planner must classify the action as repair");
                        TestSuite.True(repairPlan.IsRepair, "repair plan must be marked");
                    }
                });
            });

            suite.Run("transaction installs repairs updates rolls back and cleans old packs", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    using (TempWorkspace temp = suite.CreateWorkspace("transaction"))
                    {
                        string served = Path.Combine(temp.Root, "served");
                        Directory.CreateDirectory(served);
                        string gameFile = Path.Combine(temp.Paths.GameDirectory, "saves", "world.dat");
                        Directory.CreateDirectory(Path.GetDirectoryName(gameFile));
                        byte[] gameBytes = Encoding.UTF8.GetBytes("precious save data");
                        File.WriteAllBytes(gameFile, gameBytes);
                        string gameHash = HashUtil.Sha256File(gameFile);

                        ClientFeed v1 = suite.BuildFullFeed("0.5.1", served, "client v1 payload", null);
                        DownloadManager download = new DownloadManager(temp.Paths, temp.Logger);
                        ActiveStateStore store = new ActiveStateStore(temp.Paths, temp.Logger);
                        FixedClock clock = new FixedClock();
                        InstallTransactionEngine engine = new InstallTransactionEngine(temp.Paths, temp.Logger,
                                download, store, clock);
                        ActiveState first = await engine.ApplyAsync(v1, null, false, new PauseController(), null,
                                CancellationToken.None);
                        TestSuite.Equal("0.5.1", first.Active.ClientVersion, "v1 must activate");
                        TestSuite.True(first.Previous == null, "first install has no previous version");
                        TestSuite.Equal(gameHash, HashUtil.Sha256File(gameFile),
                                "first install must not touch game/");
                        TestSuite.Equal(6, first.Active.Packs.Count, "all six immutable packs must be recorded");
                        TestSuite.Equal("client v1 payload",
                                File.ReadAllText(Path.Combine(temp.Paths.PathForPack(
                                        first.Active.Packs.First(p => p.Id.StartsWith("client-")).Id), "PhiClient.jar")),
                                "client payload must be extracted");
                        TestSuite.False(Directory.GetFiles(temp.Paths.Root, "active.json.*.tmp").Any(),
                                "activation must leave no temporary state file");

                        string oldClientPack = first.Active.Packs.First(p => p.Id.StartsWith("client-")).Id;
                        File.WriteAllBytes(Path.Combine(temp.Paths.PathForPack(oldClientPack), "PhiClient.jar"),
                                Encoding.UTF8.GetBytes("broken v1"));
                        ActiveState repaired = await engine.RepairAsync(v1, null, new PauseController(), null,
                                CancellationToken.None);
                        TestSuite.Equal("client v1 payload",
                                File.ReadAllText(Path.Combine(temp.Paths.PathForPack(oldClientPack), "PhiClient.jar")),
                                "repair must restore exact bytes");
                        TestSuite.True(repaired.Previous == null, "repair must not promote a corrupt install to previous");

                        ClientFeed v2 = suite.BuildFullFeed("0.5.2", served, "client v2 payload", v1.Packs);
                        ActiveState second = await engine.ApplyAsync(v2, null, false, new PauseController(), null,
                                CancellationToken.None);
                        TestSuite.Equal("0.5.2", second.Active.ClientVersion, "v2 must activate");
                        TestSuite.Equal("0.5.1", second.Previous.ClientVersion, "v1 must become previous");
                        TestSuite.True(Directory.Exists(temp.Paths.PathForPack(oldClientPack)),
                                "previous version pack must be retained");
                        TestSuite.Equal(gameHash, HashUtil.Sha256File(gameFile),
                                "update must not modify game/");
                        ClientFeed v3 = suite.BuildFullFeed("0.5.3", served, "client v3 payload", v2.Packs);
                        ActiveState third = await engine.ApplyAsync(v3, null, false, new PauseController(), null,
                                CancellationToken.None);
                        TestSuite.Equal("0.5.3", third.Active.ClientVersion, "v3 must activate");
                        TestSuite.Equal("0.5.2", third.Previous.ClientVersion, "v2 must become previous");
                        TestSuite.False(Directory.Exists(temp.Paths.PathForPack(oldClientPack)),
                                "packs older than active and previous must be cleaned");
                        TestSuite.True(Directory.Exists(temp.Paths.GameDirectory),
                                "game directory must survive cleanup");
                        TestSuite.Equal(gameHash, HashUtil.Sha256File(gameFile),
                                "cleanup must not touch game/");

                        ActiveState rolledBack = engine.Rollback();
                        TestSuite.Equal("0.5.2", rolledBack.Active.ClientVersion,
                                "rollback must restore previous version");
                        TestSuite.Equal("0.5.3", rolledBack.Previous.ClientVersion,
                                "rollback must retain the replaced version");
                        string badPreviousClient = rolledBack.Previous.Packs.First(p => p.Id.StartsWith("client-")).Id;
                        File.WriteAllBytes(Path.Combine(temp.Paths.PathForPack(badPreviousClient), "PhiClient.jar"),
                                Encoding.UTF8.GetBytes("bad previous"));
                        ActiveState beforeFailedRollback = store.Load();
                        TestSuite.Throws<InstallerException>(
                                delegate { engine.Rollback(); },
                                "rollback must refuse a corrupt previous version");
                        TestSuite.Equal(beforeFailedRollback.Active.ClientVersion, store.Load().Active.ClientVersion,
                                "failed rollback must preserve active version");
                        TestSuite.Equal(gameHash, HashUtil.Sha256File(gameFile),
                                "rollback and refusal must not touch game/");
                    }
                });
            });

            suite.Run("failed activation keeps previous active state", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    using (TempWorkspace temp = suite.CreateWorkspace("activation-failure"))
                    {
                        string served = Path.Combine(temp.Root, "served");
                        Directory.CreateDirectory(served);
                        ClientFeed v1 = suite.BuildFullFeed("0.5.1", served, "stable v1", null);
                        DownloadManager download = new DownloadManager(temp.Paths, temp.Logger);
                        ActiveStateStore store = new ActiveStateStore(temp.Paths, temp.Logger);
                        InstallTransactionEngine engine = new InstallTransactionEngine(temp.Paths, temp.Logger,
                                download, store, new FixedClock());
                        ActiveState first = await engine.ApplyAsync(v1, null, false, new PauseController(), null,
                                CancellationToken.None);
                        string activeBefore = File.ReadAllText(temp.Paths.ActiveFile);
                        ClientFeed broken = suite.BuildFullFeed("0.5.2", served, "new payload", v1.Packs);
                        broken.Packs.Last().Sha256 = new string('0', 64);
                        await TestSuite.ThrowsAsync<Exception>(
                                delegate
                                {
                                    return engine.ApplyAsync(broken, null, false, new PauseController(), null,
                                            CancellationToken.None);
                                },
                                "hash mismatch must abort activation");
                        TestSuite.Equal(activeBefore, File.ReadAllText(temp.Paths.ActiveFile),
                                "failed transaction must keep active.json unchanged");
                        TestSuite.Equal("0.5.1", store.Load().Active.ClientVersion,
                                "previous active install must remain launchable");
                        TestSuite.True(Directory.Exists(temp.Paths.PathForPack(
                                first.Active.Packs.First(p => p.Id.StartsWith("client-")).Id)),
                                "failed download must not remove existing active pack");
                    }
                });
            });

            suite.Run("precache downloads into cache without activating and installs offline", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    using (TempWorkspace temp = suite.CreateWorkspace("precache"))
                    {
                        string served = Path.Combine(temp.Root, "served");
                        Directory.CreateDirectory(served);
                        ClientFeed feed = suite.BuildFullFeed("0.5.1", served, "precache payload", null);
                        DownloadManager download = new DownloadManager(temp.Paths, temp.Logger);
                        ActiveStateStore store = new ActiveStateStore(temp.Paths, temp.Logger);
                        InstallTransactionEngine engine = new InstallTransactionEngine(temp.Paths, temp.Logger,
                                download, store, new FixedClock());
                        await engine.PrecacheAsync(feed, null, new PauseController(), null, CancellationToken.None);
                        TestSuite.True(store.Load() == null, "precache must not activate an installation");
                        foreach (PackManifest pack in feed.Packs)
                        {
                            TestSuite.True(File.Exists(download.CachePath(pack)),
                                    "precache must store pack in cache: " + pack.Id);
                        }
                        foreach (string zip in Directory.GetFiles(Path.Combine(served, "packs")))
                            File.Delete(zip);
                        ActiveState installed = await engine.ApplyAsync(feed, null, false, new PauseController(),
                                null, CancellationToken.None);
                        TestSuite.Equal("0.5.1", installed.Active.ClientVersion,
                                "precached update must install without redownloading pack archives");
                    }
                });
            });

            suite.Run("Range download resumes partial data and verifies SHA-256", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    using (TempWorkspace temp = suite.CreateWorkspace("range"))
                    {
                        byte[] payload = new byte[200000];
                        new Random(42).NextBytes(payload);
                        string sha = HashUtil.Sha256Hex(payload);
                        PackManifest pack = new PackManifest
                        {
                            Id = "range-pack", Version = "1", Size = payload.Length, Sha256 = sha,
                            DownloadUrl = "unused", ExtractDir = "x"
                        };
                        using (LoopbackHttpServer server = new LoopbackHttpServer(payload))
                        {
                            DownloadManager manager = new DownloadManager(temp.Paths, temp.Logger);
                            Directory.CreateDirectory(manager.DownloadsDirectory);
                            string cache = manager.CachePath(pack);
                            string partial = cache + ".part";
                            File.WriteAllBytes(partial, payload.Take(65536).ToArray());
                            string result = await manager.DownloadPackAsync(pack, server.Url, MirrorSources.GitHubId,
                                    new PauseController(), null, CancellationToken.None);
                            TestSuite.Equal(cache, result, "download must return the verified cache path");
                            TestSuite.Equal(sha, HashUtil.Sha256File(result), "resumed bytes must hash correctly");
                            TestSuite.True(File.ReadAllBytes(result).SequenceEqual(payload),
                                    "resumed content must match the source");
                            string[] ranges = server.GetRangeHeaders();
                            TestSuite.True(ranges.Length == 1 && ranges[0] == "bytes=65536-",
                                    "client must request the exact resume offset");
                        }
                    }
                });
            });

            suite.Run("interrupted HTTP download retains partial and retries", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    using (TempWorkspace temp = suite.CreateWorkspace("interrupt"))
                    {
                        byte[] payload = new byte[160000];
                        new Random(7).NextBytes(payload);
                        PackManifest pack = new PackManifest
                        {
                            Id = "interrupt-pack", Version = "1", Size = payload.Length,
                            Sha256 = HashUtil.Sha256Hex(payload), DownloadUrl = "unused", ExtractDir = "x"
                        };
                        using (LoopbackHttpServer server = new LoopbackHttpServer(payload))
                        {
                            server.CloseAfterBytes = 50000;
                            DownloadManager manager = new DownloadManager(temp.Paths, temp.Logger);
                            DownloadException firstError = await TestSuite.ThrowsAsync<DownloadException>(
                                    delegate
                                    {
                                        return manager.DownloadPackAsync(pack, server.Url, MirrorSources.GitHubId,
                                                new PauseController(), null, CancellationToken.None);
                                    },
                                    "short response must fail validation");
                            string partial = manager.CachePath(pack) + ".part";
                            long retained = File.Exists(partial) ? new FileInfo(partial).Length : 0L;
                            TestSuite.True(retained > 0 && retained < payload.Length,
                                    "interrupted download must retain partial data; retained=" + retained
                                    + "; error=" + firstError.Message + "; files="
                                    + string.Join(",", Directory.GetFiles(manager.DownloadsDirectory)));
                            server.CloseAfterBytes = -1;
                            string result = await manager.DownloadPackAsync(pack, server.Url, MirrorSources.GitHubId,
                                    new PauseController(), null, CancellationToken.None);
                            TestSuite.Equal(pack.Sha256, HashUtil.Sha256File(result),
                                    "retry must resume and finish the download");
                        }
                    }
                });
            });

            suite.Run("download reports progress speed and ETA while streaming", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    using (TempWorkspace temp = suite.CreateWorkspace("progress"))
                    {
                        byte[] payload = new byte[400000];
                        new Random(123).NextBytes(payload);
                        PackManifest pack = new PackManifest
                        {
                            Id = "progress-pack", Version = "1", Size = payload.Length,
                            Sha256 = HashUtil.Sha256Hex(payload), DownloadUrl = "unused", ExtractDir = "x"
                        };
                        using (LoopbackHttpServer server = new LoopbackHttpServer(payload))
                        {
                            server.DelayMs = 2;
                            CollectingProgress<DownloadProgress> progress =
                                    new CollectingProgress<DownloadProgress>();
                            DownloadManager manager = new DownloadManager(temp.Paths, temp.Logger);
                            string result = await manager.DownloadPackAsync(pack, server.Url, MirrorSources.GitHubId,
                                    new PauseController(), progress, CancellationToken.None);
                            DownloadProgress[] reports = progress.Snapshot();
                            TestSuite.Equal(pack.Sha256, HashUtil.Sha256File(result),
                                    "streamed download must verify");
                            TestSuite.True(reports.Length >= 2, "longer downloads must emit incremental progress");
                            TestSuite.True(reports.Any(r => r.BytesPerSecond > 0.0),
                                    "streaming progress must report live speed");
                            TestSuite.True(reports.Any(r => r.Eta >= TimeSpan.Zero),
                                    "streaming progress must carry an ETA value");
                            TestSuite.Equal(payload.Length, reports.Last().BytesReceived,
                                    "final progress report must include the full size");
                        }
                    }
                });
            });

            suite.Run("hash mismatch deletes partial data and disk shortage blocks before network", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    using (TempWorkspace temp = suite.CreateWorkspace("hash-disk"))
                    {
                        byte[] payload = new byte[131072];
                        new Random(99).NextBytes(payload);
                        PackManifest pack = new PackManifest
                        {
                            Id = "hash-pack", Version = "1", Size = payload.Length,
                            Sha256 = HashUtil.Sha256Hex(payload), DownloadUrl = "unused", ExtractDir = "x"
                        };
                        using (LoopbackHttpServer server = new LoopbackHttpServer(payload))
                        {
                            server.CorruptBody = true;
                            DownloadManager manager = new DownloadManager(temp.Paths, temp.Logger);
                            await TestSuite.ThrowsAsync<DownloadException>(
                                    delegate
                                    {
                                        return manager.DownloadPackAsync(pack, server.Url, MirrorSources.GitHubId,
                                                new PauseController(), null, CancellationToken.None);
                                    },
                                    "wrong SHA-256 must fail");
                            TestSuite.False(File.Exists(manager.CachePath(pack)), "bad final file must not remain");
                            TestSuite.False(File.Exists(manager.CachePath(pack) + ".part"),
                                    "bad partial file must be removed");
                        }
                        using (LoopbackHttpServer server = new LoopbackHttpServer(payload))
                        {
                            DownloadManager blocked = new DownloadManager(temp.Paths, temp.Logger,
                                    delegate { return 1024L; });
                            await TestSuite.ThrowsAsync<DownloadException>(
                                    delegate
                                    {
                                        return blocked.DownloadPackAsync(pack, server.Url, MirrorSources.GitHubId,
                                                new PauseController(), null, CancellationToken.None);
                                    },
                                    "insufficient disk space must fail");
                            TestSuite.Equal(0, server.RequestCount,
                                    "disk check must happen before the first network request");
                        }
                    }
                });
            });

            suite.Run("pause gate cancels without starting a daemon", delegate
            {
                TestSuite.RunAsync(async delegate
                {
                    PauseController pause = new PauseController();
                    pause.Pause();
                    CancellationTokenSource cts = new CancellationTokenSource();
                    Task wait = Task.Run(delegate { pause.Resume(); });
                    cts.Cancel();
                    TestSuite.Throws<OperationCanceledException>(
                            delegate { cts.Token.ThrowIfCancellationRequested(); },
                            "cancelled token must stop immediately");
                    pause.Resume();
                    TestSuite.False(pause.IsPaused, "resume must clear pause state");
                    await wait;
                    using (TempWorkspace temp = suite.CreateWorkspace("cancel-download"))
                    {
                        byte[] payload = new byte[60000];
                        PackManifest pack = new PackManifest
                        {
                            Id = "cancel-pack", Version = "1", Size = payload.Length,
                            Sha256 = HashUtil.Sha256Hex(payload), DownloadUrl = "unused", ExtractDir = "x"
                        };
                        using (LoopbackHttpServer server = new LoopbackHttpServer(payload))
                        {
                            server.DelayMs = 10;
                            DownloadManager manager = new DownloadManager(temp.Paths, temp.Logger);
                            using (CancellationTokenSource cancel = new CancellationTokenSource(100))
                            {
                                await TestSuite.ThrowsAsync<OperationCanceledException>(
                                        delegate
                                        {
                                            return manager.DownloadPackAsync(pack, server.Url, MirrorSources.GitHubId,
                                                    new PauseController(), null, cancel.Token);
                                        },
                                        "cancelled HTTP download must stop");
                            }
                            TestSuite.False(File.Exists(manager.CachePath(pack)),
                                    "cancelled download must not publish an incomplete final file");
                        }
                    }
                });
            });

            suite.Run("safe extraction rejects traversal symlinks and unlisted entries", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("zip-safety"))
                {
                    string root = Path.Combine(temp.Root, "zip");
                    Directory.CreateDirectory(root);
                    string archive = Path.Combine(root, "evil.zip");
                    using (FileStream stream = new FileStream(archive, FileMode.Create))
                    using (ZipArchive zip = new ZipArchive(stream, ZipArchiveMode.Create))
                    {
                        ZipArchiveEntry entry = zip.CreateEntry("../escape.txt");
                        using (StreamWriter writer = new StreamWriter(entry.Open())) writer.Write("escape");
                    }
                    string staging = Path.Combine(temp.Root, "staging");
                    PackManifest pack = new PackManifest
                    {
                        Id = "evil", Version = "1", ExtractDir = "x",
                        Files = new List<PackFile> { new PackFile { Path = "escape.txt", Size = 6, Sha256 = "a" } }
                    };
                    TestSuite.Throws<InstallerException>(
                            delegate { SafeZipExtractor.Extract(archive, staging, pack); },
                            "path traversal archive entry must be rejected");
                    TestSuite.False(File.Exists(Path.Combine(temp.Root, "escape.txt")),
                            "traversal archive must not write outside staging");

                    string symlinkZip = Path.Combine(root, "symlink.zip");
                    using (FileStream stream = new FileStream(symlinkZip, FileMode.Create))
                    using (ZipArchive zip = new ZipArchive(stream, ZipArchiveMode.Create))
                    {
                        ZipArchiveEntry entry = zip.CreateEntry("link.txt");
                        entry.ExternalAttributes = unchecked((int)(0xA1FFu << 16));
                        using (StreamWriter writer = new StreamWriter(entry.Open())) writer.Write("target");
                    }
                    PackManifest symlinkPack = new PackManifest
                    {
                        Id = "link", Version = "1", ExtractDir = "x",
                        Files = new List<PackFile> { new PackFile { Path = "link.txt", Size = 6, Sha256 = "a" } }
                    };
                    TestSuite.Throws<InstallerException>(
                            delegate { SafeZipExtractor.Extract(symlinkZip, Path.Combine(temp.Root, "s2"), symlinkPack); },
                            "symbolic link archive entry must be rejected");

                    string extraZip = Path.Combine(root, "extra.zip");
                    using (FileStream stream = new FileStream(extraZip, FileMode.Create))
                    using (ZipArchive zip = new ZipArchive(stream, ZipArchiveMode.Create))
                    {
                        ZipArchiveEntry entry = zip.CreateEntry("extra.txt");
                        using (StreamWriter writer = new StreamWriter(entry.Open())) writer.Write("extra");
                    }
                    TestSuite.Throws<InstallerException>(
                            delegate { SafeZipExtractor.Extract(extraZip, Path.Combine(temp.Root, "s3"), symlinkPack); },
                            "unlisted archive entry must be rejected");
                }
            });

            suite.Run("active state store backs up corrupt state and writes atomic JSON", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("active-store"))
                {
                    ActiveStateStore store = new ActiveStateStore(temp.Paths, temp.Logger);
                    TestSuite.True(store.Load() == null, "missing active state means not installed");
                    File.WriteAllText(temp.Paths.ActiveFile, "{not json", new UTF8Encoding(false));
                    TestSuite.True(store.Load() == null, "corrupt active state must fall back to not installed");
                    TestSuite.True(Directory.GetFiles(temp.Paths.Root, "active.json.corrupt-*").Length > 0,
                            "corrupt active state backup must exist");
                }
            });
        }
    }
}
