"""Kiểm thử giao diện Windows: gửi thông điệp tới đúng cửa sổ của ứng dụng, chụp và quay riêng cửa sổ đó."""
import ctypes as C, ctypes.wintypes as W, subprocess, sys, os, time, json, threading, shutil, zipfile, re
from PIL import Image, ImageDraw, ImageFont
FONT=ImageFont.truetype('C:/Windows/Fonts/segoeui.ttf',22)
u=C.windll.user32; g=C.windll.gdi32; u.SetProcessDpiAwarenessContext(C.c_void_p(-4))
for f,a in (("SendMessageW",[W.HWND,W.UINT,C.c_size_t,C.c_void_p]),("PostMessageW",[W.HWND,W.UINT,C.c_size_t,C.c_size_t]),("SendMessageTimeoutW",[W.HWND,W.UINT,C.c_size_t,C.c_void_p,W.UINT,W.UINT,C.c_void_p])): getattr(u,f).argtypes=a
u.GetDlgItem.restype=u.GetWindowDC.restype=u.GetParent.restype=C.c_void_p; u.GetDlgItem.argtypes=[C.c_void_p,C.c_int]; g.CreateCompatibleDC.restype=g.CreateCompatibleBitmap.restype=g.SelectObject.restype=C.c_void_p
FF=os.environ.get("FFMPEG","ffmpeg")
ID=dict(l.split()[1:3] for l in open("../../defect-list-app/windows/res/resource.h",encoding="utf8") if l.startswith("#define")); ID={k:int(v) for k,v in ID.items()}
ENUM=C.WINFUNCTYPE(C.c_bool,C.c_void_p,C.c_void_p)
def text(h):
    n=C.c_size_t(); u.SendMessageTimeoutW(h,0xE,0,None,2,2000,C.byref(n)); b=C.create_unicode_buffer(n.value+2); r=C.c_size_t(); u.SendMessageTimeoutW(h,0xD,n.value+1,b,2,2000,C.byref(r)); return b.value
def cls(h): b=C.create_unicode_buffer(80); u.GetClassNameW(C.c_void_p(h),b,80); return b.value
def grab(h):
    r=W.RECT(); u.GetWindowRect(C.c_void_p(h),C.byref(r)); w,hh=r.right-r.left,r.bottom-r.top
    if w<=0 or hh<=0: return None,r
    dc=C.c_void_p(u.GetWindowDC(None)); m=C.c_void_p(g.CreateCompatibleDC(dc)); b=C.c_void_p(g.CreateCompatibleBitmap(dc,w,hh)); o=C.c_void_p(g.SelectObject(m,b)); u.PrintWindow(C.c_void_p(h),m,2)
    bi=(C.c_uint32*10)(40,w,(-hh)&0xffffffff,1|(32<<16),0,0,0,0,0,0); buf=C.create_string_buffer(w*hh*4); g.GetDIBits(m,b,0,hh,buf,bi,0); g.SelectObject(m,o); g.DeleteObject(b); g.DeleteDC(m); u.ReleaseDC(None,dc)
    return Image.frombuffer("RGB",(w,hh),buf,"raw","BGRX",0,1).copy(),r
class Proc:
    def __init__(s,pid): C.windll.kernel32.OpenProcess.restype=C.c_void_p; s.h=C.windll.kernel32.OpenProcess(0x101001,False,pid); s.returncode=None
    def wait(s,t): C.windll.kernel32.WaitForSingleObject(C.c_void_p(s.h),int(t*1000)); r=W.DWORD(); C.windll.kernel32.GetExitCodeProcess(C.c_void_p(s.h),C.byref(r)); s.returncode=r.value; return r.value
    def terminate(s): C.windll.kernel32.TerminateProcess(C.c_void_p(s.h),1)
class App:
    def __init__(s,exe,out,args=None):
        s.exe=exe; s.out=out; os.makedirs(out,exist_ok=True); s.res=[]; s.rec=None; s.start()
    def start(s):
        if s.exe.startswith("shell:"):
            subprocess.run(["explorer.exe",s.exe]); 
            for _ in range(60):
                h=u.FindWindowW("YomiDefectListMain",None)
                if h: break
                time.sleep(.2)
            p=W.DWORD(); u.GetWindowThreadProcessId(C.c_void_p(h),C.byref(p)); s.pid=p.value; s.p=Proc(p.value)
        else: s.p=subprocess.Popen([s.exe]); s.pid=s.p.pid
        s.h=None; s.h=s.wait(lambda:next((h for h in s.wins() if cls(h)=="YomiDefectListMain"),None),10); time.sleep(.5)
    def wait(s,f,t=6):
        e=time.time()+t
        while time.time()<e:
            r=f()
            if r: return r
            time.sleep(.08)
    def wins(s):
        L=[]
        def cb(h,_):
            p=W.DWORD(); u.GetWindowThreadProcessId(C.c_void_p(h),C.byref(p))
            if p.value==s.pid and u.IsWindowVisible(C.c_void_p(h)): L.append(h)
            return True
        u.EnumWindows(ENUM(cb),None); return L
    def dlg(s,t=6): return s.wait(lambda:next((h for h in s.wins() if cls(h)=="#32770"),None),t)
    def item(s,i,h=None): return u.GetDlgItem(h or s.h,ID.get(i,i) if isinstance(i,str) else i)
    def cmd(s,i,code=0,h=None): u.PostMessageW(h or s.h,0x111,(ID[i] if isinstance(i,str) else i)|(code<<16),0); time.sleep(.25)
    def set(s,i,t,h=None,code=0x300): c=s.item(i,h); c=next((k for k in kids(c) if cls(k)=='Edit'),c); b=C.create_unicode_buffer(t); u.SendMessageW(c,0xB1,0,C.c_void_p(-1)); u.SendMessageW(c,0xC2,1,C.cast(b,C.c_void_p)); time.sleep(.15)
    def combo(s,i,k,h=None):
        c=s.item(i,h); u.SendMessageW(c,0x14E,k,None); u.SendMessageW(h or s.h,0x111,ID[i]|(1<<16),c); time.sleep(.25)
    def key(s,h,k): u.PostMessageW(h,0x100,k,0); u.PostMessageW(h,0x101,k,0xC0000000); time.sleep(.2)
    def dtext(s,d):
        L=[]; u.EnumChildWindows(C.c_void_p(d),ENUM(lambda h,_:(L.append(text(h)),True)[1]),None); return " ".join(L)
    def answer(s,b,t=6):
        d=s.dlg(t); 
        if not d: return ""
        time.sleep(.35); x=s.dtext(d); u.PostMessageW(d,0x111,b,0); s.wait(lambda:d not in s.wins(),4); return x
    def input(s,t): d=s.dlg(); s.set("IDC_VALUE",t,d); time.sleep(.3); u.PostMessageW(d,0x111,1,0); s.wait(lambda:d not in s.wins(),4)
    def file(s,path):
        d=s.dlg(); time.sleep(.9); E=[]; u.EnumChildWindows(C.c_void_p(d),ENUM(lambda h,_:(E.append(h) if cls(h)=="Edit" and u.IsWindowVisible(C.c_void_p(h)) else None,True)[1]),None)
        b=C.create_unicode_buffer(path); u.SendMessageW(E[0],0xC,0,C.cast(b,C.c_void_p)); time.sleep(.2); u.PostMessageW(d,0x111,1,0); s.wait(lambda:d not in s.wins(),6)
    def state(s,wait=1.0):
        time.sleep(wait)
        for k in range(20):
            try: return json.load(open(os.path.join(s.data,"state.json"),encoding="utf8"))
            except (PermissionError,FileNotFoundError):   # đúng lúc ứng dụng đang thay tệp
                if k==19: raise
                time.sleep(.1)
    def frame(s):
        im,r=grab(s.h)
        for h in reversed([x for x in s.wins() if x!=s.h and cls(x) in("#32770","YdlViewer")]):
            i,q=grab(h)
            if i and any(cls(k) in("DUIViewWndClassName","DirectUIHWND") for k in kids(h)) and "Edit" in [cls(k) for k in kids(h)]:
                i=Image.new("RGB",i.size,(225,230,232)); D=ImageDraw.Draw(i); D.text((24,24),"Hộp chọn tệp của Windows (che vì có thể lộ thư mục cá nhân)",fill=(40,60,70),font=FONT)
            for k in (kids(h) if i and cls(h)=="#32770" else []):   # hộp thông báo có đường dẫn chứa tên tài khoản
                if cls(k)=="Static" and "\\Users\\" in text(k):
                    z=W.RECT(); u.GetWindowRect(C.c_void_p(k),C.byref(z)); D=ImageDraw.Draw(i); D.rectangle((z.left-q.left,z.top-q.top,z.right-q.left,z.bottom-q.top),fill=(190,200,204)); D.text((z.left-q.left+6,z.top-q.top+6),text(k).split("\n")[0][:46]+" (che đường dẫn)",fill=(20,30,40),font=FONT)
            e=u.GetDlgItem(C.c_void_p(h),ID["IDC_DATADIR"]) if i else None
            if e and "\\Users\\" in text(e):
                r2=W.RECT(); u.GetWindowRect(C.c_void_p(e),C.byref(r2)); ImageDraw.Draw(i).rectangle((r2.left-q.left,r2.top-q.top,r2.right-q.left,r2.bottom-q.top),fill=(190,200,204))
            if i: im.paste(i,(q.left-r.left,q.top-r.top))
        # dòng trạng thái màu đỏ ở đáy có thể chứa đường dẫn: che phần sau câu đầu
        w,h=im.size; b=im.crop((0,h-34,w,h)); n=sum(1 for p in b.resize((w//2,17)).getdata() if p[0]>130 and p[1]<110 and p[2]<110)
        if n>12: ImageDraw.Draw(im).rectangle((int(w*.2),h-32,w-10,h-9),fill=(237,242,243))
        return im
    def shot(s,n): time.sleep(.3); s.frame().save(f"{s.out}/{n}.png",optimize=True)
    def record(s,name):
        im=s.frame(); w,h=im.width//2*2,im.height//2*2; p=subprocess.Popen([FF,"-y","-loglevel","error","-f","rawvideo","-pix_fmt","rgb24","-s",f"{w}x{h}","-r","5","-i","-","-pix_fmt","yuv420p","-crf","26",f"{s.out}/{name}.mp4"],stdin=subprocess.PIPE); s.stop=False
        def run():
            last=im
            while not s.stop:
                t=time.time()
                try: last=s.frame() or last
                except Exception: pass
                p.stdin.write(last.crop((0,0,w,h)).tobytes()); time.sleep(max(0,.2-(time.time()-t)))
            p.stdin.close(); p.wait()
        s.rec=threading.Thread(target=run); s.rec.start()
    def end(s):
        if s.rec: s.stop=True; s.rec.join()
    def ok(s,n,c,i=""): s.res.append((n,bool(c),i)); print(("PASS " if c else "FAIL ")+n,i,flush=True)
def scenario(exe,data,out,full=True):
    D=os.path.abspath("data"); a=App(exe,out); a.data=data; ok=a.ok; a.record("quy_trinh")
    try:
        ok("Mở ứng dụng",a.h); a.shot("01_mo")
        R=lambda s:next(r for p in s["projects"] for r in p["rooms"] if r["id"]==s["roomId"])
        a.cmd("IDM_PROJECT_DELETE"); ok("Không xóa dự án cuối cùng","ít nhất một" in a.answer(2))
        a.cmd("IDM_PROJECT_NEW"); a.input("Dự án thử"); a.cmd("IDM_PROJECT_RENAME"); a.input("Dự án thử 2"); ok("Thêm, đổi tên dự án",a.state()["projects"][-1]["name"]=="Dự án thử 2")
        a.cmd("IDM_ROOM_NEW"); a.input("Tầng 1"); a.set("IDC_SOURCE","Hở len chân tường\r\n\r\n   Bong mép giấy  \r\nNẹp WC"); st=a.state(); ok("Thêm khu vực, bản nháp tự lưu",R(st)["name"]=="Tầng 1" and R(st)["draft"].startswith("Hở len"))
        a.cmd("IDM_ADD"); st=a.state(); ok("Thêm 3 lỗi, bỏ dòng trống",[i["text"] for i in R(st)["items"]]==["Hở len chân tường","Bong mép giấy","Nẹp WC"]); a.shot("02_them_loi")
        a.combo("IDC_ITEMSTATUS",2); a.set("IDC_CONTRACTOR","Nhà thầu X"); u.SendMessageW(a.h,0x111,ID["IDC_CONTRACTOR"]|(5<<16),a.item("IDC_CONTRACTOR")); a.set("IDC_NOTE","Dòng 1\r\nDòng 2"); i=R(a.state())["items"][0]; ok("Sửa trạng thái, nhà thầu, ghi chú; ngày tái kiểm là hôm nay",i["status"]=="Tái kiểm đạt" and i["contractor"]=="Nhà thầu X" and i["note"]=="Dòng 1\nDòng 2" and i["reviewDate"]==time.strftime("%Y-%m-%d"),json.dumps({k:v for k,v in i.items() if k not in('before','after')},ensure_ascii=False))
        a.cmd("IDM_PHOTO_BEFORE"); a.file(f'"{D}\\ydl-anh-1.jpg" "{D}\\ydl-anh-2.jpg"'); a.wait(lambda:len(R(a.state(.3))["items"][0]["before"])==2,8); i=R(a.state())["items"][0]; f=[Image.open(os.path.join(data,"photos",p["file"])).size for p in i["before"]]; ok("Chọn nhiều ảnh, xoay EXIF, cạnh dài 1600 px",f==[(1600,1200),(1200,1600)],str(f)); a.shot("03_anh")
        strip=[h for h in kids(a.h) if cls(h)=="YdlStrip"]; a.key(strip[0],13); v=a.wait(lambda:next((h for h in a.wins() if cls(h)=="YdlViewer"),None),4); time.sleep(.5); a.shot("04_xem_anh"); ok("Xem ảnh lớn",v); 
        if v: a.key(v,27)
        a.key(strip[0],46); x=a.answer(6); i=R(a.state())["items"][0]; ok("Xóa ảnh có xác nhận, xóa cả tệp","Xóa ảnh" in x and len(i["before"])==1 and a.wait(lambda:len(os.listdir(data+"/photos"))==1,3),str(os.listdir(data+"/photos")))
        a.cmd("IDM_ITEM_DELETE"); a.answer(6); a.set("IDC_SOURCE","Lỗi thêm sau"); a.cmd("IDM_ADD"); n=[i["number"] for i in R(a.state())["items"]]; ok("Xóa lỗi; mã đã xóa không dùng lại",n==[2,3,4],str(n))
        a.cmd("IDM_RESTORE"); a.file(D+"\\ydl-saoluu.json"); a.wait(lambda:a.dlg(1),15); time.sleep(.4); a.shot("05_xac_nhan_khoi_phuc"); x=a.answer(6); y=a.answer(2,15); st=a.state(); ok("Khôi phục có xác nhận, tự lưu dữ liệu cũ","15 lỗi" in x and "Đã khôi phục" in y and len(R(st)["items"])==12,x[:60]); a.shot("06_khoi_phuc")
        a.set("IDC_SEARCH","df007"); time.sleep(.4); lv=a.item("IDC_LIST"); c1=u.SendMessageW(lv,0x1004,0,None); a.shot("07_tim"); a.set("IDC_SEARCH",""); a.combo("IDC_FILTER",4); c2=u.SendMessageW(lv,0x1004,0,None); ok("Tìm theo mã; lọc theo trạng thái",(c1,c2)==(1,3),f"{c1},{c2}")
        O=os.path.abspath(out)+"\\xuat"; shutil.rmtree(O,ignore_errors=True); os.makedirs(O)
        for k,e in enumerate(("pdf","xlsx","html","zip")):
            a.cmd("IDM_EXPORT"); d=a.dlg(); u.SendMessageW(a.item("IDC_SCOPE",d),0x14E,1,None); u.SendMessageW(a.item("IDC_FORMAT",d),0x14E,k,None); time.sleep(.3); 
            if k==0: a.shot("08_xuat")
            u.PostMessageW(d,0x111,1,0); a.wait(lambda:a.dlg(1) not in (None,d),5); a.file(f"{O}\\bao-cao.{e}"); x=a.answer(2,20); p=f"{O}\\bao-cao.{e}"; ok("Xuất "+e,"Đã xuất" in x and os.path.getsize(p)>50000,f"{os.path.getsize(p)//1024 if os.path.exists(p) else 0} KB")
        a.combo("IDC_FILTER",0); a.cmd("IDM_BACKUP"); a.file(O+"\\sao-luu.json"); a.answer(7,15); b=json.load(open(O+"\\sao-luu.json",encoding="utf8")); o=json.load(open("data/ydl-saoluu.json",encoding="utf8")); ok("Bản sao lưu trùng khớp bản đã khôi phục (cả ảnh)",b["projects"]==o["projects"]); os.remove(O+"\\sao-luu.json")
        f=open(data+"/state.json","rb"); a.set("IDC_NOTE","sửa khi tệp bị giữ"); time.sleep(2.2); bad="Không thể lưu" in text(a.item("IDC_STATUS")) if "IDC_STATUS" in ID else True; f.close(); time.sleep(3.6); ok("Tệp dữ liệu bị chương trình khác giữ: tự lưu lại khi được nhả","sửa khi tệp bị giữ" in open(data+"/state.json",encoding="utf8").read())
        a.cmd("IDM_SETTINGS"); d=a.dlg(); t=a.dtext(d); a.cmd("IDC_CHECK",h=d); a.wait(lambda:"Đang kiểm tra" not in text(a.item("IDC_UPDATE",d)),20); time.sleep(.2); a.shot("09_cai_dat"); m=text(a.item("IDC_UPDATE",d)); ok("Cài Đặt Ứng Dụng; kiểm tra cập nhật có trả lời","0.0.1" in t and m,m[:90]); a.answer(1)
        r=0 if subprocess.run(['explorer.exe',exe]) and not time.sleep(2) and sum(cls(h)=='YomiDefectListMain' for h in a.wins())==1 and u.FindWindowW('YomiDefectListMain',None) else 1
        if not exe.startswith('shell:'): r=subprocess.Popen([exe]).wait(6)
        ok("Mở lần hai không tạo bản thứ hai",r==0)
        a.set("IDC_SOURCE","nháp trước khi đóng"); u.PostMessageW(a.h,0x10,0,0); a.p.wait(8); a.end(); ok("Đóng cửa sổ thì lưu ngay",R(a.state(0))["draft"]=="nháp trước khi đóng" and a.p.returncode==0)
        a.start(); ok("Mở lại còn đủ dữ liệu",text(a.item("IDC_SOURCE"))=="nháp trước khi đóng" and u.SendMessageW(a.item("IDC_LIST"),0x1004,0,None)==12); u.PostMessageW(a.h,0x10,0,0); a.p.wait(8)
        open(data+"/state.json","w").write("{hỏng"); a.start(); x=a.answer(2,6); u.PostMessageW(a.h,0x10,0,0); a.p.wait(8); ok("Tệp dữ liệu hỏng: mở bản dự phòng, giữ tệp hỏng","bản tốt gần nhất" in x and any("corrupt" in f for f in os.listdir(data)))
    except Exception as e:
        import traceback; ok("Kịch bản",False,traceback.format_exc()[-500:]); 
        try: a.shot("loi")
        except Exception: pass
        a.end(); a.p.terminate()
    a.end(); open(out+"/ketqua.txt","w",encoding="utf8").write("\n".join(("PASS " if c else "FAIL ")+n+" "+i for n,c,i in a.res)); print(f"== {out}: {sum(c for _,c,_ in a.res)}/{len(a.res)}")
def kids(p): L=[]; u.EnumChildWindows(C.c_void_p(p),ENUM(lambda h,_:(L.append(h),True)[1]),None); return L
if __name__=="__main__":
    if len(sys.argv)>3: scenario(sys.argv[1],sys.argv[2],sys.argv[3]); sys.exit()
    arch=sys.argv[1]; d=os.path.abspath("win-"+arch); shutil.rmtree(d,ignore_errors=True); os.makedirs(d); zipfile.ZipFile(f"../../Output/Yomi-Defect-List-App-0.0.1-portable-{arch}.zip").extractall(d+"/app"); e=d+"/app/Yomi-Defect List App"; scenario(e+"/YomiDefectList.exe",e+"/Data",f"win-{arch}")
