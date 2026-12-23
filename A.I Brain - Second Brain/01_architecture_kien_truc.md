# 01. Kiến trúc

## Tổng quan

- HTML, CSS và JavaScript thuần. Không có framework, thư viện ngoài, bước build, máy chủ hay đăng nhập.
- `index.html` chứa khung giao diện; `style.css` chứa giao diện; `app.js` chứa toàn bộ logic; `manifest.json` cho phép thêm app vào màn hình chính.
- Không có service worker, nên chưa mở được app khi mất mạng.

## Luồng dữ liệu

1. Mở app: `openDB()` rồi `read()` đọc trạng thái. Nếu chưa có dữ liệu, `fresh()` tạo "Dự án mẫu".
2. `bind()` gắn sự kiện, `refreshContext()` điền dự án/khu vực, `render()` vẽ danh sách lỗi.
3. Người dùng sửa: code thay đổi biến toàn cục `state`, rồi gọi `save()`.
4. `save()` sao chép **toàn bộ** `state` và ghi vào IndexedDB qua một hàng đợi (`queue`) để các lần ghi không chồng nhau.

## Lưu trữ

- IndexedDB: cơ sở dữ liệu `defect-list`, phiên bản 1, object store `data`, khóa `state`.
- Mọi dự án và ảnh nằm trong một bản ghi duy nhất. Ảnh là chuỗi base64 (data URL).

## Mô hình dữ liệu (version 1)

```text
state    { version: 1, projects[], projectId, roomId }
project  { id, name, rooms[] }
room     { id, name, date, draft, next, items[] }
item     { id, number, text, status, contractor, note, before[], after[], reviewDate }
photo    { id, data, date }
```

- `id` là UUID; ngày là chuỗi `YYYY-MM-DD` theo giờ máy.
- `next` là số thứ tự lỗi tiếp theo của khu vực. `draft` là nội dung đang gõ dở ở ô nhập.
- `before` là ảnh hiện trạng, `after` là ảnh tái kiểm.
- Mỗi dự án luôn có ít nhất một khu vực.

Khi đổi mô hình dữ liệu, phải sửa cả `validate()` và viết bước chuyển đổi cho dữ liệu cũ cùng bản sao lưu JSON cũ.

## Các hàm chính trong app.js

| Hàm | Việc |
|---|---|
| `addLines` | Tách danh sách dán vào thành từng lỗi |
| `filtered` | Tìm kiếm và lọc trong khu vực đang chọn |
| `compress` | Thu nhỏ và nén ảnh |
| `photoPicker`, `photoSection` | Chọn, chụp, hiển thị, xóa ảnh |
| `stats` | Số liệu tổng quan và thanh tiến độ |
| `reportHTML` | Tạo báo cáo |
| `validate` | Kiểm tra bản sao lưu trước khi khôi phục |
| `esc` | Mã hóa ký tự HTML trong báo cáo |
