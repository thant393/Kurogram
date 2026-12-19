# exteraGram Appearance integration: Phase 1 audit and Phase 2 plan

Status: planning document. No code was changed for this document.
Branch: appearance-tier1. Kurogram base: dde148df.

## 1. Source of truth

| Item | Result |
|---|---|
| Reference | exteraGram 13.2.2, tag v13.2.2, commit b4d852f48f2734a0bee1a74a0939be621612262a |
| Cloned revision | b4d852f4 (checked: `git log -1` and `git ls-remote` show main, HEAD and the tag are the same commit) |
| Newer commits | None. main equals v13.2.2 today (16 Dec 2026), so there are no newer Appearance changes to separate out |
| Submodules | 21 listed in .gitmodules (tlottie, libvpx, dav1d, ffmpeg, boringssl, td, tgcalls, wallet-engine, media and others). All are Telegram or third-party native and media code. None belongs to exteraSquad. The Appearance code is Java and Kotlin in the main tree, so the submodules were not fetched. Native submodules are not needed to read or port Appearance behaviour |
| Other exteraSquad code | `plugins-pysdk` is in the same repository. `RemoteUtils` reads a remote config from exteraGram's own service (used by Avatar Corners). That service is not part of the repository and must not be called by Kurogram |
| Depth of inspection | File level: every feature was traced from its preference screen to the files that read its config. Function level tracing has been done only for the features already ported (see section 4). Every other feature stays "not yet fully traced" until its batch starts |

## 2. Licence and attribution

- exteraGram: GPL v3 or later, plus ADDITIONAL_TERMS.md (section 7 terms).
- Kurogram: GPL, "version 2 or any later version" (LICENSE lines 245 and 299). Code under "v3 or later" may be combined into a "v2 or later" work, and the combined work is then distributed under v3 terms.
- Terms that apply to ported code under `com.exteragram.messenger` and exteraGram's changes to other files:
  1. A modified version with a UI must keep a notice that it is based on exteraGram with a link to https://github.com/exteraSquad/exteraGram in the About screen or legal notices.
  2. Author attributions and the source file header ("This is the source code of exteraGram for Android ... credit the original author", Copyright @exteraGram 2022-2026) must be kept in every ported file.
  3. Kurogram must not be presented as exteraGram, and the name, logo and app icons of exteraGram must not be used. Icon Packs and App Icon assets from exteraGram therefore cannot be copied.
- Action items: (a) add the exteraGram notice to Kurogram's About screen (not done yet), (b) keep headers in every file taken from exteraGram, (c) ported files so far were written against Kurogram's own code paths and contain no exteraGram file copies.

## 3. Feature matrix

Classes: A already in Kurogram, B partial, C missing, D implemented differently, E needs architectural adaptation.
"Extera files" is the number of files outside the settings screen that read the feature (name based search, so an upper bound).

| Feature | Class | exteraGram implementation | Kurogram today | Extera files | Plan batch |
|---|---|---|---|---|---|
| Avatar Corners | C, E | `AvatarCornersPreviewCell` (421 lines), corner geometry used across avatar drawing, `RemoteUtils` range | none | about 115 | 3 |
| Single Corner Radius | C, E | `ExteraConfig.singleCornerRadius`, needs Avatar Corners | none | 1 plus Avatar Corners | 3 |
| Force Snowflakes | A | `Theme.canStartHolidayAnimation` | ported, user confirmed | 2 | done |
| Hide Action Bar Status | C | `ExteraConfig.hideActionBarStatus` (Premium only) | none | 3 | 2 |
| Center Title | C | `ActionBar`, `SimpleActionBar`, `DialogsActivity` and others | Kurogram ActionBar has its own alignment, no user setting | 13 | 2 |
| Hide Stories | B | global flag read in `StoriesController` in several places | Chats row only (`DialogsActivity`), plus the Studio rule `chatList.storyRail.enabled` | 8 | done for the row |
| Hide Floating Button | A | `DialogsActivity` | ported, user confirmed after refresh fix | 5 | done |
| Hide Search Bar | A, D | own pull-to-reveal search field | uses the search icon in the top bar (same path as the theme rule), needs bottom tabs | 3 | done |
| Sender Mini Avatars | A | `DialogCell` | existing "Sender mini photo" | 2 | none |
| Title Text | C | `ActionBarTitle` choice (app name, username, own name, folder) | none | many | 2 |
| Folder Title | A, D | `FolderUiHelper`, `FilterTabsView` | existing text, icon and mix modes | 12 | none |
| Notification Counter | C | `FolderCounters.kt`, modes all, unmuted, off | native counters only | 7 | 2 |
| Hide "All Chats" tab | A | `hideAllChats` | existing | 4 | none |
| Pill Stack | C, E | `PillStackPreferencesActivity` and pill cells in the search field | none | about 53 | 5 |
| App Navigation | B | `AppNavigationPreferencesActivity` plus drawer (about 3,800 lines, `DrawerContainer` 1,375) | App Navigation screen, Bottom Bar Style, Navigation Drawer with show, hide, order, Hide Labels, Predictive Back Intensity (device test pending for the last build) | many | partial done, rest 5 |
| App Icon | D | `AppIconController`, own icons | Telegram's launcher icon switch (`LauncherIconController`) | 6 | 5, icons cannot be copied (section 2) |
| Icon Packs | D, E | `IconPack*`, `IconManager.kt`, file handler (28 files) | `KuroIcons` and skin icon tokens (theme level) | 28 | 5, adapt onto `KuroIcons` |
| FAB shape | C | `FabShapeCell` | none | 0 outside settings, applied in FAB drawing | 3 |
| Section Radius | B | `sectionRadius` float, `getSectionRadiusDp` | theme token `sectionRadius` in `SkinTokens`, no user slider | 13 | 2 |
| Separate Headers | C | `sectionsSeparatedHeaders` | none | 9 | 2 |
| Divider Style | C | `DividerStyle` hidden, line, segments | none | 10 | 2 |
| MD3 Loading Style | C | `newLoadingStyle` | none | 8 | 4 |
| MD3 Slider Style | C | `newSliderStyle` | none | 6 | 4 |
| MD3 Switch Style | C | `newSwitchStyle`, `SwitchUiHelper` | none | 2 | 4 |
| MD3 Chat Header | C | `newChatHeaderStyle` | none | 4 | 4 |
| MD3 Bottom Navigation Bar | C, D | `newNavigationBarStyle` | flat or floating bar via Bottom Bar Style | 2 | 4 |
| MD3 Floating Button | C | `newFabStyle` | none | 2 | 4 |
| MD3 Profile Buttons | C | `newProfileActionsStyle` | none | 2 | 4 |
| MD3 Player | C | `newPlayerStyle` | none | 6 | 4 |
| Use System Fonts | C | `useSystemFonts` | Kurogram already builds most typefaces from the system, to be traced | 2 | 2 |
| Use System Emoji | D | `SharedConfig.useSystemEmoji` | `EmojiHelper` with emoji sets (more capable) | 3 | none |
| "Gooey" avatar animation | A | `gooeyAvatarAnimation` | existing | 3 | none |
| Custom Themes in Chats | C | `ChatThemeController`, `ChatActivity` | none | 4 | 2 |
| Glass Outline | B | `GlassUiHelper`, `StrokeDrawable`, `BlurredBackgroundDrawable`, `ThemeColors` | four files already touch glass colours, to be traced | 14 | 4 |
| Glass Message Menu | C | `glassMessageMenu` | none | 3 | 4 |
| Header Blur | C | `HeaderBlurStyle` (progressive needs API 31), `BaseFragmentSimpleGlass` | `ProfileActivity` only | 2 | 4 |
| Transition Animation | C, E | spring swipe-back in `ActionBarLayout` | none | many | 5 |

## 4. What is already done and how it was checked

| Feature | Compile (CI) | JVM tests | Device |
|---|---|---|---|
| Hide Floating Button, Hide Search Bar, Force Snowflakes | pass | pass (3439) | user confirmed on armeabi-v7a |
| Hide Labels, Predictive Back Intensity, App Navigation, Bottom Bar Style | pass at dde148df | pass | user confirmed "all fine" in the last report |
| Studio Stories eye, Folder tabs ordering | pass | pass | Stories: user reports it still does not work in the Studio (open, see section 7) |

## 5. Architecture rules for the remaining work

- A person's own setting wins over a theme; a theme provides defaults. No second styling system.
- Properties that belong to a theme go into SkinSpec or LayoutSpec and show in the Studio: sectionRadius (exists), divider style, avatar corner radius, glass outline, FAB shape. Pure device preferences (Hide Stories, Pill Stack, Icon pack choice, Center Title, Notification Counter) stay in `KuroConfig`.
- The Studio preview must not take device preferences. Today Hide Stories, Hide Search Bar and Hide Floating Button leak into the Studio preview. Fix in batch 2: the preview host ignores `KuroConfig` overrides for visual rules.
- Keys keep their current names. New keys are added, none removed. Backup export and import get every new key.

## 6. Implementation plan

Each batch ends with a compile check, JVM tests, a written list of what was traced, and a list of device checks for the user. Nothing is merged or deployed without confirmation.

- Batch 2 (small, independent): Center Title, Title Text, Notification Counter modes, Hide Action Bar Status, Use System Fonts (trace first), Custom Themes in Chats, Section Radius slider, Separate Headers, Divider Style, Studio preview isolation, Stories fix in the Studio.
- Batch 3: Avatar Corners (shared corner helper used by avatar drawing, preview cell, no `RemoteUtils`), Single Corner Radius, FAB shape.
- Batch 4: MD3 styles one by one in this order: switch, slider, loading, bottom bar, FAB, chat header, profile buttons, player; then Glass Outline, Glass Message Menu, Header Blur (API 31 and up, hidden on weaker phones). Blur items cannot be device tested on the current test phone.
- Batch 5: Pill Stack, Icon Packs on top of `KuroIcons`, App Icon (own artwork only), Transition Animation, drawer visuals.
- Attribution: About screen notice and file headers are added in the first batch that copies code.

## 7. Implementation status (branch appearance-tier1)

Levels: IMPLEMENTED, BUILD VERIFIED (CI compile green), JVM VERIFIED (3439 passed, 0 failed). DEVICE VERIFIED only where the user reported it. All items below are IMPLEMENTED, BUILD VERIFIED and JVM VERIFIED unless stated.

Done: Center Title, Title Text, Notification Counter (all, unmuted, off), Hide Title Status (Premium), Section Radius, Divider Style (line, hidden), Separate Headers, Custom Themes in Chats, Studio preview isolation, Avatar Corners, Floating Button Shape, About attribution, Page Transitions (default, Android, spring), Material 3: switch, loading bar and spinner (source copied from Material Components, no Material library), slider, floating button, player, navigation bar, chat header (avatar and name only), profile buttons (capsule shape only), Glass Outline, Header Blur Style, Glass Message Menu, Pill Stack, Icon Pack (Solar, Remix), drawer account picker and slide option.

Device verified by the user earlier: Hide Floating Button, App Navigation, Hide Labels, Hide Search Bar, Predictive Back, folder tabs. Everything added after that is not device verified. Blur and glass items cannot be tested on the user's phone and exist as features with API guards.

Not done, on purpose:
- Divider Style "Segments".
- Material 3 chat header extras (middle pill, fade tuning, profile transition fallbacks) and profile button container (56 dp, labels, press morph): Kurogram's header and profile buttons use glass and row styles that this code would break.
- Use System Fonts: Kurogram already uses system fonts only.
- App Icon: dropped by the user's decision, because the chat settings already have it.
- Pill Stack: done in a smaller form (cache, proxy, TON, BTC and USD pills in the chat list search bar). Not ported: weather pill, custom pills with their editor and templates.
- Icon Packs: Solar and Remix packs done through a Resources wrapper (about 450 drawables each, derived from exteraGram, see docs/ICON_PACKS_NOTICE.md). Not ported: installing or editing packs, SVG import.
- Drawer: account picker row and "slide the page with the drawer" option done in Kurogram's own drawer. exteraGram's gesture driven DrawerContainer is not ported.

## 8. Open items

1. Studio, Stories: fix written, not confirmed on a device.
2. Device checks needed for every item added after the last user test build.
