# Đặc tả Yomi-Defect List App 0.0.1 (bản native)

Nguồn chuẩn cho cả bản Android và Windows. Khi mã và tệp này khác nhau, sửa cho khớp trong cùng lần cập nhật.

## 1. Nguyên tắc

- Native, chạy offline. Mạng chỉ dùng khi người dùng bấm "Kiểm tra cập nhật".
- Tên ứng dụng: **Yomi-Defect List App**. Phiên bản: **0.0.1** (Android versionCode 1).
- Giao diện và báo cáo bằng tiếng Việt có dấu.
- Không dùng WebView để làm giao diện. Không dùng thư viện ngoài; chỉ API của hệ điều hành.
- Không chép mã nguồn từ dự án khác.

## 2. Dữ liệu

Bản sao lưu JSON **version 1** của bản web phải nhập và xuất được nguyên vẹn, UTF-8:

```text
state    { version: 1, projects[], projectId, roomId }
project  { id, name, rooms[] }
room     { id, name, date, draft, next, items[] }
item     { id, number, text, status, contractor, note, before[], after[], reviewDate }
photo    { id, data, date }        data = "data:image/(jpeg|png|webp);base64,..."
```

Quy tắc kiểm tra khi khôi phục (giống `validate()` trong app.js), sai một điểm là từ chối cả tệp:

- `version` bằng 1; `projects` không rỗng; mỗi dự án có ít nhất một khu vực.
- Mọi `id` (dự án, khu vực, lỗi, ảnh) là chuỗi không rỗng và không trùng nhau trong toàn tệp.
- `name`, `date`, `text`, `contractor`, `note`, `reviewDate`, `photo.date` là chuỗi. `draft` thiếu thì coi là rỗng.
- `next` là số nguyên >= 1; `number` là số nguyên; `status` thuộc bốn trạng thái ở mục 3.
- `photo.data` khớp `^data:image/(jpeg|png|webp);base64,`.

### Lưu trên máy

```text
<thư mục dữ liệu>/state.json       như trên, nhưng photo = { id, date, file } (không có data)
<thư mục dữ liệu>/state.json.bak   bản tốt gần nhất
<thư mục dữ liệu>/photos/<file>    tệp ảnh gốc đã nén
```

- Ghi nguyên tử: ghi `state.json.tmp`, flush xuống đĩa, đổi `state.json` thành `.bak`, đổi `.tmp` thành `state.json`.
- Ghi có trì hoãn 600 ms sau lần sửa cuối; ghi ngay khi ứng dụng ra nền, đóng, hoặc sau khi thêm/xóa.
- **Đọc lỗi thì không bao giờ ghi đè.** `state.json` hỏng: đổi tên thành `state.corrupt-<yyyyMMdd-HHmmss>.json`, thử `.bak`, báo người dùng. Không đọc được vì lỗi vào/ra: báo lỗi, chạy chế độ chỉ xem, không ghi.
- Chỉ một tiến trình được ghi. Android: một Activity `singleTask`. Windows: mutex; mở lần hai thì đưa cửa sổ đang chạy ra trước.
- Xóa lỗi/khu vực/dự án/ảnh: chỉ xóa tệp ảnh sau khi `state.json` mới đã ghi xong.
- Khôi phục: giải mã ảnh vào thư mục tạm, ghi state mới, rồi mới dọn ảnh cũ.

## 3. Tính năng (cả hai bản)

1. **Dự án**: thêm, đổi tên, xóa (có xác nhận, nêu số khu vực và số lỗi; không xóa được dự án cuối cùng). Dự án mới có "Khu vực chung".
2. **Khu vực**: thêm, đổi tên, xóa (có xác nhận; không xóa được khu vực cuối cùng). Có ngày kiểm tra, mặc định hôm nay.
3. **Nhập lỗi**: mỗi dòng một lỗi, bỏ khoảng trắng đầu cuối và dòng trống; bản nháp tự lưu theo khu vực. Rỗng thì báo "Hãy nhập ít nhất một dòng lỗi." Thêm xong xóa bộ lọc và ô tìm.
4. **Mã lỗi** `DF%03d` theo `next` của khu vực, không dùng lại.
5. **Sửa lỗi**: nội dung, nhà thầu (gợi ý: Văn Lang, Avalno, Gia An, Nhà thầu khác; gõ được tên khác), trạng thái, ghi chú, ngày tái kiểm. Xóa lỗi có xác nhận.
6. **Trạng thái**: `Chưa xử lý` (mặc định), `Đã xử lý`, `Tái kiểm đạt`, `Tái kiểm chưa đạt`. Chọn trạng thái tái kiểm thì ngày tái kiểm là hôm nay.
7. **Ảnh**: hai nhóm hiện trạng (`before`) và tái kiểm (`after`). Chọn nhiều ảnh; Android chụp được bằng camera hệ thống. Xoay đúng EXIF, cạnh dài tối đa 1600 px, JPEG chất lượng 82. Xem lớn, xóa từng ảnh có xác nhận.
8. **Tổng quan**: tổng lỗi, có ảnh, đã xử lý, tái kiểm đạt. Thanh tiến độ = (Đã xử lý + Tái kiểm đạt) / tổng.
9. **Tìm và lọc**: tìm trong nội dung, nhà thầu, ghi chú, mã lỗi, không phân biệt hoa thường. Lọc: Tất cả, Chưa có ảnh, từng trạng thái.
10. **Xuất**: phạm vi Khu vực đang chọn / Toàn bộ dự án / Các lỗi đang lọc. Định dạng: **PDF** (A4 ngang), **Excel .xlsx** (có ảnh), **HTML** (một tệp, ảnh nhúng), **ZIP** (HTML + xlsx + thư mục ảnh đặt tên theo mã lỗi).
11. **Chia sẻ**: Android mở bảng chia sẻ hệ thống; Windows mở thư mục và chọn sẵn tệp. In: qua trình in của hệ điều hành.
12. **Sao lưu/khôi phục** JSON version 1. Khôi phục kiểm tra trước, hỏi xác nhận, và tự lưu một bản dữ liệu hiện tại trước khi thay.
13. **Cài Đặt Ứng Dụng** (mục trong menu): phiên bản, nơi lưu dữ liệu, dung lượng ảnh, kiểm tra cập nhật, mở trang phát hành, giới thiệu.

## 4. Báo cáo

Tiêu đề "DANH SÁCH LỖI – DEFECT LIST"; dòng Dự án, Ngày xuất, Tổng số lỗi. Mỗi khu vực một bảng: Mã lỗi 8 %, Nội dung lỗi / nhà thầu 24 %, Ảnh hiện trạng 23 %, Ảnh tái kiểm 23 %, Kết quả / ghi chú 22 %. Hàng tiêu đề lặp lại ở trang mới. Tên tệp `Defect-list-YYYY-MM-DD[-n].<đuôi>`; sao lưu `Defect-list-backup-YYYY-MM-DD[-n].json`. Mọi chữ của người dùng phải được mã hóa HTML/XML. Trong Excel, chữ luôn là chuỗi, không thành công thức.

## 5. Cập nhật ứng dụng

- `GET https://api.github.com/repos/YomiHub-Project/defect-list-app/releases?per_page=20`, chỉ khi người dùng bấm.
- Bỏ qua bản nháp và tag không có dạng `vX.Y.Z`. So sánh theo số.
- Chỉ tải tệp có URL bắt đầu bằng `https://github.com/YomiHub-Project/defect-list-app/releases/download/`.
- Kiểm SHA-256 với `SHA256SUMS.txt` trong cùng release. Thiếu hoặc sai thì xóa tệp và không mở.
- Người dùng bấm tải, rồi bấm cài. Không tự cài.
- Mất mạng, chưa có bản phát hành, lỗi TLS: hiện thông báo dễ hiểu, ứng dụng chạy bình thường.

## 6. Giao diện

Màu: đầu trang `#152F3A`, nút chính `#087F72`, nền `#EDF2F3`, chữ `#17323D`, chữ phụ `#667A82`, viền `#DAE3E6`, nguy hiểm `#B04441`. Nút chính cao tối thiểu 44 px (48 dp trên Android).

- Android: một cột, danh sách cuộn; mở lỗi để sửa.
- Windows: cột trái dự án/khu vực và nhập lỗi; giữa là danh sách; phải là chi tiết lỗi và ảnh. Co giãn theo cửa sổ và DPI. Phím tắt: Ctrl+F tìm, Ctrl+S lưu ngay, Ctrl+P in, Delete xóa lỗi.

## 7. Nền tảng

| | Android | Windows |
|---|---|---|
| Ngôn ngữ | Java 8 (không AndroidX, không Gradle) | C++17, Win32, GDI+ |
| Tối thiểu | API 23 | Windows 7 SP1 x86/x64; Windows 10 ARM64 |
| Mục tiêu | API 35 | MSVC v143, `/MT` |
| Dữ liệu | `getFilesDir()` | `%LOCALAPPDATA%\Yomi-Defect List App`; bản portable: thư mục `Data` cạnh tệp .exe |
| Gói | `com.yomihub.defectlist` | |

API Windows có sau Windows 7 phải nạp động. Bản x86/x64 không được import `api-ms-win-*`.
