using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;
using System.Threading.Tasks;
using PhiLauncher.Core;

namespace PhiLauncher.Core.Tests
{
    /// <summary>Windows platform services, launch contract, state machine, localization, and layout checks.</summary>
    public static class PlatformAndLayoutTests
    {
        public static void Register(TestSuite suite)
        {
            suite.Run("GPU preference merge preserves unknown registry fields", delegate
            {
                string merged = GpuPreferenceData.Merge("AutoHDREnable=1;Vendor=AMD;GpuPreference=1;Other=a=b", 2);
                TestSuite.Equal("AutoHDREnable=1;Vendor=AMD;Other=a=b;GpuPreference=2;", merged,
                        "unknown fields and equals signs must be preserved");
                TestSuite.Equal("GpuPreference=2;", GpuPreferenceData.Merge(string.Empty, 2),
                        "empty preference must produce only GpuPreference");
                FakeGpuStore store = new FakeGpuStore
                {
                    Value = "AutoHDREnable=1;KeepMe=yes;GpuPreference=0;"
                };
                GpuPreferenceService service = new GpuPreferenceService(store);
                service.EnableHighPerformance(@"C:\Java\bin\javaw.exe");
                TestSuite.Equal("AutoHDREnable=1;KeepMe=yes;GpuPreference=2;", store.Value,
                        "service must merge and write high-performance preference");
                TestSuite.True(store.LastPath.EndsWith(@"\Java\bin\javaw.exe", StringComparison.OrdinalIgnoreCase),
                        "registry value name must be the full executable path");
            });

            suite.Run("Java 8 detection rejects modern runtimes and selects console mode", delegate
            {
                TestSuite.True(JavaLocator.IsJava8VersionText("java version \"1.8.0_472\""),
                        "Java 8 version output must be accepted");
                TestSuite.True(JavaLocator.IsJava8VersionText("openjdk version \"1.8.0_392\""),
                        "OpenJDK 8 output must be accepted");
                TestSuite.False(JavaLocator.IsJava8VersionText("openjdk version \"17.0.9\""),
                        "Java 17 must be rejected");
                TestSuite.False(JavaLocator.IsJava8VersionText("java version \"11.0.2\""),
                        "Java 11 must be rejected");

                using (TempWorkspace temp = suite.CreateWorkspace("java-mode"))
                {
                    string bin = Path.Combine(temp.Root, "jdk", "bin");
                    Directory.CreateDirectory(bin);
                    File.WriteAllText(Path.Combine(bin, "java.exe"), "placeholder");
                    File.WriteAllText(Path.Combine(bin, "javaw.exe"), "placeholder");
                    string java = Path.Combine(bin, "java.exe");
                    TestSuite.Equal(Path.GetFullPath(java), Path.GetFullPath(JavaLocator.ChooseExecutable(java, true)),
                            "debug mode must choose java.exe");
                    TestSuite.Equal(Path.GetFullPath(Path.Combine(bin, "javaw.exe")),
                            Path.GetFullPath(JavaLocator.ChooseExecutable(java, false)),
                            "normal mode must choose javaw.exe when available");

                    LauncherSettings settings = SettingsCodec.CreateDefaults();
                    settings.JavaMode = "custom";
                    settings.CustomJavaPath = java;
                    JavaLocator locator = new JavaLocator(temp.Paths, temp.Logger,
                            delegate(string candidate)
                            {
                                return new JavaProbeResult
                                {
                                    ExecutablePath = candidate,
                                    IsUsable = candidate.EndsWith("java.exe", StringComparison.OrdinalIgnoreCase),
                                    IsJava8 = candidate.EndsWith("java.exe", StringComparison.OrdinalIgnoreCase),
                                    VersionText = "java version \"1.8.0_472\""
                                };
                            });
                    JavaProbeResult result = locator.Resolve(settings, false, null);
                    TestSuite.True(result.IsUsable && result.IsJava8, "custom Java 8 must resolve");
                    TestSuite.True(result.ExecutablePath.EndsWith("javaw.exe", StringComparison.OrdinalIgnoreCase),
                            "normal custom Java must resolve to javaw.exe");
                }
            });

            suite.Run("launch specification matches start.bat contract exactly", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("launch-contract"))
                {
                    string release = Path.Combine(temp.Root, "release");
                    Directory.CreateDirectory(Path.Combine(release, "libraries"));
                    Directory.CreateDirectory(Path.Combine(release, "minecraft"));
                    Directory.CreateDirectory(Path.Combine(release, "natives"));
                    Directory.CreateDirectory(Path.Combine(release, "assets"));
                    File.WriteAllText(Path.Combine(release, "libraries", "z.jar"), "z");
                    File.WriteAllText(Path.Combine(release, "libraries", "a.jar"), "a");
                    File.WriteAllText(Path.Combine(release, "libraries", "b.jar"), "b");
                    File.WriteAllText(Path.Combine(release, "minecraft", "1.8.9.jar"), "mc");
                    File.WriteAllText(Path.Combine(release, "minecraft", "PhiClient.jar"), "phi");
                    string java = Path.Combine(release, "java.exe");
                    File.WriteAllText(java, "placeholder");
                    LauncherSettings settings = SettingsCodec.CreateDefaults();
                    settings.MemoryGb = 4;
                    string game = Path.Combine(release, "game");
                    LaunchSpec spec = LaunchSpecBuilder.BuildForReleaseDirectory(release, settings, game, java,
                            Path.Combine(temp.Root, "client.log"));
                    string libraries = Path.Combine(release, "libraries");
                    string expectedCp = string.Join(";", new string[]
                    {
                        Path.Combine(libraries, "a.jar"),
                        Path.Combine(libraries, "b.jar"),
                        Path.Combine(libraries, "z.jar"),
                        Path.Combine(release, "minecraft", "1.8.9.jar"),
                        Path.Combine(release, "minecraft", "PhiClient.jar")
                    });
                    TestSuite.Equal(expectedCp, spec.ClasspathArgument,
                            "classpath order must be sorted libraries then Minecraft then PhiClient");
                    string[] expectedPrefix = new string[]
                    {
                        "-Xms4G", "-Xmx4G", "-XX:+DisableExplicitGC",
                        "-Djava.library.path=" + Path.Combine(release, "natives"),
                        "-cp", expectedCp, "net.minecraft.launchwrapper.Launch",
                        "--accessToken", "0", "--version", "1.8.9",
                        "--username", "PhiClient User", "--uuid", "0",
                        "--gameDir", Path.GetFullPath(game),
                        "--assetsDir", Path.Combine(release, "assets"),
                        "--assetIndex", "1.8",
                        "--tweakClass", "org.dpdns.syscrashed.phiclient.injection.mixin.PhiTweaker"
                    };
                    TestSuite.SequenceEqual(expectedPrefix, spec.Arguments,
                            "launch arguments must match the manual release contract");
                    foreach (string forbidden in new string[]
                    {
                        "AggressiveOpts", "UseFastAccessorMethods", "OptimizeStringConcat",
                        "Xverify:none", "TrustAllCerts"
                    })
                    {
                        TestSuite.False(spec.Arguments.Any(a => a.IndexOf(forbidden, StringComparison.OrdinalIgnoreCase) >= 0),
                                "forbidden JVM flag must not return: " + forbidden);
                    }

                    string startBat = File.ReadAllText(Path.Combine(suite.RepositoryRoot, "launcher", "start.bat"));
                    foreach (string token in new string[]
                    {
                        "-Xmx%MEMORY%G", "-Xms%MEMORY%G", "-XX:+DisableExplicitGC",
                        "-Djava.library.path=", "--accessToken", "--version", "--username",
                        "--uuid", "--gameDir", "--assetsDir", "--assetIndex 1.8", "--tweakClass",
                        "net.minecraft.launchwrapper.Launch", "PhiClient User", "1.8.9"
                    })
                    {
                        TestSuite.True(startBat.IndexOf(token, StringComparison.OrdinalIgnoreCase) >= 0,
                                "start.bat baseline token changed or missing: " + token);
                    }
                }
            });

            suite.Run("active-pack launch specification uses manifest classpath order", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("active-launch"))
                {
                    string libId = "libraries-test";
                    string baseId = "base-test";
                    string clientId = "client-test";
                    string nativesId = LauncherConstants.NativesPackId;
                    string assetsId = LauncherConstants.AssetsPackId;
                    string[] ids = new string[] { libId, baseId, clientId, nativesId, assetsId };
                    foreach (string id in ids)
                    {
                        string dir = temp.Paths.PathForPack(id);
                        Directory.CreateDirectory(dir);
                        if (id == libId)
                        {
                            File.WriteAllText(Path.Combine(dir, "a.jar"), "a");
                            File.WriteAllText(Path.Combine(dir, "b.jar"), "b");
                        }
                        else if (id == baseId) File.WriteAllText(Path.Combine(dir, "1.8.9.jar"), "mc");
                        else if (id == clientId) File.WriteAllText(Path.Combine(dir, "PhiClient.jar"), "phi");
                    }
                    ActiveInstall install = new ActiveInstall
                    {
                        ClientVersion = "0.5.1",
                        GameVersion = "1.8.9",
                        Packs = ids.Select(id => new PackManifest { Id = id, Version = "1", ExtractDir = "x" }).ToList(),
                        Classpath = new List<ClasspathEntry>
                        {
                            new ClasspathEntry { PackId = libId, Path = "a.jar" },
                            new ClasspathEntry { PackId = libId, Path = "b.jar" },
                            new ClasspathEntry { PackId = baseId, Path = "1.8.9.jar" },
                            new ClasspathEntry { PackId = clientId, Path = "PhiClient.jar" }
                        }
                    };
                    LauncherSettings settings = SettingsCodec.CreateDefaults();
                    string game = Path.Combine(temp.Root, "game");
                    string java = Path.Combine(temp.Root, "java.exe");
                    LaunchSpec spec = LaunchSpecBuilder.BuildForActive(install, temp.Paths, settings, game, java,
                            Path.Combine(temp.Root, "client.log"));
                    string expected = string.Join(";", new string[]
                    {
                        Path.Combine(temp.Paths.PathForPack(libId), "a.jar"),
                        Path.Combine(temp.Paths.PathForPack(libId), "b.jar"),
                        Path.Combine(temp.Paths.PathForPack(baseId), "1.8.9.jar"),
                        Path.Combine(temp.Paths.PathForPack(clientId), "PhiClient.jar")
                    });
                    TestSuite.Equal(expected, spec.ClasspathArgument,
                            "active pack launch must use explicit manifest classpath order");
                    TestSuite.True(spec.Arguments.Contains("-Djava.library.path=" + temp.Paths.PathForPack(nativesId)),
                            "natives path must come from the immutable natives pack");
                    TestSuite.True(spec.Arguments.Contains(Path.Combine(temp.Paths.PathForPack(assetsId))),
                            "assets directory must come from the immutable assets pack");
                }
            });

            suite.Run("legacy importer adopts or copies without touching source game data", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("legacy-import"))
                {
                    string release = CreateReleaseLayout(Path.Combine(temp.Root, "legacy-release"));
                    string sourceGame = Path.Combine(release, "game");
                    Directory.CreateDirectory(Path.Combine(sourceGame, "saves", "World"));
                    Directory.CreateDirectory(Path.Combine(sourceGame, "PhiClient"));
                    string save = Path.Combine(sourceGame, "saves", "World", "level.dat");
                    File.WriteAllBytes(save, Encoding.UTF8.GetBytes("source save"));
                    string sourceHash = HashUtil.Sha256File(save);
                    File.WriteAllBytes(Path.Combine(sourceGame, "PhiClient", "settings.properties"),
                            Encoding.UTF8.GetBytes("theme=dark"));

                    LegacyInstallInfo info = LegacyInstallImporter.Analyze(release);
                    TestSuite.True(info.IsValid, "complete legacy release must be recognized");
                    TestSuite.Equal(sourceGame, info.GameDirectory, "legacy game directory must be detected");

                    LegacyImportResult adopt = LegacyInstallImporter.ImportGameData(info, "ignored", false);
                    TestSuite.False(adopt.CopiedGameData, "adopt mode must not copy");
                    TestSuite.Equal(info.GameDirectory, adopt.GameDirectory, "adopt mode must point at source game/");
                    TestSuite.Equal(sourceHash, HashUtil.Sha256File(save), "adopt mode must not touch source");

                    string target = Path.Combine(temp.Root, "imported-game");
                    Directory.CreateDirectory(Path.Combine(target, "saves", "World"));
                    string conflict = Path.Combine(target, "saves", "World", "level.dat");
                    File.WriteAllBytes(conflict, Encoding.UTF8.GetBytes("existing target"));
                    string targetHash = HashUtil.Sha256File(conflict);
                    LegacyImportResult copied = LegacyInstallImporter.ImportGameData(info, target, true);
                    TestSuite.Equal(1, copied.ConflictingFilesSkipped, "existing target files must not be overwritten");
                    TestSuite.True(copied.FilesCopied >= 1, "missing files must be copied");
                    TestSuite.Equal(targetHash, HashUtil.Sha256File(conflict),
                            "conflicting target file must stay unchanged");
                    TestSuite.Equal(sourceHash, HashUtil.Sha256File(save),
                            "copy mode must leave source game data unchanged");
                    TestSuite.True(Directory.Exists(sourceGame), "source game directory must never move");
                    TestSuite.True(File.Exists(Path.Combine(target, "PhiClient", "settings.properties")),
                            "missing legacy config must be copied");
                    TestSuite.Throws<LauncherException>(
                            delegate { LegacyInstallImporter.ImportGameData(info, Path.Combine(sourceGame, "nested"), true); },
                            "copy target inside source game data must be rejected");
                }
            });

            suite.Run("existing release locator finds explicit and repository builds", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("locator"))
                {
                    string release = CreateReleaseLayout(Path.Combine(temp.Root, "custom-release"));
                    TestSuite.Equal(Path.GetFullPath(release),
                            ExistingReleaseLocator.Find(release, temp.Root), "explicit release must resolve");
                    TestSuite.Throws<LaunchException>(
                            delegate { ExistingReleaseLocator.Find(Path.Combine(temp.Root, "missing"), temp.Root); },
                            "invalid explicit release must fail");
                    string repoBuild = Path.Combine(suite.RepositoryRoot, "build", "release", "PhiClient");
                    if (ReleaseLayoutValidator.IsReleaseDirectory(repoBuild))
                    {
                        string located = ExistingReleaseLocator.Find(string.Empty, Path.Combine(suite.RepositoryRoot, "x"));
                        TestSuite.Equal(Path.GetFullPath(repoBuild), located,
                                "repository release must be discovered by walking parents");
                    }
                }
            });

            suite.Run("process supervisor starts monitors and blocks duplicate instances", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("process"))
                {
                    ProcessSupervisor supervisor = new ProcessSupervisor(temp.Paths, temp.Logger);
                    ManualResetEventSlim exited = new ManualResetEventSlim(false);
                    int exitCode = int.MinValue;
                    supervisor.ProcessExited += delegate(object sender, ProcessExitedEventArgs args)
                    {
                        exitCode = args.ExitCode;
                        exited.Set();
                    };
                    string executable = Assembly.GetExecutingAssembly().Location;
                    LaunchSpec spec = new LaunchSpec
                    {
                        ExecutablePath = executable,
                        Arguments = new List<string> { "--child-exit", "7", "--child-sleep", "250" },
                        WorkingDirectory = Path.GetDirectoryName(executable),
                        GameDirectory = temp.Paths.GameDirectory,
                        LogPath = Path.Combine(temp.Paths.LogsDirectory, "child.log"),
                        DebugConsole = false,
                        ReleaseRoot = Path.GetDirectoryName(executable),
                        ClientVersion = "test"
                    };
                    string error;
                    LaunchHandle handle = supervisor.Start(spec, out error);
                    TestSuite.True(handle != null, "process supervisor must start child: " + error);
                    TestSuite.True(supervisor.GetRunningProcess() != null,
                            "running process record must be visible");
                    LaunchHandle duplicate = supervisor.Start(spec, out error);
                    TestSuite.True(duplicate == null && error.Contains("already running"),
                            "duplicate launch must be blocked");
                    TestSuite.True(exited.Wait(5000), "child process must report exit");
                    TestSuite.Equal(7, exitCode, "exit code must be preserved");
                    TestSuite.True(supervisor.GetRunningProcess() == null,
                            "process record must be removed after exit");
                    TestSuite.True(File.ReadAllText(spec.LogPath).Contains("exit code 7")
                            || File.ReadAllText(spec.LogPath).Contains("exited with code 7"),
                            "process log must record meaningful exit information");
                }
            });

            suite.Run("Windows argument quoting round-trips spaces and quotes", delegate
            {
                TestSuite.Equal("\"hello world\"", ProcessSupervisor.QuoteArgument("hello world"),
                        "space arguments must be quoted");
                TestSuite.Equal("plain", ProcessSupervisor.QuoteArgument("plain"),
                        "plain arguments must stay unquoted");
                TestSuite.Equal("\"C:\\dir with space\\\\\"",
                        ProcessSupervisor.QuoteArgument("C:\\dir with space\\"),
                        "trailing backslashes before a closing quote must be doubled");
                TestSuite.Equal("\"a\\\"b\"", ProcessSupervisor.QuoteArgument("a\"b"),
                        "embedded quotes must be escaped");
            });

            suite.Run("self update helper replaces executable atomically and parses arguments", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("self-update"))
                {
                    string source = Path.Combine(temp.Root, "new.exe");
                    string target = Path.Combine(temp.Root, "app", "PhiLauncher.exe");
                    Directory.CreateDirectory(Path.GetDirectoryName(target));
                    File.WriteAllBytes(source, Encoding.UTF8.GetBytes("new executable"));
                    File.WriteAllBytes(target, Encoding.UTF8.GetBytes("old executable"));
                    SelfUpdateService.RunHelper(new UpdateHelperOptions
                    {
                        SourcePath = source,
                        TargetPath = target,
                        WaitProcessId = 0,
                        Restart = false
                    }, temp.Logger);
                    TestSuite.Equal("new executable", Encoding.UTF8.GetString(File.ReadAllBytes(target)),
                            "helper must replace the target executable");
                    TestSuite.False(Directory.GetFiles(Path.GetDirectoryName(target), "*.new-*").Any(),
                            "helper must clean temporary new files");
                    TestSuite.False(Directory.GetFiles(Path.GetDirectoryName(target), "*.old-*").Any(),
                            "helper must clean backup files after success");
                    byte[] previous = File.ReadAllBytes(target);
                    TestSuite.Throws<LauncherException>(
                            delegate
                            {
                                SelfUpdateService.RunHelper(new UpdateHelperOptions
                                {
                                    SourcePath = Path.Combine(temp.Root, "missing.exe"),
                                    TargetPath = target,
                                    WaitProcessId = 0,
                                    Restart = false
                                }, temp.Logger);
                            },
                            "missing staged executable must abort self-update");
                    TestSuite.SequenceEqual(previous, File.ReadAllBytes(target),
                            "aborted self-update must leave the existing launcher executable intact");

                    LauncherFeed feed = new LauncherFeed
                    {
                        SchemaVersion = 1,
                        Channel = "stable",
                        LauncherVersion = "0.2.0",
                        MinimumVersion = "0.1.0",
                        PublishedAt = "2026-12-27T12:00:00Z",
                        DownloadUrl = "https://example.invalid/PhiLauncher.exe",
                        Size = 100,
                        Sha256 = new string('a', 64)
                    };
                    SelfUpdateService service = new SelfUpdateService(temp.Paths, temp.Logger,
                            new DownloadManager(temp.Paths, temp.Logger), "https://example.invalid/");
                    SelfUpdatePlan plan = service.Check(feed, target);
                    TestSuite.True(plan.UpdateAvailable, "newer launcher feed must report update available");
                    IList<string> helperArgs = service.BuildHelperArguments(plan, 1234);
                    UpdateHelperOptions parsed;
                    TestSuite.True(UpdateHelperOptions.TryParse(helperArgs.ToArray(), out parsed),
                            "helper arguments must parse");
                    TestSuite.Equal(plan.StagedExecutable, parsed.SourcePath, "helper source must parse");
                    TestSuite.Equal(plan.CurrentExecutable, parsed.TargetPath, "helper target must parse");
                    TestSuite.Equal(1234, parsed.WaitProcessId, "helper wait pid must parse");
                    TestSuite.True(parsed.Restart, "helper restart flag must parse");
                    feed.MinimumVersion = "0.2.0";
                    TestSuite.Throws<LauncherException>(
                            delegate { service.Check(feed, target); },
                            "unsupported old launcher must require an update");
                }
            });

            suite.Run("self update downloads verified executable and applies helper replacement", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("self-update-download"))
                {
                    byte[] payload = Encoding.UTF8.GetBytes("downloaded launcher executable");
                    string target = Path.Combine(temp.Root, "app", "PhiLauncher.exe");
                    Directory.CreateDirectory(Path.GetDirectoryName(target));
                    byte[] previous = Encoding.UTF8.GetBytes("previous launcher executable");
                    File.WriteAllBytes(target, previous);
                    using (LoopbackHttpServer server = new LoopbackHttpServer(payload))
                    {
                        LauncherFeed feed = new LauncherFeed
                        {
                            SchemaVersion = 1,
                            Channel = "stable",
                            LauncherVersion = "0.2.0",
                            MinimumVersion = "0.1.0",
                            PublishedAt = "2026-12-29T12:00:00Z",
                            DownloadUrl = server.Url,
                            Size = payload.Length,
                            Sha256 = HashUtil.Sha256Hex(payload),
                            ReleaseNotes = new Dictionary<string, string>
                            {
                                { "en_US", "Self update." },
                                { "zh_CN", "Self update." },
                                { "ja_JP", "Self update." }
                            }
                        };
                        SelfUpdateService service = new SelfUpdateService(temp.Paths, temp.Logger,
                                new DownloadManager(temp.Paths, temp.Logger), string.Empty);
                        SelfUpdatePlan plan = service.Check(feed, target);
                        string staged = service.DownloadAsync(plan, MirrorSources.GitHubId,
                                new PauseController(), null, CancellationToken.None).GetAwaiter().GetResult();
                        TestSuite.Equal(plan.StagedExecutable, staged, "staged self-update path");
                        TestSuite.SequenceEqual(payload, File.ReadAllBytes(staged),
                                "downloaded launcher bytes must match the signed feed");
                        TestSuite.SequenceEqual(previous, File.ReadAllBytes(target),
                                "download must not replace the running launcher before helper activation");

                        UpdateStateMachine machine = new UpdateStateMachine();
                        machine.BeginOperation(LauncherOperation.SelfUpdate, true);
                        machine.UpdateProgress(ProgressStage.Download, 50.0, "downloading");
                        machine.CompleteSelfUpdate();
                        TestSuite.Equal(UpdateState.Completed, machine.Snapshot.State,
                                "self-update state must complete before restart");
                        TestSuite.Equal(100.0, machine.Snapshot.ProgressPercent,
                                "self-update completion must report full progress");

                        SelfUpdateService.RunHelper(new UpdateHelperOptions
                        {
                            SourcePath = staged,
                            TargetPath = target,
                            WaitProcessId = 0,
                            Restart = false
                        }, temp.Logger);
                        TestSuite.SequenceEqual(payload, File.ReadAllBytes(target),
                                "helper must activate the verified launcher executable");
                    }
                }
            });

            suite.Run("update state machine covers all lifecycle branches", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("state-machine"))
                {
                    ClientFeed target = suite.CreateFeed("0.5.2", "https://example.invalid/", "Release notes.");
                    UpdateStateMachine machine = new UpdateStateMachine();
                    TestSuite.Equal(UpdateState.NotInstalled, machine.Snapshot.State, "initial state");
                    TestSuite.True(machine.Snapshot.CanInstall, "not installed allows install");
                    TestSuite.False(machine.Snapshot.CanLaunch, "not installed cannot launch");

                    machine.SetLocalState(false, "0.5.1", true, false, true);
                    TestSuite.Equal(UpdateState.Launchable, machine.Snapshot.State, "local release is launchable");
                    TestSuite.True(machine.Snapshot.CanLaunch && machine.Snapshot.CanInstall,
                            "local release permits launch and install");

                    machine.SetLocalState(true, "0.5.1", false, false, false);
                    TestSuite.Equal(UpdateState.Failed, machine.Snapshot.State, "damaged install state");
                    TestSuite.False(machine.Snapshot.CanUpdate, "damaged install cannot bypass integrity for update");
                    TestSuite.True(machine.Snapshot.CanRepair, "damaged install can be repaired");

                    machine.SetLocalState(true, "0.5.1", true, false, false);
                    machine.BeginCheck();
                    TestSuite.Equal(UpdateState.Checking, machine.Snapshot.State, "checking state");
                    TestSuite.True(machine.Snapshot.CanCancel, "checking can be cancelled");
                    machine.CompleteCheck(target, true);
                    TestSuite.Equal(UpdateState.UpdateAvailable, machine.Snapshot.State, "update available state");
                    TestSuite.True(machine.Snapshot.CanUpdate && machine.Snapshot.CanLaunch,
                            "valid installed update can update and launch");
                    machine.BeginOperation(LauncherOperation.Update, true);
                    machine.CompletePrecache();
                    TestSuite.Equal(UpdateState.UpdateAvailable, machine.Snapshot.State,
                            "precache returns to update-available confirmation state");
                    TestSuite.Equal("status.precached", machine.Snapshot.StatusMessage,
                            "precache status must request install confirmation");
                    TestSuite.True(machine.Snapshot.CanUpdate && machine.Snapshot.CanLaunch,
                            "precached update must keep update and launch available");

                    machine.BeginOperation(LauncherOperation.Update, true);
                    TestSuite.Equal(UpdateState.Preparing, machine.Snapshot.State, "preparing state");
                    machine.UpdateProgress(ProgressStage.Download, 25.0, "downloading");
                    TestSuite.Equal(UpdateState.Downloading, machine.Snapshot.State, "downloading state");
                    TestSuite.True(machine.Snapshot.CanPause && machine.Snapshot.CanCancel,
                            "download supports pause and cancel");
                    machine.UpdateProgress(ProgressStage.Verify, 70.0, "verifying");
                    TestSuite.Equal(UpdateState.Verifying, machine.Snapshot.State, "verifying state");
                    machine.UpdateProgress(ProgressStage.Extract, 80.0, "extracting");
                    TestSuite.Equal(UpdateState.Extracting, machine.Snapshot.State, "extracting state");
                    machine.UpdateProgress(ProgressStage.Activate, 95.0, "activating");
                    TestSuite.Equal(UpdateState.Activating, machine.Snapshot.State, "activating state");
                    ActiveState active = new ActiveState
                    {
                        SchemaVersion = 1,
                        Active = new ActiveInstall { ClientVersion = "0.5.2" },
                        Previous = new ActiveInstall { ClientVersion = "0.5.1" }
                    };
                    machine.CompleteOperation(active, true);
                    TestSuite.Equal(UpdateState.Completed, machine.Snapshot.State, "completed state");
                    TestSuite.True(machine.Snapshot.CanLaunch && machine.Snapshot.CanRollback,
                            "completed update enables launch and rollback");

                    machine.BeginLaunch();
                    TestSuite.Equal(UpdateState.Launching, machine.Snapshot.State, "launching state");
                    TestSuite.False(machine.Snapshot.CanLaunch, "launch must be disabled while launching");
                    machine.MarkRunning(42);
                    TestSuite.Equal(UpdateState.Running, machine.Snapshot.State, "running state");
                    TestSuite.False(machine.Snapshot.CanLaunch, "running game blocks duplicate launch");
                    machine.ProcessExited(9);
                    TestSuite.Equal(UpdateState.Failed, machine.Snapshot.State, "nonzero exit is failure");
                    TestSuite.True(machine.Snapshot.ErrorDetail.Contains("9"), "exit code must be retained");
                    TestSuite.True(machine.Snapshot.CanLaunch, "failed game exit still allows relaunch");
                    machine.ProcessExited(0);
                    TestSuite.Equal(UpdateState.Launchable, machine.Snapshot.State, "zero exit restores launchable");

                    machine.SetLocalState(true, "0.5.2", true, true, false);
                    machine.SetOffline("network down", true);
                    TestSuite.Equal(UpdateState.Offline, machine.Snapshot.State, "offline state");
                    TestSuite.True(machine.Snapshot.CanLaunch, "offline still allows local launch");
                    TestSuite.False(machine.Snapshot.CanUpdate, "offline blocks network update");

                    machine.BeginOperation(LauncherOperation.Update, true);
                    machine.CancelOperation();
                    TestSuite.Equal("status.cancelled", machine.Snapshot.StatusMessage, "cancel status key");
                    TestSuite.True(machine.Snapshot.CanLaunch, "cancel leaves existing version usable");

                    machine.BeginOperation(LauncherOperation.Update, true);
                    machine.FailOperation("disk full");
                    TestSuite.Equal(UpdateState.Failed, machine.Snapshot.State, "failure state");
                    TestSuite.Equal("disk full", machine.Snapshot.ErrorDetail, "failure detail retained");
                    TestSuite.True(machine.Snapshot.CanLaunch, "failure preserves launch availability");
                }
            });

            suite.Run("three launcher language tables have identical non-empty keys", delegate
            {
                string dir = Path.Combine(suite.RepositoryRoot, "launcher", "src", "PhiLauncher",
                        "Resources", "Strings");
                string[] languages = new string[] { "zh_CN", "en_US", "ja_JP" };
                Dictionary<string, string> baseline = null;
                foreach (string language in languages)
                {
                    string path = Path.Combine(dir, language + ".json");
                    TestSuite.True(File.Exists(path), "language file missing: " + language);
                    Dictionary<string, object> obj = MiniJson.ParseObject(File.ReadAllBytes(path), language);
                    Dictionary<string, string> table = obj.ToDictionary(p => p.Key, p => (string)p.Value,
                            StringComparer.Ordinal);
                    TestSuite.True(table.Values.All(v => !string.IsNullOrWhiteSpace(v)),
                            "language file has an empty value: " + language);
                    if (language == "zh_CN")
                    {
                        TestSuite.Equal("高性能 GPU 已关闭", table["settings.gpu.disabled"],
                                "disabled GPU status must name the high-performance GPU explicitly");
                    }
                    if (baseline == null) baseline = table;
                    else
                    {
                        TestSuite.True(baseline.Keys.OrderBy(k => k).SequenceEqual(table.Keys.OrderBy(k => k)),
                                "language key set mismatch: " + language);
                    }
                }
                TestSuite.True(baseline.Count >= 100, "launcher localization must cover complete UI text");
                HashSet<string> known = new HashSet<string>(baseline.Keys, StringComparer.Ordinal);
                TestSuite.True(known.Contains("tray.show") && known.Contains("tray.exit"),
                        "tray actions must be localized");
                TestSuite.False(known.Any(key => key.StartsWith("settings.mirror.",
                        StringComparison.Ordinal)),
                        "mirror routing must not expose settings-page translations");
                string[] prefixes = new string[]
                {
                    "home.", "settings.", "status.", "toast.", "nav.", "dialog.", "common.",
                    "theme.", "language.", "window.", "update.", "tray."
                };
                Regex literal = new Regex("\"([a-z][a-z0-9_]*(?:\\.[a-z0-9_]+)+)\"", RegexOptions.Compiled);
                string[] files = Directory.GetFiles(Path.Combine(suite.RepositoryRoot, "launcher", "src",
                        "PhiLauncher"), "*.cs", SearchOption.TopDirectoryOnly);
                foreach (string file in files)
                {
                    string source = File.ReadAllText(file);
                    foreach (Match match in literal.Matches(source))
                    {
                        string key = match.Groups[1].Value;
                        if (!prefixes.Any(p => key.StartsWith(p, StringComparison.Ordinal))) continue;
                        if (key.EndsWith(".png", StringComparison.OrdinalIgnoreCase)
                                || key.EndsWith(".json", StringComparison.OrdinalIgnoreCase)
                                || key.EndsWith(".exe", StringComparison.OrdinalIgnoreCase)
                                || key.EndsWith(".jar", StringComparison.OrdinalIgnoreCase)) continue;
                        TestSuite.True(known.Contains(key), "UI source references missing language key: " + key);
                    }
                }
            });

            suite.Run("launcher assets and theme constants match PhiClient sources", delegate
            {
                string clientRoot = Path.Combine(suite.RepositoryRoot, "src", "main", "resources", "assets",
                        "phiclient");
                string launcherResources = Path.Combine(suite.RepositoryRoot, "launcher", "src", "PhiLauncher",
                        "Resources");
                string[,] assets = new string[,]
                {
                    { "Images\\title_background.png", "images\\title_background.png" },
                    { "Images\\phi_logo.png", "images\\phi_logo.png" },
                    { "Images\\phi_logo_dark.png", "images\\phi_logo_dark.png" },
                    { "Fonts\\SourceHanSansSaira-Regular.ttf", "fonts\\SourceHanSansSaira-Regular.ttf" }
                };
                for (int i = 0; i < assets.GetLength(0); i++)
                {
                    string left = Path.Combine(launcherResources, assets[i, 0]);
                    string right = Path.Combine(clientRoot, assets[i, 1]);
                    TestSuite.True(File.Exists(left) && File.Exists(right), "asset missing: " + assets[i, 0]);
                    TestSuite.Equal(HashUtil.Sha256File(right), HashUtil.Sha256File(left),
                            "launcher asset drifted from PhiClient: " + assets[i, 0]);
                }
                string[] icons = new string[]
                {
                    "icon-home.svg", "icon-settings.svg", "icon-refresh.svg", "icon-folder.svg",
                    "icon-play.svg", "icon-pause.svg", "icon-back.svg", "icon-language.svg",
                    "icon-contrast.svg", "icon-arrow-right.svg", "icon-delete.svg"
                };
                foreach (string icon in icons)
                {
                    string left = Path.Combine(launcherResources, "Icons", icon);
                    string right = Path.Combine(clientRoot, "images", icon);
                    TestSuite.True(File.Exists(left), "launcher icon missing: " + icon);
                    TestSuite.Equal(HashUtil.Sha256File(right), HashUtil.Sha256File(left),
                            "launcher icon drifted from PhiClient: " + icon);
                }
                TestSuite.True(new FileInfo(Path.Combine(launcherResources, "Images", "title_background.png")).Length > 1000000,
                        "background must be the full title artwork");
                TestSuite.True(new FileInfo(Path.Combine(launcherResources, "Fonts",
                        "SourceHanSansSaira-Regular.ttf")).Length > 8000000,
                        "font must be the full embedded Source Han Sans asset");

                string javaTheme = File.ReadAllText(Path.Combine(suite.RepositoryRoot, "src", "main", "java",
                        "org", "dpdns", "syscrashed", "phiclient", "gui", "theme", "PhiTheme.java"));
                string csTheme = File.ReadAllText(Path.Combine(suite.RepositoryRoot, "launcher", "src",
                        "PhiLauncher", "Theme.cs"));
                List<string> javaDark = ExtractHex(Regex.Match(javaTheme,
                        @"DARK\s*=\s*new Palette\((.*?)\);", RegexOptions.Singleline).Groups[1].Value,
                        "0xFF([0-9A-Fa-f]{6})");
                List<string> javaLight = ExtractHex(Regex.Match(javaTheme,
                        @"LIGHT\s*=\s*new Palette\((.*?)\);", RegexOptions.Singleline).Groups[1].Value,
                        "0xFF([0-9A-Fa-f]{6})");
                List<string> csDark = ExtractHex(Regex.Match(csTheme,
                        @"DarkPalette\s*=\s*new PhiPalette\((.*?)\);", RegexOptions.Singleline).Groups[1].Value,
                        "0x([0-9A-Fa-f]{6})");
                List<string> csLight = ExtractHex(Regex.Match(csTheme,
                        @"LightPalette\s*=\s*new PhiPalette\((.*?)\);", RegexOptions.Singleline).Groups[1].Value,
                        "0x([0-9A-Fa-f]{6})");
                TestSuite.Equal(11, javaDark.Count, "PhiTheme DARK palette must have eleven colors");
                TestSuite.Equal(11, javaLight.Count, "PhiTheme LIGHT palette must have eleven colors");
                TestSuite.SequenceEqual(javaDark.Select(v => v.ToUpperInvariant()),
                        csDark.Select(v => v.ToUpperInvariant()), "Dark theme palette drifted");
                TestSuite.SequenceEqual(javaLight.Select(v => v.ToUpperInvariant()),
                        csLight.Select(v => v.ToUpperInvariant()), "Light theme palette drifted");
            });

            suite.Run("compact Launcher geometry uses a small portrait rectangle", delegate
            {
                TestSuite.Equal(324.0, CompactLauncherMetrics.WindowWidth, "compact window width");
                TestSuite.Equal(486.0, CompactLauncherMetrics.WindowHeight, "compact window height");
                TestSuite.True(CompactLauncherMetrics.WindowHeight > CompactLauncherMetrics.WindowWidth,
                        "the Launcher must use a portrait rectangle");
                TestSuite.Equal(2.0 / 3.0,
                        CompactLauncherMetrics.WindowWidth / CompactLauncherMetrics.WindowHeight,
                        0.000001, "portrait window must keep an exact 2:3 ratio");
                TestSuite.Equal(88.0, CompactLauncherMetrics.LogoSize, "main logo size");
                TestSuite.Equal(40.0, CompactLauncherMetrics.TitleBarHeight, "macOS title bar height");
                TestSuite.Equal(14.0, CompactLauncherMetrics.CornerRadius, "window corner radius");
                TestSuite.Equal(20.0, CompactLauncherMetrics.ContentPadding, "content padding");
                TestSuite.Equal(284.0, CompactLauncherMetrics.ContentWidth, "content width");
                TestSuite.Equal(CompactLauncherMetrics.ContentWidth, CompactLauncherMetrics.CardWidth,
                        "settings cards must use the content width");
                TestSuite.Equal(CompactLauncherMetrics.WindowWidth,
                        CompactLauncherMetrics.MainButtonX * 2.0 + CompactLauncherMetrics.MainButtonWidth,
                        "main buttons must be centered");
                TestSuite.True(CompactLauncherMetrics.SettingsButtonTop
                        + CompactLauncherMetrics.SettingsButtonHeight
                        <= CompactLauncherMetrics.WindowHeight,
                        "both main buttons must fit inside the portrait window");
                TestSuite.True(CompactLauncherMetrics.GameCardTop
                        >= CompactLauncherMetrics.UpdateCardTop
                            + CompactLauncherMetrics.UpdateCardHeight + 8.0,
                        "settings cards must remain separated");
                TestSuite.True(CompactLauncherMetrics.SettingsStatusTop
                        >= CompactLauncherMetrics.GameCardTop + CompactLauncherMetrics.GameCardHeight,
                        "settings status must stay below both cards");
                TestSuite.True(CompactLauncherMetrics.SettingsProgressTop
                        + CompactLauncherMetrics.SettingsProgressHeight
                        <= CompactLauncherMetrics.WindowHeight,
                        "settings progress must fit inside the portrait window");
                TestSuite.Equal(1, CompactLauncherMetrics.MemoryMinimumGb, "memory slider minimum");
                TestSuite.Equal(16, CompactLauncherMetrics.MemoryMaximumGb, "memory slider maximum");
                TestSuite.Equal(2, CompactLauncherMetrics.TrafficLightCount,
                        "the title bar must contain only close and minimize");
                for (int i = 0; i < CompactLauncherMetrics.TrafficLightCount; i++)
                {
                    double x = CompactLauncherMetrics.TrafficLightX(i);
                    TestSuite.True(x + CompactLauncherMetrics.TrafficLightDiameter
                            <= CompactLauncherMetrics.WindowWidth,
                            "traffic light must fit inside the title bar");
                }
            });

            suite.Run("compact Launcher visual contract uses macOS title bar and PhiClient regular font", delegate
            {
                string sourceRoot = Path.Combine(suite.RepositoryRoot, "launcher", "src", "PhiLauncher");
                string controls = File.ReadAllText(Path.Combine(sourceRoot, "CompactControls.cs"));
                string window = File.ReadAllText(Path.Combine(sourceRoot, "LauncherWindow.cs"));
                string program = File.ReadAllText(Path.Combine(sourceRoot, "Program.cs"));
                string resources = File.ReadAllText(Path.Combine(sourceRoot, "AppResources.cs"));
                string frameClock = File.ReadAllText(Path.Combine(sourceRoot, "FrameClock.cs"));
                TestSuite.False(File.Exists(Path.Combine(sourceRoot, "HomePageView.cs")),
                        "the old PhiHub Home page must not remain in the compact Launcher");
                TestSuite.False(File.Exists(Path.Combine(sourceRoot, "SettingsPageView.cs")),
                        "the old multi-page Settings screen must not remain in the compact Launcher");
                TestSuite.False(File.Exists(Path.Combine(sourceRoot, "SettingsGroupPages.cs")),
                        "the old settings group pages must not remain in the compact Launcher");
                TestSuite.True(controls.Contains("MacTrafficLight")
                        && controls.Contains("0xFF, 0x5F, 0x57")
                        && controls.Contains("0xFE, 0xBC, 0x2E"),
                        "macOS traffic lights must use the standard close and minimize colors");
                TestSuite.False(controls.Contains("0x28, 0xC8, 0x40")
                        || controls.Contains("TrafficLightKind.Zoom"),
                        "the maximize traffic light must stay removed");
                TestSuite.True(controls.Contains("RoundedSkew")
                        && controls.Contains("8.0 / 3.0")
                        && controls.Contains("TrackHeightRatio = 0.88")
                        && controls.Contains("CornerRadiusRatio = 0.28")
                        && controls.Contains("TransitionMs = 180.0")
                        && controls.Contains("75.0 * Math.PI / 180.0")
                        && controls.Contains("DrawCheck")
                        && controls.Contains("DrawCross"),
                        "the PhiClient-style 8:3 toggle is required");
                TestSuite.True(controls.Contains("PhiNumberSlider")
                        && controls.Contains("TrackHeight = 5.0")
                        && controls.Contains("ThumbDiameter = 12.0")
                        && controls.Contains("ValueSlide = 3.0")
                        && controls.Contains("ValueLabelOffset = 16.0")
                        && controls.Contains("GradientEndMix = 0.32")
                        && controls.Contains("MotionSpeed = 16.0")
                        && controls.Contains("HorizontalGradient")
                        && controls.Contains("DrawEllipse")
                        && controls.Contains("ValueFormatter"),
                        "the memory slider must reuse PhiClient's gradient track, thumb, and value bubble");
                int sliderStart = controls.IndexOf("public sealed class PhiNumberSlider",
                        StringComparison.Ordinal);
                int buttonStart = controls.IndexOf("public sealed class CompactButton",
                        StringComparison.Ordinal);
                TestSuite.True(sliderStart >= 0 && buttonStart > sliderStart,
                        "the slider and button controls must remain separately inspectable");
                string sliderSource = sliderStart >= 0 && buttonStart > sliderStart
                        ? controls.Substring(sliderStart, buttonStart - sliderStart) : string.Empty;
                int sliderFrameStart = sliderSource.IndexOf("private void OnFrame",
                        StringComparison.Ordinal);
                TestSuite.True(sliderSource.Contains("RatioTransitionMs = 240.0")
                        && sliderSource.Contains("double ratio = displayedRatio")
                        && sliderSource.Contains("BeginRatioMotion")
                        && sliderSource.Contains("ratioAnimating")
                        && sliderSource.Contains("PhiColors.EaseOutCubic")
                        && sliderSource.Contains("SetFromPointer(e.GetPosition(this).X, true)")
                        && sliderSource.Contains("displayedRatio = ratioTo;")
                        && sliderSource.Contains("Stopwatch.GetTimestamp()")
                        && sliderFrameStart >= 0
                        && sliderSource.IndexOf("ratioAnimating", sliderFrameStart,
                                StringComparison.Ordinal) >= 0,
                        "the memory slider must animate smoothly, finish on its own, and track pointer drags immediately");
                int textBlockStart = controls.IndexOf("public sealed class CompactTextBlock",
                        StringComparison.Ordinal);
                int iconViewStart = controls.IndexOf("public sealed class CompactIconView",
                        textBlockStart, StringComparison.Ordinal);
                string textBlockSource = textBlockStart >= 0 && iconViewStart > textBlockStart
                        ? controls.Substring(textBlockStart, iconViewStart - textBlockStart) : string.Empty;
                TestSuite.True(textBlockSource.Contains("TextFadeMs = 150.0")
                        && textBlockSource.Contains("ShowFadeMs = 150.0")
                        && textBlockSource.Contains("HideFadeMs = 120.0")
                        && textBlockSource.Contains("SetTextAnimated")
                        && textBlockSource.Contains("SetVisibleAnimated")
                        && textBlockSource.Contains("PhiColors.EaseOutCubic")
                        && textBlockSource.Contains("PhiFrameClock.Subscribe(frameHandler)"),
                        "status text changes and visibility must use eased one-shot micro-motion");
                TestSuite.True(controls.Contains("PhiToggleSwitch")
                        && controls.Contains("CompactButton"),
                        "compact memory, switch, and button controls must exist");
                int panelStart = controls.IndexOf("public sealed class RoundedPanel",
                        StringComparison.Ordinal);
                int dividerStart = controls.IndexOf("public sealed class ThemeDivider",
                        panelStart, StringComparison.Ordinal);
                string panelSource = panelStart >= 0 && dividerStart > panelStart
                        ? controls.Substring(panelStart, dividerStart - panelStart) : string.Empty;
                TestSuite.True(panelSource.Contains("InteractiveHover")
                        && panelSource.Contains("BeginHover(1.0, HoverInMs)")
                        && panelSource.Contains("BeginHover(0.0, HoverOutMs)")
                        && panelSource.Contains("PhiFrameClock.Subscribe(frameHandler)"),
                        "settings cards must provide eased hover feedback on the shared render clock");
                int trafficStart = controls.IndexOf("public sealed class MacTrafficLight",
                        StringComparison.Ordinal);
                int toggleStart = controls.IndexOf("private sealed class MacToggle",
                        trafficStart, StringComparison.Ordinal);
                if (toggleStart < 0) toggleStart = controls.IndexOf("public sealed class PhiToggleSwitch",
                        trafficStart, StringComparison.Ordinal);
                string trafficSource = trafficStart >= 0 && toggleStart > trafficStart
                        ? controls.Substring(trafficStart, toggleStart - trafficStart) : string.Empty;
                TestSuite.True(trafficSource.Contains("BeginHover(1.0, HoverInMs)")
                        && trafficSource.Contains("BeginPress(1.0, PressInMs)")
                        && trafficSource.Contains("0x88 * hoverProgress")
                        && trafficSource.Contains("PhiFrameClock.Subscribe(frameHandler)"),
                        "macOS traffic lights must animate hover and press feedback");
                int compactButtonStart = controls.IndexOf("public sealed class CompactButton",
                        StringComparison.Ordinal);
                int progressStart = controls.IndexOf("public sealed class CompactProgressBar",
                        compactButtonStart, StringComparison.Ordinal);
                string compactButtonSource = compactButtonStart >= 0 && progressStart > compactButtonStart
                        ? controls.Substring(compactButtonStart, progressStart - compactButtonStart) : string.Empty;
                TestSuite.True(compactButtonSource.Contains("BeginPress(1.0, 70.0)")
                        && compactButtonSource.Contains("BeginPress(0.0, 120.0)")
                        && compactButtonSource.Contains("pressInset")
                        && compactButtonSource.Contains("iconScale")
                        && compactButtonSource.Contains("iconShift")
                        && compactButtonSource.Contains("ContentFadeMs = 160.0")
                        && compactButtonSource.Contains("SetContentAnimated")
                        && compactButtonSource.Contains("contentOffset"),
                        "compact buttons must have eased press depth, icon motion, and content switching motion");
                string progressSource = progressStart >= 0
                        ? controls.Substring(progressStart) : string.Empty;
                TestSuite.True(progressSource.Contains("ValueTransitionMs = 180.0")
                        && progressSource.Contains("ShimmerMs = 1200.0")
                        && progressSource.Contains("public bool Active")
                        && progressSource.Contains("public void Reset()")
                        && progressSource.Contains("displayedValue")
                        && progressSource.Contains("PhiFrameClock.Subscribe(frameHandler)"),
                        "progress bars must ease value changes and animate an active highlight");
                TestSuite.False(controls.Contains("MacToggleSwitch")
                        || controls.Contains("MacMemorySlider")
                        || controls.Contains("ShadowHalo"),
                        "legacy pill, slider, and layered shadow controls must not return");
                TestSuite.False(controls.Contains("FontWeights.SemiBold"),
                        "synthetic semibold must not replace PhiClient's only Regular font");
                TestSuite.False(controls.Contains("FontWeights.Bold"),
                        "synthetic bold must not replace PhiClient's only Regular font");
                TestSuite.True(controls.Contains("TextFormattingMode.Ideal")
                        && controls.Contains("TextRenderingMode.ClearType")
                        && !controls.Contains("TextRenderingMode.Grayscale")
                        && !controls.Contains("TextFormattingMode.Display"),
                        "opaque-window text must use Ideal ClearType rather than grayscale or pixel-snapped glyphs");
                TestSuite.True(resources.Contains("GlyphTypeface")
                        && resources.Contains("CharacterToGlyphMap.ContainsKey('A')")
                        && resources.Contains("CharacterToGlyphMap.ContainsKey('中')")
                        && resources.Contains("CharacterToGlyphMap.ContainsKey('日')")
                        && resources.Contains("CharacterToGlyphMap.ContainsKey('あ')"),
                        "embedded PhiClient font must be validated for Latin and CJK glyph coverage");
                TestSuite.True(frameClock.Contains("CompositionTarget.Rendering")
                        && controls.Contains("PhiFrameClock.Subscribe"),
                        "switch and button motion must use the shared vsync render clock");
                TestSuite.True(window.Contains("AllowsTransparency = false")
                        && window.Contains("WindowChrome.SetWindowChrome")
                        && window.Contains("CaptionHeight = CompactLauncherMetrics.TitleBarHeight")
                        && window.Contains("WindowChrome.SetIsHitTestVisibleInChrome(light, true)")
                        && window.Contains("DwmExtendFrameIntoClientArea")
                        && window.Contains("DwmSetWindowAttribute")
                        && window.Contains("DwmWindowCornerPreference = 33")
                        && window.Contains("DwmWindowCornerRound = 2")
                        && window.Contains("cornerPreference = DwmWindowCornerRound")
                        && window.Contains("TextRenderingMode.ClearType"),
                        "the opaque window must keep native DWM shadow, smooth rounded corners, caption drag, and ClearType text");
                TestSuite.False(window.Contains("AllowsTransparency = true")
                        || window.Contains("ShadowHalo")
                        || window.Contains("AddArc")
                        || window.Contains("CreateRoundRectRgn")
                        || window.Contains("SetWindowRgn")
                        || window.Contains("UpdateWindowRegion")
                        || window.Contains("DwmWindowCornerDoNotRound"),
                        "layered transparency and aliased custom window regions must not return");
                TestSuite.True(window.Contains("MainButtonX")
                        && window.Contains("settingsButton")
                        && window.Contains("launchButton")
                        && window.Contains("backButton")
                        && window.Contains("OpenSettings")
                        && window.Contains("PageTransitionMs = 260.0")
                        && window.Contains("PhiColors.EaseInOutCubic")
                        && window.Contains("mainPage")
                        && window.Contains("settingsPage"),
                        "main/settings pages and their navigation motion are required");
                TestSuite.True(window.Contains("BitmapCache")
                        && window.Contains("SetPageCache(true)")
                        && window.Contains("Stopwatch.GetTimestamp()")
                        && window.Contains("ApplyPageTransforms")
                        && window.Contains("OpenSettings(!settingsOpen, false)"),
                        "page transitions must use cached pages, high-resolution frame timing, and alternating FPS probing");
                TestSuite.True(window.Contains("bool progressState = snapshot.State == UpdateState.Downloading")
                        && window.Contains("bool hasProgress = !error && progressState && snapshot.ProgressPercent > 0.0;")
                        && window.Contains("bool showMainProgress = transientShowOnMain && hasProgress;")
                        && window.Contains("progressBar.Reset();")
                        && window.Contains("progressBar.Visibility = showMainProgress ? Visibility.Visible : Visibility.Hidden;")
                        && window.Contains("settingsProgressBar.Visibility = showSettingsProgress")
                        && !window.Contains("progressBar.Visibility = showMainStatus"),
                        "progress bars must only appear for real measurable progress, never for empty status/error frames");
                TestSuite.True(window.Contains("statusText.SetTextAnimated(status)")
                        && window.Contains("settingsStatusText.SetTextAnimated(status)")
                        && window.Contains("brandStatus.SetTextAnimated(")
                        && window.Contains("statusText.SetVisibleAnimated(showMainStatus)")
                        && window.Contains("checkButton.SetContentAnimated(")
                        && window.Contains("launchButton.SetContentAnimated("),
                        "status, brand, and button content changes must use the shared micro-motion helpers");
                int readyToastStart = window.IndexOf("private void ShowReadyToastIfReady()",
                        StringComparison.Ordinal);
                int transientStart = window.IndexOf("private void SetTransientStatus(",
                        readyToastStart, StringComparison.Ordinal);
                string readyToastSource = readyToastStart >= 0 && transientStart > readyToastStart
                        ? window.Substring(readyToastStart, transientStart - readyToastStart) : string.Empty;
                int introCompleteStart = window.IndexOf("private void CompleteIntroAnimation()",
                        StringComparison.Ordinal);
                int introStopStart = window.IndexOf("private void StopIntroFrame()",
                        introCompleteStart, StringComparison.Ordinal);
                string introCompleteSource = introCompleteStart >= 0 && introStopStart > introCompleteStart
                        ? window.Substring(introCompleteStart, introStopStart - introCompleteStart) : string.Empty;
                TestSuite.True(window.Contains("ReadyToastHoldMs = 1000.0")
                        && readyToastSource.Contains("pendingReadyToastAfterIntro = true;")
                        && readyToastSource.Contains("readyToastTimer.Interval = TimeSpan.FromMilliseconds(ReadyToastHoldMs);")
                        && readyToastSource.Contains("readyToastActive = true;")
                        && readyToastSource.Contains("RefreshView();")
                        && introCompleteSource.Contains("pendingReadyToastAfterIntro")
                        && introCompleteSource.Contains("if (showReadyToast) ShowReadyToastIfReady();")
                        && window.Contains("if (readyToastActive) status = PhiStrings.Get(\"compact.ready\");")
                        && window.Contains("settingsStatusText.SetVisibleAnimated(showSettingsStatus)"),
                        "the ready message must wait for the intro, hold for one second, then fade out");
                TestSuite.True((window.Length - window.Replace("InteractiveHover = true", string.Empty).Length)
                        / "InteractiveHover = true".Length >= 2,
                        "both settings cards must enable the shared hover micro-interaction");
                int fastStateStart = window.IndexOf("private void InitializeFastLocalState()",
                        StringComparison.Ordinal);
                int loadedStart = window.IndexOf("private async void OnLoaded(",
                        fastStateStart, StringComparison.Ordinal);
                TestSuite.True(fastStateStart >= 0 && loadedStart > fastStateStart,
                        "fast local state initialization must remain separately inspectable");
                string fastStateSource = fastStateStart >= 0 && loadedStart > fastStateStart
                        ? window.Substring(fastStateStart, loadedStart - fastStateStart) : string.Empty;
                TestSuite.True(fastStateSource.Contains("StateMachine.SetLocalState(installed, version, true, hasPrevious,")
                        && !fastStateSource.Contains("installed ? false : true"),
                        "the first frame must not flash repair_required for an existing installation");
                TestSuite.True(window.Contains("IntroFadeMs = 260.0")
                        && window.Contains("introVeil")
                        && window.Contains("PrepareIntroAnimation()")
                        && window.Contains("StartIntroAnimation()")
                        && window.Contains("OnIntroFrame")
                        && window.Contains("CompleteIntroAnimation()")
                        && window.Contains("StopIntroFrame()")
                        && window.Contains("PhiFrameClock.Subscribe(introFrameHandler)")
                        && window.Contains("PhiColors.EaseOutCubic(progress)"),
                        "Launcher opening must fade in with a one-shot background-clock animation");
                int mainStart = window.IndexOf("private void BuildMainPage()", StringComparison.Ordinal);
                int settingsStart = window.IndexOf("private void BuildSettingsPage()", StringComparison.Ordinal);
                int pageNavigationStart = window.IndexOf("private void OpenSettings(", StringComparison.Ordinal);
                TestSuite.True(mainStart >= 0 && settingsStart > mainStart && pageNavigationStart > settingsStart,
                        "main and settings page builders must remain explicitly separated");
                string mainSource = window.Substring(mainStart, settingsStart - mainStart);
                string settingsSource = window.Substring(settingsStart, pageNavigationStart - settingsStart);
                TestSuite.True(mainSource.Contains("logoImage")
                        && mainSource.Contains("brandTitle")
                        && mainSource.Contains("launchButton")
                        && mainSource.Contains("settingsButton"),
                        "the main page must expose the centered brand and two action buttons");
                TestSuite.False(mainSource.Contains("checkButton")
                        || mainSource.Contains("memorySlider")
                        || mainSource.Contains("gpuToggle")
                        || mainSource.Contains("autoUpdateToggle"),
                        "updates and settings controls must not remain on the main page");
                TestSuite.True(settingsSource.Contains("checkButton")
                        && settingsSource.Contains("memorySlider")
                        && settingsSource.Contains("gpuToggle")
                        && settingsSource.Contains("autoUpdateToggle")
                        && settingsSource.Contains("backButton"),
                        "check updates and all settings must live on the settings page");
                TestSuite.False(window.Contains("MirrorSources")
                        || window.Contains("mirrorButton")
                        || window.Contains("mirrorMenu")
                        || window.Contains("ComboBox")
                        || window.Contains("mirrorTemplate")
                        || window.Contains("settings.mirror."),
                        "mirror routing must remain automatic without Launcher UI");
                TestSuite.False(settingsSource.Contains("launchButton"),
                        "the launch action must stay on the main page");
                int treeStart = window.IndexOf("private void BuildDesignTree()", StringComparison.Ordinal);
                int titleStart = window.IndexOf("private void BuildTitleBar()", StringComparison.Ordinal);
                TestSuite.True(treeStart >= 0 && titleStart > treeStart,
                        "design tree and title bar builders must remain explicitly separated");
                string treeSource = window.Substring(treeStart, titleStart - treeStart);
                int mainBuild = treeSource.IndexOf("BuildMainPage();", StringComparison.Ordinal);
                int settingsBuild = treeSource.IndexOf("BuildSettingsPage();", StringComparison.Ordinal);
                int titleBuild = treeSource.IndexOf("BuildTitleBar();", StringComparison.Ordinal);
                TestSuite.True(mainBuild >= 0 && settingsBuild > mainBuild
                        && titleBuild > settingsBuild,
                        "the title bar overlay must be added after both page canvases");
                TestSuite.True(settingsSource.Contains("settingsTitle.IsHitTestVisible = false"),
                        "the full-width settings heading must not intercept clicks on the Back button");
                TestSuite.True(window.Contains("result.LauncherUpdate != null && result.LauncherUpdate.UpdateAvailable")
                        && window.Contains("Coordinator.PrepareLauncherSelfUpdateAsync(")
                        && window.Contains("Coordinator.StartLauncherSelfUpdate(")
                        && window.Contains("Dispatcher.BeginInvoke(new Action(delegate"),
                        "signed launcher updates must download, start the hidden helper, and close the old process");
                int launcherPriority = window.IndexOf(
                        "if (result.LauncherUpdate != null && result.LauncherUpdate.UpdateAvailable)",
                        StringComparison.Ordinal);
                int clientCheckResult = window.IndexOf(
                        "if (result.Offline || result.ClientFeed == null)", StringComparison.Ordinal);
                TestSuite.True(launcherPriority >= 0 && clientCheckResult > launcherPriority,
                        "Launcher self-update must be handled before Minecraft client updates");
                TestSuite.True(window.Contains("transientShowOnMain")
                        && window.Contains("SetSettingsStatus")
                        && window.Contains("bool showMainStatus = transientShowOnMain"),
                        "settings-only status must never leak onto the main page");
                int gpuStart = window.IndexOf("private void OnGpuToggled()", StringComparison.Ordinal);
                int autoStart = window.IndexOf("private void OnAutoUpdateToggled()", StringComparison.Ordinal);
                int javaStart = window.IndexOf("private JavaProbeResult ResolveConfiguredJava", StringComparison.Ordinal);
                TestSuite.True(gpuStart >= 0 && autoStart > gpuStart && javaStart > autoStart,
                        "settings handlers must remain explicitly separated");
                string gpuSource = window.Substring(gpuStart, autoStart - gpuStart);
                string autoSource = window.Substring(autoStart, javaStart - autoStart);
                TestSuite.True(gpuSource.Contains("SetSettingsStatus")
                        && !gpuSource.Contains("SetTransientStatus"),
                        "GPU status must be settings-only");
                TestSuite.False(autoSource.Contains("CheckAndUpdateAsync"),
                        "enabling auto-update must not immediately run an update check");
                TestSuite.True(window.Contains("CancelActiveOperation()")
                        && window.Contains("checkButton.SetContentAnimated(PhiStrings.Get(\"home.action.cancel\"), \"pause\")")
                        && !window.Contains("ToggleActivePause")
                        && !window.Contains("paused ? \"play\" : \"pause\""),
                        "active update checks must show a Pause icon plus Cancel text and cancel on click");
                int launchStart = window.IndexOf("private void LaunchGameNow()", StringComparison.Ordinal);
                int trayStart = window.IndexOf("private void HideToTray()", launchStart);
                TestSuite.True(launchStart >= 0 && trayStart > launchStart,
                        "launch and tray helpers must remain visible to regression checks");
                string launchSource = window.Substring(launchStart, trayStart - launchStart);
                TestSuite.True(launchSource.Contains("Coordinator.Launch(StateMachine);")
                        && launchSource.Contains("HideToTray();")
                        && window.Contains("Forms.NotifyIcon")
                        && window.Contains("RestoreFromTray")
                        && window.Contains("DisposeTrayIcon()"),
                        "successful game launch must hide the window to a disposable tray icon");
                int exitStart = window.IndexOf("private void OnProcessExited(",
                        StringComparison.Ordinal);
                int languageStart = window.IndexOf("private void OnLanguageChanged(",
                        exitStart, StringComparison.Ordinal);
                int closingStart = window.IndexOf("private void OnClosing(", StringComparison.Ordinal);
                int stateChangedStart = window.IndexOf("private void OnStateChanged(",
                        closingStart, StringComparison.Ordinal);
                TestSuite.True(exitStart >= 0 && languageStart > exitStart
                        && closingStart >= 0 && stateChangedStart > closingStart,
                        "process-exit and window-closing handlers must remain regression-checkable");
                string exitSource = exitStart >= 0 && languageStart > exitStart
                        ? window.Substring(exitStart, languageStart - exitStart) : string.Empty;
                string closingSource = closingStart >= 0 && stateChangedStart > closingStart
                        ? window.Substring(closingStart, stateChangedStart - closingStart) : string.Empty;
                TestSuite.True(window.Contains("returnAfterGameExit = true;")
                        && closingSource.Contains("returnAfterGameExit = false;")
                        && exitSource.Contains("bool restoreAfterExit = returnAfterGameExit && !closing;")
                        && exitSource.Contains("returnAfterGameExit = false;")
                        && exitSource.Contains("StateMachine.ProcessExited(args.ExitCode);")
                        && exitSource.Contains("RefreshView();")
                        && exitSource.Contains("if (restoreAfterExit) RestoreFromTray();"),
                        "closing the game must automatically restore the Launcher unless the Launcher is exiting");
                int restoreStart = window.IndexOf("private void RestoreFromTray()", StringComparison.Ordinal);
                int disposeStart = window.IndexOf("private void DisposeTrayIcon()",
                        restoreStart, StringComparison.Ordinal);
                string restoreSource = restoreStart >= 0 && disposeStart > restoreStart
                        ? window.Substring(restoreStart, disposeStart - restoreStart) : string.Empty;
                TestSuite.True(restoreSource.Contains("bool wasHidden = !IsVisible;")
                        && restoreSource.Contains("if (wasHidden) PrepareIntroAnimation();")
                        && restoreSource.Contains("if (wasHidden) StartIntroAnimation();"),
                        "restoring a hidden Launcher must replay the fade-in without restarting while visible");
                TestSuite.True(window.Contains("CompactLauncherMetrics.TitleBarHeight")
                        && window.Contains("MacTrafficLight")
                        && window.Contains("PhiToggleSwitch")
                        && window.Contains("PhiNumberSlider")
                        && window.Contains("CompactButton"),
                        "portrait window must retain the title bar and compact PhiClient controls");
                TestSuite.False(window.Contains("zoomLight")
                        || window.Contains("TrafficLightKind.Zoom")
                        || window.Contains("MacToggleSwitch")
                        || window.Contains("MacMemorySlider"),
                        "close/minimize-only title bar and PhiClient toggles must remain authoritative");
                TestSuite.True(program.Contains("RenderMode.Default")
                        && !program.Contains("RenderMode.SoftwareOnly"),
                        "launcher must use hardware-accelerated WPF rendering");
            });

            suite.Run("DPI and screen matrix keeps the compact window inside the work area", delegate
            {
                double[] scales = new double[] { 1.0, 1.25, 1.5, 2.0 };
                int[,] screens = new int[,]
                {
                    { 1366, 768 }, { 1920, 1080 }, { 2560, 1440 }, { 3840, 2160 }
                };
                for (int row = 0; row < screens.GetLength(0); row++)
                {
                    for (int column = 0; column < scales.Length; column++)
                    {
                        double physicalWidth = screens[row, 0];
                        double physicalHeight = screens[row, 1];
                        double taskbar = 40.0;
                        double workWidthDips = physicalWidth / scales[column];
                        double workHeightDips = (physicalHeight - taskbar) / scales[column];
                        WindowPlacement placement = CompactLauncherMetrics.ComputeWindow(
                                workWidthDips, workHeightDips, scales[column]);
                        TestSuite.True(placement.Scale > 0.0 && placement.Scale <= 1.0,
                                "window scale must stay in (0,1]");
                        TestSuite.Equal(CompactLauncherMetrics.WindowWidth
                                / CompactLauncherMetrics.WindowHeight,
                                placement.WidthDips / placement.HeightDips, 0.000001,
                                "portrait window ratio must stay fixed");
                        TestSuite.True(placement.PhysicalWidth <= physicalWidth + 0.01
                                && placement.PhysicalHeight <= physicalHeight - taskbar + 0.01,
                                "scaled window must fit the work area at " + physicalWidth + "x"
                                + physicalHeight + " / " + scales[column]);
                    }
                }
            });

            suite.Run("diagnostics include useful state without credential material", delegate
            {
                using (TempWorkspace temp = suite.CreateWorkspace("diagnostics"))
                {
                    LauncherStartupOptions options = new LauncherStartupOptions
                    {
                        ExecutablePath = Path.Combine(temp.Root, "PhiLauncher.exe"),
                        ExplicitReleaseDirectory = string.Empty,
                        ForcePortable = true,
                        ClientFeedUrl = "file:///missing-client",
                        LauncherFeedUrl = "file:///missing-launcher"
                    };
                    LauncherCoordinator coordinator = new LauncherCoordinator(options);
                    UpdateStateMachine machine = new UpdateStateMachine();
                    string report = coordinator.BuildDiagnostics(machine);
                    TestSuite.True(report.Contains("PhiClient Launcher diagnostic report"),
                            "diagnostic header must exist");
                    TestSuite.True(report.Contains("Launcher: " + LauncherConstants.LauncherVersion),
                            "launcher version must be present");
                    TestSuite.True(report.Contains("Data root:"), "data path must be present");
                    foreach (string secret in new string[] { "accessToken", "refreshToken", "Authorization: Bearer" })
                    {
                        TestSuite.False(report.IndexOf(secret, StringComparison.OrdinalIgnoreCase) >= 0,
                                "diagnostics must not contain credential material");
                    }
                }
            });
        }

        private static string CreateReleaseLayout(string root)
        {
            Directory.CreateDirectory(Path.Combine(root, "libraries"));
            Directory.CreateDirectory(Path.Combine(root, "minecraft"));
            Directory.CreateDirectory(Path.Combine(root, "natives"));
            Directory.CreateDirectory(Path.Combine(root, "assets"));
            File.WriteAllText(Path.Combine(root, "libraries", "a.jar"), "a");
            File.WriteAllText(Path.Combine(root, "libraries", "OptiFine_1.8.9_HD_U_M5.jar"), "of");
            File.WriteAllText(Path.Combine(root, "minecraft", "1.8.9.jar"), "mc");
            File.WriteAllText(Path.Combine(root, "minecraft", "PhiClient.jar"), "phi");
            File.WriteAllText(Path.Combine(root, "natives", "lwjgl64.dll"), "native");
            File.WriteAllText(Path.Combine(root, "assets", "index.json"), "{}");
            return root;
        }

        private static List<string> ExtractHex(string input, string pattern)
        {
            List<string> values = new List<string>();
            foreach (Match match in Regex.Matches(input, pattern, RegexOptions.IgnoreCase))
            {
                values.Add(match.Groups[1].Value.ToUpperInvariant());
            }
            return values;
        }

        private sealed class FakeGpuStore : IGpuPreferenceStore
        {
            public string Value { get; set; }
            public string LastPath { get; private set; }

            public string GetValue(string executablePath)
            {
                LastPath = executablePath;
                return Value ?? string.Empty;
            }

            public void SetValue(string executablePath, string data)
            {
                LastPath = executablePath;
                Value = data;
            }
        }
    }
}
