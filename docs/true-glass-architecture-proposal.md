# True Glass: architecture audit and proposal (Phase 0, research only)

Branch audited: `studio-sheet-statusbar` (app) and `sheet-statusbar-tokens` (backend). No source file was changed to write this.
Verification level: **source reading only**. Nothing was built, run or tested on an emulator or device for this document.

Labels: **VERIFIED** (read in code, file named), **PARTIALLY VERIFIED** (part traced), **NOT VERIFIED**, **PROPOSED** (a design choice, not a fact).
Paths: `app/` = `TMessagesProj/src/main/java/org/telegram/`, `kuro/` = `TMessagesProj/src/main/java/tw/kurocore/kurogram/`.

---
## 1. Executive summary

1. **Telegram's own glass engine already does real blur.** It blurs the content behind a surface with an Android `RenderEffect` (API 31+), clips it to a rounded shape, lays a tint over it and draws a stroke and shadow. It is used today by the chat-list top panel, the floating main tabs, chat panels and menus, and many action bars (VERIFIED, section 3). We do not need to write a blur renderer; we need to **drive the existing one from the theme**.
2. **Today the theme can only switch it, not shape it.** `effects.blur` / `effects.glass` flip two user-level LiteMode flags (`kuro/skin/SkinNative.java`). Tint alpha (0.85 / 0.76), stroke colours, shadow and blur radius (7 dp "glass", 36 dp "frosted") are hard-coded in `BlurredBackgroundProviderImpl` and `GlassCaptureSourceCanvas` (VERIFIED).
3. **Recommended model (PROPOSED):** per surface, three optional keys: a mode (`off / clear / frosted`), a tint colour (its alpha is the tint opacity) and a border colour (its alpha is the border opacity). Radius reuses existing radius tokens; no duplicate colour source. Additive `schemaMinor 2`, old themes unchanged, old clients ignore the keys.
4. **Recommended first target:** the floating bottom tabs (`MainTabsActivity`, provider `mainTabs`), then the top panel. Both are already glass in production, so Phase 2 is "make their tint/stroke/strength theme-driven", the lowest-risk first implementation.
5. **Biggest risks:** (a) Studio preview must show blur without touching the user's global setting, which needs one small hook in Telegram's `GlassEngine` (static settings today); (b) blur only exists on API 31+ and is switched off by the user's setting, low-end default, or a server config flag, so a good static fallback is mandatory; (c) glass inside `RealScreenHost` is NOT VERIFIED and needs a spike.
6. Existing `SkinSpec.SOLID` stays exactly as it is. Glass is a separate rendering path and its fallback colour is the same value SOLID would have produced.

---
## 2. Verified current rendering architecture

| Fact | Evidence | Status |
|---|---|---|
| Skin colours become Theme-key overrides (`SkinSpec.keyOverrides`, built once); non-colour tokens are read by `SkinTokens` / `KuroUi` | `kuro/skin/SkinSpec.java`, `KuroSkinManager.colorOverride` | VERIFIED |
| `SOLID` = background, surface, surfaceElevated, card, appBar, input, dialog, navBackground. For these, `put()` calls `solid()`, which composites the colour onto `backdrop()` (the skin's opaque background, else black for light text / white for dark text) | `SkinSpec.java` ~250-285 | VERIFIED |
| `appBar` also feeds `Theme.key_glass_targetMainTopPanel` (so the top panel's glass target colour already comes from the theme, flattened) | `SkinSpec.java` line ~181 | VERIFIED |
| `key_glass_targetMainTabs` is **not** set by any skin token | grep of `SkinSpec.java` | VERIFIED (absent) |
| `effects.blur` / `effects.glass` set `LiteMode.FLAG_CHAT_BLUR` / `FLAG_LIQUID_GLASS` through `SkinNative` with snapshot/restore of the user's original value | `kuro/skin/SkinNative.java` (header comment, `apply`, `restore`, `snapshot`) | VERIFIED |
| Skin **preview does not apply** native settings: "glass/blur flags are not previewed" | `kuro/skin/KuroSkinManager.java` ~168 | VERIFIED |
| Studio preview = real production screens hosted by `RealScreenHost`, drawn `BuilderPreviewView` only as fallback | `kuro/skin/editor/ui/` | VERIFIED (earlier audit) |
| minSdk 23, targetSdk 36, compileSdk 37 | root `build.gradle` lines 14, 31, 32 | VERIFIED |

---
## 3. Existing blur infrastructure analysis

### 3.1 Components (all VERIFIED unless noted)

| Class | Role |
|---|---|
| `app/utils/glass/GlassEngine.java` | Per-screen coordinator. Registers glass drawables with their views (`registerDrawable`), tracks positions/scroll, invalidates on scroll, theme change and LiteMode change. Static `getCurrentGlassSettings()` reads `LiteMode.FLAG_CHAT_BLUR` and `FLAG_LIQUID_GLASS` (lines ~598-627). |
| `app/utils/glass/GlassSettings.java` | Immutable `(isBlurEnabled, isLiquidGlassEnabled)`. |
| `app/utils/glass/GlassDrawable.java` | Base drawable. Holds its own `GlassSettings` (default from the static getter) with `setGlassSettings(...)`, alpha, source offset. |
| `app/utils/glass/GlassCaptureSourceCanvas.java` | Captures the screen content behind the glass into a `RenderNode`, applies `RenderEffect.createBlurEffect`. Radii: **7 dp** (`glassRadius`) and **36 dp** (`frostedGlassRadius`), both divided by a downsample factor. `@RequiresApi(S)`. |
| `app/utils/glass/source/GlassSource*.java` | Source of the pixels behind: `RenderNode` (live), `Bitmap`, `Color` (static), `Crossfade`, `Empty`. |
| `app/utils/glass/BaseFragmentSimpleGlass.java` | Helper that wires a fragment's content, engine and capture for "simple" screens; capture only when `SDK_INT >= S` and blur enabled. |
| `app/ui/Components/blur3/drawable/BlurredBackgroundDrawable.java` (1351 lines) | The surface drawable. `pickSource()`: blur off -> `staticSource`; else liquid glass (API 33+) -> `glassSource`, otherwise `frostedSource`. |
| `app/ui/Components/blur3/drawable/color/BlurredBackgroundColorProvider.java` | The tint/stroke/shadow interface: `getBackgroundColor`, `getStrokeColorTop/Bottom`, `getShadowColor`, outline colour/width, shadow radius/offset override. |
| `app/ui/Components/blur3/drawable/color/BlurredBackgroundProviderBuilder.java` | Builder with separate light/dark values (`setBackgroundColor`, `setStrokeColorTop/Bottom`, `setShadowColor`, `setShadowLayer`, `setStrokeWidth`). |
| `app/ui/Components/blur3/drawable/color/impl/BlurredBackgroundProviderImpl.java` | Named presets: `mainTabs`, `topPanel`, `simpleActionBar`, `frostedSheet`, `messageMenuBackground`, `inputFieldShareAlert`, etc. Tint = `solveSrcColor(windowBackgroundWhite, key_glass_target*, alpha)`: the tint colour that, over the backdrop, yields the target colour. |
| `app/ui/Components/blur3/BlurredBackgroundDrawableViewFactory.java` | Creates drawables for views, links them to the engine and a position watcher. |
| `app/ui/Components/blur3/DownscaleScrollableNoiseSuppressor.java` | Reduces shimmer while scrolling, API 31+. |

### 3.2 Per-question answers

| Question | Answer |
|---|---|
| What does it actually blur? | The real rendered content behind the surface (captured through `IBlur3Capture` from the screen's content view into a `RenderNode`, then blurred with `RenderEffect`). Not a snapshot of a static colour. VERIFIED |
| Can it blur behind an arbitrary component? | Yes if the host screen sets up a `GlassEngine` + capture root and the component's view registers a drawable with the factory. Surfaces that were not built that way (settings group cards, chat-list rows, `AlertDialog`) have no glass drawable today. VERIFIED for the mechanism, NOT VERIFIED per component |
| Dynamic content underneath? | Yes: scroll, positions and theme invalidation are tracked by `GlassEngine` flags (`FLAG_INVALIDATED_SCROLL`, `_POSITIONS`, `_THEMED`, `_LITE_MODE`). VERIFIED |
| Rounded clipping? | Yes, the drawable clips blur, tint, stroke and shadow with its own radius/outset (`setOutset`, nine-patch helpers). PARTIALLY VERIFIED (not traced line by line) |
| Tint and alpha overlays? | Yes: provider background colour (with alpha) over the blurred source; stroke top/bottom gradients; shadow. VERIFIED |
| Independent per component? | Yes in structure (one provider per drawable). Blur **radius is not per drawable**: it is fixed per source (7 dp / 36 dp) inside `GlassCaptureSourceCanvas`. A continuous per-component radius would need a change there. VERIFIED |
| Works inside `RealScreenHost`? | NOT VERIFIED. The hosted fragments run their own engine code; whether capture works inside the Studio's container view must be tested (spike). |
| Preview without changing global settings? | **No today.** `GlassEngine.getCurrentGlassSettings()` is static and reads the user's LiteMode. Each `GlassDrawable` can be given its own `GlassSettings` (`setGlassSettings`), but the engine re-applies the global one on invalidation. A small hook is required (section 7). VERIFIED (limitation) |
| API / device constraints? | RenderEffect blur: `@RequiresApi(S)` = **API 31+** (`GlassCaptureSourceCanvas`, `GlassSourceRenderNode.setBlur`). Liquid glass: `SDK_INT >= 33` (`BlurredBackgroundDrawable.isLiquidGlassEffectEnabled`). Below that, `pickSource()` returns the static source (a colour). Also gated by `LiteMode` (low-performance devices default to a preset without blur: `LiteMode.loadPreference` uses PRESET_LOW/MEDIUM/HIGH by `SharedConfig.getDevicePerformanceClass()`), and by server config `disableBlurInLightTheme` / `disableBlurInDarkTheme` (`BlurredBackgroundProviderImpl.checkBlurEnabled`). VERIFIED |

### 3.3 Where glass exists in production today (VERIFIED by provider usage count)

`DialogsActivity` (topPanel, inputFieldDialogActivity), `MainTabsActivity` (mainTabs), `ChatActivity` (topPanelChatActivity x5, messageMenuBackground, topPanelChatActivitySearchListBg), `ProfileActivity` (simpleActionBar), `BaseFragmentSimpleGlass` screens (simpleActionBar: Gifts, Calendar, Location, Stars, TON ...), `ShareAlert` / `ChatAttachAlert` input fields, message/scrim menus (`PollItemMenu`, `TodoItemMenu`, `ContentPreviewViewer`, `ScrimOptions`), `SharedMediaLayout`, `TopicsFragment`.
Not glass today: chat-list rows, settings group cards, ordinary dialogs, profile info cards. The chat input panel (`ChatActivityEnterView`) was not traced: NOT VERIFIED.

### 3.4 Approach comparison

| Approach | Verdict |
|---|---|
| **A. Reuse Telegram's `BlurredBackgroundDrawable` + `GlassEngine`** | Recommended. Real blur, rounded, tinted, scroll-aware, already tuned for performance. Constraints: API 31+, radius fixed to two presets, needs a host engine. |
| B. Own `RenderEffect` view (a custom `View` that renders what is below it) | Duplicates capture, position tracking, lifecycle and scroll handling that Telegram already has. Rejected (parallel engine). |
| C. `Window.setBackgroundBlurRadius` / `setBlurBehindRadius` | Blurs behind a *window* (dialogs only), needs API 31+ and device support flag (`isCrossWindowBlurEnabled`). Not usable for in-screen surfaces. NOT VERIFIED in this codebase. Rejected for the main path. |
| D. Software blur (stack blur on a bitmap) for API < 31 | The static fallback is a colour; a bitmap blur fallback would be a new subsystem with real CPU/memory cost. Not recommended initially. |
| E. Alpha tint only | Already possible; not "true glass". Kept as the fallback. |

---
## 4. Recommended glass schema (PROPOSED)

### 4.1 Conventions found (VERIFIED)
Flat dotted paths with `path|kind` rules in `SkinSpec` (and mirrored in backend `RULES_V2*`, manifest, catalog); kinds `col` (`#RRGGBB` or `#RRGGBBAA`), `argb`, `bool`, `int:lo:hi`, `float`, `enum`; additive keys go into a new schema minor, validated only when present, with an `IMPLEMENTED_MINORn` list; old clients ignore them (`SkinSpec.java` ~32-36, 333-340, 389).

### 4.2 Options

| Option | For | Against |
|---|---|---|
| **A. Extend component properties** (`components.<surface>.glass*`) | Fits the catalog/Studio exactly; per-component independence; each key is one inspector control; no indirection | Repeats three keys per surface |
| B. Reusable preset block `tokens.glass.<name>` referenced by components | Consistent look in one place | New reference/indirection concept the catalog and Studio do not have; inheritance and Night rules become harder |
| C. Hybrid: A plus optional global defaults `tokens.glass.*` | Less repetition later | More surface area; decide after Phase 2 |

**Recommendation: A for Phase 1.** Revisit C only if the second and third components show real duplication.

### 4.3 Minimum keys per surface (first set)

| Key (example for tabs) | Kind | Meaning | Default when absent |
|---|---|---|---|
| `components.bottomNavigation.glass` | `enum:off,clear,frosted` | `off` = today's behaviour. `clear` -> Telegram's 7 dp source, `frosted` -> its 36 dp source | `off` |
| `components.bottomNavigation.glassTint` | `col` | Tint colour; **its alpha is the tint opacity** (no separate opacity key) | surface colour as today |
| `components.bottomNavigation.glassBorder` | `col` | Border colour; **its alpha is the border opacity** (replaces the stroke gradient colours) | Telegram's stroke |

Not added (to avoid redundancy): blur radius (two presets cover it; a continuous radius is a later, core-touching change), corner radius (reuse existing `*RadiusDp` tokens), shadow (keep Telegram's, or one later `glassShadow` toggle), border width (Telegram's 0.4 dp; optional later).
Day/Night: normal rule. Every key may appear in `night`; absent night value inherits Day; a theme without `night` does not recolour Telegram's night mode (`SkinSpec.forMode`). VERIFIED mechanism.
Color rule to document: `glassTint` / `glassBorder` use the `col` format `#RRGGBBAA` (alpha last), not the `argb` order.

### 4.4 Versioning
New keys are `schemaMinor 2`, additive. Old clients: unknown optional keys are ignored; `min_app_version` need not be raised (same policy as minor 1). New client + old theme: no glass keys, therefore `off`, identical rendering. Backend: new list `RULES_V2_MINOR2`, validated only when present.

---
## 5. Production component integration map

| Component | Production class | Current drawing | Glass integration point | Complexity | Risks | Status |
|---|---|---|---|---|---|---|
| Floating bottom tabs | `ui/MainTabsActivity` + `BlurredBackgroundProviderImpl.mainTabs` | already a glass drawable (provider tint 0.85 / 0.76, hard-coded strokes) | make `mainTabs` read skin values (tint, border, mode) via `SkinSpec` | **Low** | `key_glass_targetMainTabs` not skin-driven; `flat` style (`bottomTabs.style flat`) has no glass | VERIFIED (provider), PROPOSED (change) |
| App bar / top panel (chats) | `DialogsActivity` + `topPanel` provider | glass drawable; target from `appBar` token | same as above for `topPanel` | Low | many other screens use `simpleActionBar`/`topPanelChatActivity`: decide scope | VERIFIED |
| Chats list surfaces (rows, background) | `DialogsActivity` list | opaque theme colours | rows are not glass drawables; list is the *source* behind glass, not a glass surface | High | do not glassify rows initially | not supported today |
| Main app background | window/activity background | opaque `windowBackgroundGray` | none for blur: it is what glass blurs. Blur needs something visible behind (gradient/wallpaper); see 10 | n/a | with a flat colour behind, blur is invisible | VERIFIED |
| Cards, grouped settings | `TextCell` / group drawables in `Theme` | opaque, `SOLID` colour | no glass drawable; new draw path per cell group | High | list-heavy, scrolling cost | not supported today |
| Search / input fields (chat list) | `DialogsActivity` search | `inputFieldDialogActivity` provider is glass | tint/border from skin | Medium | NOT traced in detail | PARTIALLY VERIFIED |
| Conversation input panel | `ChatActivityEnterView` | not traced | unknown | Unknown | | NOT VERIFIED |
| Dialogs and popups | `AlertDialog`, menus | menus use `messageMenuBackground` / `scrimMenuBackground` (glass); `AlertDialog` opaque | menu providers are skinnable like tabs | Medium | window-level blur not used | PARTIALLY VERIFIED |
| Profile header/cards | `ProfileActivity` | `simpleActionBar` glass for bar; cards opaque | bar only | Medium | | PARTIALLY VERIFIED |

**Recommended initial set: bottom tabs and chats top panel only.** They are already glass; this keeps Phase 2 to configuration, not new rendering.

---
## 6. Recommended rendering architecture (PROPOSED)

1. **No new renderer.** `BlurredBackgroundProviderImpl.mainTabs/topPanel` read a small `GlassStyle` from the active skin (`KuroUi.t()`, like `SkinTokens`) when present; otherwise they return today's values. Add a skin-aware provider factory, do not edit the hard-coded numbers.
2. **Source choice.** `clear` -> the engine's existing 7 dp source, `frosted` -> its 36 dp source (the drawable already has both: `glassSource`/`frostedSource`; map `pickSource()` accordingly).
3. **Tint over blur.** The provider's `getBackgroundColor` returns the skin tint (alpha preserved). Telegram's order is blur first, then tint, then stroke and shadow, inside one clipped shape: clipping consistency, no self-blur and no recursive capture are already handled by the engine (the glass is excluded from its own capture via reserved/positions logic). PARTIALLY VERIFIED; do not rewrite it.
4. **Coexistence with `SkinSpec.SOLID` (explicit):**
   - SOLID colour handling is unchanged. Existing themes: identical output.
   - A glass-enabled surface does not read its colour from the SOLID-flattened Theme key for its background. It reads `glassTint`.
   - **Fallback = the colour SOLID would have produced:** composite `glassTint` over `SkinSpec.backdrop()` (same function as `solid()`), and use that as the static source colour whenever blur is unavailable. So the surface looks the same family of colour with or without blur.
   - Nothing else (`surface`, `card`, `dialog`...) changes meaning.
5. **Avoid double compositing.** Do not also apply `solveSrcColor` to a tint the user typed. Telegram's `solveSrcColor` exists to make "target over backdrop" equal a wanted colour; theme authors should supply the *tint itself*. Keep the two modes separate; document it.
6. **Gating (never override user safety).** Real blur only when: API >= 31, user's `FLAG_CHAT_BLUR` on, server blur flags allow, and the theme asks for glass. Otherwise static tint. The theme must **not** force the user's setting on (a change from today's `effects.blur`, which does); keep `effects.blur` behaviour as is for old themes.
7. **Lifecycle.** The existing engine and drawables own all resources (render nodes). Reuse their attach/detach; add nothing global.

---
## 7. Theme Studio integration design (PROPOSED)

- Keep one phone and the existing inspector. Add the three keys as catalog entries on the component (`bottomTabs`, `appBar`) in a "Glass" category; `kind` mapping: enum -> chips, `col` -> the current colour dialog (hex accepts 8 digits already; alpha slider shown for `argb` only, so add the slider for `glassTint` / `glassBorder`, or mark them `argb` kind).
- Preview must go through `RealScreenHost`; the drawn `BuilderPreviewView` cannot claim real blur. If blur cannot run (API < 31, hosting limit), the inspector shows "Blur not available here, tint only" and the preview shows the static fallback.
- **Preview without changing global settings (PROPOSED core hook):** give `GlassEngine` an optional static override, e.g. `GlassEngine.setPreviewSettingsOverride(GlassSettings)` returned by `getCurrentGlassSettings()` while a preview session is open, cleared in `PreviewSession` cleanup. This touches `app/utils/glass/GlassEngine.java` (Telegram core) and needs approval; it replaces any temptation to flip `LiteMode`. Alternative without touching core: ask the user to turn blur on (not acceptable for a preview).
- Cleanup: tie the override to the `PreviewSession` lifecycle (always cleared in `release()`).
- Not selectable/previewable today: effects flags (`previewed=false`), and anything needing a surface that is not a glass drawable (cards, settings groups). The native selection layer (`NativeSelectionLayer`) must be taught the glass surfaces: NOT VERIFIED how its hit regions map to the tabs.

---
## 8. Performance and compatibility

| Topic | Finding / proposal |
|---|---|
| Low-end devices | Telegram already defaults blur off on low performance class (`LiteMode.loadPreference`). The theme respects it (never forces it on). |
| API | Blur 31+, liquid glass 33+, below: static tint. minSdk 23 stays valid. |
| Radius | Two presets only (7 dp, 36 dp). Proposed cap: 36 dp; no continuous radius in Phase 1-3. |
| Recompute | Handled by the engine's generation ids and downsampling (`GlassCaptureSourceCanvas.setDownsamples`, `DownscaleScrollableNoiseSuppressor`). Theme changes should trigger `FLAG_INVALIDATED_THEMED`, nothing new. |
| Lists and scrolling | Glass surfaces sit above lists; the engine tracks scroll offsets. Do not make list rows glass in the initial scope. |
| Lifecycle | Activity pause/resume, fragment transitions, surface recreation: existing engine code; the preview hook must be exercised against `RealScreenHost` entry/exit (NOT VERIFIED). |
| Reduced effects without corrupting the theme | Glass keys stay in the theme; the renderer just chooses the static source. Power saving / user toggle changes rendering only. |
| Measurements | None exist. Needs device testing (GPU cost of 36 dp frosted on mid-range devices): NOT VERIFIED. |

---
## 9. Android and backend change inventory (for later phases)

| Location | Change |
|---|---|
| `kuro/skin/SkinSpec.java` | `RULES_V2_MINOR2` list, `IMPLEMENTED_MINOR2`, `SCHEMA_MINOR = 2`, glass accessor (value + night merge) |
| `kuro/skin/SkinTokens.java` / `KuroUi` | read glass values for providers |
| `app/ui/Components/blur3/drawable/color/impl/BlurredBackgroundProviderImpl.java` | skin-aware variants of `mainTabs`, `topPanel` (small edit in Telegram core) |
| `app/utils/glass/GlassEngine.java` | preview settings override (small core edit, needs approval) |
| `kuro/skin/editor/` | `Catalog` entries (generator `Tools/gen_catalog.py`), `StudioModel` category, colour dialog alpha, `RealScreenHost`/`PreviewSession` cleanup, `NativeSelectionLayer` |
| `docs/skin-rules.manifest.json`, `skin-rules.released.json`, `skin-rules.vectors.json`, `skin-editor.catalog.json`, coverage `.json/.md`, `Tools/check_rules.py`, `Tools/check_catalog.py` | regenerate and gate |
| Backend `app/schemas/theme.py` | `RULES_V2_MINOR2`, `IMPLEMENTED_MINOR2`, `ENGINE_LEVEL` stays 1, validation in `_validate_skin_v2` |
| Backend `app/schemas/skin_rules.manifest.json`, `atlas/themes_versions.validator.json`, `scripts/atlas_validator.py`, tests | update, then deploy (user's decision) |
| Import/export/publish | no separate format: the glass keys travel inside the theme JSON through `ThemePublisher`; 64 KB limit unaffected |

---
## 10. Risks and unresolved questions

1. Does the glass capture work for a fragment hosted inside `RealScreenHost`? (NOT VERIFIED; spike first.)
2. A blur is only visible if there is something to blur: with a flat background the glass looks like a plain tint. Messenger-style needs a gradient or wallpaper behind the UI; `assets.wallpaper` is unsupported and `tokens.gradient.*` render sites are NOT VERIFIED. Possibly a separate follow-up.
3. `effects.blur` today forces the user's setting; the new keys should not. Decide whether `glass` != off implies requesting blur (recommended: no).
4. Server flags (`disableBlurInLightTheme/DarkTheme`) can turn blur off remotely: acceptable, but the Studio should say so.
5. Radius presets vs continuous radius (requires core edits in `GlassCaptureSourceCanvas`).
6. Core edits (`GlassEngine`, provider) increase merge cost with upstream Telegram changes.
7. `flat` bottom tabs style has no glass: define the interaction (`glass` ignored when `style = flat`).
8. Contrast checks: tint alpha makes contrast depend on the backdrop; the Studio's contrast warning compares against an opaque colour only.
9. No device performance data.
10. Input panel and `AlertDialog` glass paths not traced.

---
## 11. Phased implementation plan (refinement of the proposed sequence)

| Phase | Scope | Gate |
|---|---|---|
| 0 | This document | review |
| **0.5 (new)** | Spike, no schema: prove blur renders inside `RealScreenHost` and a preview-only settings override works, on one emulator/device (API 33+) | device result, not tests |
| 1 | Schema minor 2: keys for tabs and top panel, defaults, validation (app + backend), catalog/rules gates, JVM tests; no rendering change | tests + gates |
| 2 | Skin-aware `mainTabs` provider (one component), static fallback | compile + device |
| 3 | `topPanel`, Studio inspector controls, preview override wired to `PreviewSession` | device |
| 4 | Further surfaces one by one (menus, input fields, profile bar) | per screen |
| 5 | Performance, lifecycle, low-end testing, backend deploy, rollout | device matrix |

Nothing from Phase 1 on starts without explicit approval.

---
## 12. Do not change

- Meaning of any existing token; `SkinSpec.SOLID` and `solid()` behaviour.
- Existing theme files (no required new keys; all new keys optional and additive).
- `SkinSpec` / `LayoutSpec` / `Catalog` / `RuleSet` as the single source of truth (no parallel catalog or engine).
- `RealScreenHost` as the primary preview surface; `BuilderPreviewView` stays fallback only.
- The user's global LiteMode settings (preview and apply must not flip them for the new feature).
- Telegram's glass internals (`GlassCaptureSourceCanvas`, `BlurredBackgroundDrawable`) beyond the two small hooks listed, and only after approval.
- Backend `ENGINE_LEVEL` and `min_app_version` policy for additive keys.
- The `main` branch, deployments, and the published backend.
