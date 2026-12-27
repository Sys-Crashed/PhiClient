using System;
using System.Diagnostics;
using System.Globalization;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using PhiLauncher.Core;

namespace PhiLauncher
{
    /// <summary>Small helpers for the compact macOS-style Launcher surface.</summary>
    public static class Ui
    {
        private static FontFamily fontFamily;

        public static FontFamily FontFamily
        {
            get
            {
                if (fontFamily == null) fontFamily = ResourceStore.LoadEmbeddedFont();
                return fontFamily;
            }
        }

        public static CompactTextBlock Text(string value, double size, Func<PhiPalette, Color> color)
        {
            return new CompactTextBlock
            {
                Text = value ?? string.Empty,
                FontSize = size,
                ColorSelector = color
            };
        }

        public static CompactTextBlock TextKey(string key, double size, Func<PhiPalette, Color> color)
        {
            return new CompactTextBlock
            {
                Text = PhiStrings.Get(key),
                LocalizationKey = key,
                FontSize = size,
                ColorSelector = color
            };
        }

        public static void Place(Canvas canvas, FrameworkElement element, double left, double top,
                double width, double height)
        {
            element.Width = width;
            element.Height = height;
            Canvas.SetLeft(element, left);
            Canvas.SetTop(element, top);
            canvas.Children.Add(element);
        }
    }

    /// <summary>Theme-aware text using PhiClient's single Regular font face.</summary>
    public sealed class CompactTextBlock : TextBlock
    {
        private const double TextFadeMs = 150.0;
        private const double ShowFadeMs = 150.0;
        private const double HideFadeMs = 120.0;
        private Func<PhiPalette, Color> colorSelector = p => p.TextPrimary;
        private double opacityValue = 1.0;
        private double opacityFrom = 1.0;
        private double opacityTo = 1.0;
        private double offsetValue;
        private double offsetFrom;
        private double offsetTo;
        private long motionStartTimestamp;
        private double motionDuration;
        private bool hideWhenComplete;
        private bool visibilityTarget = true;
        private TranslateTransform motionTransform;
        private EventHandler frameHandler;
        private bool frameSubscribed;

        public string LocalizationKey { get; set; }

        public Func<PhiPalette, Color> ColorSelector
        {
            get { return colorSelector; }
            set { colorSelector = value ?? (p => p.TextPrimary); RefreshTheme(); }
        }

        public CompactTextBlock()
        {
            FontFamily = Ui.FontFamily;
            FontWeight = FontWeights.Normal;
            Foreground = PhiColors.Brush(PhiThemeManager.Current.TextPrimary);
            TextOptions.SetTextFormattingMode(this, TextFormattingMode.Ideal);
            TextOptions.SetTextRenderingMode(this, TextRenderingMode.ClearType);
            Loaded += delegate
            {
                PhiThemeManager.ThemeChanged += OnThemeChanged;
                PhiStrings.LanguageChanged += OnLanguageChanged;
                RefreshTheme();
                RefreshLanguage();
                if (!visibilityTarget)
                {
                    Visibility = Visibility.Hidden;
                    ClearMotionVisual();
                }
            };
            Unloaded += delegate
            {
                PhiThemeManager.ThemeChanged -= OnThemeChanged;
                PhiStrings.LanguageChanged -= OnLanguageChanged;
                StopFrame();
                ClearMotionVisual();
            };
        }

        public void RefreshTheme()
        {
            Foreground = PhiColors.Brush(colorSelector(PhiThemeManager.Current));
        }

        public void RefreshLanguage()
        {
            if (!string.IsNullOrEmpty(LocalizationKey)) Text = PhiStrings.Get(LocalizationKey);
        }

        public void SetTextAnimated(string value)
        {
            string next = value ?? string.Empty;
            if (string.Equals(Text, next, StringComparison.Ordinal)) return;
            if (!visibilityTarget && Visibility == Visibility.Visible) return;
            Text = next;
            if (!IsLoaded || !IsVisible || !visibilityTarget) return;
            BeginMotion(0.55, 1.0, 2.0, 0.0, TextFadeMs, false);
        }

        public void SetVisibleAnimated(bool visible)
        {
            if (visibilityTarget == visible) return;
            visibilityTarget = visible;
            if (!IsLoaded)
            {
                Visibility = visible ? Visibility.Visible : Visibility.Hidden;
                ClearMotionVisual();
                StopFrame();
                return;
            }
            if (visible)
            {
                Visibility = Visibility.Visible;
                if (!IsVisible)
                {
                    ClearMotionVisual();
                    StopFrame();
                    return;
                }
                StopFrame();
                motionDuration = 0.0;
                BeginMotion(0.0, 1.0, 3.0, 0.0, ShowFadeMs, false);
            }
            else
            {
                if (Visibility != Visibility.Visible || !IsVisible)
                {
                    Visibility = Visibility.Hidden;
                    ClearMotionVisual();
                    StopFrame();
                    return;
                }
                BeginMotion(opacityValue, 0.0, offsetValue, -2.0, HideFadeMs, true);
            }
        }

        private void BeginMotion(double fromOpacity, double toOpacity, double fromOffset,
                double toOffset, double duration, bool hideOnComplete)
        {
            opacityFrom = fromOpacity;
            opacityTo = toOpacity;
            offsetFrom = fromOffset;
            offsetTo = toOffset;
            opacityValue = fromOpacity;
            offsetValue = fromOffset;
            motionStartTimestamp = Stopwatch.GetTimestamp();
            motionDuration = Math.Max(1.0, duration);
            hideWhenComplete = hideOnComplete;
            ApplyMotion();
            EnsureFrame();
        }

        private void ApplyMotion()
        {
            Opacity = Math.Max(0.0, Math.Min(1.0, opacityValue));
            if (motionTransform == null) motionTransform = new TranslateTransform();
            motionTransform.Y = offsetValue;
            RenderTransform = motionTransform;
        }

        private void ClearMotionVisual()
        {
            opacityValue = 1.0;
            offsetValue = 0.0;
            opacityTo = 1.0;
            Opacity = 1.0;
            if (motionTransform != null) motionTransform.Y = 0.0;
            RenderTransform = null;
        }

        private void EnsureFrame()
        {
            if (frameHandler == null) frameHandler = OnFrame;
            if (frameSubscribed) return;
            frameSubscribed = true;
            PhiFrameClock.Subscribe(frameHandler);
        }

        private void StopFrame()
        {
            if (!frameSubscribed || frameHandler == null) return;
            frameSubscribed = false;
            PhiFrameClock.Unsubscribe(frameHandler);
        }

        private void OnFrame(object sender, EventArgs args)
        {
            double elapsedMs = (Stopwatch.GetTimestamp() - motionStartTimestamp)
                    * 1000.0 / Stopwatch.Frequency;
            double progress = Math.Max(0.0, Math.Min(1.0, elapsedMs / motionDuration));
            double eased = PhiColors.EaseOutCubic(progress);
            opacityValue = opacityFrom + (opacityTo - opacityFrom) * eased;
            offsetValue = offsetFrom + (offsetTo - offsetFrom) * eased;
            ApplyMotion();
            if (progress < 1.0) return;
            motionDuration = 0.0;
            if (hideWhenComplete)
            {
                Visibility = Visibility.Hidden;
                hideWhenComplete = false;
                ClearMotionVisual();
            }
            else
            {
                ClearMotionVisual();
            }
            StopFrame();
        }

        private void OnThemeChanged(object sender, EventArgs args) { RefreshTheme(); }
        private void OnLanguageChanged(object sender, EventArgs args) { RefreshLanguage(); }
    }

    /// <summary>Theme-aware PhiClient SVG icon element.</summary>
    public sealed class CompactIconView : FrameworkElement
    {
        private string iconName = "home";
        private Func<PhiPalette, Color> colorSelector = p => p.TextPrimary;

        public string IconName
        {
            get { return iconName; }
            set { iconName = value; InvalidateVisual(); }
        }

        public Func<PhiPalette, Color> ColorSelector
        {
            get { return colorSelector; }
            set { colorSelector = value ?? (p => p.TextPrimary); InvalidateVisual(); }
        }

        public CompactIconView()
        {
            IsHitTestVisible = false;
            Loaded += delegate { PhiThemeManager.ThemeChanged += OnThemeChanged; };
            Unloaded += delegate { PhiThemeManager.ThemeChanged -= OnThemeChanged; };
        }

        protected override void OnRender(DrawingContext drawingContext)
        {
            base.OnRender(drawingContext);
            double size = Math.Min(ActualWidth, ActualHeight);
            if (size <= 0.0) return;
            IconLibrary.Draw(drawingContext, iconName, ActualWidth * 0.5, ActualHeight * 0.5,
                    size, colorSelector(PhiThemeManager.Current));
        }

        private void OnThemeChanged(object sender, EventArgs args) { InvalidateVisual(); }
    }

    /// <summary>Static rounded surface used for the compact settings card.</summary>
    public sealed class RoundedPanel : Decorator
    {
        private const double HoverInMs = 140.0;
        private const double HoverOutMs = 340.0;
        private Func<PhiPalette, Color> fillSelector = p => p.Level2;
        private double cornerRadius = CompactLauncherMetrics.CardCornerRadius;
        private double surfaceOpacity = 1.0;
        private bool interactiveHover;
        private double hoverProgress;
        private double hoverFrom;
        private double hoverTo;
        private long hoverStartTimestamp;
        private double hoverDuration;
        private EventHandler frameHandler;
        private bool frameSubscribed;

        public Func<PhiPalette, Color> FillSelector
        {
            get { return fillSelector; }
            set { fillSelector = value ?? (p => p.Level2); InvalidateVisual(); }
        }

        public double CornerRadius
        {
            get { return cornerRadius; }
            set { cornerRadius = Math.Max(0.0, value); InvalidateVisual(); }
        }

        public double SurfaceOpacity
        {
            get { return surfaceOpacity; }
            set { surfaceOpacity = Math.Max(0.0, Math.Min(1.0, value)); InvalidateVisual(); }
        }

        public bool InteractiveHover
        {
            get { return interactiveHover; }
            set
            {
                if (interactiveHover == value) return;
                interactiveHover = value;
                if (!interactiveHover)
                {
                    hoverProgress = 0.0;
                    hoverDuration = 0.0;
                    StopFrame();
                }
                InvalidateVisual();
            }
        }

        public RoundedPanel()
        {
            Loaded += delegate { PhiThemeManager.ThemeChanged += OnThemeChanged; };
            Unloaded += delegate
            {
                PhiThemeManager.ThemeChanged -= OnThemeChanged;
                hoverProgress = 0.0;
                hoverDuration = 0.0;
                StopFrame();
            };
        }

        protected override void OnRender(DrawingContext drawingContext)
        {
            base.OnRender(drawingContext);
            if (ActualWidth <= 0.0 || ActualHeight <= 0.0) return;
            PhiPalette palette = PhiThemeManager.Current;
            Color color = fillSelector(palette);
            if (interactiveHover && hoverProgress > 0.001)
                color = PhiColors.Mix(color, palette.Level3, hoverProgress * 0.55);
            color = PhiColors.WithAlpha(color, surfaceOpacity);
            drawingContext.DrawRoundedRectangle(PhiColors.Brush(color), null,
                    new Rect(0.0, 0.0, ActualWidth, ActualHeight), cornerRadius, cornerRadius);
        }

        protected override void OnMouseEnter(MouseEventArgs e)
        {
            base.OnMouseEnter(e);
            if (!interactiveHover || !IsEnabled) return;
            BeginHover(1.0, HoverInMs);
        }

        protected override void OnMouseLeave(MouseEventArgs e)
        {
            base.OnMouseLeave(e);
            if (!interactiveHover) return;
            BeginHover(0.0, HoverOutMs);
        }

        private void BeginHover(double target, double duration)
        {
            if (Math.Abs(hoverProgress - target) < 0.0001 && hoverDuration <= 0.0) return;
            hoverFrom = hoverProgress;
            hoverTo = target;
            hoverStartTimestamp = Stopwatch.GetTimestamp();
            hoverDuration = duration;
            EnsureFrame();
        }

        private void EnsureFrame()
        {
            if (frameHandler == null) frameHandler = OnFrame;
            if (frameSubscribed) return;
            frameSubscribed = true;
            PhiFrameClock.Subscribe(frameHandler);
        }

        private void StopFrame()
        {
            if (!frameSubscribed || frameHandler == null) return;
            frameSubscribed = false;
            PhiFrameClock.Unsubscribe(frameHandler);
        }

        private void OnFrame(object sender, EventArgs args)
        {
            long now = Stopwatch.GetTimestamp();
            double t = (now - hoverStartTimestamp) * 1000.0 / Stopwatch.Frequency
                    / Math.Max(1.0, hoverDuration);
            if (t >= 1.0)
            {
                hoverProgress = hoverTo;
                hoverDuration = 0.0;
            }
            else
            {
                hoverProgress = hoverFrom + (hoverTo - hoverFrom)
                        * PhiColors.EaseOutCubic(Math.Max(0.0, t));
            }
            InvalidateVisual();
            if (t >= 1.0) StopFrame();
        }

        private void OnThemeChanged(object sender, EventArgs args) { InvalidateVisual(); }
    }

    /// <summary>One-pixel divider matching the compact window surface ladder.</summary>
    public sealed class ThemeDivider : FrameworkElement
    {
        public ThemeDivider()
        {
            IsHitTestVisible = false;
            Loaded += delegate { PhiThemeManager.ThemeChanged += OnThemeChanged; };
            Unloaded += delegate { PhiThemeManager.ThemeChanged -= OnThemeChanged; };
        }

        protected override void OnRender(DrawingContext drawingContext)
        {
            base.OnRender(drawingContext);
            Color color = PhiThemeManager.Current.Level3;
            drawingContext.DrawRectangle(PhiColors.Brush(color), null,
                    new Rect(0.0, 0.0, ActualWidth, Math.Max(1.0, ActualHeight)));
        }

        private void OnThemeChanged(object sender, EventArgs args) { InvalidateVisual(); }
    }

    /// <summary>Circular macOS traffic-light close/minimize button.</summary>
    public enum TrafficLightKind
    {
        Close,
        Minimize
    }

    public sealed class MacTrafficLight : FrameworkElement
    {
        private static readonly Color CloseColor = Color.FromRgb(0xFF, 0x5F, 0x57);
        private static readonly Color MinimizeColor = Color.FromRgb(0xFE, 0xBC, 0x2E);
        private const double HoverInMs = 110.0;
        private const double HoverOutMs = 260.0;
        private const double PressInMs = 70.0;
        private const double PressOutMs = 140.0;
        private double hoverProgress;
        private double hoverFrom;
        private double hoverTo;
        private long hoverStartTimestamp;
        private double hoverDuration;
        private double pressProgress;
        private double pressFrom;
        private double pressTo;
        private long pressStartTimestamp;
        private double pressDuration;
        private EventHandler frameHandler;
        private bool frameSubscribed;

        public TrafficLightKind Kind { get; set; }
        public event EventHandler Clicked;

        public MacTrafficLight()
        {
            Cursor = Cursors.Hand;
            Focusable = false;
            ToolTip = Kind == TrafficLightKind.Close ? PhiStrings.Get("window.close")
                    : PhiStrings.Get("window.minimize");
            Unloaded += delegate
            {
                hoverProgress = 0.0;
                hoverDuration = 0.0;
                pressProgress = 0.0;
                pressDuration = 0.0;
                StopFrame();
            };
        }

        protected override void OnRender(DrawingContext drawingContext)
        {
            base.OnRender(drawingContext);
            Color baseColor = Kind == TrafficLightKind.Close ? CloseColor : MinimizeColor;
            Color color = PhiColors.Mix(baseColor, Colors.White, 0.16 * hoverProgress);
            color = PhiColors.Mix(color, Colors.Black, 0.12 * pressProgress);
            double diameter = Math.Min(ActualWidth, ActualHeight);
            Rect bounds = new Rect(0.0, 0.0, diameter, diameter);
            drawingContext.DrawEllipse(PhiColors.Brush(color), null,
                    new Point(diameter * 0.5, diameter * 0.5), diameter * 0.5, diameter * 0.5);
            if (hoverProgress <= 0.02) return;
            Pen glyphPen = new Pen(PhiColors.Brush(Color.FromArgb(
                    (byte)Math.Round(0x88 * hoverProgress), 0, 0, 0)), 1.15)
            {
                StartLineCap = PenLineCap.Round,
                EndLineCap = PenLineCap.Round
            };
            glyphPen.Freeze();
            double c = diameter * 0.5;
            double r = diameter * 0.22;
            if (Kind == TrafficLightKind.Close)
            {
                drawingContext.DrawLine(glyphPen, new Point(c - r, c - r), new Point(c + r, c + r));
                drawingContext.DrawLine(glyphPen, new Point(c + r, c - r), new Point(c - r, c + r));
            }
            else
            {
                drawingContext.DrawLine(glyphPen, new Point(c - r, c), new Point(c + r, c));
            }
        }

        protected override void OnMouseEnter(MouseEventArgs e)
        {
            base.OnMouseEnter(e);
            BeginHover(1.0, HoverInMs);
        }

        protected override void OnMouseLeave(MouseEventArgs e)
        {
            base.OnMouseLeave(e);
            BeginHover(0.0, HoverOutMs);
        }

        protected override void OnMouseLeftButtonDown(MouseButtonEventArgs e)
        {
            base.OnMouseLeftButtonDown(e);
            CaptureMouse();
            BeginPress(1.0, PressInMs);
            e.Handled = true;
        }

        protected override void OnMouseLeftButtonUp(MouseButtonEventArgs e)
        {
            base.OnMouseLeftButtonUp(e);
            bool invoke = IsMouseOver;
            ReleaseMouseCapture();
            BeginPress(0.0, PressOutMs);
            if (invoke)
            {
                EventHandler handler = Clicked;
                if (handler != null) handler(this, EventArgs.Empty);
            }
            e.Handled = true;
        }

        protected override void OnLostMouseCapture(MouseEventArgs e)
        {
            base.OnLostMouseCapture(e);
            BeginPress(0.0, PressOutMs);
        }

        private void BeginHover(double target, double duration)
        {
            if (Math.Abs(hoverProgress - target) < 0.0001 && hoverDuration <= 0.0) return;
            hoverFrom = hoverProgress;
            hoverTo = target;
            hoverStartTimestamp = Stopwatch.GetTimestamp();
            hoverDuration = duration;
            EnsureFrame();
        }

        private void BeginPress(double target, double duration)
        {
            if (Math.Abs(pressProgress - target) < 0.0001 && pressDuration <= 0.0) return;
            pressFrom = pressProgress;
            pressTo = target;
            pressStartTimestamp = Stopwatch.GetTimestamp();
            pressDuration = duration;
            EnsureFrame();
        }

        private void EnsureFrame()
        {
            if (frameHandler == null) frameHandler = OnFrame;
            if (frameSubscribed) return;
            frameSubscribed = true;
            PhiFrameClock.Subscribe(frameHandler);
        }

        private void StopFrame()
        {
            if (!frameSubscribed || frameHandler == null) return;
            frameSubscribed = false;
            PhiFrameClock.Unsubscribe(frameHandler);
        }

        private void OnFrame(object sender, EventArgs args)
        {
            long now = Stopwatch.GetTimestamp();
            bool active = false;
            if (hoverDuration > 0.0)
            {
                double t = (now - hoverStartTimestamp) * 1000.0 / Stopwatch.Frequency
                        / hoverDuration;
                if (t >= 1.0)
                {
                    hoverProgress = hoverTo;
                    hoverDuration = 0.0;
                }
                else
                {
                    hoverProgress = hoverFrom + (hoverTo - hoverFrom)
                            * PhiColors.EaseOutCubic(Math.Max(0.0, t));
                    active = true;
                }
            }
            if (pressDuration > 0.0)
            {
                double t = (now - pressStartTimestamp) * 1000.0 / Stopwatch.Frequency
                        / pressDuration;
                if (t >= 1.0)
                {
                    pressProgress = pressTo;
                    pressDuration = 0.0;
                }
                else
                {
                    pressProgress = pressFrom + (pressTo - pressFrom)
                            * PhiColors.EaseOutCubic(Math.Max(0.0, t));
                    active = true;
                }
            }
            InvalidateVisual();
            if (!active) StopFrame();
        }
    }

    /// <summary>PhiClient-style 8:3 toggle with a check, cross, and 180 ms knob slide.</summary>
    public sealed class PhiToggleSwitch : FrameworkElement
    {
        private const double WidthToHeight = 8.0 / 3.0;
        private const double TrackHeightRatio = 0.88;
        private const double CornerRadiusRatio = 0.28;
        private const double TransitionMs = 180.0;
        private bool value;
        private double position;
        private double animationFrom;
        private double animationTo;
        private DateTime animationStart;
        private bool sliding;
        private double hoverProgress;
        private double hoverFrom;
        private double hoverTo;
        private DateTime hoverStart;
        private double hoverDuration;
        private EventHandler frameHandler;
        private bool frameSubscribed;

        public event EventHandler ValueChanged;

        public bool Value
        {
            get { return value; }
            set
            {
                if (this.value == value) return;
                this.value = value;
                BeginSlide();
            }
        }

        public PhiToggleSwitch()
        {
            Cursor = Cursors.Hand;
            Focusable = true;
            Height = 24.0;
            Width = 24.0 * WidthToHeight;
            Loaded += delegate { PhiThemeManager.ThemeChanged += OnThemeChanged; };
            Unloaded += delegate
            {
                PhiThemeManager.ThemeChanged -= OnThemeChanged;
                StopFrame();
            };
        }

        public void SetValueSilently(bool newValue)
        {
            if (value == newValue)
            {
                if (!sliding) position = newValue ? 1.0 : 0.0;
                InvalidateVisual();
                return;
            }
            value = newValue;
            position = newValue ? 1.0 : 0.0;
            animationFrom = position;
            animationTo = position;
            sliding = false;
            InvalidateVisual();
        }

        protected override void OnRender(DrawingContext drawingContext)
        {
            base.OnRender(drawingContext);
            if (ActualWidth <= 0.0 || ActualHeight <= 0.0) return;
            PhiPalette palette = PhiThemeManager.Current;
            double h = ActualHeight;
            double shear = SkewOffset(h);
            double trackHeight = h * TrackHeightRatio;
            double trackShear = SkewOffset(trackHeight);
            double trackWidth = ActualWidth - trackShear;
            double knobWidth = trackWidth * 0.5;
            double travel = ActualWidth - knobWidth - shear;
            if (trackWidth <= 0.01 || trackHeight <= 0.01 || knobWidth <= 0.01 || travel <= 0.01) return;
            double trackY = (h - trackHeight) * 0.5;
            Color track = PhiColors.Mix(palette.Level4, palette.Level5, hoverProgress);
            drawingContext.DrawGeometry(PhiColors.Brush(track), null,
                    RoundedSkew(0.0, trackY, trackWidth, trackHeight, trackHeight * CornerRadiusRatio));

            double centerY = h * 0.5;
            double leftCenter = trackWidth * 0.25 + trackShear * 0.5;
            double rightCenter = leftCenter + knobWidth;
            Color symbolColor = palette.Accent;
            double checkSize = trackHeight * 0.60;
            double crossSize = trackHeight * 0.40;
            Pen checkPen = new Pen(PhiColors.Brush(symbolColor), Math.Max(1.0, checkSize * 0.11))
            {
                StartLineCap = PenLineCap.Round,
                EndLineCap = PenLineCap.Round,
                LineJoin = PenLineJoin.Round
            };
            Pen crossPen = new Pen(PhiColors.Brush(symbolColor), Math.Max(1.0, crossSize * 0.11))
            {
                StartLineCap = PenLineCap.Round,
                EndLineCap = PenLineCap.Round
            };
            checkPen.Freeze();
            crossPen.Freeze();
            DrawCheck(drawingContext, leftCenter, centerY, checkSize, checkPen);
            DrawCross(drawingContext, rightCenter, centerY, crossSize, crossPen);

            double knobX = travel * position;
            drawingContext.DrawGeometry(PhiColors.Brush(symbolColor), null,
                    RoundedSkew(knobX, 0.0, knobWidth, h, h * CornerRadiusRatio));
        }

        private static double SkewOffset(double height)
        {
            return height / Math.Tan(75.0 * Math.PI / 180.0);
        }

        private static Geometry RoundedSkew(double x, double y, double width, double height, double radius)
        {
            double offset = SkewOffset(height);
            Point[] points = new Point[]
            {
                new Point(x + offset, y),
                new Point(x + width + offset, y),
                new Point(x + width, y + height),
                new Point(x, y + height)
            };
            StreamGeometry geometry = new StreamGeometry();
            using (StreamGeometryContext context = geometry.Open())
            {
                Point[] starts = new Point[4];
                Point[] ends = new Point[4];
                for (int i = 0; i < 4; i++)
                {
                    Point current = points[i];
                    Point previous = points[(i + 3) % 4];
                    Point next = points[(i + 1) % 4];
                    Vector incoming = previous - current;
                    Vector outgoing = next - current;
                    double localRadius = Math.Min(radius, Math.Min(incoming.Length, outgoing.Length) * 0.5);
                    incoming.Normalize();
                    outgoing.Normalize();
                    starts[i] = current + incoming * localRadius;
                    ends[i] = current + outgoing * localRadius;
                }
                context.BeginFigure(starts[0], true, true);
                for (int i = 0; i < 4; i++)
                {
                    if (i > 0) context.LineTo(starts[i], true, false);
                    context.QuadraticBezierTo(points[i], ends[i], true, false);
                }
                context.LineTo(starts[0], true, false);
            }
            geometry.Freeze();
            return geometry;
        }

        private static void DrawCheck(DrawingContext drawingContext, double cx, double cy,
                double size, Pen pen)
        {
            double ax = cx - size * 0.32;
            double ay = cy + size * 0.02;
            double bx = cx - size * 0.08;
            double by = cy + size * 0.28;
            double nextX = cx + size * 0.36;
            double nextY = cy - size * 0.26;
            StreamGeometry geometry = new StreamGeometry();
            using (StreamGeometryContext context = geometry.Open())
            {
                context.BeginFigure(new Point(ax, ay), false, false);
                context.LineTo(new Point(bx, by), true, true);
                context.LineTo(new Point(nextX, nextY), true, true);
            }
            geometry.Freeze();
            drawingContext.DrawGeometry(null, pen, geometry);
        }

        private static void DrawCross(DrawingContext drawingContext, double cx, double cy,
                double size, Pen pen)
        {
            double half = size * 0.5;
            drawingContext.DrawLine(pen, new Point(cx - half, cy - half),
                    new Point(cx + half, cy + half));
            drawingContext.DrawLine(pen, new Point(cx + half, cy - half),
                    new Point(cx - half, cy + half));
        }

        protected override void OnMouseEnter(MouseEventArgs e)
        {
            base.OnMouseEnter(e);
            BeginHover(1.0, 110.0);
        }

        protected override void OnMouseLeave(MouseEventArgs e)
        {
            base.OnMouseLeave(e);
            BeginHover(0.0, 380.0);
        }

        protected override void OnMouseLeftButtonUp(MouseButtonEventArgs e)
        {
            base.OnMouseLeftButtonUp(e);
            if (!IsMouseOver || !IsEnabled) return;
            value = !value;
            BeginSlide();
            EventHandler handler = ValueChanged;
            if (handler != null) handler(this, EventArgs.Empty);
            e.Handled = true;
        }

        private void BeginSlide()
        {
            animationFrom = position;
            animationTo = value ? 1.0 : 0.0;
            animationStart = DateTime.UtcNow;
            sliding = true;
            EnsureFrame();
        }

        private void BeginHover(double target, double duration)
        {
            if (Math.Abs(hoverProgress - target) < 0.0001 && hoverDuration <= 0.0) return;
            hoverFrom = hoverProgress;
            hoverTo = target;
            hoverStart = DateTime.UtcNow;
            hoverDuration = duration;
            EnsureFrame();
        }

        private void EnsureFrame()
        {
            if (frameHandler == null) frameHandler = OnFrame;
            if (frameSubscribed) return;
            frameSubscribed = true;
            PhiFrameClock.Subscribe(frameHandler);
        }

        private void StopFrame()
        {
            if (!frameSubscribed || frameHandler == null) return;
            frameSubscribed = false;
            PhiFrameClock.Unsubscribe(frameHandler);
        }

        private void OnFrame(object sender, EventArgs args)
        {
            DateTime now = DateTime.UtcNow;
            bool active = false;
            if (sliding)
            {
                double t = (now - animationStart).TotalMilliseconds / TransitionMs;
                if (t >= 1.0)
                {
                    position = animationTo;
                    sliding = false;
                }
                else
                {
                    position = animationFrom + (animationTo - animationFrom) * PhiColors.EaseOutCubic(t);
                    active = true;
                }
            }
            if (hoverDuration > 0.0)
            {
                double t = (now - hoverStart).TotalMilliseconds / hoverDuration;
                if (t >= 1.0)
                {
                    hoverProgress = hoverTo;
                    hoverDuration = 0.0;
                }
                else
                {
                    hoverProgress = hoverFrom + (hoverTo - hoverFrom) * PhiColors.EaseOutCubic(t);
                    active = true;
                }
            }
            InvalidateVisual();
            if (!active) StopFrame();
        }

        private void OnThemeChanged(object sender, EventArgs args) { InvalidateVisual(); }
    }

    /// <summary>PhiClient-style bounded numeric slider with gradient fill, thumb, and value bubble.</summary>
    public sealed class PhiNumberSlider : FrameworkElement
    {
        private const double TrackHeight = 5.0;
        private const double ThumbDiameter = 12.0;
        private const double HoverInMs = 110.0;
        private const double HoverOutMs = 380.0;
        private const double ValueSlide = 3.0;
        private const double ValueLabelOffset = 16.0;
        private const double ValueFontSize = 10.5;
        private const double GradientEndMix = 0.32;
        private const double MotionSpeed = 16.0;
        private const double RatioTransitionMs = 240.0;

        private readonly int minimum = CompactLauncherMetrics.MemoryMinimumGb;
        private readonly int maximum = CompactLauncherMetrics.MemoryMaximumGb;
        private int value = 2;
        private double displayedRatio;
        private double ratioFrom;
        private double ratioTo;
        private long ratioStartTimestamp;
        private double ratioDuration;
        private bool ratioAnimating;
        private double emphasis;
        private double hoverProgress;
        private double hoverFrom;
        private double hoverTo;
        private long hoverStartTimestamp;
        private double hoverDuration;
        private long lastFrameTimestamp;
        private bool dragging;
        private bool hovered;
        private bool frameSubscribed;
        private EventHandler frameHandler;
        private Func<int, string> valueFormatter = delegate(int current)
        {
            return current.ToString(CultureInfo.InvariantCulture);
        };

        public event EventHandler ValueChanged;

        public int Minimum { get { return minimum; } }
        public int Maximum { get { return maximum; } }

        public int Value
        {
            get { return value; }
            set
            {
                int clamped = Math.Max(minimum, Math.Min(maximum, value));
                if (this.value == clamped) return;
                this.value = clamped;
                BeginRatioMotion(RatioFor(clamped));
                InvalidateVisual();
            }
        }

        public Func<int, string> ValueFormatter
        {
            get { return valueFormatter; }
            set
            {
                valueFormatter = value ?? delegate(int current)
                {
                    return current.ToString(CultureInfo.InvariantCulture);
                };
                InvalidateVisual();
            }
        }

        public PhiNumberSlider()
        {
            Cursor = Cursors.Hand;
            Focusable = true;
            TextOptions.SetTextFormattingMode(this, TextFormattingMode.Ideal);
            TextOptions.SetTextRenderingMode(this, TextRenderingMode.ClearType);
            displayedRatio = RatioFor(value);
            Loaded += delegate { PhiThemeManager.ThemeChanged += OnThemeChanged; };
            Unloaded += delegate
            {
                PhiThemeManager.ThemeChanged -= OnThemeChanged;
                StopFrame();
            };
        }

        public void SetValueSilently(int newValue)
        {
            int clamped = Math.Max(minimum, Math.Min(maximum, newValue));
            value = clamped;
            displayedRatio = RatioFor(value);
            ratioAnimating = false;
            InvalidateVisual();
        }

        protected override void OnRender(DrawingContext drawingContext)
        {
            base.OnRender(drawingContext);
            if (ActualWidth <= 0.0 || ActualHeight <= 0.0) return;
            PhiPalette palette = PhiThemeManager.Current;
            double feedback = Math.Max(hoverProgress, emphasis);
            Color accent = palette.Accent;
            Color gradientEnd = PhiColors.Mix(accent, palette.Level5, GradientEndMix);
            LinearGradientBrush fillBrush = HorizontalGradient(accent, gradientEnd);
            double trackY = ActualHeight - TrackHeight - 3.0;
            double radius = TrackHeight * 0.5;

            drawingContext.DrawRoundedRectangle(
                    PhiColors.Brush(PhiColors.Mix(palette.Level4, palette.Level5, feedback * 0.55)),
                    null, new Rect(0.0, trackY, ActualWidth, TrackHeight), radius, radius);

            double thumbRadius = ThumbDiameter * 0.5;
            double travel = Math.Max(0.0, ActualWidth - ThumbDiameter);
            double ratio = displayedRatio;
            double thumbCenterX = Math.Max(thumbRadius,
                    Math.Min(ActualWidth - thumbRadius, thumbRadius + travel * ratio));
            double fillWidth = Math.Max(0.0, Math.Min(ActualWidth, thumbCenterX));
            if (fillWidth > 0.01)
            {
                double fillRadius = Math.Min(radius, fillWidth * 0.5);
                drawingContext.DrawRoundedRectangle(
                        fillBrush, null,
                        new Rect(0.0, trackY, fillWidth, TrackHeight), fillRadius, fillRadius);
            }

            double centerY = trackY + TrackHeight * 0.5;
            drawingContext.DrawEllipse(fillBrush, null,
                    new Point(thumbCenterX, centerY), thumbRadius, thumbRadius);

            if (emphasis > 0.01)
            {
                string label = valueFormatter(value);
                Color labelColor = PhiColors.WithAlpha(palette.TextPrimary, emphasis);
                FormattedText formatted = new FormattedText(label, CultureInfo.CurrentUICulture,
                        FlowDirection.LeftToRight,
                        new Typeface(Ui.FontFamily, FontStyles.Normal, FontWeights.Normal,
                                FontStretches.Normal),
                        ValueFontSize, PhiColors.Brush(labelColor), null, TextFormattingMode.Ideal,
                        VisualTreeHelper.GetDpi(this).PixelsPerDip);
                double labelX = Math.Max(0.0, Math.Min(ActualWidth - formatted.WidthIncludingTrailingWhitespace,
                        thumbCenterX - formatted.WidthIncludingTrailingWhitespace * 0.5));
                double labelY = trackY - ValueLabelOffset - ValueSlide * emphasis;
                drawingContext.DrawText(formatted, new Point(labelX, labelY));
            }
        }

        private static LinearGradientBrush HorizontalGradient(Color start, Color end)
        {
            LinearGradientBrush brush = new LinearGradientBrush(start, end,
                    new Point(0.0, 0.5), new Point(1.0, 0.5));
            brush.Freeze();
            return brush;
        }

        protected override void OnMouseEnter(MouseEventArgs e)
        {
            base.OnMouseEnter(e);
            hovered = true;
            BeginHover(1.0, HoverInMs);
        }

        protected override void OnMouseLeave(MouseEventArgs e)
        {
            base.OnMouseLeave(e);
            hovered = false;
            BeginHover(0.0, HoverOutMs);
        }

        protected override void OnMouseLeftButtonDown(MouseButtonEventArgs e)
        {
            base.OnMouseLeftButtonDown(e);
            Focus();
            CaptureMouse();
            dragging = true;
            hovered = true;
            EnsureFrame();
            SetFromPointer(e.GetPosition(this).X, false);
            e.Handled = true;
        }

        protected override void OnMouseMove(MouseEventArgs e)
        {
            base.OnMouseMove(e);
            if (!dragging || e.LeftButton != MouseButtonState.Pressed) return;
            SetFromPointer(e.GetPosition(this).X, true);
        }

        protected override void OnMouseLeftButtonUp(MouseButtonEventArgs e)
        {
            base.OnMouseLeftButtonUp(e);
            dragging = false;
            hovered = IsMouseOver;
            ReleaseMouseCapture();
            EnsureFrame();
            e.Handled = true;
        }

        protected override void OnLostMouseCapture(MouseEventArgs e)
        {
            base.OnLostMouseCapture(e);
            dragging = false;
            EnsureFrame();
        }

        protected override void OnMouseWheel(MouseWheelEventArgs e)
        {
            base.OnMouseWheel(e);
            int delta = e.Delta > 0 ? 1 : -1;
            SetValueFromInput(value + delta, false);
            e.Handled = true;
        }

        protected override void OnKeyDown(KeyEventArgs e)
        {
            base.OnKeyDown(e);
            if (e.Key == Key.Left || e.Key == Key.Down) SetValueFromInput(value - 1, false);
            else if (e.Key == Key.Right || e.Key == Key.Up) SetValueFromInput(value + 1, false);
            else if (e.Key == Key.Home) SetValueFromInput(minimum, false);
            else if (e.Key == Key.End) SetValueFromInput(maximum, false);
            else return;
            e.Handled = true;
        }

        private void SetFromPointer(double x, bool immediate)
        {
            double thumbRadius = ThumbDiameter * 0.5;
            double travel = Math.Max(1.0, ActualWidth - ThumbDiameter);
            double ratio = Math.Max(0.0, Math.Min(1.0, (x - thumbRadius) / travel));
            int next = minimum + (int)Math.Round(ratio * (maximum - minimum));
            SetValueFromInput(next, immediate);
        }

        private void SetValueFromInput(int nextValue, bool immediate)
        {
            int clamped = Math.Max(minimum, Math.Min(maximum, nextValue));
            if (clamped == value) return;
            value = clamped;
            if (immediate)
            {
                displayedRatio = RatioFor(value);
                ratioAnimating = false;
            }
            else
            {
                BeginRatioMotion(RatioFor(value));
            }
            EnsureFrame();
            InvalidateVisual();
            EventHandler handler = ValueChanged;
            if (handler != null) handler(this, EventArgs.Empty);
        }

        private void BeginRatioMotion(double target)
        {
            if (Math.Abs(target - displayedRatio) < 0.0001)
            {
                displayedRatio = target;
                ratioAnimating = false;
                return;
            }
            ratioFrom = displayedRatio;
            ratioTo = target;
            ratioStartTimestamp = Stopwatch.GetTimestamp();
            ratioDuration = RatioTransitionMs;
            ratioAnimating = true;
            EnsureFrame();
        }

        private double RatioFor(int current)
        {
            if (maximum <= minimum) return 0.0;
            return Math.Max(0.0, Math.Min(1.0,
                    (current - minimum) / (double)(maximum - minimum)));
        }

        private void BeginHover(double target, double duration)
        {
            if (Math.Abs(hoverProgress - target) < 0.0001 && hoverDuration <= 0.0) return;
            hoverFrom = hoverProgress;
            hoverTo = target;
            hoverStartTimestamp = Stopwatch.GetTimestamp();
            hoverDuration = duration;
            lastFrameTimestamp = hoverStartTimestamp;
            EnsureFrame();
        }

        private void EnsureFrame()
        {
            if (frameHandler == null) frameHandler = OnFrame;
            if (frameSubscribed) return;
            frameSubscribed = true;
            lastFrameTimestamp = Stopwatch.GetTimestamp();
            PhiFrameClock.Subscribe(frameHandler);
        }

        private void StopFrame()
        {
            if (!frameSubscribed || frameHandler == null) return;
            frameSubscribed = false;
            lastFrameTimestamp = 0L;
            PhiFrameClock.Unsubscribe(frameHandler);
        }

        private void OnFrame(object sender, EventArgs args)
        {
            long now = Stopwatch.GetTimestamp();
            bool active = false;
            double deltaSeconds = lastFrameTimestamp <= 0L ? 0.0
                    : Math.Max(0.0, Math.Min(0.05,
                            (now - lastFrameTimestamp) / (double)Stopwatch.Frequency));
            lastFrameTimestamp = now;
            if (ratioAnimating)
            {
                double elapsedMs = (now - ratioStartTimestamp) * 1000.0 / Stopwatch.Frequency;
                double t = ratioDuration <= 0.0 ? 1.0 : elapsedMs / ratioDuration;
                if (t >= 1.0)
                {
                    displayedRatio = ratioTo;
                    ratioAnimating = false;
                }
                else
                {
                    double eased = PhiColors.EaseOutCubic(Math.Max(0.0, t));
                    displayedRatio = ratioFrom + (ratioTo - ratioFrom) * eased;
                    active = true;
                }
            }
            if (deltaSeconds > 0.0)
            {
                double blend = 1.0 - Math.Exp(-MotionSpeed * deltaSeconds);
                double targetEmphasis = dragging || hovered ? 1.0 : 0.0;
                if (Math.Abs(targetEmphasis - emphasis) > 0.001)
                {
                    emphasis += (targetEmphasis - emphasis) * blend;
                    active = true;
                }
                else
                {
                    emphasis = targetEmphasis;
                }
            }
            if (hoverDuration > 0.0)
            {
                double elapsedMs = (now - hoverStartTimestamp) * 1000.0 / Stopwatch.Frequency;
                double t = elapsedMs / hoverDuration;
                if (t >= 1.0)
                {
                    hoverProgress = hoverTo;
                    hoverDuration = 0.0;
                }
                else
                {
                    hoverProgress = hoverFrom + (hoverTo - hoverFrom) * PhiColors.EaseOutCubic(t);
                    active = true;
                }
            }
            InvalidateVisual();
            if (!active) StopFrame();
        }

        private void OnThemeChanged(object sender, EventArgs args) { InvalidateVisual(); }
    }

    /// <summary>Rounded compact button with macOS-like hover and press feedback.</summary>
    public sealed class CompactButton : FrameworkElement
    {
        private const double ContentFadeMs = 160.0;
        private string text = string.Empty;
        private string iconName = string.Empty;
        private bool primary;
        private double fontSize = 13.0;
        private double cornerRadius = 8.0;
        private double iconSize = 15.0;
        private bool flipIcon;
        private double hoverProgress;
        private double hoverFrom;
        private double hoverTo;
        private long hoverStartTimestamp;
        private double hoverDuration;
        private double pressProgress;
        private double pressFrom;
        private double pressTo;
        private long pressStartTimestamp;
        private double pressDuration;
        private double contentProgress = 1.0;
        private double contentFrom = 1.0;
        private double contentTo = 1.0;
        private long contentStartTimestamp;
        private double contentDuration;
        private EventHandler frameHandler;
        private bool frameSubscribed;
        private bool mouseDown;

        public event EventHandler Clicked;

        public string Text
        {
            get { return text; }
            set { text = value ?? string.Empty; InvalidateVisual(); }
        }

        public string IconName
        {
            get { return iconName; }
            set { iconName = value ?? string.Empty; InvalidateVisual(); }
        }

        public bool Primary
        {
            get { return primary; }
            set { primary = value; InvalidateVisual(); }
        }

        public double FontSize
        {
            get { return fontSize; }
            set
            {
                fontSize = Math.Max(8.0, value);
                InvalidateVisual();
            }
        }

        public double CornerRadius
        {
            get { return cornerRadius; }
            set
            {
                cornerRadius = Math.Max(0.0, value);
                InvalidateVisual();
            }
        }

        public double IconSize
        {
            get { return iconSize; }
            set
            {
                iconSize = Math.Max(4.0, value);
                InvalidateVisual();
            }
        }

        public bool FlipIcon
        {
            get { return flipIcon; }
            set
            {
                flipIcon = value;
                InvalidateVisual();
            }
        }

        public void SetContentAnimated(string newText, string newIconName)
        {
            string nextText = newText ?? string.Empty;
            string nextIcon = newIconName ?? string.Empty;
            if (string.Equals(text, nextText, StringComparison.Ordinal)
                    && string.Equals(iconName, nextIcon, StringComparison.Ordinal))
            {
                return;
            }
            text = nextText;
            iconName = nextIcon;
            if (!IsLoaded || !IsVisible)
            {
                contentProgress = 1.0;
                contentDuration = 0.0;
                InvalidateVisual();
                return;
            }
            contentProgress = 0.35;
            contentFrom = contentProgress;
            contentTo = 1.0;
            contentStartTimestamp = Stopwatch.GetTimestamp();
            contentDuration = ContentFadeMs;
            InvalidateVisual();
            EnsureFrame();
        }

        public CompactButton()
        {
            Cursor = Cursors.Hand;
            Focusable = true;
            TextOptions.SetTextFormattingMode(this, TextFormattingMode.Ideal);
            TextOptions.SetTextRenderingMode(this, TextRenderingMode.ClearType);
            IsEnabledChanged += delegate
            {
                Opacity = IsEnabled ? 1.0 : 0.45;
                if (!IsEnabled)
                {
                    mouseDown = false;
                    hoverProgress = 0.0;
                    hoverDuration = 0.0;
                    pressProgress = 0.0;
                    pressDuration = 0.0;
                    if (contentDuration <= 0.0) StopFrame();
                }
                InvalidateVisual();
            };
            Loaded += delegate { PhiThemeManager.ThemeChanged += OnThemeChanged; };
            Unloaded += delegate
            {
                PhiThemeManager.ThemeChanged -= OnThemeChanged;
                mouseDown = false;
                hoverProgress = 0.0;
                hoverDuration = 0.0;
                pressProgress = 0.0;
                pressDuration = 0.0;
                contentProgress = 1.0;
                contentDuration = 0.0;
                StopFrame();
            };
        }

        protected override void OnRender(DrawingContext drawingContext)
        {
            base.OnRender(drawingContext);
            if (ActualWidth <= 0.0 || ActualHeight <= 0.0) return;
            PhiPalette palette = PhiThemeManager.Current;
            Color normal = primary ? palette.Accent : palette.Level3;
            Color hover = primary
                    ? PhiColors.Mix(palette.Accent, palette.Level4, 0.28)
                    : palette.Level4;
            Color fill = PhiColors.Mix(normal, hover, hoverProgress);
            if (pressProgress > 0.001)
                fill = PhiColors.Mix(fill, palette.TextPrimary, pressProgress * 0.10);
            double pressInset = pressProgress * 1.0;
            double surfaceWidth = Math.Max(0.0, ActualWidth - pressInset * 2.0);
            double surfaceHeight = Math.Max(0.0, ActualHeight - pressInset * 2.0);
            drawingContext.DrawRoundedRectangle(PhiColors.Brush(fill), null,
                    new Rect(pressInset, pressInset, surfaceWidth, surfaceHeight),
                    Math.Max(0.0, cornerRadius - pressInset),
                    Math.Max(0.0, cornerRadius - pressInset));

            Color textColor = primary ? palette.Level0 : palette.TextPrimary;
            double contentOpacity = Math.Max(0.0, Math.Min(1.0, contentProgress));
            Color contentColor = PhiColors.WithAlpha(textColor, contentOpacity);
            double contentOffset = (1.0 - contentOpacity) * 2.0;
            bool hasText = !string.IsNullOrEmpty(text);
            bool hasIcon = !string.IsNullOrEmpty(iconName);
            FormattedText formatted = hasText ? FormatText(contentColor) : null;
            double textWidth = hasText ? formatted.WidthIncludingTrailingWhitespace : 0.0;
            double iconGap = hasIcon && hasText ? 6.0 : 0.0;
            double contentWidth = (hasIcon ? iconSize : 0.0) + textWidth + iconGap;
            double x = (ActualWidth - contentWidth) * 0.5;
            double centerY = ActualHeight * 0.5;
            if (hasIcon)
            {
                double iconScale = 1.0 + hoverProgress * 0.06 - pressProgress * 0.04;
                double iconShift = (flipIcon ? -1.0 : 1.0) * hoverProgress;
                IconLibrary.Draw(drawingContext, iconName,
                        x + iconSize * 0.5 + iconShift,
                        centerY + pressProgress * 0.35 + contentOffset,
                        iconSize * iconScale, contentColor, flipIcon);
                x += iconSize + iconGap;
            }
            if (hasText)
                drawingContext.DrawText(formatted,
                        new Point(x, (ActualHeight - formatted.Height) * 0.5 + contentOffset));
        }

        private FormattedText FormatText(Color color)
        {
            return new FormattedText(text, CultureInfo.CurrentUICulture, FlowDirection.LeftToRight,
                    new Typeface(Ui.FontFamily, FontStyles.Normal, FontWeights.Normal, FontStretches.Normal),
                    fontSize, PhiColors.Brush(color), null, TextFormattingMode.Ideal,
                    VisualTreeHelper.GetDpi(this).PixelsPerDip);
        }

        protected override void OnMouseEnter(MouseEventArgs e)
        {
            base.OnMouseEnter(e);
            if (!IsEnabled) return;
            BeginHover(1.0, 120.0);
        }

        protected override void OnMouseLeave(MouseEventArgs e)
        {
            base.OnMouseLeave(e);
            BeginHover(0.0, 420.0);
        }

        protected override void OnMouseLeftButtonDown(MouseButtonEventArgs e)
        {
            base.OnMouseLeftButtonDown(e);
            if (!IsEnabled) return;
            Focus();
            CaptureMouse();
            mouseDown = true;
            BeginPress(1.0, 70.0);
            e.Handled = true;
        }

        protected override void OnMouseLeftButtonUp(MouseButtonEventArgs e)
        {
            base.OnMouseLeftButtonUp(e);
            bool invoke = mouseDown && IsMouseOver && IsEnabled;
            mouseDown = false;
            ReleaseMouseCapture();
            BeginPress(0.0, 120.0);
            if (invoke)
            {
                EventHandler handler = Clicked;
                if (handler != null) handler(this, EventArgs.Empty);
            }
            e.Handled = true;
        }

        protected override void OnLostMouseCapture(MouseEventArgs e)
        {
            base.OnLostMouseCapture(e);
            if (!mouseDown) return;
            mouseDown = false;
            BeginPress(0.0, 120.0);
        }

        private void BeginHover(double target, double duration)
        {
            if (Math.Abs(hoverProgress - target) < 0.0001 && hoverDuration <= 0.0) return;
            hoverFrom = hoverProgress;
            hoverTo = target;
            hoverStartTimestamp = Stopwatch.GetTimestamp();
            hoverDuration = duration;
            EnsureFrame();
        }

        private void BeginPress(double target, double duration)
        {
            if (Math.Abs(pressProgress - target) < 0.0001 && pressDuration <= 0.0) return;
            pressFrom = pressProgress;
            pressTo = target;
            pressStartTimestamp = Stopwatch.GetTimestamp();
            pressDuration = duration;
            EnsureFrame();
        }

        private void EnsureFrame()
        {
            if (frameHandler == null) frameHandler = OnFrame;
            if (frameSubscribed) return;
            frameSubscribed = true;
            PhiFrameClock.Subscribe(frameHandler);
        }

        private void StopFrame()
        {
            if (!frameSubscribed || frameHandler == null) return;
            frameSubscribed = false;
            PhiFrameClock.Unsubscribe(frameHandler);
        }

        private void OnFrame(object sender, EventArgs args)
        {
            long now = Stopwatch.GetTimestamp();
            bool active = false;
            if (hoverDuration > 0.0)
            {
                double t = (now - hoverStartTimestamp) * 1000.0 / Stopwatch.Frequency
                        / hoverDuration;
                if (t >= 1.0)
                {
                    hoverProgress = hoverTo;
                    hoverDuration = 0.0;
                }
                else
                {
                    hoverProgress = hoverFrom + (hoverTo - hoverFrom) * PhiColors.EaseOutCubic(t);
                    active = true;
                }
            }
            if (pressDuration > 0.0)
            {
                double t = (now - pressStartTimestamp) * 1000.0 / Stopwatch.Frequency
                        / pressDuration;
                if (t >= 1.0)
                {
                    pressProgress = pressTo;
                    pressDuration = 0.0;
                }
                else
                {
                    pressProgress = pressFrom + (pressTo - pressFrom)
                            * PhiColors.EaseOutCubic(Math.Max(0.0, t));
                    active = true;
                }
            }
            if (contentDuration > 0.0)
            {
                double t = (now - contentStartTimestamp) * 1000.0 / Stopwatch.Frequency
                        / contentDuration;
                if (t >= 1.0)
                {
                    contentProgress = contentTo;
                    contentDuration = 0.0;
                }
                else
                {
                    contentProgress = contentFrom + (contentTo - contentFrom)
                            * PhiColors.EaseOutCubic(Math.Max(0.0, t));
                    active = true;
                }
            }
            InvalidateVisual();
            if (!active) StopFrame();
        }

        private void OnThemeChanged(object sender, EventArgs args) { InvalidateVisual(); }
    }

    /// <summary>Eased progress indicator with an active-operation highlight sweep.</summary>
    public sealed class CompactProgressBar : FrameworkElement
    {
        private const double ValueTransitionMs = 180.0;
        private const double ShimmerMs = 1200.0;
        private double value;
        private double displayedValue;
        private double valueFrom;
        private double valueTo;
        private long valueStartTimestamp;
        private double valueDuration;
        private bool valueAnimating;
        private bool active;
        private long shimmerStartTimestamp;
        private EventHandler frameHandler;
        private bool frameSubscribed;

        public double Value
        {
            get { return value; }
            set
            {
                double clamped = Math.Max(0.0, Math.Min(1.0, value));
                if (Math.Abs(this.value - clamped) < 0.0001) return;
                this.value = clamped;
                BeginValueMotion(clamped);
            }
        }

        public bool Active
        {
            get { return active; }
            set
            {
                if (active == value) return;
                active = value;
                if (active)
                {
                    shimmerStartTimestamp = Stopwatch.GetTimestamp();
                    EnsureFrame();
                }
                else
                {
                    InvalidateVisual();
                    if (!valueAnimating) StopFrame();
                }
            }
        }

        public CompactProgressBar()
        {
            IsHitTestVisible = false;
            Loaded += delegate
            {
                PhiThemeManager.ThemeChanged += OnThemeChanged;
                if (active || valueAnimating) EnsureFrame();
            };
            Unloaded += delegate
            {
                PhiThemeManager.ThemeChanged -= OnThemeChanged;
                StopFrame();
            };
        }

        public void Reset()
        {
            value = 0.0;
            displayedValue = 0.0;
            valueFrom = 0.0;
            valueTo = 0.0;
            valueDuration = 0.0;
            valueAnimating = false;
            if (!active) StopFrame();
            InvalidateVisual();
        }

        protected override void OnRender(DrawingContext drawingContext)
        {
            base.OnRender(drawingContext);
            if (ActualWidth <= 0.0 || ActualHeight <= 0.0) return;
            PhiPalette palette = PhiThemeManager.Current;
            double radius = ActualHeight * 0.5;
            drawingContext.DrawRoundedRectangle(PhiColors.Brush(palette.Level3), null,
                    new Rect(0.0, 0.0, ActualWidth, ActualHeight), radius, radius);
            double width = ActualWidth * displayedValue;
            if (width <= 0.2) return;
            double fillRadius = Math.Min(radius, width * 0.5);
            drawingContext.DrawRoundedRectangle(PhiColors.Brush(palette.Accent), null,
                    new Rect(0.0, 0.0, width, ActualHeight), fillRadius, fillRadius);
            if (!active || width < 8.0) return;
            long now = Stopwatch.GetTimestamp();
            double phase = ((now - shimmerStartTimestamp) * 1000.0 / Stopwatch.Frequency)
                    % ShimmerMs / ShimmerMs;
            double bandWidth = Math.Min(34.0, Math.Max(10.0, width * 0.30));
            double bandX = -bandWidth + (width + bandWidth) * Math.Max(0.0, phase);
            drawingContext.PushClip(new RectangleGeometry(
                    new Rect(0.0, 0.0, width, ActualHeight), fillRadius, fillRadius));
            drawingContext.DrawRoundedRectangle(
                    PhiColors.Brush(PhiColors.WithAlpha(
                            PhiColors.Mix(palette.Accent, palette.Level5, 0.32), 0.55)), null,
                    new Rect(bandX, 0.0, bandWidth, ActualHeight),
                    bandWidth * 0.5, bandWidth * 0.5);
            drawingContext.Pop();
        }

        private void BeginValueMotion(double target)
        {
            if (Math.Abs(displayedValue - target) < 0.0001)
            {
                displayedValue = target;
                valueAnimating = false;
                if (active) EnsureFrame();
                InvalidateVisual();
                return;
            }
            valueFrom = displayedValue;
            valueTo = target;
            valueStartTimestamp = Stopwatch.GetTimestamp();
            valueDuration = ValueTransitionMs;
            valueAnimating = true;
            EnsureFrame();
        }

        private void EnsureFrame()
        {
            if (frameHandler == null) frameHandler = OnFrame;
            if (frameSubscribed) return;
            frameSubscribed = true;
            PhiFrameClock.Subscribe(frameHandler);
        }

        private void StopFrame()
        {
            if (!frameSubscribed || frameHandler == null) return;
            frameSubscribed = false;
            PhiFrameClock.Unsubscribe(frameHandler);
        }

        private void OnFrame(object sender, EventArgs args)
        {
            long now = Stopwatch.GetTimestamp();
            bool keepRunning = active;
            if (valueAnimating)
            {
                double t = (now - valueStartTimestamp) * 1000.0 / Stopwatch.Frequency
                        / Math.Max(1.0, valueDuration);
                if (t >= 1.0)
                {
                    displayedValue = valueTo;
                    valueAnimating = false;
                }
                else
                {
                    displayedValue = valueFrom + (valueTo - valueFrom)
                            * PhiColors.EaseOutCubic(Math.Max(0.0, t));
                    keepRunning = true;
                }
            }
            InvalidateVisual();
            if (!keepRunning) StopFrame();
        }

        private void OnThemeChanged(object sender, EventArgs args) { InvalidateVisual(); }
    }
}
