package com.yomihub.defectlist.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import com.yomihub.defectlist.core.Model;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * EXIF-aware photo compression and safe sampled decoding for Android API 23..35.
 */
public final class ImageHelper {
    public static final int MAX_DIMENSION_PX = 1600;
    public static final int JPEG_QUALITY = 82;

    private ImageHelper() {
    }

    public static Model.PhotoRef saveCompressedPhoto(Context ctx, File srcFile, File photosDir) throws IOException {
        if (srcFile == null || !srcFile.exists() || srcFile.length() == 0L) {
            throw new IOException("Tệp ảnh nguồn không tồn tại hoặc rỗng.");
        }
        return compressFromPath(srcFile.getAbsolutePath(), photosDir);
    }

    public static Model.PhotoRef saveCompressedPhoto(Context ctx, Uri srcUri, File photosDir) throws IOException {
        if (srcUri == null) {
            throw new IOException("Không có đường dẫn ảnh được chọn.");
        }
        File tempFile = File.createTempFile("ydl_imp_", ".tmp", ctx.getCacheDir());
        InputStream in = null;
        FileOutputStream out = null;
        try {
            in = ctx.getContentResolver().openInputStream(srcUri);
            if (in == null) {
                throw new IOException("Không thể đọc ảnh từ nguồn đã chọn.");
            }
            out = new FileOutputStream(tempFile);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
            out.close();
            out = null;
            in.close();
            in = null;
            return compressFromPath(tempFile.getAbsolutePath(), photosDir);
        } finally {
            closeQuietly(in);
            closeQuietly(out);
            if (tempFile.exists()) {
                //noinspection ResultOfMethodCallIgnored
                tempFile.delete();
            }
        }
    }

    private static Model.PhotoRef compressFromPath(String srcPath, File photosDir) throws IOException {
        if (!photosDir.exists() && !photosDir.mkdirs()) {
            throw new IOException("Không thể tạo thư mục lưu ảnh.");
        }

        int orientation = readExifOrientation(srcPath);

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(srcPath, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Tệp ảnh không hợp lệ hoặc bị hỏng.");
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION_PX);
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap decoded = BitmapFactory.decodeFile(srcPath, opts);
        if (decoded == null) {
            throw new IOException("Không thể giải mã hình ảnh.");
        }

        Bitmap transformed = null;
        Bitmap rgb = null;
        File outFile = null;
        File tmpFile = null;
        FileOutputStream fos = null;
        try {
            transformed = applyExifAndScale(decoded, orientation, MAX_DIMENSION_PX);
            if (transformed != decoded) {
                decoded.recycle();
                decoded = null;
            }

            // Composite onto white so PNG/WebP transparency does not turn black in JPEG
            if (transformed.hasAlpha()) {
                rgb = Bitmap.createBitmap(transformed.getWidth(), transformed.getHeight(), Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(rgb);
                canvas.drawColor(Color.WHITE);
                canvas.drawBitmap(transformed, 0f, 0f, null);
                transformed.recycle();
                transformed = rgb;
                rgb = null;
            }

            String id = Model.newId();
            String fileName = id + ".jpg";
            outFile = new File(photosDir, fileName);
            tmpFile = new File(photosDir, fileName + ".tmp");

            fos = new FileOutputStream(tmpFile);
            if (!transformed.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)) {
                throw new IOException("Không thể nén ảnh JPEG.");
            }
            fos.flush();
            try {
                fos.getFD().sync();
            } catch (IOException ignored) {
            }
            fos.close();
            fos = null;

            if (outFile.exists() && !outFile.delete()) {
                throw new IOException("Không thể ghi đè tệp ảnh.");
            }
            if (!tmpFile.renameTo(outFile)) {
                throw new IOException("Không thể hoàn tất lưu tệp ảnh.");
            }

            Model.PhotoRef ref = new Model.PhotoRef();
            ref.id = id;
            ref.date = Model.today();
            ref.file = fileName;
            return ref;
        } catch (IOException e) {
            if (tmpFile != null && tmpFile.exists()) {
                //noinspection ResultOfMethodCallIgnored
                tmpFile.delete();
            }
            if (outFile != null && outFile.exists()) {
                //noinspection ResultOfMethodCallIgnored
                outFile.delete();
            }
            throw e;
        } finally {
            closeQuietly(fos);
            if (decoded != null && !decoded.isRecycled()) {
                decoded.recycle();
            }
            if (transformed != null && !transformed.isRecycled()) {
                transformed.recycle();
            }
            if (rgb != null && !rgb.isRecycled()) {
                rgb.recycle();
            }
        }
    }

    private static int readExifOrientation(String path) {
        try {
            // API 23 only has ExifInterface(String path)
            ExifInterface exif = new ExifInterface(path);
            return exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException e) {
            return ExifInterface.ORIENTATION_NORMAL;
        }
    }

    private static Bitmap applyExifAndScale(Bitmap src, int orientation, int maxDim) {
        Matrix matrix = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                matrix.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                matrix.postRotate(180f);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                matrix.postScale(1f, -1f);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                matrix.postRotate(90f);
                matrix.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_90:
                matrix.postRotate(90f);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                matrix.postRotate(-90f);
                matrix.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                matrix.postRotate(270f);
                break;
            default:
                break;
        }

        int w = src.getWidth();
        int h = src.getHeight();
        int maxSide = Math.max(w, h);
        if (maxSide > maxDim) {
            float scale = (float) maxDim / (float) maxSide;
            matrix.postScale(scale, scale);
        }

        if (matrix.isIdentity()) {
            return src;
        }
        return Bitmap.createBitmap(src, 0, 0, w, h, matrix, true);
    }

    public static int computeInSampleSize(int width, int height, int targetMaxDim) {
        int inSampleSize = 1;
        int maxSide = Math.max(width, height);
        while ((maxSide / inSampleSize) > targetMaxDim * 2) {
            inSampleSize *= 2;
        }
        return Math.max(1, inSampleSize);
    }

    public static Bitmap decodeSampled(File file, int maxDim) {
        if (file == null || !file.exists() || maxDim <= 0) {
            return null;
        }
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim);
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap bmp = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
            if (bmp == null) {
                return null;
            }
            int maxSide = Math.max(bmp.getWidth(), bmp.getHeight());
            if (maxSide > maxDim) {
                float scale = (float) maxDim / (float) maxSide;
                int nw = Math.max(1, Math.round(bmp.getWidth() * scale));
                int nh = Math.max(1, Math.round(bmp.getHeight() * scale));
                Bitmap scaled = Bitmap.createScaledBitmap(bmp, nw, nh, true);
                if (scaled != bmp) {
                    bmp.recycle();
                }
                return scaled;
            }
            return bmp;
        } catch (OutOfMemoryError oom) {
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private static void closeQuietly(java.io.Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (IOException ignored) {
            }
        }
    }
}
