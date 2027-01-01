package id.mustofa.app.qrtile;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.WriterException;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.ByteMatrix;

import org.junit.Test;

import java.util.Collections;

public class QrEncoderTest {

    @Test
    public void encodesUrlWithMediumErrorCorrection() throws Exception {
        String value = "https://example.com/ticket/12345";
        QrEncoder.Encoded encoded = QrEncoder.encode(value, false);

        assertEquals(ErrorCorrectionLevel.M, encoded.level);
        assertEquals(4 * encoded.version + 17, encoded.modules);
        assertEquals(value, decode(encoded.matrix));
    }

    @Test
    public void logoUsesHighErrorCorrection() throws Exception {
        String value = "https://example.com/ticket/12345";
        QrEncoder.Encoded plain = QrEncoder.encode(value, false);
        QrEncoder.Encoded withLogo = QrEncoder.encode(value, true);

        assertEquals(ErrorCorrectionLevel.H, withLogo.level);
        assertTrue(withLogo.version >= plain.version);
        assertEquals(value, decode(withLogo.matrix));
    }

    @Test
    public void roundTripsUnicode() throws Exception {
        String value = "Kafé — 日本語";
        QrEncoder.Encoded encoded = QrEncoder.encode(value, true);
        assertEquals(value, decode(encoded.matrix));
    }

    @Test
    public void rejectsValueTooLongForQrCode() {
        String value = "a".repeat(5000);
        try {
            QrEncoder.encode(value, false);
            fail("Expected WriterException");
        } catch (WriterException expected) {
            // Expected.
        }
    }

    private static String decode(ByteMatrix matrix) throws Exception {
        int scale = 4;
        int quiet = 4;
        int total = (matrix.getWidth() + 2 * quiet) * scale;
        byte[] pixels = new byte[total * total];
        java.util.Arrays.fill(pixels, (byte) 0xFF);
        for (int y = 0; y < matrix.getHeight(); y++) {
            for (int x = 0; x < matrix.getWidth(); x++) {
                if (matrix.get(x, y) == 0) {
                    continue;
                }
                int left = (x + quiet) * scale;
                int top = (y + quiet) * scale;
                for (int py = top; py < top + scale; py++) {
                    for (int px = left; px < left + scale; px++) {
                        pixels[py * total + px] = 0;
                    }
                }
            }
        }
        MatrixLuminanceSource source = new MatrixLuminanceSource(pixels, total);
        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));
        return new QRCodeReader()
                .decode(bitmap, Collections.singletonMap(DecodeHintType.TRY_HARDER, true))
                .getText();
    }

    private static final class MatrixLuminanceSource extends LuminanceSource {
        private final byte[] pixels;

        MatrixLuminanceSource(byte[] pixels, int width) {
            super(width, width);
            this.pixels = pixels;
        }

        @Override
        public byte[] getRow(int y, byte[] row) {
            int width = getWidth();
            if (row == null || row.length < width) {
                row = new byte[width];
            }
            System.arraycopy(pixels, y * width, row, 0, width);
            return row;
        }

        @Override
        public byte[] getMatrix() {
            return pixels;
        }
    }
}
