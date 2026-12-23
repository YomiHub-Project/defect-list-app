// Yomi-Defect List App - core (data, storage, reports). No UI code here.
#pragma once
#ifndef NOMINMAX
#define NOMINMAX
#endif
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <cstdint>
#include <functional>
#include <map>
#include <memory>
#include <stdexcept>
#include <string>
#include <vector>

#ifndef APP_VERSION
#define APP_VERSION L"0.0.1"
#endif
#define APP_NAME L"Yomi-Defect List App"

using std::string;
using std::vector;
using std::wstring;

struct AppError : std::runtime_error {
  wstring msg;
  explicit AppError(const wstring& m) : std::runtime_error("AppError"), msg(m) {}
};

// ---- text helpers
wstring fromUtf8(const string& s);              // throws AppError on invalid UTF-8
string toUtf8(const wstring& s);
wstring nfc(const wstring& s);
wstring lower(const wstring& s);
wstring trim(const wstring& s);
wstring today();                                // YYYY-MM-DD, local time
wstring newId();
string base64(const string& bin);
bool unbase64(const char* p, size_t n, string& out);
string sha256Hex(const string& bin);
string sha256File(const wstring& path);
wstring safeName(const wstring& s, size_t maxLen);
string escHtml(const wstring& s);               // UTF-8, HTML/XML safe

// ---- files
bool fileExists(const wstring& p);
bool dirExists(const wstring& p);
void makeDirs(const wstring& p);
string readFile(const wstring& p);              // throws AppError
void writeFileFlush(const wstring& p, const string& data);
wstring joinPath(const wstring& a, const wstring& b);

// ---- JSON
struct Json {
  enum T { Null, Bool, Num, Str, Arr, Obj } t = Null;
  bool b = false;
  double n = 0;
  string s;
  vector<Json> a;
  vector<std::pair<string, Json>> o;
  const Json* get(const char* k) const;
};
Json parseJson(const string& text);             // throws AppError
string quoteJson(const string& utf8);

// ---- model (backup format version 1 of the web app)
struct Photo { wstring id, date, file; };
struct Item {
  wstring id; int number = 0;
  wstring text, status, contractor, note, reviewDate;
  vector<Photo> before, after;
};
struct Room { wstring id, name, date, draft; int next = 1; vector<Item> items; };
struct Project { wstring id, name; vector<Room> rooms; };
struct State {
  vector<Project> projects; wstring projectId, roomId;
  Project& project();
  Room& room();
};
extern const wchar_t* const kStatuses[4];
Room makeRoom(const wstring& name);
Project makeProject(const wstring& name);
State freshState();
wstring itemCode(int number);
int addLines(Room& r, const wstring& text);     // returns number of items added
void setStatus(Item& it, const wstring& status);
bool matches(const Item& it, const wstring& query, int filter); // 0 all, 1 no photo, 2..5 status
struct Stats { int total = 0, pictured = 0, handled = 0, passed = 0; };
Stats statsOf(const Room& r);

// ---- storage
enum class LoadResult { Ok, Fresh, Recovered, Corrupt, ReadOnly };
class Store {
 public:
  explicit Store(const wstring& dir);
  LoadResult load(State& st, wstring& detail);
  void save(const State& st);                   // atomic; throws AppError
  wstring dir() const { return dir_; }
  wstring photoPath(const Photo& p) const { return joinPath(photos_, p.file); }
  Photo addPhoto(const wstring& source);        // decode, rotate, shrink, store
  Photo addPhotoData(const wstring& id, const wstring& date, const string& bytes, const char* ext);
  void dropLater(const Photo& p) { dead_.push_back(p.file); }
  void dropLater(const Item& it);
  uint64_t photoBytes() const;
  bool readOnly = false;
 private:
  void purge();
  wstring dir_, photos_;
  vector<wstring> dead_;
};
string stateJson(const State& st);              // storage form
State parseState(const Json& j, bool storage, const std::function<Photo(const wstring&, const wstring&, const string&, const char*)>& sink);

// ---- backup
// Returns the number of photos left out because their file is gone.
int exportBackup(const State& st, const Store& store, const wstring& path);
State importBackup(Store& store, const wstring& path); // validates fully before writing photos

// ---- images (WIC)
struct ImageInfo { int w = 0, h = 0; };
bool imageInfo(const wstring& path, ImageInfo& out);
string shrinkToJpeg(const wstring& source, int maxSide, float quality); // throws AppError
HBITMAP loadBitmap(const wstring& path, int maxW, int maxH, SIZE& size); // 32bpp top-down, null on error

// ---- reports
struct ReportRoom { const Room* room; vector<const Item*> items; };
struct Report { wstring project; vector<ReportRoom> rooms; int count = 0; };
struct PhotoRef { const Photo* photo; string href; };
void exportHtml(const Report& r, const Store& s, const wstring& path);
void exportXlsx(const Report& r, const Store& s, const wstring& path);
void exportZip(const Report& r, const Store& s, const wstring& path);
void exportPdf(const Report& r, const Store& s, const wstring& path);
void printReport(const Report& r, const Store& s, HDC printer);

// ---- update
struct Asset { wstring name, url; };
struct Release { wstring version; vector<Asset> assets; };
bool parseVersion(const wstring& tag, int v[3]);
int compareVersion(const wstring& a, const wstring& b);
bool trustedAssetUrl(const wstring& url);
vector<Release> parseReleases(const string& json);           // only vX.Y.Z, not drafts, newest first
string expectedSha(const string& sums, const wstring& name); // lower-case hex or empty
string httpGet(const wstring& url, size_t limit, const std::function<bool(uint64_t, uint64_t)>& progress);

int runSelfTest(const wstring& dir);
