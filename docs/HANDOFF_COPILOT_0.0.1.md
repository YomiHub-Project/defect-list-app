# Giao việc: GitHub Copilot, bản Windows 0.0.1

Claude điều phối, rà soát, gộp và đẩy GitHub. Chủ dự án đã xác nhận yêu cầu lúc 15:23 ngày 23/12/2026.


**Chỉ làm trong worktree** `D:\A.I Project\A.I Project - Yomi-Defect List App\wt-windows`, nhánh `copilot/windows`, và chỉ ghi vào thư mục `windows/`.
Đọc trước: `docs/SPEC_0.0.1.md` (chuẩn bắt buộc), `CLAUDE.md`, `A.I Brain - Second Brain/*.md`, `app.js`.

## Việc

1. `windows/src/`: C++17, Win32 + GDI+, không thư viện ngoài.
   - `core/`: json, model, store (ghi nguyên tử, không ghi đè khi đọc lỗi), backup, report (html/xlsx/zip/pdf). Không phụ thuộc giao diện.
   - `ui/`: cửa sổ chính ba cột, chi tiết lỗi, xem ảnh, hộp Cài Đặt Ứng Dụng.
   - `update/`: WinHTTP theo mục 5 của SPEC (thử TLS 1.3, lùi về 1.2).
   - `selftest`: `YomiDefectList.exe --selftest <thư mục tạm>` chạy kiểm thử core, trả mã thoát 0 khi đạt.
2. `windows/build_windows.ps1`: MSVC v143 `/MT /O1 /GL`, x86, x64, ARM64; subsystem 6.01 cho x86/x64. Chỉ biên dịch; đóng gói và ký do Claude làm.
3. `windows/res/`: .rc, manifest (PerMonitorV2, ComCtl32 v6, supportedOS Windows 7 đến 11). Biểu tượng `app.ico` do Claude thêm.

## Không được

Không đẩy lên GitHub, không sửa `main`, không tạo Release, không xóa tệp ngoài `windows/`, không cài phần mềm, không đổi thiết lập máy, không đọc hay ghi khóa ký.

## Báo cáo

Commit cục bộ vào `copilot/windows` ở mỗi mốc. Ghi tiến độ 5 phút một lần vào `windows/PROGRESS_COPILOT.md`. Xong thì ghi dòng `[Copilot] WINDOWS DONE`. Hết token thì ghi `COPILOT HET TOKEN — con lai: …`. Chỉ ghi đạt với kiểm thử đã chạy thật.
