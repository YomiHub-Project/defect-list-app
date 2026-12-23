"""Thử nút cập nhật Android từ 0.0.0 lên Release 0.0.1. Note 9: dừng ở bước hỏi quyền nguồn cài."""
from parts import *
from probe import devs
from concurrent.futures import ThreadPoolExecutor
APK="../ban-thap/android/build/Yomi-DefectList-0.0.1.apk"
def go(a):
    def down():   # ghi chú phát hành dài: vuốt xuống cuối trang
        w,h=map(int,re.findall(r"(\d+)x(\d+)",d.sh("wm size"))[-1])
        for _ in range(7): d.sh(f"input swipe {w//2} {int(h*.8)} {w//2} {int(h*.25)} 120")
        time.sleep(1.5)
    n,s=a; os.makedirs("cn-"+n,exist_ok=True); d=Dev(s,n); d.out="cn-"+n
    try:
        d.adb("uninstall",PKG); r=d.adb("install",APK,t=80); v=lambda:(re.findall(r"versionName=(\S+)",d.sh(f"dumpsys package {PKG}")) or ["?"])[0]
        d.ok("Cài bản 0.0.0",v()=="0.0.0",v()); launch(d); time.sleep(1.5)
        rec=threading.Thread(target=lambda:d.sh("screenrecord --time-limit 150 --bit-rate 2000000 /sdcard/ydl-video.mp4",170)); rec.start()
        hit(d,"Hở len",cls="EditText"); typ(d,"Loi truoc cap nhat"); time.sleep(.5); kb(d); hit(d,"+ Thêm danh sách lỗi",home=False); time.sleep(1); kb(d); top(d)
        d.tap("Cài đặt ứng dụng",True); time.sleep(1); hit(d,"Kiểm tra cập nhật",True,cls="Button"); time.sleep(5)
        x=" ".join(lines(d)); d.ok("Nút kiểm tra thấy bản 0.0.1","0.0.1" in x and "Có phiên bản mới" in x or "0.0.1" in x,re.sub("\\s+"," ",x)[-60:]); d.shot("1_co_ban_moi"); down()
        d.tap("Tải về",True,cls="Button",scroll=0) if "scroll" in d.tap.__code__.co_varnames else d.tap("Tải về",True,cls="Button")
        for _ in range(12):
            time.sleep(1.5)
            if d.find("SHA-256 khớp") is not None or d.find("Lỗi kết nối") is not None: break
        d.ok("Tải xong, SHA-256 khớp",d.find("SHA-256 khớp") is not None); d.shot("2_da_tai")
        sdk=int(d.sh("getprop ro.build.version.sdk"))
        if sdk>=26:
            hit(d,"Cài đặt",True,cls="Button",home=False); time.sleep(1); d.ok("Chưa có quyền thì giải thích trước",d.find("Cấp quyền cài đặt",True) is not None); d.shot("3_hoi_quyen")
            d.tap("Hủy",True,cls="Button"); time.sleep(.6)
            if n=="note9": return
            d.sh(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow")
        hit(d,"Cài đặt",True,cls="Button",home=False); time.sleep(3); f=d.sh("dumpsys window | grep mCurrentFocus"); d.ok("Mở trình cài đặt của Android","nstall" in f,f.strip()[-90:]); print(n,lines(d)[:12],flush=True)
        for _ in range(12):
            if v()=="0.0.1": break
            for b in ("INSTALL","Install","UPDATE","Update","NEXT","Next","SETTINGS"):
                if b=="SETTINGS" and d.find(b,True) is not None and sdk<26:
                    d.ok("Android 6: máy đang chặn nguồn ngoài",True); d.sh("settings put secure install_non_market_apps 1"); d.sh("input keyevent 4"); time.sleep(1); hit(d,"Cài đặt",True,cls="Button",home=False); time.sleep(2); break
                e=next((z for z in d.dump() if (z.get("text") or "")==b and z.get("enabled")!="false"),None)
                if e is not None: x,y=d.c(e); d.sh(f"input tap {x} {y}"); time.sleep(2); break
            time.sleep(1.5)
        d.ok("Cài đè lên 0.0.1",v()=="0.0.1",v()); launch(d); time.sleep(1.5); d.ok("Dữ liệu còn nguyên",seek(d,"Loi truoc cap nhat",True) is not None); d.shot("4_sau_cap_nhat")
    except Exception:
        import traceback; d.ok("Kịch bản",False,traceback.format_exc()[-400:])
    finally:
        d.sh("pkill -INT screenrecord"); time.sleep(2); d.adb("pull","/sdcard/ydl-video.mp4",d.out+"/cap_nhat.mp4"); d.sh("rm -f /sdcard/ydl-video.mp4")
if __name__=="__main__":
    with ThreadPoolExecutor(3) as p: list(p.map(go,devs().items()))
