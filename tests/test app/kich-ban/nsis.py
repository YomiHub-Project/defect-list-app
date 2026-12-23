"""Bấm Tiếp trong trình cài đặt do ứng dụng mở, tới khi bản mới chạy; chụp từng trang. nsis.py <tên exe> <out>"""
import sys; EXE,OUT=sys.argv[1:3]; sys.argv=["x"]
from win import *
def pidname(h):
    p=W.DWORD(); u.GetWindowThreadProcessId(C.c_void_p(h),C.byref(p)); k=C.windll.kernel32; k.OpenProcess.restype=C.c_void_p; q=k.OpenProcess(0x1000,False,p.value); b=C.create_unicode_buffer(600); n=W.DWORD(600); k.QueryFullProcessImageNameW(C.c_void_p(q),0,b,C.byref(n)); k.CloseHandle(C.c_void_p(q)); return b.value
def tops():
    L=[]
    def cb(h,_):
        if u.IsWindowVisible(C.c_void_p(h)) and cls(h)=="#32770" and pidname(h).endswith(EXE): L.append(h)
        return True
    u.EnumWindows(ENUM(cb),None); return L
n=0; seen=None; t=time.time()
while time.time()-t<50:
    w=tops()
    if not w:
        if n: break
        time.sleep(.3); continue
    h=w[0]; b=u.GetDlgItem(C.c_void_p(h),1); s=(h," ".join(text(k) for k in kids(h) if u.IsWindowVisible(C.c_void_p(k)))[:300])
    if s!=seen and b and u.IsWindowEnabled(C.c_void_p(b)):
        time.sleep(.5); im,_=grab(h); n+=1
        if "Users" in s[1]: 
            for k in kids(h):
                if cls(k)=="Edit" and "\\Users\\" in text(k):
                    z=W.RECT(); q=W.RECT(); u.GetWindowRect(C.c_void_p(k),C.byref(z)); u.GetWindowRect(C.c_void_p(h),C.byref(q)); ImageDraw.Draw(im).rectangle((z.left-q.left,z.top-q.top,z.right-q.left,z.bottom-q.top),fill=(190,200,204))
        im.save(f"{OUT}/4_trinh_cai_{n}.png"); print("trang",n,s[1][:90].replace("\n"," "),flush=True); seen=s; u.PostMessageW(C.c_void_p(h),0x111,1,0); time.sleep(.8)
    time.sleep(.2)
print("trang đã qua:",n)
