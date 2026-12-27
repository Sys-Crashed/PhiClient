using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Text;
using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using PhiLauncher.Core;

namespace PhiLauncher
{
    /// <summary>Loads embedded images, fonts, icons, and the three synchronized language files.</summary>
    public static class ResourceStore
    {
        private static readonly Assembly Assembly = typeof(ResourceStore).Assembly;
        private static readonly object Gate = new object();
        private static FontFamily cachedFont;
        private static bool pathsConfigured;
        private static string fontCacheDirectory;

        public static void Configure(LauncherPaths paths)
        {
            lock (Gate)
            {
                fontCacheDirectory = Path.Combine(paths.CacheDirectory, "fonts");
                pathsConfigured = true;
                cachedFont = null;
            }
        }

        public static string ReadText(string relativePath)
        {
            using (Stream stream = Open(relativePath))
            using (StreamReader reader = new StreamReader(stream, Encoding.UTF8, true))
            {
                return reader.ReadToEnd();
            }
        }

        public static byte[] ReadBytes(string relativePath)
        {
            using (Stream stream = Open(relativePath))
            using (MemoryStream buffer = new MemoryStream())
            {
                stream.CopyTo(buffer);
                return buffer.ToArray();
            }
        }

        public static BitmapSource LoadBitmap(string relativePath)
        {
            using (Stream stream = Open(relativePath))
            {
                BitmapImage image = new BitmapImage();
                image.BeginInit();
                image.CacheOption = BitmapCacheOption.OnLoad;
                image.CreateOptions = BitmapCreateOptions.PreservePixelFormat;
                image.StreamSource = stream;
                image.EndInit();
                image.Freeze();
                return image;
            }
        }

        public static FontFamily LoadEmbeddedFont()
        {
            lock (Gate)
            {
                if (cachedFont != null) return cachedFont;
                byte[] data = ReadBytes("Fonts/SourceHanSansSaira-Regular.ttf");
                string directory = pathsConfigured
                        ? fontCacheDirectory
                        : Path.Combine(Path.GetTempPath(), "PhiClient", "launcher-fonts");
                Directory.CreateDirectory(directory);
                string fontPath = Path.Combine(directory, "SourceHanSansSaira-Regular.ttf");
                bool needsWrite = !File.Exists(fontPath);
                if (!needsWrite)
                {
                    try
                    {
                        needsWrite = new FileInfo(fontPath).Length != data.Length
                                || !HashUtil.FixedTimeEquals(HashUtil.Sha256File(fontPath),
                                        HashUtil.Sha256Hex(data));
                    }
                    catch (IOException) { needsWrite = true; }
                }
                if (needsWrite)
                {
                    string temp = fontPath + "." + Guid.NewGuid().ToString("N") + ".tmp";
                    try
                    {
                        File.WriteAllBytes(temp, data);
                        if (File.Exists(fontPath))
                        {
                            try { File.Delete(fontPath); } catch (IOException) { }
                        }
                        File.Move(temp, fontPath);
                    }
                    catch (IOException)
                    {
                        fontPath = temp;
                    }
                    finally
                    {
                        if (temp != fontPath && File.Exists(temp))
                        {
                            try { File.Delete(temp); } catch (IOException) { }
                        }
                    }
                }

                ICollection<FontFamily> families = Fonts.GetFontFamilies(new Uri(fontPath, UriKind.Absolute));
                foreach (FontFamily family in families)
                {
                    Typeface typeface = new Typeface(family, FontStyles.Normal, FontWeights.Normal,
                            FontStretches.Normal);
                    GlyphTypeface glyphs;
                    if (typeface.TryGetGlyphTypeface(out glyphs)
                            && glyphs.CharacterToGlyphMap.ContainsKey('A')
                            && glyphs.CharacterToGlyphMap.ContainsKey('中')
                            && glyphs.CharacterToGlyphMap.ContainsKey('日')
                            && glyphs.CharacterToGlyphMap.ContainsKey('あ'))
                    {
                        cachedFont = family;
                        break;
                    }
                }
                if (cachedFont == null)
                    throw new InvalidOperationException("The embedded PhiClient font could not be loaded.");
                return cachedFont;
            }
        }

        private static Stream Open(string relativePath)
        {
            string normalized = relativePath.Replace('\\', '/').TrimStart('/');
            string suffix = "Resources/" + normalized;
            foreach (string resourceName in Assembly.GetManifestResourceNames())
            {
                string candidate = resourceName.Replace('\\', '/');
                int marker = candidate.LastIndexOf("Resources", StringComparison.OrdinalIgnoreCase);
                string canonical = marker >= 0 ? candidate.Substring(marker) : candidate;
                if (canonical.StartsWith("Resources.", StringComparison.OrdinalIgnoreCase))
                {
                    canonical = "Resources/" + canonical.Substring("Resources.".Length);
                }
                if (canonical.EndsWith(suffix, StringComparison.OrdinalIgnoreCase))
                {
                    Stream stream = Assembly.GetManifestResourceStream(resourceName);
                    if (stream != null) return stream;
                }
            }
            throw new FileNotFoundException("Embedded resource was not found: " + relativePath);
        }
    }

    /// <summary>Static language facade backed by the three embedded JSON tables.</summary>
    public static class PhiStrings
    {
        private static readonly object Gate = new object();
        private static readonly Dictionary<string, Dictionary<string, string>> Tables =
                new Dictionary<string, Dictionary<string, string>>(StringComparer.OrdinalIgnoreCase);
        private static string current = "zh_CN";

        public static event EventHandler LanguageChanged;

        public static string CurrentLanguage { get { return current; } }

        public static void SetLanguage(string language)
        {
            string normalized = NormalizeLanguage(language);
            lock (Gate)
            {
                if (string.Equals(current, normalized, StringComparison.OrdinalIgnoreCase)) return;
                current = normalized;
            }
            EventHandler handler = LanguageChanged;
            if (handler != null) handler(null, EventArgs.Empty);
        }

        public static string Get(string key)
        {
            string value;
            if (TryGet(current, key, out value)) return value;
            if (TryGet("en_US", key, out value)) return value;
            return key ?? string.Empty;
        }

        public static string Format(string key, params object[] args)
        {
            string format = Get(key);
            try { return string.Format(CultureInfo.InvariantCulture, format, args); }
            catch (FormatException) { return format; }
        }

        public static IDictionary<string, string> LoadTable(string language)
        {
            string normalized = NormalizeLanguage(language);
            lock (Gate)
            {
                Dictionary<string, string> cached;
                if (Tables.TryGetValue(normalized, out cached)) return new Dictionary<string, string>(cached);
                string json = ResourceStore.ReadText("Strings/" + normalized + ".json");
                Dictionary<string, object> root = MiniJson.ParseObject(Encoding.UTF8.GetBytes(json), normalized);
                Dictionary<string, string> table = new Dictionary<string, string>(StringComparer.Ordinal);
                foreach (KeyValuePair<string, object> pair in root)
                {
                    if (!(pair.Value is string)) throw new FormatException("Language value is not a string: " + pair.Key);
                    table[pair.Key] = (string)pair.Value;
                }
                Tables[normalized] = table;
                return new Dictionary<string, string>(table);
            }
        }

        public static string NormalizeLanguage(string language)
        {
            if (string.Equals(language, "en_US", StringComparison.OrdinalIgnoreCase)) return "en_US";
            if (string.Equals(language, "ja_JP", StringComparison.OrdinalIgnoreCase)) return "ja_JP";
            return "zh_CN";
        }

        private static bool TryGet(string language, string key, out string value)
        {
            lock (Gate)
            {
                Dictionary<string, string> table;
                if (!Tables.TryGetValue(language, out table))
                {
                    string json = ResourceStore.ReadText("Strings/" + language + ".json");
                    Dictionary<string, object> root = MiniJson.ParseObject(Encoding.UTF8.GetBytes(json), language);
                    table = new Dictionary<string, string>(StringComparer.Ordinal);
                    foreach (KeyValuePair<string, object> pair in root)
                    {
                        if (pair.Value is string) table[pair.Key] = (string)pair.Value;
                    }
                    Tables[language] = table;
                }
                return table.TryGetValue(key ?? string.Empty, out value);
            }
        }
    }
}
