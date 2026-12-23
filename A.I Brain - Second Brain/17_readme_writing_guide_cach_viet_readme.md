# 17. Cách viết README trên GitHub

Chủ dự án yêu cầu (2026-12-23): README trên GitHub viết theo mẫu **Standard** của The Documentation Compendium. Áp dụng mỗi lần tạo hoặc sửa README.

- Mẫu gốc: https://github.com/race2infinity/The-Documentation-Compendium/blob/master/en/README_TEMPLATES/Standard.md
- Bản đang dùng: `README.md` ở thư mục gốc.

## Bố cục, giữ đúng thứ tự

| # | Mục | Neo | Nội dung |
|---|---|---|---|
| 1 | Đầu trang, căn giữa | | Logo 200 px, tên dự án (`h3`), hàng nhãn, đường kẻ, 1–2 câu mô tả |
| 2 | 📝 Mục lục | | Liên kết tới các mục bên dưới |
| 3 | 🧐 Giới thiệu | `about` | 1–2 đoạn: ứng dụng làm gì, cho ai; ảnh màn hình |
| 4 | 🏁 Bắt đầu | `getting_started` | Bảng tải ứng dụng, Yêu cầu, các bước dựng, kết thúc bằng một ví dụ dùng thử |
| 5 | 🔧 Chạy kiểm thử | `tests` | Kiểm thử lõi, kiểm thử toàn bộ quy trình, kiểm tra kiểu mã |
| 6 | 🎈 Cách sử dụng | `usage` | Các bước dùng, cảnh báo về mất dữ liệu |
| 7 | 🚀 Triển khai | `deployment` | Cách phát hành từng bản |
| 8 | ⛏️ Công nghệ sử dụng | `built_using` | Tên có liên kết, dấu gạch, vai trò |
| 9 | 📌 Việc cần làm | `todo` | Việc còn lại, khớp với tệp 04 |
| 10 | 🤝 Đóng góp | `contributing` | Quy tắc đọc Second Brain và đẩy code |
| 11 | ✍️ Tác giả | `authors` | Tài khoản GitHub và phần việc; liên kết người đóng góp |
| 12 | 🎉 Ghi nhận | `acknowledgement` | Nguồn tham khảo, gồm cả mẫu này |

Tiêu đề viết theo dạng: `## 🧐 Giới thiệu <a name = "about"></a>`

## Khác với mẫu gốc

- Viết bằng tiếng Việt, giữ biểu tượng và tên neo tiếng Anh của mẫu.
- Mẫu để Việc cần làm và Đóng góp ở `TODO.md` và `CONTRIBUTING.md`. Kho này chưa có hai tệp đó nên viết ngay trong README.
- Thêm bảng "Tải ứng dụng" ở mục Bắt đầu, link trỏ thẳng tới từng tệp trong Releases.
- Nhãn giấy phép ghi GPL-3.0 và trỏ tới tệp `LICENSE`. Đổi giấy phép thì đổi cả nhãn và mục Ghi nhận.

## Khi sửa README

1. Không để lại chữ mẫu như "Project Title" hoặc liên kết rỗng.
2. Chỉ ghi điều đã kiểm chứng; ghi rõ phần chưa kiểm thử.
3. Mỗi lần phát hành: đổi số phiên bản trong bảng tải, thử từng link, đối chiếu SHA-256.
4. Kiểm tra liên kết tới tệp trong kho và các neo của mục lục. Dấu cách trong đường dẫn viết là `%20`.
5. Kho công khai: ảnh màn hình chỉ dùng dữ liệu giả.
6. Ghi thay đổi vào tệp 12.
