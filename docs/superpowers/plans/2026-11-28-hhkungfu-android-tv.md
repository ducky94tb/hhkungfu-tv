# HHKungfu TV Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A sideloadable Android TV app that browses hhkungfu.ee with the remote and plays episodes full screen through the site's embed player.

**Architecture:** Single-activity Compose-for-TV app. A pure `HhkParser` turns site HTML into models (tested against saved real pages); `HhkRepository` fetches with OkHttp and builds URLs; screens (Home, Search, Detail, Player) hold simple state from the repository; Player loads the `streamfree.vip` embed in a WebView wrapped in an iframe whose base URL is the site.

**Tech Stack:** Kotlin, AGP 9.1.0 (built-in Kotlin) + Gradle 9.3.1, JDK 17 (`/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home`), Compose BOM 2026.11.01, `androidx.tv:tv-material:1.1.0`, navigation-compose 2.10.2, OkHttp 5.5.0, Jsoup 1.22.2, Coil 3.3.0 (`coil-compose` + `coil-network-okhttp`), kotlinx-serialization-json 1.13.0, coroutines 1.11.0, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-11-28-hhkungfu-android-tv-design.md`

## Global Constraints

- `minSdk 23`, `targetSdk 36`, `compileSdk` = lowest installed platform (36 or 37) that the dependencies' AAR metadata accepts.
- Package `ee.hhkungfu.tv` is NOT used; package/applicationId `com.hhkungfu.tvapp`, app label "HHKungfu TV" (never presented as the official site's app).
- Manifest: `android.software.leanback` required=false, `android.hardware.touchscreen` required=false, `LEANBACK_LAUNCHER` intent filter, `android:banner` 320x180, `usesCleartextTraffic=false`, INTERNET permission.
- Base URL constant `https://hhkungfu.ee`; desktop Chrome User-Agent; `Referer: https://hhkungfu.ee/` on every request.
- Player types/labels exactly: `tiktik`="1080P V1", `pro`="1080P V2" (default), `vip4k`="4K V1", `vip4kv2`="4K V2".
- Never load a full hhkungfu.ee page in a WebView; never try to extract direct stream URLs.
- All UI text Vietnamese; dark theme, accent `#E50914`-ish red.
- Every screen fully operable with D-pad + OK + Back.

## Review Focus

- Show with only a trailer / zero episodes → Detail shows "Chưa có tập phim", no crash (test in Task 2 with `vu-dong-can-khon-phan-7` fixture).
- Show with a single track (no Thuyết Minh) → track selector hidden; history `sv` falls back to the first track (test in Task 2 / logic in Task 5).
- Search text with Vietnamese diacritics and spaces → correctly URL-encoded (`Tiên nghịch` → `?s=Ti%C3%AAn+ngh%E1%BB%8Bch`) (test in Task 3).
- Last page / page past the end → paging stops (`hasNextPage=false`, no repeated requests) (test in Task 2 and Task 3).
- `player.php` returns no iframe for a type → Player shows "Server này chưa có tập, thử server khác" with the server switch focused (test in Task 2: `parsePlayerIframe("")` returns null).

---

### Task 1: Project scaffold that builds a TV APK

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/*` (copy wrapper for 9.3.1), `gradlew`, `local.properties` (`sdk.dir=~/Library/Android/sdk`), `.gitignore`
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/hhkungfu/tvapp/MainActivity.kt`, `app/src/main/res/drawable/banner.xml` (vector/shape banner with "HHKungfu TV"), `app/src/main/res/mipmap-*/ic_launcher` (adaptive icon), `app/src/main/res/values/strings.xml`, `themes.xml`

- [ ] **Step 1:** `git init`, write the files above. `MainActivity` (ComponentActivity) sets Compose content showing "HHKungfu TV" text.
- [ ] **Step 2:** Build. Run: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ./gradlew :app:assembleDebug`
  Expected: `BUILD SUCCESSFUL`, `app/build/outputs/apk/debug/app-debug.apk` exists. If AAR metadata demands a higher compileSdk, raise it and rebuild.
- [ ] **Step 3:** Commit `chore: scaffold Android TV project`.

### Task 2: Models and HTML parser

**Files:**
- Create: `app/src/main/java/com/hhkungfu/tvapp/data/Models.kt`, `data/HhkParser.kt`
- Create fixtures (real pages fetched with curl, desktop UA): `app/src/test/resources/fixtures/home.html`, `list_moi_cap_nhat.html`, `list_last_page.html` (a page past the end, e.g. `/hoan-thanh/page/999`), `movie_tien_nghich.html`, `movie_trailer_only.html` (`/vu-dong-can-khon-phan-7`), `player_pro.html` (player.php response)
- Test: `app/src/test/java/com/hhkungfu/tvapp/data/HhkParserTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  data class MovieCard(val slug: String, val title: String, val originalTitle: String?, val poster: String, val badge: String?, val status: String?)
  data class Episode(val label: String, val ep: String)            // ("Tập 168", "tap-168")
  data class Track(val name: String, val sv: Int, val episodes: List<Episode>)   // name without '#' and ':'
  data class MovieDetail(val postId: Int, val slug: String, val title: String, val originalTitle: String?, val poster: String,
                         val genres: List<String>, val status: String?, val latest: String?, val description: String, val tracks: List<Track>)
  data class Page<T>(val items: List<T>, val hasNextPage: Boolean)
  object HhkParser {
    fun parseList(html: String): Page<MovieCard>
    fun parseDetail(html: String, slug: String): MovieDetail
    fun parsePlayerIframe(html: String): String?
  }
  ```

- [ ] **Step 1: Write failing tests**
  - `parseList_moiCapNhat`: 16 items; first item has non-blank slug (no host, no slashes), title, poster starting `https://`; `hasNextPage == true`.
  - `parseList_lastPage`: `items.isEmpty()` and `hasNextPage == false`.
  - `parseDetail_tienNghich`: `postId == 991`, `title == "Tiên Nghịch"`, `originalTitle == "Xian Ni"`, `genres == listOf("Kiếm Hiệp","Luyện Cấp","Tu Tiên")`, `status == "Đang chiếu"`, tracks names `["Vietsub","Thuyết Minh"]` with sv `[1,2]`, first Vietsub episode `Episode("Tập 168","tap-168")` (values as of fixture date — assert what the fixture contains), description starts with "Tiên Nghịch là phim".
  - `parseDetail_trailerOnly`: does not throw; `tracks.all { it.episodes.isEmpty() } || tracks.isEmpty()`.
  - `parsePlayerIframe_pro`: returns string starting `https://streamfree.vip/embed/`; `parsePlayerIframe("")` returns null.
- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests '*HhkParserTest*'` → FAIL (unresolved references).
- [ ] **Step 3:** Implement with Jsoup using the selectors listed in the spec's "Site facts". `hasNextPage` = page contains a pagination link to the next page (`a.next` or `link[rel=next]`). Slug = path of the movie URL without leading/trailing `/`.
- [ ] **Step 4:** Run tests → PASS.
- [ ] **Step 5:** Commit `feat: parse hhkungfu list, detail and player pages`.

### Task 3: Network client, repository, history store

**Files:**
- Create: `data/Urls.kt`, `data/HhkRepository.kt`, `data/HistoryStore.kt`
- Test: `app/src/test/java/com/hhkungfu/tvapp/data/UrlsTest.kt`, `HistoryCodecTest.kt`

**Interfaces:**
- Consumes: Task 2 models and `HhkParser`.
- Produces:
  ```kotlin
  enum class Section(val title: String, val path: String)  // MOI_CAP_NHAT("Mới cập nhật","moi-cap-nhat"), HOAN_THANH("Hoàn thành","hoan-thanh"), TOP("Top xem nhiều","top-xem-nhieu"), plus genres: TU_TIEN("Tu Tiên","category/tu-tien"), KIEM_HIEP, LUYEN_CAP, XUYEN_KHONG, TRUNG_SINH, HIEN_DAI, HAI_HUOC, OVA
  enum class PlayerType(val id: String, val label: String)  // TIKTIK("tiktik","1080P V1"), PRO("pro","1080P V2"), VIP4K("vip4k","4K V1"), VIP4KV2("vip4kv2","4K V2")
  object Urls { fun list(section: Section, page: Int): String; fun search(query: String, page: Int): String; fun movie(slug: String): String
               fun player(postId: Int, ep: String, sv: Int, type: PlayerType): String }
  class HhkRepository(client: OkHttpClient) { suspend fun list(section: Section, page: Int): Page<MovieCard>; suspend fun search(q: String, page: Int): Page<MovieCard>
               suspend fun detail(slug: String): MovieDetail; suspend fun embedUrl(postId: Int, ep: String, sv: Int, type: PlayerType): String? }
  @Serializable data class HistoryEntry(val slug: String, val title: String, val poster: String, val ep: String, val epLabel: String, val sv: Int, val updatedAt: Long)
  object HistoryCodec { fun encode(list: List<HistoryEntry>): String; fun decode(json: String?): List<HistoryEntry>; fun upsert(list: List<HistoryEntry>, e: HistoryEntry): List<HistoryEntry> }
  class HistoryStore(context: Context) { fun all(): List<HistoryEntry>; fun get(slug: String): HistoryEntry?; fun save(e: HistoryEntry) }  // SharedPreferences "history", key "entries"
  ```

- [ ] **Step 1: Write failing tests**
  - `Urls.list(MOI_CAP_NHAT,1) == "https://hhkungfu.ee/moi-cap-nhat"`, page 2 → `".../moi-cap-nhat/page/2"`.
  - `Urls.search("Tiên nghịch",1) == "https://hhkungfu.ee/?s=Ti%C3%AAn+ngh%E1%BB%8Bch"`, page 3 → `"https://hhkungfu.ee/page/3/?s=Ti%C3%AAn+ngh%E1%BB%8Bch"`.
  - `Urls.player(991,"tap-168",1,PRO) == "https://hhkungfu.ee/player/player.php?action=dox_ajax_player&post_id=991&chapter_st=tap-168&type=pro&sv=1"`.
  - `HistoryCodec`: decode(null) and decode("garbage") → empty list; upsert replaces same slug and puts it first; list capped at 50; encode→decode round-trips.
- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest` → FAIL.
- [ ] **Step 3:** Implement. Repository runs OkHttp on `Dispatchers.IO`, throws `IOException` on non-2xx; OkHttp client adds UA + Referer via an interceptor and is shared with Coil. HistoryStore keeps SharedPreferences details out of the codec.
- [ ] **Step 4:** Run tests → PASS. Also run a one-off live sanity check (not a committed test): `curl` the URLs from the tests return 200.
- [ ] **Step 5:** Commit `feat: repository, URLs and watch history`.

### Task 4: TV browsing UI (Home, Search, Detail)

**Files:**
- Create: `ui/theme/Theme.kt`, `ui/AppNav.kt`, `ui/components/MovieCardView.kt`, `ui/components/ErrorBox.kt`, `ui/home/HomeScreen.kt`, `ui/home/HomeViewModel.kt`, `ui/search/SearchScreen.kt`, `ui/detail/DetailScreen.kt`, `ui/detail/DetailViewModel.kt`, `AppGraph.kt` (holds the single OkHttpClient, repository, history store)
- Modify: `MainActivity.kt`

**Interfaces:**
- Consumes: Task 3 `HhkRepository`, `HistoryStore`, `Section`, `PlayerType`.
- Produces routes: `home`, `search`, `detail/{slug}`, `player/{slug}/{postId}/{sv}/{ep}` (ep values are URL-safe slugs).

- [ ] **Step 1:** Home: vertical list of rows; "Đang xem" row (from history, opens Detail) first if non-empty; then one row per `Section` loading page 1 on first composition and the next page when focus reaches the last 4 items while `hasNextPage`; rows that fail show an ErrorBox with "Thử lại"; empty rows hidden. Top bar has a focusable "Tìm kiếm" button. Cards: poster 2:3, badge (episode text) overlay, title below, scale + red border on focus.
- [ ] **Step 2:** Search: text field (opens on-screen keyboard), IME search action runs query, results grid with paging, "Không tìm thấy phim" when empty.
- [ ] **Step 3:** Detail: poster left; right side title, original title, genres, status, latest, 4-line description; buttons "Xem tiếp Tập X" (if history for slug) else "Xem từ Tập 1"(oldest episode); track chips (only if >1 track); episode grid (newest first, 8 per row) of the selected track; "Chưa có tập phim" when no episodes. Initial focus on the primary button.
- [ ] **Step 4:** Build `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL; unit tests still pass.
- [ ] **Step 5:** Commit `feat: TV browsing screens`.

### Task 5: Player

**Files:**
- Create: `ui/player/PlayerScreen.kt`, `ui/player/EmbedWebView.kt`, `ui/player/PlayerViewModel.kt`, `data/PlayerPrefs.kt` (last chosen `PlayerType`, default `PRO`)
- Test: `app/src/test/java/com/hhkungfu/tvapp/ui/player/EpisodeNavTest.kt`

**Interfaces:**
- Consumes: `HhkRepository.detail`, `HhkRepository.embedUrl`, `HistoryStore.save`, `PlayerType`.
- Produces: `object EpisodeNav { fun prev(eps: List<Episode>, ep: String): Episode?; fun next(eps: List<Episode>, ep: String): Episode? }` — list is newest-first, so "next" = the item before it in the list.

- [ ] **Step 1: Write failing test** `EpisodeNavTest`: for `[tap-3,tap-2,tap-1]`, `next(tap-2)==tap-3`, `prev(tap-2)==tap-1`, `next(tap-3)==null`, `prev(tap-1)==null`, unknown ep → null.
- [ ] **Step 2:** Run → FAIL. **Step 3:** implement `EpisodeNav`. **Step 4:** Run → PASS.
- [ ] **Step 5:** Implement Player:
  - Load detail (for episodes/track), resolve `embedUrl`; null → message "Server này chưa có tập, thử server khác" with overlay open.
  - `EmbedWebView`: JS + DOM storage on, `mediaPlaybackRequiresUserGesture=false`, black background, `loadDataWithBaseURL("https://hhkungfu.ee/", "<html><body style='margin:0;background:#000'><iframe src='EMBED' referrerpolicy='unsafe-url' allow='autoplay; fullscreen' allowfullscreen style='border:0;width:100vw;height:100vh'></iframe></body></html>", "text/html", "utf-8", null)`; `WebViewClient.shouldOverrideUrlLoading` returns true (block) for any top-level navigation; `setSupportMultipleWindows(false)` so popups are dropped.
  - Keys (handled in Compose `onPreviewKeyEvent` before WebView): DPAD_CENTER/ENTER with overlay hidden → dispatch synthetic tap (`MotionEvent` down/up) at WebView center; LEFT/RIGHT/UP/DOWN with overlay hidden → show overlay. Overlay (bottom bar): "Tập trước", "Tập sau", server buttons for each `PlayerType` (current highlighted), auto-hides after 5 s without input. Back: overlay open → close it; else pop to Detail.
  - On successful embed resolve, `HistoryStore.save(HistoryEntry(..., ep, epLabel, sv, now))`; switching episode/server re-resolves and saves; chosen server stored in `PlayerPrefs`.
  - Keep screen on while in Player.
- [ ] **Step 6:** `./gradlew :app:testDebugUnitTest :app:assembleDebug` → all PASS, BUILD SUCCESSFUL.
- [ ] **Step 7:** Commit `feat: full-screen embed player with remote controls`.

### Task 6: Verify on an Android TV emulator

- [ ] **Step 1:** Install TV image if absent: `sdkmanager "system-images;android-34;android-tv;arm64-v8a"`; create AVD `tv34` (device `tv_1080p`). Boot with `emulator -avd tv34`.
- [ ] **Step 2:** `adb install -r app/build/outputs/apk/debug/app-debug.apk`; launch; screenshots (`adb exec-out screencap -p`) of Home, Detail, Player.
- [ ] **Step 3:** Drive with `adb shell input keyevent` (DPAD_*, DPAD_CENTER, BACK) through: Home → Detail (Tiên Nghịch) → play → overlay → next episode → Back → Back; Search "tien nghich". Confirm video plays (screenshot shows frames changing) and "Đang xem" row appears after relaunch.
- [ ] **Step 4:** Fix anything found (each fix gets a test where the logic is testable), rebuild, commit `fix: ...`.
