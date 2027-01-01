package id.mustofa.app.qrtile;

/**
 * Pixel geometry for a QR symbol centered inside a round display's safe square.
 *
 * <p>The whole symbol, including its 4-module quiet zone, stays inside the
 * largest axis-aligned square that fits in the circle, with a small safety
 * margin. Modules always use an integer pixel size so edges stay sharp.
 */
final class QrGeometry {

    static final int QUIET_ZONE_MODULES = 4;
    private static final float LOGO_WIDTH_FRACTION = 0.10f;
    private static final float LOGO_PADDING_FRACTION = 0.08f;

    final int canvasPx;
    final int modules;
    final int modulePx;
    final int quietZonePx;
    final int boxPx;
    final int boxLeft;
    final int qrPx;
    final int qrLeft;
    final int logoMaxPx;
    final int logoPadPx;

    private QrGeometry(
            int canvasPx,
            int modules,
            int modulePx,
            int quietZonePx,
            int boxPx,
            int boxLeft,
            int qrPx,
            int qrLeft,
            int logoMaxPx,
            int logoPadPx) {
        this.canvasPx = canvasPx;
        this.modules = modules;
        this.modulePx = modulePx;
        this.quietZonePx = quietZonePx;
        this.boxPx = boxPx;
        this.boxLeft = boxLeft;
        this.qrPx = qrPx;
        this.qrLeft = qrLeft;
        this.logoMaxPx = logoMaxPx;
        this.logoPadPx = logoPadPx;
    }

    static int maxBoxPx(int canvasPx) {
        int inscribed = (int) Math.floor(canvasPx / Math.sqrt(2.0));
        int safety = Math.max(2, Math.round(canvasPx * 0.008f));
        return Math.max(0, inscribed - safety);
    }

    static QrGeometry compute(int canvasPx, int modules) {
        if (canvasPx <= 0 || modules <= 0) {
            throw new IllegalArgumentException("canvasPx and modules must be positive");
        }
        int maxBox = maxBoxPx(canvasPx);
        int totalModules = modules + 2 * QUIET_ZONE_MODULES;
        int modulePx = maxBox / totalModules;
        if (modulePx < 1) {
            return new QrGeometry(canvasPx, modules, 0, 0, 0, 0, 0, 0, 0, 0);
        }

        int boxPx = totalModules * modulePx;
        int quietZonePx = QUIET_ZONE_MODULES * modulePx;
        int qrPx = modules * modulePx;
        int boxLeft = (canvasPx - boxPx) / 2;
        int qrLeft = boxLeft + quietZonePx;
        int logoMaxPx = Math.max(1, Math.round(qrPx * LOGO_WIDTH_FRACTION));
        int logoPadPx = Math.max(1, Math.round(logoMaxPx * LOGO_PADDING_FRACTION));
        return new QrGeometry(
                canvasPx,
                modules,
                modulePx,
                quietZonePx,
                boxPx,
                boxLeft,
                qrPx,
                qrLeft,
                logoMaxPx,
                logoPadPx);
    }

    boolean fits() {
        return modulePx > 0;
    }
}
