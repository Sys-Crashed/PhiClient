using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using Microsoft.Win32;

namespace PhiLauncher.Core
{
    /// <summary>Builds deterministic JVM and Minecraft arguments matching the current start.bat.</summary>
    public static class LaunchSpecBuilder
    {
        public static LaunchSpec BuildForActive(ActiveInstall install, LauncherPaths paths,
                LauncherSettings settings, string gameDirectory, string javaExecutable, string logPath)
        {
            if (install == null) throw new ArgumentNullException("install");
            if (paths == null) throw new ArgumentNullException("paths");
            if (string.IsNullOrWhiteSpace(gameDirectory))
                throw new ArgumentException("Game directory is required.", "gameDirectory");
            if (string.IsNullOrWhiteSpace(javaExecutable))
                throw new ArgumentException("Java executable is required.", "javaExecutable");

            Dictionary<string, string> packDirectories = new Dictionary<string, string>(StringComparer.Ordinal);
            foreach (PackManifest pack in install.Packs)
            {
                packDirectories[pack.Id] = paths.PathForPack(pack.Id);
            }
            PackManifest nativesPack = PackLookup.Find(install, "natives", LauncherConstants.NativesPackId);
            PackManifest assetsPack = PackLookup.Find(install, "assets", LauncherConstants.AssetsPackId);
            if (nativesPack == null || assetsPack == null)
                throw new LaunchException("The active installation is missing natives or assets packs.");
            List<string> classpath = new List<string>();
            foreach (ClasspathEntry entry in install.Classpath)
            {
                string packDirectory;
                if (!packDirectories.TryGetValue(entry.PackId, out packDirectory))
                    throw new LaunchException("Classpath references a missing pack: " + entry.PackId);
                classpath.Add(Path.GetFullPath(Path.Combine(packDirectory, entry.Path)));
            }
            return CreateSpec(javaExecutable, classpath, packDirectories[nativesPack.Id],
                    packDirectories[assetsPack.Id], gameDirectory, settings, paths.Root,
                    logPath, install.ClientVersion);
        }

        public static LaunchSpec BuildForReleaseDirectory(string releaseDirectory, LauncherSettings settings,
                string gameDirectory, string javaExecutable, string logPath)
        {
            string root = Path.GetFullPath(releaseDirectory);
            if (!ReleaseLayoutValidator.IsReleaseDirectory(root))
                throw new LaunchException("Directory is not a complete PhiClient release: " + root);
            if (string.IsNullOrWhiteSpace(gameDirectory))
                gameDirectory = Path.Combine(root, "game");
            if (string.IsNullOrWhiteSpace(javaExecutable))
                throw new ArgumentException("Java executable is required.", "javaExecutable");

            string libraries = Path.Combine(root, "libraries");
            string[] jars = Directory.GetFiles(libraries, "*.jar", SearchOption.TopDirectoryOnly);
            Array.Sort(jars, delegate(string left, string right)
            {
                int result = StringComparer.OrdinalIgnoreCase.Compare(Path.GetFileName(left), Path.GetFileName(right));
                return result != 0 ? result : StringComparer.Ordinal.Compare(left, right);
            });
            List<string> classpath = jars.Select(Path.GetFullPath).ToList();
            classpath.Add(Path.GetFullPath(Path.Combine(root, "minecraft", "1.8.9.jar")));
            classpath.Add(Path.GetFullPath(Path.Combine(root, "minecraft", "PhiClient.jar")));
            return CreateSpec(javaExecutable, classpath, Path.Combine(root, "natives"),
                    Path.Combine(root, "assets"), gameDirectory, settings, root, logPath,
                    ReleaseLayoutValidator.ReadClientVersion(root));
        }

        public static IList<string> BuildJvmArguments(LauncherSettings settings, string nativesDirectory,
                IList<string> classpath)
        {
            int memory = settings == null ? 2 : settings.MemoryGb;
            if (!LauncherConstants.MemoryChoices.Contains(memory)) memory = 2;
            return new List<string>
            {
                "-Xms" + memory.ToString(CultureInfo.InvariantCulture) + "G",
                "-Xmx" + memory.ToString(CultureInfo.InvariantCulture) + "G",
                "-XX:+DisableExplicitGC",
                "-Djava.library.path=" + Path.GetFullPath(nativesDirectory),
                "-cp",
                string.Join(";", classpath.Select(Path.GetFullPath).ToArray()),
                LauncherConstants.MainClass
            };
        }

        public static IList<string> BuildClientArguments(string gameDirectory, string assetsDirectory)
        {
            return new List<string>
            {
                "--accessToken", LauncherConstants.PlaceholderToken,
                "--version", LauncherConstants.MinecraftVersion,
                "--username", LauncherConstants.PlaceholderUsername,
                "--uuid", LauncherConstants.PlaceholderUuid,
                "--gameDir", Path.GetFullPath(gameDirectory),
                "--assetsDir", Path.GetFullPath(assetsDirectory),
                "--assetIndex", LauncherConstants.AssetIndex,
                "--tweakClass", LauncherConstants.TweakClass
            };
        }

        private static LaunchSpec CreateSpec(string javaExecutable, IList<string> classpath,
                string nativesDirectory, string assetsDirectory, string gameDirectory,
                LauncherSettings settings, string workingDirectory, string logPath, string clientVersion)
        {
            string fullGame = Path.GetFullPath(gameDirectory);
            string fullLog = string.IsNullOrWhiteSpace(logPath)
                    ? Path.Combine(Path.GetTempPath(), "phiclient-client.log")
                    : Path.GetFullPath(logPath);
            LaunchSpec spec = new LaunchSpec
            {
                ExecutablePath = Path.GetFullPath(javaExecutable),
                Arguments = new List<string>(),
                WorkingDirectory = Path.GetFullPath(workingDirectory),
                GameDirectory = fullGame,
                LogPath = fullLog,
                DebugConsole = settings != null && settings.DebugConsole,
                ReleaseRoot = Path.GetFullPath(workingDirectory),
                ClientVersion = clientVersion ?? string.Empty
            };
            foreach (string argument in BuildJvmArguments(settings, nativesDirectory, classpath))
                spec.Arguments.Add(argument);
            foreach (string argument in BuildClientArguments(fullGame, assetsDirectory))
                spec.Arguments.Add(argument);
            return spec;
        }
    }

    public sealed class LaunchException : LauncherException
    {
        public LaunchException(string message) : base(message) { }
        public LaunchException(string message, Exception inner) : base(message, inner) { }
    }

    /// <summary>Recognizes a complete manual release directory and reads optional client metadata.</summary>
    public static class ReleaseLayoutValidator
    {
        public static bool IsReleaseDirectory(string root)
        {
            if (string.IsNullOrWhiteSpace(root) || !Directory.Exists(root)) return false;
            return File.Exists(Path.Combine(root, "minecraft", "PhiClient.jar"))
                    && File.Exists(Path.Combine(root, "minecraft", "1.8.9.jar"))
                    && Directory.Exists(Path.Combine(root, "libraries"))
                    && Directory.Exists(Path.Combine(root, "natives"))
                    && Directory.Exists(Path.Combine(root, "assets"));
        }

        public static string ReadClientVersion(string root)
        {
            string metadata = Path.Combine(root, "client-metadata.json");
            if (!File.Exists(metadata)) metadata = Path.Combine(root, "minecraft", "client-metadata.json");
            if (File.Exists(metadata))
            {
                try
                {
                    Dictionary<string, object> obj = MiniJson.ParseObject(File.ReadAllBytes(metadata),
                            "client metadata");
                    string version = JsonAccess.OptionalString(obj, "clientVersion", string.Empty);
                    PhiVersion parsed;
                    if (PhiVersion.TryParse(version, out parsed)) return version;
                }
                catch (Exception) { }
            }

            string jar = Path.Combine(root, "minecraft", "PhiClient.jar");
            if (File.Exists(jar))
            {
                try
                {
                    using (ZipArchive archive = ZipFile.OpenRead(jar))
                    {
                        ZipArchiveEntry entry = archive.GetEntry("META-INF/MANIFEST.MF");
                        if (entry != null)
                        {
                            using (Stream stream = entry.Open())
                            using (StreamReader reader = new StreamReader(stream, Encoding.UTF8))
                            {
                                string line;
                                while ((line = reader.ReadLine()) != null)
                                {
                                    if (line.StartsWith("Implementation-Version:", StringComparison.OrdinalIgnoreCase))
                                    {
                                        string value = line.Substring(line.IndexOf(':') + 1).Trim();
                                        PhiVersion parsed;
                                        if (PhiVersion.TryParse(value, out parsed)) return value;
                                    }
                                }
                            }
                        }
                    }
                }
                catch (Exception) { }
            }
            return LauncherConstants.ClientVersion;
        }
    }

    /// <summary>Finds a usable release directory for the local-launch checkpoint and development workflow.</summary>
    public static class ExistingReleaseLocator
    {
        public static string Find(string explicitDirectory, string executableDirectory)
        {
            if (!string.IsNullOrWhiteSpace(explicitDirectory))
            {
                string explicitFull = Path.GetFullPath(explicitDirectory);
                if (!ReleaseLayoutValidator.IsReleaseDirectory(explicitFull))
                    throw new LaunchException("The requested release directory is incomplete: " + explicitFull);
                return explicitFull;
            }

            string environment = Environment.GetEnvironmentVariable("PHICLIENT_RELEASE_DIR");
            if (!string.IsNullOrWhiteSpace(environment) && ReleaseLayoutValidator.IsReleaseDirectory(environment))
                return Path.GetFullPath(environment);

            DirectoryInfo current = new DirectoryInfo(Path.GetFullPath(executableDirectory));
            while (current != null)
            {
                string candidate = Path.Combine(current.FullName, "build", "release", "PhiClient");
                if (ReleaseLayoutValidator.IsReleaseDirectory(candidate)) return Path.GetFullPath(candidate);
                current = current.Parent;
            }
            return string.Empty;
        }
    }

    /// <summary>Locates and validates Java 8 runtimes, including the bundled runtime pack.</summary>
    public sealed class JavaLocator
    {
        private readonly LauncherPaths paths;
        private readonly FileLogger logger;
        private readonly Func<string, JavaProbeResult> probe;

        public JavaLocator(LauncherPaths paths, FileLogger logger)
            : this(paths, logger, ProbeJava8)
        {
        }

        public JavaLocator(LauncherPaths paths, FileLogger logger, Func<string, JavaProbeResult> probe)
        {
            this.paths = paths;
            this.logger = logger;
            this.probe = probe ?? ProbeJava8;
        }

        public JavaProbeResult Resolve(LauncherSettings settings, bool debug, string bundledJavaRoot)
        {
            settings = settings ?? SettingsCodec.CreateDefaults();
            string mode = settings.JavaMode ?? "bundled";
            if (string.Equals(mode, "custom", StringComparison.OrdinalIgnoreCase))
            {
                if (string.IsNullOrWhiteSpace(settings.CustomJavaPath))
                    return Failure("No custom Java executable is selected.");
                JavaProbeResult custom = ValidateForLaunch(settings.CustomJavaPath, debug);
                if (!custom.IsUsable) return custom;
                return custom;
            }

            if (string.Equals(mode, "bundled", StringComparison.OrdinalIgnoreCase))
            {
                string root = !string.IsNullOrWhiteSpace(bundledJavaRoot)
                        ? bundledJavaRoot : FindBundledPackRoot();
                JavaProbeResult bundled = ProbeBundled(root, debug);
                if (bundled.IsUsable) return bundled;
                logger.Warn("Bundled Java 8 is unavailable; searching the system: " + bundled.Error);
            }

            List<string> candidates = FindSystemCandidates();
            foreach (string candidate in candidates)
            {
                JavaProbeResult result = ValidateForLaunch(candidate, debug);
                if (result.IsUsable) return result;
            }
            return Failure("No Java 8 installation was found. Install Java 8 or repair the bundled runtime pack.");
        }

        public JavaProbeResult ProbeBundled(string runtimeRoot, bool debug)
        {
            if (string.IsNullOrWhiteSpace(runtimeRoot))
                return Failure("Bundled runtime path is unavailable.");
            string javaExe = Path.Combine(runtimeRoot, "bin", "java.exe");
            JavaProbeResult probeResult = probe(javaExe);
            if (!probeResult.IsUsable) return probeResult;
            string preferred = ChooseExecutable(javaExe, debug);
            return new JavaProbeResult
            {
                ExecutablePath = preferred,
                IsUsable = true,
                IsJava8 = true,
                VersionText = probeResult.VersionText,
                Error = string.Empty
            };
        }

        public JavaProbeResult ValidateForLaunch(string javaPath, bool debug)
        {
            string normalized = NormalizeJavaPath(javaPath);
            string probePath = normalized.EndsWith("javaw.exe", StringComparison.OrdinalIgnoreCase)
                    ? Path.Combine(Path.GetDirectoryName(normalized), "java.exe") : normalized;
            JavaProbeResult result = probe(probePath);
            if (!result.IsUsable) return result;
            return new JavaProbeResult
            {
                ExecutablePath = ChooseExecutable(normalized, debug),
                IsUsable = true,
                IsJava8 = true,
                VersionText = result.VersionText,
                Error = string.Empty
            };
        }

        public static JavaProbeResult ProbeJava8(string candidate)
        {
            JavaProbeResult result = new JavaProbeResult { ExecutablePath = candidate ?? string.Empty };
            try
            {
                string executable = NormalizeJavaPath(candidate);
                if (executable.EndsWith("javaw.exe", StringComparison.OrdinalIgnoreCase))
                {
                    executable = Path.Combine(Path.GetDirectoryName(executable), "java.exe");
                }
                result.ExecutablePath = executable;
                if (string.IsNullOrWhiteSpace(executable) || !File.Exists(executable))
                {
                    result.Error = "Java executable does not exist.";
                    return result;
                }

                ProcessStartInfo info = new ProcessStartInfo
                {
                    FileName = executable,
                    Arguments = "-version",
                    UseShellExecute = false,
                    CreateNoWindow = true,
                    RedirectStandardOutput = true,
                    RedirectStandardError = true,
                    WorkingDirectory = Path.GetDirectoryName(executable)
                };
                using (Process process = Process.Start(info))
                {
                    Task<string> stdout = process.StandardOutput.ReadToEndAsync();
                    Task<string> stderr = process.StandardError.ReadToEndAsync();
                    if (!process.WaitForExit(5000))
                    {
                        try { process.Kill(); } catch { }
                        result.Error = "Java version probe timed out.";
                        return result;
                    }
                    Task.WaitAll(new Task[] { stdout, stderr }, 2000);
                    string output = (stdout.Status == TaskStatus.RanToCompletion ? stdout.Result : string.Empty)
                            + Environment.NewLine
                            + (stderr.Status == TaskStatus.RanToCompletion ? stderr.Result : string.Empty);
                    result.VersionText = output.Trim();
                    result.IsJava8 = IsJava8VersionText(output);
                    result.IsUsable = result.IsJava8;
                    if (!result.IsJava8) result.Error = "Java 8 is required; detected: " + FirstLine(result.VersionText);
                    return result;
                }
            }
            catch (Exception error)
            {
                result.Error = "Could not run Java: " + error.Message;
                return result;
            }
        }

        public static bool IsJava8VersionText(string text)
        {
            if (string.IsNullOrEmpty(text)) return false;
            return Regex.IsMatch(text, @"\b1\.8(?:\.|_|""|\s|$)", RegexOptions.IgnoreCase)
                    || text.IndexOf("version \"1.8", StringComparison.OrdinalIgnoreCase) >= 0;
        }

        public static string ChooseExecutable(string javaPath, bool debug)
        {
            string normalized = NormalizeJavaPath(javaPath);
            if (debug) return normalized.EndsWith("java.exe", StringComparison.OrdinalIgnoreCase)
                    ? normalized : Path.Combine(Path.GetDirectoryName(normalized) ?? string.Empty, "java.exe");
            if (normalized.EndsWith("javaw.exe", StringComparison.OrdinalIgnoreCase)) return normalized;
            string javaw = Path.Combine(Path.GetDirectoryName(normalized) ?? string.Empty, "javaw.exe");
            return File.Exists(javaw) ? javaw : normalized;
        }

        public static string NormalizeJavaPath(string candidate)
        {
            if (string.IsNullOrWhiteSpace(candidate)) return string.Empty;
            string path = Environment.ExpandEnvironmentVariables(candidate.Trim().Trim('"'));
            if (Directory.Exists(path))
            {
                string binExe = Path.Combine(path, "bin", "java.exe");
                if (File.Exists(binExe)) return Path.GetFullPath(binExe);
            }
            if (string.Equals(Path.GetFileName(path), "java", StringComparison.OrdinalIgnoreCase)
                    || string.Equals(Path.GetFileName(path), "javaw", StringComparison.OrdinalIgnoreCase))
            {
                string exe = path + ".exe";
                if (File.Exists(exe)) return Path.GetFullPath(exe);
            }
            return Path.GetFullPath(path);
        }

        private List<string> FindSystemCandidates()
        {
            List<string> candidates = new List<string>();
            string javaHome = Environment.GetEnvironmentVariable("JAVA_HOME");
            if (!string.IsNullOrWhiteSpace(javaHome)) candidates.Add(Path.Combine(javaHome, "bin", "java.exe"));

            string pathVariable = Environment.GetEnvironmentVariable("PATH") ?? string.Empty;
            foreach (string part in pathVariable.Split(new char[] { ';' }, StringSplitOptions.RemoveEmptyEntries))
            {
                if (!string.IsNullOrWhiteSpace(part)) candidates.Add(Path.Combine(part.Trim(), "java.exe"));
            }

            string[] registryPaths = new string[]
            {
                @"SOFTWARE\JavaSoft\JRE\1.8",
                @"SOFTWARE\JavaSoft\JDK\1.8",
                @"SOFTWARE\WOW6432Node\JavaSoft\JRE\1.8",
                @"SOFTWARE\WOW6432Node\JavaSoft\JDK\1.8"
            };
            foreach (string registryPath in registryPaths)
            {
                try
                {
                    using (RegistryKey key = Registry.LocalMachine.OpenSubKey(registryPath))
                    {
                        if (key == null) continue;
                        string home = key.GetValue("JavaHome") as string;
                        if (!string.IsNullOrWhiteSpace(home)) candidates.Add(Path.Combine(home, "bin", "java.exe"));
                    }
                }
                catch (Exception) { }
            }

            string[] roots = new string[]
            {
                Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles),
                Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), ".jdks"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), ".gradle", "jdks")
            };
            string[] vendors = new string[] { "Java", "Eclipse Adoptium", "Amazon Corretto", "Zulu", "BellSoft" };
            foreach (string root in roots)
            {
                if (string.IsNullOrWhiteSpace(root) || !Directory.Exists(root)) continue;
                if (Path.GetFileName(root).StartsWith(".", StringComparison.Ordinal))
                {
                    try
                    {
                        foreach (string child in Directory.GetDirectories(root))
                            candidates.Add(Path.Combine(child, "bin", "java.exe"));
                    }
                    catch (IOException) { } catch (UnauthorizedAccessException) { }
                    continue;
                }
                foreach (string vendor in vendors)
                {
                    string vendorRoot = Path.Combine(root, vendor);
                    if (!Directory.Exists(vendorRoot)) continue;
                    try
                    {
                        foreach (string child in Directory.GetDirectories(vendorRoot))
                            candidates.Add(Path.Combine(child, "bin", "java.exe"));
                    }
                    catch (IOException) { } catch (UnauthorizedAccessException) { }
                }
            }
            return candidates.Distinct(StringComparer.OrdinalIgnoreCase)
                    .Where(File.Exists)
                    .ToList();
        }

        private static string FirstLine(string text)
        {
            if (string.IsNullOrEmpty(text)) return "no version output";
            int newline = text.IndexOfAny(new char[] { '\r', '\n' });
            return newline >= 0 ? text.Substring(0, newline) : text;
        }

        private static JavaProbeResult Failure(string message)
        {
            return new JavaProbeResult { Error = message, ExecutablePath = string.Empty };
        }

        private string FindBundledPackRoot()
        {
            string fixedPath = paths.PathForPack(LauncherConstants.BundledJavaId);
            if (Directory.Exists(fixedPath)) return fixedPath;
            if (Directory.Exists(paths.PacksDirectory))
            {
                string[] candidates = Directory.GetDirectories(paths.PacksDirectory, "java8-win64-*");
                Array.Sort(candidates, StringComparer.OrdinalIgnoreCase);
                for (int i = candidates.Length - 1; i >= 0; i--)
                {
                    if (File.Exists(Path.Combine(candidates[i], "bin", "java.exe"))) return candidates[i];
                }
            }
            return fixedPath;
        }
    }
}
