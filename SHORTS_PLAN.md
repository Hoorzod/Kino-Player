# Kino Shorts Redesign — Audit & Implementation Plan

Date: 2026-12-30. Repo audited read-only at `~/workspace/feedroll/rebrand/Kino-Player`
(local HEAD `d309ac7b`; GitHub master `eec89e00` — icon/rebrand pushed, workflow-file
changes still local-only because the GitHub App lacks the *workflows* permission).

Tim's spec, restated:
1. Builds automatic; Atlas just gives a download link. ARM64-v8a only, small size,
   watch GitHub quota.
2. Shorts section like the main video section, folder selection in Tim's hands.
3. Shorts player right-side actions: like, dislike, save — icon only, no text,
   proper spacing.
4. Save opens a bottom sheet like TikTok/Instagram collections (reference:
   `~/workspace/user/files/19434_0_pwwc.jpg`): collection thumbnails, create new
   collection, choose which collection gets the video.
5. Bottom bar inside Shorts like TikTok: Profile, Home, Collection — emoji icons,
   selected emoji lights up with the theme colour, TikTok-like height; video
   progress bar starts exactly above the bottom bar; video never under the bar.
6. Profile: Liked, Disliked, Collections in 3 emoji tabs.

---

## 1. Current Shorts implementation (audit)

### Files
| File | Lines | Role |
|---|---|---|
| `ui/browser/shorts/ShortsScreen.kt` | 1955 | Whole UI: `ShortsScreen` (nav `Screen`), `ShortsPager` (VerticalPager), `ShortPageItem`, `ActionColumn`/`ActionButton`, `MoreActionsSheet`, info sheet, finished end-card |
| `ui/browser/shorts/ShortsViewModel.kt` | 315 | Feed loading/ordering, love/block/delete, speed, thumbnails |
| `ui/browser/shorts/ShortsPlayerHost.kt` | 210 | Single shared `MPVView` host, fit/fill crop decision (`shouldFillShortsViewport`, ≤15% side crop), progress/pause/end callbacks |
| `utils/media/ShortsDiscoveryOps.kt` | 194 | Progressive discovery of vertical videos |
| `database/entities/ShortsMediaEntity.kt` | 17 | Room entity: `path` PK, `isLoved`, `isBlocked`, `isManuallyAdded`, `addedDate` |
| `database/dao/ShortsMediaDao.kt` | 31 | Upsert, observe-all Flow, updateLoved/Blocked, delete |
| `ui/preferences/ShortsPreferencesScreen.kt` | 324 | Settings incl. source-folder selector dialog |
| `ui/preferences/BlockedShortsScreen.kt` | — | Blocked-videos manager (reuses `ShortsScreen(blockedOnly=true)`) |

All under upstream package `xyz.mpv.rex.*`. There is **no** `com.hoorzod.*` code yet.

### Navigation / entry
- `ui/browser/MainScreen.kt` (581 lines): tab host. Tabs built from prefs
  (`enableShorts`, `enableTabYou/Recents/Playlists/Network`, `bottomNavOrder`);
  Shorts tab content is `ShortsScreen().Content()` directly (not a pushed route),
  also pushable as a route from You screen when the tab is disabled.
- Bottom bar: Material3 expressive `ShortNavigationBar`, height
  `64.dp + navBarBottomInset`, black + white icons while Shorts tab active
  (wrapped in `MpvexShortsTheme`). Selected = filled icon + pill indicator.
  Re-tapping Shorts tab emits `MainScreen.scrollToTopRequest("shorts")` → pager
  animates to page 0. Back on Shorts tab returns to Home/previous tab.
- Height plumbing already exists and is exactly what Tim's spec needs:
  `LocalNavigationBarHeight` / `LocalBottomBarPresent` composition locals
  (MainScreen provides `64.dp + inset`, or inset-only when bar hidden).
  `ShortsScreen` insets the whole pager area by status-bar top +
  `LocalNavigationBarHeight` bottom and `clipToBounds()`, so pages, video surface
  and the per-page progress bar already sit **above** the app bottom bar, never
  under it. Progress bar: full-width, pinned to page bottom edge, 2.5dp idle →
  5.5dp scrubbing, 32dp touch box, scrub timestamps float above it.
- Consequence for the redesign: Tim's TikTok-style bar (Profile/Home/Collection)
  is a **second, Shorts-internal** bar. Two options (decision needed, §7):
  (a) replace the app tab bar while on Shorts (needs MainScreen edit — upstream
  file, conflict-prone), or (b) render the Shorts bar inside `ShortsScreen`
  above the app bar (stacked bars — ugly, wastes height), or
  (c) hide app bar on Shorts via existing `shouldHideNavigationBar` mechanism
  and draw Tim's bar inside Shorts at the same 64dp+inset footprint, reusing
  `LocalNavigationBarHeight` so pager/progress insets stay correct with zero
  geometry changes. **Recommended: (c)** — smallest upstream diff (one condition
  in MainScreen), and the existing inset math already guarantees "progress bar
  starts exactly above the bottom bar, video not under bar".

### Video sourcing (folders)
- `ShortsDiscoveryOps.discoverShortsProgressively()`: folders =
  `CoreMediaScanner.getFlatMediaFolders(context)` (MediaStore buckets, flat),
  filtered by `BrowserPreferences.shortsSourceFolders` (StringSet pref,
  **empty = all folders**). Videos per folder via
  `VideoScanUtils.getVideosInFolder`, audio excluded.
- Eligibility (`SelectionRules`): vertical (height>width) OR manually-added OR
  (short horizontal if `includeShortHorizontalVideos` pref on, duration ≤
  `maxHorizontalVideoDurationMinutes`, default 1). Blocked paths excluded.
- Three progressive passes (MediaStore resolution → retriever probe → MediaInfo
  walk) emitting into a Flow so first page renders early.
- `ShortsViewModel.loadShorts()`: collects flow, pins `initialVideoPath` to
  page 0, then "elastic" interleave: loved shuffled in at ~1 per 2 others.
  Remembers `lastWatchedShortPath`. Blocked-only mode = full scan variant.
- Folder selection UI **already exists** but buried in Settings:
  `ShortsPreferencesScreen` "Sourced Folders" → AlertDialog with checkbox list
  (folder name + path, LazyColumn max 300dp), saves to `shortsSourceFolders`.
  Tim wants it "in his hands" in the Shorts section like the main video section —
  so this needs surfacing/rebuilding in-Shorts, not inventing from scratch.

### Player integration
- One shared `MPVView` (`ShortsPlayerHost`) translated with pager scroll offset;
  `MPVLib.command("loadfile", path)` on settled page; loop-file inf / auto-swipe
  next; tap pause, double-tap love (add-only) with heart animation, hold sides
  for speed, pinch zoom/pan + free mode, thumbnails via `ThumbnailRepository`
  (1080×1920 first frame) crossfaded until player ready.
- Entry clears mini-player/headless session. Keep-screen-on, lifecycle pause.
- **Do not rewrite this.** The redesign is chrome/data around a working player.

### Existing like / save / collections infrastructure (reusable)
- **Like**: `ShortsMediaEntity.isLoved` + `toggleLove()` + `lovedPaths` Flow.
  Right-side ActionColumn today: Love (heart, red when loved), Block, More —
  48dp glass circle buttons, 24dp icon, **11sp text label under each**, 12dp
  spacers, bottom-end, 16dp padding. Tim wants like/dislike/save, icon-only:
  so Block/More move into a sheet or stay as smaller overflow (decision §7),
  labels removed, spacing increased.
- **Dislike**: does not exist. Closest is `isBlocked` (excludes from feed +
  Blocked manager). Dislike ≠ block semantically; plan adds `isDisliked`
  (migration) or reuses blocked (decision §7 — recommend separate flag,
  dislike = "show in Profile > Disliked, maybe deprioritise", block stays
  "never show").
- **Collections**: full playlist system exists and is the obvious backend:
  `PlaylistEntity` (id, name, created/updated, customThumbnailPath, sourceType
  null=local / m3u / web, auto-sync fields), `PlaylistItemEntity` (playlistId FK
  cascade, filePath, fileName, position, addedAt, play stats),
  `PlaylistDao` (observe all/items/count Flows), `PlaylistRepository`
  (create/add/remove/reorder, duplicate partitioning, effective thumbnail path =
  custom or first item, cover file handling). Local playlists
  (`sourceType == null`) are exactly "collections".
- **Add-to-collection sheet**: `ui/browser/dialogs/AddToPlaylistDialog.kt`
  (627 lines) already is a `ModalBottomSheet` with create-new button, existing
  playlists LazyColumn of `PlaylistItemCard`s (icon + type chip + count),
  duplicate warning dialog, toasts. It is close to Tim's reference but differs:
  list rows with generic icons, not the TikTok/IG grid of **thumbnail tiles**
  with name + count under each, no "Saved / Collections" header tabs, no
  checkmark-selected state. Plan: new sheet composable in Kino package reusing
  `PlaylistRepository`, modelled on the reference photo; keep upstream dialog
  untouched for the rest of the app.
- **Thumbnails for collection tiles**: `PlaylistRepository.getEffectiveThumbnailPath()`
  + `ThumbnailRepository.getThumbnail(video, w, h)` / memory cache; `PlaylistCard`
  in `ui/browser/cards/` shows how playlist covers render elsewhere. Collection
  tile = first item's thumbnail (or custom cover), fallback placeholder.
- **Room**: `MpvExDatabase` version **23**, `exportSchema=true`
  (`app/schemas/.../23.json` present), explicit migrations 1→23 in
  `di/DatabaseModule.kt`, `fallbackToDestructiveMigration(false)`.
  Any new column/entity = version 24 + `MIGRATION_23_24` + schema export.
  DAOs provided via Koin in `DatabaseModule` (e.g. `shortsMediaDao()` line 749,
  `PlaylistRepository` line 759).

## 2. Main video section folder UI (to mirror)
- Home tab = `FolderListScreen` (1012 lines): three modes by `folderViewMode`
  pref — FileManager (`FileSystemBrowserRootScreen`), AlbumView
  (`MediaStoreFolderListContent`: folder grid/list with thumbnails, counts,
  sort, pinning, selection mode), MediaLibrary (`MediaLibraryContent`).
  Data: `FolderListViewModel` + `CoreMediaScanner` / `MediaFolder` model
  (name, path, videoCount, sizes, durations, newCount…).
- "Like the main video section, folder selection in my hands" most plausibly
  means: Shorts Home shows a folder picker/grid like Home (choose which folders
  feed Shorts, tap folder → feed from it / toggle inclusion), instead of the
  hidden Settings checkbox dialog. Reuse: `CoreMediaScanner.getFlatMediaFolders`
  + `MediaFolder` + existing `shortsSourceFolders` pref as the persisted
  selection (no new storage), folder tile visuals borrowed from
  `FolderListScreen` cards (but written fresh in Kino package to avoid editing
  the 1012-line upstream file).
- Interpretation risk: Tim may instead mean the Shorts *landing* should be a
  folder/video grid (like main section) and tapping a video opens the vertical
  player. Both readings share the same components; confirm with Tim (§7).

## 3. Theme, bottom bar, emoji conventions
- Theme: `ui/theme/Theme.kt` (589 lines). `MpvexTheme` (dynamic colour /
  presets / AMOLED), `MpvexShortsTheme` = always-dark+AMOLED scheme **keeping
  the user's accent hue** — so `MaterialTheme.colorScheme.primary` inside
  Shorts already is "the theme colour" Tim wants the selected emoji to light up
  with. No hard-coded brand colour needed; use `colorScheme.primary` for
  selected, white 70% for unselected (matching current Shorts bar item colours).
- Bottom-bar patterns: app bar = `ShortNavigationBar` 64dp+inset (above);
  selection-mode floating pill = `BrowserBottomBar` in
  `ui/browser/components/FloatingBottomBar.kt` (icon-only tonal buttons,
  `LocalNavigationBarHeight`-aware). Neither is emoji-based.
- Emoji: **no emoji UI anywhere in the app** (grep: zero hits). All icons are
  Material Symbols (`RexIcons`/`RexIcon`, filled when selected) or Material
  Icons. Tim explicitly wants emoji for Shorts bottom bar + Profile tabs.
  Implementation: plain `Text(emoji)` at ~24sp; selected state cannot recolour
  a colour emoji glyph itself — "lights up with theme colour" must be done via
  a pill/underline/dot indicator in `colorScheme.primary` behind/under the
  emoji, plus scale/alpha (unselected dimmed). Set expectations with Tim.
  Suggested emoji: 🏠 Home, 👤 Profile, 🗂️/📚 Collection; Profile tabs
  ❤️ Liked, 👎 Disliked, 🗂️ Collections (confirm choices, §7).

## 4. Build config, size, quota
### Current state (`app/build.gradle.kts`)
- ABI splits ON: `include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")`,
  `isUniversalApk = true` → **5 APKs per release build**. Per-ABI versionCode
  suffix via `androidComponents` (arm64 = …2).
- Release: `isMinifyEnabled=true`, `isShrinkResources=true`, R8 optimize
  proguard, `debugSymbolLevel="none"`, `dependenciesInfo` excluded. Already
  lean on the code side; size is dominated by native libs.
- Native: `libs.mpv.lib` = `com.github.sfsakhawat999:mpvRex-libmpv:v0.1.3-subscan`
  (libmpv + FFmpeg .so per ABI — the APK size driver, tens of MB per ABI),
  plus `mediainfo.lib`. No .so in repo; all from AARs. `useLegacyPackaging=true`
  for jniLibs (extracted at install; APK stores them compressed — changing this
  trades APK size vs install size/startup, leave alone).
- Signing: release signingConfig only if `releaseKeyStore` gradle properties
  present; CI signs externally with apksigner from the 4 secrets Tim added.

### ARM64-only change (gradle — Atlas CAN push this)
```kotlin
splits {
  abi {
    isEnable = true
    reset()
    include("arm64-v8a")
    isUniversalApk = false
  }
}
```
Effect: `assembleRelease` produces exactly one APK
(`app-arm64-v8a-release.apk`). Tim's Daria bond II (Dimensity 8350) is arm64.
Caveat: anyone on 32-bit/x86 can't install — fine for Tim's personal build,
note it in README/release notes. Alternative `ndk.abiFilters += "arm64-v8a"`
also works but splits change is the smaller diff and keeps versionCode scheme.

### Workflows & quota (Atlas CANNOT push workflow files — no workflows permission)
Local (Kino-renamed, unpushed) workflow files vs GitHub (upstream versions):
- `ci-release.yml`: `workflow_dispatch` only. Builds, signs, then **5 separate
  `upload-artifact` steps** (universal/arm64/v7a/x86/x86_64), no
  `retention-days` → default **90 days**. Its prepare step tolerates missing
  APKs (`if [ -f ]`), but the 4 upload steps for missing files will warn
  (upload-artifact v4 default `if-no-files-found: warn`, not fail).
- `build.yml`: PR-triggered, `assembleRelease` + 5 artifact uploads. Every PR
  burns a full 5-APK build + storage.
- `release.yml`: tag `v*` → build/sign → **hard-fails if any of the 5 APKs is
  missing** (`exit 1`) → draft GitHub Release with 5 APKs + checksums.
  ⚠️ Gradle ARM64-only change **breaks tag releases** until this workflow is
  edited to arm64-only. `pre-release.yml` (tag `v*-preview.N`) similar shape —
  check before tagging.
- `preview.yml`: manual, builds + GitHub Pages deploy.
- Quota maths: repo is **public** → Actions minutes on standard runners are
  free/unlimited; the scarce quota is **artifact storage** (500 MB free tier
  shared) and release-asset storage. 5 APKs × (libmpv per ABI; universal ≈ sum
  of all ABIs) per run, kept 90 days, is how the quota dies: a single run can
  plausibly store several hundred MB. ARM64-only cuts that to one APK
  (roughly 1/5 the split total, and removes the universal monster entirely).
  Further: set `retention-days: 7` (or 3) on artifact uploads, one combined
  artifact, and prefer **GitHub Releases** for the download link Tim wants
  (release assets don't count against the Actions artifact quota the same way
  and give a stable direct `.apk` URL).
- "Builds automatic, just give me the download link": today nothing builds on
  push to master (ci-release is manual dispatch; build.yml is PR-only).
  Automatic = add `push: branches: [master]` (paths-filtered to app/**) to
  ci-release, or tag-driven releases. **Both need workflow edits Atlas cannot
  push.** Options: Tim pastes the edited workflow via GitHub web UI once
  (Atlas supplies exact file), or accepts the App permissions update if GitHub
  offers it, or Atlas triggers via API dispatch… (connector has no
  workflow-dispatch tool — verified earlier; Tim tapped Run workflow himself).
  Interim: after each push Atlas asks Tim to tap Run workflow, then sends the
  artifact/release link. Also note the first CI run sat **queued 45+ min**
  (2026-12-30) — Actions enablement on the fork still to confirm; until a run
  completes green, no size/quota numbers are verified.

### Size trimming beyond ABI (optional, later)
- Already minified/shrunk. Remaining levers: `material-icons-extended` is huge
  but R8 strips unused; locale resources (14 locales) — `resConfigs` could cut
  a little; `composeCompiler.includeSourceInformation=true` adds metadata
  (set false for release). All marginal vs libmpv. Don't churn upstream files
  for kilobytes; ARM64-only is the win.

## 5. Data model plan
Reuse, don't duplicate:
- **Collections = existing local Playlists** (`PlaylistEntity` sourceType null
  + `PlaylistItemEntity`). Zero migration, already synced/backup-able with the
  rest of the app, thumbnails/counts/duplicate handling exist. Risk: Shorts
  collections also appear in Playlists/You tabs (arguably a feature; if Tim
  wants them separate, add `sourceType = "kino_shorts"` marker — no schema
  change, filter in UI; decide §7).
- **Like = existing `isLoved`** (rename in UI only: "Liked"). Existing loved
  data carries over; elastic feed ordering keeps working.
- **Dislike = new `isDisliked: Boolean` column** on `shorts_media` →
  Room v24, `MIGRATION_23_24` (`ALTER TABLE shorts_media ADD COLUMN isDisliked
  INTEGER NOT NULL DEFAULT 0`), schema 24.json exported by build. Like/dislike
  mutually exclusive in ViewModel logic (liking clears dislike and vice versa).
  Alternative zero-migration hack (reuse `isBlocked`) rejected: blocked hides
  from feed + has its own manager; Tim asked for a Disliked tab, not a ban list.
- **Save state** (bookmark filled when in ≥1 collection): query
  `PlaylistItemEntity` by filePath — add DAO query in Kino package? Room DAOs
  must be registered in `MpvExDatabase`; adding a query to upstream
  `PlaylistDao` is a small upstream edit, or compute from
  `observeAllPlaylists` + items in repository layer. Prefer: new
  `KinoShortsRepository` in Kino package wrapping existing DAOs/repository,
  with the one new DAO method added to `ShortsMediaDao`/`PlaylistDao` only if
  unavoidable (tiny, low-conflict).
- **Folder selection**: existing `shortsSourceFolders` pref. No new storage.
- DataStore: not needed; prefs already use a preference store
  (`BrowserPreferences`), Room covers the rest. Introducing DataStore would be
  a second system for no gain.

## 6. Implementation plan (phases)
Package strategy: **all new code in `app/src/main/kotlin/com/hoorzod/kino/shorts/`**
(Kotlin source root already `app/src/main/kotlin`, package dirs are free-form;
namespace/applicationId unchanged). Upstream edits kept to a short, enumerated
list so REX syncs stay clean. Each phase = own commit(s), buildable alone.

### Phase 0 — Build/quota first (independent, do immediately)
- `app/build.gradle.kts`: splits → arm64-v8a only, universal off. (Atlas push.)
- Supply Tim exact replacement `ci-release.yml` (push trigger on master,
  single artifact, `retention-days: 7`) + `release.yml` arm64-only fix for
  one-time web-UI paste; or App-permission route. Until then: manual dispatch.
- Verify first green CI run; record APK size; send Tim the download link.
- Files: 1 gradle edit. Risk: tag releases break until workflow paste (above).

### Phase 1 — Data layer (no UI change)
- `com.hoorzod.kino.shorts.data.KinoShortsRepository`: wraps `ShortsMediaDao`,
  `PlaylistRepository`; exposes liked/disliked/saved-path Flows, collections
  with counts + cover path, toggle like/dislike (mutual exclusion),
  add/remove video ↔ collection, create collection.
- Room v24: `isDisliked` column + migration + schema.
  Upstream edits: `ShortsMediaEntity.kt` (+1 field), `ShortsMediaDao.kt`
  (+updateDisliked/observe queries), `MpvExDatabase.kt` (version 24),
  `di/DatabaseModule.kt` (migration registration). All small/additive.
- Koin: register repository — check for a Kino module hook; if none, one-line
  addition in `DatabaseModule` (upstream edit, additive).

### Phase 2 — Shorts shell: bottom bar + Home/Profile/Collection tabs
- New: `KinoShortsShell.kt` (state: selected tab Home/Profile/Collection,
  emoji bottom bar 56–64dp + nav inset, black bg, primary-colour pill/dot +
  full-alpha emoji when selected, dimmed otherwise), `KinoShortsProfile.kt`
  (3 emoji tabs ❤️/👎/🗂️, grids of thumbnails, tap → player at that video),
  `KinoShortsCollections.kt` (collection tiles grid, tap → collection detail
  grid → player), `KinoShortsHome.kt` (folder selection like main section:
  folder tiles with counts/thumbnail, toggle inclusion = `shortsSourceFolders`,
  "All folders" state, then feed).
- Upstream edits: `MainScreen.kt` — hide app tab bar while Shorts active
  (extend existing `shouldHideNavigationBar` condition) and point Shorts tab
  content at `KinoShortsShell` instead of `ShortsScreen` directly;
  `ShortsScreen.kt` — accept parameters (initial tab/folder filter, bottom-bar
  height override) or wrap: shell owns bar, player area inset by shell bar
  height using existing `LocalNavigationBarHeight` value so progress-bar
  geometry is unchanged. Back behaviour: Profile/Collection → Home → exit
  Shorts to previous app tab (preserve current back handling).
- Player reuse: Home feed = existing `ShortsScreen` pager unchanged inside
  shell; Profile/Collection grids open it with `initialVideoPath` (already
  supported) — ideally with a restricted list (liked-only etc.); that needs a
  `ShortsViewModel.loadShorts` filter parameter (small upstream edit) or a
  Kino-side list passed in. Decide during implementation; filter param is
  cleaner.

### Phase 3 — Player actions + Save sheet
- Right rail redesign in `ShortsScreen.kt` `ActionColumn` (upstream edit,
  contained): like ❤️/heart, dislike 👎, save 🔖 icon-only, no labels,
  52–56dp targets, 20–24dp spacing, bottom padding clear of progress bar;
  filled/theme-tinted active states; double-tap still likes. Block/More:
  keep More (⋯) as 4th smaller button opening existing `MoreActionsSheet`
  (block/share/info/delete/auto-swipe live there) — removing it loses
  features; confirm with Tim.
- New: `KinoSaveToCollectionSheet.kt` — `ModalBottomSheet` per reference
  photo: drag handle, header ("Save to collection" / Saved·Collections),
  "New collection" tile/row first, grid (3 cols) of collection tiles:
  cover thumbnail, name, video count, checkmark badge if video already in it,
  tap toggles membership with toast/undo; create flow = name dialog (reuse
  pattern from `CreatePlaylistDialog`) then auto-add. Pause video while sheet
  open (existing sheet behaviour check), resume on dismiss.
- Strings: new `res/values/strings.xml` entries (upstream file, additive;
  English only initially, other locales fall back).

### Phase 4 — Polish & verification
- Empty states (no liked/disliked/collections/folders), permission-denied
  state reuse, TalkBack labels for emoji/icon-only buttons, haptics matching
  existing `RexPress` patterns.
- Manual test matrix on Tim's phone via CI APK: folder toggle → feed changes;
  like/dislike exclusivity + Profile tabs; save sheet create/add/remove +
  tile thumbnails; bottom bar selected colour; progress bar flush above bar
  in gesture + 3-button nav; rotation; upstream-sync dry run (merge REX tag,
  count conflicts — expect MainScreen/ShortsScreen/gradle only).
- No local Android build available to Atlas; CI is the compiler. Keep each
  phase compiling via CI before next phase (quota: one arm64 artifact/run).

### Risks
- **Workflow permission**: automatic builds + release fix blocked on Tim
  pasting workflow files or App permission grant. Everything else pushable.
- **Upstream conflicts** concentrated in `MainScreen.kt`, `ShortsScreen.kt`
  (1955 lines, actively developed upstream), `app/build.gradle.kts`, Room
  files. Mitigated by Kino-package isolation + additive edits; still expect
  manual merges on REX releases touching Shorts.
- **Room migration**: v24 must ship with correct schema JSON or CI build
  fails; destructive fallback is off — a bad migration = crash on upgrade.
  Test upgrade path with existing loved/blocked data.
- **Emoji rendering**: colour emoji can't be tinted; selected = indicator +
  alpha/scale only. Emoji appearance varies by device/font.
- **Collections = playlists** visibility elsewhere in app (see §5).
- **Path identity**: likes/collections keyed by absolute file path (existing
  convention) — moved/renamed files orphan entries. Inherited, not new.
- **APK size floor**: libmpv arm64 .so dominates; "small" = one ABI + R8,
  not a tiny APK. Set expectation once first CI size is known.
- **Queued CI**: first run never started (45+ min queued, 2026-12-30);
  Actions enablement/billing on fork unverified — blocks all verification.

## 7. Open questions for Tim
1. Shorts Home: folder-picker-then-feed, or folder/video **grid landing**
   (tap video → player) like the main section? Or both (grid with folder
   filter chips)?
2. Bottom bar replaces the app tab bar inside Shorts (recommended), yes?
   Emoji choices: 🏠 Home, 👤 Profile, 🗂️ Collection — or his picks?
   Labels under emoji or emoji only?
3. Profile tabs emoji: ❤️ Liked, 👎 Disliked, 🗂️ Collections — ok?
4. Dislike behaviour: just a list, or also hide/deprioritise in feed?
   Keep separate Block in More sheet?
5. Right rail: like/dislike/save only, or keep ⋯ More as 4th button?
   Heart for like or 👍? Save icon 🔖 bookmark?
6. Collections shared with Playlists tab (same lists) or Shorts-only
   collections hidden from Playlists?
7. Save sheet: tap toggles add/remove (checkmark), or tap adds and closes
   like TikTok? Create-collection asks name only, or name + cover?
8. Automatic build trigger: every push to master, or only when Atlas says
   "build ready" (saves quota)? Download link = GitHub Release (stable)
   vs Actions artifact (expires in 7 days)?
9. ARM64-only forever, or keep universal for sharing with other phones?
