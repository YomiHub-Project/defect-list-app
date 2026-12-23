# Giao việc: Google Antigravity, bản Android 0.0.1

Claude điều phối, rà soát, gộp và đẩy GitHub. Chủ dự án đã xác nhận yêu cầu lúc 15:23 ngày 23/12/2026.

**Chỉ làm trong worktree** `D:\A.I Project\A.I Project - Yomi-Defect List App\wt-android`, nhánh `ag/android`, và chỉ ghi vào thư mục `android/`.
Đọc trước: `docs/SPEC_0.0.1.md` (chuẩn bắt buộc), `CLAUDE.md`, `A.I Brain - Second Brain/*.md`, `app.js`.

## Việc

1. `android/src/com/yomihub/defectlist/`: Java 8, chỉ API Android, không AndroidX, không WebView (trừ in HTML qua PrintManager nếu cần), minSdk 23, targetSdk 35.
   - `core/`: Model, JsonStore (ghi nguyên tử, không ghi đè khi đọc lỗi), Backup (JSON v1 + validate), Report (html/xlsx/zip), không phụ thuộc giao diện.
   - `ui/`: MainActivity, ItemActivity, PhotoActivity, SettingsActivity, xuất PDF bằng PdfDocument.
   - `update/`: Updater theo mục 5 của SPEC.
   - ContentProvider tự viết, chỉ đọc, `exported=false`, `grantUriPermissions=true`, chỉ phục vụ thư mục `share/`.
2. `android/AndroidManifest.xml`, `android/res/` (bố cục nhạt theo màu trong SPEC; logo do Claude thêm, dùng `@mipmap/ic_launcher`).
3. `android/build_android.ps1`: aapt2 + javac + d8 + zipalign + apksigner, không Gradle. JDK `D:\yh\tools\jdk`, SDK `D:\yh\tools\android-sdk` (platform 35, build-tools 35.0.0). Đường dẫn khóa và mật khẩu lấy từ biến môi trường `YDL_KS`, `YDL_KS_PASS`; không tạo khóa, không ghi mật khẩu vào tệp.
4. `android/tests/`: kiểm thử `core/` chạy được bằng JVM trên máy (validate, mã DF, khôi phục, ghi hỏng giữa chừng, mã hóa HTML/XML).

Edge-to-edge của Android 15, phím Back, xoay màn hình và việc tiến trình bị hệ thống dừng khi đang mở camera phải được xử lý.

## Không được

Không đẩy lên GitHub, không sửa `main`, không tạo Release, không xóa tệp ngoài `android/`, không cài lên điện thoại, không đổi thiết lập máy, không đọc hay ghi khóa ký.

## Báo cáo

Commit cục bộ vào `ag/android` ở mỗi mốc. Ghi tiến độ 5 phút một lần vào `android/PROGRESS_AG.md` (giờ, xong gì, còn gì, lỗi). Xong thì ghi dòng `[Antigravity] ANDROID DONE`. Hết token thì ghi `ANTIGRAVITY HET TOKEN — con lai: …`. Chỉ ghi đạt với kiểm thử đã chạy thật.
