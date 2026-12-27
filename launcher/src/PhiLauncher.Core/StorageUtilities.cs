using System;
using System.Globalization;
using System.IO;
using System.Security.Cryptography;
using System.Text;
using System.Threading;

namespace PhiLauncher.Core
{
    /// <summary>Hash and encoding helpers shared by downloads, feeds, and file verification.</summary>
    public static class HashUtil
    {
        private static readonly UTF8Encoding Utf8NoBom = new UTF8Encoding(false);

        public static string Sha256Hex(byte[] data)
        {
            using (SHA256 sha = SHA256.Create())
            {
                return ToHex(sha.ComputeHash(data));
            }
        }

        public static string Sha256Hex(string text)
        {
            return Sha256Hex(Utf8NoBom.GetBytes(text));
        }

        public static string Sha256File(string path)
        {
            using (SHA256 sha = SHA256.Create())
            using (FileStream stream = new FileStream(path, FileMode.Open, FileAccess.Read,
                    FileShare.Read, 128 * 1024, FileOptions.SequentialScan))
            {
                return ToHex(sha.ComputeHash(stream));
            }
        }

        public static string ToHex(byte[] bytes)
        {
            StringBuilder builder = new StringBuilder(bytes.Length * 2);
            for (int i = 0; i < bytes.Length; i++)
            {
                builder.Append(bytes[i].ToString("x2", CultureInfo.InvariantCulture));
            }
            return builder.ToString();
        }

        public static bool FixedTimeEquals(string left, string right)
        {
            if (left == null || right == null) return false;
            byte[] a = Encoding.UTF8.GetBytes(left);
            byte[] b = Encoding.UTF8.GetBytes(right);
            if (a.Length != b.Length) return false;
            int difference = 0;
            for (int i = 0; i < a.Length; i++)
            {
                difference |= a[i] ^ b[i];
            }
            return difference == 0;
        }
    }

    /// <summary>Same-volume temp-write, flush, and replace operations for state files.</summary>
    public static class AtomicFile
    {
        private static readonly UTF8Encoding Utf8NoBom = new UTF8Encoding(false);

        public static void WriteText(string path, string content)
        {
            WriteBytes(path, Utf8NoBom.GetBytes(content ?? string.Empty));
        }

        public static void WriteBytes(string path, byte[] data)
        {
            string fullPath = Path.GetFullPath(path);
            string directory = Path.GetDirectoryName(fullPath);
            if (!string.IsNullOrEmpty(directory))
            {
                Directory.CreateDirectory(directory);
            }

            string tempPath = fullPath + "." + Guid.NewGuid().ToString("N") + ".tmp";
            try
            {
                using (FileStream stream = new FileStream(tempPath, FileMode.CreateNew, FileAccess.Write,
                        FileShare.None, 64 * 1024, FileOptions.WriteThrough))
                {
                    stream.Write(data, 0, data.Length);
                    stream.Flush(true);
                }

                if (File.Exists(fullPath))
                {
                    try
                    {
                        File.Replace(tempPath, fullPath, null, true);
                    }
                    catch (PlatformNotSupportedException)
                    {
                        ReplaceWithMove(tempPath, fullPath);
                    }
                    catch (IOException)
                    {
                        ReplaceWithMove(tempPath, fullPath);
                    }
                }
                else
                {
                    File.Move(tempPath, fullPath);
                }
            }
            finally
            {
                if (File.Exists(tempPath))
                {
                    try { File.Delete(tempPath); } catch (IOException) { } catch (UnauthorizedAccessException) { }
                }
            }
        }

        private static void ReplaceWithMove(string tempPath, string fullPath)
        {
            string backup = fullPath + ".replace-" + Guid.NewGuid().ToString("N") + ".bak";
            File.Move(fullPath, backup);
            try
            {
                File.Move(tempPath, fullPath);
                try { File.Delete(backup); } catch (IOException) { } catch (UnauthorizedAccessException) { }
            }
            catch
            {
                if (!File.Exists(fullPath) && File.Exists(backup))
                {
                    File.Move(backup, fullPath);
                }
                throw;
            }
        }
    }

    /// <summary>Path containment checks used before extracting or cleaning any archive entry.</summary>
    public static class PathSafety
    {
        public static bool IsWithin(string root, string candidate)
        {
            if (string.IsNullOrEmpty(root) || string.IsNullOrEmpty(candidate)) return false;
            string rootFull = AppendSeparator(Path.GetFullPath(root));
            string candidateFull = Path.GetFullPath(candidate);
            return candidateFull.StartsWith(rootFull, StringComparison.OrdinalIgnoreCase)
                    || string.Equals(rootFull.TrimEnd(Path.DirectorySeparatorChar),
                            candidateFull.TrimEnd(Path.DirectorySeparatorChar), StringComparison.OrdinalIgnoreCase);
        }

        public static bool TryResolveUnderRoot(string root, string relativePath, out string fullPath)
        {
            fullPath = null;
            if (string.IsNullOrWhiteSpace(relativePath)) return false;
            string normalized = relativePath.Replace('/', Path.DirectorySeparatorChar).Replace('\\', Path.DirectorySeparatorChar);
            if (Path.IsPathRooted(normalized) || normalized.IndexOf(':') >= 0)
            {
                return false;
            }
            string[] segments = normalized.Split(new char[] { Path.DirectorySeparatorChar }, StringSplitOptions.RemoveEmptyEntries);
            for (int i = 0; i < segments.Length; i++)
            {
                if (segments[i] == ".." || segments[i] == ".") return false;
            }

            string candidate = Path.Combine(root, normalized);
            if (!IsWithin(root, candidate)) return false;
            fullPath = Path.GetFullPath(candidate);
            return true;
        }

        private static string AppendSeparator(string path)
        {
            return path.EndsWith(Path.DirectorySeparatorChar.ToString(), StringComparison.Ordinal)
                    ? path : path + Path.DirectorySeparatorChar;
        }
    }

    /// <summary>Thread-safe rotating file logger that never writes credentials or access tokens.</summary>
    public sealed class FileLogger
    {
        private const long MaxLogBytes = 4L * 1024L * 1024L;
        private readonly object gate = new object();
        private readonly string logPath;

        public FileLogger(string logPath)
        {
            this.logPath = Path.GetFullPath(logPath);
        }

        public string LogPath { get { return logPath; } }

        public void Info(string message) { Write("INFO", message, null); }
        public void Warn(string message) { Write("WARN", message, null); }
        public void Error(string message, Exception error) { Write("ERROR", message, error); }

        private void Write(string level, string message, Exception error)
        {
            lock (gate)
            {
                try
                {
                    Directory.CreateDirectory(Path.GetDirectoryName(logPath));
                    RotateIfNeeded();
                    string line = DateTimeOffset.Now.ToString("yyyy-MM-ddTHH:mm:ss.fffzzz", CultureInfo.InvariantCulture)
                            + " [" + level + "] " + (message ?? string.Empty);
                    if (error != null)
                    {
                        line += Environment.NewLine + error;
                    }
                    File.AppendAllText(logPath, line + Environment.NewLine, new UTF8Encoding(false));
                }
                catch (IOException) { } catch (UnauthorizedAccessException) { }
            }
        }

        private void RotateIfNeeded()
        {
            FileInfo info = new FileInfo(logPath);
            if (!info.Exists || info.Length < MaxLogBytes) return;
            string previous = logPath + ".1";
            if (File.Exists(previous))
            {
                try { File.Delete(previous); } catch (IOException) { return; } catch (UnauthorizedAccessException) { return; }
            }
            try { File.Move(logPath, previous); } catch (IOException) { } catch (UnauthorizedAccessException) { }
        }
    }

    /// <summary>Small injectable clock used by state machines and download speed estimates.</summary>
    public interface IClock
    {
        DateTimeOffset UtcNow { get; }
    }

    public sealed class SystemClock : IClock
    {
        public DateTimeOffset UtcNow { get { return DateTimeOffset.UtcNow; } }
    }
}
