// Update check: release list, version compare, trusted URLs, HTTPS download.
#include "core.h"
#include <winhttp.h>
#include <algorithm>

bool parseVersion(const wstring& tag, int v[3]) {
  size_t i = 0;
  if (tag.empty() || tag[0] != L'v') return false;
  for (int k = 0; k < 3; k++) {
    i++;                                          // skips 'v' or '.'
    size_t b = i; v[k] = 0;
    while (i < tag.size() && tag[i] >= L'0' && tag[i] <= L'9' && i - b < 6) v[k] = v[k] * 10 + (tag[i++] - L'0');
    if (i == b || (k < 2 ? i >= tag.size() || tag[i] != L'.' : i != tag.size())) return false;
  }
  return true;
}
int compareVersion(const wstring& a, const wstring& b) {
  int x[3], y[3];
  if (!parseVersion(L"v" + a, x) || !parseVersion(L"v" + b, y)) return 0;
  for (int k = 0; k < 3; k++) if (x[k] != y[k]) return x[k] < y[k] ? -1 : 1;
  return 0;
}
bool trustedAssetUrl(const wstring& url) {
  static const wstring base = L"https://github.com/YomiHub-Project/defect-list-app/releases/download/";
  return url.size() > base.size() && !url.compare(0, base.size(), base) && url.find(L"..") == wstring::npos && url.find_first_of(L"?#\\@% \"") == wstring::npos;
}
vector<Release> parseReleases(const string& text) {
  vector<Release> out; Json j = parseJson(text);
  if (j.t != Json::Arr) throw AppError(L"GitHub trả về dữ liệu không đúng định dạng.");
  for (auto& r : j.a) {
    const Json *tag = r.get("tag_name"), *draft = r.get("draft"), *assets = r.get("assets"); int v[3];
    if (!tag || tag->t != Json::Str || (draft && draft->b)) continue;
    wstring t = fromUtf8(tag->s); if (!parseVersion(t, v)) continue;
    Release rel; rel.version = t.substr(1);
    if (assets) for (auto& a : assets->a) {
      const Json *n = a.get("name"), *u = a.get("browser_download_url");
      if (n && u && n->t == Json::Str && u->t == Json::Str && trustedAssetUrl(fromUtf8(u->s))) rel.assets.push_back({fromUtf8(n->s), fromUtf8(u->s)});
    }
    out.push_back(rel);
  }
  std::stable_sort(out.begin(), out.end(), [](const Release& a, const Release& b) { return compareVersion(a.version, b.version) > 0; });
  return out;
}
string expectedSha(const string& sums, const wstring& name) {
  string want = toUtf8(name); size_t i = 0;
  while (i < sums.size()) {
    size_t e = sums.find('\n', i); if (e == string::npos) e = sums.size();
    string l = sums.substr(i, e - i); i = e + 1;
    while (!l.empty() && (l.back() == '\r' || l.back() == ' ')) l.pop_back();
    if (l.size() < 67 || l.find_first_not_of("0123456789abcdefABCDEF") != 64) continue;
    size_t n = l.find_first_not_of(" *", 64);
    if (n == string::npos || l.substr(n) != want) continue;
    string h = l.substr(0, 64); for (auto& c : h) c = (char)tolower(c); return h;
  }
  return "";
}
string httpGet(const wstring& url, size_t limit, const std::function<bool(uint64_t, uint64_t)>& progress) {
  struct H { HINTERNET h = nullptr; ~H() { if (h) WinHttpCloseHandle(h); } };
  auto fail = [](DWORD e) {
    if (e == ERROR_WINHTTP_SECURE_FAILURE || e == ERROR_WINHTTP_SECURE_CHANNEL_ERROR || e == ERROR_WINHTTP_CLIENT_AUTH_CERT_NEEDED)
      return AppError(L"Không tạo được kết nối bảo mật tới GitHub. Trên Windows 7, hãy cài bản cập nhật KB3140245 để dùng TLS 1.2, hoặc mở trang phát hành bằng trình duyệt.");
    return AppError(L"Không kết nối được tới GitHub. Hãy kiểm tra mạng rồi thử lại. Ứng dụng vẫn dùng bình thường khi không có mạng.\n(Mã lỗi " + std::to_wstring(e) + L")");
  };
  URL_COMPONENTS u = {sizeof u}; wchar_t host[256], path[2048];
  u.lpszHostName = host; u.dwHostNameLength = 256; u.lpszUrlPath = path; u.dwUrlPathLength = 2048;
  if (!WinHttpCrackUrl(url.c_str(), 0, 0, &u) || u.nScheme != INTERNET_SCHEME_HTTPS) throw AppError(L"Địa chỉ tải không hợp lệ.");
  H s, c, r;
  s.h = WinHttpOpen(L"YomiDefectList/" APP_VERSION, WINHTTP_ACCESS_TYPE_DEFAULT_PROXY, nullptr, nullptr, 0);
  if (!s.h) throw fail(GetLastError());
  WinHttpSetTimeouts(s.h, 10000, 15000, 30000, 30000);
  DWORD tls = 0x800 | 0x2000;                     // TLS 1.2 + 1.3; older Windows rejects 1.3
  if (!WinHttpSetOption(s.h, WINHTTP_OPTION_SECURE_PROTOCOLS, &tls, sizeof tls)) { tls = 0x800; WinHttpSetOption(s.h, WINHTTP_OPTION_SECURE_PROTOCOLS, &tls, sizeof tls); }
  c.h = WinHttpConnect(s.h, host, u.nPort, 0); if (!c.h) throw fail(GetLastError());
  r.h = WinHttpOpenRequest(c.h, L"GET", path, nullptr, WINHTTP_NO_REFERER, WINHTTP_DEFAULT_ACCEPT_TYPES, WINHTTP_FLAG_SECURE); if (!r.h) throw fail(GetLastError());
  if (!WinHttpSendRequest(r.h, WINHTTP_NO_ADDITIONAL_HEADERS, 0, nullptr, 0, 0, 0) || !WinHttpReceiveResponse(r.h, nullptr)) throw fail(GetLastError());
  DWORD code = 0, n = sizeof code; WinHttpQueryHeaders(r.h, WINHTTP_QUERY_STATUS_CODE | WINHTTP_QUERY_FLAG_NUMBER, nullptr, &code, &n, nullptr);
  if (code == 403 || code == 429) throw AppError(L"GitHub đang giới hạn số lần kiểm tra. Hãy thử lại sau ít phút.");
  if (code != 200) throw AppError(L"GitHub trả về mã " + std::to_wstring(code) + L".");
  DWORD len = 0; n = sizeof len; WinHttpQueryHeaders(r.h, WINHTTP_QUERY_CONTENT_LENGTH | WINHTTP_QUERY_FLAG_NUMBER, nullptr, &len, &n, nullptr);
  string out, buf(1 << 16, 0);
  for (;;) {
    DWORD got = 0; if (!WinHttpReadData(r.h, &buf[0], (DWORD)buf.size(), &got)) throw fail(GetLastError());
    if (!got) break;
    out.append(buf, 0, got); if (out.size() > limit) throw AppError(L"Tệp tải về lớn hơn giới hạn cho phép.");
    if (progress && !progress(out.size(), len)) throw AppError(L"Đã hủy tải.");
  }
  if (len && out.size() != len) throw AppError(L"Tải chưa xong do mất kết nối. Hãy thử lại.");
  return out;
}
