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
