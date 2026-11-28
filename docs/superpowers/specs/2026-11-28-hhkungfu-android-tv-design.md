# HHKungfu TV — Android TV app design

Date: 2026-11-28
Status: approved (approach A)

## Intent

The user wants to watch the Chinese 3D animation series on https://hhkungfu.ee/ on their
Android TV / TV box using the remote, instead of fighting the site's mouse/touch UI in a TV
browser. Success = open the app, pick a show with the D-pad, press OK on an episode, and it
plays full screen; next time, jump straight back to where they left off.

## Goals

- Browse: Home rows (Mới cập nhật, Hoàn thành, Top xem nhiều, one row per genre), infinite
  paging per row.
- Search by name (on-screen keyboard).
- Movie detail: poster, title, original title, genres, status, latest-episode label,
  description, episode grid, "Xem tiếp Tập X" button, audio track (Vietsub / Thuyết Minh)
  and server (1080P V1/V2, 4K V1/V2) choice.
- Full-screen player with remote control: OK = play/pause, Left/Right = show
  previous/next-episode controls, Back = leave player.
- Local watch history ("Đang xem" row on Home, resume last episode per show).
- Runs on Android 6.0+ (API 23 — current Compose/TV Material minimum), leanback launcher icon/banner, sideloadable debug APK.

## Non-goals

- Downloading videos, accounts/login, comments, ratings, bookmarks synced to the site.
- Extracting direct stream URLs. The embed host (`streamfree.vip`) deliberately protects its
  stream (freezes MediaSource/SourceBuffer); the app plays the host's own embed player, as the
  site does. Do not attempt to bypass this.
- Samsung Tizen / LG webOS, phone UI, Play Store publishing.

## Anti-goals

- Showing the site's ads/popups inside the app UI (only the embed player is ever loaded in a
  WebView, never a full site page).
- Any screen that needs touch or a mouse to operate.

## Approaches considered

- **A. Native Kotlin + Compose for TV, scrape HTML, play via embed in WebView — chosen.**
  Best remote UX, no site ads. Cost: parsers break if the site changes HTML; mitigated by
  keeping all parsing in one module with fixture tests.
- B. WebView wrapping the whole site — cheapest, but small touch targets, ads, poor D-pad UX.
- C. HTML/JS TV UI inside a WebView shell — portable to Tizen/webOS, but hand-rolled focus
  handling and more glue; the user only needs Android TV.

## Site facts (verified 2026-11-28)

Site is WordPress + HaLim movie theme. All pages are server-rendered HTML.

- List pages, 16 items each, paginate with `/page/N`:
  `/moi-cap-nhat`, `/hoan-thanh`, `/top-xem-nhieu`, `/category/<slug>`, search `/?s=<q>`
  (search pages: `/page/N/?s=<q>`). Genres from nav: hai-huoc, hien-dai, kiem-hiep,
  luyen-cap, ova, trung-sinh, tu-tien, xuyen-khong.
- List item: `article.thumb a.halim-thumb[href,title]`, `img.film-poster-img[src]`,
  `span.status`, `span.episode` (e.g. "Tập 202 [4K]"), `h2.entry-title`, `p.original_title`.
- Movie page `/<slug>`: `.movie-detail h1.entry-title`, `h2.org_title`, `.list_cate a`,
  `.hh3d-new-ep .new-ep`, `.hh3d-info` (Tình trạng), `.movie-poster img`,
  description `.video-item.halim-entry-box article`.
  Episodes: `.halim-server` blocks, each with `.halim-server-name` ("#Vietsub",
  "#Thuyết Minh:") and `a[data-post-id][data-ep][data-sv][href][title]`, newest first.
- Player: `GET https://hhkungfu.ee/player/player.php?action=dox_ajax_player&post_id=<id>&chapter_st=<ep>&type=<type>&sv=<sv>`
  with a Referer of the site returns `<iframe src="https://streamfree.vip/embed/...">`.
  Types (labels): `tiktik` (1080P V1), `pro` (1080P V2), `vip4k` (4K V1), `vip4kv2` (4K V2).
  Site currently recommends V2 → default type `pro`.

## Design

- **Stack:** Kotlin, Jetpack Compose + `androidx.tv:tv-material`, OkHttp, Jsoup, Coil for
  images, kotlinx.coroutines, DataStore/SharedPreferences (JSON) for history. Single
  activity, simple state-hoisted screens, Navigation Compose.
- **Data layer (`data/`):** `HhkClient` (OkHttp, desktop UA, site Referer, base URL
  constant), `HhkParser` (pure functions: html string → models), `HhkRepository`
  (paging, player resolution), `HistoryStore`.
  Models: `MovieCard(slug,title,originalTitle,poster,badge,status)`,
  `MovieDetail(postId,slug,title,originalTitle,poster,genres,status,latest,description,tracks)`,
  `Track(name,sv,episodes)`, `Episode(label,ep)`, `HistoryEntry(slug,title,poster,ep,epLabel,sv,updatedAt)`.
- **Screens:** Home (rows; "Đang xem" first when history exists; Search button at top),
  Search, Detail, Player.
- **Player:** resolve iframe src via player.php, load it in a full-screen WebView
  (JS + DOM storage on, autoplay without user gesture, `referrerPolicy` → send site Referer
  via `loadDataWithBaseURL` with a wrapping `<iframe>` whose base URL is the site, so the
  embed sees hhkungfu.ee as referrer). Block navigations/popups away from the embed host.
  OK → dispatch a tap to the WebView center (toggles the embed player). Left/Right → show
  overlay with Tập trước / Tập sau / server switch; Back closes overlay, then the player.
  Save history when playback starts.
- **Errors:** network/parse failures show a message with a "Thử lại" button; empty
  rows are hidden.

## Left to the builder

Exact visuals (dark theme, red accent like the site), card sizes, banner art, package name
(`ee.hhkungfu.tv` style is fine, but avoid claiming to be the official site's app: app label
"HHKungfu TV").
