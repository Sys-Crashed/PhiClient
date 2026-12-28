using System;

namespace PhiLauncher.Core
{
    /// <summary>Fixed portrait Launcher geometry with a macOS-style title bar and settings page.</summary>
    public static class CompactLauncherMetrics
    {
        public const double WindowWidth = 324.0;
        public const double WindowHeight = 486.0;
        public const double CornerRadius = 14.0;
        public const double TitleBarHeight = 40.0;
        public const double ContentPadding = 20.0;
        public const double TrafficLightDiameter = 12.0;
        public const double TrafficLightTop = 14.0;
        public const double TrafficLightFirstX = 18.0;
        public const double TrafficLightStep = 18.0;
        public const int TrafficLightCount = 2;

        public const double LogoSize = 88.0;
        public const double LogoTop = 108.0;
        public const double BrandTitleTop = 200.0;
        public const double BrandTitleHeight = 34.0;
        public const double BrandStatusTop = 236.0;
        public const double BrandStatusHeight = 20.0;
        public const double MainStatusTop = 274.0;
        public const double MainStatusHeight = 20.0;
        public const double MainProgressTop = 300.0;
        public const double MainProgressHeight = 4.0;

        public const double MainButtonWidth = 284.0;
        public const double MainButtonX = 20.0;
        public const double LaunchButtonTop = 348.0;
        public const double LaunchButtonHeight = 46.0;
        public const double SettingsButtonTop = 406.0;
        public const double SettingsButtonHeight = 42.0;

        public const double SettingsHeaderTop = 50.0;
        public const double SettingsHeaderHeight = 34.0;
        public const double SettingsBackWidth = 92.0;
        public const double UpdateCardTop = 96.0;
        public const double UpdateCardHeight = 110.0;
        public const double GameCardTop = 218.0;
        public const double GameCardHeight = 154.0;
        public const double SettingsStatusTop = 398.0;
        public const double SettingsStatusHeight = 20.0;
        public const double SettingsProgressTop = 424.0;
        public const double SettingsProgressHeight = 4.0;
        public const double SettingsMirrorTop = 438.0;
        public const double SettingsMirrorHeight = 34.0;
        public const double MirrorMenuTop = 256.0;
        public const double MirrorMenuPadding = 6.0;
        public const double MirrorMenuRowHeight = 30.0;
        public const double MirrorMenuRowGap = 2.0;

        public const double CardCornerRadius = 12.0;
        public const double CardInnerPadding = 14.0;
        public const double CheckButtonHeight = 34.0;

        public const int MemoryMinimumGb = 1;
        public const int MemoryMaximumGb = 16;

        public static double ContentWidth
        {
            get { return WindowWidth - ContentPadding * 2.0; }
        }

        public static double CardWidth
        {
            get { return WindowWidth - ContentPadding * 2.0; }
        }

        public static double MirrorMenuHeight
        {
            get
            {
                int count = MirrorSources.SelectorIds.Count;
                return MirrorMenuPadding * 2.0 + count * MirrorMenuRowHeight
                        + Math.Max(0, count - 1) * MirrorMenuRowGap;
            }
        }

        public static double TrafficLightX(int index)
        {
            return TrafficLightFirstX + TrafficLightStep * index;
        }

        public static WindowPlacement ComputeWindow(double workAreaWidthDips, double workAreaHeightDips,
                double dpiScale)
        {
            if (dpiScale <= 0.0) dpiScale = 1.0;
            double scale = Math.Min(1.0, Math.Min(workAreaWidthDips * 0.94 / WindowWidth,
                    workAreaHeightDips * 0.94 / WindowHeight));
            return new WindowPlacement
            {
                Scale = scale,
                WidthDips = WindowWidth * scale,
                HeightDips = WindowHeight * scale,
                PhysicalWidth = WindowWidth * scale * dpiScale,
                PhysicalHeight = WindowHeight * scale * dpiScale
            };
        }
    }

    /// <summary>Pixel dimensions produced by the compact window placement policy.</summary>
    public sealed class WindowPlacement
    {
        public double Scale { get; set; }
        public double WidthDips { get; set; }
        public double HeightDips { get; set; }
        public double PhysicalWidth { get; set; }
        public double PhysicalHeight { get; set; }
    }
}
