# Afinity - Yet Another Jellyfin Client

<div align="center">
  <img src="https://raw.githubusercontent.com/MakD/AFinity/refs/heads/master/screenshots/Logo/GithubBanner.png" alt="AFinity Banner" width="100%">

  <a href="https://trendshift.io/repositories/20682?utm_source=trendshift-badge&amp;utm_medium=badge&amp;utm_campaign=badge-trendshift-20682" target="_blank" rel="noopener noreferrer"><img src="https://trendshift.io/api/badge/trendshift/repositories/20682/daily?language=Kotlin" alt="MakD%2FAFinity | Trendshift" width="250" height="55"/></a>

  <a href="https://repo.tinix.ai/project/27900198-65dc-4d33-8590-a7114ff4cd53"><img src="https://repo.tinix.ai/api/badge/27900198-65dc-4d33-8590-a7114ff4cd53" alt="TiniX Trending | MakD/AFinity" /></a>

[![Release](https://img.shields.io/github/v/release/MakD/AFinity?style=for-the-badge&logo=data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjIyIDIwIDY0IDY0Ij48cGF0aCBmaWxsPSIjZmZmZmZmIiBmaWxsLXJ1bGU9ImV2ZW5vZGQiIGQ9Ik0yMy4xNiw2OS45NmMwLjA0LC0zLjM3IDAuNjMsLTYuMTEgMS40NywtOC44YzEuNjIsLTUuMiAzLjk4LC0xMC4wNiA2LjY0LC0xNC43OWMyLjQzLC00LjM0IDUuMDksLTguNTIgOC4yMywtMTIuMzljMi4zLC0yLjgzIDQuODEsLTUuNDYgNy44NiwtNy41MWMxLjUzLC0xLjAzIDMuMTYsLTEuODIgNC45OSwtMi4xOGMyLjQ0LC0wLjQ4IDQuNjgsMC4xNSA2LjgxLDEuMjljMi43NywxLjQ5IDUuMDMsMy42MSA3LjE1LDUuOWM0LjEyLDQuNDcgNy4zOSw5LjU1IDEwLjQxLDE0LjhjMi40MSw0LjE4IDQuNTIsOC41IDYuMTMsMTMuMDZjMS4wOCwzLjA4IDEuODksNi4yMyAyLDkuNTFjMC4wOSwyLjUgLTAuMjUsNC45MSAtMS43NCw3LjAyYy0xLjMxLDEuODcgLTMuMTQsMy4wOCAtNS4xNSw0LjA1Yy0zLjMsMS41OCAtNi44MiwyLjQzIC0xMC40MSwyLjk0Yy05LjA4LDEuMjkgLTE4LjE3LDEuMzQgLTI3LjI1LDAuMDFjLTMuOTEsLTAuNTcgLTcuNzIsLTEuNTcgLTExLjIyLC0zLjQ3Yy0yLjAyLC0xLjA5IC0zLjc2LC0yLjUyIC00LjgxLC00LjYyQzIzLjQsNzMuMTEgMjMuMTcsNzEuMjkgMjMuMTYsNjkuOTZ6TTU0LjM1LDM1LjE3YzcuMTIsNC4yNiAxMi45OSw5Ljc3IDE4LjUyLDE1LjY5Yy0wLjA1LC0wLjE5IC0wLjEyLC0wLjM2IC0wLjIxLC0wLjUxYy0xLjQ1LC0yLjQgLTIuODQsLTQuODQgLTQuMzUsLTcuMmMtMi40MiwtMy43NyAtNS4xOSwtNy4yNyAtOC40NiwtMTAuMzVjLTEuMDQsLTAuOTggLTIuMTQsLTEuOSAtMy40NiwtMi40OWMtMS43MywtMC43OCAtMy4xOCwtMC40IC00LjE4LDEuMjFjLTAuNTYsMC45IC0xLjA0LDEuODcgLTEuMzcsMi44NmMtMS42NCw0LjkyIC0yLjI4LDEwLjAyIC0yLjUsMTUuMThjLTAuMTcsMy45NSAtMC4wNSw3LjkgMC4zNCwxMS44NGMwLjAzLDAuMyAtMC4wMiwwLjQ4IC0wLjMxLDAuNjRjLTEuNDgsMC44MyAtMi45NCwxLjY5IC00LjQxLDIuNTNjLTAuMTMsMC4wNyAtMC4yNiwwLjEyIC0wLjQ4LDAuMjJjLTAuNjksLTUuMjMgLTAuNzMsLTEwLjQyIC0wLjQ3LC0xNS42OGMtMC4xMSwwLjA4IC0wLjE0LDAuMSAtMC4xNiwwLjEyYy0wLjA1LDAuMTMgLTAuMDksMC4yNSAtMC4xMywwLjM4Yy0xLjcyLDUuNjMgLTIuOTQsMTEuMzQgLTMuMjYsMTcuMjNjLTAuMDEsMC4yNiAtMC4wOCwwLjQyIC0wLjM1LDAuNTJjLTEuNTUsMC41OSAtMy4xLDEuMiAtNC42NCwxLjhjLTAuMTcsMC4wNiAtMC4zNCwwLjEgLTAuNTksMC4xOGMwLjAyLC00LjExIDAuNTQsLTguMDggMS4zLC0xMi4wM2MwLjc2LC0zLjk0IDEuODEsLTcuODEgMi45NiwtMTEuNjdjLTAuMTUsMC4xMiAtMC4yNiwwLjI1IC0wLjM0LDAuNGMtMC43OCwxLjM1IC0xLjU4LDIuNjkgLTIuMzQsNC4wNmMtMi42NSw0LjgxIC00Ljk0LDkuNzkgLTYuMjYsMTUuMTVjLTAuMzQsMS4zNiAtMC40OCwyLjc4IC0wLjYxLDQuMTdjLTAuMDgsMC44OCAwLjEyLDEuNzYgMC42NywyLjVjMC42NywwLjkgMS42NywxLjI0IDIuNzIsMS4yYzEuMzIsLTAuMDYgMi42NSwtMC4xOCAzLjk0LC0wLjQ3YzMuNzQsLTAuODUgNy4yOSwtMi4yNSAxMC43NSwtMy44OGM0LjQzLC0yLjA5IDguNTksLTQuNjMgMTIuNTgsLTcuNDZjMC4zOCwtMC4yNyAwLjY1LC0wLjI4IDEuMDUsLTAuMDRjMS4zNiwwLjgzIDIuNzUsMS42MSA0LjEzLDIuNDFjMC4xNSwwLjA5IDAuMywwLjE5IDAuNTIsMC4zMmMtNC4yMSwzLjIzIC04LjcxLDUuODYgLTEzLjMzLDguMzFjMC4yMSwwLjAyIDAuMzgsLTAuMDEgMC41NiwwLjA5YzUuNywtMS4zNCAxMS4yNiwtMy4xMiAxNi41MSwtNS43OGMwLjI4LC0wLjE0IDAuNDcsLTAuMTIgMC43MSwwLjA3YzAuOTYsMC43OSAxLjk1LDEuNTUgMi45MiwyLjMzYzAuNDUsMC4zNiAwLjg4LDAuNzQgMS40LDEuMTdjLTcuMTYsNC4wMSAtMTQuODMsNi4zMSAtMjIuNjYsOC4xN2MwLjIsMC4wOCAwLjM4LDAuMSAwLjU2LDAuMDljMy40NSwtMC4xIDYuOTEsLTAuMSAxMC4zNSwtMC4zMmMzLjkyLC0wLjI1IDcuNzgsLTAuOTQgMTEuNTMsLTIuMTJjMS4yOSwtMC40MSAyLjU0LC0wLjg5IDMuNjIsLTEuNzRjMS4yNywtMC45OSAxLjYsLTIuMTkgMS4wNSwtMy43MWMtMC40NSwtMS4yMyAtMS4yNSwtMi4yMyAtMi4xLC0zLjE4Yy0zLjAxLC0zLjM0IC02LjUyLC02LjEgLTEwLjIzLC04LjU5Yy0zLjc3LC0yLjUzIC03Ljc0LC00LjcyIC0xMS44NywtNi41OWMtMC4zMiwtMC4xNSAtMC41LC0wLjMxIC0wLjUsLTAuNjljMC4wMiwtMS42MyAwLjAxLC0zLjI2IDAuMDEsLTAuODhjMCwtMC4xOSAwLjAyLC0wLjM5IDAuMDMsLTAuNjdjNC45MSwyLjA0IDkuNDQsNC42MiAxMy44Nyw3LjRjLTAuMDQsLTAuMTQgLTAuMTEsLTAuMjMgLTAuMTksLTAuMzFjLTQuMDYsLTQuMzUgLTguNDMsLTguMzMgLTEzLjQzLC0xMS41OWMtMC4yNiwtMC4xNyAtMC4zNCwtMC4zNCAtMC4yOCwtMC42NmMwLjE1LC0wLjc4IDAuMjQsLTEuNTcgMC4zNywtMi4zNkM1NC4wMSwzNy4zIDU0LjE3LDM2LjMgNTQuMzUsMzUuMTd6Ii8+PC9zdmc+&labelColor=000000&color=41A67E)](https://github.com/MakD/AFinity/releases)
![GitHub Actions Workflow Status](https://img.shields.io/github/actions/workflow/status/MakD/AFinity/ci.yml?style=for-the-badge&logo=github&labelColor=000000)
[![Stars](https://img.shields.io/github/stars/MakD/AFinity?style=for-the-badge&logo=data:image/svg%2bxml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgMCAyNCAyNCIgZmlsbD0iI2ZmZmZmZiI+PHBhdGggZD0iTTguMjQzIDcuMzRsLTYuMzggLjkyNWwtLjExMyAuMDIzYTEgMSAwIDAgMCAtLjQ0IDEuNjg0bDQuNjIyIDQuNDk5bC0xLjA5IDYuMzU1bC0uMDEzIC4xMWExIDEgMCAwIDAgMS40NjQgLjk0NGw1LjcwNiAtM2w1LjY5MyAzbC4xIC4wNDZhMSAxIDAgMCAwIDEuMzUyIC0xLjFsLTEuMDkxIC02LjM1NWw0LjYyNCAtNC41bC4wNzggLS4wODVhMSAxIDAgMCAwIC0uNjMzIC0xLjYybC02LjM4IC0uOTI2bC0yLjg1MiAtNS43OGExIDEgMCAwIDAgLTEuNzk0IDBsLTIuODUzIDUuNzh6IiAvPjwvc3ZnPg==&logoColor=ffffff&labelColor=000000&color=7b68ee)](https://github.com/MakD/AFinity/stargazers)
[![Downloads](https://img.shields.io/github/downloads/MakD/AFinity/total?style=for-the-badge&logo=data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgLTk2MCA5NjAgOTYwIiBmaWxsPSJ3aGl0ZSI+PHBhdGggZD0iTTIwMC0xNjBoNTYwcTE3IDAgMjguNSAxMS41VDgwMC0xMjBxMCAxNy0xMS41IDI4LjVUNzYwLTgwSDIwMHEtMTcgMC0yOC41LTExLjVUMTYwLTEyMHEwLTE3IDExLjUtMjguNVQyMDAtMTYwWm0yODAtMTA1cS05IDAtMTcuNS00VDQ0OC0yODFMMjUwLTUzNXEtMTUtMjAtNC00Mi41dDM2LTIyLjVoNzh2LTI0MHEwLTE3IDExLjUtMjguNVQ0MDAtODgwaDE2MHExNyAwIDI4LjUgMTEuNVQ2MDAtODQwdjI0MGg3OHEyNSAwIDM2IDIyLjV0LTQgNDIuNUw1MTItMjgxcS02IDgtMTQuNSAxMnQtMTcuNSA0WiIvPjwvc3ZnPg==&logoColor=ffffff&labelColor=000000&color=333446)](https://github.com/MakD/AFinity/releases)
[![License](https://img.shields.io/github/license/MakD/AFinity?style=for-the-badge&logo=data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgLTk2MCA5NjAgOTYwIiBmaWxsPSJ3aGl0ZSI+PHBhdGggZD0iTTQ4MC00NDBxLTUwIDAtODUtMzV0LTM1LTg1cTAtNTAgMzUtODV0ODUtMzVxNTAgMCA4NSAzNXQzNSA4NXEwIDUwLTM1IDg1dC04NSAzNVptMCAzMjBMMjkzLTU4cS0yMCA3LTM2LjUtNVQyNDAtOTV2LTI1NHEtMzgtNDItNTktOTZ0LTIxLTExNXEwLTEzNCA5My0yMjd0MjI3LTkzcTEzNCAwIDIyNyA5M3Q5MyAyMjdxMCA2MS0yMSAxMTV0LTU5IDk2djI1NHEwIDIwLTE2LjUgMzJUNjY3LTU4bC0xODctNjJabTAtMjAwcTEwMCAwIDE3MC03MHQ3MC0xNzBxMC0xMDAtNzAtMTcwdC0xNzAtNzBxLTEwMCAwLTE3MCA3MHQtNzAgMTcwcTAgMTAwIDcwIDE3MHQxNzAgNzBaIi8+PC9zdmc+&logoColor=ffffff&labelColor=000000&color=665687)](https://github.com/MakD/AFinity/blob/master/LICENSE.md)
<a href="https://discord.com/channels/1381737066366242896/1422939582533730325"><img alt="Discord" src="https://img.shields.io/badge/AFinity-%20Jellyfin%20Community?&logo=discord&logoColor=white&style=for-the-badge&label=Jellyfin%20Community&labelColor=black&color=5865F2"></a>

[Download](#installation) • [Highlights](#highlights) • [Report Bug](https://github.com/MakD/AFinity/issues) • [Request Feature](https://github.com/MakD/AFinity/issues)

</div>

## Overview

AFinity is a native Jellyfin client for Android phones, tablets and TVs. It plays your movies, shows, music and live TV, and opens your books, comics and photos. It can also request new titles through Seerr, play audiobooks and podcasts from Audiobookshelf, show ratings and awards from outside sources, find missing subtitles, and run your Jellyfin server from your phone.

Everything beyond Jellyfin is optional and switched on per server and profile under **Settings > Connect Services**.

> [!IMPORTANT]
> **Requires Jellyfin 12.0 or newer and Android 14 or newer**, on phones, tablets, Android TV and Google TV. On Jellyfin 10.x, stay on [v0.10.10-beta](https://github.com/MakD/AFinity/releases/tag/v0.10.10-beta) until you upgrade.

## Highlights

### On the big screen

AFinity runs on Android TV and Google TV. It's the same app as on your phone, with screens made for the remote:

- Home with your own rows, and tabs along the top.
- Movies, shows, music with lyrics, Live TV with the full guide, Seerr requests and Audiobookshelf.
- Hold OK on a movie, show or episode to play it, mark it as watched or add it to your favourites or watchlist.
- Switch accounts from your profile picture.
- AFinity can be your TV's home screen, with your apps, HDMI inputs and the weather.

See [Install on a TV](#install-on-a-tv).

<p align="center">
  <img src="screenshots/tv_home.webp" width="92%" alt="Home screen on a TV">
</p>
<p align="center">
  <img src="screenshots/tv_movie_details.webp" width="48%" alt="Movie details on a TV">
  &nbsp;
  <img src="screenshots/tv_live_tv_guide.webp" width="48%" alt="TV guide on a TV">
</p>
<p align="center">
  <img src="screenshots/tv_request_details.webp" width="30%" alt="Requesting a movie on a TV">
  &nbsp;
  <img src="screenshots/tv_album.webp" width="30%" alt="Album page on a TV">
  &nbsp;
  <img src="screenshots/tv_music_player.webp" width="30%" alt="Music player with lyrics on a TV">
</p>

### A home screen you build yourself

Reorder, hide and add rows, or build your own from a library, genre, studio, collection, playlist or filter. Seasonal rows appear only within their date window. Your rows are saved to your Jellyfin account, so they also appear on your other phones, tablets and TVs. Ready-made rows include:

- **Watch Paths**: watch orders for 26 franchises, such as Marvel, the Arrowverse and Doctor Who. Follow one in release order, chronologically or by a shorter route, and see what's next and what your library is missing.
- **Universes & Sagas**: your movies and shows grouped into franchises, such as every Marvel or Star Wars title you own (needs Wikidata turned on).
- **All-Time Greats** and **Legendary Series**: the IMDb Top 250 movies and series in your library, in ranked order.
- **Popular Right Now** and **What Everyone's Bingeing**: titles trending worldwide that you already have.
- Watch Again, Because You Liked, highest rated, popular studios, and a Spotlight carousel with five content modes and three styles.

<p align="center">
  <img src="screenshots/home.webp" width="30%" alt="Home screen">
  &nbsp;
  <img src="screenshots/home_2.webp" width="30%" alt="Critics' Choice and Universes & Sagas rows">
  &nbsp;
  <img src="screenshots/franchise.webp" width="30%" alt="Franchise page">
</p>

### Two players: MPV and ExoPlayer

Switch between LibMPV and ExoPlayer. MPV sends video straight to the screen by default, with HDR when your display supports it, and both render ASS/SSA subtitles natively. Both players support:

- Trickplay previews and chapters.
- Skip buttons for intros, outros, recaps, previews and commercials, with countdown, cancel and undo.
- Custom seek steps, a sleep timer, picture-in-picture, keyboard shortcuts and SyncPlay.
- Streaming quality you can change mid-video, with the reason it's transcoding.

Chromecast gets AFinity's own remote for video, music and audiobooks.

<p align="center">
  <img src="screenshots/player.webp" width="48%" alt="Video player controls">
  &nbsp;
  <img src="screenshots/player_2.webp" width="48%" alt="Trickplay preview while scrubbing">
</p>

### Subtitles found for you

No subtitle in your language? Choose **Search online** in the player's subtitle menu. Results come from your server's subtitle plugins and from **TheSubtitleDB** (free, no account), tagged for hearing-impaired and AI-generated tracks. If your account can manage subtitles, the one you pick is saved to the server for every Jellyfin app; otherwise it's kept on the device.

<p align="center">
  <img src="screenshots/subtitle_search.webp" width="92%" alt="Online subtitle search in the player">
</p>

### Ratings, awards and where to watch

Item pages show IMDb, Rotten Tomatoes (with Certified Fresh and Verified Hot), Metacritic, Letterboxd and TMDB scores. They also show:

- Critic reviews.
- Award wins and nominations for films, shows and people from Wikidata, plus an awards summary from OMDb.
- Which services stream, rent or sell the title in your region.
- The well-known lists a title is on, such as the IMDb Top 250, the Criterion Collection or Oscar winners. Open a list to see which of its titles you have and which are missing.

"Starring...", "More in..." and **Not in your library** rows show what's missing from a collection or a person's filmography. Connect Seerr and you can request those titles straight from the row.

<p align="center">
  <img src="screenshots/movie_details.webp" width="23%" alt="Movie details">
  &nbsp;
  <img src="screenshots/movie_details_2.webp" width="23%" alt="Awards, where to watch, ratings and reviews">
  &nbsp;
  <img src="screenshots/person.webp" width="23%" alt="Person page with awards">
  &nbsp;
  <img src="screenshots/person_2.webp" width="23%" alt="Filmography and Not in your library">
</p>

### Music that goes further

The music player has:

- Word-by-word karaoke lyrics.
- Popular tracks ranked by **ListenBrainz** or **Last.fm** listeners.
- Radio and Instant Mix.
- Normalization gain and an equalizer.
- Separate Album Artists and Artists views.
- Music videos, linked to their artist and album.

A resizable home screen widget controls music, audiobooks and podcasts, with a Continue listening list. Playback resumes from Bluetooth headphones and from Android's media resume card.

<p align="center">
  <img src="screenshots/music_player.webp" width="23%" alt="Music player with lyrics">
  &nbsp;
  <img src="screenshots/artist.webp" width="23%" alt="Artist page with popular tracks">
  &nbsp;
  <img src="screenshots/music_video_page.webp" width="23%" alt="Music video page">
  &nbsp;
  <img src="screenshots/widget.webp" width="23%" alt="Audio widget on the home screen">
</p>

### Books and comics

Jellyfin Books libraries open in AFinity, with readers built in for EPUB, PDF and comic archives:

- EPUBs in pages or as one long scroll, with your choice of theme, text size and layout.
- Comics and PDFs by swiping or scrolling, left to right or right to left.
- Bookmarks, highlights, search inside a book, time left in the chapter and the book, and a page grid.
- Your reading position is saved to your server, so the Jellyfin web reader picks up where you left off.

When you finish a book, the next one in the series is a tap away. Books download for reading offline.

<p align="center">
  <img src="screenshots/book_page.webp" width="30%" alt="Book page">
  &nbsp;
  <img src="screenshots/epub_reader.webp" width="30%" alt="EPUB reader">
  &nbsp;
  <img src="screenshots/comic_reader.webp" width="30%" alt="Comic reader">
</p>

### Photos and home videos

Home Videos & Photos libraries open as a gallery, with folders and albums. Swipe through an album, zoom in with a pinch or a double tap, play a slideshow, or share a photo and save it to your phone. The info panel shows when and where a photo was taken, with the camera and exposure. Home videos play like any other video and can be downloaded.

<p align="center">
  <img src="screenshots/photo_album_optic.webp" width="30%" alt="Photo album">
  &nbsp;
  <img src="screenshots/photo_viewer.webp" width="30%" alt="Photo viewer">
  &nbsp;
  <img src="screenshots/photo_info.webp" width="30%" alt="Photo info panel">
</p>

### Requests through Seerr

With Seerr you can:

- Discover trending, popular and upcoming titles.
- Request movies and shows, including 4K and specials, with season, quality profile and root folder choices.
- Approve, decline or edit requests if your Seerr account is allowed to.
- Keep a watchlist that syncs both ways with Seerr's own watchlist.

Seerr results also show up in the app's search.

<p align="center">
  <img src="screenshots/request_screen.webp" width="30%" alt="Requests tab">
  &nbsp;
  <img src="screenshots/request_prompt.webp" width="30%" alt="Request dialog">
  &nbsp;
  <img src="screenshots/seerr_watchlist.webp" width="30%" alt="Seerr watchlist">
</p>

### Audiobooks and podcasts

Browse your Audiobookshelf libraries by series and genre. Book pages show narrators, an author card, your listening stats and Audible ratings. The player has chapters, bookmarks, a sleep timer, skip silence, volume boost and an equalizer. Podcasts play continuously in the episode order you choose. Downloads work offline, and progress syncs back when you reconnect.

Audiobooks in your Jellyfin libraries get their own pages and player too. A book made of several files plays as one, and your progress is saved to your server.

<p align="center">
  <img src="screenshots/audiobookshelf_screen.webp" width="30%" alt="Audiobookshelf home">
  &nbsp;
  <img src="screenshots/book_detail.webp" width="30%" alt="Audiobook details">
  &nbsp;
  <img src="screenshots/audiobook_player.webp" width="30%" alt="Audiobook player">
</p>

### Your server in your pocket

Admins get a Control Panel laid out like Jellyfin's dashboard. It covers:

- **Sessions:** see what's playing and whether it's transcoding, and remote-control any session.
- **Users and access:** permissions, parental controls and devices.
- **Libraries:** create them, change folders and options, and scan.
- **Server:** scheduled tasks, plugins, the activity log, a server log viewer, API keys, backups and server settings.

On any item you can also:

- Edit metadata and images, and Identify the item.
- Refresh metadata, or delete the item.
- Manage collections, people, music and lyrics.

<p align="center">
  <img src="screenshots/control_panel.webp" width="30%" alt="Control Panel overview">
  &nbsp;
  <img src="screenshots/admin_menu.webp" width="30%" alt="Item admin menu">
  &nbsp;
  <img src="screenshots/edit_images.webp" width="30%" alt="Edit Images">
</p>

### Live TV and recordings

Live TV includes:

- A TV guide with day picker, filters and colour-coded categories.
- Channel and programme pages.
- One-off and series recordings, with series options, padding and keep limits.

<p align="center">
  <img src="screenshots/live_tv.webp" width="30%" alt="Live TV">
  &nbsp;
  <img src="screenshots/live_tv_guide.webp" width="30%" alt="TV guide">
  &nbsp;
  <img src="screenshots/programme.webp" width="30%" alt="Programme page with record options">
</p>

### Offline when you need it

Download movies, episodes, whole series, collections, music, music videos, home videos, books and audiobooks. You can download the original file or a transcoded copy at a lower quality. When there's no connection, AFinity switches to an offline home screen built from your downloads.

## Works with

All optional. Turn any of them on under **Settings > Connect Services**:

- **[Seerr](https://github.com/seerr-team/seerr):** requests, Discover and a synced watchlist
- **[Audiobookshelf](https://github.com/advplyr/audiobookshelf):** audiobooks and podcasts
- **[MDBList](https://mdblist.com/)** *(free key)*: IMDb, Rotten Tomatoes, Metacritic and Letterboxd ratings
- **[TMDB](https://www.themoviedb.org/)** *(free key)*: critic reviews, Where to Watch, Not in your library, and top rated, popular and trending lists
- **[OMDb](https://www.omdbapi.com/)** *(free key)*: awards summary
- **[ListenBrainz](https://listenbrainz.org/)** *(free user token)*: popular tracks
- **[Last.fm](https://www.last.fm/api)** *(key, needs a Last.fm Pro subscription)*: popular tracks
- **[Wikidata](https://www.wikidata.org/):** award history, Universes & Sagas, Oscar lists
- **[TheSubtitleDB](https://thesubtitledb.org/):** online subtitle search

AFinity also uses these Jellyfin features when your server has them: media segments, trickplay, subtitle and lyrics plugins, SyncPlay and Live TV recording.

AFinity's watchlist follows the one [KefinTweaks](https://github.com/ranaldsgift/KefinTweaks) introduced: it uses the same Jellyfin "Likes" flag, so if KefinTweaks is installed, your watchlist is the same in AFinity and the Jellyfin web app.

**Libraries:** movies, shows, music, music videos, home videos & photos, books (EPUB, PDF and comics), audiobooks, collections, mixed libraries, playlists and Live TV. That's every Jellyfin library type, plus audiobooks and podcasts through Audiobookshelf.

## All features

Tap a section to expand it.

### Watch

<details>
<summary><b>Video playback</b></summary>

- Two switchable backends: LibMPV and ExoPlayer (with FFmpeg audio decoder)
- MPV with direct video output and HDR passthrough, or GPU output for shaders and tone mapping
- MPV options for hardware decoding, video and audio output, HDR output, tone mapping and HDR peak detection; in-app `mpv.conf` and `input.conf` editors
- Streaming quality with separate Wi-Fi and mobile limits, changeable mid-video, with the transcode reason shown
- Multiple audio, subtitle and version selection with language flags; preferred languages, optionally following your server settings
- Trickplay previews matched to the version you're playing
- Chapters with a chapter switcher and chapter-skip gesture
- Skip intros, outros, recaps, previews and commercials: off, button or auto-skip, with countdown, cancel and undo
- Custom seek steps (5-30 s), double-tap ripple, gesture controls for brightness, volume, seek and speed-up
- Keyboard shortcuts matching YouTube's web player
- Sleep timer with presets or End of item, fade out and extend
- Picture-in-picture with seek buttons, controls lock, zoom modes, playback speed and a stats overlay
- Configurable pause screen with details, ratings and cast
- Episode switcher and next-episode card
- SyncPlay watch groups
- Can be remote-controlled from other Jellyfin apps: play, pause, seek, volume and messages
- Media info sheet: container, codecs, HDR and Dolby Vision details, streams, and file path for admins

</details>

<details>
<summary><b>Subtitles</b></summary>

- Native ASS/SSA rendering with libass
- Online search from the player through server subtitle plugins and TheSubtitleDB
- Saved to the server when your account allows it, otherwise to the device; downloads keep theirs offline
- Labels for On your server, On this device and May be out of sync
- SDH preference and full styling: colour, size, position, alignment, outline, shadow, background, bold

</details>

<details>
<summary><b>Casting</b></summary>

- Chromecast with AFinity's own remote for video, music and audiobooks
- Audio, subtitle and quality choice, chapters, episode switching, 0.5x-2x speed
- HEVC and maximum bitrate options

</details>

<details>
<summary><b>Live TV</b></summary>

- Browse: TV Guide, Channels, Recordings, On Now, Shows, Movies, News, Sports
- Guide with day picker, sorting, favourites, categories and indicators (HD, Live, New, Premiere, Repeat)
- Programme and channel pages; long-press a channel to play it
- Record programmes or whole series with series options and padding
- Channel favourites, IPTV direct stream

</details>

<details>
<summary><b>Photos & home videos</b></summary>

- Gallery with folders and albums, search and Favorites
- Swipe through an album, pinch or double-tap to zoom, slideshow, share or save to your phone
- Screen-size first, full quality loaded in the background so zooming stays sharp
- Info panel: date taken, camera and exposure, resolution, location with Open in Maps
- Home videos play like any other video, download, and get their own Home row

</details>

### Listen

<details>
<summary><b>Music</b></summary>

- Browse by album, album artist, artist, genre and playlist with filters and saved sorting
- Synced and word-by-word karaoke lyrics; plain lyrics shown as text
- Popular tracks by ListenBrainz or Last.fm listeners, or by your own play count
- Radio, Instant Mix, queue management, normalization gain, equalizer and sleep timer
- More from this artist, More like this, MusicBrainz and AudioDB links
- Playlists: create and add from anywhere
- Music videos with the artist on every card, linked from artist and album pages, with a Home row and downloads
- Home screen widget with Continue listening, per-widget styling, and cast control
- Resume from the widget, Bluetooth headphones and Android's media resume card

</details>

<details>
<summary><b>Jellyfin audiobooks</b></summary>

- Own book pages and player for audiobooks in Jellyfin libraries
- A book split into several files shows as one and plays its parts in order
- Progress saved to your server; Continue Listening and Latest Audiobooks on Home
- Download a whole book; a partly downloaded one shows how many parts are saved

</details>

<details>
<summary><b>Audiobookshelf</b></summary>

- Home, Series and Libraries tabs, plus genre browsing
- Book pages with narrators, an author card, More by and Narrated by rows
- Chapters, bookmarks, sleep timer (including end of chapter), speed, skip silence, volume boost, equalizer
- Continuous podcast playback in your chosen episode order, with an Up Next card
- Listening stats, Audible ratings from your regional store
- Downloads and offline progress sync
- Shared mini player and widget with music

</details>

### Read

<details>
<summary><b>Books & comics</b></summary>

- Built-in readers for EPUB, PDF and comic archives
- EPUB: pages or one long scroll, themes, text size and layout, highlights
- Comics and PDFs: swipe or scroll, left to right or right to left
- Bookmarks, search inside a book, time left in the chapter and the book, page grid
- Next book in the series when you finish
- Reading position saved to your server and shared with the Jellyfin web reader; books marked read when you finish
- Book pages with series, authors and credits; Continue Reading and Latest Books on Home
- Downloads for offline reading, with a choice of where to save

</details>

### Discover

<details>
<summary><b>Home screen</b></summary>

- Reorder, hide and add rows; custom rows from a source with extra filters; seasonal rows
- Custom rows, hidden rows and Discovery settings sync between your devices through your Jellyfin account; TVs can turn rows on and off, and you edit them on your phone
- Watch Paths for 26 franchises: several watch orders, your progress, the characters you've met, requests for missing titles through Seerr, and saving a path as a playlist
- Universes & Sagas, All-Time Greats, Legendary Series, Popular Right Now, What Everyone's Bingeing
- Watch Again, Because You Liked, highest rated, popular studios, box set highlights
- Continue Reading, Continue Listening, Latest Books and Latest Audiobooks, plus rows for new home videos and music videos
- Spotlight carousel: Random, Recommended, Recently added, Collection or playlist, or Custom filter; Full-bleed, Peek or Inset style
- Merge Continue Watching and Next Up, with a Next Up age limit
- View All for every row; export, import, backup and restore of layout and settings

</details>

<details>
<summary><b>Discovery & detail pages</b></summary>

- Classic or Modern detail page layout
- Ratings from IMDb, Rotten Tomatoes, Metacritic, Letterboxd and TMDB; critic reviews; Wikidata and OMDb awards
- Where to Watch in your region
- Starring..., More in..., similar items, special features, additional parts and collection membership
- Not in your library rows for collections and people
- 45 curated lists under Included In, with rankings, sorting, a filter for what you have or miss, and requests through Seerr. TMDB lists need a TMDB key or Seerr, and Oscar lists need Wikidata
- Theme music on detail pages from your server's theme songs (Themerr and similar plugins): crossfades between titles, volume control, Wi-Fi only by default; off unless you turn it on
- Collections show everything in them, like Jellyfin web: movies, shows, episodes, videos, albums, artists, songs, books, photos, audiobooks, playlists and nested collections
- Play, shuffle and download whole collections; songs in a collection play as a queue
- Unified search across Jellyfin, Seerr and Audiobookshelf with type filters and library scoping
- Genre, studio, network and collection browsing; full filmographies
- Favourites, watchlist and a random picker

</details>

<details>
<summary><b>Seerr</b></summary>

- Discover trending, popular, upcoming, genre, studio and network lists in your Seerr language
- Request movies and shows, 4K and specials, with service, quality profile and root folder choices
- Request on behalf of another user, with their quota
- Approve, decline, edit and delete requests; live status everywhere in the app
- Seerr watchlist with two-way sync, and a Not in your library yet row on the Watchlist tab
- Sign in with Jellyfin, a local account or Quick Connect

</details>

### Offline

<details>
<summary><b>Downloads & offline</b></summary>

- Movies, episodes, seasons, series, collections, music, music videos, home videos, books and audiobooks
- Original or transcoded quality, with audio track choice and subtitle burn-in
- Poster grid by show, album and podcast, multi-select delete and a storage breakdown
- Wi-Fi-only downloads, automatic offline mode and an offline home screen
- Granular cache controls

</details>

### Manage

<details>
<summary><b>Server admin (Control Panel)</b></summary>

- Overview: pending restart, failed sign-ins, full disks, plugin problems
- Server storage and library stats
- Sessions with transcoding status and full remote control
- Users: create, rename, password, disable, delete, avatar, permissions, parental controls, sign-in hours
- Libraries: create, folders, options, images, scan
- Devices: rename and sign out
- Scheduled tasks with triggers and time limits
- Plugins: install, update, enable, disable, uninstall, repositories
- Activity log, server log viewer, API keys, backups
- General, Metadata, NFO, Display, Playback, Trickplay and Transcoding settings

</details>

<details>
<summary><b>Item admin</b></summary>

- Edit Metadata for every item type, including sort title, external IDs and field locks
- Edit Images per image type with provider filters, previews and backdrop reordering
- Identify movies, series, collections, albums (MusicBrainz) and people
- Refresh metadata, including trickplay images
- Delete with a clear summary of what goes
- Add to and remove from collections; edit people; edit and search lyrics

</details>

### App

<details>
<summary><b>Interface & accounts</b></summary>

- Material 3 with dark, light, system and AMOLED themes and dynamic colour
- Adaptive layouts for phones, tablets and foldables; navigation bar, rail or drawer with your libraries
- Card sizes, app fonts, in-app language picker, RTL layouts
- Multiple servers and users with quick switching, one-tap sign-in and Quick Connect
- Server discovery on your network, several addresses per server with identity checks, and local, remote, Tailscale and offline indicators
- Live updates over WebSocket: watched, favourite and artwork changes show everywhere at once
- In-app updates, log viewer and crash reports

</details>

## Installation

<p align="center">
  <a href="https://github.com/MakD/AFinity/releases/latest"><img src="https://img.shields.io/badge/Get%20it%20on-GitHub-181717?style=for-the-badge&logo=github&labelColor=000000" alt="Get it on GitHub"></a>&nbsp;<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.makd.afinity%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FMakD%2FAFinity%22%2C%22author%22%3A%22MakD%22%2C%22name%22%3A%22AFinity%22%2C%22supportFixedAPKURL%22%3Afalse%7D"><img src="https://img.shields.io/badge/Get%20it%20on-Obtainium-4A148C?style=for-the-badge&logo=obtainium&logoColor=white&labelColor=000000" alt="Get it on Obtainium"></a>
</p>

### Which file?

Each [release](https://github.com/MakD/AFinity/releases/latest) has two AFinity files, and the right one depends on your device. Check it with a device info app (look for ABI or instruction sets), or with [ADB](https://developer.android.com/tools/adb):

```bash
adb shell getprop ro.product.cpu.abilist
```

| Your device shows | File to download |
| --- | --- |
| A list that includes `arm64-v8a` | `afinity-v<version>-arm64-v8a-release.apk` |
| Only `armeabi-v7a` and `armeabi` | `afinity-v<version>-armeabi-v7a-release.apk` |

Can't check? Try one. If your device says the app isn't compatible or can't be installed, use the other.

### Install on a phone or tablet

Download the file from GitHub and open it, or add AFinity to Obtainium with the button above.

### Install on a TV

You need Android TV or Google TV with **Android 14 or newer**. AFinity isn't on the Play Store, so you install it from a file. Pick one of these ways:

**From your phone**

1. Install [Send files to TV](https://play.google.com/store/apps/details?id=com.yablio.sendfilestotv) from the Play Store on your phone and on your TV. Both need to be on the same network.
2. Download the AFinity file on your phone.
3. Open Send files to TV on the TV and choose **Receive**. On the phone, choose **Send**, then the file and your TV.
4. Open the file on the TV. If the TV asks, allow the app to install unknown apps, then open the file again.

**With the Downloader app**

1. Install [Downloader by AFTVnews](https://play.google.com/store/apps/details?id=com.esaba.downloader) from the Play Store on your TV.
2. On a phone or computer, copy the link of the AFinity file and paste it at [go.aftvnews.com](https://go.aftvnews.com/). You get a short number.
3. Enter that number in Downloader, then choose **Install** when the download is done.

**From a computer with ADB**

Turn on **Wireless debugging** in the TV's developer options and choose **Pair device with pairing code**. The TV shows the addresses and the code.

```bash
adb pair <TV address>:<pairing port>
adb connect <TV address>:<port>
adb install --user 0 afinity-v<version>-<arm64-v8a or armeabi-v7a>-release.apk
```

`--user 0` installs AFinity only for the TV's main profile. Without it, a TV with several profiles gets a copy on each one, and AFinity may not be able to install its own updates.

For updates, choose **Settings > Check for Updates** in AFinity. You don't need to repeat these steps.

To open AFinity with the Home button, see [AFinity as the home screen on Android TV](#afinity-as-the-home-screen-on-android-tv).

### Build from source

```bash
git clone https://github.com/MakD/AFinity.git
cd AFinity
bash setup-git.sh
./gradlew assembleRelease
```

AFinity uses a custom `.afinityignore` file for Git ignore patterns. `setup-git.sh` configures Git to use these rules for this repository only. This setup is required once per clone.

> **Note:** Without a `key.properties` file in the project root, release builds are signed with the debug key. They install fine, but can't update an official release: uninstall the official APK first.

## Getting started

1. Open AFinity. Servers on your network appear automatically, or enter your server's address.
2. Sign in with your Jellyfin account or Quick Connect.
3. The **Connect Services** screen offers Seerr, Audiobookshelf, API keys (TMDB, MDBList, OMDb, ListenBrainz, Last.fm), Wikidata and TheSubtitleDB. All of them are optional, and you can come back to them anytime under **Settings > Connect Services**.

### AFinity as the home screen on Android TV

On a TV, AFinity can open when you press Home. You find both ways under **Settings > AFinity as home screen**.

**The easy way (recommended).** This needs AFinity Home Button, a separate small app, so AFinity itself installs on phones without Play Protect blocking it. Download `afinity-home-button-v<version>-release.apk` from the same [release](https://github.com/MakD/AFinity/releases/latest) as AFinity and open it with a file manager on your TV, or install it from a computer with [ADB](https://developer.android.com/tools/adb):

```bash
adb install --user 0 afinity-home-button-v<version>-release.apk
```

Then turn AFinity Home Button on under Accessibility in the TV's settings, and switch it on in AFinity. The TV's own home stays installed and working, so the buttons on your remote keep working too. You may see it for a moment before AFinity opens. If the switch under Accessibility turns itself off again, run this once:

```bash
adb shell appops set com.makd.afinity.homebutton ACCESS_RESTRICTED_SETTINGS allow
```

Updates of AFinity don't touch AFinity Home Button, so it stays on. AFinity can't update it either: when a release has a newer version, download it and install it over the old one.

<details>
<summary><b>For advanced users: replace the TV's own home</b></summary>

This turns the TV's own home off, so it never shows up. You need a computer with ADB. First switch on **Replace the TV's own home** in AFinity. It shows the right commands for your TV. On Google TV they look like this:

```bash
# Choose AFinity, then press Home
adb shell cmd package set-home-activity --user 0 com.makd.afinity/com.makd.afinity.homebutton.HomeScreenActivity

# Only if the TV's own home still opens
adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx
adb shell pm disable-user --user 0 com.google.android.tungsten.setupwraith
```

The way back. Always run this before you uninstall AFinity, or your TV has no home screen left:

```bash
adb shell pm enable --user 0 com.google.android.apps.tv.launcherx
adb shell pm enable --user 0 com.google.android.tungsten.setupwraith
```

While the TV's own home is off, some things can stop working:

- **Buttons on the remote**, such as Netflix, YouTube, settings and inputs. You may need to remap them with an app such as [Button Mapper](https://play.google.com/store/apps/details?id=flar2.homebutton). HDMI inputs and the TV's settings are also in AFinity's top bar.
- Casting to the TV, and switching between Google accounts.
- On some Philips TVs the screen stays black and the TV restarts. Use the easy way there.

You do this at your own risk.

</details>

## Privacy

- **No tracking or analytics.**
- Your data stays on your device and your own servers.
- Outside services are used only after you turn them on, and each one receives only what it needs:
  - **MDBList, TMDB, OMDb and Last.fm:** the title's IDs or the artist's name, with your API key.
  - **ListenBrainz:** the artist's MusicBrainz ID, with your user token.
  - **Wikidata:** the IDs of the item you open, and of your library's movies and shows to group franchises. The Oscar lists are downloaded from here too.
  - **TheSubtitleDB:** the IMDb or TMDB ID, season and episode, and the language you pick.
  - **[Open-Meteo](https://open-meteo.com/)**, for the weather on a TV: the city name you search for, and the location of the city you choose.
- These lookups are on from the start, and none of them send anything about you:
  - **Audible ratings** on Audiobookshelf book pages: the book's ASIN goes to [Audnexus](https://audnex.us/).
  - **IMDb Top and trending rows:** public lists are downloaded from MDBList and Cinemeta and matched on your device.
  - **Curated lists:** public lists are downloaded from MDBList, and from TMDB or your Seerr if you've set one up, and matched on your device. When you open a list, posters of titles you don't have load from TMDB or Metahub. You can turn this off with **Show curated lists** under **Settings > Appearance**.
- None of these services receive your Jellyfin address, account or watch history. Like any web request, they do see your IP address.
- Update checks are off until you turn them on.
- The source code is open for full transparency.

## Technical stack

<div align="center">

![Android 14+](https://img.shields.io/badge/Platform-Android%2014+-3DDC84?style=for-the-badge&labelColor=000000&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=000000)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-3899EC?style=for-the-badge&logo=jetpackcompose&logoColor=white&labelColor=000000)
![Material 3](https://img.shields.io/badge/Design-Material%203-7F8CAA?style=for-the-badge&logo=materialdesign&logoColor=white&labelColor=000000)
![Jellyfin 12.x](https://img.shields.io/badge/Server-12.x-AA5CC3?style=for-the-badge&logo=jellyfin&logoColor=white&labelColor=000000)

</div>

- **Language**: Kotlin
- **UI**: Jetpack Compose + Material 3
- **Architecture**: MVVM with repositories, Hilt
- **Playback**: LibMPV, Media3 ExoPlayer with FFmpeg audio decoder, libass
- **Networking**: Jellyfin SDK, Retrofit, OkHttp
- **Images**: Coil with BlurHash
- **Storage**: Room, DataStore, Tink for encrypted credentials

## Contributing

Contributions are welcome, whether you write code, design or translate.

### Help translate

AFinity is translated on **[Weblate](https://hosted.weblate.org/projects/afinity-yet-another-jellyfin-client/)**. Pick your language, or start a new one, and translate in your browser. Changes sync back to this repository automatically.

### Code contributions

Run `bash setup-git.sh` once after cloning, then:

1. **Fork** the repository
2. **Create** a feature branch (`git checkout -b feature/AmazingFeature`)
3. **Commit** your changes (`git commit -m 'Add some AmazingFeature'`)
4. **Push** to the branch (`git push origin feature/AmazingFeature`)
5. **Open** a Pull Request

```bash
./gradlew assembleDebug   # build a debug APK
./gradlew installDebug    # build and install on a connected device
./gradlew ktfmtCheck      # formatting check run by CI
```

## Project stats

<div align="center">

![Alt](https://repobeats.axiom.co/api/embed/c0c6ab47b71fd258c83ab3175cb7df5845ff835d.svg "Repobeats analytics image")

<p align="center">
  <a href="https://star-history.com/#MakD/AFinity&Date"><picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://afinity-downloads.vercel.app/svg?repos=MakD/AFinity&type=date&metric=stars&theme=dark&legend=top-left" />
    <source media="(prefers-color-scheme: light)" srcset="https://afinity-downloads.vercel.app/svg?repos=MakD/AFinity&type=date&metric=stars&legend=top-left" />
    <img alt="Star History Chart" src="https://afinity-downloads.vercel.app/svg?repos=MakD/AFinity&type=date&metric=stars&legend=top-left" width="400" /></picture></a>
  <a href="https://afinity-downloads.vercel.app/#MakD/AFinity&type=date&legend=top-left"><picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://afinity-downloads.vercel.app/svg?repos=MakD/AFinity&type=date&theme=dark&legend=top-left&v=2" />
    <source media="(prefers-color-scheme: light)" srcset="https://afinity-downloads.vercel.app/svg?repos=MakD/AFinity&type=date&legend=top-left&v=2" />
    <img alt="Download History Chart" src="https://afinity-downloads.vercel.app/svg?repos=MakD/AFinity&type=date&legend=top-left&v=2" width="400" /></picture></a>
</p>

&nbsp;

![GitHub commit activity](https://img.shields.io/github/commit-activity/w/MakD/Afinity?style=for-the-badge&logo=data:image/svg%2bxml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHdpZHRoPSIyNCIgaGVpZ2h0PSIyNCIgdmlld0JveD0iMCAwIDI0IDI0IiBmaWxsPSJub25lIiBzdHJva2U9IiNmZmZmZmYiIHN0cm9rZS13aWR0aD0iMiIgc3Ryb2tlLWxpbmVjYXA9InJvdW5kIiBzdHJva2UtbGluZWpvaW49InJvdW5kIj48cG9seWxpbmUgcG9pbnRzPSIyMiAxMiAxOCAxMiAxNSAyMSA5IDMgNiAxMiAyIDEyIi8+PC9zdmc+&labelColor=000000&color=05668D)
![GitHub commits since latest release](https://img.shields.io/github/commits-since/Makd/Afinity/latest?sort=date&style=for-the-badge&logo=data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHdpZHRoPSIyNCIgaGVpZ2h0PSIyNCIgdmlld0JveD0iMCAwIDI0IDI0IiBmaWxsPSJub25lIiBzdHJva2U9IndoaXRlIiBzdHJva2Utd2lkdGg9IjIiIHN0cm9rZS1saW5lY2FwPSJyb3VuZCIgc3Ryb2tlLWxpbmVqb2luPSJyb3VuZCIgY2xhc3M9ImZlYXRoZXIgZmVhdGhlci1naXQtY29tbWl0Ij48Y2lyY2xlIGN4PSIxMiIgY3k9IjEyIiByPSI0Ij48L2NpcmNsZT48bGluZSB4MT0iMS4wNSIgeTE9IjEyIiB4Mj0iNyIgeTI9IjEyIj48L2xpbmU+PGxpbmUgeDE9IjE3LjAxIiB5MT0iMTIiIHgyPSIyMi45NiIgeTI9IjEyIj48L2xpbmU+PC9zdmc+&labelColor=000000&color=465775)
![GitHub Downloads (latest release)](https://img.shields.io/github/downloads/Makd/AFinity/latest/total?sort=date&style=for-the-badge&logo=data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHdpZHRoPSIyNCIgaGVpZ2h0PSIyNCIgdmlld0JveD0iMCAwIDI0IDI0IiBmaWxsPSJub25lIiBzdHJva2U9IndoaXRlIiBzdHJva2Utd2lkdGg9IjIiIHN0cm9rZS1saW5lY2FwPSJyb3VuZCIgc3Ryb2tlLWxpbmVqb2luPSJyb3VuZCIgY2xhc3M9ImZlYXRoZXIgZmVhdGhlci1kb3dubG9hZC1jbG91ZCI+PHBvbHlsaW5lIHBvaW50cz0iOCAxNyAxMiAyMSAxNiAxNyI+PC9wb2x5bGluZT48bGluZSB4MT0iMTIiIHkxPSIxMiIgeDI9IjEyIiB5Mj0iMjEiPjwvbGluZT48cGF0aCBkPSJNMjAuODggMTguMDlBNSA1IDAgMCAwIDE4IDloLTEuMjZBOCA4IDAgMSAwIDMgMTYuMjkiPjwvcGF0aD48L3N2Zz4=&labelColor=black&color=A3D78A)

[![Issues](https://img.shields.io/github/issues/MakD/AFinity?style=for-the-badge&logo=data:image/svg%2bxml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHdpZHRoPSIyNCIgaGVpZ2h0PSIyNCIgdmlld0JveD0iMCAwIDI0IDI0Ij48cGF0aCBmaWxsPSIjZmZmZmZmIiBkPSJNMTIgMWM2LjA3NSAwIDExIDQuOTI1IDExIDExcy00LjkyNSAxMS0xMSAxMVMxIDE4LjA3NSAxIDEyIDUuOTI1IDEgMTIgMVpNMi41IDEyYTkuNSA5LjUgMCAwIDAgOS41IDkuNSA5LjUgOS41IDAgMCAwIDkuNS05LjVBOS41IDkuNSAwIDAgMCAxMiAyLjUgOS41IDkuNSAwIDAgMCAyLjUgMTJabTkuNSAyYTIgMiAwIDEgMS0uMDAxLTMuOTk5QTIgMiAwIDAgMSAxMiAxNFoiLz48L3N2Zz4=&logoColor=ffffff&labelColor=000000&color=e94b3c)](https://github.com/MakD/AFinity/issues)
[![Pull Requests](https://img.shields.io/github/issues-pr/MakD/AFinity?style=for-the-badge&logo=data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHdpZHRoPSIyNCIgaGVpZ2h0PSIyNCIgdmlld0JveD0iMCAwIDI0IDI0IiBmaWxsPSJub25lIiBzdHJva2U9IndoaXRlIiBzdHJva2Utd2lkdGg9IjIiIHN0cm9rZS1saW5lY2FwPSJyb3VuZCIgc3Ryb2tlLWxpbmVqb2luPSJyb3VuZCIgY2xhc3M9ImZlYXRoZXIgZmVhdGhlci1naXQtcHVsbC1yZXF1ZXN0Ij48Y2lyY2xlIGN4PSIxOCIgY3k9IjE4IiByPSIzIj48L2NpcmNsZT48Y2lyY2xlIGN4PSI2IiBjeT0iNiIgcj0iMyI+PC9jaXJjbGU+PHBhdGggZD0iTTEzIDZoM2EyIDIgMCAwIDEgMiAydjciPjwvcGF0aD48bGluZSB4MT0iNiIgeTE9IjkiIHgyPSI2IiB5Mj0iMjEiPjwvbGluZT48L3N2Zz4=&labelColor=000000&color=f39c12)](https://github.com/MakD/AFinity/pulls)

</div>

[![Translation status](https://hosted.weblate.org/widget/afinity-yet-another-jellyfin-client/afinity/multi-auto.svg)](https://hosted.weblate.org/engage/afinity-yet-another-jellyfin-client/)

## Acknowledgments

AFinity stands on the shoulders of giants. Special thanks to:

- [Jellyfin](https://jellyfin.org/): the open source media server that makes it all possible
- [MPV](https://mpv.io/) and [mpv-build](https://github.com/edde746/mpv-build) by edde746 (Plezy)
- [Findroid](https://github.com/jarnedemeulemeester/findroid) and [libmpv-android](https://github.com/jarnedemeulemeester/libmpv-android) by Jarne Demeulemeester
- [jellyfin-client](https://github.com/klinker41/jellyfin-client) by Jake Klinker: the AFinity fork that added Android TV support
- [libass](https://github.com/libass/libass): subtitle rendering
- [Seerr](https://github.com/seerr-team/seerr): media discovery and requests
- [Audiobookshelf](https://github.com/advplyr/audiobookshelf): self-hosted audiobooks and podcasts
- [TMDB](https://www.themoviedb.org/), [MDBList](https://mdblist.com/), [OMDb](https://www.omdbapi.com/), [Wikidata](https://www.wikidata.org/), [ListenBrainz](https://listenbrainz.org/), [Last.fm](https://www.last.fm/), [Audnexus](https://audnex.us/) and [TheSubtitleDB](https://thesubtitledb.org/): ratings, awards, popularity and subtitles
- [jellyfin-doomsday](https://github.com/tjklint/jellyfin-doomsday) by tjklint: the watch orders behind Watch Paths
- [Silo](https://github.com/Silo-Server/silo-server): the idea for the curated lists
- [Open-Meteo](https://open-meteo.com/): weather data for the TV home screen

## Disclaimer

**AFinity does not support or condone piracy.** This application is designed solely for streaming media content that you personally own or have legal rights to access. AFinity includes no media content whatsoever. Any references, discussions, or support requests related to piracy or related tools are strictly prohibited and will be removed.

## License

This project is licensed under the **GPL-3.0 License**. See the [LICENSE](LICENSE.md) file for details.

## Support the project

AFinity is a personal project developed and maintained in my free time. If the app has improved your media experience, there are a few ways you can help:

### Community support

* **Star the project:** give us a ⭐ on GitHub. It helps others find the app.
* **Contribute:** bug reports and pull requests are always welcome.
* **Join the discussion:** share feedback or get help on our [Discord](https://discord.com/channels/1381737066366242896/1422939582533730325).

### Buy the developer a coffee

If you've spent hours enjoying your library through AFinity and want to show some appreciation, you can support my work here. It helps keep me fueled for those late-night coding sessions!

[![Support on Ko-fi](https://img.shields.io/badge/Support%20on-Ko--fi-FF5E5B?style=for-the-badge&logo=ko-fi&logoColor=white&labelColor=000000)](https://ko-fi.com/m0rph3us)
[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20Me%20a%20Coffee-FFDD00?style=for-the-badge&logo=buy-me-a-coffee&logoColor=white&labelColor=000000)](https://buymeacoffee.com/m0rphi)

*Every contribution, whether it's code, a bug report, a GitHub star, or a coffee, helps make AFinity better.*

---

**Made with ❤️ for the Jellyfin community**

*AFinity is an independent project and is not affiliated with Jellyfin, Audiobookshelf, Seerr, TMDB, MDBList, OMDb, Wikidata, ListenBrainz, Last.fm, Audnexus or TheSubtitleDB.*  
*Jellyfin is a trademark of the Jellyfin project.*

*AI usage: the poster art for the curated lists, such as Top Rated Movies and Oscar Winners, was generated with Gemini Nano Banana 3.*

---

**[Back to Top](#afinity---yet-another-jellyfin-client)**
