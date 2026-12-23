# 04. Bài học kỹ thuật

## Vấn đề đã biết, chưa sửa (2026-12-23)

| # | Mức | Vấn đề | Cách xác nhận |
|---|---|---|---|
| 1 | Cao | Nếu đọc IndexedDB bị lỗi khi mở app, app tạo "Dự án mẫu" rồi lưu đè, mất dữ liệu cũ | Đã tái hiện bằng cách giả lập lỗi đọc |
| 2 | Cao | Mở hai tab: tab lưu sau ghi đè dữ liệu của tab lưu trước | Đã tái hiện |
| 3 | Trung bình | Mỗi ký tự gõ vào đều lưu lại toàn bộ dữ liệu và ảnh; có thể chậm khi nhiều ảnh | Đọc code, chưa đo |
| 4 | Trung bình | Không mở được app khi mất mạng (không có service worker) | Đã tái hiện |
| 5 | Trung bình | App không xin quyền lưu trữ bền vững (`navigator.storage.persist`); trình duyệt có thể dọn dữ liệu | Đọc code |
| 6 | Thấp | Không đổi tên hoặc xóa được dự án | Đọc code |
| 7 | Thấp | Thanh tiến độ đo tỷ lệ lỗi có ảnh, không phải lỗi đã xử lý xong | Đã kiểm tra |

Khi sửa xong một mục, chuyển nó xuống phần "Đã sửa" kèm ngày và nguyên nhân.

## Đã sửa

Chưa có.

## Bài học

- Hiển thị dữ liệu người dùng bằng `textContent`; trong báo cáo phải qua `esc()`. Cách này chặn mã HTML chèn vào nội dung lỗi.
- Xóa giá trị ô chọn tệp sau khi khôi phục, để chọn lại cùng một tệp vẫn chạy.
- Mã lỗi không được dùng lại sau khi xóa, để báo cáo cũ không trỏ nhầm lỗi.
