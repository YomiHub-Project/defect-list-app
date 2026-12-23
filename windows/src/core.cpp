// Text, files, JSON, model, storage, backup.
#include "core.h"
#include <objbase.h>
#include <bcrypt.h>
#include <algorithm>
#include <cmath>
#include <set>

// ---------------------------------------------------------------- text
wstring fromUtf8(const string& s) {
  if (s.empty()) return L"";
  int n = MultiByteToWideChar(CP_UTF8, MB_ERR_INVALID_CHARS, s.data(), (int)s.size(), nullptr, 0);
  if (n <= 0) throw AppError(L"Văn bản không phải UTF-8 hợp lệ.");
  wstring w(n, 0);
  MultiByteToWideChar(CP_UTF8, 0, s.data(), (int)s.size(), &w[0], n);
  return w;
}
string toUtf8(const wstring& s) {
  if (s.empty()) return "";
  int n = WideCharToMultiByte(CP_UTF8, 0, s.data(), (int)s.size(), nullptr, 0, nullptr, nullptr);
  string r(n, 0);
  WideCharToMultiByte(CP_UTF8, 0, s.data(), (int)s.size(), &r[0], n, nullptr, nullptr);
  return r;
}
wstring nfc(const wstring& s) {
  if (s.empty()) return s;
  int n = NormalizeString(NormalizationC, s.data(), (int)s.size(), nullptr, 0);
  if (n <= 0) return s;
  wstring r(n, 0);
  n = NormalizeString(NormalizationC, s.data(), (int)s.size(), &r[0], n);
  if (n <= 0) return s;
  r.resize(n);
  return r;
}
wstring lower(const wstring& s) {
  if (s.empty()) return s;
  wstring c = nfc(s), r(c.size(), 0);
  LCMapStringW(LOCALE_INVARIANT, LCMAP_LOWERCASE, c.data(), (int)c.size(), &r[0], (int)r.size());
  return r;
}
static bool isSpace(wchar_t c) {
  return c == L' ' || (c >= 9 && c <= 13) || c == 0xA0 || c == 0xFEFF || c == 0x3000 || (c >= 0x2000 && c <= 0x200A) || c == 0x2028 || c == 0x2029;
}
wstring trim(const wstring& s) {
  size_t a = 0, b = s.size();
  while (a < b && isSpace(s[a])) a++;
  while (b > a && isSpace(s[b - 1])) b--;
  return s.substr(a, b - a);
}
wstring today() {
  SYSTEMTIME t; GetLocalTime(&t);
  wchar_t b[16]; swprintf_s(b, L"%04d-%02d-%02d", t.wYear, t.wMonth, t.wDay);
  return b;
}
wstring newId() {
  GUID g; CoCreateGuid(&g);
  wchar_t b[40]; StringFromGUID2(g, b, 40);
  wstring s(b + 1, 36);
  for (auto& c : s) c = (wchar_t)towlower(c);
  return s;
}
string base64(const string& in) {
  static const char* T = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
  string o; o.reserve((in.size() + 2) / 3 * 4);
  size_t i = 0;
  auto at = [&](size_t k) { return (uint32_t)(unsigned char)in[k]; };
  for (; i + 2 < in.size(); i += 3) {
    uint32_t v = at(i) << 16 | at(i + 1) << 8 | at(i + 2);
    o += T[v >> 18]; o += T[v >> 12 & 63]; o += T[v >> 6 & 63]; o += T[v & 63];
  }
  if (i + 1 == in.size()) { uint32_t v = at(i) << 16; o += T[v >> 18]; o += T[v >> 12 & 63]; o += "=="; }
  else if (i + 2 == in.size()) { uint32_t v = at(i) << 16 | at(i + 1) << 8; o += T[v >> 18]; o += T[v >> 12 & 63]; o += T[v >> 6 & 63]; o += '='; }
  return o;
}
bool unbase64(const char* p, size_t n, string& out) {
  out.clear(); out.reserve(n / 4 * 3);
  uint32_t v = 0; int bits = 0; size_t i = 0, count = 0;
  for (; i < n && p[i] != '='; i++) {
    char c = p[i]; int d;
    if (c >= 'A' && c <= 'Z') d = c - 'A'; else if (c >= 'a' && c <= 'z') d = c - 'a' + 26;
    else if (c >= '0' && c <= '9') d = c - '0' + 52; else if (c == '+') d = 62; else if (c == '/') d = 63; else return false;
    v = v << 6 | d; bits += 6; count++;
    if (bits >= 8) { bits -= 8; out += (char)(v >> bits & 255); }
  }
  size_t pad = n - i;
  for (; i < n; i++) if (p[i] != '=') return false;
  return pad <= 2 && count % 4 != 1;
}
static string hashHex(const std::function<bool(string&)>& next) {
  BCRYPT_ALG_HANDLE alg = nullptr; BCRYPT_HASH_HANDLE h = nullptr;
  if (BCryptOpenAlgorithmProvider(&alg, BCRYPT_SHA256_ALGORITHM, nullptr, 0) < 0) throw AppError(L"Không dùng được SHA-256.");
  DWORD objLen = 0, got = 0;
  BCryptGetProperty(alg, BCRYPT_OBJECT_LENGTH, (PUCHAR)&objLen, sizeof objLen, &got, 0);
  vector<UCHAR> obj(objLen);
  bool ok = BCryptCreateHash(alg, &h, obj.data(), objLen, nullptr, 0, 0) >= 0;
  string chunk;
  while (ok && next(chunk)) ok = BCryptHashData(h, (PUCHAR)chunk.data(), (ULONG)chunk.size(), 0) >= 0;
  UCHAR d[32] = {};
  if (ok) ok = BCryptFinishHash(h, d, 32, 0) >= 0;
  if (h) BCryptDestroyHash(h);
  BCryptCloseAlgorithmProvider(alg, 0);
  if (!ok) throw AppError(L"Không tính được SHA-256.");
  string r; char b[3];
  for (UCHAR c : d) { sprintf_s(b, "%02x", c); r += b; }
  return r;
}
string sha256Hex(const string& bin) {
  bool done = false;
  return hashHex([&](string& c) { if (done) return false; done = true; c = bin; return true; });
}
wstring safeName(const wstring& s, size_t maxLen) {
  wstring r;
  for (wchar_t c : trim(s)) r += (c < 32 || wcschr(L"\\/:*?\"<>|[]'", c)) ? L'_' : c;
  if (r.size() > maxLen) { r.resize(maxLen); if (IS_HIGH_SURROGATE(r.back())) r.pop_back(); }
  while (!r.empty() && (r.back() == L'.' || r.back() == L' ')) r.pop_back();
  return r.empty() ? L"_" : r;
}
string escHtml(const wstring& s) {
  wstring r;
  for (size_t i = 0; i < s.size(); i++) {
    wchar_t c = s[i];
    if (c == L'&') r += L"&amp;"; else if (c == L'<') r += L"&lt;"; else if (c == L'>') r += L"&gt;";
    else if (c == L'"') r += L"&quot;"; else if (c == L'\'') r += L"&#39;";
    else if ((c < 32 && c != 9 && c != 10 && c != 13) || c >= 0xFFFE) continue;       // not allowed in XML
    else if (IS_HIGH_SURROGATE(c) && !(i + 1 < s.size() && IS_LOW_SURROGATE(s[i + 1]))) r += (wchar_t)0xFFFD;
    else if (IS_LOW_SURROGATE(c) && !(i > 0 && IS_HIGH_SURROGATE(s[i - 1]))) r += (wchar_t)0xFFFD;
    else r += c;
  }
  return toUtf8(r);
}

// ---------------------------------------------------------------- files
bool fileExists(const wstring& p) { DWORD a = GetFileAttributesW(p.c_str()); return a != INVALID_FILE_ATTRIBUTES && !(a & FILE_ATTRIBUTE_DIRECTORY); }
bool dirExists(const wstring& p) { DWORD a = GetFileAttributesW(p.c_str()); return a != INVALID_FILE_ATTRIBUTES && (a & FILE_ATTRIBUTE_DIRECTORY); }
wstring joinPath(const wstring& a, const wstring& b) { return a.empty() || a.back() == L'\\' ? a + b : a + L"\\" + b; }
void makeDirs(const wstring& p) {
  if (p.empty() || dirExists(p)) return;
  size_t i = p.find_last_of(L"\\/");
  if (i != wstring::npos && i > 2) makeDirs(p.substr(0, i));
  CreateDirectoryW(p.c_str(), nullptr);
}
static AppError ioError(const wchar_t* what, const wstring& p, DWORD e) {
  return AppError(wstring(what) + L"\n" + p + L"\n(Mã lỗi Windows " + std::to_wstring(e) + L")");
}
string readFile(const wstring& p) {
  HANDLE h = CreateFileW(p.c_str(), GENERIC_READ, FILE_SHARE_READ, nullptr, OPEN_EXISTING, FILE_FLAG_SEQUENTIAL_SCAN, nullptr);
  if (h == INVALID_HANDLE_VALUE) throw ioError(L"Không mở được tệp:", p, GetLastError());
  LARGE_INTEGER sz; GetFileSizeEx(h, &sz);
  if (sz.QuadPart > 1500000000LL) { CloseHandle(h); throw AppError(L"Tệp quá lớn."); }
  string s;
  try { s.resize((size_t)sz.QuadPart); } catch (...) { CloseHandle(h); throw AppError(L"Không đủ bộ nhớ để đọc tệp."); }
  size_t pos = 0;
  while (pos < s.size()) {
    DWORD got = 0;
    if (!ReadFile(h, &s[pos], (DWORD)std::min<size_t>(s.size() - pos, 1 << 24), &got, nullptr) || !got) {
      DWORD e = GetLastError(); CloseHandle(h); throw ioError(L"Đọc tệp thất bại:", p, e);
    }
    pos += got;
  }
  CloseHandle(h);
  return s;
}
string sha256File(const wstring& path) {
  HANDLE h = CreateFileW(path.c_str(), GENERIC_READ, FILE_SHARE_READ, nullptr, OPEN_EXISTING, FILE_FLAG_SEQUENTIAL_SCAN, nullptr);
  if (h == INVALID_HANDLE_VALUE) throw ioError(L"Không mở được tệp:", path, GetLastError());
  struct Guard { HANDLE h; ~Guard() { CloseHandle(h); } } g{h};
  return hashHex([&](string& c) {
    c.resize(1 << 20); DWORD got = 0;
    if (!ReadFile(h, &c[0], (DWORD)c.size(), &got, nullptr)) throw ioError(L"Đọc tệp thất bại:", path, GetLastError());
    c.resize(got); return got > 0;
  });
}
void writeFileFlush(const wstring& p, const string& d) {
  HANDLE h = CreateFileW(p.c_str(), GENERIC_WRITE, 0, nullptr, CREATE_ALWAYS, FILE_ATTRIBUTE_NORMAL, nullptr);
  if (h == INVALID_HANDLE_VALUE) throw ioError(L"Không ghi được tệp:", p, GetLastError());
  size_t pos = 0; bool ok = true; DWORD e = 0;
  while (ok && pos < d.size()) {
    DWORD put = 0;
    ok = WriteFile(h, d.data() + pos, (DWORD)std::min<size_t>(d.size() - pos, 1 << 24), &put, nullptr) && put;
    if (!ok) e = GetLastError();
    pos += put;
  }
  if (ok && !FlushFileBuffers(h)) { ok = false; e = GetLastError(); }
  CloseHandle(h);
  if (!ok) { DeleteFileW(p.c_str()); throw ioError(L"Ghi tệp thất bại:", p, e); }
}

// ---------------------------------------------------------------- JSON
const Json* Json::get(const char* k) const {
  if (t == Obj) for (auto it = o.rbegin(); it != o.rend(); ++it) if (it->first == k) return &it->second;
  return nullptr;
}
namespace {
struct Parser {
  const string& s; size_t i = 0;
  [[noreturn]] void bad() { throw AppError(L"Tệp JSON không hợp lệ."); }
  void ws() { while (i < s.size() && (s[i] == ' ' || s[i] == '\t' || s[i] == '\n' || s[i] == '\r')) i++; }
  unsigned hex4() {
    if (i + 4 > s.size()) bad();
    unsigned v = 0;
    for (int k = 0; k < 4; k++) {
      char c = s[i++];
      v = v << 4 | (c >= '0' && c <= '9' ? c - '0' : c >= 'a' && c <= 'f' ? c - 'a' + 10 : c >= 'A' && c <= 'F' ? c - 'A' + 10 : (bad(), 0));
    }
    return v;
  }
  void put(string& o, unsigned c) {
    if (c < 0x80) o += (char)c;
    else if (c < 0x800) { o += (char)(0xC0 | c >> 6); o += (char)(0x80 | (c & 63)); }
    else if (c < 0x10000) { o += (char)(0xE0 | c >> 12); o += (char)(0x80 | (c >> 6 & 63)); o += (char)(0x80 | (c & 63)); }
    else { o += (char)(0xF0 | c >> 18); o += (char)(0x80 | (c >> 12 & 63)); o += (char)(0x80 | (c >> 6 & 63)); o += (char)(0x80 | (c & 63)); }
  }
  string str() {
    if (i >= s.size() || s[i] != '"') bad();
    i++; string o;
    for (;;) {
      size_t j = i;
      while (j < s.size() && s[j] != '"' && s[j] != '\\' && (unsigned char)s[j] >= 32) j++;
      o.append(s, i, j - i); i = j;
      if (i >= s.size() || (unsigned char)s[i] < 32) bad();
      if (s[i++] == '"') return o;
      if (i >= s.size()) bad();
      char c = s[i++];
      switch (c) {
        case '"': case '\\': case '/': o += c; break;
        case 'b': o += '\b'; break; case 'f': o += '\f'; break; case 'n': o += '\n'; break;
        case 'r': o += '\r'; break; case 't': o += '\t'; break;
        case 'u': {
          unsigned v = hex4();
          if (v >= 0xD800 && v < 0xDC00) {
            unsigned w = 0; size_t keep = i;
            if (i + 1 < s.size() && s[i] == '\\' && s[i + 1] == 'u') { i += 2; w = hex4(); }
            if (w >= 0xDC00 && w < 0xE000) v = 0x10000 + ((v - 0xD800) << 10) + (w - 0xDC00); else { i = keep; v = 0xFFFD; }
          } else if (v >= 0xDC00 && v < 0xE000) v = 0xFFFD;
          put(o, v); break;
        }
        default: bad();
      }
    }
  }
  Json val(int depth) {
    if (depth > 64) bad();
    ws(); if (i >= s.size()) bad();
    Json j; char c = s[i];
    if (c == '{') {
      j.t = Json::Obj; i++; ws();
      if (i < s.size() && s[i] == '}') { i++; return j; }
      for (;;) {
        ws(); string k = str(); ws();
        if (i >= s.size() || s[i++] != ':') bad();
        j.o.emplace_back(std::move(k), val(depth + 1)); ws();
        if (i >= s.size()) bad();
        char d = s[i++]; if (d == '}') return j; if (d != ',') bad();
      }
    }
    if (c == '[') {
      j.t = Json::Arr; i++; ws();
      if (i < s.size() && s[i] == ']') { i++; return j; }
      for (;;) {
        j.a.push_back(val(depth + 1)); ws();
        if (i >= s.size()) bad();
        char d = s[i++]; if (d == ']') return j; if (d != ',') bad();
      }
    }
    if (c == '"') { j.t = Json::Str; j.s = str(); return j; }
    if (!s.compare(i, 4, "true")) { i += 4; j.t = Json::Bool; j.b = true; return j; }
    if (!s.compare(i, 5, "false")) { i += 5; j.t = Json::Bool; return j; }
    if (!s.compare(i, 4, "null")) { i += 4; return j; }
    size_t st = i;
    auto digits = [&] { size_t b = i; while (i < s.size() && s[i] >= '0' && s[i] <= '9') i++; if (i == b) bad(); };
    if (s[i] == '-') i++;
    if (i < s.size() && s[i] == '0') i++; else digits();
    if (i < s.size() && s[i] == '.') { i++; digits(); }
    if (i < s.size() && (s[i] == 'e' || s[i] == 'E')) { i++; if (i < s.size() && (s[i] == '+' || s[i] == '-')) i++; digits(); }
    j.t = Json::Num; j.n = strtod(s.substr(st, i - st).c_str(), nullptr);
    return j;
  }
};
}  // namespace
Json parseJson(const string& text) {
  Parser p{text};
  if (!text.compare(0, 3, "\xEF\xBB\xBF")) p.i = 3;
  Json j = p.val(0); p.ws();
  if (p.i != text.size()) p.bad();
  return j;
}
string quoteJson(const string& u) {
  string o = "\"";
  for (char c : u) {
    if (c == '"' || c == '\\') { o += '\\'; o += c; }
    else if (c == '\n') o += "\\n"; else if (c == '\r') o += "\\r"; else if (c == '\t') o += "\\t";
    else if ((unsigned char)c < 32) { char b[8]; sprintf_s(b, "\\u%04x", c); o += b; }
    else o += c;
  }
  return o + "\"";
}

// ---------------------------------------------------------------- model
const wchar_t* const kStatuses[4] = {L"Chưa xử lý", L"Đã xử lý", L"Tái kiểm đạt", L"Tái kiểm chưa đạt"};
Project& State::project() { for (auto& p : projects) if (p.id == projectId) return p; return projects.at(0); }
Room& State::room() { auto& p = project(); for (auto& r : p.rooms) if (r.id == roomId) return r; return p.rooms.at(0); }
Room makeRoom(const wstring& name) { Room r; r.id = newId(); r.name = name; r.date = today(); return r; }
Project makeProject(const wstring& name) { Project p; p.id = newId(); p.name = name; p.rooms.push_back(makeRoom(L"Khu vực chung")); return p; }
State freshState() { State s; s.projects.push_back(makeProject(L"Dự án mẫu")); s.projectId = s.projects[0].id; s.roomId = s.projects[0].rooms[0].id; return s; }
wstring itemCode(int n) { wchar_t b[24]; swprintf_s(b, L"DF%03d", n); return b; }
int addLines(Room& r, const wstring& text) {
  int n = 0; size_t i = 0;
  while (i <= text.size()) {
    size_t j = text.find_first_of(L"\r\n", i);
    if (j == wstring::npos) j = text.size();
    wstring line = trim(text.substr(i, j - i));
    if (!line.empty()) { Item it; it.id = newId(); it.number = r.next++; it.text = line; it.status = kStatuses[0]; r.items.push_back(it); n++; }
    i = j + 1;
  }
  return n;
}
void setStatus(Item& it, const wstring& s) { it.status = s; if (s == kStatuses[2] || s == kStatuses[3]) it.reviewDate = today(); }
bool matches(const Item& it, const wstring& query, int filter) {
  if (filter == 1 && (!it.before.empty() || !it.after.empty())) return false;
  if (filter >= 2 && filter <= 5 && it.status != kStatuses[filter - 2]) return false;
  wstring q = lower(trim(query));
  return q.empty() || lower(it.text + L" " + it.contractor + L" " + it.note + L" " + itemCode(it.number)).find(q) != wstring::npos;
}
Stats statsOf(const Room& r) {
  Stats s; s.total = (int)r.items.size();
  for (auto& i : r.items) {
    if (!i.before.empty() || !i.after.empty()) s.pictured++;
    if (i.status == kStatuses[1]) s.handled++;
    if (i.status == kStatuses[2]) s.passed++;
  }
  return s;
}

// ---------------------------------------------------------------- state <-> JSON
static string q(const wstring& s) { return quoteJson(toUtf8(s)); }
using PhotoOut = std::function<void(const Photo&)>;
static void writeState(const State& st, const std::function<void(const string&)>& out, const PhotoOut& photo) {
  auto photos = [&](const vector<Photo>& v) { out("["); bool f = true; for (auto& p : v) { if (!f) out(","); f = false; photo(p); } out("]"); };
  out("{\"version\":1,\"projects\":[");
  for (size_t a = 0; a < st.projects.size(); a++) {
    auto& p = st.projects[a];
    out((a ? ",{\"id\":" : "{\"id\":") + q(p.id) + ",\"name\":" + q(p.name) + ",\"rooms\":[");
    for (size_t b = 0; b < p.rooms.size(); b++) {
      auto& r = p.rooms[b];
      out((b ? ",{\"id\":" : "{\"id\":") + q(r.id) + ",\"name\":" + q(r.name) + ",\"date\":" + q(r.date) + ",\"draft\":" + q(r.draft) + ",\"next\":" + std::to_string(r.next) + ",\"items\":[");
      for (size_t c = 0; c < r.items.size(); c++) {
        auto& i = r.items[c];
        out((c ? ",{\"id\":" : "{\"id\":") + q(i.id) + ",\"number\":" + std::to_string(i.number) + ",\"text\":" + q(i.text) + ",\"status\":" + q(i.status) + ",\"contractor\":" + q(i.contractor) + ",\"note\":" + q(i.note) + ",\"before\":");
        photos(i.before); out(",\"after\":"); photos(i.after);
        out(",\"reviewDate\":" + q(i.reviewDate) + "}");
      }
      out("]}");
    }
    out("]}");
  }
  out("],\"projectId\":" + q(st.projectId) + ",\"roomId\":" + q(st.roomId) + "}");
}
string stateJson(const State& st) {
  string s;
  writeState(st, [&](const string& x) { s += x; }, [&](const Photo& p) { s += "{\"id\":" + q(p.id) + ",\"date\":" + q(p.date) + ",\"file\":" + q(p.file) + "}"; });
  return s;
}
static bool safeFile(const wstring& f) {
  if (f.empty() || f.size() > 100 || f[0] == L'.' || f.find(L"..") != wstring::npos) return false;
  for (wchar_t c : f) if (!((c >= L'a' && c <= L'z') || (c >= L'A' && c <= L'Z') || (c >= L'0' && c <= L'9') || c == L'.' || c == L'-' || c == L'_')) return false;
  return true;
}
State parseState(const Json& d, bool storage, const std::function<Photo(const wstring&, const wstring&, const string&, const char*)>& sink) {
  auto bad = [] { return AppError(L"Dữ liệu không đúng định dạng của Yomi-Defect List App."); };
  std::set<wstring> ids;
  auto need = [&](const Json& o, const char* k, Json::T t) -> const Json& { const Json* v = o.get(k); if (!v || v->t != t) throw bad(); return *v; };
  auto str = [&](const Json& o, const char* k) { return fromUtf8(need(o, k, Json::Str).s); };
  auto ident = [&](const Json& o) { wstring s = str(o, "id"); if (s.empty() || !ids.insert(s).second) throw bad(); return s; };
  auto integer = [&](const Json& o, const char* k) { double n = need(o, k, Json::Num).n; if (n != std::floor(n) || std::fabs(n) > 2000000000) throw bad(); return (int)n; };
  auto photos = [&](const Json& o, const char* k) {
    vector<Photo> v;
    for (auto& e : need(o, k, Json::Arr).a) {
      wstring id = ident(e), date = str(e, "date");
      if (storage) {
        Photo p{id, date, str(e, "file")};
        if (!safeFile(p.file)) throw bad();
        v.push_back(p);
      } else {
        const string& s = need(e, "data", Json::Str).s;
        static const struct { const char* head; const char* ext; } kinds[] = {{"data:image/jpeg;base64,", ".jpg"}, {"data:image/png;base64,", ".png"}, {"data:image/webp;base64,", ".webp"}};
        bool ok = false;
        for (auto& kd : kinds) {
          size_t n = strlen(kd.head);
          if (s.compare(0, n, kd.head)) continue;
          string bin;
          if (!unbase64(s.data() + n, s.size() - n, bin) || bin.empty()) throw bad();
          v.push_back(sink(id, date, bin, kd.ext)); ok = true; break;
        }
        if (!ok) throw bad();
      }
    }
    return v;
  };
  const Json* ver = d.get("version");
  if (!ver || ver->t != Json::Num || ver->n != 1) throw bad();
  State st;
  for (auto& jp : need(d, "projects", Json::Arr).a) {
    Project p; p.id = ident(jp); p.name = str(jp, "name");
    for (auto& jr : need(jp, "rooms", Json::Arr).a) {
      Room r; r.id = ident(jr); r.name = str(jr, "name"); r.date = str(jr, "date");
      if (const Json* dr = jr.get("draft")) if (dr->t == Json::Str) r.draft = fromUtf8(dr->s);
      r.next = integer(jr, "next"); if (r.next < 1) throw bad();
      for (auto& ji : need(jr, "items", Json::Arr).a) {
        Item i; i.id = ident(ji); i.number = integer(ji, "number"); i.text = str(ji, "text"); i.status = str(ji, "status");
        if (std::none_of(kStatuses, kStatuses + 4, [&](const wchar_t* s) { return i.status == s; })) throw bad();
        i.contractor = str(ji, "contractor"); i.note = str(ji, "note"); i.reviewDate = str(ji, "reviewDate");
        i.before = photos(ji, "before"); i.after = photos(ji, "after");
        r.items.push_back(std::move(i));
      }
      p.rooms.push_back(std::move(r));
    }
    if (p.rooms.empty()) throw bad();
    st.projects.push_back(std::move(p));
  }
  if (st.projects.empty()) throw bad();
  if (const Json* v = d.get("projectId")) if (v->t == Json::Str) st.projectId = fromUtf8(v->s);
  if (const Json* v = d.get("roomId")) if (v->t == Json::Str) st.roomId = fromUtf8(v->s);
  st.projectId = st.project().id; st.roomId = st.room().id;
  return st;
}

// ---------------------------------------------------------------- store
Store::Store(const wstring& dir) : dir_(dir), photos_(joinPath(dir, L"photos")) { makeDirs(photos_); }
LoadResult Store::load(State& st, wstring& detail) {
  wstring main = joinPath(dir_, L"state.json"), bak = main + L".bak";
  auto stat = [](const wstring& p) {            // 0 missing, 1 present, 2 cannot tell
    if (GetFileAttributesW(p.c_str()) != INVALID_FILE_ATTRIBUTES) return 1;
    DWORD e = GetLastError(); return e == ERROR_FILE_NOT_FOUND ? 0 : 2;
  };
  int m = stat(main), b = stat(bak);
  if (m == 2 || (m == 0 && b == 2)) { readOnly = true; st = freshState(); detail = L"Không truy cập được thư mục dữ liệu:\n" + dir_; return LoadResult::ReadOnly; }
  if (m == 0 && b == 0) { st = freshState(); return LoadResult::Fresh; }
  auto attempt = [&](const wstring& p) {
    string text;
    try { text = readFile(p); } catch (const AppError& e) { readOnly = true; detail = e.msg; throw; }
    st = parseState(parseJson(text), true, nullptr);
  };
  if (m == 1) {
    try { attempt(main); return LoadResult::Ok; }
    catch (const AppError&) { if (readOnly) { st = freshState(); return LoadResult::ReadOnly; } }
    SYSTEMTIME t; GetLocalTime(&t);
    wchar_t n[64]; swprintf_s(n, L"state.corrupt-%04d%02d%02d-%02d%02d%02d.json", t.wYear, t.wMonth, t.wDay, t.wHour, t.wMinute, t.wSecond);
    if (!MoveFileExW(main.c_str(), joinPath(dir_, n).c_str(), 0)) { readOnly = true; detail = L"Tệp dữ liệu hỏng và không đổi tên được để giữ lại."; st = freshState(); return LoadResult::ReadOnly; }
    detail = n;
  }
  if (b == 1) {
    try { attempt(bak); return LoadResult::Recovered; }
    catch (const AppError&) { if (readOnly) { st = freshState(); return LoadResult::ReadOnly; } }
    // Keep the damaged .bak too: the next save would replace it.
    CopyFileW(bak.c_str(), joinPath(dir_, L"state.corrupt-bak.json").c_str(), TRUE);
  }
  st = freshState();
  return LoadResult::Corrupt;
}
// Antivirus, sync and backup tools can hold a file for a moment.
static bool moveRetry(const wstring& from, const wstring& to, DWORD flags) {
  for (int k = 0; !MoveFileExW(from.c_str(), to.c_str(), flags); k++) { DWORD e = GetLastError(); if (k == 9 || (e != ERROR_ACCESS_DENIED && e != ERROR_SHARING_VIOLATION)) { SetLastError(e); return false; } Sleep(40); }
  return true;
}
void Store::save(const State& st) {
  if (readOnly) throw AppError(L"Đang ở chế độ chỉ xem, không ghi dữ liệu.");
  wstring main = joinPath(dir_, L"state.json"), tmp = main + L".tmp", bak = main + L".bak";
  writeFileFlush(tmp, stateJson(st));
  bool ok;
  if (fileExists(main)) {
    ok = moveRetry(main, bak, MOVEFILE_REPLACE_EXISTING | MOVEFILE_WRITE_THROUGH);
    if (ok && !moveRetry(tmp, main, MOVEFILE_WRITE_THROUGH)) { DWORD e = GetLastError(); moveRetry(bak, main, 0); SetLastError(e); ok = false; }
  } else ok = moveRetry(tmp, main, MOVEFILE_WRITE_THROUGH);
  if (!ok) throw ioError(L"Không thay được tệp dữ liệu:", main, GetLastError());
  purge();
}
void Store::purge() { for (auto& f : dead_) if (safeFile(f)) DeleteFileW(joinPath(photos_, f).c_str()); dead_.clear(); }
void Store::dropLater(const Item& it) { for (auto& p : it.before) dropLater(p); for (auto& p : it.after) dropLater(p); }
Photo Store::addPhotoData(const wstring& id, const wstring& date, const string& bytes, const char* ext) {
  Photo p{id, date, newId() + fromUtf8(ext)};
  writeFileFlush(joinPath(photos_, p.file), bytes);
  return p;
}
Photo Store::addPhoto(const wstring& source) { return addPhotoData(newId(), today(), shrinkToJpeg(source, 1600, 0.82f), ".jpg"); }
uint64_t Store::photoBytes() const {
  uint64_t n = 0; WIN32_FIND_DATAW f;
  HANDLE h = FindFirstFileW(joinPath(photos_, L"*").c_str(), &f);
  if (h == INVALID_HANDLE_VALUE) return 0;
  do if (!(f.dwFileAttributes & FILE_ATTRIBUTE_DIRECTORY)) n += (uint64_t)f.nFileSizeHigh << 32 | f.nFileSizeLow; while (FindNextFileW(h, &f));
  FindClose(h);
  return n;
}

// ---------------------------------------------------------------- backup
int exportBackup(const State& all, const Store& store, const wstring& path) {
  State st = all; int missing = 0;
  for (auto& p : st.projects) for (auto& r : p.rooms) for (auto& i : r.items) for (auto* v : {&i.before, &i.after})
    for (size_t k = v->size(); k-- > 0;) if (!fileExists(store.photoPath((*v)[k]))) { v->erase(v->begin() + k); missing++; }
  wstring tmp = path + L".tmp";
  HANDLE h = CreateFileW(tmp.c_str(), GENERIC_WRITE, 0, nullptr, CREATE_ALWAYS, 0, nullptr);
  if (h == INVALID_HANDLE_VALUE) throw ioError(L"Không ghi được tệp:", tmp, GetLastError());
  string buf;
  auto flush = [&] { DWORD put = 0; if (!buf.empty() && (!WriteFile(h, buf.data(), (DWORD)buf.size(), &put, nullptr) || put != buf.size())) throw ioError(L"Ghi tệp thất bại:", tmp, GetLastError()); buf.clear(); };
  try {
    writeState(st, [&](const string& s) { buf += s; if (buf.size() > (1 << 20)) flush(); }, [&](const Photo& p) {
      wstring ext = p.file.substr(p.file.find_last_of(L'.') + 1);
      string mime = ext == L"png" ? "png" : ext == L"webp" ? "webp" : "jpeg";
      buf += "{\"id\":" + q(p.id) + ",\"data\":\"data:image/" + mime + ";base64," + base64(readFile(store.photoPath(p))) + "\",\"date\":" + q(p.date) + "}";
    });
    flush();
    if (!FlushFileBuffers(h)) throw ioError(L"Ghi tệp thất bại:", tmp, GetLastError());
  } catch (...) { CloseHandle(h); DeleteFileW(tmp.c_str()); throw; }
  CloseHandle(h);
  if (!MoveFileExW(tmp.c_str(), path.c_str(), MOVEFILE_REPLACE_EXISTING)) { DWORD e = GetLastError(); DeleteFileW(tmp.c_str()); throw ioError(L"Không ghi được tệp:", path, e); }
  return missing;
}
State importBackup(Store& store, const wstring& path) {
  Json j; { string text = readFile(path); j = parseJson(text); }
  // First pass validates everything without touching the disk.
  parseState(j, false, [](const wstring& id, const wstring& date, const string&, const char*) { return Photo{id, date, L"x"}; });
  vector<Photo> made;
  try {
    return parseState(j, false, [&](const wstring& id, const wstring& date, const string& b, const char* ext) { made.push_back(store.addPhotoData(id, date, b, ext)); return made.back(); });
  } catch (...) { for (auto& p : made) DeleteFileW(store.photoPath(p).c_str()); throw; }
}
