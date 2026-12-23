package com.yomihub.defectlist.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.yomihub.defectlist.R;
import com.yomihub.defectlist.core.Backup;
import com.yomihub.defectlist.core.FileNaming;
import com.yomihub.defectlist.core.Model;
import com.yomihub.defectlist.provider.ShareProvider;
import com.yomihub.defectlist.update.Updater;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.Map;

/**
 * App Settings: version/storage info, JSON v1 backup & restore, manual update check with SHA-256 verification.
 */
public class SettingsActivity extends Activity {
    private static final int REQ_EXPORT_BACKUP = 4001;
    private static final int REQ_RESTORE_BACKUP = 4002;

    private DefectApp app;
    private TextView storageStatsView;

    private Button checkUpdateBtn;
    private TextView updateStatusView;
    private LinearLayout updateDetailsBox;
    private TextView updateTitleView;
    private TextView updateNotesView;
    private ProgressBar downloadBar;
    private TextView downloadProgressText;
    private Button downloadBtn;
    private Button installBtn;

    private Updater.ReleaseInfo availableRelease;
    private File verifiedApkFile;
    private boolean busyUpdate = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        app = (DefectApp) getApplication();
        buildUi();
        refreshStorageStats();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStorageStats();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(UiHelper.COLOR_BG);

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(UiHelper.COLOR_HEADER_BG);
        header.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 10), UiHelper.dp(this, 14), UiHelper.dp(this, 10));
        header.setElevation(UiHelper.dp(this, 3));

        ImageButton backBtn = new ImageButton(this);
        backBtn.setImageResource(R.drawable.ic_back);
        backBtn.setBackgroundResource(R.drawable.btn_header);
        backBtn.setContentDescription("Quay lại");
        backBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        int bSize = UiHelper.dp(this, 44);
        LinearLayout.LayoutParams bbLp = new LinearLayout.LayoutParams(bSize, bSize);
        bbLp.rightMargin = UiHelper.dp(this, 10);
        header.addView(backBtn, bbLp);

        TextView title = new TextView(this);
        title.setText(R.string.settings_title);
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title);

        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 14), UiHelper.dp(this, 14), UiHelper.dp(this, 24));

        // Card 1: Version & Storage
        LinearLayout infoCard = UiHelper.makeCard(this);
        infoCard.addView(UiHelper.makeEyebrow(this, "THÔNG TIN LƯU TRỮ"));

        TextView verTv = new TextView(this);
        verTv.setText("Yomi-Defect List App " + DefectApp.APP_VERSION + " (build " + DefectApp.VERSION_CODE + ")");
        verTv.setTextColor(UiHelper.COLOR_INK);
        verTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        verTv.setTypeface(Typeface.DEFAULT_BOLD);
        infoCard.addView(verTv);

        TextView pathTv = new TextView(this);
        pathTv.setText("Nơi lưu dữ liệu:\n" + getFilesDir().getAbsolutePath());
        pathTv.setTextColor(UiHelper.COLOR_MUTED);
        pathTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        pathTv.setLineSpacing(UiHelper.dp(this, 2), 1.0f);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pLp.topMargin = UiHelper.dp(this, 8);
        infoCard.addView(pathTv, pLp);

        storageStatsView = new TextView(this);
        storageStatsView.setTextColor(UiHelper.COLOR_INK);
        storageStatsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams ssLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ssLp.topMargin = UiHelper.dp(this, 8);
        infoCard.addView(storageStatsView, ssLp);

        if (app.isReadOnly()) {
            TextView ro = new TextView(this);
            ro.setText("Cảnh báo: Ứng dụng đang chạy ở chế độ chỉ xem do lỗi đọc dữ liệu.");
            ro.setTextColor(UiHelper.COLOR_DANGER);
            ro.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            LinearLayout.LayoutParams roLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            roLp.topMargin = UiHelper.dp(this, 8);
            infoCard.addView(ro, roLp);
        }
        body.addView(infoCard);

        // Card 2: Backup & Restore
        LinearLayout bkCard = UiHelper.makeCard(this);
        bkCard.addView(UiHelper.makeEyebrow(this, "SAO LƯU & KHÔI PHỤC (JSON V1)"));

        TextView bkDesc = UiHelper.makeHint(this, "Tệp sao lưu JSON v1 tương thích hoàn toàn giữa bản web, Android và Windows.");
        LinearLayout.LayoutParams bdLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bdLp.bottomMargin = UiHelper.dp(this, 10);
        bkCard.addView(bkDesc, bdLp);

        Button exportSaveBtn = UiHelper.makePrimaryButton(this, "Xuất sao lưu (chọn nơi lưu)");
        exportSaveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                app.flushNow();
                Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                it.addCategory(Intent.CATEGORY_OPENABLE);
                it.setType("application/json");
                it.putExtra(Intent.EXTRA_TITLE, "Defect-list-backup-" + Model.today() + ".json");
                try {
                    startActivityForResult(it, REQ_EXPORT_BACKUP);
                } catch (Exception e) {
                    UiHelper.toast(SettingsActivity.this, "Không thể mở hộp thoại lưu tệp.");
                }
            }
        });
        LinearLayout.LayoutParams ebLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ebLp.bottomMargin = UiHelper.dp(this, 8);
        bkCard.addView(exportSaveBtn, ebLp);

        Button quickShareBtn = UiHelper.makeSoftButton(this, "Tạo & chia sẻ nhanh");
        quickShareBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                quickShareBackup();
            }
        });
        LinearLayout.LayoutParams qsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qsLp.bottomMargin = UiHelper.dp(this, 8);
        bkCard.addView(quickShareBtn, qsLp);

        Button restoreBtn = UiHelper.makeSecondaryButton(this, "Khôi phục từ tệp JSON");
        restoreBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                it.addCategory(Intent.CATEGORY_OPENABLE);
                it.setType("*/*");
                it.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "*/*"});
                try {
                    startActivityForResult(it, REQ_RESTORE_BACKUP);
                } catch (Exception e) {
                    UiHelper.toast(SettingsActivity.this, "Không thể mở trình chọn tệp.");
                }
            }
        });
        bkCard.addView(restoreBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(bkCard);

        // Card 3: Updates (manual check only, SHA-256 verification)
        LinearLayout upCard = UiHelper.makeCard(this);
        upCard.addView(UiHelper.makeEyebrow(this, "CẬP NHẬT ỨNG DỤNG"));

        TextView upHint = UiHelper.makeHint(this, "Ứng dụng chỉ kết nối mạng khi bạn bấm nút kiểm tra bên dưới.");
        LinearLayout.LayoutParams uhLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        uhLp.bottomMargin = UiHelper.dp(this, 10);
        upCard.addView(upHint, uhLp);

        checkUpdateBtn = UiHelper.makePrimaryButton(this, "Kiểm tra cập nhật");
        checkUpdateBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkForUpdate();
            }
        });
        upCard.addView(checkUpdateBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        updateStatusView = new TextView(this);
        updateStatusView.setTextColor(UiHelper.COLOR_MUTED);
        updateStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        updateStatusView.setLineSpacing(UiHelper.dp(this, 2), 1.0f);
        LinearLayout.LayoutParams usLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        usLp.topMargin = UiHelper.dp(this, 10);
        upCard.addView(updateStatusView, usLp);

        updateDetailsBox = new LinearLayout(this);
        updateDetailsBox.setOrientation(LinearLayout.VERTICAL);
        updateDetailsBox.setBackgroundResource(R.drawable.bg_stat);
        int dp12 = UiHelper.dp(this, 12);
        updateDetailsBox.setPadding(dp12, dp12, dp12, dp12);
        LinearLayout.LayoutParams udbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        udbLp.topMargin = UiHelper.dp(this, 10);
        updateDetailsBox.setLayoutParams(udbLp);
        updateDetailsBox.setVisibility(View.GONE);

        updateTitleView = new TextView(this);
        updateTitleView.setTextColor(UiHelper.COLOR_INK);
        updateTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        updateTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        updateDetailsBox.addView(updateTitleView);

        updateNotesView = new TextView(this);
        updateNotesView.setTextColor(UiHelper.COLOR_MUTED);
        updateNotesView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        updateNotesView.setLineSpacing(UiHelper.dp(this, 2), 1.0f);
        LinearLayout.LayoutParams unLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        unLp.topMargin = UiHelper.dp(this, 6);
        updateDetailsBox.addView(updateNotesView, unLp);

        downloadBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        downloadBar.setMax(100);
        downloadBar.setProgressDrawable(getResources().getDrawable(R.drawable.progress_teal, getTheme()));
        LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 8));
        dbLp.topMargin = UiHelper.dp(this, 10);
        downloadBar.setVisibility(View.GONE);
        updateDetailsBox.addView(downloadBar, dbLp);

        downloadProgressText = new TextView(this);
        downloadProgressText.setTextColor(UiHelper.COLOR_MUTED);
        downloadProgressText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        downloadProgressText.setVisibility(View.GONE);
        LinearLayout.LayoutParams dptLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dptLp.topMargin = UiHelper.dp(this, 4);
        updateDetailsBox.addView(downloadProgressText, dptLp);

        downloadBtn = UiHelper.makeSoftButton(this, "Tải về");
        downloadBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                downloadUpdate();
            }
        });
        LinearLayout.LayoutParams dlLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlLp.topMargin = UiHelper.dp(this, 10);
        updateDetailsBox.addView(downloadBtn, dlLp);

        installBtn = UiHelper.makePrimaryButton(this, "Cài đặt");
        installBtn.setVisibility(View.GONE);
        installBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchInstaller();
            }
        });
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inLp.topMargin = UiHelper.dp(this, 8);
        updateDetailsBox.addView(installBtn, inLp);

        upCard.addView(updateDetailsBox);

        Button openReleasesBtn = UiHelper.makeSecondaryButton(this, "Mở trang phát hành");
        openReleasesBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Updater.RELEASES_WEB_URL)));
                } catch (Exception e) {
                    UiHelper.toast(SettingsActivity.this, "Không thể mở trình duyệt.");
                }
            }
        });
        LinearLayout.LayoutParams orLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        orLp.topMargin = UiHelper.dp(this, 10);
        upCard.addView(openReleasesBtn, orLp);
        body.addView(upCard);

        // Card 4: About
        LinearLayout aboutCard = UiHelper.makeCard(this);
        aboutCard.addView(UiHelper.makeEyebrow(this, "GIỚI THIỆU"));
        TextView aboutTv = new TextView(this);
        aboutTv.setText("Yomi-Defect List App giúp ghi nhận lỗi hiện trường, chụp ảnh trước/sau khi xử lý, tái kiểm và xuất báo cáo PDF, Excel, HTML, ZIP.\n\n"
                + "• Hoạt động hoàn toàn offline, không có máy chủ trung gian.\n"
                + "• Toàn bộ ảnh và dữ liệu lưu cục bộ trên thiết bị này.\n"
                + "• Bản cập nhật được kiểm tra mã băm SHA-256 trước khi cho phép cài đặt.");
        aboutTv.setTextColor(UiHelper.COLOR_INK);
        aboutTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        aboutTv.setLineSpacing(UiHelper.dp(this, 3), 1.0f);
        aboutCard.addView(aboutTv);
        body.addView(aboutCard);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        EdgeToEdgeHelper.apply(this, root, header, scroll);
    }

    private void refreshStorageStats() {
        int photoCount = app.getStore().countPhotoFiles();
        long photoBytes = app.getStore().computePhotosBytes();
        storageStatsView.setText("Ảnh đã lưu: " + photoCount + " tệp  ·  " + DefectApp.formatBytes(photoBytes));
    }

    private void quickShareBackup() {
        app.flushNow();
        final Model.AppState snapshot = Model.deepCopy(app.getState());
        final File photosDir = app.getStore().getPhotosDir();
        final File shareDir = ShareProvider.getShareDir(this);
        final Dialog busy = UiHelper.showBusyDialog(this, "Đang tạo bản sao lưu JSON…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                File outFile = null;
                Exception err = null;
                try {
                    String json = Backup.exportJsonV1(snapshot, photosDir);
                    outFile = FileNaming.nextBackupFile(shareDir, Model.today());
                    FileOutputStream fos = new FileOutputStream(outFile);
                    try {
                        fos.write(json.getBytes("UTF-8"));
                        fos.flush();
                    } finally {
                        fos.close();
                    }
                } catch (Exception e) {
                    err = e;
                }
                final File finalFile = outFile;
                final Exception finalErr = err;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        UiHelper.safeDismiss(SettingsActivity.this, busy);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (finalErr != null || finalFile == null) {
                            UiHelper.toast(SettingsActivity.this, "Lỗi sao lưu: "
                                    + (finalErr != null ? finalErr.getMessage() : "Không xác định"));
                            return;
                        }
                        UiHelper.shareFile(SettingsActivity.this, finalFile, "Chia sẻ bản sao lưu JSON");
                    }
                });
            }
        }).start();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        final Uri uri = data.getData();
        if (requestCode == REQ_EXPORT_BACKUP) {
            final Model.AppState snapshot = Model.deepCopy(app.getState());
            final File photosDir = app.getStore().getPhotosDir();
            final Dialog busy = UiHelper.showBusyDialog(this, "Đang ghi bản sao lưu…");
            new Thread(new Runnable() {
                @Override
                public void run() {
                    Exception err = null;
                    try {
                        String json = Backup.exportJsonV1(snapshot, photosDir);
                        UiHelper.writeUtf8ToUri(SettingsActivity.this, uri, json);
                    } catch (Exception e) {
                        err = e;
                    }
                    final Exception finalErr = err;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            UiHelper.safeDismiss(SettingsActivity.this, busy);
                            if (finalErr != null) {
                                UiHelper.toast(SettingsActivity.this, "Lỗi sao lưu: " + finalErr.getMessage());
                            } else {
                                UiHelper.toast(SettingsActivity.this, "Đã lưu bản sao lưu JSON thành công.");
                            }
                        }
                    });
                }
            }).start();
        } else if (requestCode == REQ_RESTORE_BACKUP) {
            validateAndConfirmRestore(uri);
        }
    }

    private void validateAndConfirmRestore(final Uri uri) {
        final Dialog busy = UiHelper.showBusyDialog(this, "Đang kiểm tra tệp sao lưu…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                String json = null;
                String summary = null;
                Exception err = null;
                try {
                    json = UiHelper.readUtf8FromUri(SettingsActivity.this, uri);
                    Map<String, Object> parsed = Backup.validateRawV1(json);
                    summary = summarizeValidatedBackup(parsed);
                } catch (Exception e) {
                    err = e;
                }
                final String finalJson = json;
                final String finalSummary = summary;
                final Exception finalErr = err;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        UiHelper.safeDismiss(SettingsActivity.this, busy);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (finalErr != null || finalJson == null) {
                            new AlertDialog.Builder(SettingsActivity.this)
                                    .setTitle("Tệp sao lưu không hợp lệ")
                                    .setMessage(finalErr != null && finalErr.getMessage() != null
                                            ? finalErr.getMessage()
                                            : "Không thể đọc tệp đã chọn.")
                                    .setPositiveButton("Đóng", null)
                                    .show();
                            return;
                        }
                        new AlertDialog.Builder(SettingsActivity.this)
                                .setTitle("Xác nhận khôi phục?")
                                .setMessage(finalSummary + "\n\nỨng dụng sẽ tự lưu một bản sao lưu dữ liệu hiện tại trước khi thay thế.")
                                .setNegativeButton("Hủy", null)
                                .setPositiveButton("Khôi phục", new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        executeRestore(finalJson);
                                    }
                                })
                                .show();
                    }
                });
            }
        }).start();
    }

    private void executeRestore(final String jsonText) {
        final Dialog busy = UiHelper.showBusyDialog(this, "Đang khôi phục dữ liệu và ảnh…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                Backup.RestoreResult res = null;
                Exception err = null;
                try {
                    File backupDir = new File(getFilesDir(), "backups");
                    res = Backup.restoreFromJsonV1(jsonText, app.getStore(), backupDir);
                } catch (Exception e) {
                    err = e;
                }
                final Backup.RestoreResult finalRes = res;
                final Exception finalErr = err;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        UiHelper.safeDismiss(SettingsActivity.this, busy);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (finalErr != null || finalRes == null) {
                            new AlertDialog.Builder(SettingsActivity.this)
                                    .setTitle("Lỗi khôi phục")
                                    .setMessage(finalErr != null && finalErr.getMessage() != null
                                            ? finalErr.getMessage()
                                            : "Không thể khôi phục dữ liệu.")
                                    .setPositiveButton("Đóng", null)
                                    .show();
                            return;
                        }
                        app.notifyStateReplaced(finalRes.state);
                        refreshStorageStats();
                        String prev = finalRes.preRestoreBackupFile != null
                                ? finalRes.preRestoreBackupFile.getAbsolutePath()
                                : "(không có dữ liệu trước đó)";
                        new AlertDialog.Builder(SettingsActivity.this)
                                .setTitle("Khôi phục thành công")
                                .setMessage("Đã khôi phục " + finalRes.restoredPhotos + " ảnh.\nBản sao lưu dữ liệu cũ: " + prev)
                                .setPositiveButton("Đóng", null)
                                .show();
                    }
                });
            }
        }).start();
    }

    private void checkForUpdate() {
        if (busyUpdate) {
            return;
        }
        busyUpdate = true;
        checkUpdateBtn.setEnabled(false);
        availableRelease = null;
        verifiedApkFile = null;
        updateDetailsBox.setVisibility(View.GONE);
        installBtn.setVisibility(View.GONE);
        updateStatusView.setTextColor(UiHelper.COLOR_PRIMARY);
        updateStatusView.setText("Đang kiểm tra bản phát hành mới…");

        new Thread(new Runnable() {
            @Override
            public void run() {
                final Updater.CheckResult res = Updater.checkForUpdate();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        busyUpdate = false;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        checkUpdateBtn.setEnabled(true);
                        if (res == null || !res.success) {
                            updateStatusView.setTextColor(UiHelper.COLOR_DANGER);
                            updateStatusView.setText(res != null && res.message != null
                                    ? res.message
                                    : "Không thể kiểm tra cập nhật lúc này.");
                            return;
                        }
                        if (!res.updateAvailable || res.release == null) {
                            updateStatusView.setTextColor(UiHelper.COLOR_PASS_FG);
                            updateStatusView.setText(res.message != null && !res.message.isEmpty()
                                    ? res.message
                                    : "Bạn đang dùng phiên bản mới nhất (" + Updater.CURRENT_VERSION + ").");
                            return;
                        }

                        availableRelease = res.release;
                        updateStatusView.setTextColor(UiHelper.COLOR_PRIMARY);
                        updateStatusView.setText("Đã tìm thấy phiên bản mới!");

                        String sizeStr = availableRelease.apkSize > 0
                                ? "  ·  " + DefectApp.formatBytes(availableRelease.apkSize)
                                : "";
                        updateTitleView.setText("Phiên bản " + availableRelease.version
                                + (availableRelease.tag != null ? " (" + availableRelease.tag + ")" : "")
                                + sizeStr);
                        updateNotesView.setText(availableRelease.notes != null && !availableRelease.notes.trim().isEmpty()
                                ? availableRelease.notes.trim()
                                : "Không có ghi chú phát hành.");
                        downloadBar.setVisibility(View.GONE);
                        downloadProgressText.setVisibility(View.GONE);
                        downloadBtn.setEnabled(true);
                        downloadBtn.setVisibility(View.VISIBLE);
                        installBtn.setVisibility(View.GONE);
                        updateDetailsBox.setVisibility(View.VISIBLE);
                    }
                });
            }
        }).start();
    }

    private void downloadUpdate() {
        if (busyUpdate || availableRelease == null) {
            return;
        }
        busyUpdate = true;
        checkUpdateBtn.setEnabled(false);
        downloadBtn.setEnabled(false);
        installBtn.setVisibility(View.GONE);
        downloadBar.setProgress(0);
        downloadBar.setVisibility(View.VISIBLE);
        downloadProgressText.setVisibility(View.VISIBLE);
        downloadProgressText.setTextColor(UiHelper.COLOR_MUTED);
        downloadProgressText.setText("Đang kiểm tra SHA256SUMS.txt và tải về…");

        final Updater.ReleaseInfo info = availableRelease;
        final File destDir = ShareProvider.getShareDir(this);

        new Thread(new Runnable() {
            @Override
            public void run() {
                final Updater.DownloadResult res = Updater.downloadAndVerify(info, destDir, new Updater.ProgressListener() {
                    @Override
                    public void onProgress(final long downloaded, final long total, final String status) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (isFinishing() || isDestroyed()) {
                                    return;
                                }
                                if (total > 0) {
                                    int pct = (int) Math.min(100L, Math.round(downloaded * 100.0 / total));
                                    downloadBar.setIndeterminate(false);
                                    downloadBar.setProgress(pct);
                                    downloadProgressText.setText(pct + "%  ("
                                            + DefectApp.formatBytes(downloaded) + " / "
                                            + DefectApp.formatBytes(total) + ")");
                                } else {
                                    downloadBar.setIndeterminate(true);
                                    downloadProgressText.setText(status != null && !status.isEmpty()
                                            ? status
                                            : ("Đã tải " + DefectApp.formatBytes(downloaded)));
                                }
                            }
                        });
                    }
                });

                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        busyUpdate = false;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        checkUpdateBtn.setEnabled(true);
                        downloadBar.setIndeterminate(false);
                        if (res == null || !res.success || res.file == null) {
                            downloadBtn.setEnabled(true);
                            downloadProgressText.setTextColor(UiHelper.COLOR_DANGER);
                            downloadProgressText.setText(res != null && res.message != null
                                    ? res.message
                                    : "Tải về hoặc kiểm tra SHA-256 thất bại.");
                            return;
                        }
                        verifiedApkFile = res.file;
                        downloadBar.setProgress(100);
                        downloadBtn.setVisibility(View.GONE);
                        installBtn.setVisibility(View.VISIBLE);
                        downloadProgressText.setTextColor(UiHelper.COLOR_PASS_FG);
                        downloadProgressText.setText("✓ Đã tải và xác minh SHA-256 khớp. Bấm \"Cài đặt\" để tiếp tục.");
                    }
                });
            }
        }).start();
    }

    private void launchInstaller() {
        if (verifiedApkFile == null || !verifiedApkFile.exists()) {
            UiHelper.toast(this, "Không tìm thấy tệp APK đã xác minh.");
            return;
        }
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(this)
                    .setTitle("Cấp quyền cài đặt")
                    .setMessage("Android yêu cầu bạn cho phép Yomi-Defect List App mở trình cài đặt APK từ nguồn này. Sau khi bật, hãy quay lại và bấm \"Cài đặt\".")
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Mở cài đặt", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            try {
                                Intent s = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:" + getPackageName()));
                                startActivity(s);
                            } catch (Exception e) {
                                UiHelper.toast(SettingsActivity.this, "Không thể mở màn hình cấp quyền.");
                            }
                        }
                    })
                    .show();
            return;
        }
        try {
            Uri uri = ShareProvider.uriForFile(this, verifiedApkFile);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.setClipData(ClipData.newRawUri(verifiedApkFile.getName(), uri));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            UiHelper.toast(this, "Không thể mở trình cài đặt: " + (e.getMessage() != null ? e.getMessage() : "Lỗi không xác định"));
        }
    }

    @SuppressWarnings("unchecked")
    static String summarizeValidatedBackup(Map<String, Object> parsed) {
        int projCount = 0;
        int roomCount = 0;
        int itemCount = 0;
        int photoCount = 0;
        Object projectsObj = parsed != null ? parsed.get("projects") : null;
        if (projectsObj instanceof List) {
            List<Object> projects = (List<Object>) projectsObj;
            projCount = projects.size();
            for (Object po : projects) {
                if (!(po instanceof Map)) {
                    continue;
                }
                Object roomsObj = ((Map<String, Object>) po).get("rooms");
                if (!(roomsObj instanceof List)) {
                    continue;
                }
                List<Object> rooms = (List<Object>) roomsObj;
                roomCount += rooms.size();
                for (Object ro : rooms) {
                    if (!(ro instanceof Map)) {
                        continue;
                    }
                    Object itemsObj = ((Map<String, Object>) ro).get("items");
                    if (!(itemsObj instanceof List)) {
                        continue;
                    }
                    List<Object> items = (List<Object>) itemsObj;
                    itemCount += items.size();
                    for (Object io : items) {
                        if (!(io instanceof Map)) {
                            continue;
                        }
                        Map<String, Object> im = (Map<String, Object>) io;
                        if (im.get("before") instanceof List) {
                            photoCount += ((List<Object>) im.get("before")).size();
                        }
                        if (im.get("after") instanceof List) {
                            photoCount += ((List<Object>) im.get("after")).size();
                        }
                    }
                }
            }
        }
        return "Tệp sao lưu hợp lệ:\n"
                + "• " + projCount + " dự án\n"
                + "• " + roomCount + " khu vực\n"
                + "• " + itemCount + " lỗi\n"
                + "• " + photoCount + " ảnh";
    }
}
