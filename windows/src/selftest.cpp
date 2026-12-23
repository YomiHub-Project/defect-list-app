// YomiDefectList.exe --selftest <empty folder>: tests of the core. Log: <folder>\selftest.txt. Exit code = number of failures.
#include "core.h"

static string gLog; static int gFail, gCount;
static void check(bool ok, const char* name) { gCount++; if (!ok) gFail++; gLog += string(ok ? "PASS " : "FAIL ") + name + "\r\n"; }
template <class F> static bool throwsErr(F f) { try { f(); } catch (const AppError&) { return true; } return false; }

// A small BMP that WIC can read; w x h, one colour per quadrant.
static string testBmp(int w, int h) {
  int st = (w * 3 + 3) & ~3; BITMAPFILEHEADER fh = {}; BITMAPINFOHEADER ih = {sizeof ih, w, h, 1, 24, BI_RGB};
  fh.bfType = 0x4D42; fh.bfOffBits = sizeof fh + sizeof ih; fh.bfSize = fh.bfOffBits + st * h;
  string s((const char*)&fh, sizeof fh); s.append((const char*)&ih, sizeof ih); string px(st * h, 0);
  for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { char* p = &px[y * st + x * 3]; p[0] = x < w / 2 ? 40 : (char)120; p[1] = y < h / 2 ? 60 : (char)110; p[2] = (char)90; }
  return s + px;
}
static string webBackup(const string& item, const string& next = "3") {
  return "{\"version\":1,\"projects\":[{\"id\":\"p1\",\"name\":\"Dự án A\",\"rooms\":[{\"id\":\"r1\",\"name\":\"Tầng 1\",\"date\":\"2026-12-23\",\"draft\":\"nháp\",\"next\":" + next + ",\"items\":[" + item + "]}]}],\"projectId\":\"p1\",\"roomId\":\"r1\"}";
}
static string webItem(const string& id, const string& photo, const string& status = "Chưa xử lý") {
  return "{\"id\":\"" + id + "\",\"number\":2,\"text\":\"Hở <b>len</b> & \\\"chân\\\" tường\",\"status\":\"" + status + "\",\"contractor\":\"Gia An\",\"note\":\"=1+1\\nDòng 2\",\"before\":[" + photo + "],\"after\":[],\"reviewDate\":\"\"}";
}

int runSelfTest(const wstring& dir) {
  makeDirs(dir);
  try {
    // text, base64, hash
    check(sha256Hex("abc") == "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", "sha256");
    string bin; for (int i = 0; i < 1000; i++) bin += (char)(i * 7);
    bool rt = true; for (size_t n = 0; n < 9; n++) { string o; rt = rt && unbase64(base64(bin.substr(0, n)).c_str(), base64(bin.substr(0, n)).size(), o) && o == bin.substr(0, n); }
    check(rt, "base64 round trip"); { string o; check(!unbase64("ab*d", 4, o) && !unbase64("a", 1, o), "base64 rejects bad input"); }
    check(lower(L"TẦNG Đ") == L"tầng đ", "Vietnamese lower case");
    check(escHtml(L"<b>&\"'") == "&lt;b&gt;&amp;&quot;&#39;", "HTML escape");
    // JSON
    Json j = parseJson("{\"a\":[1,-2.5e1,true,null,\"\\u1ea1\\ud83d\\ude00\\n\"]}");
    check(j.get("a")->a[1].n == -25 && j.get("a")->a[4].s == "ạ😀\n", "JSON parse");
    bool bad = true; for (const char* t : {"", "{", "[1,]", "{\"a\":1}x", "\"\x01\"", "01", "[\"\\x\"]", "nul"}) bad = bad && throwsErr([&] { parseJson(t); });
    check(bad, "JSON rejects bad input"); check(throwsErr([] { parseJson(string(5000, '[')); }), "JSON depth limit");
    // model
    Room r = makeRoom(L"x"); check(addLines(r, L"  A  \r\n\r\n \t\nB\n") == 2 && r.items[0].text == L"A" && r.items[1].number == 2, "add lines");
    r.items.pop_back(); addLines(r, L"C"); check(r.items.back().number == 3 && itemCode(3) == L"DF003", "codes are not reused");
    check(addLines(r, L" \n ") == 0, "empty input adds nothing");
    setStatus(r.items[0], kStatuses[1]); check(r.items[0].reviewDate.empty(), "review date not set for handled");
    setStatus(r.items[0], kStatuses[3]); check(r.items[0].reviewDate == today(), "review date set");
    r.items[0].contractor = L"Văn Lang"; check(matches(r.items[0], L" VĂN ", 0) && matches(r.items[0], L"df001", 5) && !matches(r.items[0], L"", 2) && matches(r.items[0], L"", 1), "search and filter");
    // storage
    Store s(joinPath(dir, L"data")); State st; wstring d; check(s.load(st, d) == LoadResult::Fresh && st.room().name == L"Khu vực chung", "first start");
    wstring bmp = joinPath(dir, L"big.bmp"); writeFileFlush(bmp, testBmp(2400, 1200));
    st.room().items = r.items; Photo ph = s.addPhoto(bmp); st.room().items[0].before.push_back(ph);
    ImageInfo inf; check(imageInfo(s.photoPath(ph), inf) && inf.w == 1600 && inf.h == 800, "photo limited to 1600 px");
    writeFileFlush(joinPath(dir, L"bad.jpg"), "not an image"); check(throwsErr([&] { s.addPhoto(joinPath(dir, L"bad.jpg")); }), "bad photo rejected");
    s.save(st); { Store s2(s.dir()); State b; check(s2.load(b, d) == LoadResult::Ok && stateJson(b) == stateJson(st), "save and load"); }
    check(stateJson(st).size() < 3000, "photos are stored outside state.json");
    st.room().items[0].note = L"mới"; s.save(st); wstring main = joinPath(s.dir(), L"state.json");
    writeFileFlush(main, "{\"version\":1,"); { Store s2(s.dir()); State b; check(s2.load(b, d) == LoadResult::Recovered && b.room().items.size() == 2 && fileExists(joinPath(s.dir(), d)), "damaged file kept, .bak used"); s2.save(b); check(fileExists(joinPath(s.dir(), d)), "damaged file never overwritten"); }
    DeleteFileW(main.c_str()); { Store s2(s.dir()); State b; auto lr = s2.load(b, d); check(lr == LoadResult::Fresh || lr == LoadResult::Recovered, "missing main file"); }
    s.save(st); s.save(st);
    HANDLE lock = CreateFileW(main.c_str(), GENERIC_READ, 0, nullptr, OPEN_EXISTING, 0, nullptr);
    { Store s2(s.dir()); State b; check(s2.load(b, d) == LoadResult::ReadOnly && s2.readOnly && throwsErr([&] { s2.save(b); }), "read failure => view only, no write"); }
    CloseHandle(lock); { Store s2(s.dir()); State b; check(s2.load(b, d) == LoadResult::Ok && b.room().items[0].note == L"mới", "data intact after read failure"); }
    s.dropLater(ph); check(fileExists(s.photoPath(ph)), "photo kept until saved");
    // backup
    wstring bk = joinPath(dir, L"backup.json"); exportBackup(st, s, bk);
    Store t(joinPath(dir, L"data2")); State in = importBackup(t, bk);
    check(in.room().items.size() == 2 && in.room().next == st.room().next && readFile(t.photoPath(in.room().items[0].before[0])) == readFile(s.photoPath(ph)), "backup round trip with photo");
    wstring bk2 = joinPath(dir, L"backup2.json"); exportBackup(in, t, bk2); check(readFile(bk) == readFile(bk2), "backup is byte-identical after round trip");
    string png = "{\"id\":\"f1\",\"data\":\"data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==\",\"date\":\"2026-12-23\"}";
    writeFileFlush(bk, webBackup(webItem("i1", png))); State web = importBackup(t, bk);
    check(web.room().draft == L"nháp" && web.room().items[0].note == L"=1+1\nDòng 2" && fileExists(t.photoPath(web.room().items[0].before[0])), "web backup imported");
    auto rejects = [&](const string& txt) { writeFileFlush(bk2, txt); return throwsErr([&] { importBackup(t, bk2); }); };
    uint64_t before = t.photoBytes();
    check(rejects(webBackup(webItem("p1", ""))), "duplicate id rejected"); check(rejects(webBackup(webItem("i1", "", "Xong"))), "unknown status rejected");
    check(rejects(webBackup("", "0")) && rejects(webBackup("", "1.5")), "bad next rejected"); check(rejects("{\"version\":2,\"projects\":[]}") && rejects("{\"version\":1,\"projects\":[]}"), "version and empty projects rejected");
    check(rejects(webBackup(webItem("i1", "{\"id\":\"f1\",\"data\":\"data:text/html;base64,AAAA\",\"date\":\"\"}"))) && rejects(webBackup(webItem("i1", "{\"id\":\"f1\",\"data\":\"https://x/y.png\",\"date\":\"\"}"))), "non-image data rejected");
    check(rejects(webBackup(webItem("i1", png) + "," + webItem("i2", png))), "duplicate photo id rejected"); check(t.photoBytes() == before, "rejected backup leaves no files");
    check(throwsErr([&] { parseState(parseJson("{\"version\":1,\"projects\":[{\"id\":\"p\",\"name\":\"\",\"rooms\":[{\"id\":\"r\",\"name\":\"\",\"date\":\"\",\"next\":1,\"items\":[{\"id\":\"i\",\"number\":1,\"text\":\"\",\"status\":\"Chưa xử lý\",\"contractor\":\"\",\"note\":\"\",\"reviewDate\":\"\",\"before\":[{\"id\":\"f\",\"date\":\"\",\"file\":\"..\\\\a.jpg\"}],\"after\":[]}]}]}]}"), true, nullptr); }), "photo path cannot leave the folder");
    // reports
    Room big = web.room(); for (int i = 0; i < 60; i++) { Item x = big.items[0]; x.id = newId(); x.number = big.next++; x.text = L"Lỗi số " + std::to_wstring(i) + L" – Nẹp WC chưa hoàn thiện, bong mép giấy dán tường"; if (i % 7 == 0) x.after = in.room().items[0].before; big.items.push_back(x); }
    for (int i = 0; i < 12; i++) big.items[1].before.push_back(in.room().items[0].before[0]);
    big.items[2].note = wstring(6000, L'W'); big.items[3].before[0].file = L"missing.jpg";
    Report rep; rep.project = L"Dự án <A> & B"; ReportRoom rr; rr.room = &big; for (auto& i : big.items) rr.items.push_back(&i); rep.rooms = {rr, rr}; rep.count = (int)rr.items.size() * 2;
    wstring h = joinPath(dir, L"r.html"), x = joinPath(dir, L"r.xlsx"), z = joinPath(dir, L"r.zip"), p = joinPath(dir, L"r.pdf");
    exportHtml(rep, t, h); exportXlsx(rep, t, x); exportZip(rep, t, z); exportPdf(rep, t, p);
    string html = readFile(h); check(html.find("&lt;b&gt;len&lt;/b&gt;") != string::npos && html.find("<b>len</b>") == string::npos && html.find("(thiếu ảnh)") != string::npos, "HTML report escaped, missing photo shown");
    check(readFile(x).substr(0, 4) == "PK\3\4" && readFile(z).substr(0, 4) == "PK\3\4", "xlsx and zip written"); string pdf = readFile(p); check(pdf.substr(0, 5) == "%PDF-" && pdf.substr(pdf.size() - 6) == "%%EOF\n" && pdf.size() < 6000000, "pdf written");
    // update rules
    check(compareVersion(L"0.0.10", L"0.0.9") > 0 && compareVersion(L"0.0.1", L"0.0.1") == 0, "version compare"); int v[3]; check(!parseVersion(L"xin-chao", v) && !parseVersion(L"v1.2", v) && !parseVersion(L"v1.2.3-beta", v) && parseVersion(L"v1.2.3", v), "version tags");
    const wstring ok = L"https://github.com/YomiHub-Project/defect-list-app/releases/download/v0.0.2/a.exe";
    check(trustedAssetUrl(ok) && !trustedAssetUrl(L"http" + ok.substr(5)) && !trustedAssetUrl(L"https://github.com/other/defect-list-app/releases/download/v1/a.exe") && !trustedAssetUrl(L"https://github.com/YomiHub-Project/defect-list-app/releases/download/../../../x/a.exe"), "download URL allow-list");
    auto rl = parseReleases("[{\"tag_name\":\"xin-chao\",\"assets\":[]},{\"tag_name\":\"v0.0.2\",\"draft\":false,\"assets\":[{\"name\":\"a.exe\",\"browser_download_url\":\"" + toUtf8(ok) + "\"},{\"name\":\"b.exe\",\"browser_download_url\":\"https://evil.example/b.exe\"}]},{\"tag_name\":\"v0.0.3\",\"draft\":true},{\"tag_name\":\"v0.0.10\",\"draft\":false,\"assets\":[]}]");
    check(rl.size() == 2 && rl[0].version == L"0.0.10" && rl[1].assets.size() == 1, "release list");
    string sum(64, 'A'); check(expectedSha(sum + "  a.exe\r\n" + string(64, 'b') + " *b.exe\n", L"a.exe") == string(64, 'a') && expectedSha(sum + "  xa.exe", L"a.exe").empty(), "checksum list");
  } catch (const AppError& e) { gFail++; gLog += "EXCEPTION " + toUtf8(e.msg) + "\r\n"; }
  catch (const std::exception& e) { gFail++; gLog += string("EXCEPTION ") + e.what() + "\r\n"; }
  gLog += std::to_string(gCount - gFail) + "/" + std::to_string(gCount) + " PASS\r\n";
  writeFileFlush(joinPath(dir, L"selftest.txt"), gLog);
  return gFail;
}
