package com.yomihub.defectlist.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.yomihub.defectlist.R;
import com.yomihub.defectlist.core.Model;
import com.yomihub.defectlist.provider.ShareProvider;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Calendar;
import java.util.Locale;

/**
 * Shared UI builders and I/O helpers for pure-Android Activities (API 23..35).
 */
final class UiHelper {
    static final int COLOR_HEADER_BG = 0xFF152F3A;
    static final int COLOR_HEADER_SUB = 0xFFB8D0D4;
    static final int COLOR_PRIMARY = 0xFF087F72;
    static final int COLOR_SOFT_TEAL_BG = 0xFFE0F3F0;
    static final int COLOR_SOFT_TEAL_TEXT = 0xFF08776C;
    static final int COLOR_BG = 0xFFEDF2F3;
    static final int COLOR_CARD = 0xFFFFFFFF;
    static final int COLOR_INK = 0xFF17323D;
    static final int COLOR_MUTED = 0xFF667A82;
    static final int COLOR_EYEBROW = 0xFF58707A;
    static final int COLOR_LINE = 0xFFDAE3E6;
    static final int COLOR_DANGER = 0xFFB04441;
    static final int COLOR_WARN_TEXT = 0xFF7A4800;
    static final int COLOR_PASS_FG = 0xFF116B43;
    static final int COLOR_PENDING_BG = 0xFFFFF1DC;
    static final int COLOR_PENDING_FG = 0xFF9B5B0B;
    static final int COLOR_DONE_BG = 0xFFE0F3F0;
    static final int COLOR_DONE_FG = 0xFF087F72;
    static final int COLOR_PASS_BG = 0xFFDBF4E9;
    static final int COLOR_FAIL_BG = 0xFFFDE8E8;
    static final int COLOR_FAIL_FG = 0xFFB04441;
    static final int COLOR_PHOTO_BG = 0xFF102630;

    private UiHelper() {
    }

    static int dp(Context ctx, float dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, ctx.getResources().getDisplayMetrics()));
    }

    static int statusBgColor(String status) {
        if (Model.STATUS_DONE.equals(status)) {
            return COLOR_DONE_BG;
        }
        if (Model.STATUS_PASS.equals(status)) {
            return COLOR_PASS_BG;
        }
        if (Model.STATUS_FAIL.equals(status)) {
            return COLOR_FAIL_BG;
        }
        return COLOR_PENDING_BG;
    }

    static int statusFgColor(String status) {
        if (Model.STATUS_DONE.equals(status)) {
            return COLOR_DONE_FG;
        }
        if (Model.STATUS_PASS.equals(status)) {
            return COLOR_PASS_FG;
        }
        if (Model.STATUS_FAIL.equals(status)) {
            return COLOR_FAIL_FG;
        }
        return COLOR_PENDING_FG;
    }

    static void styleStatusBadge(TextView tv, String status) {
        Context ctx = tv.getContext();
        String safe = (status == null || status.isEmpty()) ? Model.STATUS_PENDING : status;
        tv.setText(safe);
        tv.setTextColor(statusFgColor(safe));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(ctx, 9), dp(ctx, 4), dp(ctx, 9), dp(ctx, 4));
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(statusBgColor(safe));
        gd.setCornerRadius(dp(ctx, 7));
        tv.setBackground(gd);
    }

    static LinearLayout makeCard(Context ctx) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int p = dp(ctx, 16);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 14);
        card.setLayoutParams(lp);
        return card;
    }

    static TextView makeEyebrow(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(COLOR_EYEBROW);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 10);
        tv.setLayoutParams(lp);
        return tv;
    }

    static TextView makeSectionTitle(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(COLOR_INK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    static TextView makeLabel(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(COLOR_INK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 5);
        tv.setLayoutParams(lp);
        return tv;
    }

    static TextView makeHint(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(COLOR_MUTED);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setLineSpacing(dp(ctx, 2), 1.0f);
        return tv;
    }

    static Button makePrimaryButton(Context ctx, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackgroundResource(R.drawable.btn_primary);
        b.setMinHeight(dp(ctx, 48));
        b.setMinimumHeight(dp(ctx, 48));
        b.setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10));
        b.setStateListAnimator(null);
        return b;
    }

    static Button makeSecondaryButton(Context ctx, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(COLOR_INK);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackgroundResource(R.drawable.btn_secondary);
        b.setMinHeight(dp(ctx, 48));
        b.setMinimumHeight(dp(ctx, 48));
        b.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
        b.setStateListAnimator(null);
        return b;
    }

    static Button makeSoftButton(Context ctx, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(COLOR_SOFT_TEAL_TEXT);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackgroundResource(R.drawable.btn_soft);
        b.setMinHeight(dp(ctx, 48));
        b.setMinimumHeight(dp(ctx, 48));
        b.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
        b.setStateListAnimator(null);
        return b;
    }

    static Button makeDangerButton(Context ctx, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(COLOR_DANGER);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackgroundResource(R.drawable.btn_danger);
        b.setMinHeight(dp(ctx, 48));
        b.setMinimumHeight(dp(ctx, 48));
        b.setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10));
        b.setStateListAnimator(null);
        return b;
    }

    static TextView makeTextLink(Context ctx, String text, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(ctx, 4), dp(ctx, 6), dp(ctx, 8), dp(ctx, 6));
        return tv;
    }

    static void toast(Context ctx, String msg) {
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
    }

    static Dialog showBusyDialog(Activity activity, String message) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        int p = dp(activity, 20);
        box.setPadding(p, p, p, p);

        ProgressBar pb = new ProgressBar(activity);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(dp(activity, 32), dp(activity, 32));
        pbLp.rightMargin = dp(activity, 16);
        box.addView(pb, pbLp);

        TextView tv = new TextView(activity);
        tv.setText(message);
        tv.setTextColor(COLOR_INK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        box.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        AlertDialog d = new AlertDialog.Builder(activity)
                .setView(box)
                .setCancelable(false)
                .create();
        d.show();
        return d;
    }

    static void safeDismiss(Activity activity, Dialog dialog) {
        if (dialog == null || !dialog.isShowing()) {
            return;
        }
        try {
            if (activity != null && (activity.isFinishing() || activity.isDestroyed())) {
                return;
            }
            dialog.dismiss();
        } catch (Exception ignored) {
        }
    }

    interface DatePickedListener {
        void onDatePicked(String ymd);
    }

    static void showDatePicker(Activity activity, String initialYmd, final DatePickedListener listener) {
        Calendar cal = Calendar.getInstance();
        if (initialYmd != null && initialYmd.matches("\\d{4}-\\d{2}-\\d{2}")) {
            try {
                int y = Integer.parseInt(initialYmd.substring(0, 4));
                int m = Integer.parseInt(initialYmd.substring(5, 7)) - 1;
                int d = Integer.parseInt(initialYmd.substring(8, 10));
                cal.set(y, m, d);
            } catch (NumberFormatException ignored) {
            }
        }
        DatePickerDialog dlg = new DatePickerDialog(
                activity,
                new DatePickerDialog.OnDateSetListener() {
                    @Override
                    public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                        String ymd = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
                        listener.onDatePicked(ymd);
                    }
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        dlg.show();
    }

    static String mimeTypeForFile(File file) {
        if (file == null) {
            return "application/octet-stream";
        }
        String name = file.getName().toLowerCase(Locale.US);
        if (name.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (name.endsWith(".xlsx")) {
            return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        }
        if (name.endsWith(".html") || name.endsWith(".htm")) {
            return "text/html";
        }
        if (name.endsWith(".zip")) {
            return "application/zip";
        }
        if (name.endsWith(".json")) {
            return "application/json";
        }
        if (name.endsWith(".apk")) {
            return "application/vnd.android.package-archive";
        }
        return "application/octet-stream";
    }

    static void shareFile(Activity activity, File file, String title) {
        try {
            Uri uri = ShareProvider.uriForFile(activity, file);
            String mime = mimeTypeForFile(file);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType(mime);
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.putExtra(Intent.EXTRA_SUBJECT, file.getName());
            intent.setClipData(ClipData.newRawUri(file.getName(), uri));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(Intent.createChooser(intent, title != null ? title : "Chia sẻ tệp"));
        } catch (Exception e) {
            toast(activity, "Không thể chia sẻ tệp: " + (e.getMessage() != null ? e.getMessage() : "Lỗi không xác định"));
        }
    }

    static void openFile(Activity activity, File file) {
        try {
            Uri uri = ShareProvider.uriForFile(activity, file);
            String mime = mimeTypeForFile(file);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, mime);
            intent.setClipData(ClipData.newRawUri(file.getName(), uri));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if (intent.resolveActivity(activity.getPackageManager()) != null) {
                activity.startActivity(intent);
            } else {
                shareFile(activity, file, "Mở hoặc chia sẻ tệp");
            }
        } catch (Exception e) {
            toast(activity, "Không tìm thấy ứng dụng phù hợp để mở tệp này.");
        }
    }

    static String readUtf8FromUri(Context ctx, Uri uri) throws IOException {
        InputStream in = ctx.getContentResolver().openInputStream(uri);
        if (in == null) {
            throw new IOException("Không thể mở tệp đã chọn.");
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), "UTF-8");
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    static void writeUtf8ToUri(Context ctx, Uri uri, String content) throws IOException {
        OutputStream out = ctx.getContentResolver().openOutputStream(uri, "w");
        if (out == null) {
            throw new IOException("Không thể ghi vào tệp đã chọn.");
        }
        try {
            out.write(content.getBytes("UTF-8"));
            out.flush();
        } finally {
            try {
                out.close();
            } catch (IOException ignored) {
            }
        }
    }
}
