# 02. Quy trình

## Khi cập nhật ứng dụng

1. Đọc tất cả các tệp 00 đến 17 trong thư mục này.
2. Lấy code mới nhất từ `main`.
3. Sửa code trong phạm vi yêu cầu.
4. Kiểm tra theo tệp 05.
5. Cập nhật tài liệu liên quan, `TECHNICAL_UPDATE_NOTES.md` và thêm mục vào tệp 12.
6. Commit, ghi rõ thay đổi, rồi đẩy thẳng lên `main`. Không dùng force-push.
7. Báo cho người dùng đã thay đổi gì và kết quả kiểm tra.

Chỉ dùng nhánh riêng, pull request hoặc chờ duyệt khi người dùng yêu cầu.

## Khi kiểm tra hiện trường bằng app

1. Chọn hoặc tạo dự án, khu vực và ngày kiểm tra.
2. Dán danh sách lỗi, mỗi dòng một lỗi, rồi bấm **Thêm danh sách lỗi**.
3. Đính ảnh hiện trạng, điền nhà thầu.
4. Khi nhà thầu sửa xong, chuyển sang **Đã xử lý**.
5. Tái kiểm: đính ảnh tái kiểm, ghi chú, chọn **Tái kiểm đạt** hoặc **Tái kiểm chưa đạt**.
6. Xuất báo cáo, rồi tải bản sao lưu JSON.

Thứ tự trạng thái trên là cách dùng dự kiến. App không ép buộc và cho chọn trạng thái bất kỳ.
