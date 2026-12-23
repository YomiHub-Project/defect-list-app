"""Thử nút cập nhật từ bản 0.0.0 (chỉ có trên máy này) lên 0.0.1 lấy từ Release thật. capnhat.py <loại> <exe> <data> <out>"""
import sys,re,glob; K,EXE,DATA,OUT=sys.argv[1:5]; sys.argv=["x"]
from win import *
import hashlib,tempfile
a=App(EXE,OUT); a.data=DATA; ok=a.ok; a.record("cap_nhat")
S={l.split()[1]:l.split()[0] for l in open("../../Output/SHA256SUMS.txt")}
want="Yomi-Defect-List-App-0.0.1"+{"portable":"-portable-x64.zip","setup":"-setup.exe","appx":"-windows.appxbundle"}[K]
try:
    a.set("IDC_SOURCE","Lỗi có trước khi cập nhật"); a.cmd("IDM_ADD"); a.state()
    a.cmd("IDM_SETTINGS"); d=a.dlg(); T=lambda: text(a.item("IDC_UPDATE",d)); ok("Đang chạy bản 0.0.0","0.0.0" in a.dtext(d))
    a.cmd("IDC_CHECK",h=d); a.wait(lambda:"Đang kiểm tra" not in T(),25); time.sleep(.3); a.shot("1_co_ban_moi"); ok("Nút kiểm tra thấy bản 0.0.1","phiên bản mới 0.0.1" in T(),T())
    a.cmd("IDC_DOWNLOAD",h=d); a.wait(lambda:"Đang tải" not in T(),60); time.sleep(.3); a.shot("2_da_tai"); ok("Tải xong, SHA-256 khớp","SHA-256 xong" in T(),T())
    roots=[tempfile.gettempdir()]+glob.glob(os.environ["LOCALAPPDATA"]+"/Packages/YomiHub.YomiDefectList*/LocalCache/Local/Temp")
    f=[p for r in roots for p in glob.glob(r+"/YomiDefectList-*/"+want)]; f.sort(key=os.path.getmtime)
    ok("Đúng gói cho dạng cài đang dùng",f and hashlib.sha256(open(f[-1],"rb").read()).hexdigest()==S[want],want+(" (trong vùng riêng của appx)" if f and "Packages" in f[-1] else ""))
    if K!="portable":
        a.cmd("IDC_INSTALL",h=d); time.sleep(1); a.shot("3_hoi_dong"); q=next((h for h in a.wins() if cls(h)=="#32770" and h!=d),None); ok("Hỏi trước khi đóng để cài",q)
        a.end(); u.PostMessageW(q,0x111,6,0); a.p.wait(10); ok("Ứng dụng tự đóng, dữ liệu đã lưu","Lỗi có trước khi cập nhật" in open(DATA+"/state.json",encoding="utf8").read())
except Exception:
    import traceback; ok("Kịch bản",False,traceback.format_exc()[-600:])
a.end()
if K=="portable": u.PostMessageW(d,0x111,2,0); time.sleep(.3); u.PostMessageW(a.h,0x10,0,0); a.p.wait(8)
open(OUT+"/ketqua.txt","w",encoding="utf8",newline="\n").write("\n".join(("PASS " if c else "FAIL ")+n+" "+str(i) for n,c,i in a.res)+"\n")
