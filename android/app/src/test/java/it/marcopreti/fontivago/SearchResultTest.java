// Tests for the widget's list: direction of each fountain and expiry after 5 minutes.
package it.marcopreti.fontivago;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.json.JSONException;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SearchResultTest {

    // Piazza del Popolo, in Rome: at that latitude a degree of longitude is about three quarters of one of latitude.
    private static final double LAT = 41.9109;
    private static final double LON = 12.4764;
    private static final double STEP = 0.001;
    // Positions in the string-array "directions", clockwise from north.
    private static final int NORTH = 0, NORTH_EAST = 1, EAST = 2, SOUTH_EAST = 3, SOUTH = 4, SOUTH_WEST = 5, WEST = 6,
            NORTH_WEST = 7;

    @Test
    public void theFourCardinalDirections() {
        assertEquals(NORTH, SearchResult.direction(LAT, LON, LAT + STEP, LON));
        assertEquals(EAST, SearchResult.direction(LAT, LON, LAT, LON + STEP));
        assertEquals(SOUTH, SearchResult.direction(LAT, LON, LAT - STEP, LON));
        assertEquals(WEST, SearchResult.direction(LAT, LON, LAT, LON - STEP));
    }

    // Diagonal on the map too: the same number of metres north and west, not of degrees.
    @Test
    public void diagonalsTakeLatitudeIntoAccount() {
        double lon = STEP / Math.cos(Math.toRadians(LAT));
        assertEquals(NORTH_WEST, SearchResult.direction(LAT, LON, LAT + STEP, LON - lon));
        assertEquals(NORTH_EAST, SearchResult.direction(LAT, LON, LAT + STEP, LON + lon));
        assertEquals(SOUTH_EAST, SearchResult.direction(LAT, LON, LAT - STEP, LON + lon));
        assertEquals(SOUTH_WEST, SearchResult.direction(LAT, LON, LAT - STEP, LON - lon));
    }

    // Each direction covers 45 degrees, 22.5 either side: 20 degrees from north is still north, 25 is already north-east.
    @Test
    public void theBoundaryBetweenTwoDirectionsIsHalfway() {
        assertEquals(NORTH, SearchResult.direction(LAT, LON, LAT + pointAt(20)[0], LON + pointAt(20)[1]));
        assertEquals(NORTH_EAST, SearchResult.direction(LAT, LON, LAT + pointAt(25)[0], LON + pointAt(25)[1]));
        assertEquals(NORTH, SearchResult.direction(LAT, LON, LAT + pointAt(-20)[0], LON + pointAt(-20)[1]));
        assertEquals(NORTH_WEST, SearchResult.direction(LAT, LON, LAT + pointAt(-25)[0], LON + pointAt(-25)[1]));
        assertEquals(SOUTH, SearchResult.direction(LAT, LON, LAT + pointAt(170)[0], LON + pointAt(170)[1]));
        assertEquals(SOUTH, SearchResult.direction(LAT, LON, LAT + pointAt(-170)[0], LON + pointAt(-170)[1]));
    }

    // Offset in degrees towards a point 100 m away, in the given compass direction.
    private static double[] pointAt(double degrees) {
        double m = 100 / 111_195.0;
        return new double[] {m * Math.cos(Math.toRadians(degrees)),
                m * Math.sin(Math.toRadians(degrees)) / Math.cos(Math.toRadians(LAT))};
    }

    @Test
    public void expiresAfterFiveMinutesNotBefore() {
        SearchResult r = new SearchResult(1_000_000, List.of());
        assertFalse(r.isStale(1_000_000));
        assertFalse(r.isStale(1_000_000 + 5 * 60 * 1000 - 1));
        assertTrue(r.isStale(1_000_000 + 5 * 60 * 1000));
        assertTrue(r.isStale(1_000_000 + 60 * 60 * 1000));
    }

    @Test
    public void ifTheClockGoesBackItIsStale() {
        assertTrue(new SearchResult(1_000_000, List.of()).isStale(999_999));
    }

    @Test
    public void keepsOnlyTheThreeNearest() {
        List<Fountain.Nearby> nearby = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            nearby.add(new Fountain.Nearby(new Fountain("node/" + i, LAT + i * STEP, LON, Map.of()), i * 111));
        }
        SearchResult r = SearchResult.from(nearby, LAT, LON, 42);
        assertEquals(3, r.entries().size());
        assertEquals(111, r.entries().get(0).meters(), 0.001);
        assertEquals(333, r.entries().get(2).meters(), 0.001);
        assertEquals(NORTH, r.entries().get(0).direction());
        assertEquals(42, r.time());
    }

    @Test
    public void withFewerThanThreeKeepsThemAll() {
        List<Fountain.Nearby> one = List.of(new Fountain.Nearby(new Fountain("node/1", LAT, LON - STEP, Map.of()), 83));
        assertEquals(1, SearchResult.from(one, LAT, LON, 0).entries().size());
        assertEquals(0, SearchResult.from(List.of(), LAT, LON, 0).entries().size());
    }

    @Test
    public void readsBackAsItWasSaved() throws Exception {
        List<Fountain.Nearby> nearby = List.of(
                new Fountain.Nearby(new Fountain("node/1", 41.912, 12.475, Map.of()), 250),
                new Fountain.Nearby(new Fountain("node/2", 41.915, 12.4764, Map.of()), 480));
        SearchResult r = SearchResult.from(nearby, LAT, LON, 1_765_000_000_000L);
        assertEquals(r, SearchResult.fromJson(r.toJson()));
    }

    // A search saved by version 0.9.2 or earlier (direction as an Italian word) is not read: the widget shows its button.
    @Test
    public void aSearchFromEarlierVersionsIsDropped() {
        assertThrows(JSONException.class, () -> SearchResult.fromJson(
                "{\"quando\":42,\"voci\":[{\"lat\":41.9,\"lon\":12.4,\"metri\":250,\"direzione\":\"nord-ovest\"}]}"));
    }
}
