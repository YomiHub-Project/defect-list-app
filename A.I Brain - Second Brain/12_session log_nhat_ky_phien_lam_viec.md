# 12. Nhật ký phiên làm việc

Thêm mục mới lên đầu, theo mẫu:

```text
## YYYY-MM-DD: Tiêu đề
- Yêu cầu:
- Đã làm:
- Kiểm tra:
- Còn lại:
```

## 2026-12-23: Phát hành 0.0.1 và thử nút cập nhật

- Yêu cầu: tạo Release 0.0.1, thử cập nhật trong ứng dụng.
- Đã làm: tạo Release v0.0.1 với 7 tệp; thử nút cập nhật từ bản 0.0.0 (chỉ dựng để thử); thêm ảnh, video, kịch bản. Không đổi code ứng dụng.
- Kiểm tra: tệp tải về từ Release khớp SHA-256. Cập nhật đạt trên Windows (setup, portable, appx) và Android 14; bảng đầy đủ ở tệp 05.
- Còn lại: trên Android 6, nút tải báo lỗi TLS (tệp 04).

## 2026-12-23: Ghi lỗi cập nhật trên Android 6 vào README

- Yêu cầu: README khớp với vấn đề còn lại ở tệp 04.
- Đã làm: thêm cách cập nhật tạm cho Android 6 và một việc cần làm. Không đổi code ứng dụng.
- Kiểm tra: khớp với kết quả thử cập nhật ở tệp 05.
- Còn lại: sửa lỗi TLS ở bản sau.

## 2026-12-23: Thêm giấy phép GPL-3.0

- Yêu cầu: lấy giấy phép theo kho Applied-Astrology-T-Vi-.
- Đã làm: thêm `LICENSE` (GPL-3.0, chép nguyên văn từ kho đó); thêm nhãn và ghi chú trong README; cập nhật tệp 07, 10, 17. Không đổi code ứng dụng.
- Kiểm tra: tệp `LICENSE` giống hệt bản ở kho nguồn.
- Còn lại: các tệp cài của bản 0.0.1 phát hành trước khi có giấy phép nên chưa kèm `LICENSE`; kèm vào từ bản sau.

## 2026-12-23: Lưu cách viết README

- Yêu cầu: lưu cách viết README theo mẫu Standard vào A.I Brain.
- Đã làm: thêm tệp 17; bổ sung mục lục tệp 00 và quy tắc ở tệp 07. Không đổi code ứng dụng.
- Kiểm tra: bố cục trong tệp 17 khớp với README hiện tại.
- Còn lại: không có.

## 2026-12-23: Viết lại README theo mẫu Standard cho bản 0.0.1

- Yêu cầu: viết lại README theo mẫu Standard của The Documentation Compendium.
- Đã làm: xếp lại đúng thứ tự các mục của mẫu; thêm Yêu cầu, Dựng từ mã nguồn, Kiểm thử toàn bộ quy trình; link tải trỏ thẳng tới từng tệp của Release v0.0.1; thêm lại nhãn Issues và Pull Requests vì kho đã công khai. Không có nhãn giấy phép vì kho chưa có tệp LICENSE. Không đổi code ứng dụng.
- Kiểm tra: liên kết nội bộ, mục lục và 7 link tải đều đúng; tệp tải từ Release khớp SHA-256. Chưa mở thử các trang ngoài GitHub (nhãn shields.io, tài liệu công nghệ).
- Còn lại: mỗi lần phát hành, đổi số phiên bản trong bảng tải của README.

## 2026-12-23: Yomi-Defect List App 0.0.1, bản native Android và Windows

- Yêu cầu: làm ứng dụng native dùng offline cho Android 6+ và Windows 7+, có mục Cài Đặt Ứng Dụng và cập nhật, logo mới, thử trên máy ảo, máy thật và Windows, có ảnh và video.
- Đã làm: thêm `android/`, `windows/`, `packaging/`, bộ logo; sửa ba vấn đề của bản web (tệp 04). Chi tiết ở `TECHNICAL_UPDATE_NOTES.md`.
- Kiểm tra: bảng kết quả ở tệp 05, bằng chứng ở `tests/test app/`.
- Sửa sau khi đẩy: thay ảnh đen `windows-appxbundle/04_xem_anh.png` bằng khung hình từ video.
- Còn lại: thử trên Windows 7 và ARM64 thật; bản web chưa dùng được khi mất mạng.

## 2026-12-23: Viết lại README

- Yêu cầu: viết lại README theo mẫu Standard của The Documentation Compendium.
- Đã làm: viết lại bằng tiếng Việt, đủ các mục của mẫu. Việc cần làm và Đóng góp nằm ngay trong README vì kho chưa có tệp riêng. Bỏ nhãn giấy phép vì kho chưa có tệp LICENSE; bỏ nhãn đếm issue và pull request vì chúng không đọc được kho riêng tư. Không đổi code ứng dụng.
- Kiểm tra: các liên kết nội bộ đều đúng.
- Còn lại: khi sửa một mục trong tệp 04, cập nhật cả phần "Việc cần làm" của README.

## 2026-12-23: Quy tắc đẩy thẳng lên GitHub

- Yêu cầu: mỗi lần cập nhật đều đẩy thẳng lên GitHub, chỉ làm khác khi người dùng yêu cầu khác.
- Đã làm: ghi quy tắc vào tệp 00, 02, 07, 09, `CLAUDE.md` và `AGENTS.md`; bỏ các bước pull request và chờ duyệt trước đây. Không đổi code ứng dụng.
- Kiểm tra: đã rà lại để không còn hướng dẫn trái với quy tắc này.
- Còn lại: không có.

## 2026-12-23: Lập Second Brain

- Yêu cầu: lưu toàn bộ tính năng, thiết lập vào thư mục này; mỗi lần cập nhật phải đọc các tệp.
- Đã làm: viết nội dung cho 16 tệp; thêm `CLAUDE.md` và `AGENTS.md`. Không đổi code ứng dụng.
- Kiểm tra: chạy app bằng Chromium, kết quả ở tệp 05. Tái hiện được hai tình huống mất dữ liệu, ghi ở tệp 04.
- Còn lại: sửa vấn đề 1 và 2 trong tệp 04; bổ sung các mục "Chưa xác định" ở tệp 03, 11, 14, 15.

## 2026-12-22 đến 2026-12-23: Khởi tạo repo

- Tạo repo, đưa code ứng dụng lên (`21bd77e`) và thêm thư mục Second Brain với các tệp trống (`076cc54`).
