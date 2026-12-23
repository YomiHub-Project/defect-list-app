package com.yomihub.defectlist.core;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Generates self-contained A4-landscape HTML reports matching SPEC_0.0.1 section 4.
 */
public final class ReportHtml {

    public static class RoomSlice {
        public Model.Room room;
        public List<Model.DefectItem> items;

        public RoomSlice() {
            this.items = new ArrayList<Model.DefectItem>();
        }

        public RoomSlice(Model.Room room, List<Model.DefectItem> items) {
            this.room = room;
            this.items = items == null ? new ArrayList<Model.DefectItem>() : items;
        }
    }

    public static class ScopeData {
        public String projectName;
        public String exportDate;
        public List<RoomSlice> rooms = new ArrayList<RoomSlice>();
        public int totalItems;
    }

    private ReportHtml() {
    }

    public static ScopeData buildScope(Model.AppState state, String scope, String searchQuery, String filter) {
        ScopeData data = new ScopeData();
        data.exportDate = Model.today();
        Model.Project p = Model.currentProject(state);
        if (p == null) {
            data.projectName = "";
            return data;
        }
        data.projectName = safe(p.name);
        Model.Room current = Model.currentRoom(state);

        if ("project".equals(scope)) {
            if (p.rooms != null) {
                for (Model.Room r : p.rooms) {
                    if (r == null) {
                        continue;
                    }
                    List<Model.DefectItem> items = r.items == null
                            ? new ArrayList<Model.DefectItem>()
                            : new ArrayList<Model.DefectItem>(r.items);
                    data.rooms.add(new RoomSlice(r, items));
                    data.totalItems += items.size();
                }
            }
        } else if ("filtered".equals(scope)) {
            if (current != null) {
                List<Model.DefectItem> items = Model.filterItems(current, searchQuery, filter);
                data.rooms.add(new RoomSlice(current, items));
                data.totalItems = items.size();
            }
        } else {
            if (current != null) {
                List<Model.DefectItem> items = current.items == null
                        ? new ArrayList<Model.DefectItem>()
                        : new ArrayList<Model.DefectItem>(current.items);
                data.rooms.add(new RoomSlice(current, items));
                data.totalItems = items.size();
            }
        }
        return data;
    }

    public static String generate(ScopeData data, File photosDir) throws IOException {
        if (data == null) {
            throw new IllegalArgumentException("ScopeData không được null");
        }
        String projectName = safe(data.projectName);
        String exportDate = (data.exportDate == null || data.exportDate.isEmpty())
                ? Model.today() : data.exportDate;

        StringBuilder sb = new StringBuilder(8192);
        sb.append("<!doctype html><html lang=\"vi\"><head><meta charset=\"utf-8\">");
        sb.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">");
        sb.append("<title>Danh sách lỗi – ").append(Escaper.html(projectName)).append("</title>");
        sb.append("<style>");
        sb.append("body{font:14px Arial,sans-serif;margin:22px;color:#17323D}");
        sb.append("h1{text-align:center;font-size:24px;color:#152F3A}");
        sb.append("h2{font-size:17px;margin-top:24px;color:#17323D}");
        sb.append("table{border-collapse:collapse;width:100%;table-layout:fixed}");
        sb.append("td,th{border:1px solid #aebcc0;padding:7px;vertical-align:top;overflow-wrap:anywhere}");
        sb.append("th{background:#e6eff1}");
        sb.append("figure{margin:0 0 6px}");
        sb.append("img{width:100%;max-width:225px;height:auto;border-radius:3px}");
        sb.append("figcaption{font-size:11px;color:#667A82}");
        sb.append("tr{break-inside:avoid}");
        sb.append("thead{display:table-header-group}");
        sb.append("button{font:inherit;padding:12px 18px;background:#087F72;color:white;border:0;border-radius:7px}");
        sb.append("@page{size:A4 landscape;margin:12mm}");
        sb.append("@media print{button{display:none}body{margin:0}}");
        sb.append("@media(max-width:650px){body{margin:8px}table{font-size:11px}td,th{padding:3px}}");
        sb.append("</style></head><body>");
        sb.append("<button onclick=\"window.print()\">In / Lưu PDF</button>");
        sb.append("<h1>DANH SÁCH LỖI – DEFECT LIST</h1>");
        sb.append("<p><b>Dự án:</b> ").append(Escaper.html(projectName))
                .append("<br><b>Ngày xuất:</b> ").append(Escaper.html(exportDate))
                .append("<br><b>Tổng số lỗi:</b> ").append(data.totalItems).append("</p>");

        if (data.rooms != null) {
            for (RoomSlice slice : data.rooms) {
                if (slice == null || slice.room == null) {
                    continue;
                }
                Model.Room r = slice.room;
                sb.append("<h2>").append(Escaper.html(safe(r.name)))
                        .append(" – Ngày kiểm tra: ").append(Escaper.html(safe(r.date))).append("</h2>");
                sb.append("<table><thead><tr>")
                        .append("<th style=\"width:8%\">Mã lỗi</th>")
                        .append("<th style=\"width:24%\">Nội dung lỗi / nhà thầu</th>")
                        .append("<th style=\"width:23%\">Ảnh hiện trạng</th>")
                        .append("<th style=\"width:23%\">Ảnh tái kiểm</th>")
                        .append("<th style=\"width:22%\">Kết quả / ghi chú</th>")
                        .append("</tr></thead><tbody>");

                if (slice.items != null) {
                    for (Model.DefectItem item : slice.items) {
                        if (item == null) {
                            continue;
                        }
                        String contractor = (item.contractor == null || item.contractor.isEmpty())
                                ? "—" : item.contractor;
                        sb.append("<tr>");
                        sb.append("<td>").append(Escaper.html(item.code())).append("</td>");
                        sb.append("<td>").append(htmlWithBreaks(item.text))
                                .append("<br><br><b>Nhà thầu:</b> ")
                                .append(Escaper.html(contractor)).append("</td>");
                        sb.append("<td>").append(renderPhotos(item.before, photosDir)).append("</td>");
                        sb.append("<td>").append(renderPhotos(item.after, photosDir)).append("</td>");
                        sb.append("<td><b>").append(Escaper.html(safe(item.status))).append("</b>");
                        if (item.reviewDate != null && !item.reviewDate.isEmpty()) {
                            sb.append("<br>").append(Escaper.html(item.reviewDate));
                        }
                        if (item.note != null && !item.note.isEmpty()) {
                            sb.append("<br>").append(htmlWithBreaks(item.note));
                        }
                        sb.append("</td>");
                        sb.append("</tr>");
                    }
                }
                sb.append("</tbody></table>");
            }
        }
        sb.append("</body></html>");
        return sb.toString();
    }

    private static String renderPhotos(List<Model.PhotoRef> photos, File photosDir) throws IOException {
        if (photos == null || photos.isEmpty()) {
            return "—";
        }
        StringBuilder sb = new StringBuilder();
        for (Model.PhotoRef ph : photos) {
            if (ph == null) {
                continue;
            }
            if (!JsonStore.isSafeBasename(ph.file) || photosDir == null) {
                sb.append("<figure><figcaption>").append(Escaper.html("Không đọc được ảnh"))
                        .append("</figcaption></figure>");
                continue;
            }
            File file = new File(photosDir, ph.file);
            if (!file.exists() || !file.isFile()) {
                sb.append("<figure><figcaption>").append(Escaper.html("Thiếu tệp ảnh: " + ph.file))
                        .append("</figcaption></figure>");
                continue;
            }
            byte[] bytes = JsonStore.readBytesFile(file);
            String subtype = detectMimeSubtype(bytes, ph.file);
            String dataUrl = "data:image/" + subtype + ";base64," + Base64Util.encode(bytes);
            sb.append("<figure><img src=\"").append(Escaper.html(dataUrl))
                    .append("\" alt=\"Ảnh lỗi\"><figcaption>")
                    .append(Escaper.html(safe(ph.date)))
                    .append("</figcaption></figure>");
        }
        return sb.length() == 0 ? "—" : sb.toString();
    }

    private static String htmlWithBreaks(String s) {
        String escaped = Escaper.html(safe(s));
        return escaped.replace("\r\n", "<br>").replace("\n", "<br>").replace("\r", "<br>");
    }

    static String detectMimeSubtype(byte[] bytes, String fileName) {
        if (bytes != null && bytes.length >= 12) {
            if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47) {
                return "png";
            }
            if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
                return "jpeg";
            }
            if (bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
                return "webp";
            }
        }
        if (fileName != null) {
            String lower = fileName.toLowerCase(Locale.US);
            if (lower.endsWith(".png")) {
                return "png";
            }
            if (lower.endsWith(".webp")) {
                return "webp";
            }
        }
        return "jpeg";
    }

    static String extensionForSubtype(String subtype) {
        if ("png".equals(subtype)) {
            return "png";
        }
        if ("webp".equals(subtype)) {
            return "webp";
        }
        return "jpg";
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
