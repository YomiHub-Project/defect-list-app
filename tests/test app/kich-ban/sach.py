"""Làm sạch ảnh, video Android trước khi đưa lên repo công khai:
chỉ giữ khung hình của chính ứng dụng (nhận theo màu đầu trang), che thanh trạng thái và gợi ý bàn phím."""
import subprocess, sys, os, glob, shutil
from PIL import Image, ImageDraw
FF=os.environ.get("FFMPEG","ffmpeg"); W=360
OUT=sys.argv[1] if len(sys.argv)>1 else '.'
def near(p,q,t=14): return all(abs(a-b)<=t for a,b in zip(p,q))
def clean(im,phone,strict=False):
    """Trả về ảnh đã che, hoặc None nếu không phải màn hình ứng dụng."""
    w,h=im.size; H=(21,47,58); p=im.getpixel((w//2+w//8,int(h*(.066 if phone else .055)))); dim=False
    if not near(p,H):
        if not (p[0]<p[1]<=p[2]+6 and p[2]<H[2] and p[2]-p[0]>5 and near(p,tuple(int(c*p[2]/H[2]) for c in H),6)): return None
        dim=True
    # bảng chia sẻ, trình in: nền sáng chạm mép trái ở nửa dưới trong khi đầu trang bị làm mờ
    if strict and phone and any(max(im.getpixel((x,int(h*y))))<62 for x in (3,w-4) for y in (.45,.55,.65,.75,.85)): return None
    if dim and any(min(im.getpixel((3,int(h*y))))>150 for y in (.6,.7,.8,.88)) : return None
    im=im.copy(); D=ImageDraw.Draw(im); D.rectangle((0,0,w,int(h*(.036 if phone else .032))),fill=(21,47,58))
    if phone and sum(max(im.getpixel((x,int(h*y))))<62 for x in (0,1) for y in (.585,.6,.64,.68,.72,.76,.8,.84))>=8:   # vùng tối ở nửa dưới: bàn phím, hoặc bảng chia sẻ
        if strict: return None
        D.rectangle((0,int(h*.54),w,int(h*.615)),fill=(21,27,38))
    return im
def video(src,dst,phone):
    strict="partD" in src or "partB" in src
    pr=subprocess.run([FF.replace("ffmpeg.exe","ffprobe.exe"),"-v","error","-select_streams","v","-show_entries","stream=width,height","-of","csv=p=0",src],capture_output=True,text=True).stdout.strip().split(",")
    H=int(W*int(pr[1])/int(pr[0]))//2*2; r=subprocess.Popen([FF,"-loglevel","error","-i",src,"-vf",f"fps=4,scale={W}:{H}","-f","rawvideo","-pix_fmt","rgb24","-"],stdout=subprocess.PIPE)
    w=subprocess.Popen([FF,"-y","-loglevel","error","-f","rawvideo","-pix_fmt","rgb24","-s",f"{W}x{H}","-r","8","-i","-","-pix_fmt","yuv420p","-crf","28",dst],stdin=subprocess.PIPE); n=k=0
    while True:
        b=r.stdout.read(W*H*3)
        if len(b)<W*H*3: break
        n+=1; im=clean(Image.frombytes("RGB",(W,H),b),phone,strict)
        if im: k+=1; w.stdin.write(im.tobytes())
    w.stdin.close(); w.wait(); return n,k
if __name__=="__main__":
    from concurrent.futures import ThreadPoolExecutor
    J=[]
    for d,name in (("api23","android-6"),("api34","android-14"),("note9","note9-android-10")):
        o=f"{OUT}/{name}"; os.makedirs(o,exist_ok=True)
        for f in sorted(glob.glob(d+"/[0-9]*.png")):
            if "_first" in f: continue
            im=clean(Image.open(f).convert("RGB"),d=="note9")
            if im: im.thumbnail((540,1200)); im.quantize(128).save(f"{o}/{os.path.basename(f)}",optimize=True)
            else: print("bỏ",f)
        J+=[(v,f"{o}/{os.path.basename(v)}",d=="note9") for v in sorted(glob.glob(d+"/part*.mp4"))]
    with ThreadPoolExecutor(3) as p:
        for j,(n,k) in zip(J,p.map(lambda j:video(*j),J)): print(j[1],f"{k}/{n} khung")
