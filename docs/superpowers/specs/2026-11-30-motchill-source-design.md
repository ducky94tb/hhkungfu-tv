# Phim TV v1.1.0 — second source (motchillko.com) + native player

Date: 2026-11-30
Status: approved

## Intent

The user wants to watch films from https://motchillko.com/ on the same Android TV app they already
use for hhkungfu.ee, with the remote. They chose to merge it into the existing app (one app, one
update channel) rather than ship a second app.

## Goals

- Two sources in one app: **HHKungfu** (existing behaviour unchanged) and **Motchill**.
- Home: source tabs at the top (remember the last one); each source has its own rows; one shared
  "Đang xem" row across sources. Search works on the selected source.
- Motchill playback in a **native Media3/ExoPlayer** player (the site exposes direct `.m3u8` links):
  OK = play/pause; ←/→ = seek 10 s (hold = accelerating seek); ↑/↓ = controls overlay with a
  focusable progress bar (←/→ on it scrubs anywhere), Tập trước / Tập sau, server switch, subtitles
  on/off; resume from the saved position.
- Motchill servers: VIP #1 (HLS, default), VIP #2 (HLS + `.vtt` subtitle), VIP #3 (embed iframe →
  existing WebView player). If one fails, say so and offer the others.
- Existing history entries keep working (they belong to HHKungfu).
- App label becomes **"Phim TV"**; applicationId `com.hhkungfu.tvapp` and the GitHub repo stay, so
  installed v1.0.x updates normally to v1.1.0.

## Non-goals

- Changing the HHKungfu player (its embed host blocks direct links — stays WebView).
- Downloads, accounts, comments, ad blocking inside embed players.
- Renaming the repo or the package.

## Anti-goals

- Loading full site pages (with their popups/ads) in a WebView.
- Breaking the update path for the user's installed app.

## Approaches considered

- **Merge as a second source with a source abstraction — chosen.** One UI/updater/history; future
  sites are one new source.
- Separate "Motchill TV" app from a copy of the code — duplicated code, two apps to maintain.

## Site facts (verified 2026-11-30)

- WordPress, theme `ophim-theme-motchill-wp`. Lists, ~17 shows/page, `/page/N/`, 404 past the end:
  `/danh-sach/{phim-bo,phim-le,hoat-hinh,phim-chieu-rap,tv-shows}/`, `/quoc-gia/<slug>/`
  (han-quoc, trung-quoc, au-my, nhat-ban, thai-lan, …). Search `/?s=<q>` (`/page/N/?s=<q>`).
- List card: `.list-films li.item` → `span.label` (e.g. "Tập 3 Vietsub", "Hoàn Tất (9/9) …"),
  `a[href=/phim/<slug>/][title]`, `img.img-film[data-original]` (relative URL).
- Movie `/phim/<slug>/`: `h1 .title`, `h2 .real-name`, `.dinfo` (Trạng thái, Thời lượng, Quốc gia,
  Thể loại …), `.poster img[src]` (relative), description `#info-film .tab`, button
  `a.btn-stream-link[href=/xem-phim/<slug>/tap-01-sv-0/]`. No episode list here.
- Watch `/xem-phim/<slug>/tap-NN-sv-K/`: episode groups `.server-episode-block` ("Vietsub:") followed by
  `.list-episode a[href]` (labels "01", "02"…, `class=current`). Servers:
  `a.streaming-server[data-link][data-type=m3u8|embed][data-source][data-subtitle?]` labelled
  "VIP #1/#2/#3". Streams open without Referer. VIP #2 segments are served with a `.png` name —
  playability by ExoPlayer must be verified.

## Design

- **Source abstraction** (`data/source/`): `interface VideoSource { id, name, sections, list(section,
  page), search(q, page), detail(slug), servers(detail, episode): List<StreamServer> }`.
  `StreamServer(label, kind = Hls(url, subtitle?) | Embed(url))`. `HhkSource` wraps the existing
  parser/repository (its one "server" set = the 4 player types resolved to Embed). `MotchillSource`
  + `MotchillParser` (pure, fixture-tested). Sections are data per source.
- **Models**: `MovieCard` and `MovieDetail` gain nothing source-specific; routes carry `sourceId`.
  For Motchill, `detail()` fetches the movie page plus its first watch page (episodes); `postId` is
  unused (0).
- **History**: `HistoryEntry` gains `source` (default `"hhk"` so old JSON decodes) and `positionMs`
  (default 0). Key = source + slug.
- **Home**: tab row (HHKungfu | Motchill) above the rows; last tab in SharedPreferences; "Đang xem"
  row shows all sources (card opens the right source).
- **Player routing**: Detail → `player/{source}/{slug}/{sv}/{ep}`. HHKungfu → existing PlayerScreen.
  Motchill → `NativePlayerScreen` (Hls) or the existing embed WebView (Embed server).
- **Native player**: Media3 1.11.1 (`exoplayer`, `exoplayer-hls`, `ui` PlayerView without its own
  controller). Pure key mapping reused/extended for: hold acceleration (10 s → 30 s → 60 s steps by
  repeat count), progress-bar scrubbing, overlay. Saves `positionMs` every ~10 s and on exit; resumes
  if the saved position is > 30 s and < duration − 60 s.
- **Errors**: network/parse errors per row with "Thử lại"; player error → message + server buttons.

## Left to the builder

Visual details of the tab row and progress bar; exact acceleration thresholds; which country rows to
show on Motchill Home (proposal: Phim bộ, Phim lẻ, Hoạt hình, Chiếu rạp, TV Shows, Hàn Quốc, Trung
Quốc, Âu Mỹ, Nhật Bản, Thái Lan).
