// Where to move the drops that overlap on the map when one of them is tapped: in a circle around their centre, far enough
// apart to be tapped one by one. Arithmetic only, no user interface: it has its own tests. FountainMap does the drawing.
package it.marcopreti.fontivago;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Collectors;

final class FanOut {

    private FanOut() {
    }

    // The midpoint, {x, y}, of points given as {x, y}.
    static double[] center(double[][] points) {
        double x = 0;
        double y = 0;
        for (double[] p : points) {
            x += p[0] / points.length;
            y += p[1] / points.length;
        }
        return new double[] {x, y};
    }

    // For each point its place on the circle, as an {x, y} offset from the centre and in the same order as the points.
    // step: minimum distance between two neighbouring places; radius: the circle's minimum radius, which grows when there
    // are many points. Places are assigned going round in the same direction as the real points, so the connecting lines
    // do not cross.
    static double[][] positions(double[][] points, double step, double radius) {
        int n = points.length;
        double[] c = center(points);
        double[] angles = new double[n];
        for (int i = 0; i < n; i++) {
            angles[i] = Math.atan2(points[i][1] - c[1], points[i][0] - c[0]);
        }
        List<Integer> order = IntStream.range(0, n).boxed()
                .sorted(Comparator.comparingDouble(i -> angles[i])).collect(Collectors.toList());
        double r = n < 2 ? radius : Math.max(radius, step / (2 * Math.sin(Math.PI / n)));
        double[][] positions = new double[n][];
        for (int k = 0; k < n; k++) {
            double angle = angles[order.get(0)] + 2 * Math.PI * k / n;
            positions[order.get(k)] = new double[] {r * Math.cos(angle), r * Math.sin(angle)};
        }
        return positions;
    }
}
