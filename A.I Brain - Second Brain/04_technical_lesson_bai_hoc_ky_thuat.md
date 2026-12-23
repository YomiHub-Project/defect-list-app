# 04. Bài học kỹ thuật

## Vấn đề còn lại (2026-12-23)

| # | Mức | Vấn đề |
|---|---|---|
| 1 | Trung bình | Bản web chưa mở được khi mất mạng và chưa xin quyền lưu trữ bền vững. Cần dùng offline thì dùng bản Android hoặc Windows. |
| 2 | Thấp | Bản web chưa đổi tên, xóa được dự án; thanh tiến độ của bản web đo tỷ lệ lỗi có ảnh. Hai bản native đã có. |
| 3 | Chưa kiểm thử | Windows 7 thật và máy ARM64: mới kiểm tra được thư viện và phiên bản hệ con của tệp exe. |
| 4 | Trung bình | Android 6: nút tải bản cập nhật báo lỗi TLS vì máy thiếu chứng chỉ gốc ISRG Root X1 mà máy chủ tải tệp của GitHub đang dùng. Các tính năng khác không bị ảnh hưởng. Cách tránh: chép APK từ máy khác rồi cài đè. Hướng sửa: kèm chứng chỉ gốc này trong APK, chỉ dùng cho việc tải cập nhật. |

## Đã sửa ngày 2026-12-23

| Bản | Lỗi | Nguyên nhân và cách sửa |
|---|---|---|
| Web | Đọc IndexedDB lỗi thì tạo "Dự án mẫu" rồi lưu đè | Lỗi đọc nay dừng app và báo, không ghi gì |
| Web | Hai tab ghi đè dữ liệu của nhau | Thêm số `rev`; tab cũ bị từ chối ghi và tự nạp lại |
| Web | Mỗi ký tự gõ ghi lại toàn bộ dữ liệu | Gộp lần ghi: 200 ký tự còn 1 lần ghi |
| Android | Xoay máy khi đang khôi phục làm dữ liệu cũ ghi đè dữ liệu vừa khôi phục | Việc khôi phục gắn với ứng dụng, không gắn với màn hình |
| Android | Xoay máy khi đang xử lý ảnh làm mất ảnh | Như trên |
| Android | Sao lưu, khôi phục nạp mọi ảnh vào RAM | Đọc, ghi từng ảnh một |
| Android, Windows | Thiếu một tệp ảnh thì không sao lưu được gì | Bỏ qua ảnh thiếu và báo số lượng |
| Android | Xoay máy khi đang kiểm tra bản sao lưu thì việc khôi phục bị hủy mà không báo | Khai `configChanges` để màn hình không bị tạo lại |
| Windows | Tệp dữ liệu bị chương trình khác giữ lúc lưu thì phải sửa tiếp mới lưu lại | Thử lại ngay vài lần, sau đó cứ 3 giây một lần |
| Android | Cả hai tệp dữ liệu hỏng thì kẹt ở chế độ chỉ đọc | Cho bắt đầu lại sau khi giữ riêng tệp hỏng |

## Bài học về ứng dụng

- Đọc lỗi khác với không có dữ liệu. Đọc lỗi thì không được ghi.
- Công việc dài trên Android không được gắn với Activity, vì xoay máy sẽ tạo Activity mới.
- Bản appx bị Windows chuyển hướng `AppData` sang thư mục riêng. Muốn hiện đường dẫn thật cho người dùng, dùng `GetFinalPathNameByHandle`.
- Hiển thị dữ liệu người dùng bằng `textContent`; trong báo cáo HTML phải qua `esc()`. Trong XLSX ghi dạng chuỗi để `=SUM(…)` không thành công thức.
- Mã lỗi không được dùng lại sau khi xóa, để báo cáo cũ không trỏ nhầm lỗi.
- Ứng dụng đóng bằng tin nhắn thường khi cài đè, không `taskkill /F`, để kịp lưu.

## Bài học về kiểm thử

- **Một kịch bản có thể báo đạt giả.** Lần đầu, bài thử tìm thấy tên dự án ngay trong ô đang nhập rồi tính là đã thêm. Phải kiểm tra hộp thoại đã đóng và tên hiện ở màn hình chính. Luôn xem lại video hoặc ảnh khi có chỗ lạ.
- Dữ liệu thử phải khác nhau rõ ràng. Hai tệp sao lưu có dự án cùng tên cũng làm bài thử khôi phục đạt giả; nay so số ảnh.
- Trước khi đưa video lên repo công khai, xem từng đoạn: hộp chọn tệp, thông báo có đường dẫn, bảng chia sẻ, gợi ý bàn phím đều có thể lộ thông tin riêng.
- Từ Android 9, `uiautomator` đọc nút hộp thoại là chữ hoa ("THÊM"). So chữ không phân biệt hoa, thường.
- Ô nhập nhiều dòng của Windows không gửi `EN_CHANGE` khi nhận `WM_SETTEXT`; dùng `EM_REPLACESEL` để giống gõ thật.
- Android 6: mục Downloads trong trình chọn tệp không thấy tệp chép bằng `adb push`; vào Internal storage › Download.
- Chạy nhiều máy ảo cùng lúc với việc dựng ứng dụng làm máy ảo quá chậm và bài thử trượt oan.
- Thử nút cập nhật bằng Release thật trên từng đời Android. Kiểm tra bản mới và tải tệp đi qua hai máy chủ dùng chứng chỉ khác nhau, nên kiểm tra được chưa chắc đã tải được.
