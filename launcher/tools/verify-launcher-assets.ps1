[CmdletBinding()]
param(
    [string]$RepositoryRoot = (Join-Path $PSScriptRoot '..\..')
)

Set-StrictMode -Version 2.0
$ErrorActionPreference = 'Stop'

$repo = [IO.Path]::GetFullPath($RepositoryRoot)
$clientRoot = Join-Path $repo 'src\main\resources\assets\phiclient'
$launcherResources = Join-Path $repo 'launcher\src\PhiLauncher\Resources'
$launcherSource = Join-Path $repo 'launcher\src\PhiLauncher'
$failures = New-Object 'System.Collections.Generic.List[string]'

function Add-Failure {
    param([string]$Message)
    $script:failures.Add($Message)
}

function Assert-True {
    param([bool]$Condition, [string]$Message)
    if (-not $Condition) { Add-Failure $Message }
}

function Get-Sha256Hex {
    param([string]$LiteralPath)
    $stream = [IO.File]::OpenRead($LiteralPath)
    try {
        $sha = [Security.Cryptography.SHA256]::Create()
        try {
            return ([BitConverter]::ToString($sha.ComputeHash($stream))).Replace('-', '').ToLowerInvariant()
        } finally { $sha.Dispose() }
    } finally { $stream.Dispose() }
}

function Read-Utf8 {
    param([string]$Path)
    return [IO.File]::ReadAllText($Path, [Text.Encoding]::UTF8)
}

$assetMap = @(
    @('Images\title_background.png', 'images\title_background.png'),
    @('Images\phi_logo.png', 'images\phi_logo.png'),
    @('Images\phi_logo_dark.png', 'images\phi_logo_dark.png'),
    @('Fonts\SourceHanSansSaira-Regular.ttf', 'fonts\SourceHanSansSaira-Regular.ttf')
)
foreach ($pair in $assetMap) {
    $left = Join-Path $launcherResources $pair[0]
    $right = Join-Path $clientRoot $pair[1]
    if (-not (Test-Path -LiteralPath $left)) { Add-Failure "Launcher asset missing: $($pair[0])"; continue }
    if (-not (Test-Path -LiteralPath $right)) { Add-Failure "Client asset missing: $($pair[1])"; continue }
    if ((Get-Sha256Hex $left) -ne (Get-Sha256Hex $right)) {
        Add-Failure "Launcher asset drifted from PhiClient: $($pair[0])"
    }
}

$iconDirectory = Join-Path $launcherResources 'Icons'
foreach ($icon in (Get-ChildItem -LiteralPath $iconDirectory -Filter '*.svg' -File)) {
    $clientIcon = Join-Path $clientRoot (Join-Path 'images' $icon.Name)
    if (-not (Test-Path -LiteralPath $clientIcon)) {
        Add-Failure "Client source icon missing: $($icon.Name)"
    } elseif ((Get-Sha256Hex $icon.FullName) -ne (Get-Sha256Hex $clientIcon)) {
        Add-Failure "Launcher icon drifted from PhiClient: $($icon.Name)"
    }
}

$javaTheme = Read-Utf8 (Join-Path $repo 'src\main\java\org\dpdns\syscrashed\phiclient\gui\theme\PhiTheme.java')
$csTheme = Read-Utf8 (Join-Path $launcherSource 'Theme.cs')
$javaDarkBlock = [regex]::Match($javaTheme, 'DARK\s*=\s*new Palette\((.*?)\);', [Text.RegularExpressions.RegexOptions]::Singleline).Groups[1].Value
$javaLightBlock = [regex]::Match($javaTheme, 'LIGHT\s*=\s*new Palette\((.*?)\);', [Text.RegularExpressions.RegexOptions]::Singleline).Groups[1].Value
$csDarkBlock = [regex]::Match($csTheme, 'DarkPalette\s*=\s*new PhiPalette\((.*?)\);', [Text.RegularExpressions.RegexOptions]::Singleline).Groups[1].Value
$csLightBlock = [regex]::Match($csTheme, 'LightPalette\s*=\s*new PhiPalette\((.*?)\);', [Text.RegularExpressions.RegexOptions]::Singleline).Groups[1].Value

function Get-PaletteHex {
    param([string]$Text, [string]$Pattern)
    $values = @()
    foreach ($match in [regex]::Matches($Text, $Pattern, [Text.RegularExpressions.RegexOptions]::IgnoreCase)) {
        $values += $match.Groups[1].Value.ToUpperInvariant()
    }
    return $values
}

$javaDark = Get-PaletteHex $javaDarkBlock '0xFF([0-9A-Fa-f]{6})'
$javaLight = Get-PaletteHex $javaLightBlock '0xFF([0-9A-Fa-f]{6})'
$csDark = Get-PaletteHex $csDarkBlock '0x([0-9A-Fa-f]{6})'
$csLight = Get-PaletteHex $csLightBlock '0x([0-9A-Fa-f]{6})'
Assert-True ($javaDark.Count -eq 11) 'PhiTheme DARK palette must contain 11 colors.'
Assert-True ($javaLight.Count -eq 11) 'PhiTheme LIGHT palette must contain 11 colors.'
if (($javaDark -join ',') -ne ($csDark -join ',')) { Add-Failure 'Launcher dark palette drifted from PhiTheme.DARK.' }
if (($javaLight -join ',') -ne ($csLight -join ',')) { Add-Failure 'Launcher light palette drifted from PhiTheme.LIGHT.' }

$coreMetrics = Read-Utf8 (Join-Path $repo 'launcher\src\PhiLauncher.Core\LayoutMetrics.cs')
Assert-True ($coreMetrics.IndexOf('WindowWidth = 324.0', [StringComparison]::Ordinal) -ge 0) '2:3 Launcher width changed.'
Assert-True ($coreMetrics.IndexOf('WindowHeight = 486.0', [StringComparison]::Ordinal) -ge 0) '2:3 Launcher height changed.'
Assert-True ($coreMetrics.IndexOf('LogoSize = 88.0', [StringComparison]::Ordinal) -ge 0) 'Main logo size changed.'
Assert-True ($coreMetrics.IndexOf('TrafficLightCount = 2', [StringComparison]::Ordinal) -ge 0) 'Title bar must contain only close and minimize.'
Assert-True ($coreMetrics.IndexOf('TitleBarHeight = 40.0', [StringComparison]::Ordinal) -ge 0) 'macOS title bar height changed.'
Assert-True ($coreMetrics.IndexOf('CornerRadius = 14.0', [StringComparison]::Ordinal) -ge 0) 'Compact window corner radius changed.'
Assert-True ($coreMetrics.IndexOf('ContentPadding = 20.0', [StringComparison]::Ordinal) -ge 0) 'Portrait content padding changed.'
Assert-True ($coreMetrics.IndexOf('MainButtonWidth = 284.0', [StringComparison]::Ordinal) -ge 0) 'Main button width changed.'
Assert-True ($coreMetrics.IndexOf('CardInnerPadding = 14.0', [StringComparison]::Ordinal) -ge 0) 'Settings card inner padding changed.'
Assert-True ($coreMetrics.IndexOf('SettingsStatusTop = 398.0', [StringComparison]::Ordinal) -ge 0) 'Settings page footer changed.'
Assert-True ($coreMetrics.IndexOf('MemoryMinimumGb = 1', [StringComparison]::Ordinal) -ge 0) 'Memory minimum changed.'
Assert-True ($coreMetrics.IndexOf('MemoryMaximumGb = 16', [StringComparison]::Ordinal) -ge 0) 'Memory maximum changed.'

$languageRoot = Join-Path $launcherResources 'Strings'
$baseline = $null
foreach ($language in @('zh_CN', 'en_US', 'ja_JP')) {
    $path = Join-Path $languageRoot "$language.json"
    if (-not (Test-Path -LiteralPath $path)) { Add-Failure "Language file missing: $language.json"; continue }
    $table = Read-Utf8 $path | ConvertFrom-Json
    $keys = @($table.PSObject.Properties | ForEach-Object { $_.Name } | Sort-Object)
    foreach ($property in $table.PSObject.Properties) {
        if ([string]::IsNullOrWhiteSpace([string]$property.Value)) {
            Add-Failure "Empty translation: $language / $($property.Name)"
        }
    }
    $gpuDisabled = [string]$table.PSObject.Properties['settings.gpu.disabled'].Value
    $ambiguousGpuDisabled = -join ([char[]](0x5DF2, 0x5173, 0x95ED))
    if ($language -eq 'zh_CN' -and $gpuDisabled -eq $ambiguousGpuDisabled) {
        Add-Failure 'Disabled GPU status remains ambiguous.'
    }
    if ($null -eq $baseline) {
        $baseline = $keys
    } elseif (($baseline -join "`n") -ne ($keys -join "`n")) {
        $missing = @($baseline | Where-Object { $keys -notcontains $_ })
        $extra = @($keys | Where-Object { $baseline -notcontains $_ })
        Add-Failure "Language key set mismatch for $language. Missing: $($missing -join ', '); extra: $($extra -join ', ')"
    }
}

$knownKeys = @($baseline)
Assert-True ($knownKeys -contains 'tray.show' -and $knownKeys -contains 'tray.exit') 'Tray actions must be localized.'
$prefixes = @('home.', 'settings.', 'status.', 'toast.', 'nav.', 'dialog.', 'common.',
    'theme.', 'language.', 'window.', 'update.', 'compact.', 'tray.')
foreach ($file in (Get-ChildItem -LiteralPath $launcherSource -Filter '*.cs' -File)) {
    $source = Read-Utf8 $file.FullName
    foreach ($match in [regex]::Matches($source, '"([a-z][a-z0-9_]*(?:\.[a-z0-9_]+)+)"')) {
        $key = $match.Groups[1].Value
        $candidate = $false
        foreach ($prefix in $prefixes) {
            if ($key.StartsWith($prefix, [StringComparison]::Ordinal)) { $candidate = $true; break }
        }
        if (-not $candidate) { continue }
        if ($key.EndsWith('.png') -or $key.EndsWith('.json') -or $key.EndsWith('.exe') -or $key.EndsWith('.jar')) { continue }
        if ($knownKeys -notcontains $key) { Add-Failure "UI source references missing language key: $key ($($file.Name))" }
    }
}

$publicKeyFile = (Read-Utf8 (Join-Path $repo 'launcher\keys\feed-public.xml')).Trim()
$feedsSource = Read-Utf8 (Join-Path $repo 'launcher\src\PhiLauncher.Core\Feeds.cs')
$match = [regex]::Match($feedsSource, 'ProductionXml\s*=\s*"(.*?)";',
    [Text.RegularExpressions.RegexOptions]::Singleline)
Assert-True $match.Success 'Embedded production public key was not found.'
if ($match.Success -and $match.Groups[1].Value.Trim() -ne $publicKeyFile) {
    Add-Failure 'Embedded feed public key differs from launcher/keys/feed-public.xml.'
}
$coordinatorSource = Read-Utf8 (Join-Path $repo 'launcher\src\PhiLauncher.Core\LauncherCoordinator.cs')
$mirrorSource = Read-Utf8 (Join-Path $repo 'launcher\src\PhiLauncher.Core\MirrorSources.cs')
Assert-True ($mirrorSource.IndexOf('CandidateIds', [StringComparison]::Ordinal) -ge 0) 'Automatic mirror candidate catalog is missing.'
Assert-True ($mirrorSource.IndexOf('GitHubId = "github"', [StringComparison]::Ordinal) -ge 0) 'GitHub direct mirror is missing.'
Assert-True ($mirrorSource.IndexOf('GhProxyId = "gh-proxy"', [StringComparison]::Ordinal) -ge 0) 'gh-proxy mirror is missing.'
Assert-True ($mirrorSource.IndexOf('GhProxyV4Id = "gh-proxy-v4"', [StringComparison]::Ordinal) -ge 0) 'gh-proxy v4 mirror is missing.'
Assert-True ($mirrorSource.IndexOf('GhFastId = "ghfast"', [StringComparison]::Ordinal) -ge 0) 'ghfast mirror is missing.'
Assert-True ($mirrorSource.IndexOf('GhProxyPrefix = "https://gh-proxy.org/"', [StringComparison]::Ordinal) -ge 0) 'gh-proxy endpoint changed.'
Assert-True ($mirrorSource.IndexOf('GhProxyV4Prefix = "https://v4.gh-proxy.org/"', [StringComparison]::Ordinal) -ge 0) 'gh-proxy v4 endpoint changed.'
Assert-True ($mirrorSource.IndexOf('GhFastPrefix = "https://ghfast.top/"', [StringComparison]::Ordinal) -ge 0) 'ghfast endpoint changed.'
Assert-True ($mirrorSource.IndexOf('jsdelivr', [StringComparison]::OrdinalIgnoreCase) -lt 0) 'Temporarily removed jsDelivr must not return.'
Assert-True ($coordinatorSource.IndexOf('EnsureMirrorSourceResolvedAsync', [StringComparison]::Ordinal) -ge 0) 'Automatic mirror latency resolution is missing.'
Assert-True ($coordinatorSource.IndexOf('ResolveFeedUrl(this.options.ClientFeedUrl', [StringComparison]::Ordinal) -ge 0) 'Client feed must resolve through the selected mirror.'
Assert-True ($coordinatorSource.IndexOf('ResolveFeedUrl(this.options.LauncherFeedUrl', [StringComparison]::Ordinal) -ge 0) 'Launcher feed must resolve through the selected mirror.'
Assert-True ($coordinatorSource.IndexOf('catch (OperationCanceledException)', [StringComparison]::Ordinal) -ge 0) 'Feed-check cancellation must propagate as cancellation, not failure.'
$downloadSource = Read-Utf8 (Join-Path $repo 'launcher\src\PhiLauncher.Core\DownloadManager.cs')
Assert-True ($feedsSource.IndexOf('Func<string> feedUrlProvider', [StringComparison]::Ordinal) -ge 0) 'Feed clients must resolve their mirror when each request starts.'
Assert-True ($downloadSource.IndexOf('MirrorSources.ResolveUrl(officialUrl, mirrorSource)', [StringComparison]::Ordinal) -ge 0) 'Pack downloads must use the selected mirror resolver.'
Assert-True ($coordinatorSource.IndexOf('PrepareLauncherSelfUpdateAsync', [StringComparison]::Ordinal) -ge 0) 'Launcher self-update download orchestration is missing.'
Assert-True ($coordinatorSource.IndexOf('StartLauncherSelfUpdate', [StringComparison]::Ordinal) -ge 0) 'Launcher self-update helper launch is missing.'
$settingsSchemaSource = Read-Utf8 (Join-Path $repo 'launcher\schema\settings.schema.json')
Assert-True ($settingsSchemaSource.IndexOf('mirrorTemplate', [StringComparison]::Ordinal) -lt 0) 'Legacy mirrorTemplate must stay removed from settings schema.'
Assert-True ($settingsSchemaSource.IndexOf('mirrorSource', [StringComparison]::Ordinal) -lt 0) 'Mirror routing must stay out of persisted settings.'

$controls = Read-Utf8 (Join-Path $launcherSource 'CompactControls.cs')
$appResources = Read-Utf8 (Join-Path $launcherSource 'AppResources.cs')
$frameClock = Read-Utf8 (Join-Path $launcherSource 'FrameClock.cs')
$window = Read-Utf8 (Join-Path $launcherSource 'LauncherWindow.cs')
$theme = Read-Utf8 (Join-Path $launcherSource 'Theme.cs')
$program = Read-Utf8 (Join-Path $launcherSource 'Program.cs')
Assert-True (-not (Test-Path -LiteralPath (Join-Path $launcherSource 'HomePageView.cs'))) 'Old PhiHub Home page must stay removed.'
Assert-True (-not (Test-Path -LiteralPath (Join-Path $launcherSource 'SettingsPageView.cs'))) 'Old multi-page Settings must stay removed.'
Assert-True (-not (Test-Path -LiteralPath (Join-Path $launcherSource 'SettingsGroupPages.cs'))) 'Old settings group pages must stay removed.'
Assert-True ($controls.IndexOf('MacTrafficLight', [StringComparison]::Ordinal) -ge 0) 'macOS traffic-light control is missing.'
Assert-True ($controls.IndexOf('0xFF, 0x5F, 0x57', [StringComparison]::Ordinal) -ge 0) 'macOS close color changed.'
Assert-True ($controls.IndexOf('0xFE, 0xBC, 0x2E', [StringComparison]::Ordinal) -ge 0) 'macOS minimize color changed.'
Assert-True ($controls.IndexOf('0x28, 0xC8, 0x40', [StringComparison]::Ordinal) -lt 0) 'The maximize traffic light must stay removed.'
Assert-True ($controls.IndexOf('TrafficLightKind.Zoom', [StringComparison]::Ordinal) -lt 0) 'The maximize traffic-light kind must stay removed.'
Assert-True ($controls.IndexOf('ShadowHalo', [StringComparison]::Ordinal) -lt 0) 'Layered shadow control must stay removed.'
Assert-True ($controls.IndexOf('TextFormattingMode.Ideal', [StringComparison]::Ordinal) -ge 0) 'Smooth Ideal text formatting is missing.'
Assert-True ($controls.IndexOf('TextRenderingMode.ClearType', [StringComparison]::Ordinal) -ge 0) 'ClearType text rendering is missing.'
Assert-True ($controls.IndexOf('TextRenderingMode.Grayscale', [StringComparison]::Ordinal) -lt 0) 'Grayscale text rendering must not replace ClearType.'
Assert-True ($controls.IndexOf('TextFormattingMode.Display', [StringComparison]::Ordinal) -lt 0) 'Pixel-snapped Display text formatting must not return.'
Assert-True ($controls.IndexOf('MacMemorySlider', [StringComparison]::Ordinal) -lt 0) 'Legacy memory slider must stay removed.'
Assert-True ($controls.IndexOf('PhiNumberSlider', [StringComparison]::Ordinal) -ge 0) 'PhiClient-style numeric slider is missing.'
Assert-True ($controls.IndexOf('TrackHeight = 5.0', [StringComparison]::Ordinal) -ge 0) 'PhiClient slider track height changed.'
Assert-True ($controls.IndexOf('ThumbDiameter = 12.0', [StringComparison]::Ordinal) -ge 0) 'PhiClient slider thumb size changed.'
Assert-True ($controls.IndexOf('GradientEndMix = 0.32', [StringComparison]::Ordinal) -ge 0) 'PhiClient slider gradient mix changed.'
Assert-True ($controls.IndexOf('MotionSpeed = 16.0', [StringComparison]::Ordinal) -ge 0) 'PhiClient slider motion speed changed.'
Assert-True ($controls.IndexOf('RatioTransitionMs = 240.0', [StringComparison]::Ordinal) -ge 0) 'Slider value transition duration changed.'
Assert-True ($controls.IndexOf('ValueLabelOffset = 16.0', [StringComparison]::Ordinal) -ge 0) 'Slider value label offset changed.'
Assert-True ($controls.IndexOf('HorizontalGradient', [StringComparison]::Ordinal) -ge 0) 'PhiClient slider gradient fill is missing.'
Assert-True ($controls.IndexOf('DrawEllipse', [StringComparison]::Ordinal) -ge 0) 'PhiClient slider circular thumb is missing.'
Assert-True ($controls.IndexOf('ValueFormatter', [StringComparison]::Ordinal) -ge 0) 'PhiClient slider value bubble formatter is missing.'
Assert-True ($controls.IndexOf('double ratio = displayedRatio', [StringComparison]::Ordinal) -ge 0) 'Slider thumb must render its animated ratio.'
Assert-True ($controls.IndexOf('BeginRatioMotion', [StringComparison]::Ordinal) -ge 0) 'Slider value animation must be restored.'
Assert-True ($controls.IndexOf('SetFromPointer(e.GetPosition(this).X, true)', [StringComparison]::Ordinal) -ge 0) 'Slider drag feedback must follow the pointer immediately.'
Assert-True ($controls.IndexOf('Stopwatch.GetTimestamp()', [StringComparison]::Ordinal) -ge 0) 'Slider hover timing must use a high-resolution clock.'
$sliderStart = $controls.IndexOf('public sealed class PhiNumberSlider', [StringComparison]::Ordinal)
$buttonStart = $controls.IndexOf('public sealed class CompactButton', [StringComparison]::Ordinal)
Assert-True ($sliderStart -ge 0 -and $buttonStart -gt $sliderStart) 'Slider and button classes must remain separated.'
if ($sliderStart -ge 0 -and $buttonStart -gt $sliderStart) {
    $sliderSource = $controls.Substring($sliderStart, $buttonStart - $sliderStart)
    Assert-True ($sliderSource.IndexOf('ratioAnimating', [StringComparison]::Ordinal) -ge 0) 'Slider frame loop must track active ratio motion.'
    Assert-True ($sliderSource.IndexOf('EnsureFrame();', [StringComparison]::Ordinal) -ge 0) 'Slider value changes must start the shared render clock.'
    Assert-True ($sliderSource.IndexOf('displayedRatio = ratioTo;', [StringComparison]::Ordinal) -ge 0) 'Slider animation must settle on its target without waiting for pointer leave.'
}
$panelStart = $controls.IndexOf('public sealed class RoundedPanel', [StringComparison]::Ordinal)
$dividerStart = if ($panelStart -ge 0) { $controls.IndexOf('public sealed class ThemeDivider', $panelStart, [StringComparison]::Ordinal) } else { -1 }
Assert-True ($panelStart -ge 0 -and $dividerStart -gt $panelStart) 'Rounded panel source must remain regression-checkable.'
if ($panelStart -ge 0 -and $dividerStart -gt $panelStart) {
    $panelSource = $controls.Substring($panelStart, $dividerStart - $panelStart)
    Assert-True ($panelSource.IndexOf('InteractiveHover', [StringComparison]::Ordinal) -ge 0) 'Card hover micro-interaction is missing.'
    Assert-True ($panelSource.IndexOf('BeginHover(1.0, HoverInMs)', [StringComparison]::Ordinal) -ge 0 -and $panelSource.IndexOf('BeginHover(0.0, HoverOutMs)', [StringComparison]::Ordinal) -ge 0) 'Card hover must ease in and out.'
}
$trafficStart = $controls.IndexOf('public sealed class MacTrafficLight', [StringComparison]::Ordinal)
$toggleStart = $controls.IndexOf('public sealed class PhiToggleSwitch', [StringComparison]::Ordinal)
Assert-True ($trafficStart -ge 0 -and $toggleStart -gt $trafficStart) 'Traffic-light source must remain regression-checkable.'
if ($trafficStart -ge 0 -and $toggleStart -gt $trafficStart) {
    $trafficSource = $controls.Substring($trafficStart, $toggleStart - $trafficStart)
    Assert-True ($trafficSource.IndexOf('BeginHover(1.0, HoverInMs)', [StringComparison]::Ordinal) -ge 0) 'Traffic lights must animate hover.'
    Assert-True ($trafficSource.IndexOf('BeginPress(1.0, PressInMs)', [StringComparison]::Ordinal) -ge 0) 'Traffic lights must animate press feedback.'
}
Assert-True ($controls.IndexOf('BeginPress(1.0, 70.0)', [StringComparison]::Ordinal) -ge 0) 'Button press-in motion is missing.'
Assert-True ($controls.IndexOf('BeginPress(0.0, 120.0)', [StringComparison]::Ordinal) -ge 0) 'Button release motion is missing.'
Assert-True ($controls.IndexOf('pressInset', [StringComparison]::Ordinal) -ge 0) 'Button press depth is missing.'
Assert-True ($controls.IndexOf('iconScale', [StringComparison]::Ordinal) -ge 0 -and $controls.IndexOf('iconShift', [StringComparison]::Ordinal) -ge 0) 'Button icon micro-motion is missing.'
Assert-True ($controls.IndexOf('ContentFadeMs = 160.0', [StringComparison]::Ordinal) -ge 0) 'Button content-switch timing changed.'
Assert-True ($controls.IndexOf('SetContentAnimated', [StringComparison]::Ordinal) -ge 0) 'Button content-switch micro-motion is missing.'
$textBlockStart = $controls.IndexOf('public sealed class CompactTextBlock', [StringComparison]::Ordinal)
$iconViewStart = if ($textBlockStart -ge 0) { $controls.IndexOf('public sealed class CompactIconView', $textBlockStart, [StringComparison]::Ordinal) } else { -1 }
Assert-True ($textBlockStart -ge 0 -and $iconViewStart -gt $textBlockStart) 'Text-block source must remain regression-checkable.'
if ($textBlockStart -ge 0 -and $iconViewStart -gt $textBlockStart) {
    $textBlockSource = $controls.Substring($textBlockStart, $iconViewStart - $textBlockStart)
    Assert-True ($textBlockSource.IndexOf('TextFadeMs = 150.0', [StringComparison]::Ordinal) -ge 0) 'Status text fade timing changed.'
    Assert-True ($textBlockSource.IndexOf('ShowFadeMs = 150.0', [StringComparison]::Ordinal) -ge 0 -and $textBlockSource.IndexOf('HideFadeMs = 120.0', [StringComparison]::Ordinal) -ge 0) 'Status show/hide timing changed.'
    Assert-True ($textBlockSource.IndexOf('SetTextAnimated', [StringComparison]::Ordinal) -ge 0 -and $textBlockSource.IndexOf('SetVisibleAnimated', [StringComparison]::Ordinal) -ge 0) 'Status text change/visibility micro-motion is missing.'
}
Assert-True ($controls.IndexOf('ValueTransitionMs = 180.0', [StringComparison]::Ordinal) -ge 0) 'Progress-bar value easing changed.'
Assert-True ($controls.IndexOf('ShimmerMs = 1200.0', [StringComparison]::Ordinal) -ge 0) 'Progress-bar highlight timing changed.'
Assert-True ($controls.IndexOf('public bool Active', [StringComparison]::Ordinal) -ge 0 -and $controls.IndexOf('public void Reset()', [StringComparison]::Ordinal) -ge 0) 'Progress-bar animation controls are missing.'
Assert-True ($controls.IndexOf('PhiToggleSwitch', [StringComparison]::Ordinal) -ge 0) 'PhiClient-style switch is missing.'
Assert-True ($controls.IndexOf('MacToggleSwitch', [StringComparison]::Ordinal) -lt 0) 'The macOS pill switch must not return.'
Assert-True ($controls.IndexOf('8.0 / 3.0', [StringComparison]::Ordinal) -ge 0) 'PhiClient switch 8:3 ratio changed.'
Assert-True ($controls.IndexOf('TrackHeightRatio = 0.88', [StringComparison]::Ordinal) -ge 0) 'PhiClient switch track ratio changed.'
Assert-True ($controls.IndexOf('CornerRadiusRatio = 0.28', [StringComparison]::Ordinal) -ge 0) 'PhiClient switch corner ratio changed.'
Assert-True ($controls.IndexOf('TransitionMs = 180.0', [StringComparison]::Ordinal) -ge 0) 'PhiClient switch animation duration changed.'
Assert-True ($controls.IndexOf('75.0 * Math.PI / 180.0', [StringComparison]::Ordinal) -ge 0) 'PhiClient switch 75/105-degree skew changed.'
Assert-True ($controls.IndexOf('DrawCheck', [StringComparison]::Ordinal) -ge 0) 'PhiClient switch check mark is missing.'
Assert-True ($controls.IndexOf('DrawCross', [StringComparison]::Ordinal) -ge 0) 'PhiClient switch cross mark is missing.'
Assert-True ($theme.IndexOf('TransitionMs = 300.0', [StringComparison]::Ordinal) -ge 0) 'Theme transition duration changed.'
foreach ($fontSource in @($controls, $window)) {
    Assert-True ($fontSource.IndexOf('FontWeights.SemiBold', [StringComparison]::Ordinal) -lt 0) 'Synthetic semibold must not replace the PhiClient Regular font.'
    Assert-True ($fontSource.IndexOf('FontWeights.Bold', [StringComparison]::Ordinal) -lt 0) 'Synthetic bold must not replace the PhiClient Regular font.'
}
Assert-True ($appResources.IndexOf('GlyphTypeface', [StringComparison]::Ordinal) -ge 0) 'Embedded font glyph validation is missing.'
Assert-True ($frameClock.IndexOf('CompositionTarget.Rendering', [StringComparison]::Ordinal) -ge 0) 'The shared vsync render clock is missing.'
Assert-True ($controls.IndexOf('PhiFrameClock.Subscribe', [StringComparison]::Ordinal) -ge 0) 'Compact controls must use the shared render clock.'
Assert-True ($window.IndexOf('AllowsTransparency = false', [StringComparison]::Ordinal) -ge 0) 'Opaque ClearType window is missing.'
Assert-True ($window.IndexOf('AllowsTransparency = true', [StringComparison]::Ordinal) -lt 0) 'Layered transparency must not replace ClearType rendering.'
Assert-True ($window.IndexOf('WindowChrome.SetWindowChrome', [StringComparison]::Ordinal) -ge 0) 'Native window chrome shadow setup is missing.'
Assert-True ($window.IndexOf('CaptionHeight = CompactLauncherMetrics.TitleBarHeight', [StringComparison]::Ordinal) -ge 0) 'Native title-bar dragging is missing.'
Assert-True ($window.IndexOf('WindowChrome.SetIsHitTestVisibleInChrome(light, true)', [StringComparison]::Ordinal) -ge 0) 'Traffic lights must remain clickable inside the native caption.'
Assert-True ($window.IndexOf('DwmExtendFrameIntoClientArea', [StringComparison]::Ordinal) -ge 0) 'Native DWM shadow is missing.'
Assert-True ($window.IndexOf('DwmSetWindowAttribute', [StringComparison]::Ordinal) -ge 0) 'Native DWM rounded-corner setup is missing.'
Assert-True ($window.IndexOf('DwmWindowCornerPreference = 33', [StringComparison]::Ordinal) -ge 0) 'DWM corner preference guard is missing.'
Assert-True ($window.IndexOf('DwmWindowCornerRound = 2', [StringComparison]::Ordinal) -ge 0) 'Native DWM rounded corners are missing.'
Assert-True ($window.IndexOf('cornerPreference = DwmWindowCornerRound', [StringComparison]::Ordinal) -ge 0) 'Window must use smooth native DWM rounding.'
Assert-True ($window.IndexOf('CreateRoundRectRgn', [StringComparison]::Ordinal) -lt 0) 'Aliased custom rounded region must stay removed.'
Assert-True ($window.IndexOf('SetWindowRgn', [StringComparison]::Ordinal) -lt 0) 'Aliased custom window region must stay removed.'
Assert-True ($window.IndexOf('UpdateWindowRegion', [StringComparison]::Ordinal) -lt 0) 'Custom region refresh must stay removed.'
Assert-True ($window.IndexOf('DwmWindowCornerDoNotRound', [StringComparison]::Ordinal) -lt 0) 'DWM rounding must not be disabled.'
Assert-True ($window.IndexOf('TextRenderingMode.ClearType', [StringComparison]::Ordinal) -ge 0) 'Window-level ClearType is missing.'
Assert-True ($window.IndexOf('ShadowHalo', [StringComparison]::Ordinal) -lt 0) 'Layered window shadow must stay removed.'
Assert-True ($window.IndexOf('AddArc', [StringComparison]::Ordinal) -lt 0) 'Native rounded region code must stay removed.'
Assert-True ($window.IndexOf('MacTrafficLight', [StringComparison]::Ordinal) -ge 0) 'macOS title bar is missing.'
Assert-True ($window.IndexOf('PhiNumberSlider', [StringComparison]::Ordinal) -ge 0) 'PhiClient memory slider is missing from settings.'
Assert-True ($window.IndexOf('MacMemorySlider', [StringComparison]::Ordinal) -lt 0) 'Legacy memory slider must stay removed.'
Assert-True ($window.IndexOf('PhiToggleSwitch', [StringComparison]::Ordinal) -ge 0) 'GPU and auto-update PhiClient switches are missing.'
Assert-True ($window.IndexOf('MacToggleSwitch', [StringComparison]::Ordinal) -lt 0) 'GPU and auto-update switches must not use the old macOS pill.'
Assert-True ($window.IndexOf('BuildMirrorSelector', [StringComparison]::Ordinal) -lt 0) 'Mirror selector UI must stay removed.'
Assert-True ($window.IndexOf('MirrorSources', [StringComparison]::Ordinal) -lt 0) 'Mirror routing must stay out of Launcher UI.'
Assert-True ($window.IndexOf('mirrorButton', [StringComparison]::Ordinal) -lt 0) 'Mirror button UI must stay removed.'
Assert-True ($window.IndexOf('ComboBox', [StringComparison]::Ordinal) -lt 0) 'Mirror choices must not use a native ComboBox.'
Assert-True ($window.IndexOf('mirrorTemplate', [StringComparison]::Ordinal) -lt 0) 'Legacy mirror template UI must stay removed.'
Assert-True ($window.IndexOf('zoomLight', [StringComparison]::Ordinal) -lt 0) 'Maximize traffic light must stay removed from the window.'
Assert-True ($window.IndexOf('TrafficLightKind.Zoom', [StringComparison]::Ordinal) -lt 0) 'Maximize traffic-light kind must stay removed from the window.'
Assert-True ($window.IndexOf('private void BuildMainPage()', [StringComparison]::Ordinal) -ge 0) 'Main page builder is missing.'
Assert-True ($window.IndexOf('private void BuildSettingsPage()', [StringComparison]::Ordinal) -ge 0) 'Settings page builder is missing.'
Assert-True ($window.IndexOf('PageTransitionMs = 260.0', [StringComparison]::Ordinal) -ge 0) 'Page transition duration changed.'
Assert-True ($window.IndexOf('PhiColors.EaseInOutCubic', [StringComparison]::Ordinal) -ge 0) 'Page transition curve changed.'
Assert-True ($window.IndexOf('BitmapCache', [StringComparison]::Ordinal) -ge 0) 'Cached page transitions are missing.'
Assert-True ($window.IndexOf('SetPageCache(true)', [StringComparison]::Ordinal) -ge 0) 'Page transition cache activation is missing.'
Assert-True ($window.IndexOf('Stopwatch.GetTimestamp()', [StringComparison]::Ordinal) -ge 0) 'High-resolution page timing is missing.'
Assert-True ($window.IndexOf('OpenSettings(!settingsOpen, false)', [StringComparison]::Ordinal) -ge 0) 'FPS probe must alternate page transitions.'
Assert-True ($window.IndexOf('transientShowOnMain', [StringComparison]::Ordinal) -ge 0) 'Main/settings status isolation is missing.'
Assert-True ($window.IndexOf('SetSettingsStatus', [StringComparison]::Ordinal) -ge 0) 'Settings-only status helper is missing.'
Assert-True ($window.IndexOf('bool progressState = snapshot.State == UpdateState.Downloading', [StringComparison]::Ordinal) -ge 0) 'Progress state gate is missing.'
Assert-True ($window.IndexOf('bool hasProgress = !error && progressState && snapshot.ProgressPercent > 0.0;', [StringComparison]::Ordinal) -ge 0) 'Empty or failed progress bars must stay hidden.'
Assert-True ($window.IndexOf('bool showMainProgress = transientShowOnMain && hasProgress;', [StringComparison]::Ordinal) -ge 0) 'Main progress visibility must not follow status text visibility.'
Assert-True ($window.IndexOf('progressBar.Visibility = showMainProgress ? Visibility.Visible : Visibility.Hidden;', [StringComparison]::Ordinal) -ge 0) 'Main progress bar visibility guard changed.'
Assert-True ($window.IndexOf('progressBar.Reset();', [StringComparison]::Ordinal) -ge 0) 'Hidden main progress bars must reset.'
Assert-True ($window.IndexOf('progressBar.Visibility = showMainStatus', [StringComparison]::Ordinal) -lt 0) 'Empty main progress bar must not follow status visibility.'
Assert-True ($window.IndexOf('statusText.SetTextAnimated(status)', [StringComparison]::Ordinal) -ge 0 -and $window.IndexOf('settingsStatusText.SetTextAnimated(status)', [StringComparison]::Ordinal) -ge 0) 'Status changes must use micro-motion.'
Assert-True ($window.IndexOf('brandStatus.SetTextAnimated(', [StringComparison]::Ordinal) -ge 0) 'Brand status changes must use micro-motion.'
Assert-True ($window.IndexOf('statusText.SetVisibleAnimated(showMainStatus)', [StringComparison]::Ordinal) -ge 0) 'Main status visibility must animate.'
Assert-True ($window.IndexOf('settingsStatusText.SetVisibleAnimated(showSettingsStatus)', [StringComparison]::Ordinal) -ge 0) 'Settings status visibility must animate.'
Assert-True ($window.IndexOf('checkButton.SetContentAnimated(', [StringComparison]::Ordinal) -ge 0 -and $window.IndexOf('launchButton.SetContentAnimated(', [StringComparison]::Ordinal) -ge 0) 'Primary action content switches must animate.'
Assert-True ($window.IndexOf('ReadyToastHoldMs = 1000.0', [StringComparison]::Ordinal) -ge 0) 'Ready toast hold duration changed.'
Assert-True ($window.IndexOf('result.LauncherUpdate != null && result.LauncherUpdate.UpdateAvailable', [StringComparison]::Ordinal) -ge 0) 'Update checks must apply signed Launcher updates.'
Assert-True ($window.IndexOf('Coordinator.PrepareLauncherSelfUpdateAsync(', [StringComparison]::Ordinal) -ge 0) 'Launcher update download must use the verified staging flow.'
Assert-True ($window.IndexOf('Coordinator.StartLauncherSelfUpdate(', [StringComparison]::Ordinal) -ge 0) 'Launcher update must start the replacement helper.'
$launcherPriority = $window.IndexOf('if (result.LauncherUpdate != null && result.LauncherUpdate.UpdateAvailable)', [StringComparison]::Ordinal)
$clientPriority = $window.IndexOf('if (result.Offline || result.ClientFeed == null)', [StringComparison]::Ordinal)
Assert-True ($launcherPriority -ge 0 -and $clientPriority -gt $launcherPriority) 'Launcher self-update must be handled before Minecraft client updates.'
$readyToastStart = $window.IndexOf('private void ShowReadyToastIfReady()', [StringComparison]::Ordinal)
$transientStart = if ($readyToastStart -ge 0) { $window.IndexOf('private void SetTransientStatus(', $readyToastStart, [StringComparison]::Ordinal) } else { -1 }
Assert-True ($readyToastStart -ge 0 -and $transientStart -gt $readyToastStart) 'Ready toast helper must remain regression-checkable.'
if ($readyToastStart -ge 0 -and $transientStart -gt $readyToastStart) {
    $readyToastSource = $window.Substring($readyToastStart, $transientStart - $readyToastStart)
    Assert-True ($readyToastSource.IndexOf('pendingReadyToastAfterIntro = true;', [StringComparison]::Ordinal) -ge 0) 'Ready toast must wait for the intro fade.'
    Assert-True ($readyToastSource.IndexOf('readyToastTimer.Interval = TimeSpan.FromMilliseconds(ReadyToastHoldMs);', [StringComparison]::Ordinal) -ge 0) 'Ready toast must start its one-second hold timer.'
    Assert-True ($readyToastSource.IndexOf('readyToastActive = true;', [StringComparison]::Ordinal) -ge 0 -and $readyToastSource.IndexOf('RefreshView();', [StringComparison]::Ordinal) -ge 0) 'Ready toast must activate and render.'
}
$introCompleteStart = $window.IndexOf('private void CompleteIntroAnimation()', [StringComparison]::Ordinal)
$introStopStart = if ($introCompleteStart -ge 0) { $window.IndexOf('private void StopIntroFrame()', $introCompleteStart, [StringComparison]::Ordinal) } else { -1 }
Assert-True ($introCompleteStart -ge 0 -and $introStopStart -gt $introCompleteStart) 'Intro completion helper must remain regression-checkable.'
if ($introCompleteStart -ge 0 -and $introStopStart -gt $introCompleteStart) {
    $introCompleteSource = $window.Substring($introCompleteStart, $introStopStart - $introCompleteStart)
    Assert-True ($introCompleteSource.IndexOf('pendingReadyToastAfterIntro', [StringComparison]::Ordinal) -ge 0 -and $introCompleteSource.IndexOf('if (showReadyToast) ShowReadyToastIfReady();', [StringComparison]::Ordinal) -ge 0) 'Ready toast must start after the intro completes.'
}
Assert-True ($window.IndexOf('if (readyToastActive) status = PhiStrings.Get("compact.ready");', [StringComparison]::Ordinal) -ge 0) 'Ready toast must display the exact compact ready text.'
$interactiveCardCount = [regex]::Matches($window, 'InteractiveHover = true').Count
Assert-True ($interactiveCardCount -ge 2) 'Both settings cards must enable hover micro-interactions.'
$fastStateStart = $window.IndexOf('private void InitializeFastLocalState()', [StringComparison]::Ordinal)
$loadedStart = if ($fastStateStart -ge 0) { $window.IndexOf('private async void OnLoaded(', $fastStateStart, [StringComparison]::Ordinal) } else { -1 }
Assert-True ($fastStateStart -ge 0 -and $loadedStart -gt $fastStateStart) 'Fast local-state initializer must remain regression-checkable.'
if ($fastStateStart -ge 0 -and $loadedStart -gt $fastStateStart) {
    $fastStateSource = $window.Substring($fastStateStart, $loadedStart - $fastStateStart)
    Assert-True ($fastStateSource.IndexOf('StateMachine.SetLocalState(installed, version, true, hasPrevious,', [StringComparison]::Ordinal) -ge 0) 'Existing installs must render launchable on the first frame.'
    Assert-True ($fastStateSource.IndexOf('installed ? false : true', [StringComparison]::Ordinal) -lt 0) 'The first frame must not flash repair_required.'
}
Assert-True ($window.IndexOf('IntroFadeMs = 260.0', [StringComparison]::Ordinal) -ge 0) 'Launcher intro fade duration changed.'
Assert-True ($window.IndexOf('introVeil', [StringComparison]::Ordinal) -ge 0) 'Launcher intro opacity veil is missing.'
Assert-True ($window.IndexOf('PhiFrameClock.Subscribe(introFrameHandler)', [StringComparison]::Ordinal) -ge 0) 'Launcher intro fade must use the shared render clock.'
Assert-True ($window.IndexOf('PhiColors.EaseOutCubic(progress)', [StringComparison]::Ordinal) -ge 0) 'Launcher intro fade must use eased opacity.'
Assert-True ($window.IndexOf('CancelActiveOperation()', [StringComparison]::Ordinal) -ge 0) 'Active update cancellation handler is missing.'
Assert-True ($window.IndexOf('checkButton.SetContentAnimated(PhiStrings.Get("home.action.cancel"), "pause")', [StringComparison]::Ordinal) -ge 0) 'Active update button must include Cancel text and Pause icon.'
Assert-True ($window.IndexOf('ToggleActivePause', [StringComparison]::Ordinal) -lt 0) 'Pause-only icon mode must stay removed.'
Assert-True ($window.IndexOf('Forms.NotifyIcon', [StringComparison]::Ordinal) -ge 0) 'Tray icon support is missing.'
Assert-True ($window.IndexOf('HideToTray()', [StringComparison]::Ordinal) -ge 0) 'Auto-hide to tray after launch is missing.'
Assert-True ($window.IndexOf('trayIcon.Visible = true', [StringComparison]::Ordinal) -ge 0) 'Tray icon is not shown when hidden.'
Assert-True ($window.IndexOf('RestoreFromTray', [StringComparison]::Ordinal) -ge 0) 'Restore-from-tray action is missing.'
Assert-True ($window.IndexOf('DisposeTrayIcon()', [StringComparison]::Ordinal) -ge 0) 'Tray icon cleanup is missing.'
$exitStart = $window.IndexOf('private void OnProcessExited(', [StringComparison]::Ordinal)
$languageStart = if ($exitStart -ge 0) { $window.IndexOf('private void OnLanguageChanged(', $exitStart, [StringComparison]::Ordinal) } else { -1 }
$closingStart = $window.IndexOf('private void OnClosing(', [StringComparison]::Ordinal)
$stateChangedStart = if ($closingStart -ge 0) { $window.IndexOf('private void OnStateChanged(', $closingStart, [StringComparison]::Ordinal) } else { -1 }
Assert-True ($exitStart -ge 0 -and $languageStart -gt $exitStart -and $closingStart -ge 0 -and $stateChangedStart -gt $closingStart) 'Process-exit and closing handlers must remain regression-checkable.'
if ($exitStart -ge 0 -and $languageStart -gt $exitStart -and $closingStart -ge 0 -and $stateChangedStart -gt $closingStart) {
    $exitSource = $window.Substring($exitStart, $languageStart - $exitStart)
    $closingSource = $window.Substring($closingStart, $stateChangedStart - $closingStart)
    Assert-True ($window.IndexOf('returnAfterGameExit = true;', [StringComparison]::Ordinal) -ge 0) 'Launch-to-tray must arm automatic restore.'
    Assert-True ($closingSource.IndexOf('returnAfterGameExit = false;', [StringComparison]::Ordinal) -ge 0) 'Closing the Launcher must cancel automatic restore.'
    Assert-True ($exitSource.IndexOf('bool restoreAfterExit = returnAfterGameExit && !closing;', [StringComparison]::Ordinal) -ge 0) 'Process exit must decide restore from the armed state.'
    Assert-True ($exitSource.IndexOf('if (restoreAfterExit) RestoreFromTray();', [StringComparison]::Ordinal) -ge 0) 'Closing the game must restore the Launcher window.'
    Assert-True ($exitSource.IndexOf('StateMachine.ProcessExited(args.ExitCode);', [StringComparison]::Ordinal) -ge 0 -and $exitSource.IndexOf('RefreshView();', [StringComparison]::Ordinal) -ge 0) 'Closing the game must preserve state refresh before restore.'
}
$restoreStart = $window.IndexOf('private void RestoreFromTray()', [StringComparison]::Ordinal)
$disposeStart = if ($restoreStart -ge 0) { $window.IndexOf('private void DisposeTrayIcon()', $restoreStart, [StringComparison]::Ordinal) } else { -1 }
Assert-True ($restoreStart -ge 0 -and $disposeStart -gt $restoreStart) 'Restore-from-tray handler must remain regression-checkable.'
if ($restoreStart -ge 0 -and $disposeStart -gt $restoreStart) {
    $restoreSource = $window.Substring($restoreStart, $disposeStart - $restoreStart)
    Assert-True ($restoreSource.IndexOf('bool wasHidden = !IsVisible;', [StringComparison]::Ordinal) -ge 0) 'Restore must detect whether the Launcher was hidden.'
    Assert-True ($restoreSource.IndexOf('if (wasHidden) PrepareIntroAnimation();', [StringComparison]::Ordinal) -ge 0) 'Hidden Launcher restore must prepare the fade-in before Show.'
    Assert-True ($restoreSource.IndexOf('if (wasHidden) StartIntroAnimation();', [StringComparison]::Ordinal) -ge 0) 'Hidden Launcher restore must replay the fade-in once shown.'
}
$gpuStart = $window.IndexOf('private void OnGpuToggled()', [StringComparison]::Ordinal)
$autoStart = $window.IndexOf('private void OnAutoUpdateToggled()', [StringComparison]::Ordinal)
$javaStart = $window.IndexOf('private JavaProbeResult ResolveConfiguredJava', [StringComparison]::Ordinal)
Assert-True ($gpuStart -ge 0 -and $autoStart -gt $gpuStart -and $javaStart -gt $autoStart) 'Settings handler layout changed unexpectedly.'
if ($gpuStart -ge 0 -and $autoStart -gt $gpuStart -and $javaStart -gt $autoStart) {
    $gpuSource = $window.Substring($gpuStart, $autoStart - $gpuStart)
    $autoSource = $window.Substring($autoStart, $javaStart - $autoStart)
    Assert-True ($gpuSource.IndexOf('SetSettingsStatus', [StringComparison]::Ordinal) -ge 0) 'GPU status must remain settings-only.'
    Assert-True ($gpuSource.IndexOf('SetTransientStatus', [StringComparison]::Ordinal) -lt 0) 'GPU status must not leak to the main page.'
    Assert-True ($autoSource.IndexOf('CheckAndUpdateAsync', [StringComparison]::Ordinal) -lt 0) 'Enabling auto-update must not trigger an immediate check.'
}
$mainStart = $window.IndexOf('private void BuildMainPage()', [StringComparison]::Ordinal)
$settingsStart = $window.IndexOf('private void BuildSettingsPage()', [StringComparison]::Ordinal)
$navigationStart = $window.IndexOf('private void OpenSettings(', [StringComparison]::Ordinal)
Assert-True ($mainStart -ge 0 -and $settingsStart -gt $mainStart -and $navigationStart -gt $settingsStart) 'Main/settings page builders must remain separated.'
if ($mainStart -ge 0 -and $settingsStart -gt $mainStart -and $navigationStart -gt $settingsStart) {
    $mainSource = $window.Substring($mainStart, $settingsStart - $mainStart)
    $settingsSource = $window.Substring($settingsStart, $navigationStart - $settingsStart)
    Assert-True ($mainSource.IndexOf('logoImage', [StringComparison]::Ordinal) -ge 0) 'Centered logo is missing from the main page.'
    Assert-True ($mainSource.IndexOf('brandTitle', [StringComparison]::Ordinal) -ge 0) 'PhiClient brand title is missing from the main page.'
    Assert-True ($mainSource.IndexOf('launchButton', [StringComparison]::Ordinal) -ge 0) 'Launch button is missing from the main page.'
    Assert-True ($mainSource.IndexOf('settingsButton', [StringComparison]::Ordinal) -ge 0) 'Settings button is missing from the main page.'
    foreach ($forbiddenMain in @('checkButton', 'memorySlider', 'gpuToggle', 'autoUpdateToggle')) {
        Assert-True ($mainSource.IndexOf($forbiddenMain, [StringComparison]::Ordinal) -lt 0) "Main page must not contain $forbiddenMain."
    }
    foreach ($requiredSettings in @('checkButton', 'memorySlider', 'gpuToggle', 'autoUpdateToggle', 'backButton')) {
        Assert-True ($settingsSource.IndexOf($requiredSettings, [StringComparison]::Ordinal) -ge 0) "Settings page is missing $requiredSettings."
    }
    Assert-True ($settingsSource.IndexOf('launchButton', [StringComparison]::Ordinal) -lt 0) 'Launch button must remain on the main page.'
    Assert-True ($settingsSource.IndexOf('settingsTitle.IsHitTestVisible = false', [StringComparison]::Ordinal) -ge 0) 'Full-width settings heading must not intercept the Back button.'
}
$treeStart = $window.IndexOf('private void BuildDesignTree()', [StringComparison]::Ordinal)
$titleStart = $window.IndexOf('private void BuildTitleBar()', [StringComparison]::Ordinal)
Assert-True ($treeStart -ge 0 -and $titleStart -gt $treeStart) 'Design tree and title bar builders must remain separated.'
if ($treeStart -ge 0 -and $titleStart -gt $treeStart) {
    $treeSource = $window.Substring($treeStart, $titleStart - $treeStart)
    $mainBuild = $treeSource.IndexOf('BuildMainPage();', [StringComparison]::Ordinal)
    $settingsBuild = $treeSource.IndexOf('BuildSettingsPage();', [StringComparison]::Ordinal)
    $titleBuild = $treeSource.IndexOf('BuildTitleBar();', [StringComparison]::Ordinal)
    Assert-True ($mainBuild -ge 0 -and $settingsBuild -gt $mainBuild -and $titleBuild -gt $settingsBuild) 'Title bar overlay must be built after both page canvases.'
}
Assert-True ($program.IndexOf('RenderMode.Default', [StringComparison]::Ordinal) -ge 0) 'Launcher must use hardware/default WPF rendering.'
Assert-True ($program.IndexOf('RenderMode.SoftwareOnly', [StringComparison]::Ordinal) -lt 0) 'Software-only rendering regressed the frame rate.'

if ($failures.Count -gt 0) {
    Write-Output "Launcher asset verification failed ($($failures.Count) issue(s)):"
    foreach ($failure in $failures) { Write-Output "  - $failure" }
    throw "Launcher asset verification failed ($($failures.Count) issue(s))."
}
Write-Output 'Launcher assets, theme tokens, metrics, language keys, and public key are synchronized with PhiClient.'
