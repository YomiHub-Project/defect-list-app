# 10. Cấu trúc thư mục dự án

```text
defect-list-app/
├── android/        Ứng dụng Android native (src, res, tests, build_android.ps1)
├── windows/        Ứng dụng Windows native (src, res, build_windows.ps1)
├── packaging/      setup.exe, portable, .appxbundle (package.ps1)
├── assets/         Logo các cỡ
├── tools/          make_logo.py: tạo bộ logo
├── docs/           Đặc tả chung, phiếu giao việc và nhật ký Antigravity, ảnh minh họa
├── tests/test app/ Kết quả, ảnh, video và kịch bản kiểm thử
├── Output/         Các tệp cài của bản mới nhất và SHA256SUMS.txt
├── TECHNICAL_UPDATE_NOTES.md  Ghi chú kỹ thuật từng bản
├── index.html      Bản web: khung giao diện
├── app.js          Toàn bộ logic
├── style.css       Giao diện
├── manifest.json   Thông tin cài app vào màn hình chính
├── icon.png        Biểu tượng 192 × 192
├── README.md       Giới thiệu, cách chạy, cách dùng, việc cần làm
├── LICENSE         Giấy phép GPL-3.0
├── CLAUDE.md       Quy tắc cho Claude Code
├── AGENTS.md       Quy tắc cho các công cụ A.I khác
└── A.I Brain - Second Brain/
    ├── 00 … 17     Tài liệu dự án (mục lục ở tệp 00)
    └── desktop.ini Tệp của Google Drive trên Windows, app không dùng
```

Tên thư mục và tên tệp có dấu cách, nên khi dùng dòng lệnh phải đặt trong dấu ngoặc kép.
