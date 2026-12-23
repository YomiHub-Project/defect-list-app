# 05. Kiểm tra

## Cách chạy

```powershell
powershell -File android\tests\run_tests.ps1        # lõi Android
YomiDefectList.exe --selftest <thư mục>              # lõi Windows
python "tests/test app/kich-ban/win.py" x64          # giao diện Windows
python "tests/test app/kich-ban/parts.py" partA note9 # giao diện Android, từ partA đến partG
```

Sửa đường dẫn trong kịch bản cho hợp với máy. Chỉ dùng dữ liệu giả. Trước khi đưa ảnh, video lên repo công khai, chạy `sach.py` và **tự xem lại từng video**.

## Trước khi phát hành

- [ ] Mọi mục trong bảng dưới đạt trên **đúng tệp sẽ phát hành**; đổi một dòng mã là phải dựng và thử lại.
- [ ] Bản sao lưu của bản này mở được ở bản kia (Android, Windows, web).
- [ ] Cài bản mới đè lên bản cũ, dữ liệu còn nguyên.
- [ ] Nút cập nhật thấy bản mới và tải được.
- [ ] Bản web: mở lại còn dữ liệu, hai tab không ghi đè nhau, `<b>` trong nội dung lỗi hiện đúng chữ trong báo cáo.

## Lần chạy gần nhất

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
