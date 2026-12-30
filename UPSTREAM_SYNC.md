# Upstream sync — merging a new REX Player release into Kino Player

Kino Player is a fork of [REX Player](https://github.com/mpvRex/REX-Player).
The goal: absorb each new upstream release **without losing** the Kino
rebrand or Kino features. This file is the exact procedure for a human
or an AI agent asked to "update Kino to the latest REX release".

## Current base

- Upstream repo: `https://github.com/mpvRex/REX-Player.git` (remote name: `upstream`)
- Kino repo: `https://github.com/Hoorzod/Kino-Player.git` (remote name: `origin`)
- Base upstream release: see [`BASE_UPSTREAM_TAG`](BASE_UPSTREAM_TAG) (currently `v6.2.0`)
- Kino changes live on `main` as ordinary commits on top of the upstream
  tag: one rebrand commit, then feature commits. **Never rebase `main` onto
  upstream and never squash the rebrand into upstream history** — merges are
  what keep this painless.

## Why merges stay clean

- The internal Kotlin package is still `xyz.mpv.rex` on purpose. Only the
  `applicationId` is `com.hoorzod.kino`. Renaming the internal package
  would conflict with almost every upstream file.
- The rebrand diff is deliberately small and isolated: `applicationId`,
  app name/strings, README, links, workflow artifact names, icon vectors.
- New Kino features should prefer **new files** (e.g. under
  `app/src/main/kotlin/xyz/mpv/rex/feature/kino/`) over editing upstream
  files, so upstream changes rarely touch the same lines.

## Procedure

```bash
git clone https://github.com/Hoorzod/Kino-Player.git
cd Kino-Player
git remote add upstream https://github.com/mpvRex/REX-Player.git
git fetch upstream --tags

# Find the newest upstream release tag (ignore preview/nightly tags):
git tag --list 'v*' --sort=-v:refname | head
cat BASE_UPSTREAM_TAG        # what we are currently based on
```

If the newest tag equals `BASE_UPSTREAM_TAG`, stop — already up to date.

```bash
git checkout main
git pull origin main
git merge <new-tag>          # e.g. git merge v6.3.0
```

Use a merge commit (not rebase, not squash). The merge message should say
`merge: upstream REX Player <new-tag>`.

### Expected conflict spots (resolve by keeping BOTH intents)

| File | Upstream change | Keep from Kino |
|---|---|---|
| `app/build.gradle.kts` | `versionCode` / `versionName` bump | `applicationId = "com.hoorzod.kino"`; take upstream version numbers |
| `app/src/main/res/values/strings.xml` (+ locales) | new/changed strings | `app_name` = Kino Player, Kino wording, `pref_about_credits`, GitHub/Telegram link strings pointing at Hoorzod/Kino-Player |
| `README.md` | feature/release text | Kino title, intro, download links, Credits section |
| `.github/workflows/*.yml` | build/release tweaks | `Kino-Player-*` artifact and release names |
| `app/src/main/kotlin/xyz/mpv/rex/utils/update/UpdateFeature.kt` | update-checker changes | release API + trusted paths pointing at `Hoorzod/Kino-Player` (keep `/mpvRex/REX-Ytdlp/` trusted — that is the real companion app) |
| `settings.gradle.kts` | plugin/module changes | `rootProject.name = "KinoPlayer"` |
| icon drawables (`ic_launcher_foreground.xml`, `ic_splash_logo*.xml`) | artwork tweaks | no gold crown; teal launcher background |

Anything else that conflicts is probably a Kino feature touching an
upstream file — keep the feature, adapt it to the new upstream code, and
note it in the merge commit message.

After resolving:

```bash
echo "<new-tag>" > BASE_UPSTREAM_TAG
# update the "based on" version in README.md if it changed
git add -A
git commit   # completes the merge
```

## Verify before pushing

1. `grep -rn "REX Player" app/src/main/res/ app/src/main/kotlin/` — hits
   should only be the About credits line and "REX Ytdlp" companion references.
2. `grep -n applicationId app/build.gradle.kts` → `com.hoorzod.kino`.
3. Build: `./gradlew assembleRelease` (or the repo's CI build workflow).
   Run unit tests: `./gradlew test`.
4. Install on a device next to REX Player and smoke-test: launch, play a
   local file, open Shorts, check About screen shows Kino Player +
   credits, check update checker does not offer an upstream REX build.
5. Push: `git push origin main`, then tag/release Kino using the
   upstream version number (Kino versions track the upstream base until
   Kino diverges enough to version independently).

## Automation

`.github/workflows/upstream-sync-check.yml` runs weekly (and on manual
dispatch): it compares the latest `mpvRex/REX-Player` release tag with
`BASE_UPSTREAM_TAG` and opens an issue in this repo when a newer upstream
release exists. The actual merge is still done by a human/agent following
this file — deliberately, so conflicts get reviewed.
