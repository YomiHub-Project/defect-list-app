from parts import *; from probe import devs
d=Dev(devs()["api34"],"api34"); d.out="cn-api34"; v=lambda:re.findall(r"versionName=(\S+)",d.sh(f"dumpsys package {PKG}"))[0]
def down():
    for _ in range(7): d.sh("input swipe 540 1800 540 500 120")
    time.sleep(1.2)
d.sh("pkill -INT screenrecord"); d.adb("uninstall",PKG); d.adb("install","../ban-thap/android/build/Yomi-DefectList-0.0.1.apk"); d.ok("Cài bản 0.0.0",v()=="0.0.0"); launch(d)
rec=threading.Thread(target=lambda:d.sh("screenrecord --time-limit 95 --bit-rate 2000000 /sdcard/ydl-v2.mp4",100)); rec.start()
try:
    hit(d,"Hở len",cls="EditText"); typ(d,"Loi truoc cap nhat"); kb(d); hit(d,"+ Thêm danh sách lỗi",home=False); time.sleep(.8); kb(d); top(d)
    d.tap("Cài đặt ứng dụng",True); time.sleep(1); hit(d,"Kiểm tra cập nhật",True,cls="Button"); time.sleep(4); d.ok("Nút kiểm tra thấy bản 0.0.1",d.find("0.0.1") is not None); down()
    d.tap("Tải về",True,cls="Button"); time.sleep(4); down(); d.ok("Tải xong, SHA-256 khớp",d.find("SHA-256 khớp") is not None)
    d.tap("Cài đặt",True,cls="Button"); time.sleep(.8); d.ok("Chưa có quyền thì giải thích trước",d.find("Cấp quyền cài đặt",True) is not None); d.shot("3_hoi_quyen")
    d.tap("Mở cài đặt",True); time.sleep(1.5); d.tap("Allow from this source"); time.sleep(1); d.shot("4_cho_phep_nguon"); d.sh("input keyevent 4"); time.sleep(1.5)
    d.ok("Cho phép xong quay lại vẫn còn nút Cài đặt",d.find("Cài đặt",True,cls="Button") is not None)
    d.tap("Cài đặt",True,cls="Button",wait=2); time.sleep(2.5); d.shot("5_trinh_cai"); d.ok("Trình cài đặt Android hỏi cập nhật",d.find("Update",True) is not None,str(lines(d)[:4]))
    d.tap("Update",True,wait=2)
    for _ in range(15):
        if v()=="0.0.1": break
        time.sleep(1)
    d.ok("Cài đè lên 0.0.1",v()=="0.0.1",v()); launch(d); d.ok("Dữ liệu còn nguyên",seek(d,"Loi truoc cap nhat",True) is not None); d.shot("6_sau_cap_nhat")
finally:
    d.sh("pkill -INT screenrecord"); time.sleep(2); d.adb("pull","/sdcard/ydl-v2.mp4","cn-api34/cap_nhat.mp4"); d.sh("rm -f /sdcard/ydl-v2.mp4")
    open("cn-api34/ketqua.txt","w",encoding="utf8",newline="\n").write("\n".join(("PASS " if c else "FAIL ")+n+" "+str(i) for n,c,i in d.res)+"\n")
