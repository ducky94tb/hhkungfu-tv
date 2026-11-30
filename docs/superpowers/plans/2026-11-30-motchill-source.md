# Phim TV v1.1.0 (Motchill source + native player) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add motchillko.com as a second source in the existing TV app, played in a native Media3 player, and release v1.1.0 that installed v1.0.x updates to.

**Architecture:** A `VideoSource` interface; `HhkSource` wraps today's hhkungfu code, `MotchillSource` adds a pure fixture-tested `MotchillParser`. Routes carry a source id. Motchill episodes play in `NativePlayerScreen` (ExoPlayer + PlayerView without controller, Compose overlay); embed servers reuse `EmbedWebView`.

**Tech Stack:** existing (Kotlin, Compose for TV, OkHttp 4.12, Jsoup) + `androidx.media3:media3-exoplayer`, `media3-exoplayer-hls`, `media3-ui` **1.11.1** (minCompileSdk 36 ✓).

**Spec:** `docs/superpowers/specs/2026-11-30-motchill-source-design.md`

## Global Constraints

- applicationId `com.hhkungfu.tvapp` and repo `ducky94tb/hhkungfu-tv` unchanged; app label "Phim TV".
- Source ids: `"hhk"` (HHKungfu), `"motchill"` (Motchill). Old history JSON without `source` = `"hhk"`.
- Motchill base `https://motchillko.com`; list URLs end with `/`; page N = `<list>/page/N/`; search `/?s=<q>`, page N `/page/N/?s=<q>`.
- Motchill sections (in order): Phim bộ `danh-sach/phim-bo`, Phim lẻ `danh-sach/phim-le`, Hoạt hình `danh-sach/hoat-hinh`, Chiếu rạp `danh-sach/phim-chieu-rap`, TV Shows `danh-sach/tv-shows`, Hàn Quốc `quoc-gia/han-quoc`, Trung Quốc `quoc-gia/trung-quoc`, Âu Mỹ `quoc-gia/au-my`, Nhật Bản `quoc-gia/nhat-ban`, Thái Lan `quoc-gia/thai-lan`.
- Seek: 10 s per press; held key acts on every 3rd repeat; step grows 10 s → 30 s (repeat ≥ 15) → 60 s (repeat ≥ 45).
- Resume only when saved position ≥ 30 s; a position within the last 60 s of the episode is saved as 0.
- HHKungfu behaviour (embed player, PlayerType servers) unchanged.

## Review Focus

- Single-film page (one episode "Full") → one track, one episode, plays (test in Task 1 with `watch_single.html`).
- Episode with only an embed server and no HLS → plays in WebView, not an error (test in Task 1: servers of `watch_single.html` include Embed; logic in Task 4 picks first playable).
- History written by v1.0.x (no `source`, no `positionMs`) still decodes and opens HHKungfu (test in Task 2).
- Motchill search with diacritics (test in Task 1 URLs).
- Second request of Motchill `detail()` (first watch page) failing → Detail shows error + "Thử lại", not an empty episode list (Task 3 VM uses one try around both fetches).

---

### Task 1: Source abstraction + Motchill parser/URLs + sources

**Files:** Create `data/source/VideoSource.kt`, `data/source/HhkSource.kt`, `data/source/MotchillParser.kt`, `data/source/MotchillSource.kt`, `data/source/Sources.kt`; Modify `data/Models.kt` (`MovieCard.source: String = "hhk"`). Test `test/.../data/source/MotchillParserTest.kt`, `MotchillUrlsTest.kt`. Fixtures `fixtures/motchill/*.html` (saved, scrubbed).

**Interfaces (Produces):**
```kotlin
data class SourceSection(val id: String, val title: String)
sealed interface StreamKind { data class Hls(val url: String, val subtitleUrl: String?) : StreamKind; data class Embed(val url: String) : StreamKind }
data class StreamServer(val label: String, val kind: StreamKind)
interface VideoSource {
  val id: String; val name: String; val sections: List<SourceSection>
  suspend fun list(sectionId: String, page: Int): Page<MovieCard>
  suspend fun search(query: String, page: Int): Page<MovieCard>
  suspend fun detail(slug: String): MovieDetail
  suspend fun servers(slug: String, ep: String): List<StreamServer>   // HhkSource: emptyList() (own player)
}
object MotchillUrls { const val BASE = "https://motchillko.com"; fun list(sectionId: String, page: Int): String; fun search(q: String, page: Int): String; fun movie(slug: String): String; fun watch(slug: String, ep: String): String }
object MotchillParser { fun parseList(html: String): Page<MovieCard>; fun parseMovie(html: String, slug: String): Pair<MovieDetail, String?> /* detail without tracks, first watch ep segment */; fun parseEpisodes(html: String): List<Track>; fun parseServers(html: String): List<StreamServer> }
object Sources { val all: List<VideoSource>; fun byId(id: String): VideoSource }   // byId falls back to HHKungfu
```
Motchill `Episode.ep` = watch segment (`tap-01-sv-0`, `tap-full-sv-0`), label `Tập 01` / `Full`; `Track.sv` = K from `-sv-K`, name from `.server-episode-block` without ":".

- [ ] Tests (RED): `MotchillUrlsTest`: list("danh-sach/phim-bo",1)=`https://motchillko.com/danh-sach/phim-bo/`, page 2 → `…/danh-sach/phim-bo/page/2/`; search("người yêu",1)=`https://motchillko.com/?s=ng%C6%B0%E1%BB%9Di+y%C3%AAu`, page 3 → `https://motchillko.com/page/3/?s=…`; watch("100-ngay-lua-doi","tap-01-sv-0")=`…/xem-phim/100-ngay-lua-doi/tap-01-sv-0/`. `MotchillParserTest`: list fixture → ≥15 unique cards, first has slug without `/`, absolute https poster, non-blank badge, `source=="motchill"`, hasNextPage; `parseMovie(movie_series)` → title "100 Ngày Lừa Dối", originalTitle "100 Days Of Deception (2026)", poster absolute, description starts "Khao khát tự do", first ep "tap-01-sv-0"; `parseEpisodes(watch_series_ep1)` → 1 track "Vietsub" sv 0, 16 episodes, first `Episode("Tập 01","tap-01-sv-0")`; `parseEpisodes(watch_single)` → `[Track("Vietsub",0,[Episode("Full","tap-full-sv-0")])]`; `parseServers(watch_series_ep1)` → labels VIP #1, VIP #2, VIP #3; #1 Hls kvp726 no subtitle, #2 Hls with `.vtt`, #3 Embed; `parseServers(watch_single)` → [Hls, Embed].
- [ ] Run → FAIL; implement (Jsoup, absolute URLs via base); run → PASS; full suite green; commit `feat: source abstraction and Motchill parser`.

### Task 2: History with source and position

**Files:** Modify `data/HistoryStore.kt`; Test `HistoryCodecTest.kt`.
**Produces:** `HistoryEntry(... , val source: String = "hhk", val positionMs: Long = 0)`; `HistoryStore.get(source: String, slug: String)`; upsert key = (source, slug). Pure: `fun resumePositionMs(savedMs: Long): Long` (≥ 30 000 else 0) and `fun positionToSave(posMs: Long, durationMs: Long): Long` (0 if `durationMs > 0 && posMs >= durationMs - 60_000`) in `data/PlaybackPosition.kt`.
- [ ] Tests (RED): v1.0.x JSON `[{"slug":"a","title":"T","poster":"p","ep":"tap-1","epLabel":"Tập 1","sv":1,"updatedAt":1}]` decodes with source "hhk", positionMs 0; same slug in two sources keeps both; resume/save thresholds (29 999→0, 30 000→30 000; pos 59 min of 60 → 0; unknown duration → pos).
- [ ] Implement; suite green; commit `feat: history per source with playback position`.

### Task 3: Home tabs, Search/Detail per source, routing

**Files:** Modify `ui/home/*`, `ui/search/SearchScreen.kt`, `ui/detail/*`, `ui/AppNav.kt`, `ui/player/PlayerViewModel.kt` (history `source="hhk"`), `res/values/strings.xml` ("Phim TV"), `data/UiPrefs.kt` (new: last source id).
**Consumes:** Task 1 `Sources`, Task 2 `HistoryStore.get(source, slug)`.
**Produces routes:** `home`, `search/{source}`, `detail/{source}/{slug}`, `player/{slug}/{postId}/{sv}/{ep}` (HHK, unchanged), `watch/{source}/{slug}/{sv}/{ep}` (native).
- Home: tab buttons per source (selected = accent), rows = selected source's sections via `Pager`; "Đang xem" = all history, card click → `detail/{entry.source}/{slug}`. Pagers per source created lazily and kept in the VM.
- Detail VM: `source.detail(slug)` inside one try (Review Focus 5); play → HHK route for "hhk", `watch/…` otherwise. `playTargetFor` unchanged.
- [ ] Existing tests still pass + `./gradlew :app:assembleDebug`; commit `feat: source tabs on Home; search and detail per source`.

### Task 4: Native player

**Files:** Create `ui/player/NativePlayerScreen.kt`, `ui/player/NativePlayerViewModel.kt`, `ui/player/SeekStep.kt`; Modify `ui/player/PlayerKeys.kt` (if needed), `gradle/libs.versions.toml` + `app/build.gradle.kts` (media3 1.11.1); Test `SeekStepTest.kt`.
**Produces:** `fun seekStepMs(repeatCount: Int): Long` (10 000 / 30 000 from 15 / 60 000 from 45).
- VM: load detail + `servers(slug, ep)`; server index = last chosen for source (fallback first); expose `server`, `episodes`, `next()/prev()`, `goTo`, `selectServer`, error message; `savePosition(pos, dur)` → history with `positionToSave`.
- Screen: ExoPlayer (HLS media source, UA header), `PlayerView(useController=false)`; subtitle via `MediaItem.SubtitleConfiguration` (text/vtt, default on); keys: OK toggle, ←/→ seek `seekStepMs`, ↑/↓/Menu overlay; overlay = title, progress bar (focusable; ←/→ scrub), Tập trước/Tập sau, server buttons, Phụ đề Bật/Tắt (only if subtitle), auto-hide 5 s; save position every 10 s + on dispose; start at `resumePositionMs`; STATE_ENDED → next episode; player error → message + overlay with servers. Embed server → `EmbedWebView` + existing controller keys.
- [ ] `SeekStepTest` RED→GREEN; build; commit `feat: native Media3 player for Motchill`.

### Task 5: Emulator verification + release

- [ ] Install release-signed build over v1.0.2 on `tv34`; verify: tabs, Motchill rows/search/detail, play VIP #1 (frames change), seek (time label), overlay, subtitle toggle on VIP #2, embed VIP #3, resume after Back, HHKungfu still plays.
- [ ] Final review (fresh reviewer), fix Important+, tag `v1.1.0` with notes, verify release asset.
