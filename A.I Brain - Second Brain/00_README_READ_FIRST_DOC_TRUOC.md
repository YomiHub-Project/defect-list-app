# 00. Đọc tệp này trước

Thư mục này là bộ nhớ chung của dự án **Defect List**, dành cho cả người và A.I. Cập nhật lần cuối: 2026-12-23.

## Quy tắc bắt buộc

1. **Trước mỗi lần cập nhật repo**, đọc tất cả các tệp 00 đến 17 trong thư mục này và `TECHNICAL_UPDATE_NOTES.md` ở thư mục gốc.
2. **Sau khi thay đổi**, cập nhật các tệp liên quan trong cùng lần đẩy lên GitHub, và thêm một mục vào tệp 12 (nhật ký).
3. **Đẩy thẳng lên nhánh `main` trên GitHub sau mỗi lần cập nhật**, không cần hỏi lại hay tạo pull request. Chỉ làm khác khi người dùng yêu cầu khác.
4. Nếu tài liệu khác với code thì code đúng. Sửa lại tài liệu ngay.
5. Chỉ ghi điều đã kiểm chứng. Điều chưa biết thì ghi "Chưa xác định", không đoán.
6. Không ghi mật khẩu, khóa API, bản sao lưu hoặc ảnh hiện trường vào đây.

Quy tắc này cũng nằm trong `CLAUDE.md` và `AGENTS.md` ở thư mục gốc để công cụ A.I tự nạp.

## Tóm tắt dự án

**Yomi-Defect List App** ghi lỗi khi kiểm tra công trình: nhập lỗi, đính ảnh, tái kiểm, xuất báo cáo. Có ba bản: Android native (`android/`), Windows native (`windows/`) và web (tệp ở thư mục gốc). Không có máy chủ. Dữ liệu nằm trên từng thiết bị; chuyển giữa các bản bằng tệp sao lưu JSON chung định dạng.

## Mục lục

| Tệp | Nội dung | Cập nhật khi |
|---|---|---|
| 01 | Kiến trúc, mô hình dữ liệu | Đổi cấu trúc code hoặc dữ liệu |
| 02 | Quy trình làm việc | Đổi cách làm |
| 03 | Chạy và phát hành | Đổi cách triển khai |
| 04 | Bài học kỹ thuật, lỗi đã biết | Phát hiện hoặc sửa lỗi |
| 05 | Kiểm tra | Thêm hoặc đổi tính năng |
| 06 | Công cụ sử dụng | Thêm công cụ, thư viện |
| 07 | Quy tắc thực hiện | Có quy tắc mới |
| 08 | Mẹo làm việc với A.I | Có kinh nghiệm mới |
| 09 | Điều phối tác nhân A.I | Đổi cách phân việc |
| 10 | Cấu trúc thư mục | Thêm, xóa, đổi tên tệp |
| 11 | Bàn giao | Đổi các bước bàn giao |
| 12 | Nhật ký phiên làm việc | **Mỗi lần cập nhật** |
| 13 | Tính năng và thiết lập | Thêm hoặc đổi tính năng |
| 14 | Tri thức nghiệp vụ | Có thuật ngữ, quyết định mới |
| 15 | Quy tắc văn phòng | Có quy định mới |
| 16 | Danh sách phiên bản ứng dụng | **Mỗi lần phát hành** |
| 17 | Cách viết README trên GitHub | Đổi mẫu hoặc quy ước README |
