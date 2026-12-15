# True Glass Phase 0.5: RealScreenHost blur capture and preview isolation (spike report)

Branch: `glass-spike` (from `studio-sheet-statusbar`). Base commit `7a759860`, spike commit `f0057c77`. Nothing merged or deployed.
Labels: **VERIFIED**, **PARTIALLY VERIFIED**, **NOT VERIFIED**, **BLOCKED**.

## 0. Bottom line

| Gate | Result |
|---|---|
| Real blur visibly rendered inside `RealScreenHost` on a device | **NOT TESTED**: APK now exists (CI success), but no device test has been performed |
| Preview isolation without changing user settings | **PARTIALLY VERIFIED**: designed, implemented, source-traced. Not run |
| Lifecycle cleanup | **PARTIALLY VERIFIED** by source trace of every exit path. Not run |
| Static fallback when blur is unavailable | **PARTIALLY VERIFIED** (existing engine path traced) |
| Scrolling / rendering regression | **NOT VERIFIED** |

**No runtime test was executed. Nothing here proves blur works inside `RealScreenHost`.** Recommendation: **NO-GO for Phase 1 until the runtime checks in section 9 pass on a device.** Reasons are lack of evidence, not a found failure. Source-level findings so far are favourable.

## 1. Files changed (uncommitted, spike only)

| File | Change |
|---|---|
| `TMessagesProj/src/main/java/org/telegram/utils/glass/GlassEngine.java` | `previewCap` + `setPreviewCap()` + `hasPreviewCap()`; `checkGlassSettings()` ANDs the cap |
| `TMessagesProj/src/main/java/tw/kurocore/kurogram/skin/editor/ui/RealScreenHost.java` | `setGlassCap()`, `clearGlassCap()`, `logGlass()` diagnostics, failure path in the constructor, `onDetachedFromWindow`, `release()` |
| `docs/true-glass-phase-0.5-report.md` | this report |

Not touched: SkinSpec, tokens, catalog, RuleSet, backend, Studio inspector. No caller sets the cap yet, so **behaviour is unchanged by default** (cap is null).
Checks that could run: `sh Tools/jvm-tests/run.sh` = 3428 passed, 0 failed (these do not load Android classes, so they say nothing about the two edited files). A syntax-only `javac` pass found no syntax errors; **full Android compile was not run** (no SDK) and is therefore NOT VERIFIED.

## 2. Hook and integration design

```
effective blur   = LiteMode.isEnabled(FLAG_CHAT_BLUR)   AND (cap == null OR cap.isBlurEnabled)
effective liquid = LiteMode.isEnabled(FLAG_LIQUID_GLASS) AND (cap == null OR cap.isLiquidGlassEnabled)
```
- The cap is **AND-only**: it can switch blur/liquid glass **off**, never on. It cannot bypass the user's setting, and it never writes `LiteMode` or any preference (memory only, static field).
- `setPreviewCap()` re-runs `checkGlassSettings()`, which bumps `glassSettingsGenerationId`; every `GlassEngine.onDraw` and hand-drawn `BlurredBackgroundDrawable.checkGlassSettings` compares that id and updates on the next draw (`GlassEngine.java` ~268-275, `BlurredBackgroundDrawable` `checkGlassSettings`). VERIFIED by reading.
- Owner: `RealScreenHost` sets the cap (`setGlassCap`) and clears it in `release()`, on a failed constructor, and on `onDetachedFromWindow`.

### Findings about the other safety gates (VERIFIED by reading)
The gates are **not centralised**:
- `GlassEngine.checkGlassSettings()` looks only at the `LiteMode` flags. The API check is separate (`SDK_INT >= S` in the capture/source code); device performance class (`SharedConfig.canBlurChat()`) and server flags (`disableBlurInLightTheme/DarkTheme`) are applied in `SharedConfig.chatBlurEnabled()` and `BlurredBackgroundProviderImpl.checkBlurEnabled(account, resources)`, which various screens call themselves.
- Consequence for Phase 1: the new theme glass decision should use one function that ANDs all of: API >= 31, `SharedConfig.chatBlurEnabled()` (LiteMode + performance class), the server flags (`checkBlurEnabled`), and the theme/preview mode. Do not rely on `GlassEngine.getCurrentGlassSettings()` alone: it would show blur on a device that Telegram treats as too weak. PROPOSED.
- Design simplification discovered: because the new keys must never force blur on, **the preview does not need a hook to show blur**; if the user's own gates allow blur, hosted screens already render it. The cap is only needed to **simulate "blur off"** (theme `glass: off`, or fallback inspection) in the preview without touching the user's setting. So the hook is smaller in purpose than Phase 0 assumed.

## 3. RealScreenHost capture findings

| Check (task item) | Finding | Label |
|---|---|---|
| 1 Hosted fragment has a capture root | The host is a plain `ActionBarLayout` (`new ActionBarLayout(activity, false)`, `presentFragment(create(scene))`). The glass root is each fragment's own content view (`BaseFragmentSimpleGlass`/`DialogsActivity`/`MainTabsActivity` create the engine and capture themselves); nothing depends on a window-level root found in code | PARTIALLY VERIFIED |
| 2 Engine registers/tracks drawables | Same code path as the real app; the host does not intercept it | PARTIALLY VERIFIED (not run) |
| 3 Content behind is captured | Capture is a `RenderNode` recorded from the fragment's content view (`GlassCaptureSourceCanvas`, API 31+) | NOT VERIFIED at runtime |
| 4 Blur visible over distinguishable content | needs a device | BLOCKED |
| 5 Scroll/position invalidation | engine flags `FLAG_INVALIDATED_SCROLL/_POSITIONS` exist; not exercised | NOT VERIFIED |
| 6 Rounded clip, tint, border | drawable draws them in one clipped shape; not seen | NOT VERIFIED |
| 7 No self-capture | engine uses reserved bounds/positions to exclude the glass; not exercised | NOT VERIFIED |
| 8 Recursion, flicker, stale nodes | needs a device | BLOCKED |

Risk spotted by reading: **the whole phone is scaled** (`ThemeBuilderActivity` ~1225-1232: `phone.setScaleX/Y(s)`, pivot top-centre, s < 1), so the hosted screen sits under a scaled ancestor, and the Studio draws a native selection layer and status bar over it. `app/utils/glass` computes positions from view geometry without `getLocationOnScreen/InWindow` (grep), which is a good sign for scale, but capture alignment under a scaled parent and the downsample factors are unproven. Must be checked visually.

## 4. Preview isolation findings

- No code path of the spike writes `LiteMode`, `SharedPreferences` or `SkinNative`; the cap is a static in-memory field. VERIFIED (diff).
- The existing preview path already does not apply native flags: `KuroSkinManager` ~168 says glass/blur flags are not previewed, and `SkinNative.snapshot/apply/restore` is used only for applying a theme. VERIFIED.
- Because the engine settings are **static (process-wide)**, a cap is visible to every screen while it is set, not only to the hosted preview (for example the Studio's own screen if it has glass). Acceptable for the spike (cap defaults to null) but a limitation for Phase 3. VERIFIED.
- Diagnostics: every host start/release logs `[GlassSpike] ... effective(...) litemode(...) capActive=... sdk=...` through `FileLog.d`. `litemode` and `effective` are logged separately so before/after values can be compared in logcat. NOT VERIFIED at runtime.

## 5. LiteMode before/after

| Value | Before | After |
|---|---|---|
| `LiteMode.isEnabled(FLAG_CHAT_BLUR)` | not measured | not measured |
| `LiteMode.isEnabled(FLAG_LIQUID_GLASS)` | not measured | not measured |
Status: **BLOCKED**. By construction the spike never writes them; the log lines above are the measurement to read from logcat on a device.

## 6. Lifecycle matrix (source trace; none run)

| Case | What clears the cap / releases resources | Label |
|---|---|---|
| A enter preview | `new RealScreenHost` (Studio `ThemeBuilderActivity` ~2876). Cap not set by default. | PARTIALLY VERIFIED |
| B render glass | existing engine | NOT VERIFIED |
| C scroll behind | existing engine invalidation | NOT VERIFIED |
| D exit normally | `dropReal()` -> `realHost.release()` -> `clearGlassCap()` | PARTIALLY VERIFIED |
| E Back while active | `ThemeBuilderActivity.onFragmentDestroy()` calls `dropReal()` (line 211), which calls `release()`; backup: `onDetachedFromWindow` clears | PARTIALLY VERIFIED |
| F pause/resume Activity | cap is independent of pause; `release()` is not called on pause, so the cap would stay set across pause; harmless today (null) but Phase 3 should re-apply on resume | PARTIALLY VERIFIED |
| G recreate/release hosted fragment | `release()`; `layout.removeAllFragments()` releases the fragments' views and their drawables; stale static references in `GlassEngine` are limited to `previewCap` (a value object) and settings | PARTIALLY VERIFIED |
| H init failure | constructor now `try/catch`: clears the cap, removes fragments, rethrows; the Studio's existing `catch` marks the scene as failed | PARTIALLY VERIFIED |
| Next preview starts clean | cap null after every exit path; no other state added | PARTIALLY VERIFIED |
Not traced: whether `GlassEngine` instances keep references to a released fragment's views (listener `setGlassInvalidationListener`, `ViewPositionState`). Needs a leak check (for example repeated enter/exit with a heap dump or `LeakCanary`-style count): NOT VERIFIED.

## 7. Device and build details

| Item | Value |
|---|---|
| Device / emulator | none available (no `adb`, no SDK, no `/dev/kvm`) |
| Android / API | n/a |
| User's blur preference permits rendering | not measured |
| Device performance class | not measured |
| Server config permits blur | not measured |
| Commit | `f0057c77` on `glass-spike` (base `7a759860`) |
| APK build | **Produced by CI** after the user approved a dedicated branch. Branch `glass-spike`, commit `f0057c77`. Workflow `Kurogram Debug Build` (`kurogram.yml`), run 49292339626, `target=armeabi-v7a`, `variant=release`: **success**. Artifact `Kurogram-armeabi-v7a` (GitHub Actions run page, needs sign-in). Compile check (`Quick check`, run 49292383440): **success**. A successful build is **not** runtime verification. |

## 8. Verified failures and limitations

- No runtime failure observed because no runtime test was run.
- The gates are scattered (section 2); a single combined predicate is required in Phase 1.
- Engine settings are process-wide (static), so a preview cap is not isolated per host.
- Blur radius presets (7 dp / 36 dp) are fixed inside `GlassCaptureSourceCanvas`; unchanged.
- The phone is scaled; capture under a scaled parent is unproven.

## 9. Manual tests still required (on API 33+ device, blur on, performance class average or higher)

1. Install a build of this diff (needs a push of the spike to a branch, or a local build). Open Theme Studio on **Chats** (top panel glass) and **Main tabs** scenes; with colourful content behind (colourful avatars or the story rail), check that the top panel / tabs are blurred, rounded and tinted, and that blur updates while scrolling the chat list inside the phone.
2. Confirm the glass does not blur itself and does not flicker or show stale content after scrolling fast.
3. Read logcat `[GlassSpike]` lines: `litemode` equals `effective` and `capActive=false` for a normal preview.
4. Temporarily call `setGlassCap(false, false)` after the host starts (needs a debug trigger; none is wired), confirm static fallback appears, leave the Studio and confirm `capActive=false` and settings unchanged. Repeat with Back, rotate/recreate, pause/resume, and a forced start failure.
5. Turn Telegram's blur off in Settings > Power saving; confirm the preview shows the static fallback and that the Studio did not turn it back on.
6. Repeat preview enter/exit about 20 times; watch for memory growth and a stable frame time. Try the 36 dp frosted source on a mid-range device.

## 10. Go / No-Go for Phase 1

**NO-GO (insufficient evidence).** Phase 1 changes (schema, validation, backend) would be built on the unproven assumption that hosted screens render and capture glass correctly under a scaled phone view. Run section 9 first. If it passes, Phase 1 can start with these corrections to the Phase 0 plan: (1) a single combined blur-allowed predicate instead of `GlassEngine` settings alone; (2) the preview cap only for simulating off, not for forcing on; (3) re-apply the cap on resume if it is used.

## 11. Addendum: build with the debug trigger (2026-12-15)

Branch `glass-spike`, commit `c363e272` (spike + "Glass cap (spike test)" item in the Studio's menu + the hide/show fix from `studio-sheet-statusbar` `470020e4`).
- Release build (`Kurogram Debug Build` #186, run 49464003407, `armeabi-v7a`): **success**, artifact `Kurogram-13.2.2-7303-armeabi-v7a.apk` (44,396,153 bytes).
- `Quick check` run 49464006671 failed because Maven Central answered **HTTP 429 (Too Many Requests)** while Gradle resolved `kotlin-gradle-plugin` (infrastructure, not code). It was re-run. The release build that compiled the same commit succeeded.
- Still **no runtime result**: all six device checks in section 9 remain NOT TESTED. The cap toggle is in the "⋮" menu, item "Glass cap (spike test)".

