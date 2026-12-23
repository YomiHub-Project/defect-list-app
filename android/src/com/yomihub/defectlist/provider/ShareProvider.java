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
import java.util.Locale;

/**
 * Read-only ContentProvider that serves files strictly inside {@code <filesDir>/share/}.
 */
public class ShareProvider extends ContentProvider {

    public static final String AUTHORITY = "com.yomihub.defectlist.share";
    private static final String SHARE_DIR_NAME = "share";

    public static File getShareDir(Context ctx) {
        if (ctx == null) {
            throw new IllegalArgumentException("Context must not be null");
        }
        File dir = new File(ctx.getFilesDir(), SHARE_DIR_NAME);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static Uri uriForFile(Context ctx, File file) {
        if (ctx == null || file == null) {
            throw new IllegalArgumentException("Context and file must not be null");
        }
        try {
            File shareDir = getShareDir(ctx);
            String sharePrefix = canonicalPrefix(shareDir);
            String filePath = file.getCanonicalPath();
            if (!filePath.startsWith(sharePrefix)) {
                throw new SecurityException("File is outside share directory");
            }
            String rel = filePath.substring(sharePrefix.length());
            if (rel.length() == 0) {
                throw new SecurityException("Cannot share directory root");
            }

            Uri.Builder builder = new Uri.Builder()
                    .scheme("content")
                    .authority(AUTHORITY);

            String[] parts = rel.split("[/\\\\]");
            int added = 0;
            for (int i = 0; i < parts.length; i++) {
                String seg = parts[i];
                if (seg.length() == 0) {
                    continue;
                }
                if (".".equals(seg) || "..".equals(seg)) {
                    throw new SecurityException("Invalid path segment");
                }
                builder.appendPath(seg);
                added++;
            }
            if (added == 0) {
                throw new SecurityException("Empty share path");
            }
            return builder.build();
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
        String rawPath = uri.getPath();
        if (rawPath == null || rawPath.length() == 0) {
            throw new SecurityException("Empty URI path");
        }
        String encodedPath = uri.getEncodedPath();
        if (encodedPath != null) {
            String lower = encodedPath.toLowerCase(Locale.US);
            if (lower.contains("%2e") || lower.contains("%5c") || lower.contains("%00")) {
                throw new SecurityException("Forbidden encoded character in path");
            }
        }
        List<String> segments = uri.getPathSegments();
        if (segments == null || segments.isEmpty()) {
            throw new SecurityException("No path segments");
        }
        try {
            File shareDir = getShareDir(ctx);
            String sharePrefix = canonicalPrefix(shareDir);
            File target = shareDir;
            for (int i = 0; i < segments.size(); i++) {
                String seg = segments.get(i);
                if (seg == null || seg.length() == 0 || ".".equals(seg) || "..".equals(seg)
                        || seg.indexOf('/') >= 0 || seg.indexOf('\\') >= 0 || seg.indexOf('\0') >= 0) {
                    throw new SecurityException("Invalid path segment");
                }
                target = new File(target, seg);
            }
            String targetPath = target.getCanonicalPath();
            if (!targetPath.startsWith(sharePrefix)) {
                throw new SecurityException("Path traversal detected");
            }
            return target;
        } catch (IOException e) {
            throw new SecurityException("Failed to resolve file path", e);
        }
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) {
            throw new SecurityException("Read-only provider");
        }
        File file = resolveFile(uri);
        if (!file.exists() || !file.isFile()) {
            throw new FileNotFoundException("File not found: " + uri);
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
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
        String name = uri != null ? uri.getLastPathSegment() : null;
        if (name == null) {
            return "application/octet-stream";
        }
        String lower = name.toLowerCase(Locale.US);
        if (lower.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (lower.endsWith(".xlsx")) {
            return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        }
        if (lower.endsWith(".html") || lower.endsWith(".htm")) {
            return "text/html";
        }
        if (lower.endsWith(".zip")) {
            return "application/zip";
        }
        if (lower.endsWith(".json")) {
            return "application/json";
        }
        if (lower.endsWith(".apk")) {
            return "application/vnd.android.package-archive";
        }
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        if (lower.endsWith(".webp")) {
            return "image/webp";
        }
        return "application/octet-stream";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }
}
