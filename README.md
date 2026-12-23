# Defect List – Kiểm tra hiện trường

Ứng dụng web tĩnh tiếng Việt: nhập danh sách lỗi theo dòng, quản lý dự án và phòng, đính kèm ảnh, tái kiểm, xuất báo cáo và sao lưu JSON.

## Chạy thử

Từ thư mục này, chạy `python3 -m http.server 8000` rồi mở http://localhost:8000. Khi triển khai để dùng trên điện thoại, phục vụ các tệp qua HTTPS.

Dữ liệu hiện trường nằm trong trình duyệt. Kho này không chứa hoặc tự đồng bộ dữ liệu từ Site đang sử dụng; dùng chức năng sao lưu JSON để chuyển dữ liệu có chủ đích. Không commit bản sao lưu hoặc ảnh hiện trường.

## Tài liệu dự án

Trước mỗi lần cập nhật, đọc tất cả các tệp trong `A.I Brain - Second Brain/`, bắt đầu từ tệp 00. Sau khi cập nhật, ghi lại thay đổi vào đó.
