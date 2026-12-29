using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using PhiLauncher.Core;

namespace PhiLauncher.Core.Tests
{
    /// <summary>Generates deterministic signed feed fixtures for local contract validation.</summary>
    public static class FixtureGenerator
    {
        public static void Generate(string privateKeyXml, string schemaRoot, string fixtureRoot)
        {
            ClientFeed client = BuildClientFeed();
            client.Signature = FeedSigner.SignClient(client, privateKeyXml);
            LauncherFeed launcher = BuildLauncherFeed();
            launcher.Signature = FeedSigner.SignLauncher(launcher, privateKeyXml);
            Directory.CreateDirectory(fixtureRoot);
            File.WriteAllText(Path.Combine(fixtureRoot, "client-stable.json"),
                    FeedCodec.ClientToJson(client), new UTF8Encoding(false));
            File.WriteAllText(Path.Combine(fixtureRoot, "launcher-stable.json"),
                    FeedCodec.LauncherToJson(launcher), new UTF8Encoding(false));
            LauncherSettings settings = SettingsCodec.CreateDefaults();
            settings.Theme = "dark";
            settings.Language = "en_US";
            settings.MemoryGb = 4;
            settings.LocalReleaseDirectory = @"C:\Users\Player\PhiClient";
            File.WriteAllText(Path.Combine(fixtureRoot, "settings-valid.json"),
                    SettingsCodec.ToJson(settings), new UTF8Encoding(false));
        }

        private static ClientFeed BuildClientFeed()
        {
            ClientFeed feed = new ClientFeed
            {
                SchemaVersion = 1,
                Channel = "stable",
                ClientVersion = "0.5.1",
                MinimumLauncherVersion = "0.1.0",
                PublishedAt = "2026-12-27T12:00:00Z",
                BaseUrl = "https://github.com/Sys-Crashed/PhiClient/releases/download/launcher-client-v0.5.1/",
                ReleaseNotes = new Dictionary<string, string>
                {
                    { "en_US", "Zoom module, title screen fullscreen fix, and GUI scale clarity improvements." },
                    { "zh_CN", "新增 Zoom 模块，修复标题页全屏与 GUI Scale 清晰度。" },
                    { "ja_JP", "Zoom モジュール、タイトル画面の全画面修正、GUI 倍率の鮮明度改善。" }
                }
            };
            AddPack(feed, "java8-win64", "1.8.0_472", "java", new string[] { "bin/java.exe", "bin/javaw.exe" });
            AddPack(feed, "assets-1.8", "1.8", "assets", new string[] { "indexes/1.8.json" });
            AddPack(feed, "natives-1.8.9-win64", "1.8.9", "natives", new string[] { "lwjgl64.dll", "OpenAL64.dll" });
            AddPack(feed, "libraries-1.8.9", "1.8.9", "libraries",
                    new string[] { "launchwrapper-1.11.jar", "mixin-0.7.11-SNAPSHOT.jar", "lwjgl-phi.jar" });
            AddPack(feed, "base-1.8.9", "1.8.9", "minecraft", new string[] { "1.8.9.jar" });
            AddPack(feed, "client-0-5-1", "0.5.1", "minecraft", new string[] { "PhiClient.jar" });
            feed.Classpath.Add(new ClasspathEntry { PackId = "libraries-1.8.9", Path = "launchwrapper-1.11.jar" });
            feed.Classpath.Add(new ClasspathEntry { PackId = "libraries-1.8.9", Path = "mixin-0.7.11-SNAPSHOT.jar" });
            feed.Classpath.Add(new ClasspathEntry { PackId = "libraries-1.8.9", Path = "lwjgl-phi.jar" });
            feed.Classpath.Add(new ClasspathEntry { PackId = "base-1.8.9", Path = "1.8.9.jar" });
            feed.Classpath.Add(new ClasspathEntry { PackId = "client-0-5-1", Path = "PhiClient.jar" });
            return feed;
        }

        private static LauncherFeed BuildLauncherFeed()
        {
            return new LauncherFeed
            {
                SchemaVersion = 1,
                Channel = "stable",
                LauncherVersion = LauncherConstants.LauncherVersion,
                MinimumVersion = "0.1.0",
                PublishedAt = "2026-12-27T12:00:00Z",
                DownloadUrl = "https://github.com/Sys-Crashed/PhiClient/releases/download/launcher-v0.1.1/PhiLauncher.exe",
                Size = 10586112,
                Sha256 = HashUtil.Sha256Hex("fixture-PhiLauncher-0.1.1"),
                ReleaseNotes = new Dictionary<string, string>
                {
                    { "en_US", "Initial WPF launcher with verified packs, repair, rollback, and self-update." },
                    { "zh_CN", "首个 WPF 启动器，支持校验更新、修复、回滚与自更新。" },
                    { "ja_JP", "検証付き Pack、修復、ロールバック、自己更新に対応した初版 WPF ランチャー。" }
                }
            };
        }

        private static void AddPack(ClientFeed feed, string id, string version, string extractDir,
                string[] paths)
        {
            PackManifest pack = new PackManifest
            {
                Id = id,
                Version = version,
                ExtractDir = extractDir,
                DownloadUrl = "packs/" + id + "-" + version + ".zip",
                Files = new List<PackFile>()
            };
            long archiveSize = 128;
            foreach (string path in paths)
            {
                byte[] content = Encoding.UTF8.GetBytes(id + ":" + version + ":" + path);
                pack.Files.Add(new PackFile
                {
                    Path = path,
                    Size = content.Length,
                    Sha256 = HashUtil.Sha256Hex(content)
                });
                archiveSize += content.Length;
            }
            pack.Size = archiveSize;
            pack.Sha256 = HashUtil.Sha256Hex(id + "|" + version + "|" + archiveSize);
            feed.Packs.Add(pack);
        }
    }
}
