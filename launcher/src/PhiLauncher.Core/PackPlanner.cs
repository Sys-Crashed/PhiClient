using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;

namespace PhiLauncher.Core
{
    /// <summary>Persists the active and previous installation pointers as one atomic JSON file.</summary>
    public sealed class ActiveStateStore
    {
        private readonly LauncherPaths paths;
        private readonly FileLogger logger;

        public ActiveStateStore(LauncherPaths paths, FileLogger logger)
        {
            this.paths = paths;
            this.logger = logger;
        }

        public ActiveState Load()
        {
            if (!File.Exists(paths.ActiveFile)) return null;
            try
            {
                return Decode(File.ReadAllBytes(paths.ActiveFile));
            }
            catch (Exception error)
            {
                if (!(error is FormatException) && !(error is IOException)
                        && !(error is UnauthorizedAccessException))
                {
                    throw;
                }
                string backup = paths.ActiveFile + ".corrupt-"
                        + DateTime.UtcNow.ToString("yyyyMMddTHHmmssfff", CultureInfo.InvariantCulture) + ".bak";
                try { File.Copy(paths.ActiveFile, backup, true); } catch (IOException) { } catch (UnauthorizedAccessException) { }
                logger.Error("active.json was invalid and has been backed up to " + backup, error);
                return null;
            }
        }

        public void Save(ActiveState state)
        {
            if (state == null) throw new ArgumentNullException("state");
            AtomicFile.WriteText(paths.ActiveFile, Encode(state));
        }

        public static string Encode(ActiveState state)
        {
            Dictionary<string, object> root = new Dictionary<string, object>(StringComparer.Ordinal)
            {
                { "schemaVersion", 1 }
            };
            if (state.Active != null) root["active"] = InstallToDictionary(state.Active);
            if (state.Previous != null) root["previous"] = InstallToDictionary(state.Previous);
            return JsonWrite.Serialize(root, true);
        }

        public static ActiveState Decode(byte[] utf8)
        {
            Dictionary<string, object> root = MiniJson.ParseObject(utf8, "active.json");
            int schema = JsonAccess.OptionalInt(root, "schemaVersion", 0);
            if (schema != 1) throw new FormatException("Unsupported active.json schemaVersion.");
            ActiveState state = new ActiveState { SchemaVersion = 1 };
            object activeValue;
            if (root.TryGetValue("active", out activeValue) && activeValue != null)
            {
                state.Active = InstallFromDictionary(MiniJson.AsObject(activeValue, "active"));
            }
            object previousValue;
            if (root.TryGetValue("previous", out previousValue) && previousValue != null)
            {
                state.Previous = InstallFromDictionary(MiniJson.AsObject(previousValue, "previous"));
            }
            return state;
        }

        private static Dictionary<string, object> InstallToDictionary(ActiveInstall install)
        {
            List<object> packs = new List<object>();
            foreach (PackManifest pack in install.Packs)
            {
                List<object> files = new List<object>();
                foreach (PackFile file in pack.Files)
                {
                    files.Add(new Dictionary<string, object>(StringComparer.Ordinal)
                    {
                        { "path", file.Path },
                        { "size", file.Size },
                        { "sha256", file.Sha256 }
                    });
                }
                packs.Add(new Dictionary<string, object>(StringComparer.Ordinal)
                {
                    { "id", pack.Id },
                    { "version", pack.Version },
                    { "size", pack.Size },
                    { "sha256", pack.Sha256 },
                    { "downloadUrl", pack.DownloadUrl },
                    { "extractDir", pack.ExtractDir },
                    { "files", files }
                });
            }

            List<object> classpath = new List<object>();
            foreach (ClasspathEntry entry in install.Classpath)
            {
                classpath.Add(new Dictionary<string, object>(StringComparer.Ordinal)
                {
                    { "packId", entry.PackId },
                    { "path", entry.Path }
                });
            }
            Dictionary<string, object> notes = new Dictionary<string, object>(StringComparer.Ordinal);
            foreach (KeyValuePair<string, string> pair in install.ReleaseNotes)
            {
                notes[pair.Key] = pair.Value;
            }
            return new Dictionary<string, object>(StringComparer.Ordinal)
            {
                { "clientVersion", install.ClientVersion },
                { "gameVersion", install.GameVersion },
                { "channel", install.Channel },
                { "installedAt", install.InstalledAt },
                { "packs", packs },
                { "classpath", classpath },
                { "releaseNotes", notes }
            };
        }

        private static ActiveInstall InstallFromDictionary(Dictionary<string, object> obj)
        {
            ActiveInstall install = new ActiveInstall
            {
                ClientVersion = JsonAccess.OptionalString(obj, "clientVersion", string.Empty),
                GameVersion = JsonAccess.OptionalString(obj, "gameVersion", LauncherConstants.MinecraftVersion),
                Channel = JsonAccess.OptionalString(obj, "channel", LauncherConstants.StableChannel),
                InstalledAt = JsonAccess.OptionalString(obj, "installedAt", string.Empty)
            };
            PhiVersion ignored;
            if (!PhiVersion.TryParse(install.ClientVersion, out ignored))
                throw new FormatException("active.json clientVersion is invalid.");

            foreach (object item in JsonAccess.OptionalArray(obj, "packs"))
            {
                Dictionary<string, object> packObj = MiniJson.AsObject(item, "active pack");
                PackManifest pack = new PackManifest
                {
                    Id = JsonAccess.OptionalString(packObj, "id", string.Empty),
                    Version = JsonAccess.OptionalString(packObj, "version", string.Empty),
                    Size = JsonAccess.OptionalLong(packObj, "size", -1),
                    Sha256 = JsonAccess.OptionalString(packObj, "sha256", string.Empty),
                    DownloadUrl = JsonAccess.OptionalString(packObj, "downloadUrl", string.Empty),
                    ExtractDir = JsonAccess.OptionalString(packObj, "extractDir", string.Empty)
                };
                foreach (object fileItem in JsonAccess.OptionalArray(packObj, "files"))
                {
                    Dictionary<string, object> fileObj = MiniJson.AsObject(fileItem, "active pack file");
                    pack.Files.Add(new PackFile
                    {
                        Path = JsonAccess.OptionalString(fileObj, "path", string.Empty),
                        Size = JsonAccess.OptionalLong(fileObj, "size", -1),
                        Sha256 = JsonAccess.OptionalString(fileObj, "sha256", string.Empty)
                    });
                }
                install.Packs.Add(pack);
            }

            foreach (object item in JsonAccess.OptionalArray(obj, "classpath"))
            {
                Dictionary<string, object> entryObj = MiniJson.AsObject(item, "active classpath");
                install.Classpath.Add(new ClasspathEntry
                {
                    PackId = JsonAccess.OptionalString(entryObj, "packId", string.Empty),
                    Path = JsonAccess.OptionalString(entryObj, "path", string.Empty)
                });
            }

            object notesValue;
            if (obj.TryGetValue("releaseNotes", out notesValue) && notesValue != null)
            {
                Dictionary<string, object> notes = MiniJson.AsObject(notesValue, "active releaseNotes");
                foreach (KeyValuePair<string, object> pair in notes)
                {
                    if (pair.Value is string) install.ReleaseNotes[pair.Key] = (string)pair.Value;
                }
            }
            return install;
        }
    }

    /// <summary>Verifies immutable pack files and produces targeted repair reports.</summary>
    public sealed class InstallationVerifier
    {
        private readonly LauncherPaths paths;

        public InstallationVerifier(LauncherPaths paths)
        {
            this.paths = paths;
        }

        public VerificationReport Verify(ActiveState state)
        {
            if (state == null || state.Active == null)
            {
                return new VerificationReport
                {
                    IsValid = false,
                    Issues = new List<string> { "No active client installation." }
                };
            }
            return Verify(state.Active);
        }

        public VerificationReport Verify(ActiveInstall install)
        {
            VerificationReport report = new VerificationReport();
            if (install == null)
            {
                report.IsValid = false;
                report.Issues.Add("No installation is available.");
                return report;
            }
            foreach (PackManifest pack in install.Packs)
            {
                PackVerification result = VerifyPack(pack);
                report.Packs.Add(result);
                if (!result.Valid)
                {
                    report.Issues.Add("Pack " + pack.Id + " is missing or corrupt.");
                }
            }
            report.IsValid = report.Issues.Count == 0 && install.Packs.Count > 0;
            return report;
        }

        public PackVerification VerifyPack(PackManifest pack)
        {
            PackVerification result = new PackVerification { PackId = pack.Id };
            string directory;
            try
            {
                directory = paths.PathForPack(pack.Id);
            }
            catch (ArgumentException)
            {
                result.Exists = false;
                return result;
            }
            result.Exists = Directory.Exists(directory);
            if (!result.Exists) return result;

            foreach (PackFile file in pack.Files)
            {
                string fullPath;
                if (!PathSafety.TryResolveUnderRoot(directory, file.Path, out fullPath))
                {
                    result.CorruptFiles.Add(file.Path);
                    continue;
                }
                if (!File.Exists(fullPath))
                {
                    result.MissingFiles.Add(file.Path);
                    continue;
                }
                FileInfo info = new FileInfo(fullPath);
                if (info.Length != file.Size || !HashUtil.FixedTimeEquals(HashUtil.Sha256File(fullPath), file.Sha256))
                {
                    result.CorruptFiles.Add(file.Path);
                }
            }
            result.Valid = result.Exists && result.MissingFiles.Count == 0 && result.CorruptFiles.Count == 0;
            return result;
        }
    }

    /// <summary>Builds the minimal download, repair, keep, and cleanup plan for a target feed.</summary>
    public static class PackPlanner
    {
        public static ActiveInstall BuildInstall(ClientFeed feed, DateTimeOffset installedAt)
        {
            ActiveInstall install = new ActiveInstall
            {
                ClientVersion = feed.ClientVersion,
                GameVersion = LauncherConstants.MinecraftVersion,
                Channel = feed.Channel,
                InstalledAt = installedAt.ToUniversalTime().ToString("o", CultureInfo.InvariantCulture),
                Packs = feed.Packs.Select(p => p.Clone()).ToList(),
                Classpath = feed.Classpath.Select(c => new ClasspathEntry
                    {
                        PackId = c.PackId,
                        Path = c.Path
                    }).ToList(),
                ReleaseNotes = new Dictionary<string, string>(feed.ReleaseNotes)
            };
            return install;
        }

        public static InstallPlan Plan(ActiveState currentState, ClientFeed targetFeed,
                VerificationReport currentVerification, bool forceRedownload)
        {
            if (targetFeed == null) throw new ArgumentNullException("targetFeed");
            InstallPlan plan = new InstallPlan
            {
                CurrentState = currentState,
                TargetFeed = targetFeed
            };
            ActiveInstall current = currentState == null ? null : currentState.Active;
            Dictionary<string, PackManifest> currentById = new Dictionary<string, PackManifest>(StringComparer.Ordinal);
            if (current != null)
            {
                foreach (PackManifest pack in current.Packs)
                {
                    if (!currentById.ContainsKey(pack.Id)) currentById[pack.Id] = pack;
                }
            }
            HashSet<string> targetIds = new HashSet<string>(targetFeed.Packs.Select(p => p.Id), StringComparer.Ordinal);
            HashSet<string> previousIds = currentState == null || currentState.Previous == null
                    ? new HashSet<string>(StringComparer.Ordinal)
                    : new HashSet<string>(currentState.Previous.Packs.Select(p => p.Id), StringComparer.Ordinal);

            foreach (PackManifest target in targetFeed.Packs)
            {
                PackManifest existing;
                if (!forceRedownload && currentById.TryGetValue(target.Id, out existing)
                        && HashUtil.FixedTimeEquals(existing.Sha256, target.Sha256))
                {
                    bool valid = currentVerification != null && currentVerification.IsValid
                            || currentVerification != null && currentVerification.Packs.Any(
                                    p => p.PackId == target.Id && p.Valid);
                    if (valid)
                    {
                        plan.Actions.Add(new PlannedPackAction { Pack = target.Clone(), Kind = PackActionKind.Keep });
                    }
                    else
                    {
                        plan.Actions.Add(new PlannedPackAction { Pack = target.Clone(), Kind = PackActionKind.Repair });
                        plan.TotalDownloadBytes = checked(plan.TotalDownloadBytes + target.Size);
                        plan.IsRepair = true;
                    }
                }
                else
                {
                    plan.Actions.Add(new PlannedPackAction { Pack = target.Clone(), Kind = PackActionKind.Download });
                    plan.TotalDownloadBytes = checked(plan.TotalDownloadBytes + target.Size);
                }
            }

            foreach (PackManifest old in current == null ? new List<PackManifest>() : current.Packs)
            {
                if (!targetIds.Contains(old.Id) && !previousIds.Contains(old.Id))
                {
                    plan.PackIdsToRemove.Add(old.Id);
                }
            }
            if (plan.Actions.All(a => a.Kind == PackActionKind.Keep && !forceRedownload))
            {
                plan.IsRepair = false;
            }
            return plan;
        }
    }
}
