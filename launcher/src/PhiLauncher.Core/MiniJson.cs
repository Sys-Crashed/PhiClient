using System;
using System.Collections;
using System.Collections.Generic;
using System.Globalization;
using System.Text;

namespace PhiLauncher.Core
{
    /// <summary>Strict, allocation-bounded JSON parser used for settings, feeds, and state files.</summary>
    public static class MiniJson
    {
        private const int MaxDepth = 64;
        private static readonly UTF8Encoding StrictUtf8 = new UTF8Encoding(false, true);

        public static object Parse(byte[] utf8)
        {
            if (utf8 == null)
            {
                throw new FormatException("JSON input is null.");
            }

            string text;
            try
            {
                text = StrictUtf8.GetString(utf8);
            }
            catch (DecoderFallbackException error)
            {
                throw new FormatException("JSON input is not valid UTF-8.", error);
            }
            return Parse(text);
        }

        public static object Parse(string text)
        {
            if (text == null)
            {
                throw new FormatException("JSON input is null.");
            }

            Parser parser = new Parser(text);
            object value = parser.ReadValue(0);
            parser.SkipWhitespace();
            if (!parser.AtEnd)
            {
                throw parser.Error("Unexpected trailing content.");
            }
            return value;
        }

        public static Dictionary<string, object> ParseObject(byte[] utf8, string context)
        {
            object value = Parse(utf8);
            Dictionary<string, object> obj = value as Dictionary<string, object>;
            if (obj == null)
            {
                throw new FormatException((context ?? "JSON document") + " must be an object.");
            }
            return obj;
        }

        public static Dictionary<string, object> AsObject(object value, string context)
        {
            Dictionary<string, object> obj = value as Dictionary<string, object>;
            if (obj == null)
            {
                throw new FormatException((context ?? "Value") + " must be an object.");
            }
            return obj;
        }

        public static IList<object> AsArray(object value, string context)
        {
            IList<object> array = value as IList<object>;
            if (array == null)
            {
                throw new FormatException((context ?? "Value") + " must be an array.");
            }
            return array;
        }

        private sealed class Parser
        {
            private readonly string text;
            private int index;

            internal Parser(string text)
            {
                this.text = text;
            }

            internal bool AtEnd
            {
                get { return index >= text.Length; }
            }

            internal FormatException Error(string message)
            {
                return new FormatException(message + " Position: " + index + ".");
            }

            internal void SkipWhitespace()
            {
                while (index < text.Length)
                {
                    char c = text[index];
                    if (c == ' ' || c == '\t' || c == '\r' || c == '\n')
                    {
                        index++;
                    }
                    else
                    {
                        break;
                    }
                }
            }

            internal object ReadValue(int depth)
            {
                if (depth > MaxDepth)
                {
                    throw Error("JSON nesting exceeds the supported limit.");
                }

                SkipWhitespace();
                if (index >= text.Length)
                {
                    throw Error("Unexpected end of JSON.");
                }

                char c = text[index];
                if (c == '{') return ReadObject(depth + 1);
                if (c == '[') return ReadArray(depth + 1);
                if (c == '"') return ReadString();
                if (c == 't') return ReadLiteral("true", true);
                if (c == 'f') return ReadLiteral("false", false);
                if (c == 'n') return ReadLiteral("null", null);
                if (c == '-' || (c >= '0' && c <= '9')) return ReadNumber();
                throw Error("Unexpected character '" + c + "'.");
            }

            private Dictionary<string, object> ReadObject(int depth)
            {
                Dictionary<string, object> result = new Dictionary<string, object>(StringComparer.Ordinal);
                index++;
                SkipWhitespace();
                if (index < text.Length && text[index] == '}')
                {
                    index++;
                    return result;
                }

                while (true)
                {
                    SkipWhitespace();
                    if (index >= text.Length || text[index] != '"')
                    {
                        throw Error("Object key must be a string.");
                    }
                    string key = ReadString();
                    if (result.ContainsKey(key))
                    {
                        throw Error("Duplicate JSON key '" + key + "'.");
                    }
                    SkipWhitespace();
                    if (index >= text.Length || text[index] != ':')
                    {
                        throw Error("Expected ':' after object key.");
                    }
                    index++;
                    result.Add(key, ReadValue(depth));
                    SkipWhitespace();
                    if (index >= text.Length)
                    {
                        throw Error("Unterminated JSON object.");
                    }
                    char separator = text[index++];
                    if (separator == '}')
                    {
                        return result;
                    }
                    if (separator != ',')
                    {
                        throw Error("Expected ',' or '}' in JSON object.");
                    }
                }
            }

            private IList<object> ReadArray(int depth)
            {
                IList<object> result = new List<object>();
                index++;
                SkipWhitespace();
                if (index < text.Length && text[index] == ']')
                {
                    index++;
                    return result;
                }

                while (true)
                {
                    result.Add(ReadValue(depth));
                    SkipWhitespace();
                    if (index >= text.Length)
                    {
                        throw Error("Unterminated JSON array.");
                    }
                    char separator = text[index++];
                    if (separator == ']')
                    {
                        return result;
                    }
                    if (separator != ',')
                    {
                        throw Error("Expected ',' or ']' in JSON array.");
                    }
                }
            }

            private string ReadString()
            {
                index++;
                StringBuilder builder = new StringBuilder();
                while (index < text.Length)
                {
                    char c = text[index++];
                    if (c == '"')
                    {
                        return builder.ToString();
                    }
                    if (c < 0x20)
                    {
                        throw Error("Unescaped control character in JSON string.");
                    }
                    if (c != '\\')
                    {
                        builder.Append(c);
                        continue;
                    }

                    if (index >= text.Length)
                    {
                        throw Error("Unterminated JSON escape.");
                    }

                    char escape = text[index++];
                    switch (escape)
                    {
                        case '"': builder.Append('"'); break;
                        case '\\': builder.Append('\\'); break;
                        case '/': builder.Append('/'); break;
                        case 'b': builder.Append('\b'); break;
                        case 'f': builder.Append('\f'); break;
                        case 'n': builder.Append('\n'); break;
                        case 'r': builder.Append('\r'); break;
                        case 't': builder.Append('\t'); break;
                        case 'u':
                            if (index + 4 > text.Length)
                            {
                                throw Error("Incomplete Unicode escape.");
                            }
                            int code;
                            if (!int.TryParse(text.Substring(index, 4), NumberStyles.HexNumber,
                                    CultureInfo.InvariantCulture, out code))
                            {
                                throw Error("Invalid Unicode escape.");
                            }
                            builder.Append((char)code);
                            index += 4;
                            break;
                        default:
                            throw Error("Unsupported JSON escape.");
                    }
                }
                throw Error("Unterminated JSON string.");
            }

            private object ReadLiteral(string literal, object value)
            {
                if (index + literal.Length > text.Length
                        || string.CompareOrdinal(text, index, literal, 0, literal.Length) != 0)
                {
                    throw Error("Invalid JSON literal.");
                }
                index += literal.Length;
                return value;
            }

            private object ReadNumber()
            {
                int start = index;
                if (text[index] == '-')
                {
                    index++;
                    if (index >= text.Length)
                    {
                        throw Error("Invalid JSON number.");
                    }
                }

                if (text[index] == '0')
                {
                    index++;
                    if (index < text.Length && text[index] >= '0' && text[index] <= '9')
                    {
                        throw Error("Leading zero is not allowed in JSON numbers.");
                    }
                }
                else
                {
                    if (text[index] < '1' || text[index] > '9')
                    {
                        throw Error("Invalid JSON number.");
                    }
                    while (index < text.Length && text[index] >= '0' && text[index] <= '9')
                    {
                        index++;
                    }
                }

                bool floating = false;
                if (index < text.Length && text[index] == '.')
                {
                    floating = true;
                    index++;
                    int fractionStart = index;
                    while (index < text.Length && text[index] >= '0' && text[index] <= '9')
                    {
                        index++;
                    }
                    if (fractionStart == index)
                    {
                        throw Error("Invalid JSON fraction.");
                    }
                }

                if (index < text.Length && (text[index] == 'e' || text[index] == 'E'))
                {
                    floating = true;
                    index++;
                    if (index < text.Length && (text[index] == '+' || text[index] == '-'))
                    {
                        index++;
                    }
                    int exponentStart = index;
                    while (index < text.Length && text[index] >= '0' && text[index] <= '9')
                    {
                        index++;
                    }
                    if (exponentStart == index)
                    {
                        throw Error("Invalid JSON exponent.");
                    }
                }

                string token = text.Substring(start, index - start);
                if (!floating)
                {
                    long integer;
                    if (long.TryParse(token, NumberStyles.AllowLeadingSign, CultureInfo.InvariantCulture, out integer))
                    {
                        return integer;
                    }
                }

                double number;
                if (!double.TryParse(token, NumberStyles.Float, CultureInfo.InvariantCulture, out number)
                        || double.IsNaN(number) || double.IsInfinity(number))
                {
                    throw Error("Invalid JSON number.");
                }
                return number;
            }
        }
    }

    /// <summary>Deterministic JSON writer for readable persistence and canonical signing input.</summary>
    public static class JsonWrite
    {
        public static string Serialize(object value, bool indented)
        {
            StringBuilder builder = new StringBuilder(512);
            WriteValue(builder, value, indented, 0);
            if (indented)
            {
                builder.Append('\n');
            }
            return builder.ToString();
        }

        private static void WriteValue(StringBuilder builder, object value, bool indented, int depth)
        {
            if (value == null)
            {
                builder.Append("null");
                return;
            }

            if (value is string) { WriteString(builder, (string)value); return; }
            if (value is bool) { builder.Append((bool)value ? "true" : "false"); return; }
            if (value is byte || value is short || value is int || value is long
                    || value is ushort || value is uint || value is ulong)
            {
                builder.Append(Convert.ToString(value, CultureInfo.InvariantCulture));
                return;
            }
            if (value is float || value is double || value is decimal)
            {
                builder.Append(Convert.ToString(value, CultureInfo.InvariantCulture));
                return;
            }

            IDictionary<string, object> objectValue = value as IDictionary<string, object>;
            if (objectValue != null)
            {
                WriteObject(builder, objectValue, indented, depth);
                return;
            }

            IDictionary<string, string> stringMap = value as IDictionary<string, string>;
            if (stringMap != null)
            {
                Dictionary<string, object> boxed = new Dictionary<string, object>(StringComparer.Ordinal);
                foreach (KeyValuePair<string, string> pair in stringMap)
                {
                    boxed[pair.Key] = pair.Value;
                }
                WriteObject(builder, boxed, indented, depth);
                return;
            }

            IDictionary dictionary = value as IDictionary;
            if (dictionary != null)
            {
                Dictionary<string, object> boxed = new Dictionary<string, object>(StringComparer.Ordinal);
                foreach (DictionaryEntry pair in dictionary)
                {
                    boxed[Convert.ToString(pair.Key, CultureInfo.InvariantCulture)] = pair.Value;
                }
                WriteObject(builder, boxed, indented, depth);
                return;
            }

            IEnumerable sequence = value as IEnumerable;
            if (sequence != null)
            {
                WriteArray(builder, sequence, indented, depth);
                return;
            }

            throw new InvalidOperationException("Unsupported JSON value type: " + value.GetType().FullName);
        }

        private static void WriteObject(StringBuilder builder, IDictionary<string, object> value,
                bool indented, int depth)
        {
            builder.Append('{');
            if (value.Count == 0)
            {
                builder.Append('}');
                return;
            }

            List<string> keys = new List<string>(value.Keys);
            keys.Sort(StringComparer.Ordinal);
            for (int i = 0; i < keys.Count; i++)
            {
                if (i > 0) builder.Append(',');
                if (indented)
                {
                    builder.Append('\n');
                    builder.Append(' ', (depth + 1) * 2);
                }
                WriteString(builder, keys[i]);
                builder.Append(indented ? ": " : ":");
                WriteValue(builder, value[keys[i]], indented, depth + 1);
            }
            if (indented)
            {
                builder.Append('\n');
                builder.Append(' ', depth * 2);
            }
            builder.Append('}');
        }

        private static void WriteArray(StringBuilder builder, IEnumerable value, bool indented, int depth)
        {
            List<object> items = new List<object>();
            foreach (object item in value)
            {
                items.Add(item);
            }
            builder.Append('[');
            if (items.Count == 0)
            {
                builder.Append(']');
                return;
            }
            for (int i = 0; i < items.Count; i++)
            {
                if (i > 0) builder.Append(',');
                if (indented)
                {
                    builder.Append('\n');
                    builder.Append(' ', (depth + 1) * 2);
                }
                WriteValue(builder, items[i], indented, depth + 1);
            }
            if (indented)
            {
                builder.Append('\n');
                builder.Append(' ', depth * 2);
            }
            builder.Append(']');
        }

        private static void WriteString(StringBuilder builder, string value)
        {
            builder.Append('"');
            for (int i = 0; i < value.Length; i++)
            {
                char c = value[i];
                switch (c)
                {
                    case '"': builder.Append("\\\""); break;
                    case '\\': builder.Append("\\\\"); break;
                    case '\b': builder.Append("\\b"); break;
                    case '\f': builder.Append("\\f"); break;
                    case '\n': builder.Append("\\n"); break;
                    case '\r': builder.Append("\\r"); break;
                    case '\t': builder.Append("\\t"); break;
                    default:
                        if (c < 0x20)
                        {
                            builder.Append("\\u");
                            builder.Append(((int)c).ToString("x4", CultureInfo.InvariantCulture));
                        }
                        else
                        {
                            builder.Append(c);
                        }
                        break;
                }
            }
            builder.Append('"');
        }
    }

    /// <summary>Typed accessors that turn malformed JSON fields into explicit format errors.</summary>
    public static class JsonAccess
    {
        public static string RequireString(IDictionary<string, object> obj, string key, string context)
        {
            object value;
            if (!obj.TryGetValue(key, out value) || !(value is string))
            {
                throw new FormatException((context ?? "Object") + "." + key + " must be a string.");
            }
            return (string)value;
        }

        public static string OptionalString(IDictionary<string, object> obj, string key, string fallback)
        {
            object value;
            if (!obj.TryGetValue(key, out value) || value == null) return fallback;
            if (!(value is string)) throw new FormatException(key + " must be a string.");
            return (string)value;
        }

        public static int RequireInt(IDictionary<string, object> obj, string key, string context)
        {
            object value;
            if (!obj.TryGetValue(key, out value))
            {
                throw new FormatException((context ?? "Object") + "." + key + " is required.");
            }
            return ToInt(value, (context ?? "Object") + "." + key);
        }

        public static int OptionalInt(IDictionary<string, object> obj, string key, int fallback)
        {
            object value;
            if (!obj.TryGetValue(key, out value) || value == null) return fallback;
            return ToInt(value, key);
        }

        public static long RequireLong(IDictionary<string, object> obj, string key, string context)
        {
            object value;
            if (!obj.TryGetValue(key, out value))
            {
                throw new FormatException((context ?? "Object") + "." + key + " is required.");
            }
            return ToLong(value, (context ?? "Object") + "." + key);
        }

        public static long OptionalLong(IDictionary<string, object> obj, string key, long fallback)
        {
            object value;
            if (!obj.TryGetValue(key, out value) || value == null) return fallback;
            return ToLong(value, key);
        }

        public static bool OptionalBool(IDictionary<string, object> obj, string key, bool fallback)
        {
            object value;
            if (!obj.TryGetValue(key, out value) || value == null) return fallback;
            if (!(value is bool)) throw new FormatException(key + " must be a boolean.");
            return (bool)value;
        }

        public static IDictionary<string, object> RequireObject(IDictionary<string, object> obj,
                string key, string context)
        {
            object value;
            if (!obj.TryGetValue(key, out value))
            {
                throw new FormatException((context ?? "Object") + "." + key + " is required.");
            }
            return MiniJson.AsObject(value, (context ?? "Object") + "." + key);
        }

        public static IList<object> OptionalArray(IDictionary<string, object> obj, string key)
        {
            object value;
            if (!obj.TryGetValue(key, out value) || value == null) return new List<object>();
            return MiniJson.AsArray(value, key);
        }

        public static IList<object> RequireArray(IDictionary<string, object> obj, string key, string context)
        {
            object value;
            if (!obj.TryGetValue(key, out value))
            {
                throw new FormatException((context ?? "Object") + "." + key + " is required.");
            }
            return MiniJson.AsArray(value, (context ?? "Object") + "." + key);
        }

        private static int ToInt(object value, string context)
        {
            long number = ToLong(value, context);
            if (number < int.MinValue || number > int.MaxValue)
            {
                throw new FormatException(context + " is outside the 32-bit integer range.");
            }
            return (int)number;
        }

        private static long ToLong(object value, string context)
        {
            if (value is long) return (long)value;
            if (value is int) return (int)value;
            double number = value is double ? (double)value : double.NaN;
            if (double.IsNaN(number) || number < long.MinValue || number > long.MaxValue
                    || Math.Abs(number - Math.Truncate(number)) > 0.000001d)
            {
                throw new FormatException(context + " must be an integer.");
            }
            return (long)number;
        }
    }
}
