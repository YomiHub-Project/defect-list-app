# Tiến độ Antigravity — Yomi-Defect List App Android 0.0.1

- Nhánh: `ag/android` (worktree `wt-android`)
- Phạm vi: CHỈ thư mục `android/` (không đẩy GitHub, không sửa `main`, không tạo Release, không cài lên điện thoại, không đụng khóa ký).

## Nhật ký tiến độ

### 2026-12-23 15:30 — Khởi tạo
- Xong: Đọc `docs/HANDOFF_ANTIGRAVITY_0.0.1.md`, `docs/SPEC_0.0.1.md`; xác minh JDK 17 (`D:\yh\tools\jdk`), Android SDK platform 35 + build-tools 35.0.0 (`aapt2`, `d8`, `zipalign`, `apksigner`). Tạo `android/.gitignore`, `android/PROGRESS_AG.md`.
- Đang làm: Khởi động 3 worker song song (`core-dev`, `update-build`, `ui-dev`) với phân vùng thư mục tách biệt không chồng chéo.
- Còn lại: Hoàn tất mã nguồn `core/`, `provider/`, `update/`, `ui/`, `res/`, `AndroidManifest.xml`, `build_android.ps1`, `tests/`; chạy kiểm thử JVM + biên dịch APK + rà soát git + commit cục bộ vào `ag/android`.
- Lỗi: Chưa có.

### 2026-12-23 15:35 — `update-build` hoàn tất
- Xong: `ShareProvider.java` (chỉ đọc `"r"`, khóa canonical path trong `filesDir/share/`, chặn path traversal), `CameraTempProvider.java` (`cacheDir/camera/`, regex `^cam_[a-zA-Z0-9_-]+\.jpg$`), `Updater.java` (semver `vX.Y.Z`, kiểm prefix URL + `SHA256SUMS.txt` + stream `.part` xóa khi lỗi), `build_android.ps1` (PS 5.1, `aapt2` + `javac -source 8 -target 8` + `d8` + `zipalign` + `apksigner` qua `YDL_KS`/`YDL_KS_PASS`, không tạo khóa). Kiểm tra: PS1 parse 0 lỗi; `javac -Xlint:all` + `d8` OK; JVM smoke test `Updater` + `MiniJson` PASS 30/30.
- Đang làm: `core-dev` (lõi dữ liệu + báo cáo + `CoreTests`) và `ui-dev` (`AndroidManifest.xml`, `res/`, các Activity/PDF/ImageHelper).
- Còn lại: Chạy `tests/run_tests.ps1`, chạy `build_android.ps1`, rà soát git, commit cục bộ vào `ag/android`.
- Lỗi: Chưa có.

### 2026-12-23 15:38 — `core-dev` hoàn tất
- Xong: 10 lớp thuần Java 8 trong `core/` (`Base64Util`, `MiniJson`, `Model`, `Escaper`, `FileNaming`, `JsonStore`, `Backup`, `ReportHtml`, `ReportXlsx`, `ReportZip`) + `tests/CoreTests.java` + `tests/run_tests.ps1`. Đã chạy thật `run_tests.ps1` (kèm static helpers `Updater`): 11/11 PASS.
- Đang làm: `ui-dev` (`AndroidManifest.xml`, `res/`, `ui/`).
- Còn lại: Chờ `ui-dev` hoàn tất -> chạy lại `run_tests.ps1` + `build_android.ps1` -> rà soát git -> commit cục bộ vào `ag/android`.
- Lỗi: Chưa có.

### 2026-12-23 15:40 — Hoàn tất tích hợp, kiểm thử và dựng APK
- Xong:
  - `ui-dev`: `AndroidManifest.xml` (minSdk 23, targetSdk 35, `MainActivity` `singleTask`, `ShareProvider`/`CameraTempProvider` `exported=false`), `res/` (colors/strings/styles khớp SPEC, 16 drawable XML + 8 vector icon, mipmap placeholder 48..192 từ `icon.png`), 9 lớp UI (`DefectApp`, `EdgeToEdgeHelper`, `UiHelper`, `ImageHelper`, `PdfExporter`, `MainActivity`, `ItemActivity`, `PhotoActivity`, `SettingsActivity`).
  - `core-dev`: 10 lớp thuần Java 8 trong `core/` + `tests/CoreTests.java` + `tests/run_tests.ps1`.
  - `update-build`: `ShareProvider.java`, `CameraTempProvider.java`, `Updater.java`, `build_android.ps1`.
- Kết quả kiểm thử thật:
  - `android\tests\run_tests.ps1`: **11/11 PASS, 0 FAIL, exit code 0** (`Base64Util`, `MiniJson`, `Model`, `Escaper`, `FileNaming`, `JsonStore`, `Backup`, `ReportHtml`, `ReportXlsx`, `ReportZip`, `Updater`).
  - `android\build_android.ps1 -AllowUnsigned`: **BUILD OK, exit code 0** -> `build\Yomi-DefectList-0.0.1-unsigned.apk` (`127948` bytes / `124.9 KB`), `classes.dex` (`226288` bytes).
  - `aapt2 dump badging`: `package='com.yomihub.defectlist'`, `versionCode='1'`, `versionName='0.0.1'`, `minSdkVersion:'23'`, `targetSdkVersion:'35'`, chỉ có `INTERNET` + `REQUEST_INSTALL_PACKAGES`.
  - `zipalign -c 4`: **PASS (exit 0)**.
  - Quét API cấm (`java.util.Base64`, `java.nio.file`, `java.time`, `org.json`, `androidx`, `WebView`, Java 9+ API): **0 vi phạm** (chỉ có 2 dòng chú thích Javadoc).
- Lưu ý bàn giao cho Claude:
  - `res/mipmap-*/ic_launcher.png` hiện là ảnh tạm resize từ `icon.png`; Claude thay bằng logo chính thức và bổ sung adaptive icon `mipmap-anydpi-v26`.
  - APK xuất ra chưa ký vì không đụng khóa ký; truyền `YDL_KS` và `YDL_KS_PASS` khi chạy `android\build_android.ps1` để ký và xác minh bằng `apksigner`.
  - Chưa cài lên điện thoại/máy ảo theo đúng ràng buộc bàn giao.
- Lỗi: Không có.

[Antigravity] ANDROID DONE
