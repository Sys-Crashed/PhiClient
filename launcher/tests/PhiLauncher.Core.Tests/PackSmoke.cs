using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Threading;
using System.Threading.Tasks;
using PhiLauncher.Core;

namespace PhiLauncher.Core.Tests
{
    /// <summary>End-to-end smoke verifier for a real generated client feed and pack directory.</summary>
    public static class PackSmoke
    {
        public static int Run(string feedPath, string publicKeyPath, string packsDirectory, string mirrorSource)
        {
            if (!Directory.Exists(packsDirectory))
                throw new DirectoryNotFoundException("Generated pack directory was not found: " + packsDirectory);
            ClientFeed feed = FeedCodec.ParseClient(File.ReadAllBytes(feedPath),
                    File.ReadAllText(publicKeyPath), true);
            string tempRoot = Path.Combine(Path.GetTempPath(),
                    "philauncher-install-smoke-" + Guid.NewGuid().ToString("N"));
            try
            {
                Directory.CreateDirectory(tempRoot);
                string executable = Path.Combine(tempRoot, "app", "PhiLauncher.exe");
                Directory.CreateDirectory(Path.GetDirectoryName(executable));
                File.WriteAllText(executable, "smoke");
                LauncherPaths paths = LauncherPaths.Resolve(Path.GetDirectoryName(executable),
                        Path.Combine(tempRoot, "local"), true);
                paths.EnsureCreated();
                FileLogger logger = new FileLogger(Path.Combine(paths.LogsDirectory, "smoke.log"));
                DownloadManager downloads = new DownloadManager(paths, logger);
                ActiveStateStore store = new ActiveStateStore(paths, logger);
                InstallTransactionEngine engine = new InstallTransactionEngine(paths, logger, downloads, store,
                        new SystemClock());
                string source = string.IsNullOrWhiteSpace(mirrorSource)
                        ? MirrorSources.GitHubId : mirrorSource;
                ActiveState state = engine.ApplyAsync(feed, source, false, new PauseController(), null,
                        CancellationToken.None).GetAwaiter().GetResult();
                VerificationReport verification = new InstallationVerifier(paths).Verify(state);
                if (!verification.IsValid)
                    throw new Exception("Installed packs failed verification: " + string.Join("; ", verification.Issues));
                PackManifest javaPack = PackLookup.Find(state.Active, "java", LauncherConstants.BundledJavaId);
                if (javaPack == null) throw new Exception("Generated feed has no Java pack.");
                LauncherSettings settings = SettingsCodec.CreateDefaults();
                JavaLocator javaLocator = new JavaLocator(paths, logger);
                JavaProbeResult java = javaLocator.Resolve(settings, false, paths.PathForPack(javaPack.Id));
                if (!java.IsUsable) throw new Exception("Packaged Java 8 failed probe: " + java.Error);
                LaunchSpec spec = LaunchSpecBuilder.BuildForActive(state.Active, paths, settings,
                        paths.GameDirectory, java.ExecutablePath, Path.Combine(paths.LogsDirectory, "client.log"));
                int classpathCount = spec.ClasspathArgument.Split(new char[] { ';' },
                        StringSplitOptions.RemoveEmptyEntries).Length;
                foreach (string path in spec.ClasspathArgument.Split(new char[] { ';' },
                        StringSplitOptions.RemoveEmptyEntries))
                {
                    if (!File.Exists(path)) throw new Exception("Launch classpath file is missing: " + path);
                }
                int fileCount = state.Active.Packs.Sum(p => p.Files.Count);
                double bytes = state.Active.Packs.Sum(p => p.Files.Sum(f => (double)f.Size));
                Console.WriteLine("Installed generated feed: version=" + state.Active.ClientVersion
                        + "; packs=" + state.Active.Packs.Count + "; files=" + fileCount
                        + "; extractedMB=" + (bytes / 1048576.0).ToString("0.0")
                        + "; classpath=" + classpathCount + "; java=" + Path.GetFileName(java.ExecutablePath));
                Console.WriteLine("Game directory untouched: " + Directory.Exists(paths.GameDirectory));
                return 0;
            }
            finally
            {
                try
                {
                    if (Directory.Exists(tempRoot)) Directory.Delete(tempRoot, true);
                }
                catch (IOException) { }
                catch (UnauthorizedAccessException) { }
            }
        }
    }
}
