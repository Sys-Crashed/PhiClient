using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using PhiLauncher.Core;

namespace PhiLauncher.Core.Tests
{
    /// <summary>Lightweight assertion harness requiring no external test framework.</summary>
    public sealed class TestSuite
    {
        private readonly List<string> failures = new List<string>();
        private int total;

        public string RepositoryRoot { get; private set; }
        public RSACryptoServiceProvider TestRsa { get; private set; }
        public string TestPrivateKeyXml { get; private set; }
        public string TestPublicKeyXml { get; private set; }

        public TestSuite()
        {
            RepositoryRoot = FindRepositoryRoot();
            TestRsa = new RSACryptoServiceProvider(2048);
            TestRsa.PersistKeyInCsp = false;
            TestPrivateKeyXml = TestRsa.ToXmlString(true);
            TestPublicKeyXml = TestRsa.ToXmlString(false);
        }

        public void Run(string name, Action test)
        {
            total++;
            Stopwatch stopwatch = Stopwatch.StartNew();
            try
            {
                test();
                Console.WriteLine("PASS  " + name);
            }
            catch (Exception error)
            {
                failures.Add(name + ": " + error);
                Console.WriteLine("FAIL  " + name + " -- " + error.Message);
            }
        }

        public int Finish()
        {
            Console.WriteLine();
            Console.WriteLine("Launcher checks: " + (total - failures.Count) + "/" + total + " passed.");
            if (failures.Count > 0)
            {
                Console.WriteLine();
                foreach (string failure in failures) Console.WriteLine(failure);
                return 1;
            }
            Console.WriteLine("ALL LAUNCHER CHECKS PASSED (" + total + " groups).");
            return 0;
        }

        public static void True(bool condition, string message)
        {
            if (!condition) throw new Exception(message);
        }

        public static void False(bool condition, string message)
        {
            True(!condition, message);
        }

        public static void Equal<T>(T expected, T actual, string message)
        {
            if (!EqualityComparer<T>.Default.Equals(expected, actual))
                throw new Exception(message + " Expected: " + expected + "; actual: " + actual);
        }

        public static void Equal(double expected, double actual, double tolerance, string message)
        {
            if (Math.Abs(expected - actual) > tolerance)
                throw new Exception(message + " Expected: " + expected + " +/- " + tolerance
                        + "; actual: " + actual);
        }

        public static void SequenceEqual<T>(IEnumerable<T> expected, IEnumerable<T> actual, string message)
        {
            if (!expected.SequenceEqual(actual))
                throw new Exception(message + " Expected: [" + string.Join(", ", expected)
                        + "]; actual: [" + string.Join(", ", actual) + "]");
        }

        public static TException Throws<TException>(Action action, string message)
            where TException : Exception
        {
            try { action(); }
            catch (TException error) { return error; }
            catch (Exception error)
            {
                throw new Exception(message + " Expected " + typeof(TException).Name
                        + "; actual " + error.GetType().Name + ": " + error.Message);
            }
            throw new Exception(message + " Expected " + typeof(TException).Name + " but nothing was thrown.");
        }

        public static async Task<TException> ThrowsAsync<TException>(Func<Task> action, string message)
            where TException : Exception
        {
            try { await action(); }
            catch (TException error) { return error; }
            catch (Exception error)
            {
                throw new Exception(message + " Expected " + typeof(TException).Name
                        + "; actual " + error.GetType().Name + ": " + error.Message);
            }
            throw new Exception(message + " Expected " + typeof(TException).Name + " but nothing was thrown.");
        }

        public static void RunAsync(Func<Task> test)
        {
            Task task = Task.Run(test);
            if (!task.Wait(120000)) throw new TimeoutException("Asynchronous test timed out.");
        }

        public TempWorkspace CreateWorkspace(string name)
        {
            return new TempWorkspace(name);
        }

        public ClientFeed CreateFeed(string version, string baseUrl, string note)
        {
            ClientFeed feed = new ClientFeed
            {
                SchemaVersion = 1,
                Channel = LauncherConstants.StableChannel,
                ClientVersion = version,
                MinimumLauncherVersion = "0.1.0",
                PublishedAt = "2026-12-27T12:00:00Z",
                BaseUrl = baseUrl,
                ReleaseNotes = new Dictionary<string, string>
                {
                    { "en_US", note },
                    { "zh_CN", note },
                    { "ja_JP", note }
                }
            };
            return feed;
        }

        public PackManifest AddPack(ClientFeed feed, string servedDirectory, string packId, string version,
                string extractDir, IDictionary<string, byte[]> files)
        {
            string packDirectory = Path.Combine(servedDirectory, "packs");
            Directory.CreateDirectory(packDirectory);
            string archiveName = packId + "-" + version + ".zip";
            string archivePath = Path.Combine(packDirectory, archiveName);
            using (FileStream stream = new FileStream(archivePath, FileMode.Create, FileAccess.ReadWrite))
            using (System.IO.Compression.ZipArchive archive = new System.IO.Compression.ZipArchive(
                    stream, System.IO.Compression.ZipArchiveMode.Create, false))
            {
                foreach (KeyValuePair<string, byte[]> pair in files)
                {
                    System.IO.Compression.ZipArchiveEntry entry = archive.CreateEntry(
                            pair.Key.Replace('\\', '/'), System.IO.Compression.CompressionLevel.NoCompression);
                    using (Stream entryStream = entry.Open())
                    {
                        entryStream.Write(pair.Value, 0, pair.Value.Length);
                    }
                }
            }
            PackManifest pack = new PackManifest
            {
                Id = packId,
                Version = version,
                Size = new FileInfo(archivePath).Length,
                Sha256 = HashUtil.Sha256File(archivePath),
                DownloadUrl = "packs/" + archiveName,
                ExtractDir = extractDir,
                Files = new List<PackFile>()
            };
            foreach (KeyValuePair<string, byte[]> pair in files)
            {
                pack.Files.Add(new PackFile
                {
                    Path = pair.Key.Replace('\\', '/'),
                    Size = pair.Value.Length,
                    Sha256 = HashUtil.Sha256Hex(pair.Value)
                });
            }
            feed.Packs.Add(pack);
            return pack;
        }

        public ClientFeed BuildFullFeed(string version, string servedDirectory, string clientPayload,
                IList<PackManifest> reusablePacks)
        {
            string baseUrl = new Uri(servedDirectory.EndsWith(Path.DirectorySeparatorChar.ToString())
                    ? servedDirectory : servedDirectory + Path.DirectorySeparatorChar).AbsoluteUri;
            ClientFeed feed = CreateFeed(version, baseUrl, "Client " + version + " release notes.");
            Dictionary<string, PackManifest> reusable = reusablePacks == null
                    ? new Dictionary<string, PackManifest>(StringComparer.Ordinal)
                    : reusablePacks.ToDictionary(p => p.Id, StringComparer.Ordinal);
            PackManifest java = ExistingOrAdd(reusable, "java8-win64", "1.8", "java", servedDirectory,
                    new Dictionary<string, byte[]> { { "bin/java.exe", Encoding.UTF8.GetBytes("java") } });
            PackManifest assets = ExistingOrAdd(reusable, "assets-1.8", "1.8", "assets", servedDirectory,
                    new Dictionary<string, byte[]> { { "indexes/1.8.json", Encoding.UTF8.GetBytes("{}") } });
            PackManifest natives = ExistingOrAdd(reusable, "natives-1.8.9-win64", "1.8.9", "natives", servedDirectory,
                    new Dictionary<string, byte[]> { { "lwjgl64.dll", Encoding.UTF8.GetBytes("native") } });
            PackManifest libraries = ExistingOrAdd(reusable, "libraries-1.8.9", "1.8.9", "libraries", servedDirectory,
                    new Dictionary<string, byte[]>
                    {
                        { "a-library.jar", Encoding.UTF8.GetBytes("library-a") },
                        { "b-library.jar", Encoding.UTF8.GetBytes("library-b") }
                    });
            PackManifest basePack = ExistingOrAdd(reusable, "base-1.8.9", "1.8.9", "minecraft", servedDirectory,
                    new Dictionary<string, byte[]> { { "1.8.9.jar", Encoding.UTF8.GetBytes("minecraft") } });
            ClientFeed clientScratch = new ClientFeed { BaseUrl = feed.BaseUrl };
            PackManifest client = AddPack(clientScratch, servedDirectory, "client-" + version.Replace('.', '-'), version,
                    "minecraft", new Dictionary<string, byte[]>
                    {
                        { "PhiClient.jar", Encoding.UTF8.GetBytes(clientPayload) }
                    });
            feed.Packs.Add(java.Clone());
            feed.Packs.Add(assets.Clone());
            feed.Packs.Add(natives.Clone());
            feed.Packs.Add(libraries.Clone());
            feed.Packs.Add(basePack.Clone());
            feed.Packs.Add(client.Clone());
            feed.Classpath.Add(new ClasspathEntry { PackId = libraries.Id, Path = "a-library.jar" });
            feed.Classpath.Add(new ClasspathEntry { PackId = libraries.Id, Path = "b-library.jar" });
            feed.Classpath.Add(new ClasspathEntry { PackId = basePack.Id, Path = "1.8.9.jar" });
            feed.Classpath.Add(new ClasspathEntry { PackId = client.Id, Path = "PhiClient.jar" });
            return feed;
        }

        private PackManifest ExistingOrAdd(IDictionary<string, PackManifest> reusable, string id,
                string version, string extractDir, string servedDirectory, IDictionary<string, byte[]> files)
        {
            PackManifest existing;
            if (reusable.TryGetValue(id, out existing)) return existing;
            ClientFeed scratch = new ClientFeed { BaseUrl = string.Empty };
            return AddPack(scratch, servedDirectory, id, version, extractDir, files);
        }

        private static string FindRepositoryRoot()
        {
            DirectoryInfo current = new DirectoryInfo(AppDomain.CurrentDomain.BaseDirectory);
            while (current != null)
            {
                if (File.Exists(Path.Combine(current.FullName, "launcher", "PhiLauncher.sln"))
                        && Directory.Exists(Path.Combine(current.FullName, "src", "main", "java")))
                {
                    return current.FullName;
                }
                current = current.Parent;
            }
            return Directory.GetCurrentDirectory();
        }
    }

    /// <summary>Cross-platform temporary directory wrapper used only by local automated checks.</summary>
    public sealed class TempWorkspace : IDisposable
    {
        public string Root { get; private set; }
        public LauncherPaths Paths { get; private set; }
        public FileLogger Logger { get; private set; }

        public TempWorkspace(string name)
        {
            Root = Path.Combine(Path.GetTempPath(), "philauncher-" + name + "-" + Guid.NewGuid().ToString("N"));
            Directory.CreateDirectory(Root);
            string executable = Path.Combine(Root, "app");
            Directory.CreateDirectory(executable);
            Paths = LauncherPaths.Resolve(executable, Path.Combine(Root, "local"), true);
            Paths.EnsureCreated();
            Logger = new FileLogger(Path.Combine(Paths.LogsDirectory, "test.log"));
        }

        public void Dispose()
        {
            try
            {
                if (Directory.Exists(Root)) Directory.Delete(Root, true);
            }
            catch (IOException) { }
            catch (UnauthorizedAccessException) { }
        }
    }

    /// <summary>Fixed clock used to make transaction timestamps deterministic.</summary>
    public sealed class FixedClock : IClock
    {
        public DateTimeOffset UtcNow { get; set; }
        public FixedClock() { UtcNow = new DateTimeOffset(2026, 12, 27, 12, 0, 0, TimeSpan.Zero); }
    }

    /// <summary>Thread-safe synchronous progress collector for download telemetry checks.</summary>
    public sealed class CollectingProgress<T> : IProgress<T>
    {
        private readonly object gate = new object();
        private readonly List<T> values = new List<T>();

        public void Report(T value)
        {
            lock (gate) values.Add(value);
        }

        public T[] Snapshot()
        {
            lock (gate) return values.ToArray();
        }
    }

    /// <summary>Minimal loopback HTTP server for Range, interruption, and hash-corruption checks.</summary>
    public sealed class LoopbackHttpServer : IDisposable
    {
        private readonly TcpListener listener;
        private readonly Thread thread;
        private volatile bool running = true;
        private readonly object gate = new object();
        private readonly List<string> rangeHeaders = new List<string>();
        private int requestCount;

        public byte[] Content { get; set; }
        public bool SupportRange { get; set; }
        public int CloseAfterBytes { get; set; }
        public bool CorruptBody { get; set; }
        public int DelayMs { get; set; }
        public int RequestCount { get { return Thread.VolatileRead(ref requestCount); } }
        public int Port { get; private set; }

        public LoopbackHttpServer(byte[] content)
        {
            Content = content;
            SupportRange = true;
            CloseAfterBytes = -1;
            listener = new TcpListener(IPAddress.Loopback, 0);
            listener.Start();
            Port = ((IPEndPoint)listener.LocalEndpoint).Port;
            thread = new Thread(AcceptLoop);
            thread.IsBackground = true;
            thread.Start();
        }

        public string Url { get { return "http://127.0.0.1:" + Port + "/pack.zip"; } }

        public string[] GetRangeHeaders()
        {
            lock (gate) return rangeHeaders.ToArray();
        }

        private void AcceptLoop()
        {
            while (running)
            {
                TcpClient client = null;
                try
                {
                    client = listener.AcceptTcpClient();
                    ThreadPool.QueueUserWorkItem(delegate { Handle(client); });
                }
                catch (SocketException) { break; }
                catch (ObjectDisposedException) { break; }
            }
        }

        private void Handle(TcpClient client)
        {
            using (client)
            {
                try
                {
                    using (NetworkStream stream = client.GetStream())
                    using (StreamReader reader = new StreamReader(stream, Encoding.ASCII, false, 1024, true))
                    {
                        string requestLine = reader.ReadLine();
                        if (string.IsNullOrEmpty(requestLine)) return;
                        Interlocked.Increment(ref requestCount);
                        string range = null;
                        string line;
                        while (!string.IsNullOrEmpty((line = reader.ReadLine())))
                        {
                            if (line.StartsWith("Range:", StringComparison.OrdinalIgnoreCase))
                                range = line.Substring(line.IndexOf(':') + 1).Trim();
                        }
                        if (range != null)
                        {
                            lock (gate) rangeHeaders.Add(range);
                        }
                        int start = 0;
                        bool partial = false;
                        if (range != null && SupportRange && range.StartsWith("bytes=", StringComparison.OrdinalIgnoreCase))
                        {
                            string value = range.Substring(6).Trim();
                            int dash = value.IndexOf('-');
                            if (dash >= 0 && int.TryParse(value.Substring(0, dash), out start))
                            {
                                partial = start > 0;
                            }
                        }
                        if (start < 0 || start >= Content.Length)
                        {
                            WriteAscii(stream, "HTTP/1.1 416 Range Not Satisfiable\r\nConnection: close\r\n\r\n");
                            return;
                        }
                        int remaining = Content.Length - start;
                        int declaredLength = CloseAfterBytes >= 0 ? Math.Min(remaining, CloseAfterBytes) : remaining;
                        StringBuilder headers = new StringBuilder();
                        headers.Append(partial ? "HTTP/1.1 206 Partial Content\r\n" : "HTTP/1.1 200 OK\r\n");
                        headers.Append("Content-Length: ").Append(declaredLength).Append("\r\n");
                        headers.Append("Accept-Ranges: bytes\r\n");
                        if (partial)
                            headers.Append("Content-Range: bytes ").Append(start).Append('-')
                                    .Append(Content.Length - 1).Append('/').Append(Content.Length).Append("\r\n");
                        headers.Append("Connection: close\r\n\r\n");
                        WriteAscii(stream, headers.ToString());
                        int max = CloseAfterBytes >= 0 ? Math.Min(remaining, CloseAfterBytes) : remaining;
                        int written = 0;
                        byte[] chunk = new byte[4096];
                        while (written < max)
                        {
                            int count = Math.Min(chunk.Length, max - written);
                            Buffer.BlockCopy(Content, start + written, chunk, 0, count);
                            if (CorruptBody && start + written == 0 && count > 0) chunk[0] ^= 0x5A;
                            stream.Write(chunk, 0, count);
                            written += count;
                            if (DelayMs > 0) Thread.Sleep(DelayMs);
                        }
                        stream.Flush();
                    }
                }
                catch (IOException) { }
                catch (SocketException) { }
            }
        }

        private static void WriteAscii(Stream stream, string text)
        {
            byte[] bytes = Encoding.ASCII.GetBytes(text);
            stream.Write(bytes, 0, bytes.Length);
        }

        public void Dispose()
        {
            running = false;
            try { listener.Stop(); } catch (SocketException) { }
            try { thread.Join(1000); } catch (ThreadStateException) { }
        }
    }
}
