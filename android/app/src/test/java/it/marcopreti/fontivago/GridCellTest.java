// Tests for the grid of cells and for the box of map to show (Framing).
package it.marcopreti.fontivago;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;

public class GridCellTest {

    @Test
    public void thePointIsInItsOwnCell() {
        assertTrue(GridCell.of(45.4361, 12.3347).query().startsWith("[out:json][timeout:60][bbox:45.0,12.0,45.5,12.5];"));
    }

    // West of Greenwich the degrees are negative: the cell must be rounded westwards, not towards zero.
    @Test
    public void worksWestOfGreenwichToo() {
        assertTrue(GridCell.of(38.7, -9.1).query().contains("[bbox:38.5,-9.5,39.0,-9.0]"));
    }

    // The file names are those already on the phone.
    @Test
    public void theFileNameIsTheStoredOne() {
        assertEquals("cella_90_24.json", GridCell.of(45.4, 12.3).fileName());
    }

    @Test
    public void nineDifferentCellsOwnFirst() {
        GridCell c = GridCell.of(45.4, 12.3);
        assertEquals(c, c.withNeighbors().get(0));
        assertEquals(9, new HashSet<>(c.withNeighbors()).size());
        assertTrue(c.withNeighbors().contains(GridCell.of(45.9, 11.8)));
    }

    // One fountain very close to the south-west, the other to the north-east (in Rome, near Piazza del Popolo). The box
    // goes from the person using the app to the furthest one, without the empty half on the other side that a square
    // centred on them would give.
    @Test
    public void theBoxFitsTightlyAroundLocationAndFountains() {
        Fountain near = new Fountain("node/1", 41.9100, 12.4755, Map.of());
        Fountain far = new Fountain("node/2", 41.9260, 12.4955, Map.of());
        double[] b = Framing.bounds(41.9110, 12.4765, List.of(new Fountain.Nearby(near, 140), new Fountain.Nearby(far, 2400)));
        assertEquals(41.9100, b[0], 1e-9);
        assertEquals(12.4755, b[1], 1e-9);
        assertEquals(41.9260, b[2], 1e-9);
        assertEquals(12.4955, b[3], 1e-9);
    }

    // With a single fountain a stone's throw away the map goes no closer than 600 metres a side, centred between the two
    // points.
    @Test
    public void theBoxDoesNotGoBelowTheMinimum() {
        Fountain f = new Fountain("node/1", 45.0002, 12.0002, Map.of());
        double[] b = Framing.bounds(45, 12, List.of(new Fountain.Nearby(f, 30)));
        assertEquals(600, (b[2] - b[0]) * 111_195, 0.1);
        assertEquals(600, (b[3] - b[1]) * 111_195 * Math.cos(Math.toRadians(45)), 0.1);
        assertEquals(45.0001, (b[0] + b[2]) / 2, 1e-9);
        assertEquals(12.0001, (b[1] + b[3]) / 2, 1e-9);
    }

    @Test
    public void theBoxLeavesOutFountainsBeyondTheMaximum() {
        Fountain veryFar = new Fountain("node/1", 46, 12, Map.of());
        double[] b = Framing.bounds(45, 12, List.of(new Fountain.Nearby(veryFar, 111_000)));
        assertTrue(b[2] < 45.01);
    }

    @Test
    public void theZoomDoesNotWobble() {
        assertEquals(14, Framing.stableZoom(14, 14.2), 0);   // zooming in slightly: it stays
        assertEquals(14.5, Framing.stableZoom(14, 14.5), 0);   // zooming in more: it zooms in
        assertEquals(13.9, Framing.stableZoom(14, 13.9), 0);   // zooming out: always
        assertEquals(15, Framing.stableZoom(Double.NaN, 15), 0);
    }
}
