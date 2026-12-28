// How far from the edges of the watch screen the fountains and the location must stay, so that whole drops, distances
// included, can be seen. On a square screen the space is the phone's (MainActivity.frame). On a round one the corners of
// the screen are missing: the points stay inside a box shifted upwards, because the drop is short above its point and the
// distance label is wide underneath, and in each corner of the box the drop must still fit inside the circle.
// Calculations only: it has its own tests.
package it.marcopreti.fontivago;

final class WatchFraming {

    // In dp: left, top, right, bottom, as on the phone.
    private static final float[] AROUND_DROP = {44, 40, 44, 52};
    // The large orange drop drawn by FountainMap, in dp from its point: the tip, the round part at the sides, and the
    // bottom corners of the distance label ("12.5 km" is among the widest).
    private static final double TIP = 33;
    private static final double SIDE = 20;
    private static final double LABEL_HALF_WIDTH = 32;
    private static final double LABEL_BOTTOM = 45;
    private static final double RIM = 2;   // a little air between the drop and the edge of the glass

    private WatchFraming() {
    }

    /** The map's padding for framing the fountains, in pixels: {left, top, right, bottom}. */
    static int[] padding(int width, int height, float density, boolean round) {
        if (!round) {
            int[] padding = new int[4];
            for (int i = 0; i < 4; i++) {
                padding[i] = Math.round(Math.min(AROUND_DROP[i] * density, (i % 2 == 0 ? width : height) * 0.4f));
            }
            return padding;
        }
        // Among the boxes that fit, the one with the largest area: half width "a", "up" above the centre and "down" below it.
        double r = Math.min(width, height) / 2.0 / density - RIM;
        double bestArea = -1;
        double[] best = {0, 0, 0};
        for (double a = 0; a + LABEL_HALF_WIDTH < r; a += 0.5) {
            double down = Math.sqrt(r * r - square(a + LABEL_HALF_WIDTH)) - LABEL_BOTTOM;
            double up = Math.min(Math.sqrt(r * r - square(a + SIDE)), Math.sqrt(r * r - a * a) - TIP);
            double area = 2 * a * (up + down);
            if (up + down > 0 && area > bestArea) {
                bestArea = area;
                best = new double[] {a, up, down};
            }
        }
        double cx = width / 2.0;
        double cy = height / 2.0;
        int side = (int) Math.round(cx - best[0] * density);
        return new int[] {side, (int) Math.round(cy - best[1] * density), side, (int) Math.round(cy - best[2] * density)};
    }

    private static double square(double x) {
        return x * x;
    }
}
