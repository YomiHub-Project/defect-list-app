# Yomi-Defect List App: ghi chú kỹ thuật cập nhật

**BẮT BUỘC ĐỌC TRƯỚC MỖI LẦN CẬP NHẬT**, cùng thư mục `A.I Brain - Second Brain`. Mỗi bản ghi đủ: hạng mục, lỗi, lệnh và tệp đã sửa, công cụ, kết quả kiểm thử, ngày.

## Phiên bản 0.0.1: 2026-12-23

Bản native đầu tiên. Google Antigravity viết phần lớn mã Android; Claude viết bản Windows, logo, đóng gói, sửa bản web, rà soát và sửa phần Android, kiểm thử và tài liệu.

### 1. Hạng mục

| Yêu cầu | Kết quả |
|---|---|
| Ứng dụng native, dùng không cần mạng | Xong. Android: Java, không WebView. Windows: C++ Win32. Không thư viện ngoài |
| Android 6.0 trở lên; Windows 7 trở lên x64, x86, ARM | Xong phần dựng. ARM là ARM64 trên Windows 10/11 |
| Ba gói Windows | `setup.exe`, portable (x64, x86, arm64), `.appxbundle` |
| Giữ đủ tính năng của bản web | Xong, dùng chung tệp sao lưu JSON |
| Đổi tên, xóa dự án; tìm theo mã; tiến độ theo lỗi đã xử lý | Xong ở bản native |
| Xuất PDF, Excel, HTML, ZIP; chia sẻ; in | Xong |
| Mục Cài Đặt Ứng Dụng, cập nhật từ Releases | Xong. Chỉ tải khi người dùng bấm, kiểm SHA-256 |
| Tên và logo mới | Xong, `tools/make_logo.py` tạo mọi cỡ |
| Quét mã các dự án nêu trong bảng Update Apps | **Không quét.** Chủ dự án đã duyệt phạm vi chỉ gồm tính năng có ích cho việc ghi lỗi công trình. Không lấy mã từ dự án nào; chức năng PDF, XLSX, ZIP, JSON tự viết |
| Mã QR | Chưa làm, chưa thấy nhu cầu tại hiện trường |

### 2. Lỗi đã phát hiện và sửa

| # | Bản | Lỗi | Phát hiện bằng | Tệp |
|---|---|---|---|---|
| 1 | Web | Đọc bộ nhớ lỗi thì lưu đè dữ liệu mẫu | Vấn đề ghi ở tệp 04, tái hiện lại | `app.js` |
| 2 | Web | Hai tab ghi đè nhau | Như trên | `app.js` |
| 3 | Web | Mỗi ký tự gõ ghi lại toàn bộ dữ liệu | Đếm số lần ghi | `app.js` |
| 4 | Android | Xoay máy lúc khôi phục: dữ liệu cũ ghi đè dữ liệu mới | Đọc mã | `ui/BackupFlow.java`, `ui/DefectApp.java` |
| 5 | Android | Xoay máy lúc xử lý ảnh: mất ảnh | Đọc mã | `ui/ItemActivity.java` |
| 6 | Android | Sao lưu, báo cáo nạp mọi ảnh vào RAM | Đọc mã | `core/Backup.java`, `core/Report*.java` |
| 7 | Android, Windows | Thiếu một tệp ảnh làm hỏng cả lần sao lưu | Đọc mã | `core/Backup.java`, `windows/src/core.cpp` |
| 8 | Android | Hai tệp dữ liệu cùng hỏng: kẹt ở chế độ chỉ đọc | Đọc mã | `core/JsonStore.java` |
| 9 | Android | Xoay máy lúc đang kiểm tra bản sao lưu: hộp xác nhận mất, việc khôi phục bị hủy im lặng | Thử trên Note 9 với tệp 20 MB | `AndroidManifest.xml` (`configChanges`) |
| 10 | Windows | Tệp dữ liệu bị chương trình khác giữ: không tự lưu lại | Thử giao diện | `core.cpp` (`moveRetry`), `main.cpp` (`saveNow`) |
| 11 | Windows | Danh sách cắt chữ ở tiêu đề và nội dung | Xem ảnh chụp | `main.cpp` |
| 12 | Kịch bản thử | Báo đạt giả: tìm thấy tên ngay trong ô đang nhập | Xem lại video | `parts.py` |

**Còn tồn tại:** nút tải bản cập nhật không chạy trên Android 6 (thiếu chứng chỉ gốc ISRG Root X1). Hướng sửa: kèm chứng chỉ gốc này trong APK, chỉ dùng cho việc tải cập nhật.

### 3. Lệnh

```powershell
powershell -File android\tests\run_tests.ps1
powershell -File android\build_android.ps1      # cần YDL_KS, YDL_KS_PASS
powershell -File windows\build_windows.ps1
powershell -File packaging\package.ps1 -Out <thư mục>   # cần YDL_PFX, YDL_PFX_PASS, YDL_NSIS
YomiDefectList.exe --selftest <thư mục>
```

### 4. Công cụ

JDK 17; Android SDK 35 (aapt2, d8, zipalign, apksigner); Visual Studio Build Tools 2022; Windows SDK 10.0.26100; NSIS 3; adb và scrcpy; Android Emulator; ffmpeg; Python 3.12 với Pillow; Google Antigravity; Claude Code.

### 5. Kết quả kiểm thử

Thử ngày 2026-12-23 trên đúng các tệp phát hành, bằng dữ liệu giả.

**Windows 11, x64**

| Mục | Portable x64 | Portable x86 | setup.exe | .appxbundle |
|---|---|---|---|---|
| Mở ứng dụng | Đạt | Đạt | Đạt | Đạt |
| Không xóa dự án cuối cùng | Đạt | Đạt | Đạt | Đạt |
| Thêm, đổi tên dự án | Đạt | Đạt | Đạt | Đạt |
| Thêm khu vực, bản nháp tự lưu | Đạt | Đạt | Đạt | Đạt |
| Thêm 3 lỗi, bỏ dòng trống | Đạt | Đạt | Đạt | Đạt |
| Sửa trạng thái, nhà thầu, ghi chú; ngày tái kiểm là hôm nay | Đạt | Đạt | Đạt | Đạt |
| Chọn nhiều ảnh, xoay EXIF, cạnh dài 1600 px | Đạt | Đạt | Đạt | Đạt |
| Xem ảnh lớn | Đạt | Đạt | Đạt | Đạt |
| Xóa ảnh có xác nhận, xóa cả tệp | Đạt | Đạt | Đạt | Đạt |
| Xóa lỗi; mã đã xóa không dùng lại | Đạt | Đạt | Đạt | Đạt |
| Khôi phục có xác nhận, tự lưu dữ liệu cũ | Đạt | Đạt | Đạt | Đạt |
| Tìm theo mã; lọc theo trạng thái | Đạt | Đạt | Đạt | Đạt |
| Xuất pdf | Đạt | Đạt | Đạt | Đạt |
| Xuất xlsx | Đạt | Đạt | Đạt | Đạt |
| Xuất html | Đạt | Đạt | Đạt | Đạt |
| Xuất zip | Đạt | Đạt | Đạt | Đạt |
| Bản sao lưu trùng khớp bản đã khôi phục (cả ảnh) | Đạt | Đạt | Đạt | Đạt |
| Tệp dữ liệu bị chương trình khác giữ: tự lưu lại khi được nhả | Đạt | Đạt | Đạt | Đạt |
| Cài Đặt Ứng Dụng; kiểm tra cập nhật có trả lời | Đạt | Đạt | Đạt | Đạt |
| Mở lần hai không tạo bản thứ hai | Đạt | Đạt | Đạt | Đạt |
| Đóng cửa sổ thì lưu ngay | Đạt | Đạt | Đạt | Đạt |
| Mở lại còn đủ dữ liệu | Đạt | Đạt | Đạt | Đạt |
| Tệp dữ liệu hỏng: mở bản dự phòng, giữ tệp hỏng | Đạt | Đạt | Đạt | Đạt |
| Không văng trong suốt lượt thử | Đạt | Đạt | Đạt | Đạt |
| Cài im lặng, không cần quyền quản trị | – | – | Đạt | Đạt |
| Cài đè khi ứng dụng đang mở, dữ liệu còn nguyên | – | – | Đạt | Chưa thử |
| Gỡ sạch chương trình | – | – | Đạt, giữ dữ liệu | Đạt |

**Android**

| Mục | Android 6 (máy ảo) | Android 14 (máy ảo) | Note 9, Android 10 |
|---|---|---|---|
| Mở ứng dụng | Đạt | Đạt | Đạt |
| Không xóa dự án cuối cùng | Đạt | Đạt | Đạt |
| Thêm dự án | Đạt | Đạt | Đạt |
| Đổi tên dự án | Đạt | Đạt | Đạt |
| Thêm khu vực | Đạt | Đạt | Đạt |
| Bản nháp còn sau khi tắt hẳn ứng dụng | Đạt | Đạt | Đạt |
| Thêm 3 lỗi, bỏ dòng trống | Đạt | Đạt | Đạt |
| Mở chi tiết lỗi | Đạt | Đạt | Đạt |
| Chọn Tái kiểm đạt thì ngày là hôm nay | Đạt | Đạt | Đạt |
| Chọn ảnh từ máy | Đạt | Đạt | Đạt |
| Chụp bằng camera hệ thống | Đạt | Đạt | Chưa thử |
| Đọc bản sao lưu, hỏi xác nhận | Đạt | Đạt | Đạt |
| Khôi phục xong, có bản dữ liệu cũ | Đạt | Đạt | Đạt |
| Thống kê: 12 lỗi, 12 có ảnh, 50% | Đạt | Đạt | Đạt |
| Tìm theo mã lỗi | Đạt | Đạt | Đạt |
| Ký tự đặc biệt hiện nguyên văn | Đạt | Đạt | Đạt |
| Xuất pdf | Đạt | Đạt | Đạt |
| Xuất xlsx | Đạt | Đạt | Đạt |
| Xuất html | Đạt | Đạt | Đạt |
| Xuất zip | Đạt | Đạt | Đạt |
| Mở bảng chia sẻ hệ thống | Đạt | Đạt | Đạt |
| Mở trình in hệ thống | Đạt | Đạt | Đạt |
| Lưu bản sao lưu ra máy | Đạt | Đạt | Đạt |
| Tệp 20 MB: vẫn hỏi xác nhận sau khi xoay máy | Đạt | Đạt | Đạt |
| Xoay máy khi khôi phục: dữ liệu mới vào đủ 187 ảnh | Đạt | Đạt | Đạt |
| Bản sao lưu trùng khớp bản đã khôi phục (cả ảnh) | Đạt | Đạt | Đạt |
| Màn hình Cài đặt: phiên bản, dung lượng ảnh | Đạt | Đạt | Đạt |
| Kiểm tra cập nhật có trả lời | Đạt | Đạt | Đạt |
| Xóa lỗi có xác nhận | Đạt | Đạt | Đạt |
| Mã đã xóa không dùng lại (lỗi mới là DF015) | Đạt | Đạt | Đạt |
| Không văng trong suốt lượt thử | Đạt | Đạt | Đạt |

**Nút cập nhật: bản thử 0.0.0 lên Release 0.0.1 thật**

| Mục | setup.exe | Portable x64 | .appxbundle | Android 14 | Note 9 | Android 6 |
|---|---|---|---|---|---|---|
| Thấy bản 0.0.1 | Đạt | Đạt | Đạt | Đạt | Đạt | Đạt |
| Tải đúng gói, SHA-256 khớp | Đạt | Đạt | Đạt | Đạt | Đạt | **Lỗi TLS** |
| Cài từ trong ứng dụng, lên 0.0.1 | Đạt | Không có (chép thư mục `data` sang bản mới) | Đạt | Đạt | Chưa thử | Không tới được |
| Dữ liệu còn nguyên trên bản 0.0.1 | Đạt | Đạt | Đạt | Đạt | Đạt (cài đè bằng adb) | Đạt (cài đè bằng adb) |
| Bản 0.0.1 báo đã mới nhất | Chưa thử | Đạt | Chưa thử | Đạt | Đạt | Đạt |

Lỗi trên Android 6: máy chủ tải tệp của GitHub dùng chứng chỉ gốc ISRG Root X1, Android 6 không có sẵn chứng chỉ này. Dữ liệu không bị ảnh hưởng. Cách tránh: tải APK trên máy khác rồi chép sang và cài đè. Trên Note 9 không cài từ trong ứng dụng vì phải đổi cài đặt bảo mật của máy. Bản 0.0.0 chỉ dựng để thử, không phát hành.

**Khác**

| Mục | Kết quả |
|---|---|
| Tự kiểm tra lõi Windows, x64 và x86 | 44/44 đạt |
| Kiểm thử lõi Android trên JVM | 12/12 đạt |
| Bản web: đọc lỗi không ghi đè; tab cũ không ghi đè; tự nạp dữ liệu mới; 200 ký tự chỉ ghi 1 lần | Đạt |
| Thư viện và hàm mà bản x64, x86 cần đều có trên Windows 7 | Đạt (rà tệp exe) |
| **Chạy trên máy Windows 7 thật** | **Chưa kiểm thử** |
| **Chạy bản ARM64** | **Chưa kiểm thử**, mới dựng được |
| Chụp ảnh trên Note 9 | Chưa thử, để không đụng ảnh riêng của máy; đã thử trên hai máy ảo |

### 6. Ngày thực hiện

2026-12-23, bắt đầu 15:15 (giờ Việt Nam).
