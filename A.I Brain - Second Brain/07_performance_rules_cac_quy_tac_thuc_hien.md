# 07. Quy tắc thực hiện

## Do chủ dự án yêu cầu

1. Lưu toàn bộ tính năng và thiết lập vào thư mục này (2026-12-23).
2. Mỗi lần cập nhật đều phải đọc các tệp trong thư mục này trước (2026-12-23).
3. Đẩy thẳng lên nhánh `main` trên GitHub sau mỗi lần cập nhật; chỉ làm khác khi người dùng yêu cầu khác (2026-12-23).

## Rút ra từ README và code hiện tại

1. Không commit bản sao lưu JSON hoặc ảnh hiện trường.
2. Giao diện và báo cáo dùng tiếng Việt.
3. Không làm mất dữ liệu đang có trên máy người dùng; giữ tương thích với bản sao lưu version 1.
4. Thao tác xóa phải có bước xác nhận.
5. Ưu tiên dùng trên điện thoại: nút chính cao tối thiểu 44 px.
6. Dữ liệu người dùng đưa vào HTML phải qua `esc()` hoặc `textContent`.

## Đề xuất về hiệu năng, chưa áp dụng

- Chờ người dùng ngừng gõ rồi mới lưu.
- Lưu ảnh tách khỏi phần chữ để không ghi lại ảnh mỗi lần sửa.
