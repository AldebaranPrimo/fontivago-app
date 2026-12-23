// Tests for how overlapping drops fan out.
package it.marcopreti.fontivago;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FanOutTest {

    private static final double STEP = 72;
    private static final double RADIUS = 64;

    // Two drops side by side move apart, each towards its own side: the one on the left stays on the left.
    @Test
    public void twoDropsMoveApartEachTowardsItsOwnSide() {
        double[][] positions = FanOut.positions(new double[][] {{110, 50}, {100, 50}}, STEP, RADIUS);
        assertEquals(RADIUS, positions[0][0], 0.001);
        assertEquals(0, positions[0][1], 0.001);
        assertEquals(-RADIUS, positions[1][0], 0.001);
        assertEquals(0, positions[1][1], 0.001);
    }

    @Test
    public void evenIdenticalPointsEndUpInDifferentPlaces() {
        checkDistances(FanOut.positions(new double[][] {{5, 5}, {5, 5}, {5, 5}}, STEP, RADIUS));
    }

    @Test
    public void eightDropsStayTappableOneByOne() {
        double[][] points = new double[8][];
        for (int i = 0; i < points.length; i++) {
            points[i] = new double[] {i * 3, i * i % 7};
        }
        checkDistances(FanOut.positions(points, STEP, RADIUS));
    }

    private static void checkDistances(double[][] positions) {
        for (int i = 0; i < positions.length; i++) {
            for (int j = 0; j < i; j++) {
                double distance = Math.hypot(positions[i][0] - positions[j][0], positions[i][1] - positions[j][1]);
                assertTrue("too close: " + distance, distance > STEP - 0.001);
            }
        }
    }
}
