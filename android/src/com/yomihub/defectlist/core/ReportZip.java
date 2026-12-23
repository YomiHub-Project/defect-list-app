package com.yomihub.defectlist.core;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Generates a ZIP archive containing HTML report, XLSX report, and organized photos:
 * Defect-list-&lt;date&gt;.html, Defect-list-&lt;date&gt;.xlsx, photos/&lt;safeRoomName&gt;/DF001_hien_trang_1.jpg...
 */
public final class ReportZip {

    private ReportZip() {
    }

    public static void generate(ReportHtml.ScopeData data, File photosDir, File outFile) throws IOException {
        if (data == null) {
            throw new IllegalArgumentException("ScopeData không được null");
        }
        if (outFile == null) {
            throw new IllegalArgumentException("outFile không được null");
        }
        File parent = outFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Không tạo được thư mục xuất: " + parent.getAbsolutePath());
        }

        String date = (data.exportDate == null || data.exportDate.isEmpty())
                ? Model.today() : Escaper.safeFilenamePart(data.exportDate);
        String htmlName = "Defect-list-" + date + ".html";
        String xlsxName = "Defect-list-" + date + ".xlsx";

        String htmlContent = ReportHtml.generate(data, photosDir);
        byte[] xlsxBytes = ReportXlsx.generateBytes(data, photosDir);

        FileOutputStream fos = new FileOutputStream(outFile, false);
        ZipOutputStream zos = new ZipOutputStream(fos);
        try {
            putEntry(zos, htmlName, htmlContent.getBytes(JsonStore.UTF_8));
            putEntry(zos, xlsxName, xlsxBytes);

            Set<String> usedRoomDirs = new HashSet<String>();
            if (data.rooms != null) {
                for (ReportHtml.RoomSlice slice : data.rooms) {
                    if (slice == null || slice.room == null) {
                        continue;
                    }
                    String baseDir = Escaper.safeFilenamePart(slice.room.name);
                    String roomDir = baseDir;
                    int n = 2;
                    while (usedRoomDirs.contains(roomDir.toLowerCase(Locale.US))) {
                        roomDir = baseDir + "_" + n;
                        n++;
                    }
                    usedRoomDirs.add(roomDir.toLowerCase(Locale.US));

                    if (slice.items == null) {
                        continue;
                    }
                    for (Model.DefectItem item : slice.items) {
                        if (item == null) {
                            continue;
                        }
                        writePhotos(zos, photosDir, roomDir, item.code(), "hien_trang", item.before);
                        writePhotos(zos, photosDir, roomDir, item.code(), "tai_kiem", item.after);
                    }
                }
            }
            zos.finish();
        } finally {
            try {
                zos.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static void writePhotos(ZipOutputStream zos,
                                    File photosDir,
                                    String roomDir,
                                    String code,
                                    String kind,
                                    List<Model.PhotoRef> photos) throws IOException {
        if (photos == null || photos.isEmpty() || photosDir == null) {
            return;
        }
        int idx = 1;
        for (Model.PhotoRef ph : photos) {
            if (ph == null || !JsonStore.isSafeBasename(ph.file)) {
                continue;
            }
            File f = new File(photosDir, ph.file);
            if (!f.exists() || !f.isFile()) {
                continue;
            }
            byte[] bytes = JsonStore.readBytesFile(f);
            String subtype = ReportHtml.detectMimeSubtype(bytes, ph.file);
            String ext = ReportHtml.extensionForSubtype(subtype);
            String entryName = "photos/" + roomDir + "/" + code + "_" + kind + "_" + idx + "." + ext;
            putEntry(zos, entryName, bytes);
            idx++;
        }
    }

    private static void putEntry(ZipOutputStream zos, String name, byte[] bytes) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        zos.putNextEntry(entry);
        zos.write(bytes);
        zos.closeEntry();
    }
}
