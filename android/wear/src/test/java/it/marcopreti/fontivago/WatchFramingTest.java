package it.marcopreti.fontivago;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WatchFramingTest {

    @Test
    public void onASquareScreenItIsThePhoneSpace() {
        assertArrayEquals(new int[] {88, 80, 88, 104}, WatchFraming.padding(480, 480, 2f, false));
    }

    // 192 dp across, like many round watches: the box is shifted upwards, and in each of its corners the drop, with its
    // distance label, stays inside the circle.
    @Test
    public void onARoundScreenTheDropsStayInsideTheCircle() {
        float d = 2f;
        int side = 384;
        int[] p = WatchFraming.padding(side, side, d, true);
        double r = side / 2.0;
        double left = p[0] - r;
        double right = side - p[2] - r;
        double top = p[1] - r;
        double bottom = side - p[3] - r;
        assertTrue("there is room to frame", right - left > 60 * d && bottom - top > 60 * d);
        assertTrue("shifted upwards", -top > bottom);
        for (double x : new double[] {left, right}) {
            double out = Math.signum(x);
            // Label corners under the bottom corners, tip and sides of the drop at the top corners.
            assertTrue(Math.hypot(x + out * 32 * d, bottom + 45 * d) <= r);
            assertTrue(Math.hypot(x, top - 33 * d) <= r);
            assertTrue(Math.hypot(x + out * 20 * d, top) <= r);
        }
    }

    @Test
    public void onATinyScreenThereIsStillABox() {
        int[] p = WatchFraming.padding(240, 240, 2f, true);
        assertTrue(p[0] + p[2] < 240 && p[1] + p[3] < 240);
    }
}
