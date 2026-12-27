using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Net;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using System.Threading.Tasks;

namespace PhiLauncher.Core
{
    /// <summary>Network failure wrapper that allows callers to distinguish offline fallback.</summary>
    public sealed class FeedFetchException : LauncherException
    {
        public FeedFetchException(string message, Exception inner) : base(message, inner) { }
    }

    /// <summary>The production RSA public key used to authenticate both signed feeds.</summary>
    public static class FeedPublicKey
    {
        public const string ProductionXml =
            "<RSAKeyValue><Modulus>+gO6V5d9q/voKecXLSUJi1srBDezWxeYZozJyA6/FGoCM2qkeR6mXqyOjMCKAFIhfNSBy4KsXcX4uCmbmuGVWbEwIQgbwtmSJEhJWJ/lQl2qCXvNNRQ/zpjjkxO4HumOvOeKwnu8TrIuJkI/eETMqSuC7jWlqXb9fIWNqJl4x0QILstQDTGwzP/nuZeGoogzyMweokL+ijnC8rP8nsFu4LbK0Iy8d8iVMqxF1V1S6LqEDB7hKK9IN9LjNo3PcIwd5fdfkBIWxED7JjNflULEdw2xfquHRjRJzdyFwC8HlH5WJGMjJpaC1yZ85nuavNl5HJSXnjuOZ5s8fAgqM7WWhQ==</Modulus><Exponent>AQAB</Exponent></RSAKeyValue>";
    }

    /// <summary>Deterministic line format shared with launcher/tools/build-client-packs.ps1.</summary>
    public static class FeedCanonicalizer
    {
        private const string Prefix = "phiclient-feed-v1";
        private static readonly UTF8Encoding Utf8 = new UTF8Encoding(false);

        public static string CanonicalClientText(ClientFeed feed)
        {
            StringBuilder text = new StringBuilder(2048);
            text.Append(Prefix).Append('\n');
            Append(text, "schemaVersion", feed.SchemaVersion.ToString(CultureInfo.InvariantCulture));
            AppendEncoded(text, "channel", feed.Channel);
            AppendEncoded(text, "clientVersion", feed.ClientVersion);
            AppendEncoded(text, "minimumLauncherVersion", feed.MinimumLauncherVersion);
            AppendEncoded(text, "publishedAt", feed.PublishedAt);
            AppendEncoded(text, "baseUrl", feed.BaseUrl);

            List<string> noteLanguages = new List<string>(feed.ReleaseNotes.Keys);
            noteLanguages.Sort(StringComparer.Ordinal);
            Append(text, "releaseNotesCount", noteLanguages.Count.ToString(CultureInfo.InvariantCulture));
            foreach (string language in noteLanguages)
            {
                AppendEncoded(text, "releaseNote.language", language);
                AppendEncoded(text, "releaseNote.text", feed.ReleaseNotes[language]);
            }

            Append(text, "classpathCount", feed.Classpath.Count.ToString(CultureInfo.InvariantCulture));
            for (int i = 0; i < feed.Classpath.Count; i++)
            {
                AppendEncoded(text, "classpath.packId", feed.Classpath[i].PackId);
                AppendEncoded(text, "classpath.path", feed.Classpath[i].Path);
            }

            Append(text, "packsCount", feed.Packs.Count.ToString(CultureInfo.InvariantCulture));
            for (int i = 0; i < feed.Packs.Count; i++)
            {
                PackManifest pack = feed.Packs[i];
                AppendEncoded(text, "pack.id", pack.Id);
                AppendEncoded(text, "pack.version", pack.Version);
                Append(text, "pack.size", pack.Size.ToString(CultureInfo.InvariantCulture));
                Append(text, "pack.sha256", (pack.Sha256 ?? string.Empty).ToLowerInvariant());
                AppendEncoded(text, "pack.downloadUrl", pack.DownloadUrl);
                AppendEncoded(text, "pack.extractDir", pack.ExtractDir);
                Append(text, "pack.filesCount", pack.Files.Count.ToString(CultureInfo.InvariantCulture));
                List<PackFile> files = new List<PackFile>(pack.Files);
                files.Sort((a, b) => StringComparer.Ordinal.Compare(a.Path, b.Path));
                foreach (PackFile file in files)
                {
                    AppendEncoded(text, "file.path", file.Path);
                    Append(text, "file.size", file.Size.ToString(CultureInfo.InvariantCulture));
                    Append(text, "file.sha256", (file.Sha256 ?? string.Empty).ToLowerInvariant());
                }
            }
            return text.ToString();
        }

        public static string CanonicalLauncherText(LauncherFeed feed)
        {
            StringBuilder text = new StringBuilder(1024);
            text.Append(Prefix).Append('\n');
            Append(text, "schemaVersion", feed.SchemaVersion.ToString(CultureInfo.InvariantCulture));
            AppendEncoded(text, "channel", feed.Channel);
            AppendEncoded(text, "launcherVersion", feed.LauncherVersion);
            AppendEncoded(text, "minimumVersion", feed.MinimumVersion);
            AppendEncoded(text, "publishedAt", feed.PublishedAt);
            AppendEncoded(text, "downloadUrl", feed.DownloadUrl);
            Append(text, "size", feed.Size.ToString(CultureInfo.InvariantCulture));
            Append(text, "sha256", (feed.Sha256 ?? string.Empty).ToLowerInvariant());
            List<string> noteLanguages = new List<string>(feed.ReleaseNotes.Keys);
            noteLanguages.Sort(StringComparer.Ordinal);
            Append(text, "releaseNotesCount", noteLanguages.Count.ToString(CultureInfo.InvariantCulture));
            foreach (string language in noteLanguages)
            {
                AppendEncoded(text, "releaseNote.language", language);
                AppendEncoded(text, "releaseNote.text", feed.ReleaseNotes[language]);
            }
            return text.ToString();
        }

        public static byte[] ClientBytes(ClientFeed feed)
        {
            return Utf8.GetBytes(CanonicalClientText(feed));
        }

        public static byte[] LauncherBytes(LauncherFeed feed)
        {
            return Utf8.GetBytes(CanonicalLauncherText(feed));
        }

        private static void Append(StringBuilder builder, string key, string raw)
        {
            builder.Append(key).Append('=').Append(raw ?? string.Empty).Append('\n');
        }

        private static void AppendEncoded(StringBuilder builder, string key, string value)
        {
            builder.Append(key).Append('=')
                .Append(Convert.ToBase64String(Utf8.GetBytes(value ?? string.Empty)))
                .Append('\n');
        }
    }

    /// <summary>Signs and verifies feed manifests with RSA-SHA256.</summary>
    public static class FeedSigner
    {
        public static string SignBytes(byte[] data, string privateKeyXml)
        {
            using (RSACryptoServiceProvider rsa = new RSACryptoServiceProvider())
            {
                rsa.PersistKeyInCsp = false;
                rsa.FromXmlString(privateKeyXml);
                return Convert.ToBase64String(rsa.SignData(data, CryptoConfig.MapNameToOID("SHA256")));
            }
        }

        public static bool VerifyBytes(byte[] data, string signatureBase64, string publicKeyXml)
        {
            if (data == null || string.IsNullOrWhiteSpace(signatureBase64)
                    || string.IsNullOrWhiteSpace(publicKeyXml))
            {
                return false;
            }
            try
            {
                byte[] signature = Convert.FromBase64String(signatureBase64);
                using (RSACryptoServiceProvider rsa = new RSACryptoServiceProvider())
                {
                    rsa.PersistKeyInCsp = false;
                    rsa.FromXmlString(publicKeyXml);
                    return rsa.VerifyData(data, CryptoConfig.MapNameToOID("SHA256"), signature);
                }
            }
            catch (CryptographicException) { return false; }
            catch (FormatException) { return false; }
        }

        public static string SignClient(ClientFeed feed, string privateKeyXml)
        {
            return SignBytes(FeedCanonicalizer.ClientBytes(feed), privateKeyXml);
        }

        public static string SignLauncher(LauncherFeed feed, string privateKeyXml)
        {
            return SignBytes(FeedCanonicalizer.LauncherBytes(feed), privateKeyXml);
        }

        public static void VerifyClient(ClientFeed feed, string publicKeyXml)
        {
            if (!VerifyBytes(FeedCanonicalizer.ClientBytes(feed), feed.Signature, publicKeyXml))
            {
                throw new FeedVerificationException("The client feed signature is invalid.");
            }
        }

        public static void VerifyLauncher(LauncherFeed feed, string publicKeyXml)
        {
            if (!VerifyBytes(FeedCanonicalizer.LauncherBytes(feed), feed.Signature, publicKeyXml))
            {
                throw new FeedVerificationException("The launcher feed signature is invalid.");
            }
        }
    }

    /// <summary>Parses, validates, and authenticates signed feed documents.</summary>
    public static class FeedCodec
    {
        public static string ClientToJson(ClientFeed feed)
        {
            return JsonWrite.Serialize(ClientToDictionary(feed), true);
        }

        public static string LauncherToJson(LauncherFeed feed)
        {
            return JsonWrite.Serialize(LauncherToDictionary(feed), true);
        }

        public static ClientFeed ParseClient(byte[] utf8, string publicKeyXml, bool verifySignature)
        {
            Dictionary<string, object> root = MiniJson.ParseObject(utf8, "Client feed");
            ClientFeed feed = ReadClient(root);
            if (verifySignature) FeedSigner.VerifyClient(feed, publicKeyXml);
            ValidateClient(feed);
            return feed;
        }

        public static LauncherFeed ParseLauncher(byte[] utf8, string publicKeyXml, bool verifySignature)
        {
            Dictionary<string, object> root = MiniJson.ParseObject(utf8, "Launcher feed");
            LauncherFeed feed = ReadLauncher(root);
            if (verifySignature) FeedSigner.VerifyLauncher(feed, publicKeyXml);
            ValidateLauncher(feed);
            return feed;
        }

        private static Dictionary<string, object> ClientToDictionary(ClientFeed feed)
        {
            List<object> packs = new List<object>();
            foreach (PackManifest pack in feed.Packs)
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
            foreach (ClasspathEntry entry in feed.Classpath)
            {
                classpath.Add(new Dictionary<string, object>(StringComparer.Ordinal)
                {
                    { "packId", entry.PackId },
                    { "path", entry.Path }
                });
            }

            Dictionary<string, object> notes = new Dictionary<string, object>(StringComparer.Ordinal);
            foreach (KeyValuePair<string, string> pair in feed.ReleaseNotes)
            {
                notes[pair.Key] = pair.Value;
            }

            return new Dictionary<string, object>(StringComparer.Ordinal)
            {
                { "schemaVersion", feed.SchemaVersion },
                { "channel", feed.Channel },
                { "clientVersion", feed.ClientVersion },
                { "minimumLauncherVersion", feed.MinimumLauncherVersion },
                { "publishedAt", feed.PublishedAt },
                { "baseUrl", feed.BaseUrl },
                { "releaseNotes", notes },
                { "packs", packs },
                { "classpath", classpath },
                { "signature", feed.Signature }
            };
        }

        private static Dictionary<string, object> LauncherToDictionary(LauncherFeed feed)
        {
            Dictionary<string, object> notes = new Dictionary<string, object>(StringComparer.Ordinal);
            foreach (KeyValuePair<string, string> pair in feed.ReleaseNotes)
            {
                notes[pair.Key] = pair.Value;
            }
            return new Dictionary<string, object>(StringComparer.Ordinal)
            {
                { "schemaVersion", feed.SchemaVersion },
                { "channel", feed.Channel },
                { "launcherVersion", feed.LauncherVersion },
                { "minimumVersion", feed.MinimumVersion },
                { "publishedAt", feed.PublishedAt },
                { "downloadUrl", feed.DownloadUrl },
                { "size", feed.Size },
                { "sha256", feed.Sha256 },
                { "releaseNotes", notes },
                { "signature", feed.Signature }
            };
        }

        private static ClientFeed ReadClient(Dictionary<string, object> root)
        {
            ClientFeed feed = new ClientFeed
            {
                SchemaVersion = JsonAccess.OptionalInt(root, "schemaVersion", 0),
                Channel = JsonAccess.OptionalString(root, "channel", string.Empty),
                ClientVersion = JsonAccess.OptionalString(root, "clientVersion", string.Empty),
                MinimumLauncherVersion = JsonAccess.OptionalString(root, "minimumLauncherVersion", string.Empty),
                PublishedAt = JsonAccess.OptionalString(root, "publishedAt", string.Empty),
                BaseUrl = JsonAccess.OptionalString(root, "baseUrl", string.Empty),
                Signature = JsonAccess.OptionalString(root, "signature", string.Empty)
            };

            IDictionary<string, object> notes = JsonAccess.RequireObject(root, "releaseNotes", "Client feed");
            foreach (KeyValuePair<string, object> pair in notes)
            {
                if (!(pair.Value is string))
                {
                    throw new FormatException("releaseNotes." + pair.Key + " must be a string.");
                }
                feed.ReleaseNotes[pair.Key] = (string)pair.Value;
            }

            foreach (object item in JsonAccess.RequireArray(root, "packs", "Client feed"))
            {
                Dictionary<string, object> obj = MiniJson.AsObject(item, "pack");
                PackManifest pack = new PackManifest
                {
                    Id = JsonAccess.OptionalString(obj, "id", string.Empty),
                    Version = JsonAccess.OptionalString(obj, "version", string.Empty),
                    Size = JsonAccess.OptionalLong(obj, "size", -1),
                    Sha256 = JsonAccess.OptionalString(obj, "sha256", string.Empty),
                    DownloadUrl = JsonAccess.OptionalString(obj, "downloadUrl", string.Empty),
                    ExtractDir = JsonAccess.OptionalString(obj, "extractDir", string.Empty)
                };

                foreach (object fileItem in JsonAccess.OptionalArray(obj, "files"))
                {
                    Dictionary<string, object> fileObj = MiniJson.AsObject(fileItem, "pack file");
                    pack.Files.Add(new PackFile
                    {
                        Path = JsonAccess.OptionalString(fileObj, "path", string.Empty),
                        Size = JsonAccess.OptionalLong(fileObj, "size", -1),
                        Sha256 = JsonAccess.OptionalString(fileObj, "sha256", string.Empty)
                    });
                }
                feed.Packs.Add(pack);
            }

            foreach (object item in JsonAccess.RequireArray(root, "classpath", "Client feed"))
            {
                Dictionary<string, object> obj = MiniJson.AsObject(item, "classpath entry");
                feed.Classpath.Add(new ClasspathEntry
                {
                    PackId = JsonAccess.OptionalString(obj, "packId", string.Empty),
                    Path = JsonAccess.OptionalString(obj, "path", string.Empty)
                });
            }
            return feed;
        }

        private static LauncherFeed ReadLauncher(Dictionary<string, object> root)
        {
            LauncherFeed feed = new LauncherFeed
            {
                SchemaVersion = JsonAccess.OptionalInt(root, "schemaVersion", 0),
                Channel = JsonAccess.OptionalString(root, "channel", string.Empty),
                LauncherVersion = JsonAccess.OptionalString(root, "launcherVersion", string.Empty),
                MinimumVersion = JsonAccess.OptionalString(root, "minimumVersion", string.Empty),
                PublishedAt = JsonAccess.OptionalString(root, "publishedAt", string.Empty),
                DownloadUrl = JsonAccess.OptionalString(root, "downloadUrl", string.Empty),
                Size = JsonAccess.OptionalLong(root, "size", -1),
                Sha256 = JsonAccess.OptionalString(root, "sha256", string.Empty),
                Signature = JsonAccess.OptionalString(root, "signature", string.Empty)
            };
            IDictionary<string, object> notes = JsonAccess.RequireObject(root, "releaseNotes", "Launcher feed");
            foreach (KeyValuePair<string, object> pair in notes)
            {
                if (!(pair.Value is string))
                {
                    throw new FormatException("releaseNotes." + pair.Key + " must be a string.");
                }
                feed.ReleaseNotes[pair.Key] = (string)pair.Value;
            }
            return feed;
        }

        public static void ValidateClient(ClientFeed feed)
        {
            if (feed == null) throw new FormatException("Client feed is null.");
            if (feed.SchemaVersion != 1) throw new FormatException("Unsupported client feed schemaVersion.");
            if (feed.Channel != LauncherConstants.StableChannel)
                throw new FormatException("Unsupported client feed channel.");
            PhiVersion clientVersion;
            if (!PhiVersion.TryParse(feed.ClientVersion, out clientVersion))
                throw new FormatException("Client version is not semantic.");
            PhiVersion minimum;
            if (!PhiVersion.TryParse(feed.MinimumLauncherVersion, out minimum))
                throw new FormatException("minimumLauncherVersion is not semantic.");
            if (minimum.CompareTo(PhiVersion.Parse(LauncherConstants.LauncherVersion)) > 0)
                throw new FormatException("Client feed requires a newer launcher.");
            DateTimeOffset published;
            if (!DateTimeOffset.TryParse(feed.PublishedAt, CultureInfo.InvariantCulture,
                    DateTimeStyles.AssumeUniversal, out published))
                throw new FormatException("publishedAt is not an ISO-8601 timestamp.");
            if (string.IsNullOrWhiteSpace(feed.ReleaseNotes.Values.ToList().FirstOrDefault(v => !string.IsNullOrWhiteSpace(v))))
                throw new FormatException("Client feed has no release notes.");
            if (feed.Packs == null || feed.Packs.Count == 0)
                throw new FormatException("Client feed has no packs.");

            HashSet<string> packIds = new HashSet<string>(StringComparer.Ordinal);
            HashSet<string> immutableIds = new HashSet<string>(StringComparer.Ordinal);
            foreach (PackManifest pack in feed.Packs)
            {
                if (string.IsNullOrWhiteSpace(pack.Id) || pack.Id.Length > 96
                        || !pack.Id.All(c => char.IsLetterOrDigit(c) || c == '-' || c == '_' || c == '.'))
                    throw new FormatException("Pack id is invalid.");
                if (!packIds.Add(pack.Id)) throw new FormatException("Duplicate pack id: " + pack.Id);
                if (string.IsNullOrWhiteSpace(pack.Version)) throw new FormatException("Pack version is empty.");
                if (pack.Size < 0) throw new FormatException("Pack size is negative.");
                ValidateHash(pack.Sha256, "pack " + pack.Id);
                if (string.IsNullOrWhiteSpace(pack.DownloadUrl)) throw new FormatException("Pack URL is empty.");
                ValidateExtractDir(pack.ExtractDir);
                if (pack.Files == null || pack.Files.Count == 0)
                    throw new FormatException("Pack " + pack.Id + " has no file list.");

                HashSet<string> filePaths = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
                long total = 0;
                foreach (PackFile file in pack.Files)
                {
                    string ignored;
                    if (!PathSafety.TryResolveUnderRoot("pack-root", file.Path, out ignored))
                        throw new FormatException("Pack file path is unsafe: " + file.Path);
                    if (!filePaths.Add(file.Path)) throw new FormatException("Duplicate pack file: " + file.Path);
                    if (file.Size < 0) throw new FormatException("Pack file size is negative.");
                    ValidateHash(file.Sha256, "file " + file.Path);
                    total = checked(total + file.Size);
                }
                if (total > LauncherConstants.MaxZipUncompressedBytes)
                    throw new FormatException("Pack uncompressed size exceeds the safety limit.");
                if (!immutableIds.Add(pack.Id + "\n" + pack.Sha256))
                    throw new FormatException("Duplicate immutable pack declaration.");
            }

            if (feed.Classpath == null || feed.Classpath.Count == 0)
                throw new FormatException("Client feed has no classpath.");
            foreach (ClasspathEntry entry in feed.Classpath)
            {
                if (!packIds.Contains(entry.PackId))
                    throw new FormatException("Classpath references unknown pack: " + entry.PackId);
                PackManifest pack = feed.Packs.First(p => p.Id == entry.PackId);
                string ignored;
                if (!PathSafety.TryResolveUnderRoot("pack-root", entry.Path, out ignored))
                    throw new FormatException("Classpath path is unsafe: " + entry.Path);
                string normalized = entry.Path.Replace('\\', '/');
                if (!pack.Files.Any(f => string.Equals(f.Path.Replace('\\', '/'), normalized,
                        StringComparison.OrdinalIgnoreCase)))
                    throw new FormatException("Classpath entry is not listed in its pack: " + entry.Path);
            }
        }

        public static void ValidateLauncher(LauncherFeed feed)
        {
            if (feed == null) throw new FormatException("Launcher feed is null.");
            if (feed.SchemaVersion != 1) throw new FormatException("Unsupported launcher feed schemaVersion.");
            if (feed.Channel != LauncherConstants.StableChannel)
                throw new FormatException("Unsupported launcher feed channel.");
            PhiVersion version;
            if (!PhiVersion.TryParse(feed.LauncherVersion, out version))
                throw new FormatException("launcherVersion is not semantic.");
            PhiVersion minimum;
            if (!PhiVersion.TryParse(feed.MinimumVersion, out minimum))
                throw new FormatException("minimumVersion is not semantic.");
            DateTimeOffset published;
            if (!DateTimeOffset.TryParse(feed.PublishedAt, CultureInfo.InvariantCulture,
                    DateTimeStyles.AssumeUniversal, out published))
                throw new FormatException("publishedAt is not an ISO-8601 timestamp.");
            if (string.IsNullOrWhiteSpace(feed.DownloadUrl)) throw new FormatException("Launcher download URL is empty.");
            if (feed.Size < 0) throw new FormatException("Launcher size is negative.");
            ValidateHash(feed.Sha256, "launcher executable");
        }

        private static void ValidateHash(string hash, string context)
        {
            if (string.IsNullOrEmpty(hash) || hash.Length != 64 || !hash.All(Uri.IsHexDigit))
                throw new FormatException(context + " SHA-256 is invalid.");
        }

        private static void ValidateExtractDir(string extractDir)
        {
            if (string.IsNullOrWhiteSpace(extractDir) || Path.IsPathRooted(extractDir)
                    || extractDir.IndexOf(':') >= 0 || extractDir.IndexOf("..", StringComparison.Ordinal) >= 0)
                throw new FormatException("Pack extract directory is invalid.");
        }
    }

    /// <summary>Resolves relative upload references without allowing mirrors to alter signed metadata.</summary>
    public static class FeedUrls
    {
        public static string Resolve(string baseUrl, string reference)
        {
            if (string.IsNullOrWhiteSpace(reference))
                throw new FormatException("Download reference is empty.");
            Uri absolute;
            if (Uri.TryCreate(reference, UriKind.Absolute, out absolute))
            {
                ValidateScheme(absolute);
                return absolute.AbsoluteUri;
            }
            if (string.IsNullOrWhiteSpace(baseUrl))
                throw new FormatException("Relative download reference has no base URL.");
            string combined = baseUrl.EndsWith("/", StringComparison.Ordinal)
                    ? baseUrl + reference.TrimStart('/')
                    : baseUrl + "/" + reference.TrimStart('/');
            if (!Uri.TryCreate(combined, UriKind.Absolute, out absolute))
                throw new FormatException("Combined download URL is invalid.");
            ValidateScheme(absolute);
            return absolute.AbsoluteUri;
        }

        public static string ApplyMirror(string officialUrl, string template)
        {
            if (string.IsNullOrWhiteSpace(template))
            {
                return UseGhProxyByDefault(officialUrl)
                        ? FeedEndpoints.GhProxyPrefix + officialUrl : officialUrl;
            }
            string trimmed = template.Trim();
            if (trimmed.IndexOf('\r') >= 0 || trimmed.IndexOf('\n') >= 0)
                throw new FormatException("Mirror template contains a newline.");
            string fileName = Path.GetFileName(new Uri(officialUrl).AbsolutePath);
            string result = trimmed.Contains("{url}")
                    ? trimmed.Replace("{url}", officialUrl)
                    : trimmed.Contains("{file}")
                        ? trimmed.Replace("{file}", fileName)
                        : trimmed.TrimEnd('/') + "/" + fileName;
            Uri uri;
            if (!Uri.TryCreate(result, UriKind.Absolute, out uri))
                throw new FormatException("Mirror template produced an invalid URL.");
            ValidateScheme(uri);
            return uri.AbsoluteUri;
        }

        private static bool UseGhProxyByDefault(string officialUrl)
        {
            Uri uri;
            if (!Uri.TryCreate(officialUrl, UriKind.Absolute, out uri)) return false;
            if (!string.Equals(uri.Scheme, Uri.UriSchemeHttps, StringComparison.OrdinalIgnoreCase))
                return false;
            return string.Equals(uri.Host, "github.com", StringComparison.OrdinalIgnoreCase)
                    || string.Equals(uri.Host, "raw.githubusercontent.com", StringComparison.OrdinalIgnoreCase);
        }

        private static void ValidateScheme(Uri uri)
        {
            if (!uri.IsFile && !string.Equals(uri.Scheme, Uri.UriSchemeHttp, StringComparison.OrdinalIgnoreCase)
                    && !string.Equals(uri.Scheme, Uri.UriSchemeHttps, StringComparison.OrdinalIgnoreCase))
                throw new FormatException("Unsupported download scheme: " + uri.Scheme);
        }
    }

    /// <summary>Bounded HTTP and file reader with cancellation support for small feed documents.</summary>
    public static class BoundedWebReader
    {
        public static Task<byte[]> ReadAllBytesAsync(string url, int timeoutMs, int maxBytes,
                CancellationToken cancellationToken)
        {
            return Task.Run(() => ReadAllBytes(url, timeoutMs, maxBytes, cancellationToken), cancellationToken);
        }

        public static byte[] ReadAllBytes(string url, int timeoutMs, int maxBytes,
                CancellationToken cancellationToken)
        {
            Uri uri;
            if (!Uri.TryCreate(url, UriKind.Absolute, out uri))
            {
                throw new FeedFetchException("Download URL is invalid: " + url, new UriFormatException(url));
            }
            cancellationToken.ThrowIfCancellationRequested();
            if (uri.IsFile)
            {
                return ReadFile(uri.LocalPath, maxBytes, cancellationToken);
            }

            HttpWebRequest request = (HttpWebRequest)WebRequest.Create(uri);
            request.Method = "GET";
            request.Timeout = timeoutMs;
            request.ReadWriteTimeout = timeoutMs;
            request.AllowAutoRedirect = true;
            request.AutomaticDecompression = DecompressionMethods.GZip | DecompressionMethods.Deflate;
            request.UserAgent = "PhiClient-Launcher/" + LauncherConstants.LauncherVersion;
            request.Headers[HttpRequestHeader.AcceptEncoding] = "identity";
            using (cancellationToken.Register(delegate { try { request.Abort(); } catch { } }))
            {
                try
                {
                    using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
                    using (Stream stream = response.GetResponseStream())
                    {
                        if (response.ContentLength > maxBytes)
                            throw new FeedFetchException("Response exceeds the allowed size.", null);
                        return ReadBounded(stream, maxBytes, cancellationToken);
                    }
                }
                catch (OperationCanceledException) { throw; }
                catch (WebException error)
                {
                    if (cancellationToken.IsCancellationRequested) cancellationToken.ThrowIfCancellationRequested();
                    throw new FeedFetchException("Network request failed: " + error.Message, error);
                }
                catch (IOException error)
                {
                    throw new FeedFetchException("Network stream failed: " + error.Message, error);
                }
            }
        }

        private static byte[] ReadFile(string path, int maxBytes, CancellationToken cancellationToken)
        {
            try
            {
                FileInfo info = new FileInfo(path);
                if (!info.Exists) throw new FileNotFoundException("Local feed file was not found.", path);
                if (info.Length > maxBytes) throw new FeedFetchException("Local feed exceeds the allowed size.", null);
                using (FileStream stream = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.Read))
                {
                    return ReadBounded(stream, maxBytes, cancellationToken);
                }
            }
            catch (FeedFetchException) { throw; }
            catch (Exception error)
            {
                if (!(error is IOException) && !(error is UnauthorizedAccessException)) throw;
                throw new FeedFetchException("Could not read local feed: " + error.Message, error);
            }
        }

        private static byte[] ReadBounded(Stream stream, int maxBytes, CancellationToken cancellationToken)
        {
            using (MemoryStream buffer = new MemoryStream())
            {
                byte[] chunk = new byte[32 * 1024];
                while (true)
                {
                    cancellationToken.ThrowIfCancellationRequested();
                    int read = stream.Read(chunk, 0, chunk.Length);
                    if (read <= 0) break;
                    if (buffer.Length + read > maxBytes)
                        throw new FeedFetchException("Response exceeds the allowed size.", null);
                    buffer.Write(chunk, 0, read);
                }
                return buffer.ToArray();
            }
        }
    }

    /// <summary>Fetches and caches signed client feeds with verified offline fallback.</summary>
    public sealed class ClientFeedClient
    {
        private readonly LauncherPaths paths;
        private readonly FileLogger logger;
        private readonly string publicKeyXml;
        private readonly string feedUrl;

        public bool LastResultUsedCache { get; private set; }

        public ClientFeedClient(LauncherPaths paths, FileLogger logger, string feedUrl, string publicKeyXml)
        {
            this.paths = paths;
            this.logger = logger;
            this.feedUrl = feedUrl;
            this.publicKeyXml = publicKeyXml ?? FeedPublicKey.ProductionXml;
        }

        public async Task<ClientFeed> GetAsync(CancellationToken cancellationToken)
        {
            LastResultUsedCache = false;
            string cacheFile = paths.FeedCacheFile(LauncherConstants.StableChannel, "client");
            try
            {
                byte[] data = await BoundedWebReader.ReadAllBytesAsync(feedUrl,
                        LauncherConstants.DefaultHttpTimeoutMs, LauncherConstants.MaxFeedBytes,
                        cancellationToken).ConfigureAwait(false);
                ClientFeed feed = FeedCodec.ParseClient(data, publicKeyXml, true);
                try
                {
                    AtomicFile.WriteBytes(cacheFile, data);
                }
                catch (IOException error)
                {
                    logger.Warn("Could not cache verified client feed: " + error.Message);
                }
                catch (UnauthorizedAccessException error)
                {
                    logger.Warn("Could not cache verified client feed: " + error.Message);
                }
                return feed;
            }
            catch (FeedFetchException error)
            {
                logger.Warn("Client feed request failed; trying the verified cache: " + error.Message);
                if (File.Exists(cacheFile))
                {
                    try
                    {
                        ClientFeed cached = FeedCodec.ParseClient(File.ReadAllBytes(cacheFile),
                                publicKeyXml, true);
                        LastResultUsedCache = true;
                        return cached;
                    }
                    catch (Exception cacheError)
                    {
                        logger.Error("Cached client feed is invalid.", cacheError);
                    }
                }
                throw;
            }
        }
    }

    /// <summary>Fetches and caches signed launcher feeds with verified offline fallback.</summary>
    public sealed class LauncherFeedClient
    {
        private readonly LauncherPaths paths;
        private readonly FileLogger logger;
        private readonly string publicKeyXml;
        private readonly string feedUrl;

        public bool LastResultUsedCache { get; private set; }

        public LauncherFeedClient(LauncherPaths paths, FileLogger logger, string feedUrl, string publicKeyXml)
        {
            this.paths = paths;
            this.logger = logger;
            this.feedUrl = feedUrl;
            this.publicKeyXml = publicKeyXml ?? FeedPublicKey.ProductionXml;
        }

        public async Task<LauncherFeed> GetAsync(CancellationToken cancellationToken)
        {
            LastResultUsedCache = false;
            string cacheFile = paths.FeedCacheFile(LauncherConstants.StableChannel, "launcher");
            try
            {
                byte[] data = await BoundedWebReader.ReadAllBytesAsync(feedUrl,
                        LauncherConstants.DefaultHttpTimeoutMs, LauncherConstants.MaxFeedBytes,
                        cancellationToken).ConfigureAwait(false);
                LauncherFeed feed = FeedCodec.ParseLauncher(data, publicKeyXml, true);
                try
                {
                    AtomicFile.WriteBytes(cacheFile, data);
                }
                catch (IOException error)
                {
                    logger.Warn("Could not cache verified launcher feed: " + error.Message);
                }
                catch (UnauthorizedAccessException error)
                {
                    logger.Warn("Could not cache verified launcher feed: " + error.Message);
                }
                return feed;
            }
            catch (FeedFetchException error)
            {
                logger.Warn("Launcher feed request failed; trying the verified cache: " + error.Message);
                if (File.Exists(cacheFile))
                {
                    try
                    {
                        LauncherFeed cached = FeedCodec.ParseLauncher(File.ReadAllBytes(cacheFile),
                                publicKeyXml, true);
                        LastResultUsedCache = true;
                        return cached;
                    }
                    catch (Exception cacheError)
                    {
                        logger.Error("Cached launcher feed is invalid.", cacheError);
                    }
                }
                throw;
            }
        }
    }
}
