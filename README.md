# HHKungfu TV

Ứng dụng **Android TV** (không chính thức) "Phim TV" để xem phim trên [hhkungfu.ee](https://hhkungfu.ee) và
Motchill ([motchill.win](https://motchill.win)) bằng remote.

> ⚠️ Đây là dự án cá nhân, **không liên quan** tới hhkungfu.ee hay Motchill. Ứng dụng chỉ đọc các trang công khai của
> website và mở trình phát nhúng của chính website trong WebView; không tải, lưu hay phát tán video.
> Nội dung thuộc về các bên sở hữu tương ứng.

## Tính năng

- Trang chủ theo hàng: Đang xem, Mới cập nhật, Hoàn thành, Top xem nhiều, các thể loại (tự tải thêm khi cuộn).
- Tìm kiếm bằng bàn phím TV, có dấu hoặc không dấu.
- Trang phim: thông tin, "Xem tiếp Tập X", chọn Vietsub / Thuyết Minh, lưới tập.
- Trình phát toàn màn hình, điều khiển bằng remote:

  | Phím | Tác dụng |
  |---|---|
  | **OK** | Phát / tạm dừng |
  | **← / →** (hoặc ⏪ / ⏩) | Tua lùi / tới 10 giây — giữ phím để tua liên tục |
  | **↑ / ↓** (hoặc Menu) | Mở thanh Tập trước / Tập sau / đổi server |
  | **⏮ / ⏭** | Tập trước / tập sau |
  | **Back** | Đóng thanh điều khiển, rồi thoát trình phát |
- **Xem tiếp từ phút đã dừng** (Motchill): app nhớ vị trí đang xem, nút trên trang phim ghi "Xem tiếp Tập 5 · 12:34"
  và trình phát tự tua tới đó. Chưa hỗ trợ HHKungfu: trình phát của nguồn này chặn mọi script chèn vào.
- **Chế độ con trỏ** ("🖱 Chạm màn hình" trên thanh điều khiển): di chuyển con trỏ bằng mũi tên, OK để chạm —
  dùng cho các nút chỉ bấm được bằng cảm ứng trong trình phát nhúng (bỏ qua quảng cáo, đóng thông báo).
- **Chặn quảng cáo** kiểu Adblock Plus trong trình phát nhúng ("🛡 Chặn QC: Bật/Tắt"): dùng bộ lọc
  [EasyList](https://easylist.to) và [ABPVN](https://github.com/abpvn/abpvn) (app tự tải từ trang chính thức,
  làm mới mỗi 4 ngày) cùng vài luật riêng. Logo/chữ in sẵn trong video thì không gỡ được.
- **Tự cập nhật** từ GitHub Releases: khi có bản mới, app hỏi và tự tải, mở trình cài đặt.

Yêu cầu: Android TV / TV box chạy Android 6.0 trở lên.

## Cài đặt

1. Tải file `HHKungfuTV-vX.Y.Z.apk` ở mục [Releases](../../releases/latest).
2. Cài lên TV bằng một trong các cách:
   - Chép vào USB, mở bằng ứng dụng quản lý file trên TV (cần cho phép "Cài ứng dụng không rõ nguồn").
   - Hoặc qua mạng: `adb connect <IP-của-TV>` rồi `adb install -r HHKungfuTV-vX.Y.Z.apk`.

Từ đó về sau app tự báo khi có bản mới (lần đầu cập nhật, Android sẽ hỏi quyền cài ứng dụng cho HHKungfu TV).

## Phát triển

- Kotlin + Jetpack Compose for TV, OkHttp + Jsoup, Coil. Build bằng Gradle (JDK 17 — Gradle tự tìm qua
  `gradle/gradle-daemon-jvm.properties`).
- `./gradlew :app:testDebugUnitTest` — test (phần đọc HTML dùng các trang mẫu trong `app/src/test/resources/fixtures`).
- `./gradlew :app:assembleDebug` — APK debug.
- Khi website đổi giao diện, sửa `app/src/main/java/com/hhkungfu/tvapp/data/HhkParser.kt` và cập nhật fixtures.

### Phát hành bản mới

```bash
git tag -a v1.0.1 -m "- Mô tả thay đổi (hiện trong hộp thoại cập nhật của app)"
git push origin v1.0.1
```

GitHub Actions (`.github/workflows/release.yml`) chạy test, build APK ký bằng khóa release và tạo Release kèm APK.
Số phiên bản lấy từ tag (`vMAJOR.MINOR.PATCH`, versionCode = MAJOR·10000 + MINOR·100 + PATCH).

Khóa ký nằm ở GitHub Secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`,
`RELEASE_KEY_PASSWORD`) và bản gốc ở máy người phát hành (`~/.hhkungfu-tv/`). **Mất khóa này thì người dùng phải gỡ
app và cài lại**, vì Android chỉ cho cập nhật bằng APK cùng chữ ký.
