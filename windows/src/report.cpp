// Images (WIC) and reports: HTML, XLSX, ZIP, PDF, printing.
#include "core.h"
#include <objbase.h>
#include <wincodec.h>
#include <algorithm>
#include <cmath>
#include <set>

template <class T> struct Com {
  T* p = nullptr;
  Com() = default; Com(const Com&) = delete; Com& operator=(const Com&) = delete;
  ~Com() { if (p) p->Release(); }
  T** operator&() { return &p; }
  T* operator->() const { return p; }
  operator T*() const { return p; }
};
static IWICImagingFactory* wic() {
  static IWICImagingFactory* f = nullptr;
  if (!f) CoCreateInstance(CLSID_WICImagingFactory1, nullptr, CLSCTX_INPROC_SERVER, IID_PPV_ARGS(&f));
  return f;
}
static HRESULT openFrame(const wstring& path, Com<IWICBitmapFrameDecode>& frame) {
  if (!wic()) return E_FAIL;
  Com<IWICBitmapDecoder> dec;
  HRESULT hr = wic()->CreateDecoderFromFilename(path.c_str(), nullptr, GENERIC_READ, WICDecodeMetadataCacheOnDemand, &dec);
  return FAILED(hr) ? hr : dec->GetFrame(0, &frame);
}
static WICBitmapTransformOptions exifTurn(IWICBitmapFrameDecode* f) {
  Com<IWICMetadataQueryReader> q;
  int o = 1;
  if (SUCCEEDED(f->GetMetadataQueryReader(&q))) {
    for (const wchar_t* name : {L"/app1/ifd/{ushort=274}", L"/ifd/{ushort=274}"}) {
      PROPVARIANT v; PropVariantInit(&v);
      if (SUCCEEDED(q->GetMetadataByName(name, &v)) && v.vt == VT_UI2) { o = v.uiVal; PropVariantClear(&v); break; }
      PropVariantClear(&v);
    }
  }
  // Rotation is applied after the flip by WIC, so 5 and 7 are transpose variants.
  switch (o) {
    case 2: return WICBitmapTransformFlipHorizontal;
    case 3: return WICBitmapTransformRotate180;
    case 4: return WICBitmapTransformFlipVertical;
    case 5: return (WICBitmapTransformOptions)(WICBitmapTransformRotate270 | WICBitmapTransformFlipHorizontal);
    case 6: return WICBitmapTransformRotate90;
    case 7: return (WICBitmapTransformOptions)(WICBitmapTransformRotate90 | WICBitmapTransformFlipHorizontal);
    case 8: return WICBitmapTransformRotate270;
  }
  return WICBitmapTransformRotate0;
}
bool imageInfo(const wstring& path, ImageInfo& out) {
  Com<IWICBitmapFrameDecode> f; UINT w = 0, h = 0;
  if (!fileExists(path) || FAILED(openFrame(path, f)) || FAILED(f->GetSize(&w, &h)) || !w || !h) return false;
  out.w = (int)w; out.h = (int)h; return true;
}
// Decode -> shrink -> opaque BGR on white -> rotate. Returns pixels, stride = w*4.
static bool decode(const wstring& path, int maxW, int maxH, bool rotate, vector<BYTE>& px, int& w, int& h) {
  Com<IWICBitmapFrameDecode> f; UINT sw = 0, sh = 0;
  if (FAILED(openFrame(path, f)) || FAILED(f->GetSize(&sw, &sh)) || !sw || !sh) return false;
  auto turn = rotate ? exifTurn(f) : WICBitmapTransformRotate0;
  bool swap = (turn & 3) == WICBitmapTransformRotate90 || (turn & 3) == WICBitmapTransformRotate270;
  double k = std::min({1.0, (swap ? maxH : maxW) / (double)sw, (swap ? maxW : maxH) / (double)sh});
  UINT dw = std::max(1u, (UINT)std::lround(sw * k)), dh = std::max(1u, (UINT)std::lround(sh * k));
  Com<IWICFormatConverter> conv; Com<IWICBitmapScaler> sc; Com<IWICBitmap> bmp; Com<IWICBitmapFlipRotator> rot;
  if (FAILED(wic()->CreateFormatConverter(&conv)) || FAILED(conv->Initialize(f, GUID_WICPixelFormat32bppPBGRA, WICBitmapDitherTypeNone, nullptr, 0, WICBitmapPaletteTypeCustom))) return false;
  if (FAILED(wic()->CreateBitmapScaler(&sc)) || FAILED(sc->Initialize(conv, dw, dh, WICBitmapInterpolationModeFant))) return false;
  if (FAILED(wic()->CreateBitmapFromSource(sc, WICBitmapCacheOnLoad, &bmp))) return false;
  if (FAILED(wic()->CreateBitmapFlipRotator(&rot)) || FAILED(rot->Initialize(bmp, turn))) return false;
  UINT rw, rh; rot->GetSize(&rw, &rh);
  px.resize((size_t)rw * rh * 4);
  if (FAILED(rot->CopyPixels(nullptr, rw * 4, (UINT)px.size(), px.data()))) return false;
  for (size_t i = 0; i < px.size(); i += 4) { BYTE a = px[i + 3]; if (a != 255) for (int c = 0; c < 3; c++) px[i + c] = (BYTE)std::min(255, px[i + c] + 255 - a); px[i + 3] = 255; }
  w = (int)rw; h = (int)rh;
  return true;
}
string shrinkToJpeg(const wstring& source, int maxSide, float quality) {
  AppError bad(L"Không đọc được ảnh:\n" + source);
  vector<BYTE> px; int w, h;
  if (!decode(source, maxSide, maxSide, true, px, w, h)) throw bad;
  vector<BYTE> rgb((size_t)((w * 3 + 3) & ~3) * h);
  UINT stride = (w * 3 + 3) & ~3;
  for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) memcpy(&rgb[(size_t)y * stride + x * 3], &px[((size_t)y * w + x) * 4], 3);
  IStream* st = nullptr; if (FAILED(CreateStreamOnHGlobal(nullptr, TRUE, &st))) throw bad;
  string out;
  {
    Com<IStream> hold; hold.p = st;
    Com<IWICBitmapEncoder> enc; Com<IWICBitmapFrameEncode> fr; Com<IPropertyBag2> bag;
    bool ok = SUCCEEDED(wic()->CreateEncoder(GUID_ContainerFormatJpeg, nullptr, &enc)) && SUCCEEDED(enc->Initialize(st, WICBitmapEncoderNoCache)) && SUCCEEDED(enc->CreateNewFrame(&fr, &bag));
    if (ok) { PROPBAG2 o = {}; o.pstrName = const_cast<LPOLESTR>(L"ImageQuality"); VARIANT v; VariantInit(&v); v.vt = VT_R4; v.fltVal = quality; bag->Write(1, &o, &v); }
    WICPixelFormatGUID fmt = GUID_WICPixelFormat24bppBGR;
    ok = ok && SUCCEEDED(fr->Initialize(bag)) && SUCCEEDED(fr->SetSize(w, h)) && SUCCEEDED(fr->SetPixelFormat(&fmt)) && fmt == GUID_WICPixelFormat24bppBGR && SUCCEEDED(fr->WritePixels(h, stride, (UINT)rgb.size(), rgb.data())) && SUCCEEDED(fr->Commit()) && SUCCEEDED(enc->Commit());
    if (!ok) throw bad;
    HGLOBAL g; STATSTG s; st->Stat(&s, STATFLAG_NONAME); GetHGlobalFromStream(st, &g);
    out.assign((const char*)GlobalLock(g), (size_t)s.cbSize.QuadPart); GlobalUnlock(g);
  }
  return out;
}
HBITMAP loadBitmap(const wstring& path, int maxW, int maxH, SIZE& size) {
  vector<BYTE> px; int w, h;
  if (!fileExists(path) || !decode(path, maxW, maxH, false, px, w, h)) return nullptr;
  BITMAPINFO bi = {}; bi.bmiHeader = {sizeof(BITMAPINFOHEADER), w, -h, 1, 32, BI_RGB};
  void* bits = nullptr; HBITMAP b = CreateDIBSection(nullptr, &bi, DIB_RGB_COLORS, &bits, nullptr, 0);
  if (b) memcpy(bits, px.data(), px.size());
  size = {w, h};
  return b;
}
// JPEG header: size and component count. Progressive and baseline are both fine for PDF.
static bool jpegHeader(const string& d, int& w, int& h, int& comps) {
  auto u = [&](size_t i) { return (int)(unsigned char)d[i]; };
  if (d.size() < 4 || u(0) != 0xFF || u(1) != 0xD8) return false;
  size_t i = 2;
  while (i + 9 < d.size()) {
    if (u(i) != 0xFF) return false;
    int m = u(i + 1);
    if (m == 0xFF) { i++; continue; }
    if (m == 1 || (m >= 0xD0 && m <= 0xD8)) { i += 2; continue; }
    if (m >= 0xC0 && m <= 0xCF && m != 0xC4 && m != 0xC8 && m != 0xCC) { h = u(i + 5) << 8 | u(i + 6); w = u(i + 7) << 8 | u(i + 8); comps = u(i + 9); return w > 0 && h > 0 && (comps == 1 || comps == 3); }
    i += 2 + (u(i + 2) << 8 | u(i + 3));
  }
  return false;
}
// Bytes that PDF and Excel can show (JPEG), converting when needed. Empty when the photo cannot be decoded.
static string reportJpeg(const wstring& path, int& w, int& h, int& comps) {
  try {
    string d = readFile(path);
    if (jpegHeader(d, w, h, comps)) return d;
    d = shrinkToJpeg(path, 1600, 0.82f);
    if (jpegHeader(d, w, h, comps)) return d;
  } catch (const AppError&) {}
  return "";
}

// ---------------------------------------------------------------- output file: temporary name, then rename
class OutFile {
 public:
  explicit OutFile(const wstring& p) : path_(p), tmp_(p + L".tmp") {
    h_ = CreateFileW(tmp_.c_str(), GENERIC_WRITE, 0, nullptr, CREATE_ALWAYS, 0, nullptr);
    if (h_ == INVALID_HANDLE_VALUE) throw AppError(L"Không ghi được tệp:\n" + p);
  }
  ~OutFile() { if (h_ != INVALID_HANDLE_VALUE) { CloseHandle(h_); DeleteFileW(tmp_.c_str()); } }
  void put(const string& s) {
    buf_ += s; pos += s.size();
    if (buf_.size() > (1 << 20)) flush();
  }
  void done() {
    flush(); CloseHandle(h_); h_ = INVALID_HANDLE_VALUE;
    if (!MoveFileExW(tmp_.c_str(), path_.c_str(), MOVEFILE_REPLACE_EXISTING)) { DeleteFileW(tmp_.c_str()); throw AppError(L"Không ghi được tệp (có thể tệp đang mở trong ứng dụng khác):\n" + path_); }
  }
  uint64_t pos = 0;
 private:
  void flush() {
    size_t i = 0;
    while (i < buf_.size()) { DWORD n = 0; if (!WriteFile(h_, buf_.data() + i, (DWORD)std::min<size_t>(buf_.size() - i, 1 << 24), &n, nullptr) || !n) throw AppError(L"Ghi tệp thất bại (ổ đĩa có thể đã đầy):\n" + path_); i += n; }
    buf_.clear();
  }
  wstring path_, tmp_; HANDLE h_; string buf_;
};

// ---------------------------------------------------------------- HTML
using Href = std::function<string(const Photo&)>;
static void htmlReport(const Report& r, const std::function<void(const string&)>& out, const Href& href) {
  out("<!doctype html><html lang=\"vi\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>Danh sách lỗi – " + escHtml(r.project) +
      "</title><style>body{font:14px Arial,sans-serif;margin:22px;color:#172f3a}h1{text-align:center;font-size:24px}h2{font-size:17px;margin-top:24px}table{border-collapse:collapse;width:100%;table-layout:fixed}td,th{border:1px solid #aebcc0;padding:7px;vertical-align:top;overflow-wrap:anywhere}td{white-space:pre-wrap}th{background:#e6eff1}figure{margin:0 0 6px}img{width:100%;max-width:225px;height:auto;border-radius:3px}figcaption{font-size:11px;color:#526974}tr{break-inside:avoid}thead{display:table-header-group}button{font:inherit;padding:12px 18px;background:#087f72;color:white;border:0;border-radius:7px}@page{size:A4 landscape;margin:12mm}@media print{button{display:none}body{margin:0}}@media(max-width:650px){body{margin:8px}table{font-size:11px}td,th{padding:3px}}</style></head><body><button onclick=\"window.print()\">In / Lưu PDF</button><h1>DANH SÁCH LỖI – DEFECT LIST</h1><p><b>Dự án:</b> " +
      escHtml(r.project) + "<br><b>Ngày xuất:</b> " + toUtf8(today()) + "<br><b>Tổng số lỗi:</b> " + std::to_string(r.count) + "</p>");
  auto photos = [&](const vector<Photo>& v) {
    if (v.empty()) { out("—"); return; }
    for (auto& p : v) { string h = href(p); out(h.empty() ? "<figure>(thiếu ảnh)" : "<figure><img src=\"" + h + "\" alt=\"Ảnh lỗi\">"); out("<figcaption>" + escHtml(p.date) + "</figcaption></figure>"); }
  };
  for (auto& rr : r.rooms) {
    out("<h2>" + escHtml(rr.room->name) + " – Ngày kiểm tra: " + escHtml(rr.room->date) + "</h2><table><thead><tr><th style=\"width:8%\">Mã lỗi</th><th style=\"width:24%\">Nội dung lỗi / nhà thầu</th><th style=\"width:23%\">Ảnh hiện trạng</th><th style=\"width:23%\">Ảnh tái kiểm</th><th style=\"width:22%\">Kết quả / ghi chú</th></tr></thead><tbody>");
    for (auto* i : rr.items) {
      out("<tr><td>" + escHtml(itemCode(i->number)) + "</td><td>" + escHtml(i->text) + "<br><br><b>Nhà thầu:</b> " + escHtml(i->contractor.empty() ? L"—" : i->contractor) + "</td><td>");
      photos(i->before); out("</td><td>"); photos(i->after);
      out("</td><td><b>" + escHtml(i->status) + "</b><br>" + escHtml(i->reviewDate) + "<br>" + escHtml(i->note) + "</td></tr>");
    }
    out("</tbody></table>");
  }
  out("</body></html>");
}
static string extOf(const Photo& p) { return toUtf8(p.file.substr(p.file.find_last_of(L'.') + 1)); }
void exportHtml(const Report& r, const Store& s, const wstring& path) {
  OutFile f(path);
  htmlReport(r, [&](const string& x) { f.put(x); }, [&](const Photo& p) -> string {
    try { string e = extOf(p); return "data:image/" + string(e == "png" ? "png" : e == "webp" ? "webp" : "jpeg") + ";base64," + base64(readFile(s.photoPath(p))); } catch (const AppError&) { return ""; }
  });
  f.done();
}

// ---------------------------------------------------------------- ZIP (stored; photos are already compressed)
static uint32_t crc32(const string& s) {
  static uint32_t t[256]; static bool init = false;
  if (!init) { for (uint32_t i = 0; i < 256; i++) { uint32_t c = i; for (int k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320u ^ c >> 1 : c >> 1; t[i] = c; } init = true; }
  uint32_t c = ~0u; for (unsigned char b : s) c = t[(c ^ b) & 255] ^ c >> 8; return ~c;
}
class Zip {
 public:
  explicit Zip(OutFile& f) : f_(f) { SYSTEMTIME t; GetLocalTime(&t); time_ = t.wHour << 11 | t.wMinute << 5 | t.wSecond / 2; date_ = (t.wYear - 1980) << 9 | t.wMonth << 5 | t.wDay; }
  void add(const string& name, const string& data) {
    if (f_.pos + data.size() > 0xFFF00000ull || count_ >= 65000) throw AppError(L"Báo cáo vượt giới hạn 4 GB của tệp ZIP. Hãy xuất từng khu vực.");
    string h; uint32_t crc = crc32(data), n = (uint32_t)data.size(), off = (uint32_t)f_.pos;
    auto common = [&](string& o) { le(o, 20, 2); le(o, 0x800, 2); le(o, 0, 2); le(o, time_, 2); le(o, date_, 2); le(o, crc, 4); le(o, n, 4); le(o, n, 4); le(o, (uint32_t)name.size(), 2); le(o, 0, 2); };
    le(h, 0x04034b50, 4); common(h); f_.put(h + name); f_.put(data);
    le(dir_, 0x02014b50, 4); le(dir_, 20, 2); common(dir_); le(dir_, 0, 2); le(dir_, 0, 2); le(dir_, 0, 2); le(dir_, 0, 4); le(dir_, off, 4); dir_ += name;
    count_++;
  }
  void finish() { uint32_t off = (uint32_t)f_.pos; string e; le(e, 0x06054b50, 4); le(e, 0, 4); le(e, count_, 2); le(e, count_, 2); le(e, (uint32_t)dir_.size(), 4); le(e, off, 4); le(e, 0, 2); f_.put(dir_); f_.put(e); }
 private:
  static void le(string& o, uint32_t v, int n) { while (n--) { o += (char)(v & 255); v >>= 8; } }
  OutFile& f_; string dir_; uint32_t count_ = 0, time_, date_;
};

// ---------------------------------------------------------------- XLSX
static wstring wrapName(std::set<wstring>& used, const wstring& base, size_t maxLen) {
  wstring n = safeName(base, maxLen);
  for (int k = 2; !used.insert(lower(n)).second; k++) { wstring suf = L" (" + std::to_wstring(k) + L")"; n = safeName(base, maxLen - suf.size()) + suf; }
  return n;
}
static void writeXlsx(const Report& r, const Store& s, Zip& z) {
  const string head = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n";
  const string rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships", pkg = "http://schemas.openxmlformats.org/package/2006/relationships";
  string types, sheets, wbRels; std::set<wstring> used; int img = 0, no = 0;
  for (auto& rr : r.rooms) {
    string n = std::to_string(++no), rows, anchors, drels; int row = 0, pics = 0;
    auto cell = [&](char col, int style, const string& text) { return string("<c r=\"") + col + std::to_string(row) + "\" s=\"" + std::to_string(style) + "\" t=\"inlineStr\"><is><t xml:space=\"preserve\">" + text + "</t></is></c>"; };
    auto open = [&](double h) { row++; char b[80]; sprintf_s(b, h > 0 ? "<row r=\"%d\" ht=\"%.1f\" customHeight=\"1\">" : "<row r=\"%d\">", row, h); return string(b); };
    rows += open(26) + cell('A', 1, "DANH SÁCH LỖI – DEFECT LIST") + "</row>";
    rows += open(0) + cell('A', 2, "Dự án: " + escHtml(r.project)) + "</row>";
    rows += open(0) + cell('A', 2, "Khu vực: " + escHtml(rr.room->name) + " – Ngày kiểm tra: " + escHtml(rr.room->date)) + "</row>";
    rows += open(0) + cell('A', 2, "Ngày xuất: " + toUtf8(today()) + " – Số lỗi: " + std::to_string(rr.items.size())) + "</row>";
    const char* heads[] = {"Mã lỗi", "Nội dung lỗi", "Nhà thầu", "Ảnh hiện trạng", "Ảnh tái kiểm", "Trạng thái", "Ngày tái kiểm", "Ghi chú"};
    rows += open(24); for (int c = 0; c < 8; c++) rows += cell((char)('A' + c), 3, heads[c]); rows += "</row>";
    for (auto* i : rr.items) {
      size_t most = std::max(i->before.size(), i->after.size());
      double each = most ? std::min(112.0, 400.0 / most) : 0, ht = most ? std::max(48.0, each * most + 6) : 0;
      string o = open(ht);
      o += cell('A', 4, escHtml(itemCode(i->number))) + cell('B', 4, escHtml(i->text)) + cell('C', 4, escHtml(i->contractor));
      for (int g = 0; g < 2; g++) {
        auto& v = g ? i->after : i->before; string missing;
        for (size_t k = 0; k < v.size(); k++) {
          int w, h, c; string d = reportJpeg(s.photoPath(v[k]), w, h, c);
          if (d.empty()) { missing = "(thiếu ảnh)"; continue; }
          double sc = std::min(150.0 / w, (each - 4) / h);
          img++; pics++;
          z.add("xl/media/image" + std::to_string(img) + ".jpg", d);
          drels += "<Relationship Id=\"rId" + std::to_string(pics) + "\" Type=\"" + rel + "/image\" Target=\"../media/image" + std::to_string(img) + ".jpg\"/>";
          auto emu = [](double pt) { return std::to_string((long long)(pt * 12700)); };
          anchors += "<xdr:oneCellAnchor><xdr:from><xdr:col>" + std::to_string(3 + g) + "</xdr:col><xdr:colOff>" + emu(3) + "</xdr:colOff><xdr:row>" + std::to_string(row - 1) + "</xdr:row><xdr:rowOff>" + emu(3 + k * each) + "</xdr:rowOff></xdr:from><xdr:ext cx=\"" + emu(w * sc) + "\" cy=\"" + emu(h * sc) + "\"/><xdr:pic><xdr:nvPicPr><xdr:cNvPr id=\"" + std::to_string(pics + 1) + "\" name=\"" + escHtml(itemCode(i->number)) + (g ? " tái kiểm " : " hiện trạng ") + std::to_string(k + 1) + "\"/><xdr:cNvPicPr><a:picLocks noChangeAspect=\"1\"/></xdr:cNvPicPr></xdr:nvPicPr><xdr:blipFill><a:blip r:embed=\"rId" + std::to_string(pics) + "\"/><a:stretch><a:fillRect/></a:stretch></xdr:blipFill><xdr:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"" + emu(w * sc) + "\" cy=\"" + emu(h * sc) + "\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></xdr:spPr></xdr:pic><xdr:clientData/></xdr:oneCellAnchor>";
        }
        o += cell((char)('D' + g), 4, missing);
      }
      o += cell('F', 4, escHtml(i->status)) + cell('G', 4, escHtml(i->reviewDate)) + cell('H', 4, escHtml(i->note)) + "</row>";
      rows += o;
    }
    z.add("xl/worksheets/sheet" + n + ".xml", head + "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"" + rel + "\"><sheetPr><pageSetUpPr fitToPage=\"1\"/></sheetPr><sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"5\" topLeftCell=\"A6\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews><cols><col min=\"1\" max=\"1\" width=\"9\" customWidth=\"1\"/><col min=\"2\" max=\"2\" width=\"38\" customWidth=\"1\"/><col min=\"3\" max=\"3\" width=\"18\" customWidth=\"1\"/><col min=\"4\" max=\"5\" width=\"30\" customWidth=\"1\"/><col min=\"6\" max=\"6\" width=\"19\" customWidth=\"1\"/><col min=\"7\" max=\"7\" width=\"14\" customWidth=\"1\"/><col min=\"8\" max=\"8\" width=\"36\" customWidth=\"1\"/></cols><sheetData>" + rows + "</sheetData><pageMargins left=\"0.4\" right=\"0.4\" top=\"0.5\" bottom=\"0.5\" header=\"0.3\" footer=\"0.3\"/><pageSetup paperSize=\"9\" orientation=\"landscape\" fitToHeight=\"0\"/>" + (pics ? "<drawing r:id=\"rId1\"/>" : "") + "</worksheet>");
    if (pics) {
      z.add("xl/worksheets/_rels/sheet" + n + ".xml.rels", head + "<Relationships xmlns=\"" + pkg + "\"><Relationship Id=\"rId1\" Type=\"" + rel + "/drawing\" Target=\"../drawings/drawing" + n + ".xml\"/></Relationships>");
      z.add("xl/drawings/drawing" + n + ".xml", head + "<xdr:wsDr xmlns:xdr=\"http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing\" xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" xmlns:r=\"" + rel + "\">" + anchors + "</xdr:wsDr>");
      z.add("xl/drawings/_rels/drawing" + n + ".xml.rels", head + "<Relationships xmlns=\"" + pkg + "\">" + drels + "</Relationships>");
      types += "<Override PartName=\"/xl/drawings/drawing" + n + ".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.drawing+xml\"/>";
    }
    types += "<Override PartName=\"/xl/worksheets/sheet" + n + ".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>";
    sheets += "<sheet name=\"" + escHtml(wrapName(used, rr.room->name, 31)) + "\" sheetId=\"" + n + "\" r:id=\"rId" + n + "\"/>";
    wbRels += "<Relationship Id=\"rId" + n + "\" Type=\"" + rel + "/worksheet\" Target=\"worksheets/sheet" + n + ".xml\"/>";
  }
  const string border = "<border><left style=\"thin\"><color rgb=\"FFAEBCC0\"/></left><right style=\"thin\"><color rgb=\"FFAEBCC0\"/></right><top style=\"thin\"><color rgb=\"FFAEBCC0\"/></top><bottom style=\"thin\"><color rgb=\"FFAEBCC0\"/></bottom><diagonal/></border>";
  z.add("xl/styles.xml", head + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><fonts count=\"3\"><font><sz val=\"11\"/><name val=\"Arial\"/></font><font><b/><sz val=\"16\"/><color rgb=\"FF152F3A\"/><name val=\"Arial\"/></font><font><b/><sz val=\"11\"/><name val=\"Arial\"/></font></fonts><fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill><fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFE6EFF1\"/><bgColor indexed=\"64\"/></patternFill></fill></fills><borders count=\"2\"><border><left/><right/><top/><bottom/><diagonal/></border>" + border + "</borders><cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs><cellXfs count=\"5\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/><xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/><xf numFmtId=\"49\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/><xf numFmtId=\"0\" fontId=\"2\" fillId=\"2\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\" wrapText=\"1\"/></xf><xf numFmtId=\"49\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"top\" wrapText=\"1\"/></xf></cellXfs></styleSheet>");
  z.add("xl/workbook.xml", head + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"" + rel + "\"><sheets>" + sheets + "</sheets></workbook>");
  z.add("xl/_rels/workbook.xml.rels", head + "<Relationships xmlns=\"" + pkg + "\">" + wbRels + "<Relationship Id=\"rIdStyles\" Type=\"" + rel + "/styles\" Target=\"styles.xml\"/></Relationships>");
  z.add("_rels/.rels", head + "<Relationships xmlns=\"" + pkg + "\"><Relationship Id=\"rId1\" Type=\"" + rel + "/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
  z.add("[Content_Types].xml", head + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Default Extension=\"jpg\" ContentType=\"image/jpeg\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" + types + "</Types>");
}
void exportXlsx(const Report& r, const Store& s, const wstring& path) { OutFile f(path); Zip z(f); writeXlsx(r, s, z); z.finish(); f.done(); }

static string urlPath(const string& u) {
  string o; char b[4];
  for (unsigned char c : u) if (isalnum(c) || strchr("-_./", c)) o += (char)c; else { sprintf_s(b, "%%%02X", c); o += b; }
  return o;
}
void exportZip(const Report& r, const Store& s, const wstring& path) {
  wstring tmp = path + L".xlsx.tmp0";
  struct Del { wstring p; ~Del() { DeleteFileW(p.c_str()); } } del{tmp};
  exportXlsx(r, s, tmp);
  OutFile f(path); Zip z(f);
  std::map<const Photo*, string> names; std::set<wstring> used;
  for (auto& rr : r.rooms) {
    string dir = "anh/" + toUtf8(wrapName(used, rr.room->name, 60)) + "/";
    for (auto* i : rr.items) for (int g = 0; g < 2; g++) {
      auto& v = g ? i->after : i->before;
      for (size_t k = 0; k < v.size(); k++) {
        string n = dir + toUtf8(itemCode(i->number)) + (g ? "-tai-kiem-" : "-hien-trang-") + std::to_string(k + 1) + "." + extOf(v[k]);
        try { z.add(n, readFile(s.photoPath(v[k]))); names[&v[k]] = n; } catch (const AppError&) { if (fileExists(s.photoPath(v[k]))) throw; }
      }
    }
  }
  string html; htmlReport(r, [&](const string& x) { html += x; }, [&](const Photo& p) { auto it = names.find(&p); return it == names.end() ? string() : urlPath(it->second); });
  z.add("Defect-list.html", html);
  z.add("Defect-list.xlsx", readFile(tmp));
  z.finish(); f.done();
}

// ---------------------------------------------------------------- page layout shared by PDF and printer (points, origin top-left)
struct Canvas {
  virtual ~Canvas() = default;
  virtual void newPage() = 0;
  virtual double width(const wstring& s, double size, bool bold) = 0;
  virtual void text(double x, double y, const wstring& s, double size, bool bold, COLORREF c) = 0;   // y = top of the line
  virtual void fill(double x, double y, double w, double h, COLORREF c) = 0;
  virtual void image(double x, double y, double w, double h, const wstring& path) = 0;
};
static const double PW = 842, PH = 595, MG = 34;
static vector<wstring> wrap(Canvas& c, const wstring& raw, double maxW, double size, bool bold) {
  vector<wstring> out; wstring s = nfc(raw); size_t i = 0;
  while (i <= s.size()) {
    size_t j = s.find(L'\n', i); if (j == wstring::npos) j = s.size();
    wstring para = s.substr(i, j - i); i = j + 1;
    para.erase(std::remove(para.begin(), para.end(), L'\r'), para.end());
    std::replace(para.begin(), para.end(), L'\t', L' ');
    wstring line;
    size_t k = 0;
    while (k < para.size()) {
      size_t e = para.find(L' ', k); e = e == wstring::npos ? para.size() : e + 1;
      wstring word = para.substr(k, e - k); k = e;
      if (c.width(line + trim(word), size, bold) <= maxW) { line += word; continue; }
      if (!line.empty()) { out.push_back(line); line.clear(); }
      while (c.width(trim(word), size, bold) > maxW && word.size() > 1) {   // a single long word
        size_t n = 1; while (n < word.size() && c.width(word.substr(0, n + 1), size, bold) <= maxW) n++;
        if (IS_HIGH_SURROGATE(word[n - 1]) && n > 1) n--;
        out.push_back(word.substr(0, n)); word.erase(0, n);
      }
      line = word;
    }
    out.push_back(line);
  }
  return out;
}
struct Block { double h = 0; wstring text; double size = 9; bool bold = false; COLORREF color = 0; wstring image; double iw = 0, ih = 0; };
static void layout(Canvas& c, const Report& r, const Store& s) {
  const double tw = PW - 2 * MG, cw[5] = {tw * .08, tw * .24, tw * .23, tw * .23, tw * .22}, pad = 5;
  const COLORREF ink = RGB(23, 47, 58), grey = RGB(82, 105, 116), line = RGB(174, 188, 192), headBg = RGB(230, 239, 241);
  const wchar_t* heads[5] = {L"Mã lỗi", L"Nội dung lỗi / nhà thầu", L"Ảnh hiện trạng", L"Ảnh tái kiểm", L"Kết quả / ghi chú"};
  double y = MG; int page = 1;
  auto footer = [&] { wstring t = L"Trang " + std::to_wstring(page); c.text(PW - MG - c.width(t, 8, false), PH - 24, t, 8, false, grey); };
  auto next = [&] { footer(); c.newPage(); page++; y = MG; };
  auto frame = [&](double top, double h) {
    c.fill(MG, top, tw, .6, line); c.fill(MG, top + h, tw, .6, line);
    double x = MG; for (int k = 0; k <= 5; k++) { c.fill(x, top, .6, h + .6, line); if (k < 5) x += cw[k]; }
  };
  auto tableHead = [&] {
    c.fill(MG, y, tw, 20, headBg); double x = MG;
    for (int k = 0; k < 5; k++) { c.text(x + pad, y + 5, heads[k], 9, true, ink); x += cw[k]; }
    frame(y, 20); y += 20;
  };
  c.newPage();
  wstring title = L"DANH SÁCH LỖI – DEFECT LIST";
  c.text((PW - c.width(title, 18, true)) / 2, y, title, 18, true, ink); y += 30;
  for (auto& l : wrap(c, L"Dự án: " + r.project, tw, 10, false)) { c.text(MG, y, l, 10, false, ink); y += 14; }
  c.text(MG, y, L"Ngày xuất: " + today() + L"     Tổng số lỗi: " + std::to_wstring(r.count), 10, false, ink); y += 14;
  const double bottom = PH - MG;
  for (auto& rr : r.rooms) {
    auto hl = wrap(c, rr.room->name + L" – Ngày kiểm tra: " + rr.room->date, tw, 12, true);
    if (y + 12 + hl.size() * 16 + 20 + 60 > bottom) next();
    y += 12; for (auto& l : hl) { c.text(MG, y, l, 12, true, ink); y += 16; }
    y += 2; tableHead();
    for (auto* it : rr.items) {
      vector<Block> cells[5];
      auto addText = [&](int col, const wstring& t, bool bold) { for (auto& l : wrap(c, t, cw[col] - 2 * pad, 9, bold)) { Block b; b.h = 12; b.text = l; b.bold = bold; b.color = ink; cells[col].push_back(b); } };
      addText(0, itemCode(it->number), true);
      addText(1, it->text, false); addText(1, L"", false); addText(1, L"Nhà thầu: " + (it->contractor.empty() ? wstring(L"—") : it->contractor), false);
      for (int g = 0; g < 2; g++) {
        auto& v = g ? it->after : it->before; if (v.empty()) addText(2 + g, L"—", false);
        for (auto& p : v) {
          ImageInfo inf; Block b;
          if (imageInfo(s.photoPath(p), inf)) { double k = std::min((cw[2 + g] - 2 * pad) / inf.w, 125.0 / inf.h); b.image = s.photoPath(p); b.iw = inf.w * k; b.ih = inf.h * k; b.h = b.ih + 16; b.text = p.date; b.size = 7.5; b.color = grey; cells[2 + g].push_back(b); }
          else addText(2 + g, L"(thiếu ảnh)", false);
        }
      }
      addText(4, it->status, true); if (!it->reviewDate.empty()) addText(4, it->reviewDate, false); if (!it->note.empty()) addText(4, it->note, false);
      double full = 0; for (auto& cell : cells) { double h = 0; for (auto& b : cell) h += b.h; full = std::max(full, h); }
      full += 2 * pad;
      if (y + full > bottom && (full <= bottom - MG - 20 || y > bottom - 150)) { next(); tableHead(); }
      size_t at[5] = {};
      for (;;) {                                  // a row taller than one page continues on the next
        double used = 0, x = MG; bool more = false;
        for (int k = 0; k < 5; k++) {
          double yy = y + pad;
          while (at[k] < cells[k].size() && (yy + cells[k][at[k]].h + pad <= bottom + .01)) {
            auto& b = cells[k][at[k]++];
            if (!b.image.empty()) { c.image(x + pad, yy, b.iw, b.ih, b.image); c.text(x + pad, yy + b.ih + 3, b.text, b.size, false, b.color); }
            else if (!b.text.empty()) c.text(x + pad, yy, b.text, b.size, b.bold, b.color);
            yy += b.h;
          }
          if (at[k] < cells[k].size()) more = true;
          used = std::max(used, yy - y + pad); x += cw[k];
        }
        frame(y, used); y += used;
        if (!more) break;
        next(); tableHead();
      }
    }
  }
  footer();
}

// ---------------------------------------------------------------- PDF
namespace {
uint32_t be(const string& d, size_t i, int n) { uint32_t v = 0; if (i + n > d.size()) return 0; while (n--) v = v << 8 | (unsigned char)d[i++]; return v; }
void putBe(string& o, uint32_t v, int n) { while (n--) o += (char)(v >> (8 * n) & 255); }
struct Font {                                       // one TrueType face from Windows, subset on output
  HDC dc = nullptr; HFONT font = nullptr; HGDIOBJ old = nullptr;
  string hmtx, loca, glyf, headT, hhea, maxp; int em = 2048, nh = 0, glyphs = 0; bool longLoca = false;
  std::map<WORD, wstring> used; string name;
  static string table(HDC dc, const char* tag) {
    DWORD t = *(const DWORD*)tag, n = GetFontData(dc, t, 0, nullptr, 0); if (n == GDI_ERROR) return "";
    string s(n, 0); if (n) GetFontData(dc, t, 0, &s[0], n); return s;
  }
  Font(bool bold) {
    dc = CreateCompatibleDC(nullptr);
    font = CreateFontW(-64, 0, 0, 0, bold ? FW_BOLD : FW_NORMAL, 0, 0, 0, DEFAULT_CHARSET, OUT_TT_ONLY_PRECIS, 0, 0, 0, L"Arial");
    old = SelectObject(dc, font); name = bold ? "YDLAAA+Arial-Bold" : "YDLAAB+Arial";
    headT = table(dc, "head"); hhea = table(dc, "hhea"); maxp = table(dc, "maxp"); hmtx = table(dc, "hmtx"); loca = table(dc, "loca"); glyf = table(dc, "glyf");
    if (headT.size() < 54 || hhea.size() < 36 || maxp.size() < 6 || glyf.empty()) throw AppError(L"Không đọc được phông chữ Arial để tạo PDF.");
    em = be(headT, 18, 2); longLoca = be(headT, 50, 2) != 0; nh = be(hhea, 34, 2); glyphs = be(maxp, 4, 2);
  }
  ~Font() { SelectObject(dc, old); DeleteObject(font); DeleteDC(dc); }
  int adv(WORD g) const { return (int)be(hmtx, 4 * (size_t)std::min<int>(g, nh - 1), 2); }
  vector<WORD> map(const wstring& s) { vector<WORD> g(s.size()); if (!s.empty()) GetGlyphIndicesW(dc, s.c_str(), (int)s.size(), g.data(), GGI_MARK_NONEXISTING_GLYPHS); for (auto& x : g) if (x == 0xFFFF) x = 0; return g; }
  size_t off(int g) const { return longLoca ? be(loca, g * 4u, 4) : be(loca, g * 2u, 2) * 2u; }
  string subset() const {
    std::set<int> keep{0}; vector<int> todo{0}; for (auto& u : used) if (keep.insert(u.first).second) todo.push_back(u.first);
    while (!todo.empty()) {                          // components of composite glyphs
      int g = todo.back(); todo.pop_back(); size_t a = off(g), b = off(g + 1);
      if (b <= a || be(glyf, a, 2) < 0x8000) continue;
      size_t i = a + 10; uint32_t fl;
      do { fl = be(glyf, i, 2); int c = (int)be(glyf, i + 2, 2); if (c < glyphs && keep.insert(c).second) todo.push_back(c); i += 4 + (fl & 1 ? 4 : 2) + (fl & 8 ? 2 : fl & 0x40 ? 4 : fl & 0x80 ? 8 : 0); } while (fl & 0x20 && i < b);
    }
    string g2, l2;
    for (int g = 0; g <= glyphs; g++) { putBe(l2, (uint32_t)g2.size(), 4); if (g < glyphs && keep.count(g)) { size_t a = off(g), b = off(g + 1); if (b > a && b <= glyf.size()) g2.append(glyf, a, b - a); while (g2.size() & 3) g2 += '\0'; } }
    if (g2.empty()) g2.assign(4, 0);
    string h2 = headT; h2[50] = 0; h2[51] = 1; for (int k = 8; k < 12; k++) h2[k] = 0;
    std::map<string, string> t{{"head", h2}, {"hhea", hhea}, {"maxp", maxp}, {"hmtx", hmtx}, {"loca", l2}, {"glyf", g2}};
    for (const char* n : {"cvt ", "fpgm", "prep"}) { string d = table(dc, n); if (!d.empty()) t[n] = d; }
    string o, body; int n = (int)t.size(), p2 = 1, lg = 0; while (p2 * 2 <= n) { p2 *= 2; lg++; }
    putBe(o, 0x10000, 4); putBe(o, n, 2); putBe(o, p2 * 16, 2); putBe(o, lg, 2); putBe(o, n * 16 - p2 * 16, 2);
    size_t at = 12 + 16 * n;
    for (auto& e : t) { string d = e.second; uint32_t len = (uint32_t)d.size(), sum = 0; while (d.size() & 3) d += '\0'; for (size_t i = 0; i < d.size(); i += 4) sum += be(d, i, 4); o += e.first; putBe(o, sum, 4); putBe(o, (uint32_t)(at + body.size()), 4); putBe(o, len, 4); body += d; }
    return o + body;
  }
};
struct PdfCanvas : Canvas {
  OutFile f; Font reg{false}, bold{true}; vector<uint64_t> xref; vector<int> pages; string cur; std::map<wstring, int> images; std::set<int> onPage; bool open = false;
  explicit PdfCanvas(const wstring& p) : f(p) { xref.resize(7); f.put("%PDF-1.5\n%\xE2\xE3\xCF\xD3\n"); }
  // Reserved objects: 1 catalog, 2 pages, 3 resources fonts regular, 4 bold, 5 info, 6 unused.
  int alloc() { xref.push_back(0); return (int)xref.size() - 1; }
  void obj(int n, const string& body) { xref[n] = f.pos; f.put(std::to_string(n) + " 0 obj\n" + body + "\nendobj\n"); }
  void stream(int n, const string& dict, const string& d) { obj(n, "<<" + dict + "/Length " + std::to_string(d.size()) + ">>stream\n" + d + "\nendstream"); }
  static string num(double v) { char b[32]; sprintf_s(b, "%.2f", v); return b; }
  static string rgb(COLORREF c) { return num(GetRValue(c) / 255.) + " " + num(GetGValue(c) / 255.) + " " + num(GetBValue(c) / 255.) + " rg "; }
  void endPage() {
    if (!open) return;
    int c = alloc(), p = alloc(); stream(c, "", cur);
    string x; for (int i : onPage) x += "/I" + std::to_string(i) + " " + std::to_string(i) + " 0 R";
    obj(p, "<</Type/Page/Parent 2 0 R/MediaBox[0 0 842 595]/Resources<</Font<</F1 3 0 R/F2 4 0 R>>/XObject<<" + x + ">>>>/Contents " + std::to_string(c) + " 0 R>>");
    pages.push_back(p); cur.clear(); onPage.clear();
  }
  void newPage() override { endPage(); open = true; }
  double width(const wstring& s, double size, bool b) override { Font& ft = b ? bold : reg; double w = 0; for (WORD g : ft.map(s)) w += ft.adv(g); return w * size / ft.em; }
  void text(double x, double y, const wstring& s0, double size, bool b, COLORREF c) override {
    Font& ft = b ? bold : reg; wstring s = nfc(s0); auto g = ft.map(s); string h; char t[8];
    for (size_t i = 0; i < g.size(); i++) { if (IS_LOW_SURROGATE(s[i])) continue; if (g[i]) ft.used.emplace(g[i], s.substr(i, 1)); sprintf_s(t, "%04X", g[i]); h += t; }
    cur += "BT " + rgb(c) + (b ? "/F2 " : "/F1 ") + num(size) + " Tf 1 0 0 1 " + num(x) + " " + num(PH - y - size * .905) + " Tm <" + h + "> Tj ET\n";
  }
  void fill(double x, double y, double w, double h, COLORREF c) override { cur += rgb(c) + num(x) + " " + num(PH - y - h) + " " + num(w) + " " + num(h) + " re f\n"; }
  void image(double x, double y, double w, double h, const wstring& path) override {
    int& id = images[path];
    if (!id) { int iw, ih, n; string d = reportJpeg(path, iw, ih, n); if (d.empty()) { id = -1; return; } id = alloc(); stream(id, "/Type/XObject/Subtype/Image/Width " + std::to_string(iw) + "/Height " + std::to_string(ih) + "/ColorSpace/" + (n == 1 ? "DeviceGray" : "DeviceRGB") + "/BitsPerComponent 8/Filter/DCTDecode", d); }
    if (id < 0) return;
    onPage.insert(id); cur += "q " + num(w) + " 0 0 " + num(h) + " " + num(x) + " " + num(PH - y - h) + " cm /I" + std::to_string(id) + " Do Q\n";
  }
  void fontObjects(int n, Font& ft) {
    int file = alloc(), desc = alloc(), cid = alloc(), uni = alloc(); auto r = [](int k) { return std::to_string(k) + " 0 R"; };
    string d = ft.subset(); stream(file, "/Length1 " + std::to_string(d.size()), d);
    auto k = [&](size_t i) { return std::to_string((int)(short)be(ft.headT, i, 2) * 1000 / ft.em); };
    obj(desc, "<</Type/FontDescriptor/FontName/" + ft.name + "/Flags 32/FontBBox[" + k(36) + " " + k(38) + " " + k(40) + " " + k(42) + "]/ItalicAngle 0/Ascent 905/Descent -212/CapHeight 716/StemV 80/FontFile2 " + r(file) + ">>");
    string w; for (auto& u : ft.used) w += std::to_string(u.first) + "[" + std::to_string(ft.adv(u.first) * 1000 / ft.em) + "]";
    obj(cid, "<</Type/Font/Subtype/CIDFontType2/BaseFont/" + ft.name + "/CIDSystemInfo<</Registry(Adobe)/Ordering(Identity)/Supplement 0>>/CIDToGIDMap/Identity/DW 600/W[" + w + "]/FontDescriptor " + r(desc) + ">>");
    string cm = "/CIDInit /ProcSet findresource begin 12 dict begin begincmap /CMapName /Yomi def /CMapType 2 def 1 begincodespacerange <0000> <FFFF> endcodespacerange\n"; size_t i = 0; char b[32];
    for (auto it = ft.used.begin(); it != ft.used.end();) { size_t c = std::min<size_t>(100, ft.used.size() - i); cm += std::to_string(c) + " beginbfchar\n"; for (size_t j = 0; j < c; j++, ++it, ++i) { sprintf_s(b, "<%04X> <%04X>\n", it->first, (unsigned)it->second[0]); cm += b; } cm += "endbfchar\n"; }
    stream(uni, "", cm + "endcmap end end");
    obj(n, "<</Type/Font/Subtype/Type0/BaseFont/" + ft.name + "/Encoding/Identity-H/DescendantFonts[" + r(cid) + "]/ToUnicode " + r(uni) + ">>");
  }
  void finish() {
    endPage(); fontObjects(3, reg); fontObjects(4, bold);
    string k; for (int p : pages) k += std::to_string(p) + " 0 R ";
    obj(1, "<</Type/Catalog/Pages 2 0 R/Lang(vi-VN)>>"); obj(2, "<</Type/Pages/Count " + std::to_string(pages.size()) + "/Kids[" + k + "]>>"); obj(5, "<</Producer(Yomi-Defect List App " + toUtf8(APP_VERSION) + ")>>"); obj(6, "null");
    uint64_t at = f.pos; string x = "xref\n0 " + std::to_string(xref.size()) + "\n0000000000 65535 f \n"; char b[32];
    for (size_t i = 1; i < xref.size(); i++) { sprintf_s(b, "%010llu 00000 n \n", (unsigned long long)xref[i]); x += b; }
    f.put(x + "trailer\n<</Size " + std::to_string(xref.size()) + "/Root 1 0 R/Info 5 0 R>>\nstartxref\n" + std::to_string(at) + "\n%%EOF\n"); f.done();
  }
};
struct PrintCanvas : Canvas {
  HDC dc; double kx, ky, ox, oy; bool open = false; bool failed = false;
  explicit PrintCanvas(HDC d) : dc(d) {
    double pw = GetDeviceCaps(dc, PHYSICALWIDTH), ph = GetDeviceCaps(dc, PHYSICALHEIGHT); if (pw <= 0 || ph <= 0) { pw = GetDeviceCaps(dc, HORZRES); ph = GetDeviceCaps(dc, VERTRES); }
    double dx = GetDeviceCaps(dc, LOGPIXELSX), dy = GetDeviceCaps(dc, LOGPIXELSY), k = std::min(pw / dx * 72 / PW, ph / dy * 72 / PH); kx = k * dx / 72; ky = k * dy / 72;
    ox = GetDeviceCaps(dc, PHYSICALOFFSETX); oy = GetDeviceCaps(dc, PHYSICALOFFSETY); SetBkMode(dc, TRANSPARENT);
  }
  HFONT font(double size, bool b) { return CreateFontW(-(int)std::lround(size * ky), 0, 0, 0, b ? FW_BOLD : FW_NORMAL, 0, 0, 0, DEFAULT_CHARSET, 0, 0, CLEARTYPE_QUALITY, 0, L"Arial"); }
  void newPage() override { if (open) EndPage(dc); open = true; if (StartPage(dc) <= 0) failed = true; SetBkMode(dc, TRANSPARENT); }
  double width(const wstring& s, double size, bool b) override { HFONT f = font(size, b); HGDIOBJ o = SelectObject(dc, f); SIZE z = {}; GetTextExtentPoint32W(dc, s.c_str(), (int)s.size(), &z); SelectObject(dc, o); DeleteObject(f); return z.cx / kx; }
  int X(double x) { return (int)std::lround(x * kx - ox); } int Y(double y) { return (int)std::lround(y * ky - oy); }
  void text(double x, double y, const wstring& s, double size, bool b, COLORREF c) override { HFONT f = font(size, b); HGDIOBJ o = SelectObject(dc, f); SetTextColor(dc, c); TextOutW(dc, X(x), Y(y), s.c_str(), (int)s.size()); SelectObject(dc, o); DeleteObject(f); }
  void fill(double x, double y, double w, double h, COLORREF c) override { RECT r{X(x), Y(y), std::max(X(x + w), X(x) + 1), std::max(Y(y + h), Y(y) + 1)}; HBRUSH b = CreateSolidBrush(c); FillRect(dc, &r, b); DeleteObject(b); }
  void image(double x, double y, double w, double h, const wstring& path) override {
    SIZE z; HBITMAP b = loadBitmap(path, 1600, 1600, z); if (!b) return;
    DIBSECTION d; GetObjectW(b, sizeof d, &d); BITMAPINFO bi = {}; bi.bmiHeader = d.dsBmih; bi.bmiHeader.biHeight = -z.cy;
    SetStretchBltMode(dc, HALFTONE); StretchDIBits(dc, X(x), Y(y), X(x + w) - X(x), Y(y + h) - Y(y), 0, 0, z.cx, z.cy, d.dsBm.bmBits, &bi, DIB_RGB_COLORS, SRCCOPY); DeleteObject(b);
  }
};
}  // namespace
void exportPdf(const Report& r, const Store& s, const wstring& path) { PdfCanvas c(path); layout(c, r, s); c.finish(); }
void printReport(const Report& r, const Store& s, HDC printer) {
  DOCINFOW di = {sizeof di}; di.lpszDocName = L"Danh sách lỗi – Defect List";
  if (StartDocW(printer, &di) <= 0) { if (GetLastError() == ERROR_CANCELLED) return; throw AppError(L"Không bắt đầu được lệnh in."); }
  PrintCanvas c(printer); layout(c, r, s);
  if (c.failed) { AbortDoc(printer); throw AppError(L"Máy in báo lỗi khi in."); }
  EndPage(printer); EndDoc(printer);
}
