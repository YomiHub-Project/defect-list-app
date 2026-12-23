package com.yomihub.defectlist.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Pure Java OOXML (.xlsx) report generator with embedded images (no external libs).
 * Every text cell uses inlineStr so values beginning with '=', '+', '-', '@' remain literal strings.
 */
public final class ReportXlsx {

    private static final long EMU_PER_PX = 9525L;
    private static final long EMU_PER_PT = 12700L;
    private static final long MAX_IMG_WIDTH_EMU = 195L * EMU_PER_PX;  // ~205px inside 32-char column
    private static final long MAX_IMG_HEIGHT_EMU = 140L * EMU_PER_PX; // ~140px tall per photo
    private static final long IMG_OFFSET_X_EMU = 6L * EMU_PER_PX;
    private static final long IMG_OFFSET_Y_EMU = 6L * EMU_PER_PX;
    private static final long IMG_GAP_EMU = 6L * EMU_PER_PX;
    private static final double MAX_ROW_HEIGHT_PT = 405.0;            // Excel max is 409pt
    private static final double DEFAULT_ROW_HEIGHT_PT = 24.0;
    private static final int HEADER_ROW_1BASED = 5;

    private static class MediaAsset {
        final String partName;   // e.g. "xl/media/image1.jpg"
        final String relTarget;  // e.g. "../media/image1.jpg"
        final String ext;        // e.g. "jpg"
        final byte[] bytes;
        final int widthPx;
        final int heightPx;

        MediaAsset(String partName, String relTarget, String ext, byte[] bytes, int widthPx, int heightPx) {
            this.partName = partName;
            this.relTarget = relTarget;
            this.ext = ext;
            this.bytes = bytes;
            this.widthPx = widthPx;
            this.heightPx = heightPx;
        }
    }

    private static class PlacedImage {
        final String relId;
        final int col0;
        final int row0;
        final long colOffEmu;
        final long rowOffEmu;
        final long cxEmu;
        final long cyEmu;
        final int picId;
        final String name;

        PlacedImage(String relId, int col0, int row0, long colOffEmu, long rowOffEmu,
                    long cxEmu, long cyEmu, int picId, String name) {
            this.relId = relId;
            this.col0 = col0;
            this.row0 = row0;
            this.colOffEmu = colOffEmu;
            this.rowOffEmu = rowOffEmu;
            this.cxEmu = cxEmu;
            this.cyEmu = cyEmu;
            this.picId = picId;
            this.name = name;
        }
    }

    private static class SheetModel {
        final int index1;
        final String name;
        final String xml;
        final String drawingXml;
        final String drawingRelsXml;
        final boolean hasDrawing;

        SheetModel(int index1, String name, String xml, String drawingXml, String drawingRelsXml) {
            this.index1 = index1;
            this.name = name;
            this.xml = xml;
            this.drawingXml = drawingXml;
            this.drawingRelsXml = drawingRelsXml;
            this.hasDrawing = drawingXml != null;
        }
    }

    private ReportXlsx() {
    }

    public static void generate(ReportHtml.ScopeData data, File photosDir, File outFile) throws IOException {
        if (outFile == null) {
            throw new IllegalArgumentException("outFile không được null");
        }
        File parent = outFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Không tạo được thư mục xuất: " + parent.getAbsolutePath());
        }
        byte[] xlsxBytes = generateBytes(data, photosDir);
        FileOutputStream fos = new FileOutputStream(outFile, false);
        try {
            fos.write(xlsxBytes);
            fos.flush();
            fos.getFD().sync();
        } finally {
            try {
                fos.close();
            } catch (IOException ignored) {
            }
        }
    }

    static byte[] generateBytes(ReportHtml.ScopeData data, File photosDir) throws IOException {
        if (data == null) {
            throw new IllegalArgumentException("ScopeData không được null");
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream(16384);
        writeZip(data, photosDir, baos);
        return baos.toByteArray();
    }

    private static void writeZip(ReportHtml.ScopeData data, File photosDir, OutputStream out) throws IOException {
        String projectName = safe(data.projectName);
        String exportDate = (data.exportDate == null || data.exportDate.isEmpty())
                ? Model.today() : data.exportDate;

        List<MediaAsset> mediaList = new ArrayList<MediaAsset>();
        Map<String, MediaAsset> mediaByFile = new HashMap<String, MediaAsset>();
        Set<String> usedMediaExts = new LinkedHashSet<String>();

        List<ReportHtml.RoomSlice> slices = data.rooms;
        if (slices == null || slices.isEmpty()) {
            slices = new ArrayList<ReportHtml.RoomSlice>();
            ReportHtml.RoomSlice emptySlice = new ReportHtml.RoomSlice(Model.makeRoom("Khu vực"), new ArrayList<Model.DefectItem>());
            slices.add(emptySlice);
        }

        Set<String> usedSheetNames = new HashSet<String>();
        List<SheetModel> sheets = new ArrayList<SheetModel>();
        int nextPicId = 1;

        for (int sIdx = 0; sIdx < slices.size(); sIdx++) {
            ReportHtml.RoomSlice slice = slices.get(sIdx);
            if (slice == null || slice.room == null) {
                continue;
            }
            int sheetIndex1 = sheets.size() + 1;
            String sheetName = Escaper.sanitizeSheetName(slice.room.name, usedSheetNames);

            Map<String, String> drawingRelByMediaPart = new LinkedHashMap<String, String>();
            List<PlacedImage> placedImages = new ArrayList<PlacedImage>();
            List<String> sheetRowXml = new ArrayList<String>();

            // Header / metadata rows (1..5)
            sheetRowXml.add(buildMergedSingleRow(1, "DANH SÁCH LỖI – DEFECT LIST", 1, 30.0));
            String meta = "Dự án: " + projectName + "   |   Ngày xuất: " + exportDate
                    + "   |   Tổng số lỗi: " + data.totalItems;
            sheetRowXml.add(buildMergedSingleRow(2, meta, 2, 20.0));
            String roomMeta = "Khu vực: " + safe(slice.room.name) + " – Ngày kiểm tra: "
                    + safe(slice.room.date) + "   |   Số lỗi khu vực: " + slice.items.size();
            sheetRowXml.add(buildMergedSingleRow(3, roomMeta, 2, 20.0));
            sheetRowXml.add("<row r=\"4\" ht=\"8\" customHeight=\"1\"/>");
            sheetRowXml.add(buildTableHeaderRow(HEADER_ROW_1BASED));

            int currentRow1 = HEADER_ROW_1BASED + 1;
            for (int ii = 0; ii < slice.items.size(); ii++) {
                Model.DefectItem item = slice.items.get(ii);
                if (item == null) {
                    continue;
                }
                int row0 = currentRow1 - 1;

                List<MediaAsset> beforeAssets = loadAssets(item.before, photosDir, mediaByFile, mediaList, usedMediaExts);
                List<MediaAsset> afterAssets = loadAssets(item.after, photosDir, mediaByFile, mediaList, usedMediaExts);

                int maxPhotoCount = Math.max(beforeAssets.size(), afterAssets.size());
                long perPhotoMaxH = computePerPhotoMaxHeightEmu(maxPhotoCount);

                long beforeStackH = placePhotoStack(beforeAssets, 2, row0, item.code() + "_HT", perPhotoMaxH,
                        drawingRelByMediaPart, placedImages, nextPicId);
                nextPicId += beforeAssets.size();
                long afterStackH = placePhotoStack(afterAssets, 3, row0, item.code() + "_TK", perPhotoMaxH,
                        drawingRelByMediaPart, placedImages, nextPicId);
                nextPicId += afterAssets.size();

                long maxStackEmu = Math.max(beforeStackH, afterStackH);
                double imgHeightPt = maxStackEmu > 0 ? ((double) maxStackEmu / EMU_PER_PT) + 10.0 : 0.0;

                String contractor = (item.contractor == null || item.contractor.isEmpty()) ? "—" : item.contractor;
                String colB = safe(item.text) + "\n\nNhà thầu: " + contractor;
                String colC = buildPhotoCellText(item.before, beforeAssets.size());
                String colD = buildPhotoCellText(item.after, afterAssets.size());

                StringBuilder colESb = new StringBuilder();
                colESb.append(safe(item.status));
                if (item.reviewDate != null && !item.reviewDate.isEmpty()) {
                    colESb.append('\n').append(item.reviewDate);
                }
                if (item.note != null && !item.note.isEmpty()) {
                    colESb.append('\n').append(item.note);
                }
                String colE = colESb.toString();

                int textLines = Math.max(estimateLines(colB, 30), estimateLines(colE, 26));
                double textHeightPt = Math.max(DEFAULT_ROW_HEIGHT_PT, textLines * 14.5 + 10.0);
                double rowHeightPt = Math.min(MAX_ROW_HEIGHT_PT, Math.max(imgHeightPt, textHeightPt));

                int statusStyle = 4;
                if (Model.STATUS_PASS.equals(item.status)) {
                    statusStyle = 6;
                } else if (Model.STATUS_FAIL.equals(item.status)) {
                    statusStyle = 7;
                }

                StringBuilder row = new StringBuilder(512);
                row.append("<row r=\"").append(currentRow1).append("\" ht=\"")
                        .append(String.format(Locale.US, "%.1f", Double.valueOf(rowHeightPt)))
                        .append("\" customHeight=\"1\">");
                row.append(inlineStrCell("A" + currentRow1, item.code(), 5));
                row.append(inlineStrCell("B" + currentRow1, colB, 4));
                row.append(inlineStrCell("C" + currentRow1, colC, beforeAssets.isEmpty() ? 5 : 4));
                row.append(inlineStrCell("D" + currentRow1, colD, afterAssets.isEmpty() ? 5 : 4));
                row.append(inlineStrCell("E" + currentRow1, colE, statusStyle));
                row.append("</row>");
                sheetRowXml.add(row.toString());
                currentRow1++;
            }

            boolean hasDrawing = !placedImages.isEmpty();
            String sheetXml = buildSheetXml(sheetRowXml, hasDrawing);
            String drawingXml = hasDrawing ? buildDrawingXml(placedImages) : null;
            String drawingRelsXml = hasDrawing ? buildDrawingRelsXml(drawingRelByMediaPart) : null;
            sheets.add(new SheetModel(sheetIndex1, sheetName, sheetXml, drawingXml, drawingRelsXml));
        }

        ZipOutputStream zos = new ZipOutputStream(out);
        try {
            putUtf8Entry(zos, "[Content_Types].xml", buildContentTypesXml(sheets, usedMediaExts));
            putUtf8Entry(zos, "_rels/.rels", buildRootRelsXml());
            putUtf8Entry(zos, "xl/workbook.xml", buildWorkbookXml(sheets));
            putUtf8Entry(zos, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sheets));
            putUtf8Entry(zos, "xl/styles.xml", buildStylesXml());

            for (SheetModel sm : sheets) {
                putUtf8Entry(zos, "xl/worksheets/sheet" + sm.index1 + ".xml", sm.xml);
                if (sm.hasDrawing) {
                    putUtf8Entry(zos, "xl/worksheets/_rels/sheet" + sm.index1 + ".xml.rels",
                            buildSheetRelsXml(sm.index1));
                    putUtf8Entry(zos, "xl/drawings/drawing" + sm.index1 + ".xml", sm.drawingXml);
                    putUtf8Entry(zos, "xl/drawings/_rels/drawing" + sm.index1 + ".xml.rels", sm.drawingRelsXml);
                }
            }
            for (MediaAsset asset : mediaList) {
                putBinaryEntry(zos, asset.partName, asset.bytes);
            }
            zos.finish();
        } finally {
            try {
                zos.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static List<MediaAsset> loadAssets(List<Model.PhotoRef> refs,
                                               File photosDir,
                                               Map<String, MediaAsset> mediaByFile,
                                               List<MediaAsset> mediaList,
                                               Set<String> usedMediaExts) {
        List<MediaAsset> out = new ArrayList<MediaAsset>();
        if (refs == null || refs.isEmpty() || photosDir == null) {
            return out;
        }
        for (Model.PhotoRef ph : refs) {
            if (ph == null || !JsonStore.isSafeBasename(ph.file)) {
                continue;
            }
            MediaAsset existing = mediaByFile.get(ph.file);
            if (existing != null) {
                out.add(existing);
                continue;
            }
            File f = new File(photosDir, ph.file);
            if (!f.exists() || !f.isFile()) {
                continue;
            }
            try {
                byte[] bytes = JsonStore.readBytesFile(f);
                String subtype = ReportHtml.detectMimeSubtype(bytes, ph.file);
                String ext = ReportHtml.extensionForSubtype(subtype);
                int[] dims = readImageDimensions(bytes);
                int num = mediaList.size() + 1;
                String partName = "xl/media/image" + num + "." + ext;
                String relTarget = "../media/image" + num + "." + ext;
                MediaAsset asset = new MediaAsset(partName, relTarget, ext, bytes, dims[0], dims[1]);
                mediaByFile.put(ph.file, asset);
                mediaList.add(asset);
                usedMediaExts.add(ext);
                out.add(asset);
            } catch (IOException ignored) {
            }
        }
        return out;
    }

    private static long computePerPhotoMaxHeightEmu(int count) {
        if (count <= 1) {
            return MAX_IMG_HEIGHT_EMU;
        }
        long availableEmu = (long) ((MAX_ROW_HEIGHT_PT - 14.0) * EMU_PER_PT);
        long gapsEmu = (count - 1L) * IMG_GAP_EMU;
        long perPhoto = (availableEmu - gapsEmu) / count;
        return Math.max(40L * EMU_PER_PX, Math.min(MAX_IMG_HEIGHT_EMU, perPhoto));
    }

    private static long placePhotoStack(List<MediaAsset> assets,
                                        int col0,
                                        int row0,
                                        String namePrefix,
                                        long perPhotoMaxH,
                                        Map<String, String> drawingRelByMediaPart,
                                        List<PlacedImage> placedImages,
                                        int startPicId) {
        if (assets.isEmpty()) {
            return 0L;
        }
        long yOff = IMG_OFFSET_Y_EMU;
        for (int i = 0; i < assets.size(); i++) {
            MediaAsset asset = assets.get(i);
            String relId = drawingRelByMediaPart.get(asset.relTarget);
            if (relId == null) {
                relId = "rId" + (drawingRelByMediaPart.size() + 1);
                drawingRelByMediaPart.put(asset.relTarget, relId);
            }
            long[] size = fitAspectRatio(asset.widthPx, asset.heightPx, MAX_IMG_WIDTH_EMU, perPhotoMaxH);
            placedImages.add(new PlacedImage(relId, col0, row0, IMG_OFFSET_X_EMU, yOff,
                    size[0], size[1], startPicId + i, namePrefix + "_" + (i + 1)));
            yOff += size[1];
            if (i < assets.size() - 1) {
                yOff += IMG_GAP_EMU;
            }
        }
        return yOff;
    }

    private static long[] fitAspectRatio(int wPx, int hPx, long maxW, long maxH) {
        double w = wPx > 0 ? wPx : 400.0;
        double h = hPx > 0 ? hPx : 300.0;
        double scaleW = maxW / w;
        double scaleH = maxH / h;
        double scale = Math.min(scaleW, scaleH);
        long cx = Math.max(1L, Math.round(w * scale));
        long cy = Math.max(1L, Math.round(h * scale));
        return new long[]{cx, cy};
    }

    private static String buildPhotoCellText(List<Model.PhotoRef> refs, int loadedCount) {
        if (refs == null || refs.isEmpty()) {
            return "—";
        }
        if (loadedCount == 0) {
            return "Thiếu tệp ảnh";
        }
        return "";
    }

    private static String buildMergedSingleRow(int rowNum, String text, int style, double heightPt) {
        return "<row r=\"" + rowNum + "\" ht=\""
                + String.format(Locale.US, "%.1f", Double.valueOf(heightPt))
                + "\" customHeight=\"1\">"
                + inlineStrCell("A" + rowNum, text, style)
                + "<c r=\"B" + rowNum + "\" s=\"" + style + "\"/>"
                + "<c r=\"C" + rowNum + "\" s=\"" + style + "\"/>"
                + "<c r=\"D" + rowNum + "\" s=\"" + style + "\"/>"
                + "<c r=\"E" + rowNum + "\" s=\"" + style + "\"/>"
                + "</row>";
    }

    private static String buildTableHeaderRow(int rowNum) {
        return "<row r=\"" + rowNum + "\" ht=\"28\" customHeight=\"1\">"
                + inlineStrCell("A" + rowNum, "Mã lỗi", 3)
                + inlineStrCell("B" + rowNum, "Nội dung lỗi / nhà thầu", 3)
                + inlineStrCell("C" + rowNum, "Ảnh hiện trạng", 3)
                + inlineStrCell("D" + rowNum, "Ảnh tái kiểm", 3)
                + inlineStrCell("E" + rowNum, "Kết quả / ghi chú", 3)
                + "</row>";
    }

    private static String inlineStrCell(String ref, String text, int styleIndex) {
        String escaped = Escaper.xml(safe(text));
        return "<c r=\"" + ref + "\" s=\"" + styleIndex + "\" t=\"inlineStr\"><is><t xml:space=\"preserve\">"
                + escaped + "</t></is></c>";
    }

    private static int estimateLines(String text, int charsPerLine) {
        if (text == null || text.isEmpty()) {
            return 1;
        }
        int lines = 0;
        String[] parts = text.split("\\r?\\n", -1);
        for (int i = 0; i < parts.length; i++) {
            int len = parts[i].length();
            lines += Math.max(1, (len + charsPerLine - 1) / charsPerLine);
        }
        return Math.max(1, lines);
    }

    private static String buildSheetXml(List<String> rows, boolean hasDrawing) {
        StringBuilder sb = new StringBuilder(4096);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"")
                .append(" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">");
        sb.append("<sheetPr><pageSetUpPr fitToPage=\"1\"/></sheetPr>");
        sb.append("<sheetViews><sheetView workbookViewId=\"0\"/></sheetViews>");
        sb.append("<sheetFormatPr defaultRowHeight=\"20\"/>");
        sb.append("<cols>");
        sb.append("<col min=\"1\" max=\"1\" width=\"11\" customWidth=\"1\"/>");
        sb.append("<col min=\"2\" max=\"2\" width=\"34\" customWidth=\"1\"/>");
        sb.append("<col min=\"3\" max=\"3\" width=\"32\" customWidth=\"1\"/>");
        sb.append("<col min=\"4\" max=\"4\" width=\"32\" customWidth=\"1\"/>");
        sb.append("<col min=\"5\" max=\"5\" width=\"30\" customWidth=\"1\"/>");
        sb.append("</cols>");
        sb.append("<sheetData>");
        for (String r : rows) {
            sb.append(r);
        }
        sb.append("</sheetData>");
        sb.append("<mergeCells count=\"3\">")
                .append("<mergeCell ref=\"A1:E1\"/>")
                .append("<mergeCell ref=\"A2:E2\"/>")
                .append("<mergeCell ref=\"A3:E3\"/>")
                .append("</mergeCells>");
        sb.append("<pageMargins left=\"0.35\" right=\"0.35\" top=\"0.4\" bottom=\"0.4\" header=\"0.2\" footer=\"0.2\"/>");
        sb.append("<pageSetup paperSize=\"9\" orientation=\"landscape\" fitToWidth=\"1\" fitToHeight=\"0\"/>");
        if (hasDrawing) {
            sb.append("<drawing r:id=\"rId1\"/>");
        }
        sb.append("</worksheet>");
        return sb.toString();
    }

    private static String buildDrawingXml(List<PlacedImage> images) {
        StringBuilder sb = new StringBuilder(2048);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<xdr:wsDr xmlns:xdr=\"http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing\"")
                .append(" xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\"")
                .append(" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">");
        for (PlacedImage img : images) {
            sb.append("<xdr:oneCellAnchor>");
            sb.append("<xdr:from>")
                    .append("<xdr:col>").append(img.col0).append("</xdr:col>")
                    .append("<xdr:colOff>").append(img.colOffEmu).append("</xdr:colOff>")
                    .append("<xdr:row>").append(img.row0).append("</xdr:row>")
                    .append("<xdr:rowOff>").append(img.rowOffEmu).append("</xdr:rowOff>")
                    .append("</xdr:from>");
            sb.append("<xdr:ext cx=\"").append(img.cxEmu).append("\" cy=\"").append(img.cyEmu).append("\"/>");
            sb.append("<xdr:pic>");
            sb.append("<xdr:nvPicPr>")
                    .append("<xdr:cNvPr id=\"").append(img.picId)
                    .append("\" name=\"").append(Escaper.xml(img.name)).append("\"/>")
                    .append("<xdr:cNvPicPr><a:picLocks noChangeAspect=\"1\"/></xdr:cNvPicPr>")
                    .append("</xdr:nvPicPr>");
            sb.append("<xdr:blipFill>")
                    .append("<a:blip r:embed=\"").append(img.relId).append("\"/>")
                    .append("<a:stretch><a:fillRect/></a:stretch>")
                    .append("</xdr:blipFill>");
            sb.append("<xdr:spPr>")
                    .append("<a:xfrm><a:off x=\"0\" y=\"0\"/>")
                    .append("<a:ext cx=\"").append(img.cxEmu).append("\" cy=\"").append(img.cyEmu).append("\"/></a:xfrm>")
                    .append("<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom>")
                    .append("</xdr:spPr>");
            sb.append("</xdr:pic>");
            sb.append("<xdr:clientData/>");
            sb.append("</xdr:oneCellAnchor>");
        }
        sb.append("</xdr:wsDr>");
        return sb.toString();
    }

    private static String buildDrawingRelsXml(Map<String, String> relByTarget) {
        StringBuilder sb = new StringBuilder(512);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
        for (Map.Entry<String, String> entry : relByTarget.entrySet()) {
            sb.append("<Relationship Id=\"").append(entry.getValue())
                    .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\"")
                    .append(" Target=\"").append(Escaper.xml(entry.getKey())).append("\"/>");
        }
        sb.append("</Relationships>");
        return sb.toString();
    }

    private static String buildSheetRelsXml(int sheetIndex1) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\""
                + " Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing\""
                + " Target=\"../drawings/drawing" + sheetIndex1 + ".xml\"/>"
                + "</Relationships>";
    }

    private static String buildContentTypesXml(List<SheetModel> sheets, Set<String> usedMediaExts) {
        StringBuilder sb = new StringBuilder(1024);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">");
        sb.append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>");
        sb.append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>");
        for (String ext : usedMediaExts) {
            String ct = "image/jpeg";
            if ("png".equals(ext)) {
                ct = "image/png";
            } else if ("webp".equals(ext)) {
                ct = "image/webp";
            }
            sb.append("<Default Extension=\"").append(ext).append("\" ContentType=\"").append(ct).append("\"/>");
        }
        sb.append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>");
        sb.append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");
        for (SheetModel sm : sheets) {
            sb.append("<Override PartName=\"/xl/worksheets/sheet").append(sm.index1)
                    .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
            if (sm.hasDrawing) {
                sb.append("<Override PartName=\"/xl/drawings/drawing").append(sm.index1)
                        .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.drawing+xml\"/>");
            }
        }
        sb.append("</Types>");
        return sb.toString();
    }

    private static String buildRootRelsXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\""
                + " Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\""
                + " Target=\"xl/workbook.xml\"/>"
                + "</Relationships>";
    }

    private static String buildWorkbookXml(List<SheetModel> sheets) {
        StringBuilder sb = new StringBuilder(1024);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"")
                .append(" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">");
        sb.append("<sheets>");
        for (SheetModel sm : sheets) {
            sb.append("<sheet name=\"").append(Escaper.xml(sm.name))
                    .append("\" sheetId=\"").append(sm.index1)
                    .append("\" r:id=\"rId").append(sm.index1).append("\"/>");
        }
        sb.append("</sheets>");
        sb.append("<definedNames>");
        for (int i = 0; i < sheets.size(); i++) {
            SheetModel sm = sheets.get(i);
            String quoted = "'" + sm.name.replace("'", "''") + "'";
            sb.append("<definedName name=\"_xlnm.Print_Titles\" localSheetId=\"").append(i).append("\">")
                    .append(Escaper.xml(quoted)).append("!$").append(HEADER_ROW_1BASED)
                    .append(":$").append(HEADER_ROW_1BASED).append("</definedName>");
        }
        sb.append("</definedNames>");
        sb.append("</workbook>");
        return sb.toString();
    }

    private static String buildWorkbookRelsXml(List<SheetModel> sheets) {
        StringBuilder sb = new StringBuilder(1024);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
        for (SheetModel sm : sheets) {
            sb.append("<Relationship Id=\"rId").append(sm.index1)
                    .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\"")
                    .append(" Target=\"worksheets/sheet").append(sm.index1).append(".xml\"/>");
        }
        int stylesId = sheets.size() + 1;
        sb.append("<Relationship Id=\"rId").append(stylesId)
                .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\"")
                .append(" Target=\"styles.xml\"/>");
        sb.append("</Relationships>");
        return sb.toString();
    }

    private static String buildStylesXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<fonts count=\"5\">"
                + "<font><sz val=\"10\"/><name val=\"Arial\"/><color rgb=\"FF17323D\"/></font>"
                + "<font><b/><sz val=\"16\"/><name val=\"Arial\"/><color rgb=\"FF152F3A\"/></font>"
                + "<font><b/><sz val=\"10\"/><name val=\"Arial\"/><color rgb=\"FF17323D\"/></font>"
                + "<font><b/><sz val=\"10\"/><name val=\"Arial\"/><color rgb=\"FF087F72\"/></font>"
                + "<font><b/><sz val=\"10\"/><name val=\"Arial\"/><color rgb=\"FFB04441\"/></font>"
                + "</fonts>"
                + "<fills count=\"3\">"
                + "<fill><patternFill patternType=\"none\"/></fill>"
                + "<fill><patternFill patternType=\"gray125\"/></fill>"
                + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFE6EFF1\"/><bgColor indexed=\"64\"/></patternFill></fill>"
                + "</fills>"
                + "<borders count=\"2\">"
                + "<border><left/><right/><top/><bottom/><diagonal/></border>"
                + "<border>"
                + "<left style=\"thin\"><color rgb=\"FFAEBCC0\"/></left>"
                + "<right style=\"thin\"><color rgb=\"FFAEBCC0\"/></right>"
                + "<top style=\"thin\"><color rgb=\"FFAEBCC0\"/></top>"
                + "<bottom style=\"thin\"><color rgb=\"FFAEBCC0\"/></bottom>"
                + "<diagonal/>"
                + "</border>"
                + "</borders>"
                + "<cellStyleXfs count=\"1\">"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/>"
                + "</cellStyleXfs>"
                + "<cellXfs count=\"8\">"
                // 0: default
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
                // 1: title
                + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf>"
                // 2: metadata
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyAlignment=\"1\"><alignment horizontal=\"left\" vertical=\"center\" wrapText=\"1\"/></xf>"
                // 3: table header
                + "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"2\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf>"
                // 4: body cell
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"left\" vertical=\"top\" wrapText=\"1\"/></xf>"
                // 5: body cell centered (code / dash)
                + "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"top\" wrapText=\"1\"/></xf>"
                // 6: status passed
                + "<xf numFmtId=\"0\" fontId=\"3\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"left\" vertical=\"top\" wrapText=\"1\"/></xf>"
                // 7: status failed
                + "<xf numFmtId=\"0\" fontId=\"4\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"left\" vertical=\"top\" wrapText=\"1\"/></xf>"
                + "</cellXfs>"
                + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>"
                + "</styleSheet>";
    }

    /**
     * Reads JPEG, PNG, or WebP pixel dimensions directly from header bytes.
     * Falls back to 400x300 if format cannot be parsed.
     */
    static int[] readImageDimensions(byte[] data) {
        if (data != null && data.length >= 24) {
            // PNG
            if ((data[0] & 0xFF) == 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47
                    && data[4] == 0x0D && data[5] == 0x0A && data[6] == 0x1A && data[7] == 0x0A) {
                int w = readInt32BE(data, 16);
                int h = readInt32BE(data, 20);
                if (w > 0 && h > 0) {
                    return new int[]{w, h};
                }
            }
            // JPEG
            if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8) {
                int[] jpg = readJpegDimensions(data);
                if (jpg != null) {
                    return jpg;
                }
            }
            // WEBP
            if (data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                    && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
                int[] webp = readWebpDimensions(data);
                if (webp != null) {
                    return webp;
                }
            }
        }
        return new int[]{400, 300};
    }

    private static int[] readJpegDimensions(byte[] data) {
        int i = 2;
        int len = data.length;
        while (i + 1 < len) {
            if ((data[i] & 0xFF) != 0xFF) {
                return null;
            }
            while (i < len && (data[i] & 0xFF) == 0xFF) {
                i++;
            }
            if (i >= len) {
                return null;
            }
            int marker = data[i++] & 0xFF;
            if (marker == 0xD9 || marker == 0xDA) {
                return null;
            }
            if (marker == 0x01 || (marker >= 0xD0 && marker <= 0xD8)) {
                continue;
            }
            if (i + 1 >= len) {
                return null;
            }
            int segLen = readUInt16BE(data, i);
            if (segLen < 2 || i + segLen > len) {
                return null;
            }
            if (isSofMarker(marker) && segLen >= 7) {
                int h = readUInt16BE(data, i + 3);
                int w = readUInt16BE(data, i + 5);
                if (w > 0 && h > 0) {
                    return new int[]{w, h};
                }
            }
            i += segLen;
        }
        return null;
    }

    private static boolean isSofMarker(int m) {
        return (m >= 0xC0 && m <= 0xC3)
                || (m >= 0xC5 && m <= 0xC7)
                || (m >= 0xC9 && m <= 0xCB)
                || (m >= 0xCD && m <= 0xCF);
    }

    private static int[] readWebpDimensions(byte[] data) {
        if (data.length < 30) {
            return null;
        }
        if (data[12] == 'V' && data[13] == 'P' && data[14] == '8' && data[15] == 'X') {
            int w = 1 + ((data[24] & 0xFF) | ((data[25] & 0xFF) << 8) | ((data[26] & 0xFF) << 16));
            int h = 1 + ((data[27] & 0xFF) | ((data[28] & 0xFF) << 8) | ((data[29] & 0xFF) << 16));
            if (w > 0 && h > 0) {
                return new int[]{w, h};
            }
        } else if (data[12] == 'V' && data[13] == 'P' && data[14] == '8' && data[15] == ' ') {
            if (data.length >= 30 && (data[23] & 0xFF) == 0x9D && (data[24] & 0xFF) == 0x01 && (data[25] & 0xFF) == 0x2A) {
                int w = ((data[26] & 0xFF) | ((data[27] & 0xFF) << 8)) & 0x3FFF;
                int h = ((data[28] & 0xFF) | ((data[29] & 0xFF) << 8)) & 0x3FFF;
                if (w > 0 && h > 0) {
                    return new int[]{w, h};
                }
            }
        } else if (data[12] == 'V' && data[13] == 'P' && data[14] == '8' && data[15] == 'L') {
            if (data.length >= 25 && (data[20] & 0xFF) == 0x2F) {
                int b0 = data[21] & 0xFF;
                int b1 = data[22] & 0xFF;
                int b2 = data[23] & 0xFF;
                int b3 = data[24] & 0xFF;
                int w = 1 + (b0 | ((b1 & 0x3F) << 8));
                int h = 1 + (((b1 >>> 6) & 0x03) | (b2 << 2) | ((b3 & 0x0F) << 10));
                if (w > 0 && h > 0) {
                    return new int[]{w, h};
                }
            }
        }
        return null;
    }

    private static int readUInt16BE(byte[] data, int off) {
        return ((data[off] & 0xFF) << 8) | (data[off + 1] & 0xFF);
    }

    private static int readInt32BE(byte[] data, int off) {
        return ((data[off] & 0xFF) << 24)
                | ((data[off + 1] & 0xFF) << 16)
                | ((data[off + 2] & 0xFF) << 8)
                | (data[off + 3] & 0xFF);
    }

    private static void putUtf8Entry(ZipOutputStream zos, String name, String content) throws IOException {
        putBinaryEntry(zos, name, content.getBytes(JsonStore.UTF_8));
    }

    private static void putBinaryEntry(ZipOutputStream zos, String name, byte[] bytes) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        zos.putNextEntry(entry);
        zos.write(bytes);
        zos.closeEntry();
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
