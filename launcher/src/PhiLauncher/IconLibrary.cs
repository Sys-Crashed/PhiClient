using System;
using System.Collections.Generic;
using System.Text.RegularExpressions;
using System.Windows;
using System.Windows.Media;

namespace PhiLauncher
{
    /// <summary>Parsed vector icon sourced from PhiClient's normalized SVG files.</summary>
    public sealed class SvgIconData
    {
        public string Name { get; set; }
        public double ViewBoxWidth { get; set; }
        public double ViewBoxHeight { get; set; }
        public bool StrokeOnly { get; set; }
        public double StrokeWidth { get; set; }
        public IList<Geometry> Paths { get; set; }

        public SvgIconData()
        {
            Name = string.Empty;
            Paths = new List<Geometry>();
        }
    }

    /// <summary>Loads bundled SVG icons once and draws them with WPF vector geometry.</summary>
    public static class IconLibrary
    {
        private static readonly Dictionary<string, SvgIconData> Cache =
                new Dictionary<string, SvgIconData>(StringComparer.OrdinalIgnoreCase);
        private static readonly object Gate = new object();

        public static SvgIconData Get(string name)
        {
            string normalized = NormalizeName(name);
            lock (Gate)
            {
                SvgIconData cached;
                if (Cache.TryGetValue(normalized, out cached)) return cached;
                string svg = ResourceStore.ReadText("Icons/icon-" + normalized + ".svg");
                SvgIconData data = Parse(normalized, svg);
                Cache[normalized] = data;
                return data;
            }
        }

        public static void Draw(DrawingContext drawingContext, string name, double centerX,
                double centerY, double size, Color color)
        {
            Draw(drawingContext, name, centerX, centerY, size, color, false);
        }

        public static void Draw(DrawingContext drawingContext, string name, double centerX,
                double centerY, double size, Color color, bool flipHorizontal)
        {
            SvgIconData data = Get(name);
            double left = centerX - size * 0.5;
            double top = centerY - size * 0.5;
            double scaleX = size / Math.Max(1.0, data.ViewBoxWidth);
            double scaleY = size / Math.Max(1.0, data.ViewBoxHeight);
            TransformGroup transform = new TransformGroup();
            transform.Children.Add(new ScaleTransform(scaleX, scaleY));
            transform.Children.Add(new TranslateTransform(left, top));
            if (flipHorizontal)
                transform.Children.Add(new ScaleTransform(-1.0, 1.0, centerX, centerY));
            drawingContext.PushTransform(transform);
            if (data.StrokeOnly)
            {
                Pen pen = new Pen(new SolidColorBrush(color), data.StrokeWidth)
                {
                    StartLineCap = PenLineCap.Round,
                    EndLineCap = PenLineCap.Round,
                    LineJoin = PenLineJoin.Round
                };
                pen.Freeze();
                foreach (Geometry path in data.Paths) drawingContext.DrawGeometry(null, pen, path);
            }
            else
            {
                SolidColorBrush brush = new SolidColorBrush(color);
                brush.Freeze();
                foreach (Geometry path in data.Paths) drawingContext.DrawGeometry(brush, null, path);
            }
            drawingContext.Pop();
        }

        private static SvgIconData Parse(string name, string svg)
        {
            Match viewBox = Regex.Match(svg, @"viewBox\s*=\s*""([^""]+)""", RegexOptions.IgnoreCase);
            double width = 1024.0;
            double height = 1024.0;
            if (viewBox.Success)
            {
                string[] parts = viewBox.Groups[1].Value.Split(new char[] { ' ', ',' },
                        StringSplitOptions.RemoveEmptyEntries);
                double parsed;
                if (parts.Length == 4 && double.TryParse(parts[2], out parsed)) width = parsed;
                if (parts.Length == 4 && double.TryParse(parts[3], out parsed)) height = parsed;
            }
            Match svgTag = Regex.Match(svg, @"<svg\b[^>]*>", RegexOptions.IgnoreCase);
            bool strokeOnly = svgTag.Success
                    && Regex.IsMatch(svgTag.Value, @"\bfill\s*=\s*""none""", RegexOptions.IgnoreCase)
                    && Regex.IsMatch(svgTag.Value, @"\bstroke\s*=\s*""currentColor""", RegexOptions.IgnoreCase);
            double strokeWidth = 1.0;
            Match stroke = Regex.Match(svg, @"\bstroke-width\s*=\s*""([^""]+)""", RegexOptions.IgnoreCase);
            if (stroke.Success)
                double.TryParse(stroke.Groups[1].Value, System.Globalization.NumberStyles.Float,
                        System.Globalization.CultureInfo.InvariantCulture, out strokeWidth);

            SvgIconData data = new SvgIconData
            {
                Name = name,
                ViewBoxWidth = width,
                ViewBoxHeight = height,
                StrokeOnly = strokeOnly,
                StrokeWidth = strokeWidth
            };
            foreach (Match match in Regex.Matches(svg, @"<path\b[^>]*\bd\s*=\s*""([^""]+)""",
                    RegexOptions.IgnoreCase))
            {
                Geometry geometry = Geometry.Parse(match.Groups[1].Value);
                PathGeometry pathGeometry = geometry as PathGeometry;
                if (pathGeometry != null) pathGeometry.FillRule = FillRule.Nonzero;
                if (geometry.CanFreeze) geometry.Freeze();
                data.Paths.Add(geometry);
            }
            if (data.Paths.Count == 0) throw new FormatException("SVG icon has no paths: " + name);
            return data;
        }

        private static string NormalizeName(string name)
        {
            string value = (name ?? string.Empty).Trim().ToLowerInvariant();
            if (value.StartsWith("icon-", StringComparison.Ordinal)) value = value.Substring(5);
            if (value.EndsWith(".svg", StringComparison.Ordinal)) value = value.Substring(0, value.Length - 4);
            return value;
        }
    }
}
