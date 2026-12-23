<p align="center">
  <img width="120" height="120" src="icon.png" alt="Logo Defect List">
</p>

<h3 align="center">Defect List – Kiểm tra hiện trường</h3>

<div align="center">

  ![Trạng thái](https://img.shields.io/badge/tr%E1%BA%A1ng_th%C3%A1i-%C4%91ang_ph%C3%A1t_tri%E1%BB%83n-success.svg)
  ![Ngôn ngữ](https://img.shields.io/badge/ng%C3%B4n_ng%E1%BB%AF-ti%E1%BA%BFng_Vi%E1%BB%87t-blue.svg)
  ![Kho riêng tư](https://img.shields.io/badge/kho-ri%C3%AAng_t%C6%B0-lightgrey.svg)

</div>

---

<p align="center">Web app ghi lỗi khi kiểm tra công trình: nhập danh sách lỗi, đính ảnh, tái kiểm và xuất báo cáo.
    <br>
</p>

## 📝 Mục lục
- [Giới thiệu](#about)
- [Bắt đầu](#getting_started)
- [Kiểm tra](#tests)
- [Cách sử dụng](#usage)
- [Triển khai](#deployment)
- [Công nghệ sử dụng](#built_using)
- [Việc cần làm](#todo)
- [Đóng góp](#contributing)
- [Tác giả](#authors)
- [Ghi nhận](#acknowledgement)

## 🧐 Giới thiệu <a name = "about"></a>
Defect List thay việc ghi lỗi rời rạc trong Zalo, Excel hoặc ghi chú bằng một danh sách thống nhất. Mỗi lỗi có mã riêng trong khu vực, ảnh hiện trạng, ảnh tái kiểm, nhà thầu, ghi chú và trạng thái. Lỗi được sắp xếp theo dự án và khu vực (tầng, phòng), rồi xuất thành báo cáo kèm ảnh.

App chạy hoàn toàn trong trình duyệt, không có máy chủ hay đăng nhập. **Dữ liệu và ảnh chỉ nằm trên thiết bị đang dùng, không tự đồng bộ sang máy khác.** Hãy tải bản sao lưu JSON thường xuyên và dùng bản đó khi cần chuyển máy.

## 🏁 Bắt đầu <a name = "getting_started"></a>
Các bước dưới đây giúp bạn chạy app trên máy để phát triển và kiểm tra. Xem [Triển khai](#deployment) để đưa app lên site thật.

### Yêu cầu
Cần Git, Python 3 và một trình duyệt hiện đại. Không cần cài thư viện hay build.

```bash
git --version
python3 --version
```

### Cài đặt
Tải code về máy (tài khoản GitHub phải có quyền truy cập kho này):

```bash
git clone https://github.com/YomiHub-Project/defect-list-app.git
cd defect-list-app
```

Chạy máy chủ web trên máy:

```bash
python3 -m http.server 8000
```

Mở http://localhost:8000. Để dùng thử, dán ba dòng sau vào ô **Nhập danh sách lỗi** rồi bấm **Thêm danh sách lỗi**:

```text
Hở len chân tường
Bong mép giấy dán tường
Nẹp WC chưa hoàn thiện
```

App sẽ tạo ba lỗi có mã DF001, DF002 và DF003.

## 🔧 Kiểm tra <a name = "tests"></a>
Kho chưa có kiểm thử tự động hoặc kiểm tra kiểu code. Trước khi cập nhật, hãy kiểm tra bằng tay theo [danh sách kiểm tra](A.I%20Brain%20-%20Second%20Brain/05_testing_kiem_tra.md).

## 🎈 Cách sử dụng <a name="usage"></a>
1. Chọn hoặc tạo **dự án**, **khu vực** và ngày kiểm tra.
2. Dán danh sách lỗi, mỗi dòng là một lỗi.
3. Chụp hoặc chọn ảnh hiện trạng, điền nhà thầu.
4. Cập nhật trạng thái: *Chưa xử lý*, *Đã xử lý*, *Tái kiểm đạt* hoặc *Tái kiểm chưa đạt*.
5. Khi tái kiểm, đính ảnh sau khắc phục và ghi chú kết quả.
6. Xuất báo cáo: chọn **Xem / In PDF** hoặc **Tải HTML**.
7. Bấm **⚙** để tải bản sao lưu JSON.

> [!WARNING]
> - Chỉ mở app ở **một tab**. Nếu mở hai tab, tab lưu sau sẽ ghi đè dữ liệu của tab lưu trước.
> - Khôi phục bản sao lưu sẽ **thay toàn bộ** dữ liệu đang có, không gộp.
> - App chưa mở được khi mất mạng.

Xem đầy đủ tại [Tính năng và thiết lập](A.I%20Brain%20-%20Second%20Brain/13_tool_and_application_features_tinh_nang_cong_cu_ung_dung.md).

## 🚀 Triển khai <a name = "deployment"></a>
Đưa năm tệp sau lên một máy chủ web tĩnh, giữ chúng trong cùng thư mục:

```text
index.html  app.js  style.css  manifest.json  icon.png
```

- Site phải dùng **HTTPS**, nếu không app sẽ không chạy đúng.
- Giữ nguyên địa chỉ site. Dữ liệu gắn với tên miền, nên khi đổi tên miền phải sao lưu ở địa chỉ cũ rồi khôi phục ở địa chỉ mới.
- Nhắc người dùng tải bản sao lưu trước khi phát hành bản mới.

## ⛏️ Công nghệ sử dụng <a name = "built_using"></a>
- HTML, CSS và JavaScript thuần - Giao diện và logic
- [IndexedDB](https://developer.mozilla.org/en-US/docs/Web/API/IndexedDB_API) - Lưu dữ liệu và ảnh trên thiết bị
- [Canvas API](https://developer.mozilla.org/en-US/docs/Web/API/Canvas_API) - Thu nhỏ và nén ảnh
- [Web App Manifest](https://developer.mozilla.org/en-US/docs/Web/Progressive_web_apps/Manifest) - Thêm app vào màn hình chính

## 📌 Việc cần làm <a name = "todo"></a>
- [ ] Ngăn mất dữ liệu khi đọc bộ nhớ bị lỗi lúc mở app
- [ ] Ngăn hai tab ghi đè dữ liệu của nhau
- [ ] Giảm lượng dữ liệu phải lưu lại mỗi lần gõ
- [ ] Mở được app khi mất mạng
- [ ] Đổi tên và xóa dự án

Chi tiết nằm trong [Bài học kỹ thuật](A.I%20Brain%20-%20Second%20Brain/04_technical_lesson_bai_hoc_ky_thuat.md).

## 🤝 Đóng góp <a name = "contributing"></a>
1. Trước mỗi lần cập nhật, đọc tất cả các tệp trong `A.I Brain - Second Brain/`, bắt đầu từ [tệp 00](A.I%20Brain%20-%20Second%20Brain/00_README_READ_FIRST_DOC_TRUOC.md).
2. Làm theo [quy trình cập nhật](A.I%20Brain%20-%20Second%20Brain/02_procedure_quy_trinh.md) và ghi thay đổi vào [nhật ký](A.I%20Brain%20-%20Second%20Brain/12_session%20log_nhat_ky_phien_lam_viec.md).
3. Không commit bản sao lưu JSON, ảnh hiện trường, mật khẩu hoặc khóa API.

## ✍️ Tác giả <a name = "authors"></a>
- [@trungluat88-bit](https://github.com/trungluat88-bit) - Đưa mã nguồn ban đầu lên kho
- [@kiritokmn1403](https://github.com/kiritokmn1403) - Thêm thư mục Second Brain

Xem thêm danh sách [người đóng góp](https://github.com/YomiHub-Project/defect-list-app/contributors).

## 🎉 Ghi nhận <a name = "acknowledgement"></a>
- Bố cục README dựa trên mẫu Standard của [The Documentation Compendium](https://github.com/race2infinity/The-Documentation-Compendium)
