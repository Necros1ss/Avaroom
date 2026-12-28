package com.avaroom.app.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.exifinterface.media.ExifInterface;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ImageCompressUtils {

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private ImageCompressUtils() {}

    public static void runAsync(@NonNull Runnable task) {
        EXECUTOR.execute(task);
    }

    @Nullable
    public static byte[] compressUriToJpeg(@NonNull Context context, @NonNull Uri uri,
                                           int maxDimPx, int initialQuality, int maxBytes) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream is = context.getContentResolver().openInputStream(uri)) {
                if (is == null) return null;
                BitmapFactory.decodeStream(is, null, bounds);
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx);
            Bitmap decoded;
            try (InputStream is = context.getContentResolver().openInputStream(uri)) {
                if (is == null) return null;
                decoded = BitmapFactory.decodeStream(is, null, opts);
            }
            if (decoded == null) return null;

            int rotation = readExifRotation(context, uri, null);
            return scaleAndCompress(decoded, rotation, maxDimPx, initialQuality, maxBytes);
        } catch (Exception e) {
            return null;
        }
    }

    @Nullable
    public static byte[] compressFileToJpeg(@NonNull File file,
                                            int maxDimPx, int initialQuality, int maxBytes) {
        Bitmap decoded = decodeRotatedBitmap(file.getAbsolutePath(), maxDimPx);
        if (decoded == null) return null;
        return compressBitmapToJpeg(decoded, maxDimPx, initialQuality, maxBytes);
    }

    @Nullable
    public static Bitmap decodeRotatedBitmap(@NonNull String filePath, int maxDimPx) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(filePath, bounds);

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx);
            Bitmap decoded = BitmapFactory.decodeFile(filePath, opts);
            if (decoded == null) return null;

            int rotation = readExifRotation(null, null, filePath);
            if (rotation == 0) return decoded;

            Matrix matrix = new Matrix();
            matrix.postRotate(rotation);
            Bitmap rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), matrix, true);
            if (rotated != decoded) decoded.recycle();
            return rotated;
        } catch (Exception e) {
            return null;
        }
    }

    @Nullable
    public static byte[] compressBitmapToJpeg(@NonNull Bitmap source,
                                              int maxDimPx, int initialQuality, int maxBytes) {
        if (source.isRecycled()) return null;
        try {
            return scaleAndCompress(source, 0, maxDimPx, initialQuality, maxBytes);
        } catch (Exception e) {
            return null;
        }
    }

    private static int computeInSampleSize(int width, int height, int maxDimPx) {
        int inSampleSize = 1;
        if (width <= 0 || height <= 0 || maxDimPx <= 0) return inSampleSize;
        int maxSide = Math.max(width, height);
        while ((maxSide / inSampleSize) > maxDimPx * 2) {
            inSampleSize *= 2;
        }
        return inSampleSize;
    }

    private static int readExifRotation(@Nullable Context ctx, @Nullable Uri uri, @Nullable String filePath) {
        try {
            ExifInterface exif;
            if (filePath != null) {
                exif = new ExifInterface(filePath);
            } else if (ctx != null && uri != null) {
                try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
                    if (is == null) return 0;
                    exif = new ExifInterface(is);
                }
            } else {
                return 0;
            }
            int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90) return 90;
            if (orientation == ExifInterface.ORIENTATION_ROTATE_180) return 180;
            if (orientation == ExifInterface.ORIENTATION_ROTATE_270) return 270;
        } catch (Exception ignored) {}
        return 0;
    }

    private static byte[] scaleAndCompress(@NonNull Bitmap source, int rotation,
                                           int maxDimPx, int initialQuality, int maxBytes) {
        Bitmap current = source;
        if (rotation != 0) {
            Matrix matrix = new Matrix();
            matrix.postRotate(rotation);
            Bitmap rotated = Bitmap.createBitmap(current, 0, 0, current.getWidth(), current.getHeight(), matrix, true);
            if (rotated != current) current.recycle();
            current = rotated;
        }

        int w = current.getWidth();
        int h = current.getHeight();
        int maxSide = Math.max(w, h);
        if (maxDimPx > 0 && maxSide > maxDimPx) {
            float scale = (float) maxDimPx / maxSide;
            int targetW = Math.max(1, Math.round(w * scale));
            int targetH = Math.max(1, Math.round(h * scale));
            Bitmap scaled = Bitmap.createScaledBitmap(current, targetW, targetH, true);
            if (scaled != current) current.recycle();
            current = scaled;
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int quality = initialQuality;
        current.compress(Bitmap.CompressFormat.JPEG, quality, baos);
        while (maxBytes > 0 && baos.size() > maxBytes && quality > 40) {
            baos.reset();
            quality -= 10;
            current.compress(Bitmap.CompressFormat.JPEG, quality, baos);
        }
        while (maxBytes > 0 && baos.size() > maxBytes && Math.max(current.getWidth(), current.getHeight()) > 400) {
            int nextW = Math.max(1, Math.round(current.getWidth() * 0.75f));
            int nextH = Math.max(1, Math.round(current.getHeight() * 0.75f));
            Bitmap shrunk = Bitmap.createScaledBitmap(current, nextW, nextH, true);
            if (shrunk != current) current.recycle();
            current = shrunk;
            for (int q = 70; q >= 40; q -= 10) {
                baos.reset();
                current.compress(Bitmap.CompressFormat.JPEG, q, baos);
                if (baos.size() <= maxBytes) break;
            }
        }
        current.recycle();
        return baos.toByteArray();
    }
}
