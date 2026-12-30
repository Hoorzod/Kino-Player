# Kino Player — Handoff Document

**For:** the next agent (ChatGPT or other) picking up this project cold.
**From:** Atlas (previous agent), at Tim's request.
**Written:** 2026-12-30, ~23:25 Asia/Tehran. GitHub state verified via public API at writing time.
**Owner:** Tim, GitHub **Hoorzod**. He works phone-only (no computer), writes short direct messages (English or Persian), and wants finished results + a download link, not process talk.

> **Honesty rule for this document:** nothing below claims a build succeeded.
> As of writing, **no Kino build has ever compiled or been signed in CI.**
> Every code change was static-checked only (no Android SDK in Atlas's
> environment). The first green CI run is still the real test of everything.

---

## 0. TL;DR — where things stand

- **Kino Player** is Tim's rebrand/fork of **REX Player** (`mpvRex/REX-Player`),
  based on release **v6.2.0** plus 8 upstream commits. Repo:
  **https://github.com/Hoorzod/Kino-Player**, default branch **`master`**,
  public fork. Master head at writing: **`deafa9b7`** ("docs: Shorts redesign plan").
- Rebrand, final icon, signing secrets, ARM64-only Gradle, automatic-build
  workflows, and Shorts redesign Phases 1+2 are all **pushed to master**.
- **Blocking problem:** GitHub Actions runs sit `pending`/`queued` with **no
  runner assigned** (details §5.4). Until that is fixed, compile + signing are
  **UNVERIFIED** and there is no APK to download.
- **Next work:** fix Actions → green build → delete old REX workflows →
  Shorts Phase 3 (player rail + save sheet) → test on Tim's phone → release tag.

---

## 1. Project identity

| Item | Value |
|---|---|
| App name | **Kino Player** |
| Repo | `Hoorzod/Kino-Player` (public fork of `mpvRex/REX-Player`) |
| Default branch | `master` (upstream also uses `master`, not `main`) |
| Upstream base | Tag **v6.2.0** = commit `da02a748`, **plus 8 post-release upstream commits** up to `38ef0405` ("fix(player): match play/pause size in segmented center controls", 2025-12-29) |
| `applicationId` | **`com.hoorzod.kino`** (build-type suffixes `.preview` / `.perf` / `.debug` still apply) |
| Internal package / namespace | **`xyz.mpv.rex` — intentionally UNCHANGED** |
| Version | `versionName 6.2.0`, `versionCode 220` (arm64 split output: `220*10+2 = 2202`). Kino versions track the upstream base until Tim diverges. |
| License | Apache-2.0 (upstream) |
| Tim's phone | Daria bond II (DM-B70104 / hormoz, Dimensity 8350, arm64) |

### 1.1 Why the internal package was not renamed

Tim initially asked for a full package rename. He then clarified the real goal:
add his own Shorts features, no trace of REX **in the app**, README credits
upstream (the way REX credits its predecessors), and **easy updates when REX
releases a new version** — an agent merges the new upstream release without
wiping Tim's changes. A full internal rename (`xyz.mpv.rex` → something else,
~500 files / 3,336 references) would make every upstream sync a rename-conflict
nightmare, and the internal package is invisible to users. Agreed architecture:

- **Small, isolated rebrand layer** on top of upstream (user-visible identity only).
- **Tim's features in new files under his own package** `com.hoorzod.kino.*`
  (Shorts code already lives in `com.hoorzod.kino.shorts`), minimal edits to
  upstream files, so upstream merges stay clean.
- `applicationId` changed (installs side-by-side with REX, own identity).

Do not undo this decision without Tim explicitly re-asking.

### 1.2 What the rebrand changed

User-visible identity everywhere: `app_name`, all locale strings
(`REX Player`/`mpvRex` → `Kino Player`), welcome/permission texts, web-share
titles + received-files folder, clips folder, Jellyfin client/notification
name, debug app name, About screen credits line ("Kino Player is a fork of
REX Player, based on mpvEx and mpv-android."), community/Telegram links →
Hoorzod/Kino-Player GitHub + Issues, in-app update checker + trusted release
paths → `Hoorzod/Kino-Player`, issue templates, CONTRIBUTING clone URL,
fastlane title/descriptions. README rewritten as Kino Player with a Credits
section (REX Player → mpvEx/mpvKt roots → mpv-android for libmpv) and
downloads pointing at Hoorzod releases. Root project name `KinoPlayer`.

**Intentional remaining "REX"/"mpvRex" hits — do not "fix" these:**
About/README attribution (Apache-2.0); "REX Ytdlp" companion app name + its
release URL/trusted paths (real separate app); dependency coordinates
`mpvRex-libmpv` in `gradle/libs.versions.toml` and
`https://mpvrex.github.io/mpvRex-libmpv` in `settings.gradle.kts` (real
upstream artifacts); code comments; `PlayerLayoutShare.FormatTag =
"mpvRex-layout"` (invisible format tag, preserves layout import compatibility);
`.translation_metadata/*.json` (tooling metadata, refreshes on translation pass);
internal package/class names `xyz.mpv.rex.*`.

### 1.3 Upstream sync machinery

- **`UPSTREAM_SYNC.md`** (repo root): merge procedure for a new REX release,
  expected conflict spots (version, strings, README), verify checklist.
  Follow it when Tim says "REX released a new version, update Kino."
- **`BASE_UPSTREAM_TAG`** (repo root): contains `v6.2.0`.
- **`upstream-sync-check.yml`** workflow was prepared (weekly + manual; opens
  an issue when upstream releases newer than `BASE_UPSTREAM_TAG`) but is
  **NOT yet on GitHub** — see §5.3. Note: its issue text says branch `main`;
  Kino's branch is `master` (cosmetic, fix while adding).
- Upstream remote for local work: `https://github.com/mpvRex/REX-Player.git`.

### 1.4 Known rebrand leftovers

- Splash screen still shows upstream animated mark (crown made transparent,
  geometry upstream). Redo in Kino style someday; not blocking.
- Binary store assets untouched: `app/src/main/ic_launcher-playstore.png`,
  `ic_launcher-web.png`, `mipmap-*/ic_launcher*.webp`, fastlane `icon.png` +
  screenshots still show upstream branding/UI. Regenerated Kino binaries were
  prepared locally by Atlas (icon-final-binaries) but **not uploaded** except
  the adaptive foreground PNG (§2). Only matters for pre-Android-8 devices and
  store listings.
- **Yt-Dlp caveat (important):** `YtDlClient.isAddonAuthentic()` requires the
  Ytdlp add-on to share the app's signing certificate. The upstream REX Ytdlp
  add-on will **fail** this check under Tim's key (§3). YouTube features need
  either a self-built add-on signed with Tim's key, or a deliberate decision
  to relax the check. Undecided.
- No Kino Telegram/community; links point to GitHub.

---

## 2. Icon story

Final icon (Tim's pick, his own edit): **glossy blue-violet soft organic play
triangle on white** — concave left edge, big rounded corners ("guitar pick"
shape), 2.5D bulge with specular highlight. Sampled colors: base `#2F37B5`,
tip bright blue `#2565E1`, violet gloss `#5441CF`, deep violet `#261C8F`.

How it is wired (all on master):

- Exact art as PNG foreground:
  **`app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground_png.png`**
  (432×432 transparent = 108dp at xxxhdpi; Android downscales cleanly).
  It lives in `mipmap-xxxhdpi` (not `drawable-nodpi`) because that folder
  already existed, so Tim could upload it via GitHub web UI in one step;
  the resource name avoids conflict with the vector drawable of similar name.
- Adaptive icon XML (`mipmap-anydpi-v26/ic_launcher.xml` +
  `ic_launcher_round.xml`): foreground `@mipmap/ic_launcher_foreground_png`,
  background `@color/ic_launcher_background` = white `#FFFFFF`,
  monochrome `@drawable/ic_launcher_monochrome` (silhouette, for themed icons).
- Pushed as `22ff1017`; Tim uploaded the PNG (`c3444b72`, `d40a9052`);
  a misnamed duplicate (`Icon foreground PNG.png` — invalid Android resource
  name) was deleted in `eec89e00`. Folder is clean now.
- The vector approximation `drawable/ic_launcher_foreground.xml` still exists
  in the repo but is **unused/orphaned** (adaptive icon points at the PNG).
  Harmless; delete opportunistically. Tim explicitly rejected the vector
  version (no blur/gradients in vector drawables → flat/blobby).

Rejected concepts (do not revisit unless Tim asks): A "K Play" (K + triangle
on teal), B "Reel" (film-reel ring + amber play; rounded version was pushed
as `63321bf5`, then superseded), C "Frame" (cinema frame), soft-triangle-in-reel,
glossy pitch-black soft triangle on off-white/teal/pitch-black, and
black-on-black with golden outline (thin / glow / inner-rim). Tim's taste:
soft rounded shapes, glossy 2.5D, premium minimal. He liked the squircle mask
preview, disliked circle-mask and vector previews (mask shape is the launcher's
choice anyway).

---

## 3. Signing

- A release keystore was **generated for Tim** at his request: **PKCS12,
  RSA 4096, alias `kino`, valid 30 years**, cert `CN=Kino Player, O=Hoorzod,
  C=IR`. Store password = key password (same value, PKCS12-friendly).
- Tim added the four GitHub Actions secrets himself (repo Settings →
  Secrets and variables → Actions) and confirmed "Done":
  `SIGNING_KEYSTORE` (base64 of the keystore file), `SIGNING_KEY_ALIAS`,
  `SIGNING_STORE_PASSWORD`, `KEY_PASSWORD`.
- **Atlas deleted its copy** of the keystore/passwords after Tim confirmed.
  The only copies are Tim's backup and GitHub's encrypted secrets.
  **Never ask Tim to paste passwords/key material into chat.** If the key is
  lost, users cannot update over existing installs — Tim was told to back it
  up in two safe places; whether he did is unverified.
- Signing in CI is done with `apksigner` in the workflow (not Gradle signing
  config), using the secrets above. **Signing has never actually run** —
  no CI job has started yet (§5.4). First green run proves the secrets.
- Remember the Yt-Dlp certificate caveat in §1.4.

---

## 4. Tim's build requirements (verbatim intent)

1. **Every build fully automatic** — Tim should not have to trigger anything;
   the agent just gives him the **download link**.
2. **ARM64-v8a only** ("just build the ARM v8 version").
3. **Keep size small.**
4. **Don't burn GitHub quota** / hit limits — he explicitly asked to check this.

Quota facts: the repo is **public**, so Actions minutes are free/unlimited.
The scarce quota is **artifact storage**. The old setup built **5 APKs**
(universal + arm64-v8a + armeabi-v7a + x86 + x86_64) and uploaded them as
artifacts with 90-day retention — that was the quota risk. Current setup:
**one** signed arm64 APK artifact, **14-day** retention. Minify/shrink were
already on upstream. APK size is dominated by libmpv/FFmpeg native libs from
the `mpvRex-libmpv` dependency (tens of MB per ABI; not in-repo, so exact APK
size is only measurable from the first green CI run). Future size trims if
needed: `material_symbols_outlined.ttf` (11 MB) and `google_sans_flex.ttf`
(3.9 MB) in `res/`.

---

## 5. Build system state

### 5.1 Gradle — ARM64-only (done, pushed)

Commit **`ccca7239`** "build: ARM64-only APK splits, no universal" on master:
`app/build.gradle.kts` splits `include("arm64-v8a")` only,
`isUniversalApk = false`. The `abiCodes` versionCode map was left intact for
upstream-sync friendliness. Tim's Daria bond II is arm64, so nothing is lost
for him; the APK will not install on 32-bit/x86 devices (accepted trade-off).

### 5.2 Workflows Tim pasted (done)

Atlas's GitHub App access **cannot edit `.github/workflows/` files** (missing
"workflows" permission → `403 Resource not accessible by integration` on any
push containing them) and has no workflow-dispatch tool. That is why Tim did a
one-time manual paste in the GitHub web UI. If you (next agent) have a token
with workflow permission, you can edit workflows directly — that was Tim's
experience with ChatGPT on his Vexo-Player repo (30+ APKs built via GitHub).

- **`ci-release.yml`** — pasted by Tim, commit `e5f7fd7a`. Triggers: push to
  `master` (paths-ignore `**.md`, `**.txt`) + `workflow_dispatch`.
  Concurrency cancel-in-progress, Gradle cache, JDK 17,
  `./gradlew assembleRelease`, signs only
  `app-arm64-v8a-release-unsigned.apk` with `apksigner` + `SIGNING_*` secrets,
  uploads ONE artifact **`Kino-Player-arm64-v8a`**
  (`output/Kino-Player-arm64-v8a-<short-sha>.apk`), retention 14 days.
  This is the automatic build + download link (artifact on the run page;
  artifact links expire with retention and require GitHub login).
- **`release.yml`** — pasted by Tim, commit `4513d3f3`. Trigger: tag `v*`.
  Builds + signs the single arm64 APK, publishes a GitHub Release
  (`Kino-Player-arm64-v8a-<tag>.apk` + SHA-256 table) — the **stable**
  download link. No longer hard-fails on missing ABI APKs.
  **⚠️ Known defect:** in the pasted file the final `env:` block is
  mis-indented — `GITHUB_TOKEN:` sits at column 0 instead of nested under the
  step. Fix the indentation before relying on a tag release; it may make the
  workflow invalid or drop the token.

### 5.3 Workflows still wrong / missing (known problems)

All five workflows currently on GitHub (verified via API, all `active`):

| Workflow | State |
|---|---|
| `ci-release.yml` (CI Release Build) | ✅ New Kino version (automatic arm64) |
| `release.yml` (Make release) | ⚠️ New Kino version, but `env:` indentation defect (§5.2) |
| `build.yml` (CI/CD Build) | ❌ **Old REX workflow**: PR-only trigger, builds/uploads 5 ABI APKs, unsigned, REX filenames. **Delete recommended.** |
| `preview.yml` (Preview Build & Deploy) | ❌ Old upstream workflow, multi-APK. **Delete recommended** (quota). |
| `pre-release.yml` (Make Pre release) | ❌ Old upstream workflow, preview tags, 5 APKs. **Delete recommended** (quota). |
| `upstream-sync-check.yml` | ❌ **Not yet added** to GitHub (prepared file existed in Atlas's local `workflows/` folder; recreate from §1.3 description if needed: weekly cron + manual, compare latest `mpvRex/REX-Player` release vs `BASE_UPSTREAM_TAG`, open issue if newer, `issues: write`). |

### 5.4 CI runs — stuck pending, compile UNVERIFIED

All runs ever on this repo (verified via public API at writing time):

| Run ID | Workflow | Event | Head | Status |
|---|---|---|---|---|
| `52805678169` | CI Release Build | workflow_dispatch | `eec89e00` | completed / **cancelled** (sat queued ~1 h first) |
| `52821944116` | CI Release Build | push | `e5f7fd7a` | completed / **cancelled** (concurrency) |
| `52822194976` | CI Release Build | push | `4513d3f3` | **`pending`** since 2026-12-30T19:20:20Z, job "Build and Sign ARM64 APK" queued, **no runner assigned**, 0 artifacts |

Facts established: all workflows `active`; repo public fork, normal size;
Actions **worked on Tim's account before** (his `Nuclear-Android-` repo built
successfully 2026-12-18); no pending deployment approvals visible via API.
The endpoints that would explain it (repo Actions permissions, account
billing/spending limits) require Tim's login — Atlas got `401`.

**Most likely causes, in order:** (1) Actions disabled/restricted for the fork
in **repo Settings → Actions → General** (forks often need explicit enabling;
look for "Allow all actions and reusable workflows" and any yellow banner on
the Actions tab); (2) account billing/spending-limit block
(github.com/settings/billing) freezing Actions despite public-repo free
minutes; (3) GitHub runner queue/account flag. Tim was asked for a screenshot
of Settings → Actions → General; not yet provided. **Fix this first** —
nothing else can be verified until a job actually starts.

Consequences: **compile unverified, signing unverified, APK size unknown,
Shorts Phase 1+2 unverified.** Do not tell Tim anything "works" until a run
is green and he has installed the APK.

---

## 6. Shorts redesign — Tim's spec (full)

Tim wants the Shorts section rebuilt to feel like TikTok/Instagram Reels
(he supplied reference screenshots of TikTok/Instagram collections UI).
Original requirements, consolidated:

1. **Shorts home like the main video section**, with **folder selection in
   his hands** (he chooses which folders feed Shorts, instead of the current
   auto-discovery buried in Settings).
2. **Player right-side actions: like, dislike, save** — **icon only, no
   text**, appropriate spacing (TikTok rail style).
3. **Save opens a bottom sheet** like TikTok/Instagram collections:
   collection **thumbnails** displayed, **create a new collection** from the
   sheet, or choose which collection the video is added to. Sheet opens from
   the bottom of the page.
4. **Bottom bar inside Shorts, TikTok-style**, with three destinations:
   **Profile, Home, Collection**. Appropriate (TikTok-like) height.
   **Video and its progress/status bar must sit exactly above the bottom
   bar — never underneath it.**
5. **Profile section** with three tabs: **Liked, Disliked, Collections**.
6. Icons: originally emoji that light up; **Tim then changed this** —
   **blank/outline icons that "turn on"** when selected (filled + theme
   primary colour), **no emoji anywhere in the UI**. Applies to bottom bar
   and Profile tabs.

### 6.1 Tim's decisions (final, do not re-ask)

| Question | Decision |
|---|---|
| Shorts Home landing | **Folder/video grid** like the main section (not folder-picker-then-feed) |
| Dislike behaviour | **Profile list only** — feed unchanged (no hide/deprioritise) |
| Collections scope | **Shorts-only** — not shared with the Playlists tab |
| Save sheet tap behaviour | **Add-and-close** — tap a collection → video saved → sheet closes immediately (one collection per save; NOT TikTok toggle-stay-open) |
| Builds | **Fully automatic** on every push (§4) |
| Icons | **Outline → filled + theme colour** when selected; no emoji |

### 6.2 Audit findings that shaped the plan

Full audit + plan: **`SHORTS_PLAN.md`** in repo root (pushed `deafa9b7`).
Key points: upstream Shorts is 3 files (`ShortsScreen.kt` ~1955 lines
VerticalPager + right-side Love/Block/More **with text labels**,
`ShortsViewModel.kt`, `ShortsPlayerHost.kt` single shared MPVView — works
well, don't rewrite). Videos auto-discovered vertical files via
`ShortsDiscoveryOps` + MediaStore; folder selection already existed
(`shortsSourceFolders` pref + checkbox dialog) but buried in Settings.
Like = Room `isLoved`; **dislike did not exist** (only Block). Collections
backend existed as local Playlists, but Tim wants Shorts-only, so dedicated
tables were used instead (§7). Geometry was already solved upstream:
`LocalNavigationBarHeight` insets the pager so video + progress bar sit
exactly above the 64dp app bottom bar; the shell hides the app bar on Shorts
and draws its own bar at the same footprint — zero inset-math changes.
Theme colour = `MaterialTheme.colorScheme.primary` inside `MpvexShortsTheme`
(user accent preserved). No Coil in app; thumbnails via existing
`ThumbnailRepository`.

---

## 7. Shorts implementation state

### 7.1 Done and pushed: Phase 1 (data) + Phase 2 (shell)

Pushed to master as **`07d4eb76`** "shorts: Phase 1+2 data layer and shell
(outline icons, Home grid, Profile, Collections)" — 16 text files.
Local commits were `71a04abc` (Phase 1) + `356e500e` (Phase 2).
All new code (~1,656 lines) in **`com.hoorzod.kino.shorts.{data,ui}`** —
first `com.hoorzod.*` code in the repo:

- `data/KinoCollectionEntities.kt`, `data/KinoCollectionDao.kt`,
  `data/KinoShortsModels.kt`, `data/KinoShortsRepository.kt`
- `ui/KinoShortsShell.kt`, `ui/KinoShortsHome.kt`, `ui/KinoShortsProfile.kt`,
  `ui/KinoShortsCollections.kt`, `ui/KinoShortsComponents.kt`,
  `ui/KinoShortsViewModel.kt`

**Data layer:** `KinoShortsRepository(database)` — liked / disliked /
collections / collectionItems / collectionsContaining Flows;
`toggleLike`/`toggleDislike` mutually exclusive, transactional
read-modify-write preserving blocked/manually-added flags;
create/rename/delete collection; `addToCollection` returns `false` on
duplicate (supports Phase 3 add-and-close + toast); `removeFromCollection`.
Cover thumbnail = most recently added item's path.
**Collections are Shorts-only** via dedicated tables
`kino_shorts_collections` + `kino_shorts_collection_items` (FK cascade,
unique `(collectionId, path)`) — deliberately NOT a playlist flag, which
would need filtering in every upstream playlist query and could leak into
the Playlists tab on upstream syncs.

**Shell UI:** `KinoShortsShell()` — black bottom bar Profile/Home/Collection
(default Home), height = `LocalNavigationBarHeight` (≥64dp + inset fallback),
content padded above the bar, `MpvexShortsTheme` so primary = user accent.
**No emoji:** `RexIcon` Material Symbols FILL axis — outline + white 55%
unselected, filled + theme primary + primary-alpha pill selected, icon +
11sp label, contentDescription + selected semantics. Bottom bar icons:
Person/Home/Folder; Profile tabs: favorite/thumb_down/folder with primary
underline. Caveat: `RexIcon` Xiaomi fallback ignores the FILL axis —
selected state there is colour + pill only.
**Home:** folder FilterChips ("All folders" + name·count, persisted to the
existing `shortsSourceFolders` pref; empty = all) + 3-column video grid via
the same `ShortsDiscoveryOps` pipeline as the feed (eligibility agrees with
the player), thumbnails via `ThumbnailRepository`, loading/empty states,
tap → existing `ShortsScreen(initialVideoPath)` player overlay (progress bar
insets above the shell bar), BackHandler player→grid, Profile/Collection→Home.
**Profile:** Liked/Disliked/Collections tabs, thumbnail grids, tap→player,
empty states. **Collection tab:** TikTok-style tiles (cover/name/count),
"New collection" tile first, create/rename/delete (long-press), collection
detail grid, long-press remove item. UI strings are hardcoded English with
TODOs (avoids `strings.xml` conflicts with upstream; extract in Phase 3/4).

**Upstream file edits (only 5, all additive/small — keep it that way):**
1. `ShortsMediaEntity.kt` — added `isDisliked` field.
2. `ShortsMediaDao.kt` — added `updateDisliked()`.
3. `MpvExDatabase.kt` — version 23→**24**, 2 new entities, `kinoCollectionDao()`.
4. `di/DatabaseModule.kt` — `MIGRATION_23_24`, registration, Koin singles
   (DAO + repository).
5. `ui/browser/MainScreen.kt` — Shorts tab content = `KinoShortsShell()`;
   app tab bar hidden on Shorts (shell draws its own at same footprint);
   nav-height / mini-player sheet height kept at 64dp + inset on Shorts so
   player geometry is unchanged.

**Migration 23→24:** `ALTER TABLE shorts_media ADD COLUMN isDisliked INTEGER
NOT NULL DEFAULT 0` + CREATE both collection tables + unique/path indices.
Verified verbatim in sqlite3 against v23-shaped data (rows preserved,
duplicate insert ignored, cover/count/order/cascade correct).

### 7.2 Risks / unverified (read before building on this)

- **Uncompiled.** Syntax/imports grep-verified, brace/paren balanced,
  upstream signatures checked — but Compose/Room codegen errors only CI will
  catch. Expect possible first-build fixups.
- **Room schema file:** `app/schemas/.../24.json` was hand-created from
  `23.json`; its `identityHash`/`setupQueries` are copied v23 values —
  **unverified** (cannot derive without the Room compiler). First CI build
  should regenerate it; diff and commit the regenerated file. Fallback if the
  compiler errors on it: delete `24.json` and let CI generate it (runtime
  doesn't read it).
- Player feed is the normal discovery feed pinned by `initialVideoPath`:
  a liked/collection video outside the selected folders (or blocked) may
  land on page 0 instead of that video. Phase 3: restricted-feed filter param.
- Upstream double-tap `toggleLove()` doesn't clear `isDisliked` — both-true
  possible until Phase 3 routes the rail through the repository (harmless:
  video appears in both lists).
- Folder chips: empty pref = all folders, so there is no "zero folders"
  state; deselect-last/select-all collapses back to all.
- Liked/disliked grids sorted by path (Set contract, no timestamps).
- BackHandler ordering vs MainScreen's Shorts-tab handler (LIFO, should win —
  verify on device).
- `addToCollection` with a stale collectionId throws FK exception; callers
  must use ids from the collections Flow.
- Path-keyed identity inherited from upstream: moved/renamed files orphan
  their likes/collection items.

### 7.3 Remaining: Phase 3 (player) + Phase 4 (polish)

**Phase 3 — player actions + save sheet (not started):**
- Right rail in the Shorts player: **like / dislike / save, icon-only, no
  text labels**, proper TikTok-like spacing, outline → filled + theme
  primary when active. Wire to `KinoShortsRepository` toggles (this also
  fixes the double-tap exclusivity issue — route double-tap through the
  repository too). Decide with Tim only if needed: keep ⋯ More as a 4th
  button (Block lives there), heart vs thumbs-up for like, bookmark for save
  — defaults: heart, thumb-down, bookmark, keep More.
- **`KinoSaveToCollectionSheet`**: bottom sheet per Tim's TikTok/IG reference
  — collection thumbnail tile grid (cover/name/count), "New collection"
  create flow, tap collection = **add-and-close** (duplicate = toast, still
  close). Reuse Phase 2 collection tile + name dialog components.
- Restricted-feed parameter so opening from Liked/Disliked/Collection grids
  plays exactly that set.
- Extract hardcoded strings to `strings.xml` (Kino-prefixed keys to avoid
  upstream conflicts).

**Phase 4 — polish & verification:**
- Empty states, accessibility labels, on-device test matrix on Tim's
  Daria bond II via CI APK, upstream-merge dry run (merge latest upstream
  master locally, confirm conflicts are only the expected small spots).

---

## 8. Commit timeline (GitHub master)

| SHA | Date (UTC) | What |
|---|---|---|
| `da02a748` | upstream | REX Player v6.2.0 release bump (tag `v6.2.0`) |
| `38ef0405` | 2025-12-29 | Last upstream commit in base (v6.2.0 + 8) |
| `b3f090fb` | 2026-12-30 | Rebrand: Kino identity on REX v6.2.0 (48 files; 8 workflow files excluded — workflows permission) |
| `63321bf5` | 2026-12-30 | Icon: rounded Reel (later superseded) |
| `c3444b72` / `d40a9052` | 2026-12-30 | Tim uploads icon foreground PNG (web UI) |
| `22ff1017` | 2026-12-30 | Icon: exact glossy blue soft triangle adaptive icon |
| `eec89e00` | 2026-12-30 | Icon: remove misnamed duplicate upload |
| `ccca7239` | 2026-12-30 | Build: ARM64-only APK splits, no universal |
| `07d4eb76` | 2026-12-30 | Shorts Phase 1+2: data layer + shell |
| `e5f7fd7a` | 2026-12-30 | Tim pastes new `ci-release.yml` (automatic ARM64 builds) |
| `4513d3f3` | 2026-12-30 | Tim pastes new `release.yml` (tag → single-APK Release; `env:` indent defect) |
| `deafa9b7` | 2026-12-30 | Docs: `SHORTS_PLAN.md` added to repo root |
| *(this file)* | — | `KINO_HANDOFF.md` |

Local-only commits in Atlas's working tree that were squashed into the pushes
above (for archaeology): rebrand `d688a6fa` + sync docs `9e922cf8`, icon
iterations `a2dd7033` / `12544b18` / `133b5879` / `d309ac7b`, ARM64
`7bcc0047`, Shorts `71a04abc` / `356e500e`. GitHub master is the source of
truth; clone fresh from there.

---

## 9. Next steps checklist (in order)

1. **Fix Actions runner assignment** (§5.4): Tim checks repo
   Settings → Actions → General (enable Actions / allow all actions) and
   github.com/settings/billing (spending limit / blocks). Re-run or push a
   trivial non-md change to trigger `ci-release.yml`.
2. **Get the first green build.** Fix compile errors if any (expect possible
   Room schema `24.json` regeneration — commit the regenerated file).
   Confirm: signing works with Tim's secrets, artifact
   `Kino-Player-arm64-v8a` appears, note APK size. Send Tim the download link.
3. **Clean up workflows:** delete `build.yml`, `preview.yml`,
   `pre-release.yml` (old REX multi-APK workflows); fix `release.yml`
   `env:` indentation; add `upstream-sync-check.yml` (§5.3).
4. **Tim installs the APK** on his Daria bond II; verify: app name/icon,
   Shorts shell (bottom bar icons turn on, Home grid + folder chips,
   Profile tabs, Collections create/add via long-press flows), video +
   progress bar above bottom bar, back behaviour.
5. **Phase 3:** player rail (like/dislike/save icon-only) +
   `KinoSaveToCollectionSheet` (add-and-close) + restricted feed + strings
   extraction (§7.3). Push → automatic build → download link.
6. **Phase 4:** polish, empty states, a11y, on-device matrix, upstream-merge
   dry run.
7. **First release:** bump version if Tim wants (e.g. `6.2.0-kino.1` /
   tag `v6.2.1-kino.1` — ask Tim), push tag → `release.yml` publishes the
   stable download link. Decide the Yt-Dlp add-on question (§1.4) before
   calling it a public release.
8. **Ongoing:** when REX releases upstream, follow `UPSTREAM_SYNC.md`;
   keep Tim's code in `com.hoorzod.kino.*`, upstream edits minimal;
   every push auto-builds one signed arm64 APK — just send Tim the link.

---

## 10. Working with Tim (so the next agent doesn't repeat mistakes)

- Phone-only, no computer, **no Termux** (explicitly refused). Anything
  requiring his hands must be doable in GitHub's mobile web UI in a few taps,
  with exact step-by-step instructions.
- Short, direct messages; he names exact technical details and expects real
  settings/trade-offs, not simplified pitches. He may switch to Persian.
- He wants **finished builds + download link**, fully automatic (§4). If your
  GitHub access can edit workflows and dispatch runs, use it — that is what
  he is used to from ChatGPT on Vexo-Player.
- Design taste: soft rounded shapes, glossy 2.5D, outline icons that turn
  on, TikTok-like Shorts UX. Show previews large + at real 48px size.
- Do not stack unasked proactive messages/follow-ups; work on what he brings.
  He has said "stop" before when overloaded — respect it immediately.
- Never claim a build/feature works without evidence (green CI + his
  on-device confirmation). Label inference as inference.
- Secrets: never request or echo passwords/keys in chat (§3).

*End of handoff. Good luck — Kino is a good name and the icon is genuinely nice.*
