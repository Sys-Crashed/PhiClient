# PhiClient Codex Project Memory

This file is the operational handoff from CodeBuddy to Codex. Read it before changing the
project. It records durable project rules, architecture, user decisions, and the current
work state. For the detailed migration inventory, see
`docs/CODEX_SESSION_MIGRATION_2026-12-12.md`.

## Source Precedence

When information conflicts, use this order:

1. The user's latest explicit instruction.
2. The current source tree and git history.
3. Current project documents under `docs/`, especially the performance plan and reports.
4. This file.
5. Historical CodeBuddy memory and exported conversations.

Historical notes are evidence, not proof that a file or configuration still looks the same.
Inspect the live tree before acting.

## Project Identity

- Product: PhiClient, a custom Minecraft 1.8.9 client.
- Root package: `org.dpdns.syscrashed.phiclient`.
- Official repository: `https://github.com/Sys-Crashed/PhiClient.git`.
- Current source version: `PhiClient.VERSION = "0.2.0"`.
- PhiClient is a standalone tweaker-injected client, not a Forge mod.
- The previous SoarClient v7.1.2 codebase is a historical design/performance reference only.
  Do not restore Soar branding, package names, or deleted Soar code.
- `docs/TECHNICAL_SUMMARY.md` is the frozen Soar architecture reference. Preserve it unless the
  user explicitly asks to change it.

## Current State at Migration

Migrated on 2026-12-12 from a 42-session CodeBuddy export plus the in-workspace and user-level
CodeBuddy memories.

- Project HEAD recovered from CodeBuddy work:
  `ca3c543a2f6a1147fb9d9e3bef457eb889472e20`
  (`perf(phase3): enable entity occlusion culling by default`).
- The migration checkpoint is the local commit titled
  `docs: migrate CodeBuddy project memory to Codex` and contains this file.
- The migration checkpoint was not pushed; verify the live branch state before git work.
- v0.1.0 development is complete; v0.2.0 performance work is in progress.
- Phase 0, Phase 1, and the implemented Phase 2 checkpoints are complete.
- Phase 3 checkpoints 0-4 are implemented.
- `entityOcclusionCulling` is on by default.
- Particle 60 Hz limiting, VisGraph depth limiting, and chunk-update delay remain available but
  default to `false`.
- The performance probe is passive and default-off. Do not restore automation that drives the
  game.
- The real-workload conclusion for Phase 3 is still pending. The last user decision point was:
  either run targeted movement/particle A/B tests, or close Phase 3 with the three unproven
  switches left off.
- The Phase 2 GUI measurement still needs a real 3 x 60-second validation in the release client.
- README and ChangeLog still contain v0.1.0 marketing/history text. The user explicitly decided
  not to update README until v0.2.0 development is complete.
- No v0.2.0 release should be assumed complete just because `PhiClient.VERSION` is `0.2.0`.

Read these before resuming performance work:

- `docs/0.2.0 性能优化长期计划.md`
- `docs/perf/phase0-baseline-2026-12-07.md`
- `docs/perf/phase1-result-2026-12-07.md`
- `docs/perf/phase2-gui-baseline-2026-12-07.md`
- `docs/perf/phase2-gui-result-2026-12-07.md`
- `docs/perf/phase3-result-2026-12-07.md`

## Mandatory Engineering Rules

### Build and checkpoints

- Use Java 8. The project uses Gradle 4.7, ForgeGradle 2.1, and Mixin 0.7.11; do not upgrade them.
- For implementation work, inspect `git status` first. The worktree may contain changes from
  another session; preserve unrelated edits.
- Run the baseline compile before a code change:
  `.\gradlew.bat build --offline --console=plain`.
- Commit each independently reversible implementation checkpoint immediately, unless the user
  says not to commit. Never accumulate a day of uncommitted changes.
- If UI geometry changes, run the `LayoutCheck` workflow described in the performance/title docs.
- Fetch through the configured mirror and push to GitHub according to the live git config.
  The user abandoned SSH; do not recreate it.
- Re-check remotes, credentials, and identity before git operations. Do not trust historical
  proxy or URL snapshots.
- Do not force-push. If the remote advanced, fetch and rebase.
- Never delete `.git/info/exclude`, the system gitconfig, `.codebuddy/`, or the user's session
  export. `.codebuddy/` is historical project evidence.

### Language and code style

- User-visible text must use `PhiI18n.get(key)` or `PhiI18n.tr(key, args...)`.
- Add or change player-visible text in all three language files:
  `en_US.lang`, `zh_CN.lang`, and `ja_JP.lang`. Keep their key sets identical.
- Command-line output and log strings must be English.
- Source comments and Javadocs must be English.
- Every source file has a package/class-level explanatory Javadoc. New files should follow it.
- Use camelCase fields, UPPER_SNAKE_CASE constants, and no Hungarian notation.
- Read and imitate the existing implementation before adding a new utility, dependency, or
  abstraction.

### Scope and reversibility

- Prefer behavior-preserving, low-blast-radius changes.
- Do not perform broad UI or architecture rewrites unless the user explicitly asks.
- The Module and HUD pages are currently unavailable/Coming Soon. Do not resurrect the old
  placeholder module system as part of an unrelated task.
- Preserve existing startup order. OptiFine transformation must be registered before Mixin;
  LWJGL bridging/native setup must happen before NanoVG classes load; `PhiI18n.init()` must run
  before the first GUI frame; NanoVG context creation stays lazy.

## Architecture Snapshot

- Entry: `PhiTweaker` ->
  `MixinMinecraft#startGame` -> `PhiClient#start`.
- Event bus: `management/event`, with `@EventTarget` priority dispatch. Phase 2 uses cached
  `MethodHandle` dispatch with a `Method.invoke` fallback.
- Services/lifecycle: `PhiLifecycle` and the service locator in `PhiClient`.
- UI shell: `GuiPhiHub` plus `PhiCategory` pages and `gui/component` controls.
- NanoVG facade: `NanoVGManager` delegates to lifecycle, state, shape, and text collaborators.
- Music domain: `management/music`; UI consumes manager state.
- Platform adapters: `platform` and `compat`.
- Shared paths/IO/constants: `utils/PhiPaths`, `utils/IoUtils`,
  `utils/PhiConstants`.
- i18n: `i18n/LanguageTable`, `i18n/LanguageValidator`, and `i18n/PhiI18n`.
- Performance:
  `management/perf/PhiPerfProbe`, `management/settings/PhiPerformanceConfig`,
  `MixinMinecraftPerformance`, `MixinGuiPhiHub`, and the Phase 3 world hooks.

## UI and Rendering Constraints

- Current major surfaces use rounded 75/105-degree skew parallelograms, implemented as a skew
  transform plus rounded rectangle. The old "globally no rounded corners" rule is obsolete.
- Use `PhiSkew.contains` for skew-shaped hit testing. Axis-aligned exceptions use bbox hit
  testing: square avatars, music transport controls, cover art, progress bars, and volume
  sliders.
- Use one content rectangle per card or panel. Derive it with
  `PhiSkew.contentLeft/contentRight` and position child elements from that rectangle.
- Do not compute each child from a different sloped coordinate. That was a real alignment bug.
- Sloped list scrolling must follow the sloped anchor. A column must not drift horizontally
  while scrolling.
- Text truncation for static labels uses the shared fitting/limit helpers. Single-line editable
  input is the exception: use `gui/util/TextInputState`, show the real caret, support editing and
  click positioning, and horizontally scroll the visible window. Never ellipsize edit content.
- Inline error text uses `message + " !"`; do not prefix the exclamation mark.
- Hover feedback uses `PhiSheen` and the established hover timings. Circular ripple feedback was
  removed and must not be restored.
- The title screen is a separate finalized visual system. Read
  `docs/PhiClient 标题界面设计.md` before changing it.

### NanoVG traps

- Text y coordinates are top edges, not baselines. Center with
  `y = rowTop + (rowHeight - fontSize) / 2`.
- New glyphs upload to the atlas after the first text pass. Keep the double-draw path in
  `NvgTextRenderer`; do not "optimize" it away.
- Preserve GL program/active-texture restoration in `NvgContextLifecycle`.
- The bundled NanoVG/LWJGL bindings are customized. Confirm signatures with `javap`; do not copy
  standard LWJGL3/NanoVG C signatures blindly.
- Reuse long-lived NanoVG paint objects. The historical double-free caused native heap
  corruption.
- NanoVG scissors are axis-aligned after transforms. Geometry must keep content inside the
  intended shape; clipping is only a guard.

## User-Facing Behavior

- `Right-Shift` opens or closes the in-world PhiHub.
- The custom title screen replaces the vanilla main menu.
- First launch requires creating an offline account. There is no default `PhiClient User`.
- Offline account data is persisted under `<gameDir>/PhiClient/accounts.properties`.
- Online/Microsoft account login is future work; do not claim it exists.
- Background selection supports a built-in image and imported local images, with the finalized
  title-screen picker behavior.
- The title screen is localized but intentionally has no language selector there. Language is
  chosen from Settings.
- Music supports import, library views, favorites, playlists, playback modes, seek, volume, and
  continued playback while the Hub is closed. Playback stops when returning to the main menu or
  exiting the game.
- The audio pipeline prefers external FFmpeg when present, falls back to Java native Clip
  formats, and includes a pure-Java JOrbis OGG fallback. Do not gate OGG playback solely on
  FFmpeg availability.
- Modules and HUD editor remain Coming Soon unless the user explicitly starts that feature.

## Performance Work

- The objective of 0.2.0 is lower frame cost and better stability, not a fabricated FPS headline.
- Use same-pose `world.avgMs` and frame p95 for comparing world-side changes.
- The historical `573.1 FPS` Phase 1 result was measured looking at the sky with very few
  entities. It is valid only for the Phase 1 VBO A/B and must not be treated as the general FPS
  baseline.
- Acceptance threshold for a Phase 3 optimization is a 3 x 60-second median improvement of at
  least 10% in world ms or p95, with 1% low degradation no worse than 10%, and no visual or
  responsiveness regression.
- Entity occlusion culling passed and is default-on. The other three Phase 3 switches did not
  receive a valid workload-specific win and are default-off.
- The probe may only observe. It must never load the world, open/close screens, reposition the
  player, lock time, override caps, or exit the game.
- After measurement, remove the release instance's `perf.properties` and rebuild/refresh the
  release jar. Do not leave test configuration beside the game.
- Phase 2 explicitly excludes GuiPhiHub frame merging, toast frame merging, and blur-count
  reduction. Leave those orchestration paths unchanged.

## Git and Environment Notes

- Current fetch URL uses a gh-proxy mirror; push uses real GitHub. Re-check this rather than
  relying on the snapshot.
- Git identity observed at migration:
  `Sys-Crashed <Sys-Crashed@users.noreply.github.com>`.
- SSH is intentionally unused.
- `docs/` is gitignored but intentionally retained locally. Code and migration-relevant ignored
  docs may not appear in remote history.
- `.codebuddy/` is a preserved historical reference and is excluded from git. Do not modify it
  during normal work.
- The project has Windows file-lock and safe-delete pitfalls. Before retrying a delete, stop
  Gradle/Java processes and ask the user when deletion is not explicitly requested.
- The PATH `java` may be newer than Java 8; always honor `gradle.properties` and the launcher's
  Java 8 validation.

## Historical Workflow

CodeBuddy used a four-role workflow:

- planning/decisions: Hy4;
- low-level logic: DeepSeek v4 Pro;
- UI layout: MiniMax;
- interaction motion: K3.1 Pro.

Treat this as historical context, not as a requirement to assign models in Codex. Codex should
carry out the user's current request directly unless they explicitly ask for model-role
delegation.

## Resume Checklist

1. Read the user's current request and check for a newer explicit decision.
2. Run `git status --short --branch`.
3. Read the relevant current docs, not just this summary.
4. Establish a baseline compile before implementation.
5. Keep changes within the requested phase/board.
6. Verify i18n, geometry, Mixin/refmap, and release behavior as applicable.
7. Create a clear checkpoint commit for implementation work.
8. Update this file when a durable project state or user decision changes.

