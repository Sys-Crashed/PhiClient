using System;
using System.Windows.Media;

namespace PhiLauncher
{
    /// <summary>Immutable L0-L5 palette matching the live PhiClient theme values.</summary>
    public sealed class PhiPalette
    {
        public Color Level0 { get; private set; }
        public Color Level1 { get; private set; }
        public Color Level2 { get; private set; }
        public Color Level3 { get; private set; }
        public Color Level4 { get; private set; }
        public Color Level5 { get; private set; }
        public Color Accent { get; private set; }
        public Color TextPrimary { get; private set; }
        public Color TextSecondary { get; private set; }
        public Color Sheen { get; private set; }
        public Color Danger { get; private set; }

        public PhiPalette(Color level0, Color level1, Color level2, Color level3, Color level4,
                Color level5, Color accent, Color textPrimary, Color textSecondary, Color sheen, Color danger)
        {
            Level0 = level0;
            Level1 = level1;
            Level2 = level2;
            Level3 = level3;
            Level4 = level4;
            Level5 = level5;
            Accent = accent;
            TextPrimary = textPrimary;
            TextSecondary = textSecondary;
            Sheen = sheen;
            Danger = danger;
        }

        public static PhiPalette Blend(PhiPalette from, PhiPalette to, double amount)
        {
            double t = Math.Max(0.0, Math.Min(1.0, amount));
            return new PhiPalette(
                    PhiColors.Mix(from.Level0, to.Level0, t), PhiColors.Mix(from.Level1, to.Level1, t),
                    PhiColors.Mix(from.Level2, to.Level2, t), PhiColors.Mix(from.Level3, to.Level3, t),
                    PhiColors.Mix(from.Level4, to.Level4, t), PhiColors.Mix(from.Level5, to.Level5, t),
                    PhiColors.Mix(from.Accent, to.Accent, t), PhiColors.Mix(from.TextPrimary, to.TextPrimary, t),
                    PhiColors.Mix(from.TextSecondary, to.TextSecondary, t), PhiColors.Mix(from.Sheen, to.Sheen, t),
                    PhiColors.Mix(from.Danger, to.Danger, t));
        }
    }

    /// <summary>Palette helpers, easing functions, and color interpolation.</summary>
    public static class PhiColors
    {
        public static Color Rgb(uint rgb)
        {
            return Color.FromRgb((byte)((rgb >> 16) & 0xFF), (byte)((rgb >> 8) & 0xFF), (byte)(rgb & 0xFF));
        }

        public static Color WithAlpha(Color color, double alpha)
        {
            double clamped = Math.Max(0.0, Math.Min(1.0, alpha));
            return Color.FromArgb((byte)Math.Round(clamped * 255.0), color.R, color.G, color.B);
        }

        public static Color Mix(Color from, Color to, double amount)
        {
            double t = Math.Max(0.0, Math.Min(1.0, amount));
            return Color.FromArgb(
                    (byte)Math.Round(from.A + (to.A - from.A) * t),
                    (byte)Math.Round(from.R + (to.R - from.R) * t),
                    (byte)Math.Round(from.G + (to.G - from.G) * t),
                    (byte)Math.Round(from.B + (to.B - from.B) * t));
        }

        public static SolidColorBrush Brush(Color color)
        {
            SolidColorBrush brush = new SolidColorBrush(color);
            brush.Freeze();
            return brush;
        }

        public static double EaseOutCubic(double t)
        {
            t = Math.Max(0.0, Math.Min(1.0, t));
            double inverse = 1.0 - t;
            return 1.0 - inverse * inverse * inverse;
        }

        public static double EaseInOutCubic(double t)
        {
            t = Math.Max(0.0, Math.Min(1.0, t));
            return t < 0.5 ? 4.0 * t * t * t : 1.0 - Math.Pow(-2.0 * t + 2.0, 3.0) / 2.0;
        }

        public static double SmoothStep(double t)
        {
            t = Math.Max(0.0, Math.Min(1.0, t));
            return t * t * (3.0 - 2.0 * t);
        }
    }

    /// <summary>Owns the 300 ms theme transition and never runs a clock while the palette is idle.</summary>
    public static class PhiThemeManager
    {
        private const double TransitionMs = 300.0;
        private static readonly PhiPalette DarkPalette = new PhiPalette(
                PhiColors.Rgb(0x0E0F12), PhiColors.Rgb(0x16181D), PhiColors.Rgb(0x1D2027),
                PhiColors.Rgb(0x262A33), PhiColors.Rgb(0x313641), PhiColors.Rgb(0x3E4553),
                PhiColors.Rgb(0xFFFFFF), PhiColors.Rgb(0xE8EAED), PhiColors.Rgb(0xA0A6B0),
                PhiColors.Rgb(0xFFFFFF), PhiColors.Rgb(0xE5484D));
        private static readonly PhiPalette LightPalette = new PhiPalette(
                PhiColors.Rgb(0xFFFFFF), PhiColors.Rgb(0xFCFCFD), PhiColors.Rgb(0xF6F7F9),
                PhiColors.Rgb(0xF0F1F4), PhiColors.Rgb(0xE7E9ED), PhiColors.Rgb(0xDDE0E6),
                PhiColors.Rgb(0x1C1E23), PhiColors.Rgb(0x111318), PhiColors.Rgb(0x626875),
                PhiColors.Rgb(0xDCDFE5), PhiColors.Rgb(0xB42318));
        private static PhiPalette active = LightPalette;
        private static PhiPalette previous = LightPalette;
        private static DateTime transitionStart;
        private static bool transitioning;
        private static EventHandler frameHandler;

        public static event EventHandler ThemeChanged;

        public static PhiPalette Light { get { return LightPalette; } }
        public static PhiPalette Dark { get { return DarkPalette; } }

        public static string Mode
        {
            get { return active == DarkPalette ? "dark" : "light"; }
        }

        public static PhiPalette Current
        {
            get
            {
                if (!transitioning) return active;
                double elapsed = (DateTime.UtcNow - transitionStart).TotalMilliseconds;
                double amount = PhiColors.SmoothStep(Math.Min(1.0, elapsed / TransitionMs));
                return PhiPalette.Blend(previous, active, amount);
            }
        }

        public static void SetMode(string mode, bool immediate)
        {
            PhiPalette target = string.Equals(mode, "dark", StringComparison.OrdinalIgnoreCase)
                    ? DarkPalette : LightPalette;
            if (target == active)
            {
                if (!immediate)
                {
                    transitioning = false;
                    StopClock();
                    Raise();
                }
                return;
            }
            previous = Current;
            active = target;
            if (immediate)
            {
                transitioning = false;
                StopClock();
                Raise();
                return;
            }
            transitionStart = DateTime.UtcNow;
            transitioning = true;
            EnsureClock();
            Raise();
        }

        public static bool IsTransitioning { get { return transitioning; } }

        private static void EnsureClock()
        {
            if (frameHandler == null) frameHandler = OnFrame;
            PhiFrameClock.Subscribe(frameHandler);
        }

        private static void StopClock()
        {
            if (frameHandler != null) PhiFrameClock.Unsubscribe(frameHandler);
        }

        private static void OnFrame(object sender, EventArgs args)
        {
            double elapsed = (DateTime.UtcNow - transitionStart).TotalMilliseconds;
            if (elapsed >= TransitionMs)
            {
                transitioning = false;
                StopClock();
            }
            Raise();
        }

        private static void Raise()
        {
            EventHandler handler = ThemeChanged;
            if (handler != null) handler(null, EventArgs.Empty);
        }
    }
}
