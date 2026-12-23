# 07. Quy tắc thực hiện

## Do chủ dự án yêu cầu

1. Lưu toàn bộ tính năng và thiết lập vào thư mục này (2026-12-23).
2. Mỗi lần cập nhật đều phải đọc các tệp trong thư mục này trước (2026-12-23).
3. Đẩy thẳng lên nhánh `main` trên GitHub sau mỗi lần cập nhật; chỉ làm khác khi người dùng yêu cầu khác (2026-12-23).
4. README trên GitHub viết theo mẫu Standard của The Documentation Compendium; cách viết ở tệp 17 (2026-12-23).
5. Giấy phép của kho là **GPL-3.0**, giống kho Applied-Astrology-T-Vi- (2026-12-23). Mã, thư viện lấy từ nơi khác phải tương thích với GPL-3.0.

## Rút ra từ README và code hiện tại

1. Không commit bản sao lưu JSON hoặc ảnh hiện trường.
2. Giao diện và báo cáo dùng tiếng Việt.
3. Không làm mất dữ liệu đang có trên máy người dùng; giữ tương thích với bản sao lưu version 1.
4. Thao tác xóa phải có bước xác nhận.
5. Repo công khai: không đưa khóa ký, chứng thư, số seri điện thoại hoặc thông tin cá nhân vào mã, ảnh hay video.
6. Ưu tiên dùng trên điện thoại: nút chính cao tối thiểu 44 px.
7. Dữ liệu người dùng đưa vào HTML phải qua `esc()` hoặc `textContent`.

## Hiệu năng

- Hai bản native lưu ảnh thành tệp riêng, nên sửa chữ không ghi lại ảnh. Bản web vẫn lưu chung một bản ghi.
- Mọi bản đều chờ ngừng gõ một lúc rồi mới ghi, và ghi ngay khi đóng hoặc chuyển ra nền.
