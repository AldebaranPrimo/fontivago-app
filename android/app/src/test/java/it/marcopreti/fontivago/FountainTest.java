// Tests for reading the fountains and for finding the nearest ones.
package it.marcopreti.fontivago;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.json.JSONException;
import org.junit.Test;

import java.util.List;
import java.util.Map;

public class FountainTest {

    private static String response(String... elements) {
        return "{\"elements\":[" + String.join(",", elements) + "]}";
    }

    private static String node(double lat, String tags) {
        return "{\"type\":\"node\",\"id\":1,\"lat\":" + lat + ",\"lon\":12.0,\"tags\":{" + tags + "}}";
    }

    @Test
    public void readsPointsAndAreas() throws JSONException {
        List<Fountain> f = Fountain.parse(response(node(45.1, "\"amenity\":\"drinking_water\""),
                "{\"type\":\"way\",\"id\":7,\"center\":{\"lat\":45.2,\"lon\":12.5},\"tags\":{\"amenity\":\"fountain\"}}"));
        assertEquals(List.of(new Fountain("node/1", 45.1, 12.0, Map.of("amenity", "drinking_water")),
                new Fountain("way/7", 45.2, 12.5, Map.of("amenity", "fountain"))), f);
    }

    @Test
    public void dropsWhatIsNoUseToSomeoneThirsty() throws JSONException {
        assertEquals(1, Fountain.parse(response(node(45.1, "\"drinking_water\":\"no\""), node(45.2, "\"access\":\"private\""),
                node(45.3, "\"operational_status\":\"broken\""), node(45.4, "\"disused\":\"yes\""),
                node(45.5, "\"access\":\"yes\""))).size());
    }

    // A struggling server may answer halfway, or with a web page: in no case must it look like a valid list.
    @Test
    public void rejectsIncompleteResponses() {
        assertThrows(JSONException.class, () -> Fountain.parse("{\"elements\":[],\"remark\":\"timed out\"}"));
        assertThrows(JSONException.class, () -> Fountain.parse("<?xml version=\"1.0\"?><html></html>"));
        assertThrows(JSONException.class, () -> Fountain.parse("{\"elements\":[{\"type\":\"node\","));
    }

    @Test
    public void findsTheNearestInOrder() {
        List<Fountain> all = List.of(new Fountain("node/1", 45.03, 12, Map.of()), new Fountain("node/1", 45.01, 12, Map.of()), new Fountain("node/1", 45.02, 12, Map.of()));
        List<Fountain.Nearby> n = Fountain.nearest(all, 45, 12, 2);
        assertEquals(2, n.size());
        assertEquals(45.01, n.get(0).fountain().lat(), 0);
        assertEquals(1112, n.get(0).meters(), 1);
        assertEquals(45.02, n.get(1).fountain().lat(), 0);
    }

    // 0.0002 degrees is 22 metres: same square, a single slot.
    @Test
    public void tapsSideBySideCountAsOne() {
        List<Fountain> all = List.of(new Fountain("node/1", 45.01, 12, Map.of()), new Fountain("node/1", 45.0102, 12, Map.of()), new Fountain("node/1", 45.02, 12, Map.of()));
        assertEquals(2, Fountain.nearest(all, 45, 12, 5).size());
    }

    @Test
    public void aDegreeOfLongitudeShrinksTowardsTheNorth() {
        assertEquals(111_195 * Math.cos(Math.toRadians(45)), new Fountain("node/1", 45, 13, Map.of()).metersFrom(45, 12), 1);
    }
}
