<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground_png.png" width="120" alt="Kino Player icon" />
</p>

<h1 align="center">Kino Player</h1>

<p align="center">
  <b>A feature-rich Android video player powered by libmpv — with a Shorts experience built your way.</b>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-brightgreen.svg" alt="Platform: Android" />
  <img src="https://img.shields.io/badge/License-Apache--2.0-blue.svg" alt="License: Apache 2.0" />
  <a href="https://github.com/Hoorzod/Kino-Player/releases"><img src="https://img.shields.io/github/downloads/Hoorzod/Kino-Player/total?logo=Github" alt="Downloads" /></a>
  <img src="https://img.shields.io/github/stars/Hoorzod/Kino-Player?style=flat&logo=github" alt="Stars" />
</p>

<p align="center">
  <a href="https://github.com/Hoorzod/Kino-Player/releases"><b>⬇ Download the latest APK</b></a>
</p>

---

## About

Kino Player is a personal fork of [REX Player](https://github.com/mpvRex/REX-Player),
based on the **v6.2.0** release. It keeps the full upstream feature set and adds
Kino-specific improvements, starting with a redesigned Shorts experience.
Upstream releases are merged in regularly without losing Kino's changes —
see [UPSTREAM_SYNC.md](UPSTREAM_SYNC.md) for how that works and which upstream
version this build is based on.

## Kino Shorts

A TikTok-style short-video section for your own local library:

- **Home** — folder/video grid like the main library, with folder selection in your hands
- **Player** — jump straight back to the last video you were watching
- **Folders** — choose exactly which folders feed your Shorts
- **Collections** — save videos into TikTok-style collections with thumbnails, and export a collection as a text list
- **Profile** — your liked, disliked, and collected videos in separate tabs
- Like, dislike, and save right from the player, plus a **Watched Now** shortcut back to your last video

## Features

- Advanced video playback powered by libmpv, with customizable gestures, frame navigation, zoom, and pan
- Browse local files, organize playlists, and track watched videos
- Stream media from SMB, WebDAV, FTP, direct URLs, and supported web platforms using the optional Ytdlp companion app
- Glass-themed controls, dynamic tabs, subtitle settings, and HDR-to-SDR tone mapping
- Jellyfin support and nearby-device file sharing over your local network

## Installation

Download the latest signed ARM64 APK from the
[releases page](https://github.com/Hoorzod/Kino-Player/releases) and install it.

Kino Player installs as its own app (`com.hoorzod.kino`) and can sit
side-by-side with other players. Requires Android 8.0 (API 26) or newer.

## Credits

Kino Player is a fork of **[REX Player](https://github.com/mpvRex/REX-Player)**.
REX Player has its roots in **[mpvEx](https://github.com/marlboro-advance/mpvEx)**
and **[mpvKt](https://github.com/abdallahmehiz/mpvKt)**, and builds on
**[mpv-android](https://github.com/mpv-android/mpv-android)** for libmpv.
We're grateful for the foundation they laid.

## License

Distributed under the **Apache License 2.0**. See `LICENSE` for details.
