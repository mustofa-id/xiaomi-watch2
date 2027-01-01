package id.mustofa.app.qrtile;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class QrGeometryTest {

    private static final int WATCH_PX = 466;

    @Test
    public void centersIntegerModulesInsideRoundSafeSquare() {
        QrGeometry geometry = QrGeometry.compute(WATCH_PX, 21);

        assertTrue(geometry.fits());
        assertEquals(11, geometry.modulePx);
        assertEquals(4 * geometry.modulePx, geometry.quietZonePx);
        assertEquals(21 * geometry.modulePx, geometry.qrPx);
        assertEquals((21 + 8) * geometry.modulePx, geometry.boxPx);
        assertEquals((WATCH_PX - geometry.boxPx) / 2, geometry.boxLeft);
        assertEquals(geometry.boxLeft + geometry.quietZonePx, geometry.qrLeft);
        assertTrue(geometry.boxPx <= QrGeometry.maxBoxPx(WATCH_PX));
    }

    @Test
    public void boxCornersStayInsideRoundDisplay() {
        for (int modules : new int[] {21, 25, 37, 57, 77, 97, 137, 177}) {
            QrGeometry geometry = QrGeometry.compute(WATCH_PX, modules);
            assertTrue("fits for " + modules, geometry.fits());
            double radius = WATCH_PX / 2.0;
            double halfBox = geometry.boxPx / 2.0;
            double cornerX = geometry.boxLeft + halfBox - radius;
            double cornerY = geometry.boxLeft + halfBox - radius;
            assertTrue(
                    "corner inside circle for " + modules,
                    cornerX * cornerX + cornerY * cornerY <= radius * radius + 0.001);
        }
    }

    @Test
    public void logoStaysWithinTenPercentWidth() {
        for (int modules : new int[] {21, 37, 57, 97, 177}) {
            QrGeometry geometry = QrGeometry.compute(WATCH_PX, modules);
            assertTrue(geometry.logoMaxPx <= Math.ceil(geometry.qrPx * 0.10));
            assertTrue(geometry.logoPadPx >= 1);
            assertTrue(geometry.logoMaxPx < geometry.boxPx);
        }
    }

    @Test
    public void reportsWhenQrCannotFit() {
        QrGeometry geometry = QrGeometry.compute(100, 177);
        assertFalse(geometry.fits());
        assertEquals(0, geometry.modulePx);
    }
}
