# 03. Dựng và phát hành

## Android

Cần JDK 17, Android SDK platform 35 và build-tools 35.

```powershell
powershell -File android\tests\run_tests.ps1
$env:YDL_KS = "<đường dẫn khóa .jks ngoài repo>"; $env:YDL_KS_PASS = "<mật khẩu>"
powershell -File android\build_android.ps1
```

- **Khóa ký nằm ngoài repo.** Mọi bản sau phải ký bằng đúng khóa của bản 0.0.1, nếu không điện thoại sẽ từ chối cài đè.

## Windows

Cần Visual Studio Build Tools 2022 (C++ x64/x86 và ARM64), Windows SDK, NSIS 3.

```powershell
powershell -File windows\build_windows.ps1
$env:YDL_PFX = "<chứng thư .pfx ngoài repo>"; $env:YDL_PFX_PASS = "<mật khẩu>"; $env:YDL_NSIS = "<đường dẫn makensis.exe>"
powershell -File packaging\package.ps1 -Version 0.0.1 -Out <thư mục ra>
```

- Ra `setup.exe` (một tệp cho x86, x64, ARM64), ba tệp portable `.zip` và một `.appxbundle`.
- Chứng thư tự ký `CN=Yomi-Project`. Máy khác phải tin cậy chứng thư này mới cài được `.appxbundle`; `setup.exe` và portable không cần.

## Phát hành trên GitHub

1. Đổi số phiên bản ở `windows/res/resource.h`, `android/AndroidManifest.xml`, `Updater.java`.
2. Tag dạng `v0.0.1`. **Giữ đúng tên tệp**, vì nút cập nhật trong ứng dụng tìm theo tên:
   `Yomi-Defect-List-App-<bản>-portable-<x64|x86|arm64>.zip`, `…-windows.appxbundle`, `…-setup.exe`, `….apk`, `SHA256SUMS.txt`.
3. Ứng dụng từ chối tệp không có trong `SHA256SUMS.txt` hoặc sai mã.
4. Tải lại mọi tệp từ GitHub, so SHA-256, rồi ghi vào tệp 16.
5. Đổi số phiên bản trong các link tải của `README.md`, vì chúng trỏ thẳng tới từng tệp.

## Web

- Chạy thử: `python3 -m http.server 8000`, mở http://localhost:8000.
- Đưa `index.html`, `app.js`, `style.css`, `manifest.json`, `icon.png` lên máy chủ web tĩnh, dùng **HTTPS** (hoặc localhost) vì app dùng `crypto.randomUUID()`.
- **Giữ nguyên địa chỉ site.** Dữ liệu gắn với tên miền; đổi tên miền thì phải chuyển bằng sao lưu và khôi phục.

## Chưa xác định

- Địa chỉ site web đang sử dụng.
