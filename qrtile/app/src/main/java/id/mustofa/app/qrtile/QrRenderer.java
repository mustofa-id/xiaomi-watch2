package id.mustofa.app.qrtile;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;

import com.google.zxing.WriterException;
import com.google.zxing.qrcode.encoder.ByteMatrix;

import java.nio.ByteBuffer;

/** Renders a QR on a square canvas with an optional center logo. */
final class QrRenderer {

    private QrRenderer() {
    }

    /** Foreground/background pair for the QR modules and their quiet zone. */
    enum Style {
        GREEN_ON_BLACK(Color.BLACK, 0xFF84C188),
        BLACK_ON_WHITE(Color.WHITE, Color.BLACK);

        final int background;
        final int foreground;

        Style(int background, int foreground) {
            this.background = background;
            this.foreground = foreground;
        }
    }

    static final class Result {
        final Bitmap bitmap;
        final QrGeometry geometry;
        final QrEncoder.Encoded encoded;
        final boolean withLogo;

        Result(Bitmap bitmap, QrGeometry geometry, QrEncoder.Encoded encoded, boolean withLogo) {
            this.bitmap = bitmap;
            this.geometry = geometry;
            this.encoded = encoded;
            this.withLogo = withLogo;
        }
    }

    static Result render(
            String value,
            Bitmap logo,
            int canvasPx,
            Bitmap.Config bitmapConfig,
            Style style) throws WriterException {
        if (canvasPx <= 0) {
            throw new IllegalArgumentException("canvasPx must be positive");
        }
        boolean withLogo = logo != null && !logo.isRecycled();
        QrEncoder.Encoded encoded = QrEncoder.encode(value, withLogo);
        QrGeometry geometry = QrGeometry.compute(canvasPx, encoded.modules);
        if (!geometry.fits()) {
            throw new IllegalArgumentException("QR code does not fit on this display");
        }

        Bitmap bitmap = Bitmap.createBitmap(canvasPx, canvasPx, bitmapConfig);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(style.background);

        Paint background = new Paint();
        background.setColor(style.background);
        background.setStyle(Paint.Style.FILL);
        background.setAntiAlias(false);
        Paint foreground = new Paint();
        foreground.setColor(style.foreground);
        foreground.setStyle(Paint.Style.FILL);
        foreground.setAntiAlias(false);

        canvas.drawRect(
                geometry.boxLeft,
                geometry.boxLeft,
                geometry.boxLeft + geometry.boxPx,
                geometry.boxLeft + geometry.boxPx,
                background);

        ByteMatrix matrix = encoded.matrix;
        int left = geometry.qrLeft;
        int top = geometry.qrLeft;
        int module = geometry.modulePx;
        for (int y = 0; y < encoded.modules; y++) {
            for (int x = 0; x < encoded.modules; x++) {
                if (matrix.get(x, y) != 0) {
                    int px = left + x * module;
                    int py = top + y * module;
                    canvas.drawRect(px, py, px + module, py + module, foreground);
                }
            }
        }

        if (withLogo) {
            drawLogo(canvas, logo, geometry, canvasPx, background);
        }

        return new Result(bitmap, geometry, encoded, withLogo);
    }

    private static void drawLogo(
            Canvas canvas,
            Bitmap logo,
            QrGeometry geometry,
            int canvasPx,
            Paint backing) {
        int maxSide = geometry.logoMaxPx;
        if (maxSide <= 0) {
            return;
        }
        int logoWidth = logo.getWidth();
        int logoHeight = logo.getHeight();
        if (logoWidth <= 0 || logoHeight <= 0) {
            return;
        }
        float scale = Math.min(maxSide / (float) logoWidth, maxSide / (float) logoHeight);
        int drawWidth = Math.max(1, Math.round(logoWidth * scale));
        int drawHeight = Math.max(1, Math.round(logoHeight * scale));
        int left = (canvasPx - drawWidth) / 2;
        int top = (canvasPx - drawHeight) / 2;
        int pad = geometry.logoPadPx;

        canvas.drawRect(
                left - pad,
                top - pad,
                left + drawWidth + pad,
                top + drawHeight + pad,
                backing);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Rect src = new Rect(0, 0, logoWidth, logoHeight);
        Rect dst = new Rect(left, top, left + drawWidth, top + drawHeight);
        canvas.drawBitmap(logo, src, dst, paint);
    }

    static byte[] toRgb565(Bitmap bitmap) {
        if (bitmap.getConfig() != Bitmap.Config.RGB_565) {
            throw new IllegalArgumentException("Expected an RGB_565 bitmap");
        }
        ByteBuffer buffer = ByteBuffer.allocate(bitmap.getByteCount());
        bitmap.copyPixelsToBuffer(buffer);
        return buffer.array();
    }
}
