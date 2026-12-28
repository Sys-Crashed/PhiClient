# PhiClient Launcher

PhiClient Launcher is a compact Windows launcher for PhiClient. This version
intentionally reduces the UI and feature set to:

- one small 324 x 486 (2:3) portrait window with a macOS-style close/minimize
  title bar and native DWM shadow;
- a minimal main page with the centered PhiClient logo and wordmark, plus
  "Launch game" and "Settings" actions;
- a separate Settings page containing check updates, auto-update, 1-16 GB
  memory via a PhiClient-style numeric slider, and Windows per-application
  high-performance GPU preference;
- one primary action: launch the game (installing or repairing Client first
  when needed).
- after a successful game launch, the Launcher hides to the Windows notification
  area; double-click the tray icon or choose Show to restore it.

The previous PhiHub multi-page interface, Profile page, custom Java selector,
mirror editor, rollback panel, changelog panel, diagnostics page, background
image shell, and navigation band have been removed from the Launcher UI.
The Core services remain available to the minimal UI and automated tests.

UI direction was informed by the public Soar-Launcher reference at
`https://github.com/suyuanshizuku/Soar-Launcher`: a small launch window,
minimal settings, and automatic update work in the launch flow. No Soar
branding or source code is included in PhiClient Launcher.

## Visual and input contract

- The window is a fixed 324 x 486 portrait rectangle (exact 2:3). It remains an opaque WPF
  window (`AllowsTransparency = false`) so hardware acceleration and ClearType
  stay active; `WindowChrome` plus DWM non-client rendering provides the
  native outside shadow and antialiased rounded corners (`DWMWCP_ROUND`).
  Custom `SetWindowRgn` clipping is intentionally not used because its 1-bit
  mask produces visibly jagged corners.
- The title bar uses the standard macOS close (`#FF5F57`) and minimize
  (`#FEBC2E`) traffic lights only. The maximize button is intentionally absent.
  The top 40 DIP strip is a native `WindowChrome` caption for reliable dragging,
  while the two traffic lights are marked hit-test-visible inside the chrome.
- All text uses the byte-identical PhiClient
  `SourceHanSansSaira-Regular.ttf` asset at normal weight. Synthetic bold and
  semibold faces are not used. Text blocks and custom-drawn buttons use
  `TextFormattingMode.Ideal` with `TextRenderingMode.ClearType`; grayscale
  antialiasing and pixel-snapped `Display` glyphs are not used.
- GPU and auto-update use the PhiClient-style 8:3 toggle: one rounded
  75/105-degree parallelogram track at 88% of the knob height, a half-length
  knob with 28% corner radii, fixed check/cross marks, and a 180 ms
  `EaseOutCubic` knob slide. The macOS pill switch is not used.
- Memory uses a PhiClient-style numeric slider: a rounded track with a
  horizontal accent-to-level gradient fill, circular gradient thumb, and a
  value label (16 DIP above the track) that fades and rises above the thumb
  while hovered or dragged. Pointer input maps directly to the target integer
  value so the thumb never lags behind or snaps back after mouse release.
- The main page contains only the centered logo, PhiClient wordmark, launch
  button, and settings button. Check updates, auto-update, memory, and GPU
  controls and settings-only status text live exclusively on the settings page.
  The main logo is 88 DIP. Page transitions use cached page surfaces and
  high-resolution frame timing over 260 ms `EaseInOutCubic`.
- Enabling auto-update only saves the preference; it does not immediately fire
  an update check. During an active check or update, the action shows a Pause
  icon followed by the localized Cancel text and cancels the operation on click.
- Buttons and toggles animate through the shared `CompositionTarget.Rendering`
  clock; the clock unhooks completely while the window is idle.
- WPF uses its default hardware-accelerated render path. The software-only
  render mode was removed.

The Launcher respects the existing saved Dark/Light theme and the three
launcher language tables (`zh_CN`, `en_US`, `ja_JP`), while the minimal UI
does not expose theme or language selectors. The existing
`launcher/start.bat` manual entry is preserved unchanged.

## Runtime data

Portable storage is preferred beside `PhiLauncher.exe`:

```text
PhiClientData/
  launcher.json
  active.json
  packs/<immutable pack id>/
  cache/downloads/
  staging/
  logs/
  game/
```

If the executable directory is not writable, the Launcher falls back to
`%LOCALAPPDATA%\PhiClient\`. The `game/` directory is shared and is never
moved, overwritten, or deleted by install, update, repair, or cleanup.

## Build and checks

Requirements: Windows 10/11 x64 and the .NET Framework 4.8 runtime. No .NET
SDK or third-party UI/package dependency is needed.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\launcher\tools\build-launcher.ps1 -Configuration Debug
```

Debug output:

```text
launcher\build\bin\Debug\Launcher\PhiLauncher.exe
```

The Launcher auto-detects the repository release at
`build\release\PhiClient`; an explicit path can also be supplied:

```powershell
.\launcher\build\bin\Debug\Launcher\PhiLauncher.exe --release-dir .\build\release\PhiClient
```

Development switches:

```text
--portable
--release-dir <path>
--client-feed <url-or-file-uri>
--launcher-feed <url-or-file-uri>
--public-key <xml-file>
--snapshot-dir <directory>
--smoke-exit <milliseconds>
--smoke-metrics <json-file>
--fps-probe
```

## Package and feeds

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\launcher\tools\package-launcher.ps1
```

This rebuilds Release, runs the 44 automated check groups, verifies assets and
theme/font/public-key consistency, produces a signed Launcher feed, and writes:

```text
launcher\build\release\PhiLauncher.exe
launcher\build\release\launcher\stable.json
launcher\build\release\SHA256SUMS.txt
```

Client packs are generated separately from `build\release\PhiClient`:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\launcher\tools\build-client-packs.ps1 `
  -ReleaseDir .\build\release\PhiClient `
  -OutputDir .\launcher\build\client-packs
```

The public verification key is `launcher/keys/feed-public.xml`. The matching
private key is ignored at `launcher/.local/feed-private.xml`; back it up and
never commit it. Feed signatures cover the signed manifest fields and remain
independent of the active download mirror.

The Launcher has no mirror selection UI. Before its first network operation in
each process, it probes GitHub direct, `gh-proxy`, `gh-proxy` v4, and
`ghfast.top` in parallel, then uses the lowest-latency healthy source for
signed Client/Launcher feed checks and GitHub Release asset downloads. The
selected route is kept in process memory only and is not persisted. The signed
feed still contains the canonical GitHub URLs; mirrors change only the
transport address, while RSA signature, size, and SHA-256 verification remain
authoritative. `--client-feed` and `--launcher-feed` remain explicit endpoint
overrides and are never rewritten by automatic mirror routing.

Published Launcher update sources:

- signed stable feeds: `launcher-feed` branch, `client/stable.json` and
  `launcher/stable.json`;
- Client pack assets: GitHub Release `launcher-client-v0.5.2`.
- Launcher executable: GitHub Release `launcher-v0.1.0`.

## Measured verification (2026-12-27)

Measured with the packaged Release executable on the development workstation:

- `PhiLauncher.exe`: 10,500,608 bytes, SHA-256
  `D8AF5D3A1B6876810DDAD967CF0547D41B34734E5D9060330247770B121F6AD0`;
- cold start to first rendered frame: 276.4 ms;
- alternating main/settings page-transition FPS probe: 120.5 FPS (724 rendered
  frames in 6.01 seconds), with WPF render tier 2;
- idle working set after the one-shot working-set trim: 7.5 MB;
- hardware startup peak: 214.5 MB working set, 171.9 MB private commit;
- automated checks: 41/41 groups passed;
- real generated feed smoke install from the previous pack run: 6 immutable
  packs, 1,783 files, 209,418,515 archive bytes, 295.8 MB extracted, 39
  ordered classpath entries, bundled Java 8 resolved to `javaw.exe`, all
  hashes verified, `game/` untouched.

Screenshots for all three languages and both themes are generated under
`launcher/.local/snapshots-compact-v3/`, with separate `-main.png` and
`-settings.png` files. Real desktop captures used to verify DWM shadow and
ClearType are `launcher/.local/actual-main.png` and
`launcher/.local/actual-settings-hover.png`.

## Manual acceptance checklist

- Launch the 2:3 portrait window and confirm the native DWM shadow,
  smooth antialiased corners, ClearType text, macOS title-bar drag, close, and
  minimize behavior; confirm that no maximize button is present.
- Confirm the main page shows only the centered logo/PhiClient block and the
  launch/settings buttons, and that settings opens and returns with the
  260 ms horizontal transition. Confirm settings-only status text never appears
  on the main page.
- Verify memory 1-16 GB persists after restarting the Launcher, and that the
  PhiClient-style gradient track, circular thumb, and hover/drag value bubble
  render correctly.
- Toggle high-performance GPU on/off and verify the Java executable registry
  value preserves other fields such as `AutoHDREnable`, and that the
  PhiClient-style knob animates smoothly with check/cross marks.
- Verify manual check-update and automatic update against a hosted signed
  feed and local mirror. Confirm toggling auto-update on does not immediately
  run a check, and an active check/update shows a Pause icon plus Cancel text.
- Verify launch installs the Client when absent, repairs a damaged install,
  and launches normally when already installed; after launch the window hides
  to the tray and can be restored or exited from the tray menu.
- Confirm that `start.bat`, `game/` saves/config/Profile/music/backgrounds,
  and Client-owned account/login behavior remain untouched.
