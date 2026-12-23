# 14. Tri thức dự án

## Mục đích

Thay việc ghi lỗi rời rạc trong Zalo, Excel hoặc ghi chú bằng một danh sách có ảnh, nhà thầu và kết quả tái kiểm, rồi xuất thành báo cáo.

## Thuật ngữ

| Thuật ngữ | Nghĩa trong app |
|---|---|
| Defect / lỗi | Một điểm chưa đạt tại công trình, có mã DF |
| Khu vực | Tầng, phòng hoặc vị trí; trong code là `room` |
| Ảnh hiện trạng | Ảnh lúc phát hiện lỗi; trong code là `before` |
| Tái kiểm | Kiểm tra lại sau khi nhà thầu sửa |
| Ảnh tái kiểm | Ảnh sau khắc phục; trong code là `after` |
| Nhà thầu | Đơn vị được ghi cho lỗi đó |

Ví dụ nội dung lỗi có trong app: hở len chân tường, bong mép giấy dán tường, nẹp WC chưa hoàn thiện.

## Đặc điểm của thiết kế hiện tại

- Dữ liệu chỉ nằm trên từng thiết bị, không tự đồng bộ. Chuyển máy bằng sao lưu JSON.
- Mã lỗi chỉ duy nhất trong một khu vực, nên khi trao đổi cần nêu cả tên khu vực.

## Quyết định ở bản 0.0.1

- Ứng dụng tên **Yomi-Defect List App**, phải native và dùng được khi không có mạng.
- Chỉ thêm tính năng có ích cho việc ghi lỗi công trình. Không lấy mã từ các dự án đọc truyện, xem phim nêu trong bảng yêu cầu.
- Chưa làm mã QR: chưa thấy công việc hiện trường nào cần đến.
- Repo công khai; bản web được giữ lại.

## Chưa xác định

- Danh sách dự án, công trình và người dùng thực tế.
- Repo `Visicons-Tools` liên quan thế nào tới app này. Hiện repo đó chỉ có README.
