from ui import *
from concurrent.futures import ThreadPoolExecutor
apk="../../wt-android/android/build/Yomi-DefectList-0.0.1.apk"
def devs():
    o=[l.split()[0] for l in subprocess.run([ADB,"devices"],capture_output=True,text=True).stdout.splitlines()[1:] if "\tdevice" in l]
    return {"api23":"emulator-5580","api34":"emulator-5582","note9":[x for x in o if "emulator" not in x][0]}
if __name__=="__main__":
    def go(a):
        n,s=a; d=Dev(s,n)
        if n=="note9":
            d.sh("wm dismiss-keyguard",10); time.sleep(1)
            if "isStatusBarKeyguard=true" in d.sh("dumpsys window | grep -oE 'isStatusBarKeyguard=(true|false)'"): return n+": còn màn hình khóa"
        r=d.adb("install","-r",apk,t=60).stdout.decode()[-20:].strip()
        for f in ("ydl-anh-1.jpg","ydl-anh-2.jpg","ydl-saoluu.json","ydl-lon.json"): d.adb("push","data/"+f,"/sdcard/Download/"+f); d.sh(f"am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Download/{f}")
        d.sh(f"am start -n {PKG}/.ui.MainActivity",20); time.sleep(2)
        ok=d.find("Yomi-Defect List App") is not None; root=d.adb("root").stdout.decode().strip()[:60] if n!="note9" else ""
        return f"{n}: {r} mở={ok} root={root}"
    with ThreadPoolExecutor(3) as p:
        for x in p.map(go,devs().items()): print(x)
