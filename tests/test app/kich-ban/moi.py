from parts import *; from probe import devs
from concurrent.futures import ThreadPoolExecutor
def go(n):
    d=Dev(devs()[n],n); d.out="cn-"+n; d.sh("pkill -INT screenrecord"); v=lambda:re.findall(r"versionName=(\S+)",d.sh(f"dumpsys package {PKG}"))[0]
    if n!="api34": r=d.adb("install","-r","../../Output/Yomi-Defect-List-App-0.0.1.apk"); d.ok(n+" Cài đè tệp APK 0.0.1",b"Success" in r.stdout and v()=="0.0.1")
    launch(d); d.ok(n+" Dữ liệu còn nguyên",seek(d,"Loi truoc cap nhat",True) is not None); d.shot("6_sau_cap_nhat"); top(d)
    d.tap("Cài đặt ứng dụng",True); time.sleep(1); hit(d,"Kiểm tra cập nhật",True,cls="Button"); time.sleep(4); x=[z for z in lines(d) if "nhất" in z]; d.ok(n+" Bản 0.0.1 báo đã mới nhất",x and d.find("Tải về",True) is None,str(x)[:120]); d.shot("7_ban_moi_nhat")
    open(d.out+"/ketqua2.txt","w",encoding="utf8",newline="\n").write("\n".join(("PASS " if c else "FAIL ")+a+" "+str(i) for a,c,i in d.res)+"\n")
with ThreadPoolExecutor(3) as p: list(p.map(go,["api23","note9","api34"]))
