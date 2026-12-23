# 03. Chạy và phát hành

## Chạy trên máy

```bash
python3 -m http.server 8000
```

Mở http://localhost:8000. Không cần cài thư viện hay build.

## Phát hành

- Đưa `index.html`, `app.js`, `style.css`, `manifest.json`, `icon.png` lên máy chủ web tĩnh, dùng **HTTPS**.
- HTTPS (hoặc localhost) là bắt buộc vì app dùng `crypto.randomUUID()`.
- Không cần đưa thư mục `A.I Brain - Second Brain` lên site công khai.
- Trước khi phát hành, nhắc người dùng tải bản sao lưu JSON.
- **Giữ nguyên địa chỉ site.** Dữ liệu gắn với tên miền; đổi tên miền thì phải chuyển dữ liệu bằng sao lưu và khôi phục.

## Chưa xác định

- Địa chỉ site đang sử dụng và nơi lưu trữ (README có nhắc tới một Site đang dùng). GitHub Pages của repo này chưa bật tính đến 2026-12-23.
- Cách đánh số phiên bản. App hiện chưa hiển thị số phiên bản.
