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

## Phase 3: single phone (the Edit / Preview split is gone)
Status: implemented, compile + JVM tests only, NOT verified on a device.
- The phone shows the app's own screen (RealScreenHost) for every scene `RealScreenHost.supports` hosts, and taps on it pick components
  (Phase 2 registry/overlay, now always on). The inspector sheet, the left list, the screen strip and the bottom bar stay outside the phone.
- The Preview and Edit buttons, the "Real app preview" pill and the "Real app preview" menu item are removed. `ThemeBuilderActivity.syncReal()` is the one
  place that decides what the phone shows: the PreviewSession (skin + layout, memory only) is on exactly while the real screen is hosted.
- Fallback: scenes that cannot be hosted, or a scene whose preview failed (a toast says why; it stays drawn until another scene is opened)
  show the old drawn phone with a "Simplified preview" chip. The manual "Use the drawn preview (classic)" switch is gone (Phase 5):
  the drawn phone is only an automatic safety net, never a choice. The Canvas code is kept for exactly that.
- Lifecycle: the preview ends on pause and comes back on resume; it ends when the Studio is left or the real screen is not wanted.
- The registry names views from their classes (not `getSimpleName()`), so it still works in release builds, where classes are renamed.
- The inspector keeps the phone in view using the real component's outline rectangle.
Limits: Day/Night in the Studio edits the night variant, but the real screens follow the phone's own current mode; the global Theme
limits of Phase 1 still apply for the whole time the Studio is open on a hosted screen.

## Day / Night in the real preview

`PreviewSession.show(json, night)` passes the Studio's Day/Night choice to `KuroSkinManager.previewQuiet(json, night)`.
While a preview is active, the skin is resolved with that mode (`dark()`), not the phone's. It is cleared by
`endPreviewQuiet`. Only skin overrides follow it; Telegram's base theme (light/dark) is unchanged, and the
global Theme colour table limits listed above still apply.

## Phase 4 (partial) / Phase 5 (done: no manual switch; drawn view kept as safety net)

- Every Studio scene except the drawn-only Components gallery (`controls`) now has a real hosted screen
  (`rows.profile` → the app's Edit profile screen). A JVM test guards this list.
- NOT done: sample data for empty accounts (real screens show the account's own data).
- Phase 5: the drawn preview is no longer selectable. It remains only for the drawn-only Components gallery and as the
  automatic fallback when a real screen cannot be hosted, so a broken screen never leaves the Studio without a preview.
  Deleting BuilderPreviewView entirely would remove that net and is deliberately not done.

## Engine wiring found while testing Phase 3/4

- Native section cards only read `components.section.style`; the Studio's Settings "flat/card" writes
  `screens.settings.groupStyle`. SkinTokens now falls back to groupStyle (flat/card) when section.style is unset.
- `screens.chats.background` was already wired in DialogsActivity; the likely reason it did not show in the preview was
  Day/Night (the phone's mode vs. the Studio's), fixed by the preview night override. Not device-verified.
- Bottom bar fill goes through `key_glass_targetMainTabs` (solved against the page colour with glass alpha), so it can
  look different from the exact colour chosen. Not changed; needs a device check.

## Studio sheet, resets, status bar preview, contrast (branch studio-sheet-statusbar)

- **Sheet:** the inspector sheet has a collapsed (~204dp, capped at 55% of the window) and an expanded (~62%, capped at 90%)
  state. Drag or tap the handle area. Heights are worked out from the window's current height, so an open keyboard
  (`adjustResize`) shrinks the sheet instead of pushing it off. Tiles are one row that scrolls sideways when the phone layout leaves too little room; each tile is 104dp wide with its full label wrapping. The blocks are Surfaces, Texts, Icons and Options (switches and the status bar icon colour); labels use plain words, no "&". `StudioModel.stateOf` = DEFAULT (nothing set), OVERRIDDEN (the edited layer sets it), INHERITED (night only: night not set, day set). Shown under every tile.
- **Reset:** `StudioModel.reset` only removes values from the layer being edited (`unsetValue`). Day: the setting falls back to
  its default. Night: the night override is removed so it follows Day. Reset never writes a value, so no explicit night value
  appears. Per-token reset on the tile, group reset (with confirmation) above the grid.
- **Status bar preview:** `StatusBarPreview` is a native View (TextClock, battery from `ACTION_BATTERY_CHANGED`, network from
  `registerDefaultNetworkCallback`, vector icon drawables) owned by `RealScreenHost`, shown in the strip the hosted screens
  already leave free. It is a live look-alike, **not** the OS status bar (that belongs to the Activity window and cannot sit
  inside a scaled preview); the Studio's own window status bar is never changed. Listeners are removed on detach and in
  `RealScreenHost.release()`. Tokens: `components.statusBar.background` (default: the top bar colour) and
  `components.statusBar.iconAppearance` (`light`/`dark`; default: whichever reads on the bar colour). **Preview only today:**
  the real app does not repaint its status bar from these tokens yet.
- **Text selection:** `tokens.colors.selectionHighlight` maps to `key_chat_inTextSelectionHighlight` and
  `key_chat_outTextSelectionHighlight`, which `TextSelectionHelper` (chat messages) reads. Other text fields use the system
  highlight and are not themed.
- **Contrast:** `Contrast.fails(ratio, min)` with 4.5:1 (normal) / 3:1 (large). `EditorSession.readabilityFor(path)` recalculates
  the pairs a setting belongs to; tiles and the colour dialog show the ratio as a warning. Nothing is blocked or corrected.
  The new pairs (top bar text/background, hint/input, link/background) are judged only when the theme sets both colours.

## Chats list colour states (branch studio-sheet-statusbar)

Each new token was checked against the production code that draws it; a token exists only if it has its own paint/key.

| Token | Theme key | Drawn by |
|---|---|---|
| `components.chatRow.pinnedBackground` (argb) | `key_chats_pinnedOverlay` | `DialogCell` pinned-row overlay paint |
| `components.chatRow.pinIconColor` | `key_chats_pinnedIcon` | `DialogCell` pin drawable (also the reorder handle) |
| `components.chatRow.mutedBadgeColor` | `key_chats_unreadCounterMuted` | `DialogCell.drawCounter` (`dialogs_countGrayPaint`) |
| `components.chatRow.verifiedColor` | `key_chats_verifiedBackground` | `DialogCell` verified badge (also the other verified-style status badges) |
| `components.chatRow.verifiedCheckColor` | `key_chats_verifiedCheck` | `DialogCell` verified tick |
| `components.chatRow.secretIconColor` | `key_chats_secretIcon` | `DialogCell` secret chat lock |
| `components.chatRow.secretNameColor` | `key_chats_secretName` | `DialogCell` secret chat name |
| `components.chatRow.archivePullColor` | `key_chats_archivePullDownBackground` | `PullForegroundDrawable` (pull-down to the archive) |
| `components.menu.iconColor` | `key_actionBarDefaultSubmenuItemIcon` | `ActionBarMenuSubItem` (every popup menu, the Chats header menu included) |

Reused, not duplicated: online dot (`components.chatRow.onlineColor`), unread / mention badge colours (`badgeColor`,
`badgeTextColor`: the mention badge uses the same paints as the unread badge), folder tab badges (`navigationBar.selected` /
`surfaceElevated` already drive `tabUnreadActive/UnactiveBackground`), search icon (`components.search.iconColor`), header title
and icons (`components.appBar.*`), menu background and text (`surfaceElevated`, `textPrimary`), FAB pressed
(`components.fab.pressedColor`).

Not added: muted badge text (same paint as the unread badge text), mention badge (same as unread badge), a separate archived
chat background (archived rows draw like normal rows; the archive keys colour the swipe actions), camera button (its glass
background, icon and pressed state are the existing `surfaceElevated`, `appBar` icon and `pressed` tokens).
`pinnedBackground` uses the Android-style `#AARRGGBB` form, like `overlay` and `scrim`. Unset tokens write nothing, so the
production appearance is unchanged until a person sets one; they follow the same day / night inheritance and reset behaviour.
