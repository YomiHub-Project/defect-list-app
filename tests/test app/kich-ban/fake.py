"""Dữ liệu giả cho kiểm thử: ảnh vẽ bằng máy và bản sao lưu JSON v1."""
import base64, io, json, os, random, sys
from PIL import Image, ImageDraw, ImageFont
random.seed(1)
def photo(title, w=2400, h=1800, orient=None):
    im=Image.new("RGB",(w,h),(214,206,192)); d=ImageDraw.Draw(im)
    for y in range(0,h,150):
        for x in range(-(y//150%2)*150,w,300): c=random.randint(-9,9); d.rectangle([x+4,y+4,x+296,y+146],fill=(206+c,196+c,180+c))
    x,y=w*.2,h*.2
    for _ in range(60): nx,ny=x+random.randint(5,40),y+random.randint(-10,30); d.line([x,y,nx,ny],fill=(70,60,55),width=9); x,y=nx,ny
    f=ImageFont.truetype("arialbd.ttf",120); d.rectangle([0,h-230,w,h],fill=(21,47,58)); d.text((60,h-190),"ẢNH GIẢ LẬP – "+title,font=f,fill="white")
    b=io.BytesIO(); ex=im.getexif()
    if orient: im=im.transpose(Image.ROTATE_90); ex[274]=orient     # 6: phải xoay 90° mới đứng đúng
    im.save(b,"JPEG",quality=80,exif=ex); return b.getvalue()
def backup(per_item=1, items=12):
    n=[0]
    def nid(p): n[0]+=1; return f"{p}-{n[0]:04d}"
    def ph(t): im=Image.open(io.BytesIO(photo(t,1600,1200))); b=io.BytesIO(); im.save(b,"JPEG",quality=82); return {"id":nid("anh"),"data":"data:image/jpeg;base64,"+base64.b64encode(b.getvalue()).decode(),"date":"2026-12-23"}
    T=["Hở len chân tường","Bong mép giấy dán tường","Nẹp WC chưa hoàn thiện","Sơn trần loang màu","Gạch nền bộp, kêu rỗng","Khe cửa sổ thấm nước","=SUM(1,2) <b>ký tự đặc biệt</b> & \"nháy\"","Ổ cắm lệch cao độ","Ron cửa kính hở","Lan can lỏng bu lông","Thiếu nắp thoát sàn","Trần thạch cao nứt"]
    St=["Chưa xử lý","Đã xử lý","Tái kiểm đạt","Tái kiểm chưa đạt"]; C=["Văn Lang","Avalno","Gia An",""]
    def room(name,k): 
        its=[]
        for i in range(k):
            s=St[i%4]; its.append({"id":nid("loi"),"number":i+1,"text":T[i%12],"status":s,"contractor":C[i%4],"note":"Hẹn kiểm lại\nchiều thứ Sáu" if i%3==0 else "","before":[ph(f"{name} DF{i+1:03d}") for _ in range(per_item)],"after":[ph(f"Tái kiểm DF{i+1:03d}")] if s.startswith("Tái") else [],"reviewDate":"2026-12-23" if s.startswith("Tái") else ""})
        return {"id":nid("kv"),"name":name,"date":"2026-12-23","draft":"","next":k+3,"items":its}
    p1={"id":nid("da"),"name":"Dự án thử nghiệm A","rooms":[room("Tầng 1 – Sảnh",items),room("Tầng 2 / P.201",3)]}; p2={"id":nid("da"),"name":"Nhà mẫu B","rooms":[room("Khu vực chung",0)]}
    return json.dumps({"version":1,"projects":[p1,p2],"projectId":p1["id"],"roomId":p1["rooms"][0]["id"]},ensure_ascii=False)
if __name__=="__main__":
    o=sys.argv[1]; os.makedirs(o,exist_ok=True)
    open(o+"/ydl-anh-1.jpg","wb").write(photo("Ảnh ngang")); open(o+"/ydl-anh-2.jpg","wb").write(photo("Ảnh dọc EXIF",1800,2400,6))
    open(o+"/ydl-saoluu.json","w",encoding="utf-8").write(backup()); open(o+"/ydl-lon.json","w",encoding="utf-8").write(backup(12,12))
    print({f:os.path.getsize(o+"/"+f)//1024 for f in os.listdir(o)})
