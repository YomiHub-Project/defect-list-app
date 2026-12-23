<p align="center">
  <img width="120" height="120" src="icon.png" alt="Logo Defect List">
</p>

<h3 align="center">Yomi-Defect List App</h3>

<div align="center">

  [![Tải về](https://img.shields.io/github/v/release/YomiHub-Project/defect-list-app?label=t%E1%BA%A3i%20v%E1%BB%81)](https://github.com/YomiHub-Project/defect-list-app/releases)
  ![Nền tảng](https://img.shields.io/badge/Android%206.0%2B%20%7C%20Windows%207%2B-native-087f72.svg)
  ![Ngôn ngữ](https://img.shields.io/badge/ng%C3%B4n_ng%E1%BB%AF-ti%E1%BA%BFng_Vi%E1%BB%87t-blue.svg)

</div>

---

<p align="center">Ghi lỗi khi kiểm tra công trình: nhập danh sách lỗi, đính ảnh, tái kiểm và xuất báo cáo. Ứng dụng native, dùng được khi không có mạng.
    <br>
</p>

<p align="center"><img width="760" src="docs/images/windows.png" alt="Bản Windows"></p>
<p align="center"><img width="250" src="docs/images/android-tong-quan.png" alt="Bản Android: tổng quan"> <img width="250" src="docs/images/android-chi-tiet.png" alt="Bản Android: chi tiết lỗi"> <img width="250" src="docs/images/android-xuat.png" alt="Bản Android: xuất báo cáo"></p>

## ⬇️ Tải về <a name = "download"></a>
Vào trang **[Releases](https://github.com/YomiHub-Project/defect-list-app/releases)** và chọn tệp hợp với máy:

| Máy của bạn | Tệp |
|---|---|
| Điện thoại, máy tính bảng Android 6.0 trở lên | `Yomi-Defect-List-App-0.0.1.apk` |
| Windows 7 SP1 trở lên, cài đặt bình thường | `Yomi-Defect-List-App-0.0.1-setup.exe` |
| Windows, chạy ngay không cài (USB) | `…-portable-x64.zip`, `…-portable-x86.zip` hoặc `…-portable-arm64.zip` |
| Windows 10 1809 trở lên, gói ứng dụng | `…-windows.appxbundle` |

- `setup.exe` tự chọn đúng bản cho máy và không cần quyền quản trị. Nếu không chắc, hãy dùng tệp này.
- Ứng dụng ký bằng chứng thư tự tạo, nên Windows có thể hiện cảnh báo SmartScreen. Tệp `.appxbundle` chỉ cài được trên máy đã tin cậy chứng thư Yomi-Project.
- Android sẽ hỏi quyền cài ứng dụng từ nguồn ngoài cửa hàng.
- Đối chiếu mã của tệp tải về với `SHA256SUMS.txt` trên cùng trang.

## 📝 Mục lục
- [Tải về](#download)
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
Yomi-Defect List App thay việc ghi lỗi rời rạc trong Zalo, Excel hoặc ghi chú bằng một danh sách thống nhất. Mỗi lỗi có mã riêng trong khu vực, ảnh hiện trạng, ảnh tái kiểm, nhà thầu, ghi chú và trạng thái. Lỗi được sắp xếp theo dự án và khu vực (tầng, phòng), rồi xuất thành báo cáo PDF, Excel, HTML hoặc ZIP.

Không có máy chủ hay đăng nhập. **Dữ liệu và ảnh chỉ nằm trên thiết bị đang dùng, không tự đồng bộ sang máy khác.** Hãy sao lưu JSON thường xuyên và dùng bản đó khi cần chuyển máy; bản Android, Windows và web đọc được bản sao lưu của nhau.

## 🏁 Bắt đầu <a name = "getting_started"></a>
Người dùng chỉ cần [tải về](#download). Phần này dành cho người phát triển.

```bash
git clone https://github.com/YomiHub-Project/defect-list-app.git
```

| Bản | Thư mục | Cách dựng |
|---|---|---|
| Android (Java, không Gradle) | `android/` | `powershell -File android\build_android.ps1` |
| Windows (C++17, Win32) | `windows/`, `packaging/` | `powershell -File windows\build_windows.ps1`, rồi `packaging\package.ps1` |
| Web | thư mục gốc | Không cần dựng: `python3 -m http.server 8000` |

Yêu cầu và cách ký xem [tệp 03](A.I%20Brain%20-%20Second%20Brain/03_build_release_xay_dung_ban_phat_hanh.md).

## 🔧 Kiểm tra <a name = "tests"></a>
- Lõi Android: `powershell -File android\tests\run_tests.ps1`
- Lõi Windows: `YomiDefectList.exe --selftest <thư mục>`
- Kết quả, ảnh và video thử từng tính năng: [`tests/test app`](tests/test%20app). Dữ liệu trong đó là dữ liệu giả.

## 🎈 Cách sử dụng <a name="usage"></a>
1. Chọn hoặc tạo **dự án**, **khu vực** và ngày kiểm tra.
2. Dán danh sách lỗi, mỗi dòng là một lỗi.
3. Chụp hoặc chọn ảnh hiện trạng, điền nhà thầu.
4. Cập nhật trạng thái: *Chưa xử lý*, *Đã xử lý*, *Tái kiểm đạt* hoặc *Tái kiểm chưa đạt*.
5. Khi tái kiểm, đính ảnh sau khắc phục và ghi chú kết quả.
6. Xuất báo cáo PDF, Excel, HTML hoặc ZIP; chia sẻ hoặc in ngay.
7. **Sao lưu JSON** thường xuyên. **Khôi phục JSON** thay toàn bộ dữ liệu đang có; bản native tự lưu dữ liệu cũ trước khi thay.
8. **Cài Đặt Ứng Dụng**: xem phiên bản, kiểm tra và tải bản cập nhật.

Xem đầy đủ tại [Tính năng và thiết lập](A.I%20Brain%20-%20Second%20Brain/13_tool_and_application_features_tinh_nang_cong_cu_ung_dung.md).

## 🚀 Triển khai <a name = "deployment"></a>
Bản native: tải lên Releases theo [tệp 03](A.I%20Brain%20-%20Second%20Brain/03_build_release_xay_dung_ban_phat_hanh.md). Bản web: đưa năm tệp sau lên một máy chủ web tĩnh, giữ chúng trong cùng thư mục:

```text
index.html  app.js  style.css  manifest.json  icon.png
```

- Site phải dùng **HTTPS**, nếu không app sẽ không chạy đúng.
- Giữ nguyên địa chỉ site. Dữ liệu gắn với tên miền, nên khi đổi tên miền phải sao lưu ở địa chỉ cũ rồi khôi phục ở địa chỉ mới.
- Nhắc người dùng tải bản sao lưu trước khi phát hành bản mới.

## ⛏️ Công nghệ sử dụng <a name = "built_using"></a>
- Android: Java và Android SDK, không thư viện ngoài
- Windows: C++17, Win32, GDI, WIC, WinHTTP, không thư viện ngoài
- Web: HTML, CSS, JavaScript thuần, IndexedDB, Canvas

## 📌 Việc cần làm <a name = "todo"></a>
- [x] Ngăn mất dữ liệu khi đọc bộ nhớ bị lỗi lúc mở app
- [x] Ngăn hai tab ghi đè dữ liệu của nhau
- [x] Giảm lượng dữ liệu phải lưu lại mỗi lần gõ
- [x] Dùng được khi mất mạng, đổi tên và xóa dự án (bản native)
- [ ] Bản web: mở được khi mất mạng, đổi tên và xóa dự án
- [ ] Kiểm thử trên máy Windows 7 và máy Windows ARM64 thật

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
