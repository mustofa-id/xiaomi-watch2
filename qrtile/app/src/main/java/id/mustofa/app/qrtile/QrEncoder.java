package id.mustofa.app.qrtile;

import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.ByteMatrix;
import com.google.zxing.qrcode.encoder.Encoder;
import com.google.zxing.qrcode.encoder.QRCode;

import java.util.EnumMap;
import java.util.Map;

/** Pure-Java QR encoding with the error correction rules used by the tile. */
final class QrEncoder {

    static final class Encoded {
        final ByteMatrix matrix;
        final int modules;
        final int version;
        final ErrorCorrectionLevel level;

        Encoded(ByteMatrix matrix, int version, ErrorCorrectionLevel level) {
            this.matrix = matrix;
            this.modules = matrix.getWidth();
            this.version = version;
            this.level = level;
        }
    }

    private QrEncoder() {
    }

    static Encoded encode(String value, boolean withLogo) throws WriterException {
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("QR value is empty");
        }
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        if (!isAscii(value)) {
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        }
        ErrorCorrectionLevel level = withLogo ? ErrorCorrectionLevel.H : ErrorCorrectionLevel.M;
        QRCode qr = Encoder.encode(value, level, hints);
        return new Encoded(qr.getMatrix(), qr.getVersion().getVersionNumber(), qr.getECLevel());
    }

    private static boolean isAscii(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) > 0x7F) {
                return false;
            }
        }
        return true;
    }
}
