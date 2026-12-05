# Theme Studio native preview architecture

Status: **Phase 1 (Preview Foundation) implemented. Compile + JVM tests only; NOT verified on a device.**
Phases 2-5 (selection / ComponentRegistry, layout-aware native preview, complex screens + sample data, canvas retirement) are not started.

## Phase 1 design
- `skin/editor/PreviewSession` (pure Java) is the single coordinator. It shows the draft's skin and layout together, in memory only,
  refreshes only the hosted preview screens, and restores on `end()` (idempotent). If skin or layout fails, nothing stays shown.
- `PreviewSession.Backend` has no apply/persist method. The Android implementation is `skin/editor/ui/PreviewBackend`:
  - skin: `KuroSkinManager.previewQuiet(json)` / `endPreviewQuiet()`
  - layout: `LayoutManager.previewLayout(embeddedLayoutOrNull)` / `endPreviewLayout()` (null embedded layout = Telegram's own layout)
- `RealScreenHost.refresh()` rebuilds only the host's private `ActionBarLayout` (`rebuildAllFragmentViews`).
- `PreviewGuard` was removed (replaced one for one).

## The process-global problem (what is and is not solved)
`KuroSkinManager.preview()` is process-global. The old path ran `notifyChanged()`, which calls `rebuildAllFragments(true)` when the
top fragment is a `tw.kurocore.kurogram.*` class (the Studio is one), so every live push could rebuild the Studio itself.
Solved:
- Preview updates no longer run `notifyChanged` / `rebuildAllFragments` / `reloadInterface` / `SkinAware` dispatch.
- Studio chrome (ActionBar via `resourceProvider`, its direct colour reads, accent) is pinned to the APPLIED skin
  (`appliedColorOverride`, `appliedAccent`, `Theme.getColorWithoutSkin`).
- `LayoutManager.preview` is a memory slot; `apply()`/`reset()` clear it; it never touches prefs.
Not solved (inherent to the engine; needs device verification):
- The Theme colour table, static paints and `didSetNewTheme` are global: other live screens refresh their colours while a preview is on
  and restore on end.
- Views not bound to the Studio's provider, popups, toasts, dialogs built without it, and system bars may follow the preview.
- Other fragments under the Studio are not rebuilt, so layout-dependent parts keep the old layout until they rebuild naturally.

## Lifecycle
`end()` runs on: leaving Preview mode, back, Studio exit (`onFragmentDestroy`), cancel, `onPause`, and any failed preview.

## Tests
`Tools/jvm-tests/EditorTests.java` ("preview session"): show/refresh counts, update without end, end restores and is idempotent,
failure paths leave nothing shown, no apply/persist method in Backend, source guards that the preview methods contain no
`prefs()`, `rebuildAllFragments`, `notifyChanged`, `write(`, `SkinNative`, `apply(`.

## Phase 2: native component selection (behind a flag)
Status: implemented, compile + JVM tests only, NOT verified on a device. The old Canvas / Edit / Preview flow is unchanged and stays the fallback.

- Flag: three-dots menu → "Pick parts on the real app (experimental)" (SharedPreferences `native_select`, default off).
- When on and the real app preview is showing (Preview mode, a hosted scene), every tap in the phone is a pick; up/down scrolling still works.
  Sideways swipes are swallowed (they would change the app's tabs) and a long press is treated as a pick, never passed to the app.
- `skin/editor/ComponentRegistry` (pure Java, tested): from the views under the tap (deepest first) to a Catalog component id, with zones
  inside a view (chat row avatar / title / preview / time / badge, story create vs avatar). No match = `screenBackground`.
  It only answers with ids the Catalog already has (a test checks this), so the inspector, Catalog, RuleSet and SkinSpec/LayoutSpec are unchanged.
- `ui/NativeSelectionLayer`: describes the views to the registry, draws the outline above the real screen, never takes a touch, follows the
  anchor view while the list scrolls. After an edit rebuilds the hosted screen it finds the component again by view type
  (so it may outline another row of the same kind), and picking from the left list outlines the first matching view.
- `RealScreenHost.setTapListener` carries the tap; the inspector sheet is allowed in Preview mode only while this flag is on and a screen is hosted.
Known limits: views the registry has no rule for (search field, floating buttons whose class names are not matched, profile header, most
Settings sub-screens) resolve to the screen background or their cell kind; fitting the phone above the sheet still uses the drawn
phone's bounds, not the real view's. Phase 3 (single phone, remove Edit/Preview split) is not started.
