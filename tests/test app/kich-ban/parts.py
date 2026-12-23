from probe import *
import threading
def launch(d): d.sh(f"am force-stop {PKG}"); d.sh(f"am start -n {PKG}/.ui.MainActivity",20); time.sleep(1.8)
def top(d):
    for _ in range(4): d.swipe(False)
def step(d,k=.28):
    w,h=map(int,re.findall(r"(\d+)x(\d+)",d.sh("wm size"))[-1]); y=int(h*(.5+k/2)); d.sh(f"input swipe {w//2} {y} {w//2} {int(y-h*k)} 300"); time.sleep(.7)
def seek(d,t,exact=False,cls=None,n=16,home=True):
    """Cuộn tới khi thấy phần tử nằm gọn trong màn hình."""
    h=int(re.findall(r"x(\d+)",d.sh("wm size"))[-1])
    if home: top(d); time.sleep(.6)
    for _ in range(n):
        for e in d.dump():
            if cls and cls not in e.get("class"): continue
            v=[e.get("text") or "",e.get("content-desc") or ""]
            if any((x.lower()==t.lower() if exact else t.lower() in x.lower()) for x in v):
                b=list(map(int,re.findall(r"\d+",e.get("bounds"))))
                if b[3]<h*.985 and b[1]>h*.12: return e
        step(d)
def hit(d,t,exact=False,cls=None,home=True,wait=.8):
    if home and t in ("Khôi phục JSON","Sao lưu JSON","In PDF","ZIP","HTML","Excel (.xlsx)","Xuất PDF","Khu vực đang chọn"):   # nằm cuối trang chính
        w,h=map(int,re.findall(r"(\d+)x(\d+)",d.sh("wm size"))[-1])
        for _ in range(6): d.sh(f"input swipe {w//2} {int(h*.8)} {w//2} {int(h*.2)} 90")
        time.sleep(1.2); home=False
        if d.find(t,exact,cls=cls) is None: d.swipe(False)
    e=seek(d,t,exact,cls,home=home)
    if e is None: return False
    for _ in range(4):   # chờ danh sách ngừng trôi
        time.sleep(.3); f=next((n for n in d.dump() if n.get("text")==e.get("text") and n.get("content-desc")==e.get("content-desc") and n.get("class")==e.get("class")),e)
        if f.get("bounds")==e.get("bounds"): break
        e=f
    x,y=d.c(e); d.sh(f"input tap {x} {y}"); time.sleep(wait); return True
def shown(d,t):
    """Chỉ đạt khi hộp thoại đã đóng và tên hiện ở màn hình chính."""
    ns=d.dump(); return d.find("Hủy",True,ns) is None and any(n.get("text")==t and "EditText" not in n.get("class") for n in ns)
def typ(d,t): d.sh("input text '"+t.replace(" ","%s")+"'")
def field(d,near,cls="EditText"):
    ns=d.dump(); e=[n for n in ns if cls in n.get("class")]; return e
def dialog_text(d,t):
    n=[n for n in d.dump() if "EditText" in n.get("class")]
    if n and n[0].get("focused")!="true": x,y=d.c(n[0]); d.sh(f"input tap {x} {y}")
    d.sh("input keyevent 123"); [d.sh("input keyevent "+" ".join(["67"]*25)) for _ in range(1)]; typ(d,t)
def pick(d,name,save=False):
    time.sleep(1.5)
    if save: return d.tap("Save",wait=3,cls="Button") or d.tap("Lưu",wait=3,cls="Button")
    ext={"ydl-saoluu":".json","ydl-lon":".json","ydl-anh-2":".jpg","ydl-anh-1":".jpg"}[name]
    back=lambda: PKG in d.sh("dumpsys window | grep mCurrentFocus")
    for r in range(3):
        n=d.find(name+ext)
        if n is None: d.swipe(); n=d.find(name+ext)
        if n is not None:
            time.sleep(.8); n=d.find(name+ext); x,y=d.c(n); d.sh(f"input tap {x} {y}"); time.sleep(1.5)
            for k in ("Xong","SELECT","OPEN","MỞ"):
                if back(): return True
                d.tap(k,True,wait=.1); time.sleep(.8)
            if back(): return True
        m=next((x for x in d.dump() if any(k in (x.get("content-desc") or "") for k in ("Show roots","gốc","Mở ngăn","Open navigation","Hiển thị"))),None)
        if m is not None: x,y=d.c(m); d.sh(f"input tap {x} {y}"); time.sleep(1.2)
        if d.tap("Internal storage",True,wait=1): time.sleep(1); d.tap("Download",True,scroll=1)
        else: d.tap("Downloads",True,wait=2) or d.tap("Tải xuống",wait=2) or d.tap("Nội dung tải xuống",wait=2)
        time.sleep(1.2)
    return False
def kb(d):
    if "mInputShown=true" in d.sh("dumpsys input_method | grep mInputShown"): d.sh("input keyevent 4"); time.sleep(.4)
def partA(d):
    d.sh(f'pm clear {PKG}'); launch(d); d.shot("01_mo_ung_dung"); d.ok("Mở ứng dụng",d.find("Kiểm tra hiện trường") is not None)
    d.tap("Xóa dự án",scroll=0); time.sleep(.6); d.ok("Không xóa dự án cuối cùng",d.find("Xóa dự án?") is None); 
    if d.find("Hủy",True) is not None: d.tap("Hủy",True)
    d.tap("Thêm dự án",True); dialog_text(d,"Du an A"); d.shot("02_them_du_an"); d.tap("Thêm",True,cls="Button",wait=2) or d.tap("Tạo",wait=2,cls="Button"); time.sleep(.6); d.ok("Thêm dự án",shown(d,"Du an A"))
    d.tap("Đổi tên dự án",True); dialog_text(d,"Du an A2"); d.tap("Lưu",wait=2,cls="Button") or d.tap("Đổi",wait=2,cls="Button"); time.sleep(.6); d.ok("Đổi tên dự án",shown(d,"Du an A2"))
    kb(d); time.sleep(1); d.tap("Thêm khu vực",True); time.sleep(.6); dialog_text(d,"Tang 1"); d.tap("Thêm",True,cls="Button",wait=2) or d.tap("Tạo",wait=2,cls="Button"); time.sleep(.6); d.ok("Thêm khu vực",shown(d,"Tang 1"))
    kb(d); time.sleep(1)
    hit(d,'Hở len',cls='EditText'); time.sleep(.6)
    for i,t in enumerate(["Ho len chan tuong","","  Bong mep giay  ","Nep WC chua xong"]):
        if i: d.sh("input keyevent 66")
        if t: typ(d,t)
    time.sleep(1.2); kb(d); launch(d); d.ok("Bản nháp còn sau khi tắt hẳn ứng dụng",seek(d,"Bong mep",home=False) is not None); d.shot("03_ban_nhap")
    hit(d,"+ Thêm danh sách lỗi",home=False); time.sleep(.8); kb(d)
    d.ok("Thêm 3 lỗi, bỏ dòng trống",seek(d,"DF003",home=False) is not None and d.find("DF004") is None); d.shot("04_danh_sach")
def partB(d):
    launch(d); hit(d,"DF001",True); time.sleep(.6); d.shot("05_chi_tiet"); d.ok("Mở chi tiết lỗi",d.find("Quay lại",True) is not None)
    sp=[n for n in d.dump() if n.get("class","").endswith("Spinner")]
    if sp: x,y=d.c(sp[0]); d.sh(f"input tap {x} {y}"); time.sleep(.9); d.tap("Tái kiểm đạt",True)
    time.sleep(.6); kb(d); d.ok("Chọn Tái kiểm đạt thì ngày là hôm nay",seek(d,"2026-12-23",True) is not None)
    hit(d,"+ Chọn ảnh",True); r=pick(d,"ydl-anh-2"); time.sleep(4); g=d.find("Xóa ảnh") is not None; d.ok("Chọn ảnh từ máy",r and g)
    if g: d.shot("06_co_anh")
    if d.out!="note9":
        cnt=lambda: next((int(m[1]) for m in (re.match(r"(\d+) ảnh$",x or "") for x in lines(d)) if m),0)
        seek(d,"Ảnh hiện trạng",True); c0=cnt(); hit(d,"Chụp ảnh",True); time.sleep(3)
        for t in ("NEXT","Next","ALLOW","Allow","While using","Shutter","Take photo","Done","OK"): 
            n=d.find(t); 
            if n is not None: x,y=d.c(n); d.sh(f"input tap {x} {y}"); time.sleep(1.8)
        for t in ("Shutter","Done","Done"):
            if d.find("Quay lại",True) is None: d.tap(t,wait=2); time.sleep(1.5)
        time.sleep(2); 
        if PKG not in d.sh("dumpsys window | grep mCurrentFocus"):   # Android 6: nút ✓ của ứng dụng camera không có nhãn
            w,h=map(int,re.findall(r"(\d+)x(\d+)",d.sh("wm size"))[-1]); d.sh(f"input tap {int(w*.888)} {int(h*.875)}"); time.sleep(3)
        seek(d,"Ảnh hiện trạng",True); c1=cnt(); d.ok("Chụp bằng camera hệ thống",c1==c0+1,f"{c0} -> {c1} ảnh"); d.shot("07_camera")
    for _ in range(3):
        if d.find("Quay lại",True) is not None: break
        d.sh("input keyevent 4"); time.sleep(1)
def lines(d): return [n.get("text") for n in d.dump() if n.get("text")]
def partC(d):
    launch(d); hit(d,"Khôi phục JSON"); r=pick(d,"ydl-saoluu"); time.sleep(3); x=" ".join(lines(d)); d.ok("Đọc bản sao lưu, hỏi xác nhận",r and "2 dự án" in x and "15 lỗi" in x,x[:160]); d.shot("08_xac_nhan_khoi_phuc")
    d.tap("Khôi phục",True,cls="Button"); time.sleep(3); d.ok("Khôi phục xong, có bản dữ liệu cũ",d.find("Đã khôi phục",True) is not None); d.shot("09_da_khoi_phuc"); d.tap("Đóng",True)
    time.sleep(1); launch(d); top(d); time.sleep(.8); d.shot("10_tong_quan"); x=lines(d); d.ok("Thống kê: 12 lỗi, 12 có ảnh, 50%","12" in x and "50%" in x,str(x)[:300])
    hit(d,"Tìm nội dung",cls="EditText"); typ(d,"df007"); time.sleep(1); kb(d); d.ok("Tìm theo mã lỗi",seek(d,"DF007",True,home=False) is not None and d.find("DF001",True) is None); d.shot("11_tim"); d.ok("Ký tự đặc biệt hiện nguyên văn",seek(d,"<b>ký tự đặc biệt</b>",home=False,n=4) is not None)
def export(d,label,ext):
    hit(d,label,True,cls="Button"); 
    for _ in range(20):
        if d.find("Đã xuất báo cáo",True) is not None or d.find("Lỗi xuất") is not None: break
        time.sleep(.5)
    x=" ".join(lines(d)); d.ok("Xuất "+ext,"."+ext in x and "Đã xuất" in x,(re.findall(r"Dung lượng: [^ ]+ \w+",x) or [""])[0]); d.shot("12_xuat_"+ext)
def partD(d):
    launch(d); hit(d,"Khu vực đang chọn",True); d.tap("Toàn bộ dự án",True); time.sleep(.5)
    for l,e in (("Xuất PDF","pdf"),("Excel (.xlsx)","xlsx"),("HTML","html"),("ZIP","zip")):
        export(d,l,e)
        if e=="zip": d.tap("Chia sẻ",True,cls="Button"); time.sleep(2.5); f=d.sh("dumpsys window | grep mCurrentFocus"); d.ok("Mở bảng chia sẻ hệ thống","ResolverActivity" in f or "Chooser" in f or "android/" in f,f.strip()[-80:]); d.sh("input keyevent 4"); time.sleep(1)
        else: d.tap("Đóng",True)
        time.sleep(.6)
    hit(d,"In PDF",True); time.sleep(4); f=d.sh("dumpsys window | grep mCurrentFocus"); d.ok("Mở trình in hệ thống","printspooler" in f,f.strip()[-90:]); d.sh("input keyevent 4"); time.sleep(1.2)
def partE(d):
    d.sh("rm -f /sdcard/Download/Defect-list-backup-2026*"); launch(d); hit(d,"Sao lưu JSON"); time.sleep(1.5); r=pick(d,"",save=True); time.sleep(3); f=d.sh("ls /sdcard/Download/ | grep ^Defect-list-backup | tail -1").strip(); d.ok("Lưu bản sao lưu ra máy",r and f.endswith(".json"),f)
    if f:
        d.adb("pull","/sdcard/Download/"+f,d.out+"/backup.json"); d.sh(f"rm '/sdcard/Download/{f}'")
        import json; a=json.load(open(d.out+"/backup.json",encoding="utf8")); b=json.load(open("data/ydl-saoluu.json",encoding="utf8")); d.ok("Bản sao lưu trùng khớp bản đã khôi phục (cả ảnh)",a["projects"]==b["projects"])
    launch(d); d.tap("Cài đặt ứng dụng",True); time.sleep(1); d.shot("13_cai_dat"); x=" ".join(lines(d)); d.ok("Màn hình Cài đặt: phiên bản, dung lượng ảnh","0.0.1" in x and "Ảnh đã lưu" in x)
    hit(d,"Kiểm tra cập nhật",True,cls="Button"); time.sleep(5); x=" ".join(lines(d)); m=re.findall(r"(Chưa có bản phát hành[^.]*|Bạn đang dùng phiên bản mới nhất[^.]*|Có phiên bản mới[^.]*|Đã tìm thấy[^.]*|Không có kết nối[^.]*|Không kiểm tra[^.]*|Lỗi[^.]*)",x); d.ok("Kiểm tra cập nhật có trả lời",m,m[0][:90] if m else ""); d.shot("14_cap_nhat"); d.sh("input keyevent 4"); time.sleep(1)
def partF(d):
    launch(d); a=hit(d,"DF003",True); b=a and hit(d,"Xóa lỗi này",True); q=b and d.find("Xóa lỗi DF003?",True) is not None; d.shot("15_xoa_loi"); d.tap("Xóa",True,cls="Button"); time.sleep(1.2); d.ok("Xóa lỗi có xác nhận",q and seek(d,"DF002",True) is not None and d.find("DF003",True) is None)
    hit(d,"Hở len",cls="EditText"); typ(d,"Loi moi"); time.sleep(.5); kb(d); hit(d,"+ Thêm danh sách lỗi",home=False); kb(d); top(d); d.ok("Mã đã xóa không dùng lại (lỗi mới là DF015)",seek(d,"DF015",True,n=16) is not None and d.find("Loi moi",True) is not None and d.find("DF016",True) is None)
def partG(d):
    """Khôi phục tệp 20 MB và xoay màn hình khi đang chạy; dữ liệu phải là của tệp mới, kể cả sau khi tắt hẳn."""
    old=d.sh("settings get system accelerometer_rotation; settings get system user_rotation").split(); d.sh("settings put system accelerometer_rotation 0")
    try:
        launch(d); hit(d,"Khôi phục JSON"); r=pick(d,"ydl-lon"); d.sh("settings put system user_rotation 1"); time.sleep(6); d.sh("settings put system user_rotation 0"); time.sleep(2)
        n=d.find("Khôi phục",True,cls="Button"); d.ok("Tệp 20 MB: vẫn hỏi xác nhận sau khi xoay máy",r and n is not None)
        d.tap("Khôi phục",True,cls="Button"); d.sh("settings put system user_rotation 1"); time.sleep(7); d.sh("settings put system user_rotation 0"); time.sleep(3); d.shot("16_xoay_khi_khoi_phuc"); d.tap("Đóng",True,wait=3)
        launch(d); d.tap("Cài đặt ứng dụng",True); time.sleep(1); x=" ".join(lines(d)); d.ok("Xoay máy khi khôi phục: dữ liệu mới vào đủ 187 ảnh","187 tệp" in x,(re.findall(r"Ảnh đã lưu:[^·]*· *[\d.]+ \w+",x) or [x[:80]])[0]); d.shot("17_sau_khoi_phuc_lon"); d.sh("input keyevent 4"); time.sleep(1); d.shot("18_man_hinh_ngang")
    finally: d.sh(f"settings put system user_rotation {old[1]}; settings put system accelerometer_rotation {old[0]}")
def run(parts,only=None):
    def go(a):
        n,s=a; d=Dev(s,n); d.sh("logcat -b crash -c"); rec=threading.Thread(target=lambda:d.sh("screenrecord --time-limit 180 --bit-rate 2000000 /sdcard/ydl-video.mp4",200)); rec.start(); t=time.time()
        try:
            for f in parts: f(d)
        except Exception as e: d.ok("Kịch bản "+f.__name__,False,repr(e)[:200])
        d.ok("Không văng ("+"+".join(f.__name__ for f in parts)+")",not d.crash(),d.crash()[:700])
        d.sh("pkill -INT screenrecord"); rec.join(15); d.adb("pull","/sdcard/ydl-video.mp4",f"{n}/{'_'.join(f.__name__ for f in parts)}.mp4"); d.sh("rm /sdcard/ydl-video.mp4")
        return n,time.time()-t,d.res
    with ThreadPoolExecutor(3) as p:
        for n,t,r in p.map(go,[x for x in devs().items() if not only or x[0] in only]): print(f"== {n} {t:.0f}s: {sum(1 for x in r if x[1])}/{len(r)}"); open(n+"/ketqua.txt","a",encoding="utf8").write("\n".join(("PASS " if x[1] else "FAIL ")+x[0]+" "+x[2] for x in r)+"\n")
if __name__=="__main__": run([globals()[x] for x in sys.argv[1].split(",")],sys.argv[2].split(",") if len(sys.argv)>2 else None)
