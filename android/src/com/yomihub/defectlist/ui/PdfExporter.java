package com.yomihub.defectlist.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import com.yomihub.defectlist.core.Model;
import com.yomihub.defectlist.core.ReportHtml;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Native A4 landscape PDF report generator using android.graphics.pdf.PdfDocument.
 * Supports direct file export and system PrintManager without WebView.
 */
public final class PdfExporter {
    private static final int PAGE_W = 842; // A4 landscape width in pt
    private static final int PAGE_H = 595; // A4 landscape height in pt
    private static final int MARGIN = 34;
    private static final int CONTENT_W = PAGE_W - MARGIN * 2; // 774 pt
    private static final int FOOTER_SPACE = 22;
    private static final int BOTTOM_Y = PAGE_H - MARGIN - FOOTER_SPACE; // 539 pt

    private static final int COL_0 = Math.round(CONTENT_W * 0.08f); // 62
    private static final int COL_1 = Math.round(CONTENT_W * 0.24f); // 186
    private static final int COL_2 = Math.round(CONTENT_W * 0.23f); // 178
    private static final int COL_3 = Math.round(CONTENT_W * 0.23f); // 178
    private static final int COL_4 = CONTENT_W - (COL_0 + COL_1 + COL_2 + COL_3); // 170
    private static final int[] COL_W = new int[]{COL_0, COL_1, COL_2, COL_3, COL_4};
    private static final String[] HEADERS = new String[]{
            "Mã lỗi",
            "Nội dung lỗi / Nhà thầu",
            "Ảnh hiện trạng",
            "Ảnh tái kiểm",
            "Kết quả / Ghi chú"
    };

    private static final int COLOR_HEADER = Color.parseColor("#152F3A");
    private static final int COLOR_TEAL = Color.parseColor("#087F72");
    private static final int COLOR_INK = Color.parseColor("#17323D");
    private static final int COLOR_MUTED = Color.parseColor("#667A82");
    private static final int COLOR_BORDER = Color.parseColor("#CBD6DA");
    private static final int COLOR_ROW_ALT = Color.parseColor("#F8FBFB");
    private static final int COLOR_TH_BG = Color.parseColor("#EAF0F2");
    private static final int COLOR_ROOM_BG = Color.parseColor("#E0F3F0");

    private PdfExporter() {
    }

    public static void generate(ReportHtml.ScopeData data, File photosDir, File outFile) throws IOException {
        File parent = outFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Không thể tạo thư mục xuất báo cáo.");
        }
        File tmp = new File(outFile.getAbsolutePath() + ".tmp");
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(tmp);
            generateToStream(data, photosDir, fos, null);
            fos.flush();
            try {
                fos.getFD().sync();
            } catch (IOException ignored) {
            }
            fos.close();
            fos = null;
            if (outFile.exists() && !outFile.delete()) {
                throw new IOException("Không thể ghi đè tệp PDF.");
            }
            if (!tmp.renameTo(outFile)) {
                throw new IOException("Không thể hoàn tất tệp PDF.");
            }
        } catch (IOException e) {
            if (tmp.exists()) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
            }
            throw e;
        } finally {
            if (fos != null) {
                try {
                    fos.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    public static void generateToStream(
            ReportHtml.ScopeData data,
            File photosDir,
            OutputStream out,
            CancellationSignal signal
    ) throws IOException {
        if (data == null) {
            data = new ReportHtml.ScopeData();
            data.projectName = "";
            data.exportDate = Model.today();
        }
        PdfDocument doc = new PdfDocument();
        try {
            Renderer renderer = new Renderer(doc, data, photosDir, signal);
            renderer.render();
            if (signal != null && signal.isCanceled()) {
                return;
            }
            doc.writeTo(out);
        } finally {
            doc.close();
        }
    }

    public static PrintDocumentAdapter createPrintAdapter(
            Context ctx,
            final ReportHtml.ScopeData data,
            final File photosDir
    ) {
        final String jobName = "Defect-list-" + (data != null && data.exportDate != null ? data.exportDate : Model.today()) + ".pdf";
        return new PrintDocumentAdapter() {
            @Override
            public void onLayout(
                    PrintAttributes oldAttributes,
                    PrintAttributes newAttributes,
                    CancellationSignal cancellationSignal,
                    LayoutResultCallback callback,
                    Bundle extras
            ) {
                if (cancellationSignal != null && cancellationSignal.isCanceled()) {
                    callback.onLayoutCancelled();
                    return;
                }
                PrintDocumentInfo info = new PrintDocumentInfo.Builder(jobName)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .build();
                callback.onLayoutFinished(info, true);
            }

            @Override
            public void onWrite(
                    PageRange[] pages,
                    ParcelFileDescriptor destination,
                    CancellationSignal cancellationSignal,
                    WriteResultCallback callback
            ) {
                FileOutputStream fos = null;
                try {
                    fos = new FileOutputStream(destination.getFileDescriptor());
                    generateToStream(data, photosDir, fos, cancellationSignal);
                    if (cancellationSignal != null && cancellationSignal.isCanceled()) {
                        callback.onWriteCancelled();
                    } else {
                        callback.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
                    }
                } catch (Exception e) {
                    if (cancellationSignal != null && cancellationSignal.isCanceled()) {
                        callback.onWriteCancelled();
                    } else {
                        callback.onWriteFailed(e.getMessage() != null ? e.getMessage() : "Không thể tạo tài liệu in.");
                    }
                } finally {
                    if (fos != null) {
                        try {
                            fos.close();
                        } catch (IOException ignored) {
                        }
                    }
                }
            }
        };
    }

    private static final class Renderer {
        private final PdfDocument doc;
        private final ReportHtml.ScopeData data;
        private final File photosDir;
        private final CancellationSignal signal;

        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint metaPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint roomPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint thPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint codePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint bodyPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint bodyBoldPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint smallPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint badgePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint footerPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);

        private PdfDocument.Page currentPage;
        private Canvas canvas;
        private int pageNum = 0;
        private float y = MARGIN;

        Renderer(PdfDocument doc, ReportHtml.ScopeData data, File photosDir, CancellationSignal signal) {
            this.doc = doc;
            this.data = data;
            this.photosDir = photosDir;
            this.signal = signal;

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setColor(COLOR_BORDER);
            strokePaint.setStrokeWidth(0.6f);

            titlePaint.setColor(Color.WHITE);
            titlePaint.setTextSize(15f);
            titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

            metaPaint.setColor(Color.parseColor("#D5E5E8"));
            metaPaint.setTextSize(8.5f);

            roomPaint.setColor(COLOR_HEADER);
            roomPaint.setTextSize(10f);
            roomPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

            thPaint.setColor(COLOR_HEADER);
            thPaint.setTextSize(8f);
            thPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

            codePaint.setColor(COLOR_TEAL);
            codePaint.setTextSize(8.5f);
            codePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

            bodyPaint.setColor(COLOR_INK);
            bodyPaint.setTextSize(8f);

            bodyBoldPaint.setColor(COLOR_INK);
            bodyBoldPaint.setTextSize(8.2f);
            bodyBoldPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

            smallPaint.setColor(COLOR_MUTED);
            smallPaint.setTextSize(7f);

            badgePaint.setTextSize(7.2f);
            badgePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

            footerPaint.setColor(COLOR_MUTED);
            footerPaint.setTextSize(7f);
        }

        private void checkCancelled() {
            if (signal != null && signal.isCanceled()) {
                throw new RuntimeException("Cancelled");
            }
        }

        private void startNewPage(boolean isFirstPage) {
            if (currentPage != null) {
                drawFooter();
                doc.finishPage(currentPage);
            }
            pageNum++;
            PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create();
            currentPage = doc.startPage(info);
            canvas = currentPage.getCanvas();
            y = MARGIN;

            if (isFirstPage) {
                drawReportBanner();
            }
        }

        private void finishCurrentPage() {
            if (currentPage != null) {
                drawFooter();
                doc.finishPage(currentPage);
                currentPage = null;
                canvas = null;
            }
        }

        private void drawReportBanner() {
            float bannerH = 54f;
            fillPaint.setColor(COLOR_HEADER);
            canvas.drawRoundRect(new RectF(MARGIN, y, MARGIN + CONTENT_W, y + bannerH), 4f, 4f, fillPaint);

            // Teal accent strip on left
            fillPaint.setColor(Color.parseColor("#12A28E"));
            canvas.drawRoundRect(new RectF(MARGIN, y, MARGIN + 6f, y + bannerH), 2f, 2f, fillPaint);

            canvas.drawText("DANH SÁCH LỖI – DEFECT LIST", MARGIN + 16f, y + 23f, titlePaint);

            String proj = safe(data.projectName);
            String expDate = safe(data.exportDate);
            String meta = "Dự án: " + proj + "     |     Ngày xuất: " + expDate + "     |     Tổng số lỗi: " + data.totalItems;
            canvas.drawText(meta, MARGIN + 16f, y + 40f, metaPaint);

            y += bannerH + 12f;
        }

        private void drawFooter() {
            float lineY = PAGE_H - MARGIN - 13f;
            strokePaint.setColor(COLOR_BORDER);
            strokePaint.setStrokeWidth(0.5f);
            canvas.drawLine(MARGIN, lineY, MARGIN + CONTENT_W, lineY, strokePaint);

            String left = "Yomi-Defect List App " + DefectApp.APP_VERSION + "  ·  " + safe(data.projectName) + "  ·  " + safe(data.exportDate);
            canvas.drawText(left, MARGIN, PAGE_H - MARGIN - 2f, footerPaint);

            String right = "Trang " + pageNum;
            float rw = footerPaint.measureText(right);
            canvas.drawText(right, MARGIN + CONTENT_W - rw, PAGE_H - MARGIN - 2f, footerPaint);
        }

        private void drawRoomHeader(Model.Room room, int itemCount) {
            float h = 24f;
            fillPaint.setColor(COLOR_ROOM_BG);
            canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + h, fillPaint);
            strokePaint.setColor(COLOR_BORDER);
            strokePaint.setStrokeWidth(0.6f);
            canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + h, strokePaint);

            String roomName = room != null && room.name != null ? room.name : "Khu vực";
            String roomDate = room != null && room.date != null && !room.date.isEmpty() ? room.date : "";
            String text = "Khu vực: " + roomName
                    + (roomDate.isEmpty() ? "" : "   ·   Ngày kiểm tra: " + roomDate)
                    + "   (" + itemCount + " lỗi)";
            canvas.drawText(text, MARGIN + 8f, y + 15.5f, roomPaint);
            y += h;
        }

        private void drawTableHeader() {
            float h = 24f;
            float x = MARGIN;
            for (int i = 0; i < COL_W.length; i++) {
                fillPaint.setColor(COLOR_TH_BG);
                canvas.drawRect(x, y, x + COL_W[i], y + h, fillPaint);
                strokePaint.setColor(COLOR_BORDER);
                strokePaint.setStrokeWidth(0.6f);
                canvas.drawRect(x, y, x + COL_W[i], y + h, strokePaint);

                StaticLayout layout = makeLayout(HEADERS[i], thPaint, COL_W[i] - 8);
                canvas.save();
                float ty = y + (h - layout.getHeight()) / 2f;
                canvas.translate(x + 4f, ty);
                layout.draw(canvas);
                canvas.restore();
                x += COL_W[i];
            }
            y += h;
        }

        void render() {
            startNewPage(true);

            List<ReportHtml.RoomSlice> slices = data.rooms != null ? data.rooms : new ArrayList<ReportHtml.RoomSlice>();
            if (slices.isEmpty() || data.totalItems == 0) {
                if (slices.size() == 1 && slices.get(0).room != null) {
                    drawRoomHeader(slices.get(0).room, 0);
                    drawTableHeader();
                }
                float emptyH = 44f;
                fillPaint.setColor(COLOR_ROW_ALT);
                canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + emptyH, fillPaint);
                strokePaint.setColor(COLOR_BORDER);
                canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + emptyH, strokePaint);
                String msg = "Không có lỗi nào trong phạm vi báo cáo này.";
                float mw = bodyPaint.measureText(msg);
                canvas.drawText(msg, MARGIN + (CONTENT_W - mw) / 2f, y + 26f, bodyPaint);
                finishCurrentPage();
                return;
            }

            boolean firstRoom = true;
            for (ReportHtml.RoomSlice slice : slices) {
                checkCancelled();
                if (slice == null) {
                    continue;
                }
                List<Model.DefectItem> items = slice.items != null ? slice.items : new ArrayList<Model.DefectItem>();
                if (!firstRoom) {
                    y += 14f;
                }
                firstRoom = false;

                // Ensure room header + table header + at least one minimal row fit
                if (y + 24f + 24f + 48f > BOTTOM_Y) {
                    startNewPage(false);
                }

                drawRoomHeader(slice.room, items.size());
                drawTableHeader();

                if (items.isEmpty()) {
                    float emptyH = 30f;
                    fillPaint.setColor(Color.WHITE);
                    canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + emptyH, fillPaint);
                    strokePaint.setColor(COLOR_BORDER);
                    canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + emptyH, strokePaint);
                    canvas.drawText("Không có lỗi nào trong khu vực này.", MARGIN + 10f, y + 18f, smallPaint);
                    y += emptyH;
                    continue;
                }

                for (int r = 0; r < items.size(); r++) {
                    checkCancelled();
                    Model.DefectItem item = items.get(r);
                    drawItemRow(slice.room, item, r % 2 == 1);
                }
            }

            finishCurrentPage();
        }

        private void drawItemRow(Model.Room room, Model.DefectItem item, boolean altBg) {
            float pad = 5f;
            float maxRowH = BOTTOM_Y - (MARGIN + 24f + 4f); // leave room for repeated table header

            StaticLayout codeLayout = makeLayout(item.code(), codePaint, COL_0 - 8);

            // Column 1: defect text + contractor
            StaticLayout textLayout = makeLayout(safe(item.text), bodyBoldPaint, COL_1 - 10);
            String contractorStr = (item.contractor != null && !item.contractor.trim().isEmpty())
                    ? "Nhà thầu: " + item.contractor.trim()
                    : "";
            StaticLayout contractorLayout = contractorStr.isEmpty()
                    ? null
                    : makeLayout(contractorStr, smallPaint, COL_1 - 10);
            float col1H = textLayout.getHeight() + (contractorLayout != null ? 4f + contractorLayout.getHeight() : 0f);

            // Column 4: status badge + reviewDate + note
            String status = (item.status == null || item.status.isEmpty()) ? Model.STATUS_PENDING : item.status;
            StaticLayout statusLayout = makeLayout(status, badgePaint, COL_4 - 18);
            float badgeH = statusLayout.getHeight() + 6f;
            String reviewLine = (item.reviewDate != null && !item.reviewDate.trim().isEmpty())
                    ? "Ngày tái kiểm: " + item.reviewDate.trim()
                    : "";
            StaticLayout reviewLayout = reviewLine.isEmpty()
                    ? null
                    : makeLayout(reviewLine, smallPaint, COL_4 - 10);
            String noteLine = (item.note != null && !item.note.trim().isEmpty())
                    ? item.note.trim()
                    : "";
            StaticLayout noteLayout = noteLine.isEmpty()
                    ? null
                    : makeLayout(noteLine, bodyPaint, COL_4 - 10);
            float col4H = badgeH
                    + (reviewLayout != null ? 4f + reviewLayout.getHeight() : 0f)
                    + (noteLayout != null ? 4f + noteLayout.getHeight() : 0f);

            // Photo columns layout
            int beforeCount = item.before != null ? item.before.size() : 0;
            int afterCount = item.after != null ? item.after.size() : 0;
            int maxPhotos = Math.max(beforeCount, afterCount);

            PhotoGrid gridBefore = computePhotoGrid(beforeCount, COL_2 - pad * 2, maxRowH - pad * 2);
            PhotoGrid gridAfter = computePhotoGrid(afterCount, COL_3 - pad * 2, maxRowH - pad * 2);
            float photoH = Math.max(gridBefore.totalHeight, gridAfter.totalHeight);
            if (maxPhotos > 0 && photoH < 64f) {
                photoH = 64f;
            }

            float rowH = Math.max(
                    Math.max(codeLayout.getHeight(), col1H),
                    Math.max(col4H, photoH)
            ) + pad * 2;
            rowH = Math.max(rowH, 34f);

            if (rowH > maxRowH) {
                rowH = maxRowH;
            }

            if (y + rowH > BOTTOM_Y) {
                startNewPage(false);
                drawTableHeader();
            }

            float x = MARGIN;
            fillPaint.setColor(altBg ? COLOR_ROW_ALT : Color.WHITE);
            canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + rowH, fillPaint);

            // Cell borders
            strokePaint.setColor(COLOR_BORDER);
            strokePaint.setStrokeWidth(0.6f);
            float bx = MARGIN;
            for (int w : COL_W) {
                canvas.drawRect(bx, y, bx + w, y + rowH, strokePaint);
                bx += w;
            }

            // Col 0: Code
            canvas.save();
            canvas.translate(x + 4f, y + pad);
            codeLayout.draw(canvas);
            canvas.restore();
            x += COL_0;

            // Col 1: Text + Contractor
            float cy = y + pad;
            canvas.save();
            canvas.translate(x + 5f, cy);
            textLayout.draw(canvas);
            canvas.restore();
            cy += textLayout.getHeight() + 4f;
            if (contractorLayout != null) {
                canvas.save();
                canvas.translate(x + 5f, cy);
                contractorLayout.draw(canvas);
                canvas.restore();
            }
            x += COL_1;

            // Col 2: Before photos
            drawPhotoCell(item.before, gridBefore, x + pad, y + pad, COL_2 - pad * 2, rowH - pad * 2);
            x += COL_2;

            // Col 3: After photos
            drawPhotoCell(item.after, gridAfter, x + pad, y + pad, COL_3 - pad * 2, rowH - pad * 2);
            x += COL_3;

            // Col 4: Status badge + reviewDate + note
            float rcy = y + pad;
            float badgeW = Math.min(COL_4 - 10f, badgePaint.measureText(status) + 12f);
            fillPaint.setColor(UiHelper.statusBgColor(status));
            canvas.drawRoundRect(new RectF(x + 5f, rcy, x + 5f + badgeW, rcy + badgeH), 3f, 3f, fillPaint);
            badgePaint.setColor(UiHelper.statusFgColor(status));
            canvas.save();
            canvas.translate(x + 11f, rcy + 3f);
            statusLayout.draw(canvas);
            canvas.restore();
            rcy += badgeH + 4f;

            if (reviewLayout != null) {
                canvas.save();
                canvas.translate(x + 5f, rcy);
                reviewLayout.draw(canvas);
                canvas.restore();
                rcy += reviewLayout.getHeight() + 4f;
            }
            if (noteLayout != null && rcy < y + rowH - 6f) {
                canvas.save();
                canvas.clipRect(x + 4f, rcy, x + COL_4 - 4f, y + rowH - 3f);
                canvas.translate(x + 5f, rcy);
                noteLayout.draw(canvas);
                canvas.restore();
            }

            y += rowH;
        }

        private PhotoGrid computePhotoGrid(int count, float cellW, float maxCellH) {
            PhotoGrid g = new PhotoGrid();
            if (count <= 0) {
                g.cols = 0;
                g.rows = 0;
                g.totalHeight = 0f;
                return g;
            }
            int cols = count == 1 ? 1 : (count <= 4 ? 2 : 3);
            int rows = (count + cols - 1) / cols;
            float gap = 4f;
            float capH = 10f;
            float thumbW = (cellW - gap * (cols - 1)) / cols;
            float thumbH = count == 1 ? Math.min(92f, thumbW * 0.75f) : Math.min(68f, thumbW * 0.8f);

            float total = rows * (thumbH + capH) + (rows - 1) * gap;
            if (total > maxCellH && rows > 0) {
                float availableForImages = maxCellH - rows * capH - (rows - 1) * gap;
                thumbH = Math.max(24f, availableForImages / rows);
                total = rows * (thumbH + capH) + (rows - 1) * gap;
            }

            g.cols = cols;
            g.rows = rows;
            g.gap = gap;
            g.thumbW = thumbW;
            g.thumbH = thumbH;
            g.capH = capH;
            g.totalHeight = total;
            return g;
        }

        private void drawPhotoCell(
                List<Model.PhotoRef> photos,
                PhotoGrid grid,
                float startX,
                float startY,
                float cellW,
                float cellH
        ) {
            if (photos == null || photos.isEmpty()) {
                String none = "—";
                float nw = smallPaint.measureText(none);
                canvas.drawText(none, startX + (cellW - nw) / 2f, startY + 14f, smallPaint);
                return;
            }

            int count = photos.size();
            for (int i = 0; i < count; i++) {
                checkCancelled();
                Model.PhotoRef ref = photos.get(i);
                int r = i / grid.cols;
                int c = i % grid.cols;
                float px = startX + c * (grid.thumbW + grid.gap);
                float py = startY + r * (grid.thumbH + grid.capH + grid.gap);

                if (py + 16f > startY + cellH) {
                    break;
                }

                RectF box = new RectF(px, py, px + grid.thumbW, py + grid.thumbH);
                fillPaint.setColor(Color.parseColor("#EDF2F3"));
                canvas.drawRect(box, fillPaint);

                Bitmap bmp = null;
                if (photosDir != null && ref != null && ref.file != null && !ref.file.isEmpty()) {
                    File imgFile = new File(photosDir, ref.file);
                    if (imgFile.exists()) {
                        bmp = ImageHelper.decodeSampled(imgFile, 520);
                    }
                }

                if (bmp != null) {
                    try {
                        drawBitmapFitCenter(bmp, box);
                    } finally {
                        bmp.recycle();
                    }
                } else {
                    String miss = "Thiếu ảnh";
                    float mw = smallPaint.measureText(miss);
                    canvas.drawText(miss, box.centerX() - mw / 2f, box.centerY() + 3f, smallPaint);
                }

                strokePaint.setColor(COLOR_BORDER);
                strokePaint.setStrokeWidth(0.4f);
                canvas.drawRect(box, strokePaint);

                String dateCap = (ref != null && ref.date != null) ? ref.date : "";
                if (!dateCap.isEmpty()) {
                    float dw = smallPaint.measureText(dateCap);
                    canvas.drawText(dateCap, px + Math.max(0f, (grid.thumbW - dw) / 2f), py + grid.thumbH + 8f, smallPaint);
                }
            }
        }

        private void drawBitmapFitCenter(Bitmap bmp, RectF dest) {
            float bw = bmp.getWidth();
            float bh = bmp.getHeight();
            if (bw <= 0 || bh <= 0) {
                return;
            }
            float scale = Math.min(dest.width() / bw, dest.height() / bh);
            float dw = bw * scale;
            float dh = bh * scale;
            float left = dest.left + (dest.width() - dw) / 2f;
            float top = dest.top + (dest.height() - dh) / 2f;
            Rect src = new Rect(0, 0, bmp.getWidth(), bmp.getHeight());
            RectF dst = new RectF(left, top, left + dw, top + dh);
            canvas.drawBitmap(bmp, src, dst, null);
        }

        @SuppressWarnings("deprecation")
        private StaticLayout makeLayout(String text, TextPaint paint, int width) {
            int safeW = Math.max(10, width);
            return new StaticLayout(
                    text != null ? text : "",
                    paint,
                    safeW,
                    Layout.Alignment.ALIGN_NORMAL,
                    1.08f,
                    0f,
                    false
            );
        }

        private static String safe(String s) {
            return s != null ? s : "";
        }
    }

    private static final class PhotoGrid {
        int cols;
        int rows;
        float gap;
        float thumbW;
        float thumbH;
        float capH;
        float totalHeight;
    }
}
