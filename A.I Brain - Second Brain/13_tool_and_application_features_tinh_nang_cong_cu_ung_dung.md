# 13. Tính năng và thiết lập

Android và Windows có cùng tính năng. Cột "Web" ghi phần khác của bản web.

| Nhóm | Android và Windows | Web |
|---|---|---|
| Dự án, khu vực | Thêm, đổi tên, xóa cả hai; không xóa được mục cuối cùng | Chưa đổi tên, xóa dự án |
| Tìm kiếm | Mã lỗi, nội dung, nhà thầu, ghi chú | Không tìm theo mã |
| Thanh tiến độ | Tỷ lệ lỗi Đã xử lý hoặc Tái kiểm đạt | Tỷ lệ lỗi có ảnh |
| Báo cáo | PDF, Excel (.xlsx), HTML, ZIP kèm ảnh, in | HTML, in |
| Chia sẻ | Android: bảng chia sẻ của máy; Windows: lưu tệp | Tải tệp |
| Cài Đặt Ứng Dụng | Phiên bản, nơi lưu và dung lượng ảnh, kiểm tra và tải bản cập nhật, mở trang phát hành | Chưa có |
| Không cần mạng | Có (mạng chỉ dùng khi bấm kiểm tra cập nhật) | Chưa |

- Ảnh: Android chụp hoặc chọn nhiều ảnh; Windows chọn nhiều ảnh hoặc kéo thả. Ảnh tự xoay đúng chiều.
- Cập nhật: chỉ khi người dùng bấm; chỉ tải tệp của repo này qua HTTPS; sai mã SHA-256 thì xóa tệp.
- Sao lưu JSON dùng chung giữa ba bản. Trước khi khôi phục, hai bản native tự lưu dữ liệu đang có.
- Phím tắt Windows: xem menu trong ứng dụng.

# Chi tiết bản web

## Dự án và khu vực

- Tạo nhiều dự án; mỗi dự án có nhiều khu vực (tầng/phòng). Dự án mới có sẵn "Khu vực chung".
- Đổi tên, xóa khu vực. Không xóa được khu vực cuối cùng. Chưa đổi tên hoặc xóa được dự án.
- Mỗi khu vực có một ngày kiểm tra, mặc định là hôm nay.

## Lỗi

- Dán danh sách, mỗi dòng thành một lỗi; bỏ dòng trống và khoảng trắng thừa. Nội dung gõ dở được tự lưu.
- Mã `DF001`, `DF002`… đánh riêng theo từng khu vực và không dùng lại sau khi xóa.
- Sửa được: nội dung, nhà thầu, trạng thái, ghi chú, ngày tái kiểm. Xóa lỗi sẽ xóa cả ảnh.
- Trạng thái: `Chưa xử lý` (mặc định), `Đã xử lý`, `Tái kiểm đạt`, `Tái kiểm chưa đạt`.
- Chọn một trạng thái tái kiểm sẽ tự đặt ngày tái kiểm là hôm nay.

## Ảnh

- Hai nhóm: ảnh hiện trạng và ảnh tái kiểm. Chụp trực tiếp hoặc chọn nhiều ảnh.
- Bấm ảnh để phóng to; xóa từng ảnh.

## Tổng quan, tìm và lọc

- Tổng lỗi, số lỗi có ảnh, số lỗi tái kiểm đạt của khu vực đang chọn. Thanh tiến độ là tỷ lệ lỗi có ảnh.
- Tìm theo nội dung, nhà thầu, ghi chú; không phân biệt chữ hoa, thường.
- Lọc: tất cả, chưa có ảnh, hoặc theo từng trạng thái.

## Báo cáo

- Phạm vi: khu vực đang chọn, toàn bộ dự án, hoặc các lỗi đang lọc (trong khu vực đang chọn).
- Xem/in PDF qua trình duyệt, hoặc tải `Defect-list-YYYY-MM-DD.html` (có kèm ảnh).
- Cột: mã lỗi; nội dung và nhà thầu; ảnh hiện trạng; ảnh tái kiểm; kết quả và ghi chú.

## Sao lưu và khôi phục

- Tải `Defect-list-backup-YYYY-MM-DD.json`, gồm mọi dự án và ảnh.
- Khôi phục kiểm tra tệp trước, hỏi xác nhận, rồi thay toàn bộ dữ liệu hiện tại.

## Bảng thiết lập trong code của bản web

Người dùng chưa chỉnh được các giá trị này trong app.

| Thiết lập | Giá trị | Vị trí |
|---|---|---|
| Cạnh dài tối đa của ảnh | 1600 px | `compress`, app.js |
| Định dạng ảnh | JPEG, chất lượng 0,82 | `compress`, app.js |
| Ảnh khôi phục được chấp nhận | JPEG, PNG, WebP | `validate`, app.js |
| Gợi ý nhà thầu | Văn Lang, Avalno, Gia An, Nhà thầu khác (vẫn gõ được tên khác) | `bind`, app.js |
| Thời gian hiện thông báo | 4 giây | `toast`, app.js |
| Khổ in | A4 ngang, lề 12 mm | `reportHTML`, app.js |
| Cơ sở dữ liệu | `defect-list`, phiên bản 1 | `openDB`, app.js |
| Phiên bản dữ liệu | 1 | `fresh`, `validate`, app.js |
| Màu chủ đạo | `#152f3a` (đầu trang), `#087f72` (nút), `#edf2f3` (nền) | style.css, manifest.json |
| Chiều rộng nội dung tối đa | 800 px | style.css |
| Tên app | Defect List – Kiểm tra hiện trường; tên ngắn: Defect List | manifest.json |
| Kiểu hiển thị | `standalone` | manifest.json |
