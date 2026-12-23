package com.yomihub.defectlist.provider;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * ContentProvider that strictly serves temporary camera capture files inside {@code <cacheDir>/camera/}.
 */
public class CameraTempProvider extends ContentProvider {

    public static final String AUTHORITY = "com.yomihub.defectlist.camera";
    private static final String CAMERA_DIR_NAME = "camera";
    private static final Pattern CAPTURE_NAME_PATTERN = Pattern.compile("^cam_[a-zA-Z0-9_-]+\\.jpg$");

    public static File getCameraDir(Context ctx) {
        if (ctx == null) {
            throw new IllegalArgumentException("Context must not be null");
        }
        File dir = new File(ctx.getCacheDir(), CAMERA_DIR_NAME);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static File createCaptureFile(Context ctx) {
        File dir = getCameraDir(ctx);
        String name = "cam_" + UUID.randomUUID().toString().replace("-", "") + ".jpg";
        return new File(dir, name);
    }

    public static Uri uriForFile(Context ctx, File file) {
        if (ctx == null || file == null) {
            throw new IllegalArgumentException("Context and file must not be null");
        }
        String name = file.getName();
        if (!CAPTURE_NAME_PATTERN.matcher(name).matches()) {
            throw new SecurityException("Invalid camera capture filename");
        }
        try {
            File cameraDir = getCameraDir(ctx);
            String prefix = canonicalPrefix(cameraDir);
            String filePath = file.getCanonicalPath();
            if (!filePath.startsWith(prefix)) {
                throw new SecurityException("File is outside camera cache directory");
            }
            return new Uri.Builder()
                    .scheme("content")
                    .authority(AUTHORITY)
                    .appendPath(name)
                    .build();
        } catch (IOException e) {
            throw new SecurityException("Failed to resolve canonical path", e);
        }
    }

    private static String canonicalPrefix(File dir) throws IOException {
        String path = dir.getCanonicalPath();
        return path.endsWith(File.separator) ? path : (path + File.separator);
    }

    private File resolveFile(Uri uri) {
        Context ctx = getContext();
        if (ctx == null) {
            throw new SecurityException("Provider context is null");
        }
        if (uri == null) {
            throw new SecurityException("URI is null");
        }
        String authority = uri.getAuthority();
        if (authority != null && !AUTHORITY.equals(authority)) {
            throw new SecurityException("Invalid authority: " + authority);
        }
        List<String> segments = uri.getPathSegments();
        if (segments == null || segments.size() != 1) {
            throw new SecurityException("Camera URI must have exactly one path segment");
        }
        String name = segments.get(0);
        if (name == null || !CAPTURE_NAME_PATTERN.matcher(name).matches()) {
            throw new SecurityException("Invalid camera capture filename");
        }
        try {
            File cameraDir = getCameraDir(ctx);
            String prefix = canonicalPrefix(cameraDir);
            File target = new File(cameraDir, name);
            String targetPath = target.getCanonicalPath();
            if (!targetPath.startsWith(prefix)) {
                throw new SecurityException("Path traversal detected");
            }
            return target;
        } catch (IOException e) {
            throw new SecurityException("Failed to resolve camera file path", e);
        }
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = resolveFile(uri);
        int flags;
        if ("r".equals(mode)) {
            if (!file.exists() || !file.isFile()) {
                throw new FileNotFoundException("Camera file not found: " + uri);
            }
            flags = ParcelFileDescriptor.MODE_READ_ONLY;
        } else if ("w".equals(mode)) {
            flags = ParcelFileDescriptor.MODE_WRITE_ONLY | ParcelFileDescriptor.MODE_CREATE;
        } else if ("wt".equals(mode)) {
            flags = ParcelFileDescriptor.MODE_WRITE_ONLY
                    | ParcelFileDescriptor.MODE_CREATE
                    | ParcelFileDescriptor.MODE_TRUNCATE;
        } else if ("rw".equals(mode)) {
            flags = ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_CREATE;
        } else if ("rwt".equals(mode)) {
            flags = ParcelFileDescriptor.MODE_READ_WRITE
                    | ParcelFileDescriptor.MODE_CREATE
                    | ParcelFileDescriptor.MODE_TRUNCATE;
        } else {
            throw new SecurityException("Unsupported mode: " + mode);
        }
        return ParcelFileDescriptor.open(file, flags);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        File file = resolveFile(uri);
        String[] cols = projection;
        if (cols == null) {
            cols = new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        }
        MatrixCursor cursor = new MatrixCursor(cols, 1);
        if (!file.exists() || !file.isFile()) {
            return cursor;
        }
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            String col = cols[i];
            if (OpenableColumns.DISPLAY_NAME.equals(col)) {
                row[i] = file.getName();
            } else if (OpenableColumns.SIZE.equals(col)) {
                row[i] = Long.valueOf(file.length());
            } else {
                row[i] = null;
            }
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return "image/jpeg";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Insert not supported");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Delete not supported");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Update not supported");
    }
}
