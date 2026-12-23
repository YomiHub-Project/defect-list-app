# 01. Kiến trúc

Ứng dụng có ba bản, dùng chung mô hình dữ liệu và tệp sao lưu JSON `version: 1`. Quy tắc chung nằm ở `docs/SPEC_0.0.1.md`.

## Bản Android (`android/`)

- Java 8, minSdk 23, targetSdk 35. Không Gradle, AndroidX hay WebView; dựng bằng `aapt2`, `javac`, `d8`, `zipalign`, `apksigner`.
- `core/`: mô hình, lưu trữ, sao lưu, báo cáo HTML/XLSX/ZIP; chạy được trên JVM để kiểm thử. `ui/`: màn hình, PDF, ảnh. `update/`: cập nhật. `provider/`: chia sẻ tệp và nhận ảnh chụp.
- Sao lưu và báo cáo đọc, ghi từng ảnh một, không nạp mọi ảnh vào bộ nhớ.

## Bản Windows (`windows/`)

- C++17, Win32, liên kết tĩnh, một tệp exe dưới 1 MB. Chỉ dùng thư viện có sẵn của Windows (GDI, WIC, WinHTTP, bcrypt).
- `core.cpp`: dữ liệu, JSON, ảnh, ZIP. `report.cpp`: PDF, XLSX, HTML, ZIP. `update.cpp`: cập nhật. `main.cpp`: giao diện. `selftest.cpp`: tự kiểm tra lõi.

## Lưu trữ của hai bản native

- `state.json` chỉ chứa chữ; mỗi ảnh là một tệp trong `photos/`. Ghi ra tệp tạm rồi thay tệp cũ, giữ bản trước ở `state.json.bak`.
- `state.json` hỏng: mở bản `.bak`, đổi tên tệp hỏng thành `state.corrupt-…` để cứu dữ liệu. Không bao giờ ghi đè khi chưa đọc được.
- Trước khi khôi phục, dữ liệu đang có được lưu thành một bản sao lưu.
- Windows: `%LOCALAPPDATA%\Yomi-Defect List App`; bản portable (có `portable.txt` cạnh exe) dùng thư mục `Data` ngay bên cạnh.

# Bản web

## Tổng quan

- HTML, CSS và JavaScript thuần. Không có framework, thư viện ngoài, bước build, máy chủ hay đăng nhập.
- `index.html` chứa khung giao diện; `style.css` chứa giao diện; `app.js` chứa toàn bộ logic; `manifest.json` cho phép thêm app vào màn hình chính.
- Không có service worker, nên chưa mở được app khi mất mạng.

## Luồng dữ liệu

1. Mở app: `openDB()` rồi `read()` đọc trạng thái. Nếu chưa có dữ liệu, `fresh()` tạo "Dự án mẫu".
2. `bind()` gắn sự kiện, `refreshContext()` điền dự án/khu vực, `render()` vẽ danh sách lỗi.
3. Người dùng sửa: code thay đổi biến toàn cục `state`, rồi gọi `save()`.
4. `save()` gộp các lần gõ liên tiếp thành một lần ghi vào IndexedDB. Số `rev` tăng sau mỗi lần ghi: tab có `rev` cũ không ghi đè được dữ liệu mới hơn, và `catchUp()` nạp lại khi quay về tab.
5. Đọc bộ nhớ lỗi thì app báo lỗi và không ghi gì.

## Lưu trữ của bản web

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
