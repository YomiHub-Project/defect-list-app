// Yomi-Defect List App - Windows UI (Win32, no frameworks).
#include "core.h"
#include <windowsx.h>
#include <commctrl.h>
#include <commdlg.h>
#include <cderr.h>
#include <shellapi.h>
#include <shlobj.h>
#include <objbase.h>
#include <algorithm>
#include <cmath>
#include <thread>
#include "../res/resource.h"

static const COLORREF cHead = RGB(0x15, 0x2F, 0x3A), cTeal = RGB(0x08, 0x7F, 0x72), cBg = RGB(0xED, 0xF2, 0xF3), cInk = RGB(0x17, 0x32, 0x3D), cMuted = RGB(0x58, 0x6C, 0x75), cLine = RGB(0xDA, 0xE3, 0xE6), cDanger = RGB(0xB0, 0x44, 0x41), cSoft = RGB(0xE0, 0xF3, 0xF0);
enum { WM_UPD = WM_APP + 1, WM_STRIP = WM_APP + 2, T_SAVE = 1 };
enum { F_ALL = 0, F_NOPHOTO = 1 };

static HINSTANCE gInst; static HWND gMain; static int gDpi = 96; static UINT gShowMsg;
static HFONT gFont, gBold, gBig, gSmall; static HBRUSH gBgBrush, gWhite;
static std::unique_ptr<Store> gStore; static State gState; static bool gDirty, gLoading, gPortable; static wstring gStatus; static bool gStatusBad;
static wstring gCurrent;                           // id of the item shown on the right
static vector<wstring> gShown;                     // ids in the list, same order
static HWND hProject, hRoom, hDate, hSource, hSearch, hFilter, hList, hText, hContractor, hItemStatus, hNote, hReview, hBefore, hAfter;
static int S(int v) { return MulDiv(v, gDpi, 96); }

// ---------------------------------------------------------------- helpers
static int ask(HWND w, const wstring& m, UINT f) { return MessageBoxW(w, m.c_str(), APP_NAME, f); }
static void errorBox(const wstring& m, HWND w = nullptr) { ask(w ? w : gMain, m, MB_OK | MB_ICONWARNING); }
static wstring getText(HWND h) { int n = GetWindowTextLengthW(h); wstring s(n + 1, 0); n = GetWindowTextW(h, &s[0], n + 1); s.resize(n); return s; }
static wstring toLf(wstring s) { s.erase(std::remove(s.begin(), s.end(), L'\r'), s.end()); return s; }
static wstring toCrLf(const wstring& s) { wstring r; for (wchar_t c : toLf(s)) { if (c == L'\n') r += L'\r'; r += c; } return r; }
static void setText(HWND h, const wstring& s) { bool k = gLoading; gLoading = true; SetWindowTextW(h, toCrLf(s).c_str()); gLoading = k; }
static void setDate(HWND h, const wstring& d) {
  SYSTEMTIME t = {}; int y, m, dd;
  bool ok = swscanf_s(d.c_str(), L"%d-%d-%d", &y, &m, &dd) == 3 && y > 1601 && m >= 1 && m <= 12 && dd >= 1 && dd <= 31;
  t.wYear = (WORD)y; t.wMonth = (WORD)m; t.wDay = (WORD)dd;
  bool k = gLoading; gLoading = true;
  if (!ok || !DateTime_SetSystemtime(h, GDT_VALID, &t)) DateTime_SetSystemtime(h, GDT_NONE, &t);
  gLoading = k;
}
static wstring getDate(HWND h) { SYSTEMTIME t; if (DateTime_GetSystemtime(h, &t) != GDT_VALID) return L""; wchar_t b[16]; swprintf_s(b, L"%04d-%02d-%02d", t.wYear, t.wMonth, t.wDay); return b; }
static Item* findItem(const wstring& id) { if (!id.empty()) for (auto& i : gState.room().items) if (i.id == id) return &i; return nullptr; }
static void status(const wstring& s, bool bad = false) { gStatus = s; gStatusBad = bad; if (gMain) { RECT r; GetClientRect(gMain, &r); r.top = r.bottom - S(28); InvalidateRect(gMain, &r, FALSE); } }
static bool saveNow() {
  KillTimer(gMain, T_SAVE);
  if (!gDirty) return true;
  try { gStore->save(gState); gDirty = false; status(L"✓ Đã lưu trên máy này"); return true; }
  catch (const AppError& e) { status(L"Không thể lưu – hãy sao lưu ngay. " + toLf(e.msg).substr(0, 120), true); SetTimer(gMain, T_SAVE, 3000, nullptr); return false; }  // keep trying
}
static void touch(bool now = false) { if (gStore->readOnly) return; gDirty = true; status(L"Đang lưu…"); if (now) saveNow(); else SetTimer(gMain, T_SAVE, 600, nullptr); }
static bool guard() { if (!gStore->readOnly) return true; errorBox(L"Ứng dụng đang ở chế độ chỉ xem vì không đọc được dữ liệu. Không có thay đổi nào được ghi."); return false; }
static void makeFonts() {
  for (HFONT* f : {&gFont, &gBold, &gBig, &gSmall}) if (*f) { DeleteObject(*f); *f = nullptr; }
  auto mk = [](int px, int w) { return CreateFontW(-S(px), 0, 0, 0, w, 0, 0, 0, DEFAULT_CHARSET, 0, 0, CLEARTYPE_QUALITY, 0, L"Segoe UI"); };
  gFont = mk(14, FW_NORMAL); gBold = mk(14, FW_SEMIBOLD); gBig = mk(19, FW_BOLD); gSmall = mk(12, FW_NORMAL);
}
static void drawText(HDC dc, const wstring& s, RECT r, HFONT f, COLORREF c, UINT fl) { HGDIOBJ o = SelectObject(dc, f); SetTextColor(dc, c); SetBkMode(dc, TRANSPARENT); DrawTextW(dc, s.c_str(), (int)s.size(), &r, fl | DT_NOPREFIX); SelectObject(dc, o); }
static void fillRect(HDC dc, const RECT& r, COLORREF c) { SetDCBrushColor(dc, c); FillRect(dc, &r, (HBRUSH)GetStockObject(DC_BRUSH)); }
static void roundBox(HDC dc, RECT r, COLORREF fill, COLORREF edge, int rad) { SetDCBrushColor(dc, fill); SetDCPenColor(dc, edge); HGDIOBJ a = SelectObject(dc, GetStockObject(DC_BRUSH)), b = SelectObject(dc, GetStockObject(DC_PEN)); RoundRect(dc, r.left, r.top, r.right, r.bottom, S(rad), S(rad)); SelectObject(dc, a); SelectObject(dc, b); }

// ---------------------------------------------------------------- input dialog
struct InputArg { wstring title, value; };
static INT_PTR CALLBACK inputProc(HWND d, UINT m, WPARAM w, LPARAM l) {
  if (m == WM_INITDIALOG) { auto* a = (InputArg*)l; SetWindowLongPtrW(d, DWLP_USER, l); SetWindowTextW(d, a->title.c_str()); SetDlgItemTextW(d, IDC_VALUE, a->value.c_str()); SendDlgItemMessageW(d, IDC_VALUE, EM_LIMITTEXT, 200, 0); SendDlgItemMessageW(d, IDC_VALUE, EM_SETSEL, 0, -1); SetFocus(GetDlgItem(d, IDC_VALUE)); return FALSE; }
  if (m == WM_COMMAND && LOWORD(w) == IDOK) { wstring v = trim(getText(GetDlgItem(d, IDC_VALUE))); if (v.empty()) { MessageBeep(MB_ICONWARNING); return TRUE; } ((InputArg*)GetWindowLongPtrW(d, DWLP_USER))->value = v; EndDialog(d, IDOK); return TRUE; }
  if (m == WM_COMMAND && LOWORD(w) == IDCANCEL) { EndDialog(d, IDCANCEL); return TRUE; }
  return FALSE;
}
static bool inputBox(const wstring& title, wstring& v) { InputArg a{title, v}; if (DialogBoxParamW(gInst, MAKEINTRESOURCEW(IDD_INPUT), gMain, inputProc, (LPARAM)&a) != IDOK) return false; v = a.value; return true; }

// ---------------------------------------------------------------- photo viewer
struct Viewer { vector<wstring> paths; size_t at = 0; HBITMAP bmp = nullptr; SIZE sz{}; HWND owner; };
static void viewerLoad(HWND h, Viewer* v) { if (v->bmp) DeleteObject(v->bmp); v->bmp = loadBitmap(v->paths[v->at], 4096, 4096, v->sz); SetWindowTextW(h, (L"Ảnh " + std::to_wstring(v->at + 1) + L"/" + std::to_wstring(v->paths.size()) + L" – ← → chuyển ảnh, Esc đóng").c_str()); InvalidateRect(h, nullptr, TRUE); }
static LRESULT CALLBACK viewerProc(HWND h, UINT m, WPARAM w, LPARAM l) {
  auto* v = (Viewer*)GetWindowLongPtrW(h, GWLP_USERDATA);
  switch (m) {
    case WM_CREATE: SetWindowLongPtrW(h, GWLP_USERDATA, (LONG_PTR)((CREATESTRUCTW*)l)->lpCreateParams); return 0;
    case WM_KEYDOWN: if (w == VK_ESCAPE) DestroyWindow(h); else if ((w == VK_RIGHT || w == VK_LEFT) && v->paths.size() > 1) { size_t n = v->paths.size(); v->at = (v->at + (w == VK_RIGHT ? 1 : n - 1)) % n; viewerLoad(h, v); } return 0;
    case WM_LBUTTONDOWN: SendMessageW(h, WM_KEYDOWN, VK_RIGHT, 0); return 0;
    case WM_SIZE: InvalidateRect(h, nullptr, TRUE); return 0;
    case WM_PAINT: {
      PAINTSTRUCT ps; HDC dc = BeginPaint(h, &ps); RECT r; GetClientRect(h, &r);
      if (!v->bmp) drawText(dc, L"Không hiển thị được ảnh này.", r, gFont, RGB(255, 255, 255), DT_CENTER | DT_VCENTER | DT_SINGLELINE);
      else { double k = std::min({1.0 * r.right / v->sz.cx, 1.0 * r.bottom / v->sz.cy, 2.0}); int W = (int)(v->sz.cx * k), H = (int)(v->sz.cy * k); HDC md = CreateCompatibleDC(dc); HGDIOBJ o = SelectObject(md, v->bmp); SetStretchBltMode(dc, HALFTONE); SetBrushOrgEx(dc, 0, 0, nullptr); StretchBlt(dc, (r.right - W) / 2, (r.bottom - H) / 2, W, H, md, 0, 0, v->sz.cx, v->sz.cy, SRCCOPY); SelectObject(md, o); DeleteDC(md); }
      EndPaint(h, &ps); return 0;
    }
    case WM_CLOSE: DestroyWindow(h); return 0;
    case WM_DESTROY: EnableWindow(v->owner, TRUE); SetForegroundWindow(v->owner); if (v->bmp) DeleteObject(v->bmp); delete v; SetWindowLongPtrW(h, GWLP_USERDATA, 0); return 0;
  }
  return DefWindowProcW(h, m, w, l);
}
static void openViewer(const vector<Photo>& ph, size_t at) {
  auto* v = new Viewer; for (auto& p : ph) v->paths.push_back(gStore->photoPath(p)); v->at = at; v->owner = gMain;
  RECT r; GetWindowRect(gMain, &r);
  HWND h = CreateWindowExW(0, L"YdlViewer", L"", WS_OVERLAPPEDWINDOW, r.left + S(30), r.top + S(30), r.right - r.left - S(60), r.bottom - r.top - S(60), gMain, nullptr, gInst, v);
  EnableWindow(gMain, FALSE); viewerLoad(h, v); ShowWindow(h, SW_SHOW); SetFocus(h);
}

// ---------------------------------------------------------------- photo strip: thumbnails, click = open, x = delete, drop = add
struct Strip { bool after = false; int scroll = 0, sel = 0; std::map<wstring, std::pair<HBITMAP, SIZE>> thumbs; };
static vector<Photo>* stripPhotos(HWND h) { Item* i = findItem(gCurrent); if (!i) return nullptr; return ((Strip*)GetWindowLongPtrW(h, GWLP_USERDATA))->after ? &i->after : &i->before; }
static void stripReset(HWND h) { auto* s = (Strip*)GetWindowLongPtrW(h, GWLP_USERDATA); for (auto& t : s->thumbs) if (t.second.first) DeleteObject(t.second.first); s->thumbs.clear(); s->scroll = s->sel = 0; InvalidateRect(h, nullptr, TRUE); }
static void refreshRow(const Item& it); static void refreshStats();
static void addPhotos(HWND strip, const vector<wstring>& files) {
  Item* it = findItem(gCurrent); if (!it || !guard()) return;
  auto* v = stripPhotos(strip); int ok = 0; wstring bad; HCURSOR old = SetCursor(LoadCursor(nullptr, IDC_WAIT));
  for (auto& f : files) try { v->push_back(gStore->addPhoto(f)); ok++; } catch (const AppError&) { bad += L"\n" + f.substr(f.find_last_of(L'\\') + 1); }
  SetCursor(old);
  if (ok) { touch(true); refreshRow(*it); refreshStats(); InvalidateRect(strip, nullptr, TRUE); InvalidateRect(gMain, nullptr, FALSE); }
  if (!bad.empty()) errorBox(L"Không đọc được các ảnh sau; hãy thử định dạng JPEG hoặc PNG:" + bad);
}
static void pickPhotos(HWND strip) {
  vector<wchar_t> buf(1 << 16, 0); OPENFILENAMEW o = {sizeof o}; o.hwndOwner = gMain; o.lpstrFile = buf.data(); o.nMaxFile = (DWORD)buf.size();
  o.lpstrFilter = L"Ảnh\0*.jpg;*.jpeg;*.png;*.bmp;*.gif;*.tif;*.tiff;*.webp;*.heic\0Mọi tệp\0*.*\0"; o.Flags = OFN_ALLOWMULTISELECT | OFN_EXPLORER | OFN_FILEMUSTEXIST | OFN_HIDEREADONLY | OFN_NOCHANGEDIR;
  if (!GetOpenFileNameW(&o)) { if (CommDlgExtendedError() == FNERR_BUFFERTOOSMALL) errorBox(L"Chọn quá nhiều ảnh một lúc. Hãy chia thành nhiều lần."); return; }
  vector<wstring> f; wstring dir = buf.data(); const wchar_t* p = buf.data() + dir.size() + 1;
  if (!*p) f.push_back(dir); else for (; *p; p += wcslen(p) + 1) f.push_back(joinPath(dir, p));
  addPhotos(strip, f);
}
static LRESULT CALLBACK stripProc(HWND h, UINT m, WPARAM w, LPARAM l) {
  auto* s = (Strip*)GetWindowLongPtrW(h, GWLP_USERDATA); RECT rc; GetClientRect(h, &rc);
  const int gap = S(6), side = std::max<int>(S(30), rc.bottom - 2 * gap), step = side + gap;
  auto photos = [&] { return stripPhotos(h); };
  auto clamp = [&] { auto* v = photos(); int n = v ? (int)v->size() : 0; s->scroll = std::max(0, std::min<int>(s->scroll, n * step + gap - rc.right)); };
  auto remove = [&](size_t k) { auto* v = photos(); if (!v || k >= v->size() || !guard() || ask(gMain, L"Xóa ảnh này?", MB_YESNO | MB_ICONQUESTION | MB_DEFBUTTON2) != IDYES) return; gStore->dropLater((*v)[k]); v->erase(v->begin() + k); s->sel = std::max(0, std::min<int>(s->sel, (int)v->size() - 1)); clamp(); touch(true); if (Item* i = findItem(gCurrent)) refreshRow(*i); refreshStats(); InvalidateRect(gMain, nullptr, FALSE); InvalidateRect(h, nullptr, TRUE); };
  switch (m) {
    case WM_NCCREATE: SetWindowLongPtrW(h, GWLP_USERDATA, (LONG_PTR)((CREATESTRUCTW*)l)->lpCreateParams); break;
    case WM_CREATE: DragAcceptFiles(h, TRUE); return 0;
    case WM_DROPFILES: { HDROP d = (HDROP)w; vector<wstring> f; UINT n = DragQueryFileW(d, ~0u, nullptr, 0); for (UINT i = 0; i < n; i++) { wstring p(DragQueryFileW(d, i, nullptr, 0) + 1, 0); DragQueryFileW(d, i, &p[0], (UINT)p.size()); p.pop_back(); f.push_back(p); } DragFinish(d); if (!findItem(gCurrent)) errorBox(L"Hãy chọn một lỗi trước khi thả ảnh."); else addPhotos(h, f); return 0; }
    case WM_GETDLGCODE: return DLGC_WANTARROWS | (l && ((MSG*)l)->wParam == VK_RETURN ? DLGC_WANTALLKEYS : 0);
    case WM_SETFOCUS: case WM_KILLFOCUS: InvalidateRect(h, nullptr, FALSE); return 0;
    case WM_MOUSEWHEEL: s->scroll -= GET_WHEEL_DELTA_WPARAM(w) * step / 120; clamp(); InvalidateRect(h, nullptr, FALSE); return 0;
    case WM_KEYDOWN: {
      auto* v = photos(); if (!v || v->empty()) return 0; int n = (int)v->size();
      if (w == VK_RIGHT || w == VK_LEFT) { s->sel = std::max(0, std::min(n - 1, s->sel + (w == VK_RIGHT ? 1 : -1))); if (s->sel * step < s->scroll) s->scroll = s->sel * step; if ((s->sel + 1) * step + gap > s->scroll + rc.right) s->scroll = (s->sel + 1) * step + gap - rc.right; InvalidateRect(h, nullptr, FALSE); }
      else if (w == VK_RETURN) openViewer(*v, s->sel); else if (w == VK_DELETE) remove(s->sel);
      return 0;
    }
    case WM_LBUTTONDOWN: {
      SetFocus(h); auto* v = photos(); if (!v) return 0; int x = GET_X_LPARAM(l) + s->scroll - gap, y = GET_Y_LPARAM(l) - gap, k = x / step;
      if (v->empty() || x < 0 || k >= (int)v->size() || x % step >= side) return 0;
      s->sel = k; InvalidateRect(h, nullptr, FALSE); UpdateWindow(h);
      if (x % step >= side - S(24) && y < S(24)) remove(k); else openViewer(*v, k);
      return 0;
    }
    case WM_ERASEBKGND: return 1;
    case WM_PAINT: {
      PAINTSTRUCT ps; HDC wd = BeginPaint(h, &ps), dc = CreateCompatibleDC(wd); HBITMAP bb = CreateCompatibleBitmap(wd, std::max<int>(1, rc.right), std::max<int>(1, rc.bottom)); HGDIOBJ ob = SelectObject(dc, bb);
      clamp(); fillRect(dc, rc, RGB(255, 255, 255)); auto* v = photos();
      if (!v || v->empty()) drawText(dc, v ? L"Chưa có ảnh. Bấm “+ Chọn ảnh” hoặc kéo thả ảnh vào đây." : L"", rc, gSmall, cMuted, DT_CENTER | DT_VCENTER | DT_SINGLELINE | DT_END_ELLIPSIS);
      else for (size_t k = 0; k < v->size(); k++) {
        RECT t{gap + (int)k * step - s->scroll, gap, gap + (int)k * step - s->scroll + side, gap + side}; if (t.right < 0 || t.left > rc.right) continue;
        auto it = s->thumbs.find((*v)[k].file);
        if (it == s->thumbs.end()) { SIZE z{}; HBITMAP b = loadBitmap(gStore->photoPath((*v)[k]), side, side, z); it = s->thumbs.emplace((*v)[k].file, std::make_pair(b, z)).first; }
        fillRect(dc, t, cBg);
        if (it->second.first) { HDC md = CreateCompatibleDC(dc); HGDIOBJ o = SelectObject(md, it->second.first); SIZE z = it->second.second; BitBlt(dc, t.left + (side - z.cx) / 2, t.top + (side - z.cy) / 2, z.cx, z.cy, md, 0, 0, SRCCOPY); SelectObject(md, o); DeleteDC(md); }
        else drawText(dc, L"Thiếu ảnh", t, gSmall, cDanger, DT_CENTER | DT_VCENTER | DT_SINGLELINE);
        RECT x{t.right - S(22), t.top + S(2), t.right - S(2), t.top + S(22)}; roundBox(dc, x, RGB(255, 255, 255), cDanger, 6); drawText(dc, L"×", x, gBold, cDanger, DT_CENTER | DT_VCENTER | DT_SINGLELINE);
        if ((int)k == s->sel && GetFocus() == h) { HBRUSH b = CreateSolidBrush(cTeal); RECT f = t; for (int q = 0; q < S(2); q++) { FrameRect(dc, &f, b); InflateRect(&f, -1, -1); } DeleteObject(b); }
      }
      HBRUSH b = CreateSolidBrush(GetFocus() == h ? cTeal : cLine); FrameRect(dc, &rc, b); DeleteObject(b);
      BitBlt(wd, 0, 0, rc.right, rc.bottom, dc, 0, 0, SRCCOPY); SelectObject(dc, ob); DeleteObject(bb); DeleteDC(dc); EndPaint(h, &ps); return 0;
    }
    case WM_NCDESTROY: delete s; SetWindowLongPtrW(h, GWLP_USERDATA, 0); break;
  }
  return DefWindowProcW(h, m, w, l);
}

// ---------------------------------------------------------------- data -> controls
static wstring photoCount(const Item& i) { return std::to_wstring(i.before.size()) + L" / " + std::to_wstring(i.after.size()); }
static void setCell(int row, int col, const wstring& s) { ListView_SetItemText(hList, row, col, const_cast<wchar_t*>(s.c_str())); }
static wstring oneLine(wstring s) { s = toLf(s); std::replace(s.begin(), s.end(), L'\n', L' '); return s; }
static void fillRow(int row, const Item& i) { setCell(row, 1, oneLine(i.text)); setCell(row, 2, i.contractor); setCell(row, 3, i.status); setCell(row, 4, photoCount(i)); }
static void refreshRow(const Item& it) { for (size_t k = 0; k < gShown.size(); k++) if (gShown[k] == it.id) fillRow((int)k, it); }
static RECT gStatsRect;
static void refreshStats() { InvalidateRect(gMain, &gStatsRect, FALSE); }
static void showItem() {
  Item* i = findItem(gCurrent); gLoading = true;
  setText(hText, i ? i->text : L""); SetWindowTextW(hContractor, i ? i->contractor.c_str() : L""); setText(hNote, i ? i->note : L""); setDate(hReview, i ? i->reviewDate : L"");
  int s = -1; if (i) for (int k = 0; k < 4; k++) if (i->status == kStatuses[k]) s = k; ComboBox_SetCurSel(hItemStatus, s);
  gLoading = false; bool on = i && !gStore->readOnly;
  for (HWND h : {hText, hContractor, hItemStatus, hNote, hReview, GetDlgItem(gMain, IDM_PHOTO_BEFORE), GetDlgItem(gMain, IDM_PHOTO_AFTER), GetDlgItem(gMain, IDM_ITEM_DELETE)}) EnableWindow(h, on);
  stripReset(hBefore); stripReset(hAfter); InvalidateRect(gMain, nullptr, FALSE);
}
static int filterIndex() { return std::max(0, ComboBox_GetCurSel(hFilter)); }
static void refreshList(bool keep = true) {
  gLoading = true; SendMessageW(hList, WM_SETREDRAW, FALSE, 0); ListView_DeleteAllItems(hList); gShown.clear();
  wstring q = getText(hSearch); int f = filterIndex(), sel = -1;
  for (auto& i : gState.room().items) if (matches(i, q, f)) {
    LVITEMW v = {LVIF_TEXT}; v.iItem = (int)gShown.size(); wstring c = itemCode(i.number); v.pszText = &c[0]; ListView_InsertItem(hList, &v); fillRow(v.iItem, i);
    if (i.id == gCurrent) sel = v.iItem; gShown.push_back(i.id);
  }
  if (sel < 0 && !gShown.empty()) sel = 0;
  if (sel >= 0) { ListView_SetItemState(hList, sel, LVIS_SELECTED | LVIS_FOCUSED, LVIS_SELECTED | LVIS_FOCUSED); ListView_EnsureVisible(hList, sel, FALSE); }
  SendMessageW(hList, WM_SETREDRAW, TRUE, 0); InvalidateRect(hList, nullptr, TRUE); gLoading = false;
  gCurrent = sel >= 0 ? gShown[sel] : L""; (void)keep; showItem();
}
static void refreshContext() {
  gState.projectId = gState.project().id; gState.roomId = gState.room().id; gLoading = true;
  ComboBox_ResetContent(hProject); ComboBox_ResetContent(hRoom);
  for (auto& p : gState.projects) { int k = ComboBox_AddString(hProject, p.name.c_str()); if (p.id == gState.projectId) ComboBox_SetCurSel(hProject, k); }
  for (auto& r : gState.project().rooms) { int k = ComboBox_AddString(hRoom, r.name.c_str()); if (r.id == gState.roomId) ComboBox_SetCurSel(hRoom, k); }
  setDate(hDate, gState.room().date); setText(hSource, gState.room().draft); gLoading = false; gCurrent.clear(); refreshList();
}

// ---------------------------------------------------------------- commands
static void newProject() { wstring n; if (guard() && inputBox(L"Tên dự án mới", n)) { gState.projects.push_back(makeProject(n)); gState.projectId = gState.projects.back().id; gState.roomId = gState.projects.back().rooms[0].id; refreshContext(); touch(true); } }
static void newRoom() { wstring n; if (guard() && inputBox(L"Tên tầng / phòng / khu vực mới", n)) { auto& p = gState.project(); p.rooms.push_back(makeRoom(n)); gState.roomId = p.rooms.back().id; refreshContext(); touch(true); } }
static void renameProject() { wstring n = gState.project().name; if (guard() && inputBox(L"Đổi tên dự án", n)) { gState.project().name = n; refreshContext(); touch(true); } }
static void renameRoom() { wstring n = gState.room().name; if (guard() && inputBox(L"Đổi tên khu vực", n)) { gState.room().name = n; refreshContext(); touch(true); } }
static void deleteProject() {
  if (!guard()) return; if (gState.projects.size() == 1) { errorBox(L"Cần giữ ít nhất một dự án. Hãy tạo dự án mới trước."); return; }
  auto& p = gState.project(); size_t n = 0; for (auto& r : p.rooms) n += r.items.size();
  if (ask(gMain, L"Xóa dự án “" + p.name + L"” gồm " + std::to_wstring(p.rooms.size()) + L" khu vực, " + std::to_wstring(n) + L" lỗi và toàn bộ ảnh?\n\nKhông thể hoàn tác.", MB_YESNO | MB_ICONWARNING | MB_DEFBUTTON2) != IDYES) return;
  for (auto& r : p.rooms) for (auto& i : r.items) gStore->dropLater(i); wstring id = p.id;
  gState.projects.erase(std::find_if(gState.projects.begin(), gState.projects.end(), [&](const Project& x) { return x.id == id; })); refreshContext(); touch(true);
}
static void deleteRoom() {
  if (!guard()) return; auto& p = gState.project(); if (p.rooms.size() == 1) { errorBox(L"Dự án cần ít nhất một khu vực. Hãy tạo khu vực mới trước."); return; }
  auto& r = gState.room(); if (ask(gMain, L"Xóa khu vực “" + r.name + L"” gồm " + std::to_wstring(r.items.size()) + L" lỗi và toàn bộ ảnh?\n\nKhông thể hoàn tác.", MB_YESNO | MB_ICONWARNING | MB_DEFBUTTON2) != IDYES) return;
  for (auto& i : r.items) gStore->dropLater(i); wstring id = r.id; p.rooms.erase(std::find_if(p.rooms.begin(), p.rooms.end(), [&](const Room& x) { return x.id == id; })); refreshContext(); touch(true);
}
static void deleteItem() {
  Item* i = findItem(gCurrent); if (!i || !guard() || ask(gMain, L"Xóa lỗi " + itemCode(i->number) + L" và toàn bộ ảnh đính kèm?", MB_YESNO | MB_ICONWARNING | MB_DEFBUTTON2) != IDYES) return;
  gStore->dropLater(*i); auto& v = gState.room().items; wstring id = gCurrent; size_t row = std::find(gShown.begin(), gShown.end(), id) - gShown.begin();
  v.erase(std::find_if(v.begin(), v.end(), [&](const Item& x) { return x.id == id; })); gCurrent = row + 1 < gShown.size() ? gShown[row + 1] : row > 0 && row <= gShown.size() ? gShown[row - 1] : L""; refreshList(); touch(true);
}
static void addItems() {
  if (!guard()) return; int n = addLines(gState.room(), getText(hSource)); if (!n) { errorBox(L"Hãy nhập ít nhất một dòng lỗi."); SetFocus(hSource); return; }
  gState.room().draft.clear(); setText(hSource, L""); gLoading = true; SetWindowTextW(hSearch, L""); ComboBox_SetCurSel(hFilter, 0); gLoading = false;
  gCurrent = gState.room().items[gState.room().items.size() - n].id; refreshList(); touch(true); if (!gDirty) status(L"✓ Đã thêm " + std::to_wstring(n) + L" lỗi và lưu trên máy này");
}
static wstring freeName(const wstring& stem, const wstring& ext) { return stem + today() + ext; }
static bool saveDialog(const wstring& name, const wchar_t* filter, const wchar_t* ext, wstring& out) {
  wchar_t b[2048]; wcscpy_s(b, name.c_str()); OPENFILENAMEW o = {sizeof o}; o.hwndOwner = gMain; o.lpstrFile = b; o.nMaxFile = 2048; o.lpstrFilter = filter; o.lpstrDefExt = ext; o.Flags = OFN_OVERWRITEPROMPT | OFN_PATHMUSTEXIST | OFN_HIDEREADONLY | OFN_NOCHANGEDIR;
  if (!GetSaveFileNameW(&o)) return false; out = b; return true;
}
static void reveal(const wstring& p) { PIDLIST_ABSOLUTE id = ILCreateFromPathW(p.c_str()); if (id) { SHOpenFolderAndSelectItems(id, 0, nullptr, 0); ILFree(id); } }
static Report buildReport(int scope) {
  Report r; r.project = gState.project().name; auto add = [&](const Room& rm, bool filtered) { ReportRoom x; x.room = &rm; for (auto& i : rm.items) if (!filtered || matches(i, getText(hSearch), filterIndex())) x.items.push_back(&i); r.count += (int)x.items.size(); r.rooms.push_back(x); };
  if (scope == 1) for (auto& rm : gState.project().rooms) add(rm, false); else add(gState.room(), scope == 2); return r;
}
struct ExportArg { int scope = 0, format = 0; bool print = false; };
static INT_PTR CALLBACK exportProc(HWND d, UINT m, WPARAM w, LPARAM l) {
  if (m == WM_INITDIALOG) {
    auto* a = (ExportArg*)l; SetWindowLongPtrW(d, DWLP_USER, l); HWND s = GetDlgItem(d, IDC_SCOPE), f = GetDlgItem(d, IDC_FORMAT);
    for (auto* t : {L"Khu vực đang chọn", L"Toàn bộ dự án", L"Các lỗi đang lọc"}) ComboBox_AddString(s, t); for (auto* t : {L"PDF (A4 ngang)", L"Excel (.xlsx) kèm ảnh", L"HTML – một tệp", L"ZIP (HTML + Excel + ảnh)"}) ComboBox_AddString(f, t);
    ComboBox_SetCurSel(s, a->scope); ComboBox_SetCurSel(f, a->format); if (a->print) { SetWindowTextW(d, L"In báo cáo"); ShowWindow(f, SW_HIDE); ShowWindow(GetDlgItem(d, IDC_FORMAT_LABEL), SW_HIDE); SetDlgItemTextW(d, IDOK, L"Chọn máy in…"); } return TRUE;
  }
  if (m == WM_COMMAND && LOWORD(w) == IDOK) { auto* a = (ExportArg*)GetWindowLongPtrW(d, DWLP_USER); a->scope = ComboBox_GetCurSel(GetDlgItem(d, IDC_SCOPE)); a->format = ComboBox_GetCurSel(GetDlgItem(d, IDC_FORMAT)); EndDialog(d, IDOK); return TRUE; }
  if (m == WM_COMMAND && LOWORD(w) == IDCANCEL) { EndDialog(d, IDCANCEL); return TRUE; } return FALSE;
}
static ExportArg gExport;
static bool chooseExport(bool print) { gExport.print = print; if (DialogBoxParamW(gInst, MAKEINTRESOURCEW(IDD_EXPORT), gMain, exportProc, (LPARAM)&gExport) != IDOK) return false; if (!buildReport(gExport.scope).count) { errorBox(L"Phạm vi đã chọn không có lỗi nào để xuất."); return false; } return true; }
static void doExport() {
  if (!chooseExport(false)) return;
  static const struct { const wchar_t *filter, *ext; void (*fn)(const Report&, const Store&, const wstring&); } K[] = {{L"PDF\0*.pdf\0", L"pdf", exportPdf}, {L"Excel\0*.xlsx\0", L"xlsx", exportXlsx}, {L"HTML\0*.html\0", L"html", exportHtml}, {L"ZIP\0*.zip\0", L"zip", exportZip}};
  auto& k = K[gExport.format]; wstring p; if (!saveDialog(freeName(L"Defect-list-", wstring(L".") + k.ext), k.filter, k.ext, p)) return;
  HCURSOR old = SetCursor(LoadCursor(nullptr, IDC_WAIT)); try { k.fn(buildReport(gExport.scope), *gStore, p); } catch (const AppError& e) { SetCursor(old); errorBox(e.msg); return; } SetCursor(old);
  int a = ask(gMain, L"Đã xuất báo cáo:\n" + p + L"\n\nCó: mở báo cáo\nKhông: mở thư mục chứa tệp để chia sẻ", MB_YESNOCANCEL | MB_ICONINFORMATION); if (a == IDYES) ShellExecuteW(gMain, L"open", p.c_str(), nullptr, nullptr, SW_SHOWNORMAL); else if (a == IDNO) reveal(p);
}
static void doPrint() {
  if (!chooseExport(true)) return; PRINTDLGW pd = {sizeof pd}; pd.hwndOwner = gMain; pd.Flags = PD_RETURNDEFAULT; PrintDlgW(&pd);
  if (pd.hDevMode) { auto* dm = (DEVMODEW*)GlobalLock(pd.hDevMode); dm->dmOrientation = DMORIENT_LANDSCAPE; dm->dmPaperSize = DMPAPER_A4; dm->dmFields |= DM_ORIENTATION | DM_PAPERSIZE; GlobalUnlock(pd.hDevMode); }
  pd.Flags = PD_RETURNDC | PD_NOSELECTION | PD_NOPAGENUMS | PD_USEDEVMODECOPIESANDCOLLATE; if (PrintDlgW(&pd)) { try { printReport(buildReport(gExport.scope), *gStore, pd.hDC); status(L"✓ Đã gửi báo cáo tới máy in"); } catch (const AppError& e) { errorBox(e.msg); } DeleteDC(pd.hDC); } else if (CommDlgExtendedError()) errorBox(L"Không tìm thấy máy in. Hãy xuất PDF rồi in sau.");
  if (pd.hDevMode) GlobalFree(pd.hDevMode); if (pd.hDevNames) GlobalFree(pd.hDevNames);
}
static void doBackup() {
  saveNow(); wstring p; if (!saveDialog(freeName(L"Defect-list-backup-", L".json"), L"Bản sao lưu JSON\0*.json\0", L"json", p)) return;
  HCURSOR old = SetCursor(LoadCursor(nullptr, IDC_WAIT)); try { int miss = exportBackup(gState, *gStore, p); SetCursor(old); if (ask(gMain, L"Đã lưu bản sao lưu:\n" + p + (miss ? L"\n\nBỏ qua " + std::to_wstring(miss) + L" ảnh không còn tệp trên máy." : L"") + L"\n\nMở thư mục chứa tệp?", MB_YESNO | MB_ICONINFORMATION) == IDYES) reveal(p); } catch (const AppError& e) { SetCursor(old); errorBox(e.msg); }
}
static wstring realPath(const wstring& p);
static void doRestore() {
  if (!guard()) return; wchar_t b[2048] = L""; OPENFILENAMEW o = {sizeof o}; o.hwndOwner = gMain; o.lpstrFile = b; o.nMaxFile = 2048; o.lpstrFilter = L"Bản sao lưu JSON\0*.json\0"; o.Flags = OFN_FILEMUSTEXIST | OFN_HIDEREADONLY | OFN_NOCHANGEDIR; if (!GetOpenFileNameW(&o)) return;
  HCURSOR wait = LoadCursor(nullptr, IDC_WAIT), old = SetCursor(wait); State in; auto discard = [&] { for (auto& p : in.projects) for (auto& r : p.rooms) for (auto& i : r.items) for (auto* v : {&i.before, &i.after}) for (auto& ph : *v) DeleteFileW(gStore->photoPath(ph).c_str()); };
  try { in = importBackup(*gStore, b); } catch (const AppError& e) { SetCursor(old); errorBox(L"Bản sao lưu không hợp lệ. Dữ liệu hiện tại không thay đổi.\n\n" + e.msg); return; } SetCursor(old);
  size_t n = 0; for (auto& p : in.projects) for (auto& r : p.rooms) n += r.items.size();
  if (ask(gMain, L"Thay toàn bộ dữ liệu hiện tại bằng bản sao lưu gồm " + std::to_wstring(in.projects.size()) + L" dự án, " + std::to_wstring(n) + L" lỗi?\n\nDữ liệu hiện tại sẽ được tự lưu vào thư mục dữ liệu trước khi thay.", MB_YESNO | MB_ICONWARNING | MB_DEFBUTTON2) != IDYES) { discard(); return; }
  SetCursor(wait); SYSTEMTIME t; GetLocalTime(&t); wchar_t nm[80]; swprintf_s(nm, L"truoc-khoi-phuc-%04d%02d%02d-%02d%02d%02d.json", t.wYear, t.wMonth, t.wDay, t.wHour, t.wMinute, t.wSecond); wstring safe = joinPath(gStore->dir(), nm);
  try { exportBackup(gState, *gStore, safe); } catch (const AppError& e) { discard(); SetCursor(old); errorBox(L"Chưa khôi phục vì không lưu được dữ liệu hiện tại.\n\n" + e.msg); return; }
  State before = gState; gState = in; try { gStore->save(gState); } catch (const AppError& e) { gState = before; discard(); SetCursor(old); errorBox(e.msg); return; }
  for (auto& p : before.projects) for (auto& r : p.rooms) for (auto& i : r.items) gStore->dropLater(i); gDirty = true; SetCursor(old); gLoading = true; SetWindowTextW(hSearch, L""); ComboBox_SetCurSel(hFilter, 0); gLoading = false; refreshContext(); saveNow(); ask(gMain, L"Đã khôi phục. Dữ liệu trước đó nằm ở:\n" + realPath(safe), MB_OK | MB_ICONINFORMATION);
}

// ---------------------------------------------------------------- settings and updates
static wstring exePath() { wchar_t b[32768]; DWORD n = GetModuleFileNameW(nullptr, b, 32768); return wstring(b, n); }
static bool packaged() { typedef LONG(WINAPI * F)(UINT32*, PWSTR); auto f = (F)GetProcAddress(GetModuleHandleW(L"kernel32.dll"), "GetCurrentPackageFullName"); UINT32 n = 0; return f && f(&n, nullptr) == ERROR_INSUFFICIENT_BUFFER; }
// In the appx edition Windows redirects AppData to a private folder; other programs need the real path.
static wstring realPath(const wstring& p) {
  HANDLE h = CreateFileW(p.c_str(), 0, FILE_SHARE_READ | FILE_SHARE_WRITE | FILE_SHARE_DELETE, nullptr, OPEN_EXISTING, FILE_FLAG_BACKUP_SEMANTICS, nullptr); if (h == INVALID_HANDLE_VALUE) return p;
  wchar_t b[2048]; DWORD n = GetFinalPathNameByHandleW(h, b, 2048, 0); CloseHandle(h); if (!n || n >= 2048) return p;
  wstring s(b, n); return s.compare(0, 8, L"\\\\?\\UNC\\") == 0 ? L"\\\\" + s.substr(8) : s.compare(0, 4, L"\\\\?\\") == 0 ? s.substr(4) : s;
}
static wstring dataDirShown() { wstring s = realPath(joinPath(gStore->dir(), L"state.json")); size_t k = s.find_last_of(L'\\'); return k == wstring::npos ? gStore->dir() : s.substr(0, k); }
#if defined(_M_ARM64)
static const wchar_t* kArch = L"arm64";
#elif defined(_M_X64)
static const wchar_t* kArch = L"x64";
#else
static const wchar_t* kArch = L"x86";
#endif
struct UpdMsg { int kind; wstring text; Release rel; };   // 0 info/error, 1 update found, 2 progress, 3 downloaded
static bool gBusy; static Release gFound; static wstring gFile; static HWND gSettings;
static void post(int k, const wstring& t, const Release& r = {}) { auto* m = new UpdMsg{k, t, r}; if (!PostMessageW(gMain, WM_UPD, 0, (LPARAM)m)) delete m; }
static wstring wantedAsset(const Release& r) { return L"Yomi-Defect-List-App-" + r.version + (gPortable ? wstring(L"-portable-") + kArch + L".zip" : packaged() ? wstring(L"-windows.appxbundle") : wstring(L"-setup.exe")); }
static void checkUpdate() {
  try {
    auto l = parseReleases(httpGet(L"https://api.github.com/repos/YomiHub-Project/defect-list-app/releases?per_page=20", 8 << 20, nullptr));
    if (l.empty()) post(0, L"Chưa có bản phát hành nào trên GitHub."); else if (compareVersion(l[0].version, APP_VERSION) <= 0) post(0, L"Bạn đang dùng bản mới nhất (" APP_VERSION L")."); else post(1, L"Có phiên bản mới " + l[0].version + L". Bấm “Tải bản cập nhật” để tải.", l[0]);
  } catch (const AppError& e) { post(0, e.msg); } catch (const std::exception&) { post(0, L"Kiểm tra cập nhật thất bại."); }
}
static void downloadUpdate(Release rel) {
  try {
    wstring want = wantedAsset(rel), url, sums; for (auto& a : rel.assets) { if (a.name == want) url = a.url; if (a.name == L"SHA256SUMS.txt") sums = a.url; }
    if (url.empty()) throw AppError(L"Bản " + rel.version + L" không có gói phù hợp với máy này. Hãy mở trang phát hành."); string sha = sums.empty() ? "" : expectedSha(httpGet(sums, 1 << 20, nullptr), want);
    if (sha.empty()) throw AppError(L"Bản phát hành không có mã SHA-256 để kiểm tra, nên ứng dụng không tải."); int last = -1;
    string d = httpGet(url, 300 << 20, [&](uint64_t a, uint64_t b) { int p = b ? (int)(a * 100 / b) : 0; if (p / 5 != last) { last = p / 5; post(2, L"Đang tải… " + std::to_wstring(p) + L" %"); } return true; });
    if (sha256Hex(d) != sha) throw AppError(L"Tệp tải về không khớp SHA-256 nên đã bị loại bỏ. Hãy thử lại sau.");
    wchar_t t[MAX_PATH + 1]; GetTempPathW(MAX_PATH + 1, t); wstring dir = joinPath(t, L"YomiDefectList-" + newId()); makeDirs(dir); wstring f = joinPath(dir, want); writeFileFlush(f, d); post(3, f);
  } catch (const AppError& e) { post(0, e.msg); } catch (const std::exception&) { post(0, L"Tải cập nhật thất bại."); }
}
static void installUpdate() {
  if (gFile.empty()) return; if (gPortable) { reveal(gFile); return; }
  if (ask(gSettings, L"Mở trình cài đặt và đóng ứng dụng? Dữ liệu đã nhập được giữ nguyên.", MB_YESNO | MB_ICONQUESTION) != IDYES || !saveNow()) return;
  if ((INT_PTR)ShellExecuteW(gSettings, L"open", gFile.c_str(), nullptr, nullptr, SW_SHOWNORMAL) > 32) { EndDialog(gSettings, 0); DestroyWindow(gMain); }
}
static INT_PTR CALLBACK settingsProc(HWND d, UINT m, WPARAM w, LPARAM) {
  auto sync = [&] { EnableWindow(GetDlgItem(d, IDC_CHECK), !gBusy); EnableWindow(GetDlgItem(d, IDC_DOWNLOAD), !gBusy && !gFound.version.empty() && gFile.empty()); EnableWindow(GetDlgItem(d, IDC_INSTALL), !gBusy && !gFile.empty()); };
  if (m == WM_INITDIALOG) {
    gSettings = d; SetDlgItemTextW(d, IDC_VERSION, (wstring(APP_NAME) + L" " APP_VERSION + L" (" + kArch + (gPortable ? L", bản portable)" : packaged() ? L", bản appx)" : L")")).c_str()); SetDlgItemTextW(d, IDC_DATADIR, dataDirShown().c_str());
    wchar_t b[64]; swprintf_s(b, L"%.1f MB ảnh", gStore->photoBytes() / 1048576.0); SetDlgItemTextW(d, IDC_PHOTOSIZE, b); if (gPortable) SetDlgItemTextW(d, IDC_INSTALL, L"Mở thư mục tệp đã tải"); sync(); return TRUE;
  }
  if (m == WM_COMMAND) switch (LOWORD(w)) {
    case IDC_CHECK: gBusy = true; gFound = {}; gFile.clear(); SetDlgItemTextW(d, IDC_UPDATE, L"Đang kiểm tra…"); sync(); std::thread(checkUpdate).detach(); return TRUE;
    case IDC_DOWNLOAD: gBusy = true; SetDlgItemTextW(d, IDC_UPDATE, L"Đang tải…"); sync(); std::thread(downloadUpdate, gFound).detach(); return TRUE;
    case IDC_INSTALL: installUpdate(); return TRUE;
    case IDC_RELEASES: ShellExecuteW(d, L"open", L"https://github.com/YomiHub-Project/defect-list-app/releases", nullptr, nullptr, SW_SHOWNORMAL); return TRUE;
    case IDC_OPENDATA: ShellExecuteW(d, L"open", dataDirShown().c_str(), nullptr, nullptr, SW_SHOWNORMAL); return TRUE;
    case IDOK: case IDCANCEL: gSettings = nullptr; EndDialog(d, 0); return TRUE;
  }
  if (m == WM_APP) { sync(); return TRUE; } return FALSE;
}

// ---------------------------------------------------------------- main window
struct Lab { int x, y, w; const wchar_t* t; bool bold; }; static vector<Lab> gLabels; static RECT gLeft, gRight;
static HWND mk(const wchar_t* cls, const wchar_t* t, DWORD st, int id, DWORD ex = 0) { return CreateWindowExW(ex, cls, t, WS_CHILD | WS_VISIBLE | st, 0, 0, 10, 10, gMain, (HMENU)(INT_PTR)id, gInst, nullptr); }
static void btn(const wchar_t* t, int id) { mk(L"BUTTON", t, BS_OWNERDRAW | WS_TABSTOP, id); }
static void createControls() {
  const DWORD combo = CBS_DROPDOWNLIST | WS_VSCROLL | WS_TABSTOP, multi = ES_MULTILINE | ES_AUTOVSCROLL | ES_WANTRETURN | WS_VSCROLL | WS_TABSTOP | WS_BORDER;
  hProject = mk(L"COMBOBOX", L"", combo, IDC_PROJECT); btn(L"+", IDM_PROJECT_NEW); btn(L"Đổi tên", IDM_PROJECT_RENAME); btn(L"Xóa dự án", IDM_PROJECT_DELETE);
  hRoom = mk(L"COMBOBOX", L"", combo, IDC_ROOM); btn(L"+", IDM_ROOM_NEW); btn(L"Đổi tên", IDM_ROOM_RENAME); btn(L"Xóa khu vực", IDM_ROOM_DELETE);
  hDate = mk(DATETIMEPICK_CLASSW, L"", DTS_SHORTDATEFORMAT | DTS_SHOWNONE | WS_TABSTOP, IDC_DATE); hSource = mk(L"EDIT", L"", multi, IDC_SOURCE); btn(L"+ Thêm danh sách lỗi", IDM_ADD);
  hSearch = mk(L"EDIT", L"", ES_AUTOHSCROLL | WS_TABSTOP | WS_BORDER, IDC_SEARCH); hFilter = mk(L"COMBOBOX", L"", combo, IDC_FILTER);
  hList = mk(WC_LISTVIEWW, L"Danh sách lỗi", LVS_REPORT | LVS_SINGLESEL | LVS_SHOWSELALWAYS | WS_TABSTOP | WS_BORDER, IDC_LIST);
  hText = mk(L"EDIT", L"", multi, IDC_TEXT); hContractor = mk(L"COMBOBOX", L"", CBS_DROPDOWN | CBS_AUTOHSCROLL | WS_VSCROLL | WS_TABSTOP, IDC_CONTRACTOR); hItemStatus = mk(L"COMBOBOX", L"", combo, IDC_ITEMSTATUS);
  btn(L"+ Chọn ảnh", IDM_PHOTO_BEFORE); auto strip = [](bool after) { auto* s = new Strip; s->after = after; return CreateWindowExW(0, L"YdlStrip", after ? L"Ảnh tái kiểm" : L"Ảnh hiện trạng", WS_CHILD | WS_VISIBLE | WS_TABSTOP, 0, 0, 10, 10, gMain, nullptr, gInst, s); };
  hBefore = strip(false); btn(L"+ Chọn ảnh", IDM_PHOTO_AFTER); hAfter = strip(true);
  hNote = mk(L"EDIT", L"", multi, IDC_NOTE); hReview = mk(DATETIMEPICK_CLASSW, L"", DTS_SHORTDATEFORMAT | DTS_SHOWNONE | WS_TABSTOP, IDC_REVIEW); btn(L"Xóa lỗi", IDM_ITEM_DELETE);
  btn(L"Xuất báo cáo", IDM_EXPORT); btn(L"Sao lưu", IDM_BACKUP); btn(L"Cài Đặt Ứng Dụng", IDM_SETTINGS);
  for (HWND h : {hDate, hReview}) DateTime_SetFormat(h, L"dd'/'MM'/'yyyy"); for (HWND h : {hSource, hText, hNote}) SendMessageW(h, EM_LIMITTEXT, 0, 0);
  for (auto* t : {L"Tất cả", L"Chưa có ảnh"}) ComboBox_AddString(hFilter, t); for (auto* t : kStatuses) { ComboBox_AddString(hFilter, t); ComboBox_AddString(hItemStatus, t); } ComboBox_SetCurSel(hFilter, 0);
  for (auto* t : {L"Văn Lang", L"Avalno", L"Gia An", L"Nhà thầu khác"}) ComboBox_AddString(hContractor, t);
  SendMessageW(hSearch, EM_SETCUEBANNER, TRUE, (LPARAM)L"Tìm mã lỗi, nội dung, nhà thầu, ghi chú (Ctrl+F)"); ListView_SetExtendedListViewStyle(hList, LVS_EX_FULLROWSELECT | LVS_EX_DOUBLEBUFFER | LVS_EX_LABELTIP);
  const wchar_t* cols[] = {L"Mã lỗi", L"Nội dung lỗi", L"Nhà thầu", L"Trạng thái", L"Ảnh"}; for (int k = 0; k < 5; k++) { LVCOLUMNW c = {LVCF_TEXT | LVCF_WIDTH}; c.pszText = (wchar_t*)cols[k]; c.cx = 80; ListView_InsertColumn(hList, k, &c); }
}
static BOOL CALLBACK setFont(HWND h, LPARAM) { if (GetParent(h) == gMain) SendMessageW(h, WM_SETFONT, (WPARAM)gFont, TRUE); return TRUE; }
static void place(HWND h, int x, int y, int w, int ht) { SetWindowPos(h, nullptr, x, y, std::max(1, w), std::max(1, ht), SWP_NOZORDER | SWP_NOACTIVATE); }
static void place(int id, int x, int y, int w, int ht) { place(GetDlgItem(gMain, id), x, y, w, ht); }
static void arrange() {
  RECT c; GetClientRect(gMain, &c); if (!c.right) return; gLabels.clear(); const int top = S(56), foot = S(28), g = S(12), H = c.bottom - foot, bh = S(30), lh = S(20);
  int x = c.right - g; for (auto p : {std::make_pair((int)IDM_SETTINGS, 150), std::make_pair((int)IDM_BACKUP, 90), std::make_pair((int)IDM_EXPORT, 120)}) { x -= S(p.second); place(p.first, x, S(11), S(p.second), S(34)); x -= S(8); }
  int lw = S(270), rw = std::max(S(340), std::min(S(430), (int)(c.right * .32))); gLeft = {g, top + g, g + lw, H}; gRight = {c.right - g - rw, top + g, c.right - g, H}; auto lab = [&](int X, int& Y, int W, const wchar_t* t, bool b = true) { gLabels.push_back({X, Y, W, t, b}); Y += lh + S(2); };
  const int p = S(12); int lx = gLeft.left + p, w = lw - 2 * p, y = gLeft.top + S(10);
  lab(lx, y, w, L"Dự án"); place(hProject, lx, y, w - S(36), S(300)); place(IDM_PROJECT_NEW, lx + w - S(30), y - 1, S(30), S(28)); y += S(32); place(IDM_PROJECT_RENAME, lx, y, S(80), S(26)); place(IDM_PROJECT_DELETE, lx + S(88), y, S(100), S(26)); y += S(36);
  lab(lx, y, w, L"Tầng / phòng / khu vực"); place(hRoom, lx, y, w - S(36), S(300)); place(IDM_ROOM_NEW, lx + w - S(30), y - 1, S(30), S(28)); y += S(32); place(IDM_ROOM_RENAME, lx, y, S(80), S(26)); place(IDM_ROOM_DELETE, lx + S(88), y, S(100), S(26)); y += S(36);
  lab(lx, y, w, L"Ngày kiểm tra"); place(hDate, lx, y, w, S(28)); y += S(38); lab(lx, y, w, L"Nhập danh sách lỗi"); y -= S(4); lab(lx, y, w, L"Mỗi dòng là một lỗi. Dán từ Zalo, Excel, ghi chú.", false); int bot = gLeft.bottom - p - S(38); place(hSource, lx, y, w, bot - y - S(8)); place(IDM_ADD, lx, bot, w, S(38));
  int mx = gLeft.right + g, mw = gRight.left - g - mx; y = top + g; gStatsRect = {mx, y, mx + mw, y + S(82)}; y = gStatsRect.bottom + S(10); int fw = S(150); place(hSearch, mx, y, mw - fw - S(8), S(27)); place(hFilter, mx + mw - fw, y, fw, S(300)); y += S(36); place(hList, mx, y, mw, H - y);
  int rest = mw - S(56) - S(84) - S(124) - S(52) - GetSystemMetrics(SM_CXVSCROLL) - S(4), wd[] = {S(56), std::max(S(120), rest), S(84), S(124), S(52)}; for (int k = 0; k < 5; k++) ListView_SetColumnWidth(hList, k, wd[k]);
  int rx = gRight.left + p; w = rw - 2 * p; y = gRight.top + S(34); int avail = gRight.bottom - y - p - (S(22) * 5 + S(34) * 2 + S(8) * 4), th = std::max(S(44), avail * 18 / 100), sh = std::max(S(54), avail * 32 / 100), nh = std::max(S(36), avail - th - 2 * sh);
  place(hText, rx, y, w, th); y += th + S(8); int half = (w - S(8)) / 2, y2 = y; lab(rx, y, half, L"Nhà thầu"); lab(rx + half + S(8), y2, half, L"Trạng thái"); place(hContractor, rx, y, half, S(300)); place(hItemStatus, rx + half + S(8), y, half, S(300)); y += S(34);
  auto photos = [&](const wchar_t* t, int id, HWND st) { place(id, rx + w - S(100), y - S(3), S(100), S(24)); lab(rx, y, w - S(110), t); place(st, rx, y, w, sh); y += sh + S(8); }; photos(L"Ảnh hiện trạng", IDM_PHOTO_BEFORE, hBefore); photos(L"Ảnh tái kiểm", IDM_PHOTO_AFTER, hAfter);
  lab(rx, y, w, L"Ghi chú xử lý / kết quả tái kiểm"); place(hNote, rx, y, w, nh); y += nh + S(8); lab(rx, y, half, L"Ngày tái kiểm"); place(hReview, rx, y, half, S(28)); place(IDM_ITEM_DELETE, rx + w - S(90), y - S(1), S(90), bh); InvalidateRect(gMain, nullptr, TRUE);
}
static void paintMain(HDC dc) {
  RECT c; GetClientRect(gMain, &c); fillRect(dc, c, cBg); RECT h{0, 0, c.right, S(56)}; fillRect(dc, h, cHead);
  HICON ic = (HICON)LoadImageW(gInst, MAKEINTRESOURCEW(IDI_APP), IMAGE_ICON, S(36), S(36), LR_SHARED); DrawIconEx(dc, S(14), S(10), ic, S(36), S(36), 0, nullptr, DI_NORMAL);
  drawText(dc, L"Yomi-Defect List App", {S(60), S(6), c.right, S(33)}, gBig, RGB(255, 255, 255), DT_SINGLELINE | DT_VCENTER); drawText(dc, L"Kiểm tra hiện trường", {S(60), S(31), c.right, S(50)}, gSmall, RGB(0xB8, 0xD0, 0xD4), DT_SINGLELINE | DT_VCENTER);
  roundBox(dc, gLeft, RGB(255, 255, 255), cLine, 12); roundBox(dc, gRight, RGB(255, 255, 255), cLine, 12); for (auto& l : gLabels) drawText(dc, l.t, {l.x, l.y, l.x + l.w, l.y + S(20)}, l.bold ? gBold : gSmall, l.bold ? cInk : cMuted, DT_SINGLELINE | DT_VCENTER | DT_END_ELLIPSIS);
  Item* it = findItem(gCurrent); drawText(dc, it ? L"Chi tiết lỗi " + itemCode(it->number) : wstring(L"Chọn một lỗi trong danh sách"), {gRight.left + S(12), gRight.top + S(8), gRight.right, gRight.top + S(32)}, gBold, it ? cTeal : cMuted, DT_SINGLELINE | DT_VCENTER);
  Stats s = statsOf(gState.room()); const std::pair<int, const wchar_t*> t[] = {{s.total, L"Tổng lỗi"}, {s.pictured, L"Có ảnh"}, {s.handled, L"Đã xử lý"}, {s.passed, L"Tái kiểm đạt"}}; int W = gStatsRect.right - gStatsRect.left, g = S(8), tw = (W - 3 * g) / 4;
  for (int k = 0; k < 4; k++) { RECT r{gStatsRect.left + k * (tw + g), gStatsRect.top, gStatsRect.left + k * (tw + g) + tw, gStatsRect.top + S(60)}; roundBox(dc, r, RGB(255, 255, 255), cLine, 12); RECT a = r; a.top += S(6); a.bottom = a.top + S(26); drawText(dc, std::to_wstring(t[k].first), a, gBig, k == 3 ? cTeal : cInk, DT_CENTER | DT_SINGLELINE | DT_VCENTER); a.top = a.bottom; a.bottom = r.bottom - S(4); drawText(dc, t[k].second, a, gSmall, cMuted, DT_CENTER | DT_SINGLELINE | DT_VCENTER); }
  int done = s.handled + s.passed, pc = s.total ? done * 100 / s.total : 0; RECT b{gStatsRect.left, gStatsRect.top + S(69), gStatsRect.right - S(150), gStatsRect.top + S(77)}; fillRect(dc, b, cLine); RECT b2 = b; b2.right = b.left + (b.right - b.left) * pc / 100; fillRect(dc, b2, cTeal); drawText(dc, L"Đã xử lý / đạt: " + std::to_wstring(pc) + L" %", {b.right + S(8), b.top - S(7), gStatsRect.right, b.bottom + S(7)}, gSmall, cInk, DT_RIGHT | DT_SINGLELINE | DT_VCENTER);
  drawText(dc, gStatus, {S(14), c.bottom - S(28), c.right - S(14), c.bottom}, gSmall, gStatusBad ? cDanger : cMuted, DT_SINGLELINE | DT_VCENTER | DT_END_ELLIPSIS);
}
static void drawButton(const DRAWITEMSTRUCT* d) {
  int id = (int)d->CtlID; bool head = id == IDM_EXPORT || id == IDM_BACKUP || id == IDM_SETTINGS, main = id == IDM_ADD || id == IDM_EXPORT, danger = id == IDM_PROJECT_DELETE || id == IDM_ROOM_DELETE || id == IDM_ITEM_DELETE, off = d->itemState & ODS_DISABLED, down = d->itemState & ODS_SELECTED; RECT r = d->rcItem;
  COLORREF back = main ? cTeal : head ? RGB(0x2C, 0x45, 0x4F) : danger ? RGB(0xFB, 0xEC, 0xEB) : cSoft, fg = main || head ? RGB(255, 255, 255) : danger ? cDanger : RGB(0x08, 0x69, 0x5F); if (off) { back = RGB(0xEE, 0xF1, 0xF2); fg = RGB(0x9A, 0xA6, 0xAB); } else if (down) back = RGB(GetRValue(back) * 85 / 100, GetGValue(back) * 85 / 100, GetBValue(back) * 85 / 100);
  fillRect(d->hDC, r, head ? cHead : RGB(255, 255, 255)); roundBox(d->hDC, r, back, back, 10); wstring t = getText(d->hwndItem); drawText(d->hDC, t, r, gBold, fg, DT_CENTER | DT_VCENTER | DT_SINGLELINE); if (d->itemState & ODS_FOCUS && !(d->itemState & ODS_NOFOCUSRECT)) { InflateRect(&r, -S(3), -S(3)); DrawFocusRect(d->hDC, &r); }
}
static void onField(int id) {
  Item* i = findItem(gCurrent); if (!i || gLoading) return;
  switch (id) { case IDC_TEXT: i->text = toLf(getText(hText)); break; case IDC_NOTE: i->note = toLf(getText(hNote)); break; case IDC_CONTRACTOR: i->contractor = getText(hContractor); break; case IDC_REVIEW: i->reviewDate = getDate(hReview); break; case IDC_ITEMSTATUS: { int k = ComboBox_GetCurSel(hItemStatus); if (k < 0) return; setStatus(*i, kStatuses[k]); setDate(hReview, i->reviewDate); refreshStats(); break; } }
  refreshRow(*i); touch();
}
static void command(int id, int code) {
  switch (id) {
    case IDC_PROJECT: if (code == CBN_SELCHANGE) { gState.projectId = gState.projects[ComboBox_GetCurSel(hProject)].id; gState.roomId = gState.project().rooms[0].id; refreshContext(); touch(); } break;
    case IDC_ROOM: if (code == CBN_SELCHANGE) { gState.roomId = gState.project().rooms[ComboBox_GetCurSel(hRoom)].id; refreshContext(); touch(); } break;
    case IDC_SOURCE: if (code == EN_CHANGE && !gLoading) { gState.room().draft = toLf(getText(hSource)); touch(); } break;
    case IDC_SEARCH: if (code == EN_CHANGE && !gLoading) refreshList(); break; case IDC_FILTER: if (code == CBN_SELCHANGE) refreshList(); break;
    case IDC_TEXT: case IDC_NOTE: if (code == EN_CHANGE) onField(id); break; case IDC_ITEMSTATUS: if (code == CBN_SELCHANGE) onField(id); break;
    case IDC_CONTRACTOR: if (code == CBN_EDITCHANGE) onField(id); else if (code == CBN_SELCHANGE && !gLoading) { int k = ComboBox_GetCurSel(hContractor); if (Item* i = findItem(gCurrent)) if (k >= 0) { wchar_t b[64]; ComboBox_GetLBText(hContractor, k, b); i->contractor = b; refreshRow(*i); touch(); } } break;
    case IDM_PROJECT_NEW: newProject(); break; case IDM_PROJECT_RENAME: renameProject(); break; case IDM_PROJECT_DELETE: deleteProject(); break; case IDM_ROOM_NEW: newRoom(); break; case IDM_ROOM_RENAME: renameRoom(); break; case IDM_ROOM_DELETE: deleteRoom(); break;
    case IDM_ADD: addItems(); break; case IDM_ITEM_DELETE: deleteItem(); break; case IDM_PHOTO_BEFORE: if (findItem(gCurrent)) pickPhotos(hBefore); break; case IDM_PHOTO_AFTER: if (findItem(gCurrent)) pickPhotos(hAfter); break;
    case IDM_EXPORT: doExport(); break; case IDM_PRINT: doPrint(); break; case IDM_BACKUP: doBackup(); break; case IDM_RESTORE: doRestore(); break; case IDM_SAVE: gDirty = !gStore->readOnly; saveNow(); break; case IDM_FIND: SetFocus(hSearch); SendMessageW(hSearch, EM_SETSEL, 0, -1); break;
    case IDM_SETTINGS: DialogBoxParamW(gInst, MAKEINTRESOURCEW(IDD_SETTINGS), gMain, settingsProc, 0); break; case IDM_EXIT: SendMessageW(gMain, WM_CLOSE, 0, 0); break;
  }
}
static LRESULT CALLBACK mainProc(HWND h, UINT m, WPARAM w, LPARAM l) {
  if (m == gShowMsg && gShowMsg) { if (IsIconic(h)) ShowWindow(h, SW_RESTORE); SetForegroundWindow(h); return 0; }
  switch (m) {
    case WM_CREATE: gMain = h; createControls(); EnumChildWindows(h, setFont, 0); return 0;
    case WM_SIZE: if (w != SIZE_MINIMIZED) arrange(); return 0;
    case WM_GETMINMAXINFO: ((MINMAXINFO*)l)->ptMinTrackSize = {S(1000), S(690)}; return 0;
    case WM_DPICHANGED: { gDpi = HIWORD(w); makeFonts(); EnumChildWindows(h, setFont, 0); auto* r = (RECT*)l; SetWindowPos(h, nullptr, r->left, r->top, r->right - r->left, r->bottom - r->top, SWP_NOZORDER | SWP_NOACTIVATE); arrange(); stripReset(hBefore); stripReset(hAfter); return 0; }
    case WM_ERASEBKGND: return 1;
    case WM_PAINT: { PAINTSTRUCT ps; HDC wd = BeginPaint(h, &ps); RECT c; GetClientRect(h, &c); HDC dc = CreateCompatibleDC(wd); HBITMAP b = CreateCompatibleBitmap(wd, std::max<int>(1, c.right), std::max<int>(1, c.bottom)); HGDIOBJ o = SelectObject(dc, b); paintMain(dc); BitBlt(wd, 0, 0, c.right, c.bottom, dc, 0, 0, SRCCOPY); SelectObject(dc, o); DeleteObject(b); DeleteDC(dc); EndPaint(h, &ps); return 0; }
    case WM_CTLCOLORSTATIC: SetBkColor((HDC)w, RGB(255, 255, 255)); SetTextColor((HDC)w, cInk); return (LRESULT)gWhite;
    case WM_DRAWITEM: drawButton((DRAWITEMSTRUCT*)l); return TRUE; case WM_COMMAND: command(LOWORD(w), HIWORD(w)); return 0;
    case WM_NOTIFY: {
      auto* n = (NMHDR*)l;
      if (n->code == DTN_DATETIMECHANGE && !gLoading) { if (n->hwndFrom == hDate) { gState.room().date = getDate(hDate); touch(); } else onField(IDC_REVIEW); }
      if (n->hwndFrom == hList && n->code == LVN_ITEMCHANGED && !gLoading) { auto* v = (NMLISTVIEW*)l; if ((v->uNewState & LVIS_SELECTED) && !(v->uOldState & LVIS_SELECTED) && v->iItem < (int)gShown.size() && gShown[v->iItem] != gCurrent) { gCurrent = gShown[v->iItem]; showItem(); } }
      if (n->hwndFrom == hList && n->code == LVN_KEYDOWN && ((NMLVKEYDOWN*)l)->wVKey == VK_DELETE) deleteItem();
      if (n->hwndFrom == hList && n->code == NM_CUSTOMDRAW) { auto* c = (NMLVCUSTOMDRAW*)l; if (c->nmcd.dwDrawStage == CDDS_PREPAINT) return CDRF_NOTIFYITEMDRAW; if (c->nmcd.dwDrawStage == CDDS_ITEMPREPAINT) return CDRF_NOTIFYSUBITEMDRAW; if (c->nmcd.dwDrawStage == (CDDS_ITEMPREPAINT | CDDS_SUBITEM)) { size_t k = c->nmcd.dwItemSpec; c->clrText = cInk; if (c->iSubItem == 3 && k < gShown.size()) if (Item* i = findItem(gShown[k])) c->clrText = i->status == kStatuses[2] ? cTeal : i->status == kStatuses[3] ? cDanger : i->status == kStatuses[1] ? RGB(0x1F, 0x5F, 0xA8) : cInk; return CDRF_NEWFONT; } }
      return 0;
    }
    case WM_TIMER: if (w == T_SAVE) saveNow(); return 0; case WM_ACTIVATEAPP: if (!w && gDirty) saveNow(); return 0;
    case WM_UPD: { std::unique_ptr<UpdMsg> u((UpdMsg*)l); if (u->kind != 2) gBusy = false; if (u->kind == 1) gFound = u->rel; if (u->kind == 3) { gFile = u->text; u->text = L"Đã tải và kiểm tra SHA-256 xong. Bấm nút bên dưới để tiếp tục."; } if (gSettings) { SetDlgItemTextW(gSettings, IDC_UPDATE, u->text.c_str()); SendMessageW(gSettings, WM_APP, 0, 0); } return 0; }
    case WM_CLOSE: if (!saveNow() && ask(h, L"Không lưu được dữ liệu. Vẫn đóng và mất các thay đổi chưa lưu?", MB_YESNO | MB_ICONERROR | MB_DEFBUTTON2) != IDYES) return 0; DestroyWindow(h); return 0;
    case WM_QUERYENDSESSION: saveNow(); return TRUE; case WM_DESTROY: PostQuitMessage(0); return 0;
  }
  return DefWindowProcW(h, m, w, l);
}

int WINAPI wWinMain(HINSTANCE inst, HINSTANCE, LPWSTR, int show) {
  gInst = inst; CoInitializeEx(nullptr, COINIT_APARTMENTTHREADED); int argc = 0; LPWSTR* argv = CommandLineToArgvW(GetCommandLineW(), &argc); if (argc == 3 && !wcscmp(argv[1], L"--selftest")) return runSelfTest(argv[2]);
  wstring exe = exePath(), dir = exe.substr(0, exe.find_last_of(L'\\')), data; gPortable = fileExists(joinPath(dir, L"portable.txt"));
  if (gPortable) data = joinPath(dir, L"Data"); else { wchar_t b[MAX_PATH]; if (FAILED(SHGetFolderPathW(nullptr, CSIDL_LOCAL_APPDATA, nullptr, 0, b))) { errorBox(L"Không tìm thấy thư mục dữ liệu của Windows."); return 1; } data = joinPath(b, APP_NAME); }
  wstring key = fromUtf8(sha256Hex(toUtf8(lower(data))).substr(0, 16)); gShowMsg = RegisterWindowMessageW((L"YomiDefectList.Show." + key).c_str());
  CreateMutexW(nullptr, TRUE, (L"Local\\YomiDefectList." + key).c_str()); if (GetLastError() == ERROR_ALREADY_EXISTS) { AllowSetForegroundWindow(ASFW_ANY); PostMessageW(HWND_BROADCAST, gShowMsg, 0, 0); return 0; }
  makeDirs(data); if (!dirExists(data)) { errorBox(L"Không tạo được thư mục dữ liệu:\n" + data + (gPortable ? L"\n\nHãy chép bản portable vào thư mục cho phép ghi." : L"")); return 1; }
  gStore.reset(new Store(data)); wstring detail; LoadResult lr = gStore->load(gState, detail); gStatus = gStore->readOnly ? L"CHỈ XEM: không đọc được dữ liệu nên không ghi gì." : L"✓ Dữ liệu và ảnh lưu trên máy này. Hãy sao lưu định kỳ."; gStatusBad = gStore->readOnly;
  INITCOMMONCONTROLSEX ic = {sizeof ic, ICC_WIN95_CLASSES | ICC_DATE_CLASSES | ICC_STANDARD_CLASSES}; InitCommonControlsEx(&ic); HDC sd = GetDC(nullptr); gDpi = GetDeviceCaps(sd, LOGPIXELSX); ReleaseDC(nullptr, sd); makeFonts(); gBgBrush = CreateSolidBrush(cBg); gWhite = CreateSolidBrush(RGB(255, 255, 255));
  WNDCLASSEXW c = {sizeof c}; c.hInstance = inst; c.hCursor = LoadCursor(nullptr, IDC_ARROW); c.hIcon = LoadIconW(inst, MAKEINTRESOURCEW(IDI_APP)); c.hIconSm = (HICON)LoadImageW(inst, MAKEINTRESOURCEW(IDI_APP), IMAGE_ICON, GetSystemMetrics(SM_CXSMICON), GetSystemMetrics(SM_CYSMICON), 0);
  c.lpfnWndProc = stripProc; c.lpszClassName = L"YdlStrip"; RegisterClassExW(&c); c.lpfnWndProc = viewerProc; c.hbrBackground = (HBRUSH)GetStockObject(BLACK_BRUSH); c.lpszClassName = L"YdlViewer"; RegisterClassExW(&c); c.lpfnWndProc = mainProc; c.hbrBackground = nullptr; c.lpszMenuName = MAKEINTRESOURCEW(IDR_MENU); c.lpszClassName = L"YomiDefectListMain"; RegisterClassExW(&c);
  RECT wa; SystemParametersInfoW(SPI_GETWORKAREA, 0, &wa, 0); int W = std::min<int>(S(1240), wa.right - wa.left), H = std::min<int>(S(800), wa.bottom - wa.top);
  HWND h = CreateWindowExW(WS_EX_CONTROLPARENT, c.lpszClassName, APP_NAME, WS_OVERLAPPEDWINDOW | WS_CLIPCHILDREN, wa.left + (wa.right - wa.left - W) / 2, wa.top + (wa.bottom - wa.top - H) / 2, W, H, nullptr, nullptr, inst, nullptr); if (!h) return 1;
  typedef UINT(WINAPI * G)(HWND); if (auto f = (G)GetProcAddress(GetModuleHandleW(L"user32.dll"), "GetDpiForWindow")) { int d = (int)f(h); if (d && d != gDpi) { gDpi = d; makeFonts(); EnumChildWindows(h, setFont, 0); SetWindowPos(h, nullptr, 0, 0, std::min<int>(S(1240), wa.right - wa.left), std::min<int>(S(800), wa.bottom - wa.top), SWP_NOMOVE | SWP_NOZORDER); } }
  refreshContext(); arrange(); ShowWindow(h, show); UpdateWindow(h); if (gStore->readOnly) for (HWND x : {hSource, hDate}) EnableWindow(x, FALSE);
  if (lr == LoadResult::Fresh) touch(true); else if (lr == LoadResult::ReadOnly) errorBox(L"Không đọc được dữ liệu, nên ứng dụng mở ở chế độ chỉ xem và không ghi gì để tránh mất dữ liệu.\n\n" + detail); else if (lr == LoadResult::Recovered) errorBox(L"Tệp dữ liệu chính bị thiếu hoặc hỏng. Đã mở bản tốt gần nhất." + (detail.empty() ? L"" : L"\nTệp hỏng được giữ lại: " + detail)); else if (lr == LoadResult::Corrupt) errorBox(L"Tệp dữ liệu bị hỏng và không có bản dự phòng đọc được. Tệp hỏng được giữ lại trong thư mục dữ liệu: " + detail + L"\nBạn có thể khôi phục từ bản sao lưu JSON.");
  HACCEL acc = LoadAcceleratorsW(inst, MAKEINTRESOURCEW(IDR_ACCEL)); MSG msg; while (GetMessageW(&msg, nullptr, 0, 0) > 0) { if (IsWindowEnabled(h) && TranslateAcceleratorW(h, acc, &msg)) continue; if (IsDialogMessageW(h, &msg)) continue; TranslateMessage(&msg); DispatchMessageW(&msg); }
  return 0;
}
