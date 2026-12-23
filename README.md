<p align="center">
  <a href="https://github.com/YomiHub-Project/defect-list-app/releases" rel="noopener">
 <img width="200" height="200" src="assets/icon-512.png" alt="Logo Yomi-Defect List App"></a>
</p>

<h3 align="center">Yomi-Defect List App</h3>

<div align="center">

  [![Trạng thái](https://img.shields.io/badge/tr%E1%BA%A1ng_th%C3%A1i-%C4%91ang_ph%C3%A1t_tri%E1%BB%83n-success.svg)](https://github.com/YomiHub-Project/defect-list-app/commits/main)
  [![Phiên bản](https://img.shields.io/github/v/release/YomiHub-Project/defect-list-app?label=phi%C3%AAn%20b%E1%BA%A3n)](https://github.com/YomiHub-Project/defect-list-app/releases)
  [![GitHub Issues](https://img.shields.io/github/issues/YomiHub-Project/defect-list-app.svg)](https://github.com/YomiHub-Project/defect-list-app/issues)
  [![GitHub Pull Requests](https://img.shields.io/github/issues-pr/YomiHub-Project/defect-list-app.svg)](https://github.com/YomiHub-Project/defect-list-app/pulls)
  [![License](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)

</div>

---

<p align="center">Ghi lỗi khi kiểm tra công trình: nhập danh sách lỗi, đính ảnh, tái kiểm và xuất báo cáo.<br>
Ứng dụng native cho Android và Windows, dùng được khi không có mạng.
    <br>
</p>

## 📝 Mục lục
- [Giới thiệu](#about)
- [Bắt đầu](#getting_started)
- [Chạy kiểm thử](#tests)
- [Cách sử dụng](#usage)
- [Triển khai](#deployment)
- [Công nghệ sử dụng](#built_using)
- [Việc cần làm](#todo)
- [Đóng góp](#contributing)
- [Tác giả](#authors)
- [Ghi nhận](#acknowledgement)

## 🧐 Giới thiệu <a name = "about"></a>
Yomi-Defect List App thay việc ghi lỗi rời rạc trong Zalo, Excel hoặc ghi chú bằng một danh sách thống nhất. Mỗi lỗi có mã riêng trong khu vực, ảnh hiện trạng, ảnh tái kiểm, nhà thầu, ghi chú và trạng thái. Lỗi được sắp xếp theo dự án và khu vực (tầng, phòng), rồi xuất thành báo cáo PDF, Excel, HTML hoặc ZIP.

Ứng dụng không có máy chủ và không cần đăng nhập. Dữ liệu và ảnh chỉ nằm trên thiết bị đang dùng, không tự đồng bộ sang máy khác. Bản Android, Windows và web đọc được bản sao lưu JSON của nhau, nên có thể dùng bản sao lưu để chuyển máy.

<p align="center"><img width="760" src="docs/images/windows.png" alt="Bản Windows: danh sách lỗi và chi tiết lỗi"></p>
<p align="center"><img width="250" src="docs/images/android-tong-quan.png" alt="Bản Android: tổng quan dự án"> <img width="250" src="docs/images/android-chi-tiet.png" alt="Bản Android: chi tiết lỗi"> <img width="250" src="docs/images/android-xuat.png" alt="Bản Android: xuất báo cáo"></p>

## 🏁 Bắt đầu <a name = "getting_started"></a>
Nếu chỉ cần dùng ứng dụng, tải tệp cài trong bảng dưới đây. Nếu muốn sửa mã nguồn, xem tiếp phần [Yêu cầu](#prerequisites) và [Dựng từ mã nguồn](#installing). Cách phát hành bản mới nằm ở phần [Triển khai](#deployment).

### Tải ứng dụng <a name = "download"></a>

| Thiết bị | Tải về |
|---|---|
| Android 6.0 trở lên | [APK](https://github.com/YomiHub-Project/defect-list-app/releases/download/v0.0.1/Yomi-Defect-List-App-0.0.1.apk) |
| Windows 7 SP1 trở lên, cài đặt | [setup.exe](https://github.com/YomiHub-Project/defect-list-app/releases/download/v0.0.1/Yomi-Defect-List-App-0.0.1-setup.exe) |
| Windows, chạy không cần cài | [x64](https://github.com/YomiHub-Project/defect-list-app/releases/download/v0.0.1/Yomi-Defect-List-App-0.0.1-portable-x64.zip) · [x86](https://github.com/YomiHub-Project/defect-list-app/releases/download/v0.0.1/Yomi-Defect-List-App-0.0.1-portable-x86.zip) · [ARM64](https://github.com/YomiHub-Project/defect-list-app/releases/download/v0.0.1/Yomi-Defect-List-App-0.0.1-portable-arm64.zip) |
| Windows 10 1809 trở lên, gói ứng dụng | [appxbundle](https://github.com/YomiHub-Project/defect-list-app/releases/download/v0.0.1/Yomi-Defect-List-App-0.0.1-windows.appxbundle) |

- Trên Windows, nếu không chắc nên chọn tệp nào, hãy dùng `setup.exe`. Tệp này tự chọn đúng bản cho máy và không cần quyền quản trị.
- Ứng dụng ký bằng chứng thư tự tạo, nên Windows có thể hiện cảnh báo SmartScreen. Tệp `.appxbundle` chỉ cài được trên máy đã tin cậy chứng thư Yomi-Project.
- Android sẽ hỏi quyền cài ứng dụng từ nguồn ngoài cửa hàng.
- Có thể đối chiếu tệp đã tải với [SHA256SUMS.txt](https://github.com/YomiHub-Project/defect-list-app/releases/download/v0.0.1/SHA256SUMS.txt).

> [!NOTE]
> - Bản 0.0.1 chưa được thử trên máy Windows 7 thật và máy Windows ARM64.
> - Trên Android 6, nút tải bản cập nhật trong ứng dụng báo lỗi TLS. Hãy tải APK bằng máy khác rồi chép sang cài đè; dữ liệu được giữ nguyên.

### Yêu cầu <a name = "prerequisites"></a>
Cần Git và công cụ của bản muốn dựng. Các lệnh dựng chạy trong PowerShell trên Windows.

| Bản | Công cụ |
|---|---|
| Android | JDK 17, Android SDK platform 35, build-tools 35 |
| Windows | Visual Studio Build Tools 2022 (C++ x64/x86 và ARM64), Windows SDK, NSIS 3 |
| Web | Python 3 và một trình duyệt hiện đại |

### Dựng từ mã nguồn <a name = "installing"></a>
Tải mã nguồn về máy:

```bash
git clone https://github.com/YomiHub-Project/defect-list-app.git
cd defect-list-app
```

Dựng bản Android, sau khi khai báo khóa ký của bạn (khóa không nằm trong kho):

```powershell
$env:YDL_KS = "<đường dẫn khóa .jks>"
$env:YDL_KS_PASS = "<mật khẩu>"
powershell -File android\build_android.ps1
```

Dựng bản Windows:

```powershell
powershell -File windows\build_windows.ps1
```

Chạy bản web, rồi mở http://localhost:8000:

```bash
python3 -m http.server 8000
```

Để dùng thử, dán ba dòng sau vào ô **Nhập danh sách lỗi** rồi bấm **Thêm danh sách lỗi**:

```text
Hở len chân tường
Bong mép giấy dán tường
Nẹp WC chưa hoàn thiện
```

Ứng dụng sẽ tạo ba lỗi có mã DF001, DF002 và DF003.

## 🔧 Chạy kiểm thử <a name = "tests"></a>
Kiểm thử lõi kiểm tra phần dữ liệu, sao lưu và báo cáo mà không cần mở giao diện:

```powershell
powershell -File android\tests\run_tests.ps1
YomiDefectList.exe --selftest <thư mục tạm>
```

### Kiểm thử toàn bộ quy trình
Các kịch bản mở ứng dụng thật rồi làm từng bước như người dùng: thêm dự án, nhập lỗi, đính ảnh, khôi phục, tìm kiếm, xuất báo cáo và kiểm tra cập nhật.

```powershell
python "tests/test app/kich-ban/win.py" x64
python "tests/test app/kich-ban/parts.py" partA note9
```

Cần sửa đường dẫn trong kịch bản cho hợp với máy trước khi chạy. Kết quả, ảnh và video của bản 0.0.1 nằm trong [`tests/test app`](tests/test%20app), tất cả đều dùng dữ liệu giả.

### Kiểm tra kiểu mã
Kho chưa có công cụ kiểm tra kiểu mã tự động.

## 🎈 Cách sử dụng <a name="usage"></a>
1. Chọn hoặc tạo **dự án**, **khu vực** và ngày kiểm tra.
2. Dán danh sách lỗi, mỗi dòng là một lỗi.
3. Đính ảnh hiện trạng và điền nhà thầu. Bản Android chụp được ảnh ngay trong ứng dụng.
4. Cập nhật trạng thái: *Chưa xử lý*, *Đã xử lý*, *Tái kiểm đạt* hoặc *Tái kiểm chưa đạt*.
5. Khi tái kiểm, đính ảnh sau khắc phục và ghi chú kết quả.
6. Xuất báo cáo PDF, Excel, HTML hoặc ZIP, rồi gửi hoặc in.
7. Sao lưu JSON thường xuyên và cất bản sao lưu ở nơi khác.
8. Mở **Cài Đặt Ứng Dụng** để xem phiên bản và tải bản cập nhật.

> [!WARNING]
> Khôi phục JSON sẽ **thay toàn bộ** dữ liệu đang có, không gộp. Bản Android và Windows tự lưu dữ liệu cũ trước khi thay; bản web thì không, nên hãy sao lưu trước.

Bản web có ít tính năng hơn hai bản native. Xem bảng so sánh tại [Tính năng và thiết lập](A.I%20Brain%20-%20Second%20Brain/13_tool_and_application_features_tinh_nang_cong_cu_ung_dung.md).

## 🚀 Triển khai <a name = "deployment"></a>
**Android và Windows:** dựng, ký và đóng gói theo [hướng dẫn phát hành](A.I%20Brain%20-%20Second%20Brain/03_build_release_xay_dung_ban_phat_hanh.md), rồi tải các tệp cùng `SHA256SUMS.txt` lên [Releases](https://github.com/YomiHub-Project/defect-list-app/releases) với tag dạng `v0.0.1`. Phải giữ đúng cách đặt tên tệp, vì nút cập nhật trong ứng dụng tìm tệp theo tên. Mọi bản Android phải ký bằng cùng một khóa thì mới cài đè được.

**Web:** đưa năm tệp sau lên một máy chủ web tĩnh dùng HTTPS, trong cùng một thư mục:

```text
index.html  app.js  style.css  manifest.json  icon.png
```

Giữ nguyên địa chỉ trang web. Dữ liệu gắn với tên miền, nên khi đổi tên miền phải sao lưu ở địa chỉ cũ rồi khôi phục ở địa chỉ mới.

## ⛏️ Công nghệ sử dụng <a name = "built_using"></a>
- [Java](https://dev.java/) và [Android SDK](https://developer.android.com/) - Bản Android
- [C++17](https://isocpp.org/) và [Win32](https://learn.microsoft.com/windows/win32/) - Bản Windows
- [NSIS](https://nsis.sourceforge.io/) - Bộ cài `setup.exe`
- HTML, CSS, JavaScript và [IndexedDB](https://developer.mozilla.org/docs/Web/API/IndexedDB_API) - Bản web

Ba bản chỉ dùng thư viện có sẵn của hệ điều hành hoặc trình duyệt, không kèm thư viện ngoài.

## 📌 Việc cần làm <a name = "todo"></a>
- [ ] Android 6: tải được bản cập nhật ngay trong ứng dụng
- [ ] Kiểm thử trên máy Windows 7 và máy Windows ARM64 thật
- [ ] Bản web: mở được khi mất mạng
- [ ] Bản web: đổi tên và xóa dự án

Chi tiết và các lỗi đã sửa nằm trong [Bài học kỹ thuật](A.I%20Brain%20-%20Second%20Brain/04_technical_lesson_bai_hoc_ky_thuat.md) và [Ghi chú kỹ thuật](TECHNICAL_UPDATE_NOTES.md).

## 🤝 Đóng góp <a name = "contributing"></a>
1. Trước mỗi lần cập nhật, đọc tất cả các tệp trong `A.I Brain - Second Brain/`, bắt đầu từ [tệp 00](A.I%20Brain%20-%20Second%20Brain/00_README_READ_FIRST_DOC_TRUOC.md).
2. Làm theo [quy trình cập nhật](A.I%20Brain%20-%20Second%20Brain/02_procedure_quy_trinh.md) và ghi thay đổi vào [nhật ký](A.I%20Brain%20-%20Second%20Brain/12_session%20log_nhat_ky_phien_lam_viec.md).
3. Không đưa lên kho bản sao lưu JSON, ảnh hiện trường, khóa ký, mật khẩu hoặc khóa API. Kho này công khai.
4. Mã đóng góp được phát hành theo giấy phép GPL-3.0 của kho. Mã hoặc thư viện lấy từ nơi khác phải có giấy phép tương thích.

## ✍️ Tác giả <a name = "authors"></a>
- [@trungluat88-bit](https://github.com/trungluat88-bit) - Đưa mã nguồn ban đầu lên kho
- [@kiritokmn1403](https://github.com/kiritokmn1403) - Thêm thư mục Second Brain

Xem thêm danh sách [người đóng góp](https://github.com/YomiHub-Project/defect-list-app/contributors) đã tham gia dự án.

## 🎉 Ghi nhận <a name = "acknowledgement"></a>
- Mã nguồn phát hành theo giấy phép **GPL-3.0**, xem [LICENSE](LICENSE)
- Bố cục README theo mẫu Standard của [The Documentation Compendium](https://github.com/race2infinity/The-Documentation-Compendium)
- Bản Android do Google Antigravity viết, bản Windows do Claude viết; Claude rà soát và kiểm thử cả hai
