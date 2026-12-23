import sys; sys.argv=["x"]
from win import *
d0=os.path.abspath("cn-portable/moi"); shutil.rmtree(d0,ignore_errors=True); zipfile.ZipFile("../../Output/Yomi-Defect-List-App-0.0.1-portable-x64.zip").extractall(d0); r=d0+"/Yomi-Defect List App"
shutil.copytree("cn-portable/app/Yomi-Defect List App/data",r+"/data")   # cách cập nhật bản portable: giải nén bản mới, chép thư mục data sang
a=App(r+"/YomiDefectList.exe","cn-portable"); a.data=r+"/data"; a.ok("Portable: bản 0.0.1 mở được dữ liệu của bản 0.0.0","Lỗi có trước khi cập nhật" in json.dumps(a.state(),ensure_ascii=False)); a.shot("3_sau_cap_nhat")
a.cmd("IDM_SETTINGS"); d=a.dlg(); a.cmd("IDC_CHECK",h=d); a.wait(lambda:"Đang kiểm tra" not in text(a.item("IDC_UPDATE",d)),20); time.sleep(.3); t=text(a.item("IDC_UPDATE",d)); a.ok("Bản 0.0.1 báo đã mới nhất","mới nhất" in t,t); a.shot("4_ban_moi_nhat")
u.PostMessageW(d,0x111,2,0); time.sleep(.3); u.PostMessageW(a.h,0x10,0,0); a.p.wait(8)
open("cn-portable/ketqua.txt","a",encoding="utf8",newline="\n").write("\n".join(("PASS " if c else "FAIL ")+n+" "+str(i) for n,c,i in a.res)+"\n")
