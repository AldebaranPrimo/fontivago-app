// How much ground to show: the tightest box containing the person using the app and the chosen fountains, with no space
// wasted around it, because what matters is the roads between you and the fountains, not the neighbouring towns. The
// person using the app is not necessarily in the centre. The numbers are a starting point, to be adjusted after test rides.
// Calculations only: it has its own tests.
package it.marcopreti.fontivago;

import java.util.List;

final class Framing {

    private static final double MIN_M = 300;   // half the shorter side: any closer and you cannot tell where you are
    private static final double MAX_M = 20_000;   // fountains further away than this stay outside the box
    private static final double METERS_PER_DEGREE = 111_195;
    private static final double ZOOM_TOLERANCE = 0.26;   // roughly 20% more or less ground

    private Framing() {
    }

    /**
     * The box to show, as {south, west, north, east} in degrees: it contains the location (lat, lon) and the fountains in
     * the list up to {@link #MAX_M}; if it is smaller than 600 metres a side it is widened around its centre.
     */
    static double[] bounds(double lat, double lon, List<Fountain.Nearby> nearby) {
        double south = lat;
        double north = lat;
        double west = lon;
        double east = lon;
        for (Fountain.Nearby n : nearby) {
            if (n.meters() > MAX_M) {
                continue;
            }
            south = Math.min(south, n.fountain().lat());
            north = Math.max(north, n.fountain().lat());
            west = Math.min(west, n.fountain().lon());
            east = Math.max(east, n.fountain().lon());
        }
        double halfHeight = Math.max((north - south) / 2, MIN_M / METERS_PER_DEGREE);
        double halfWidth = Math.max((east - west) / 2, MIN_M / METERS_PER_DEGREE / Math.cos(Math.toRadians(lat)));
        double centerLat = (south + north) / 2;
        double centerLon = (west + east) / 2;
        return new double[] {centerLat - halfHeight, centerLon - halfWidth, centerLat + halfHeight, centerLon + halfWidth};
    }

    /**
     * The zoom to use, given the previous one and the one that would be needed now. Zooming out always happens, because the
     * fountains must stay inside; zooming in only if the difference is not small, because the map must not zoom out and in
     * at every metre. Without a previous zoom (NaN) the new one applies.
     */
    static double stableZoom(double previous, double next) {
        if (Double.isNaN(previous) || next <= previous) {
            return next;
        }
        return next - previous < ZOOM_TOLERANCE ? previous : next;
    }
}
