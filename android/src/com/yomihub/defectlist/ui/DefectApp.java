package com.yomihub.defectlist.ui;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import com.yomihub.defectlist.core.JsonStore;
import com.yomihub.defectlist.core.Model;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Application singleton holding JsonStore, AppState, and debounced atomic persistence.
 */
public class DefectApp extends Application {
    public static final String APP_VERSION = "0.0.1";
    public static final int VERSION_CODE = 1;
    public static final long SAVE_DEBOUNCE_MS = 600L;

    public static final String SAVE_IDLE = "idle";
    public static final String SAVE_SAVING = "saving";
    public static final String SAVE_SAVED = "saved";
    public static final String SAVE_READONLY = "readonly";
    public static final String SAVE_ERROR = "error";

    public interface SaveStateListener {
        void onSaveStateChanged(String saveState, String message);
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService saveExecutor = Executors.newSingleThreadExecutor();
    private final Object ioLock = new Object();
    private final List<SaveStateListener> listeners = new ArrayList<SaveStateListener>();

    private JsonStore store;
    private Model.AppState state;
    private JsonStore.LoadResult loadResult;

    private String saveStatus = SAVE_IDLE;
    private String saveMessage = "";
    private volatile long editVersion = 0L;
    private volatile long savedVersion = 0L;

    private final Runnable debouncedSaveTask = new Runnable() {
        @Override
        public void run() {
            if (isReadOnly()) {
                savedVersion = editVersion;
                updateSaveState(SAVE_READONLY, "Chế độ chỉ xem – không thể lưu");
                return;
            }
            if (savedVersion >= editVersion) {
                return;
            }
            final long targetVersion = editVersion;
            final Model.AppState snapshot = Model.deepCopy(state);
            saveExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        synchronized (ioLock) {
                            if (savedVersion >= targetVersion) {
                                return;
                            }
                            store.save(snapshot);
                            savedVersion = targetVersion;
                        }
                        if (savedVersion >= editVersion) {
                            updateSaveState(SAVE_SAVED, "✓ Đã lưu trên thiết bị này");
                        }
                    } catch (final Exception e) {
                        String msg = e.getMessage() != null ? e.getMessage() : "Lỗi ghi tệp";
                        updateSaveState(SAVE_ERROR, "Lỗi khi lưu dữ liệu: " + msg);
                    }
                }
            });
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        store = new JsonStore(getFilesDir());
        pruneShared();
        synchronized (ioLock) {
            loadResult = store.load();
        }
        if (loadResult != null && loadResult.state != null) {
            state = loadResult.state;
        } else {
            state = Model.freshState();
        }
        if (isReadOnly()) {
            saveStatus = SAVE_READONLY;
            saveMessage = "Chế độ chỉ xem – không thể lưu";
        } else {
            saveStatus = SAVE_SAVED;
            saveMessage = "✓ Đã lưu trên thiết bị này";
        }
    }

    /** Exported files are copies: drop reports after a day and backups after 30 days. */
    private void pruneShared() {
        java.io.File[] files = com.yomihub.defectlist.provider.ShareProvider.getShareDir(this).listFiles();
        if (files == null) {
            return;
        }
        for (java.io.File f : files) {
            long days = f.getName().startsWith("Defect-list-backup-") ? 30L : 1L;
            if (System.currentTimeMillis() - f.lastModified() > days * 86400000L) {
                f.delete();
            }
        }
    }

    public JsonStore getStore() {
        return store;
    }

    public Model.AppState getState() {
        return state;
    }

    public JsonStore.LoadResult getLoadResult() {
        return loadResult;
    }

    public boolean isReadOnly() {
        return (loadResult != null && loadResult.readOnly) || (store != null && store.isReadOnly());
    }

    public String getSaveStatus() {
        return saveStatus;
    }

    public String getSaveMessage() {
        return saveMessage;
    }

    public void addSaveStateListener(SaveStateListener listener) {
        if (listener == null) {
            return;
        }
        if (!listeners.contains(listener)) {
            listeners.add(listener);
        }
        listener.onSaveStateChanged(saveStatus, saveMessage);
    }

    public void removeSaveStateListener(SaveStateListener listener) {
        listeners.remove(listener);
    }

    private void updateSaveState(final String newStatus, final String newMessage) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            saveStatus = newStatus;
            saveMessage = newMessage;
            List<SaveStateListener> copy = new ArrayList<SaveStateListener>(listeners);
            for (SaveStateListener l : copy) {
                l.onSaveStateChanged(newStatus, newMessage);
            }
        } else {
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    updateSaveState(newStatus, newMessage);
                }
            });
        }
    }

    public void scheduleSave() {
        if (isReadOnly()) {
            savedVersion = editVersion;
            updateSaveState(SAVE_READONLY, "Chế độ chỉ xem – không thể lưu");
            return;
        }
        editVersion++;
        updateSaveState(SAVE_SAVING, "Đang lưu…");
        mainHandler.removeCallbacks(debouncedSaveTask);
        mainHandler.postDelayed(debouncedSaveTask, SAVE_DEBOUNCE_MS);
    }

    /**
     * Flushes any pending edits immediately and synchronously onto disk.
     */
    public boolean flushNow() {
        mainHandler.removeCallbacks(debouncedSaveTask);
        if (isReadOnly()) {
            savedVersion = editVersion;
            updateSaveState(SAVE_READONLY, "Chế độ chỉ xem – không thể lưu");
            return false;
        }
        if (savedVersion >= editVersion) {
            return true;
        }
        long targetVersion = editVersion;
        Model.AppState snapshot = Model.deepCopy(state);
        try {
            synchronized (ioLock) {
                if (savedVersion < targetVersion) {
                    store.save(snapshot);
                    savedVersion = targetVersion;
                }
            }
            if (savedVersion >= editVersion) {
                updateSaveState(SAVE_SAVED, "✓ Đã lưu trên thiết bị này");
            }
            return true;
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : "Lỗi ghi tệp";
            updateSaveState(SAVE_ERROR, "Lỗi khi lưu dữ liệu: " + msg);
            return false;
        }
    }

    /**
     * Saves the current state immediately and deletes unreferenced photo files only after save succeeds.
     */
    public void saveImmediateAndDeletePhotos(Collection<String> removedFiles) throws IOException {
        mainHandler.removeCallbacks(debouncedSaveTask);
        if (isReadOnly()) {
            savedVersion = editVersion;
            updateSaveState(SAVE_READONLY, "Chế độ chỉ xem – không thể lưu");
            throw new IOException("Ứng dụng đang ở chế độ chỉ xem, không thể lưu thay đổi.");
        }
        long targetVersion = ++editVersion;
        Model.AppState snapshot = Model.deepCopy(state);
        Collection<String> toDelete = removedFiles != null ? removedFiles : Collections.<String>emptyList();
        try {
            synchronized (ioLock) {
                store.deletePhotosAfterSave(snapshot, toDelete);
                savedVersion = Math.max(savedVersion, targetVersion);
            }
            if (savedVersion >= editVersion) {
                updateSaveState(SAVE_SAVED, "✓ Đã lưu trên thiết bị này");
            }
        } catch (IOException e) {
            String msg = e.getMessage() != null ? e.getMessage() : "Lỗi ghi tệp";
            updateSaveState(SAVE_ERROR, "Lỗi khi lưu dữ liệu: " + msg);
            throw e;
        }
    }

    /**
     * Updates in-memory state after a backup restore has already saved state.json on disk.
     */
    public void notifyStateReplaced(Model.AppState newState) {
        mainHandler.removeCallbacks(debouncedSaveTask);
        savedVersion = editVersion;
        if (newState != null) {
            state = newState;
        }
        if (loadResult != null) {
            loadResult.readOnly = store.isReadOnly();
            loadResult.recoveredFromBackup = false;
            loadResult.message = "";
        }
        if (isReadOnly()) {
            updateSaveState(SAVE_READONLY, "Chế độ chỉ xem – không thể lưu");
        } else {
            updateSaveState(SAVE_SAVED, "✓ Đã khôi phục và lưu trên thiết bị này");
        }
    }

    public static String formatBytes(long bytes) {
        if (bytes < 0L) {
            bytes = 0L;
        }
        if (bytes < 1024L) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024.0) {
            return String.format(Locale.US, "%.1f KB", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024.0) {
            return String.format(Locale.US, "%.1f MB", mb);
        }
        double gb = mb / 1024.0;
        return String.format(Locale.US, "%.2f GB", gb);
    }
}
