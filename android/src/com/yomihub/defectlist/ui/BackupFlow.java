package com.yomihub.defectlist.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;

import com.yomihub.defectlist.core.Backup;
import com.yomihub.defectlist.core.FileNaming;
import com.yomihub.defectlist.core.Model;
import com.yomihub.defectlist.provider.ShareProvider;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Backup and restore steps shared by the main and settings screens. */
final class BackupFlow {
    private BackupFlow() {
    }

    interface Job<T> {
        T run() throws Exception;
    }

    interface Done<T> {
        /** Runs on the main thread, also when the screen is already gone. */
        void finished(T result, String error, boolean screenGone);
    }

    static <T> void background(final Activity a, String message, final Job<T> job, final Done<T> done) {
        final Dialog busy = UiHelper.showBusyDialog(a, message);
        new Thread(new Runnable() {
            @Override
            public void run() {
                T result = null;
                String error = null;
                try {
                    result = job.run();
                } catch (OutOfMemoryError e) {
                    error = "Thiết bị không đủ bộ nhớ cho thao tác này.";
                } catch (Exception e) {
                    error = e.getMessage() != null ? e.getMessage() : "Lỗi không xác định";
                }
                final T finalResult = result;
                final String finalError = error;
                a.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        UiHelper.safeDismiss(a, busy);
                        done.finished(finalResult, finalError, a.isFinishing() || a.isDestroyed());
                    }
                });
            }
        }).start();
    }

    static void pickTarget(Activity a, int request) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "Defect-list-backup-" + Model.today() + ".json");
        start(a, i, request);
    }

    static void pickSource(Activity a, int request) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        start(a, i, request);
    }

    private static void start(Activity a, Intent i, int request) {
        ((DefectApp) a.getApplication()).flushNow();
        try {
            a.startActivityForResult(i, request);
        } catch (Exception e) {
            UiHelper.toast(a, "Không thể mở trình chọn tệp.");
        }
    }

    static void save(final Activity a, final Uri uri) {
        final DefectApp app = (DefectApp) a.getApplication();
        final Model.AppState snapshot = Model.deepCopy(app.getState());
        background(a, "Đang ghi bản sao lưu…", new Job<Integer>() {
            @Override
            public Integer run() throws Exception {
                OutputStream out = a.getContentResolver().openOutputStream(uri, "wt");
                if (out == null) {
                    throw new IOException("Không ghi được vào tệp đã chọn.");
                }
                try {
                    return Backup.export(snapshot, app.getStore().getPhotosDir(), out);
                } finally {
                    out.close();
                }
            }
        }, new Done<Integer>() {
            @Override
            public void finished(Integer missing, String error, boolean gone) {
                UiHelper.toast(app, error != null ? "Lỗi sao lưu: " + error
                        : "Đã lưu bản sao lưu JSON." + missingNote(missing));
            }
        });
    }

    static void share(final Activity a) {
        final DefectApp app = (DefectApp) a.getApplication();
        app.flushNow();
        final Model.AppState snapshot = Model.deepCopy(app.getState());
        final File target = FileNaming.nextBackupFile(ShareProvider.getShareDir(a), Model.today());
        background(a, "Đang tạo bản sao lưu JSON…", new Job<Integer>() {
            @Override
            public Integer run() throws Exception {
                return Backup.export(snapshot, app.getStore().getPhotosDir(), target);
            }
        }, new Done<Integer>() {
            @Override
            public void finished(Integer missing, String error, boolean gone) {
                if (gone) {
                    return;
                }
                if (error != null) {
                    UiHelper.toast(a, "Lỗi sao lưu: " + error);
                    return;
                }
                if (missing > 0) {
                    UiHelper.toast(a, missingNote(missing).trim());
                }
                UiHelper.shareFile(a, target, "Chia sẻ bản sao lưu JSON");
            }
        });
    }

    private static String missingNote(int missing) {
        return missing > 0 ? " Bỏ qua " + missing + " ảnh không còn tệp trên máy." : "";
    }

    static void restore(final Activity a, final Uri uri, final Runnable refresh) {
        final DefectApp app = (DefectApp) a.getApplication();
        if (app.isReadOnly()) {
            UiHelper.toast(a, "Chế độ chỉ xem – không thể khôi phục.");
            return;
        }
        app.flushNow();
        background(a, "Đang kiểm tra bản sao lưu…", new Job<Backup.Prepared>() {
            @Override
            public Backup.Prepared run() throws Exception {
                InputStream in = a.getContentResolver().openInputStream(uri);
                if (in == null) {
                    throw new IOException("Không thể đọc tệp đã chọn.");
                }
                try {
                    return Backup.prepare(in, app.getStore());
                } finally {
                    in.close();
                }
            }
        }, new Done<Backup.Prepared>() {
            @Override
            public void finished(final Backup.Prepared p, String error, boolean gone) {
                if (gone) {
                    if (p != null) {
                        p.discard();
                    }
                    return;
                }
                if (error != null) {
                    message(a, "Tệp sao lưu không hợp lệ", error + "\n\nDữ liệu hiện tại không thay đổi.");
                    return;
                }
                confirm(a, app, p, refresh);
            }
        });
    }

    private static void confirm(final Activity a, final DefectApp app, final Backup.Prepared p, final Runnable refresh) {
        final boolean[] accepted = {false};
        AlertDialog d = new AlertDialog.Builder(a)
                .setTitle("Thay toàn bộ dữ liệu?")
                .setMessage("Bản sao lưu gồm " + p.projects + " dự án, " + p.rooms + " khu vực, " + p.items
                        + " lỗi và " + p.photoCount() + " ảnh.\n\nỨng dụng tự lưu dữ liệu hiện tại thành một bản sao lưu trước khi thay.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Khôi phục", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        accepted[0] = true;
                        run(a, app, p, refresh);
                    }
                })
                .create();
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                // The button handler may run after this message, so look again once it has.
                new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                    @Override
                    public void run() {
                        if (!accepted[0]) {
                            p.discard();
                        }
                    }
                });
            }
        });
        d.show();
    }

    private static void run(final Activity a, final DefectApp app, final Backup.Prepared p, final Runnable refresh) {
        app.flushNow();
        background(a, "Đang khôi phục dữ liệu và ảnh…", new Job<Backup.RestoreResult>() {
            @Override
            public Backup.RestoreResult run() throws Exception {
                return Backup.restore(p, app.getStore(), ShareProvider.getShareDir(a));
            }
        }, new Done<Backup.RestoreResult>() {
            @Override
            public void finished(final Backup.RestoreResult r, String error, boolean gone) {
                if (r != null) {
                    // Must happen even if the screen was rotated away, or the old data in memory
                    // would be saved over the restored data.
                    app.notifyStateReplaced(r.state);
                }
                if (gone) {
                    return;
                }
                if (error != null) {
                    message(a, "Chưa khôi phục", error + "\n\nDữ liệu hiện tại không thay đổi.");
                    return;
                }
                refresh.run();
                new AlertDialog.Builder(a)
                        .setTitle("Đã khôi phục")
                        .setMessage("Đã khôi phục " + r.restoredPhotos + " ảnh.\n\nDữ liệu trước đó được giữ 30 ngày trong tệp "
                                + r.preRestoreBackupFile.getName() + ". Bấm “Lưu bản cũ” nếu muốn cất tệp này ra ngoài ứng dụng.")
                        .setNeutralButton("Lưu bản cũ", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                UiHelper.shareFile(a, r.preRestoreBackupFile, "Lưu bản dữ liệu cũ");
                            }
                        })
                        .setPositiveButton("Đóng", null)
                        .show();
            }
        });
    }

    static void message(Activity a, String title, String text) {
        new AlertDialog.Builder(a).setTitle(title).setMessage(text).setPositiveButton("Đóng", null).show();
    }
}
