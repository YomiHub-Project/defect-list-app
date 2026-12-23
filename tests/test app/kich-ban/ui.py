"""Điều khiển ứng dụng qua adb: tìm theo chữ rồi chạm, chụp màn hình, quay video."""
import subprocess, sys, re, time, os, xml.etree.ElementTree as ET
ADB=os.environ.get("ADB","adb")
PKG="com.yomihub.defectlist"
class Dev:
    def __init__(s,serial,out): s.s=serial; s.out=out; os.makedirs(out,exist_ok=True); s.res=[]
    def adb(s,*a,**k): return subprocess.run([ADB,"-s",s.s,*a],capture_output=True,timeout=k.get("t",60))
    def sh(s,c,t=60): return s.adb("shell",c,t=t).stdout.decode("utf8","replace")
    def dump(s):
        for _ in range(4):
            o=s.adb("exec-out","uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml").stdout.decode("utf8","replace")
            i=o.find("<?xml")
            if i>=0:
                try: return [n for n in ET.fromstring(o[i:o.rindex(">")+1]).iter("node")]
                except Exception: pass
            time.sleep(.4)
        return []
    @staticmethod
    def c(n): a=list(map(int,re.findall(r"\d+",n.get("bounds")))); return (a[0]+a[2])//2,(a[1]+a[3])//2
    def find(s,t,exact=False,nodes=None,cls=None):
        for n in (nodes or s.dump()):
            x=[n.get("text") or "",n.get("content-desc") or ""]
            if any((v.lower()==t.lower() if exact else t.lower() in v.lower()) for v in x) and (not cls or cls in n.get("class")): return n
    def tap(s,t,exact=False,wait=6,cls=None,scroll=0):
        end=time.time()+wait
        while True:
            n=s.find(t,exact,cls=cls)
            if n is not None: x,y=s.c(n); s.sh(f"input tap {x} {y}"); time.sleep(.5); return True
            if scroll>0: scroll-=1; s.swipe(); continue
            if time.time()>end: return False
    def swipe(s,up=True):
        w,h=map(int,re.findall(r"(\d+)x(\d+)",s.sh("wm size"))[-1]); a,b=(int(h*.72),int(h*.32)); a,b=(a,b) if up else (b,a)
        s.sh(f"input swipe {w//2} {a} {w//2} {b} 350"); time.sleep(.5)
    def shot(s,name): open(os.path.join(s.out,name+".png"),"wb").write(s.adb("exec-out","screencap","-p").stdout)
    def ok(s,name,cond,info=""): s.res.append((name,bool(cond),info)); print(("PASS " if cond else "FAIL ")+name,info,flush=True)
    def crash(s): return s.sh(f"logcat -d -b crash | grep -A12 {PKG}")
