package id.mustofa.app.qrtile;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Loads, imports, and deletes the optional center logo. */
final class QrLogos {

    private static final int MAX_STORED_PX = 256;

    private QrLogos() {
    }

    static Bitmap load(Context context) {
        File file = QrConfig.logoFile(context);
        if (!file.isFile() || file.length() == 0) {
            return null;
        }
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / sample > MAX_STORED_PX * 2) {
                sample *= 2;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap decoded = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
            if (decoded == null) {
                return null;
            }
            Bitmap scaled = scaleDown(decoded, MAX_STORED_PX);
            if (scaled != decoded) {
                decoded.recycle();
            }
            return scaled;
        } catch (RuntimeException e) {
            return null;
        }
    }

    static boolean importUri(Context context, Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = open(context, uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return false;
        }

        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / sample > MAX_STORED_PX * 2) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap decoded;
        try (InputStream in = open(context, uri)) {
            decoded = BitmapFactory.decodeStream(in, null, options);
        }
        if (decoded == null) {
            return false;
        }

        Bitmap scaled = scaleDown(decoded, MAX_STORED_PX);
        File dir = QrConfig.logoDir(context);
        File target = QrConfig.logoFile(context);
        File temp = new File(dir, "logo.tmp");
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                if (!scaled.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    return false;
                }
            }
            if (target.exists() && !target.delete()) {
                return false;
            }
            return temp.renameTo(target);
        } finally {
            if (scaled != null && scaled != decoded) {
                scaled.recycle();
            }
            if (decoded != null && !decoded.isRecycled()) {
                decoded.recycle();
            }
            if (temp.exists()) {
                temp.delete();
            }
        }
    }

    static void delete(Context context) {
        File file = QrConfig.logoFile(context);
        if (file.isFile()) {
            file.delete();
        }
    }

    private static InputStream open(Context context, Uri uri) throws IOException {
        InputStream in = context.getContentResolver().openInputStream(uri);
        if (in == null) {
            throw new IOException("Cannot open logo URI");
        }
        return in;
    }

    private static Bitmap scaleDown(Bitmap source, int maxPx) {
        int width = source.getWidth();
        int height = source.getHeight();
        int longest = Math.max(width, height);
        if (longest <= maxPx) {
            return source;
        }
        float scale = maxPx / (float) longest;
        int outWidth = Math.max(1, Math.round(width * scale));
        int outHeight = Math.max(1, Math.round(height * scale));
        return Bitmap.createScaledBitmap(source, outWidth, outHeight, true);
    }
}
