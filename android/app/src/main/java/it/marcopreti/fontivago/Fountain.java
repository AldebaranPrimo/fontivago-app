// A drinking fountain taken from OpenStreetMap, and the two calculations the app rests on: reading the downloaded list and
// finding the nearest ones. No user interface: it has its own tests.
package it.marcopreti.fontivago;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// osmId: the fountain's element in OpenStreetMap, for example "node/123".
// tags: everything OpenStreetMap knows about it, exactly as written there; FountainInfo turns it into sentences.
record Fountain(String osmId, double lat, double lon, Map<String, String> tags) {

    // A fountain together with its straight-line distance from where you are.
    record Nearby(Fountain fountain, double meters) {
    }

    // Two water points closer than this count as one: otherwise the taps of a single square would take up every slot
    // available on the map by themselves.
    private static final double SAME_SPOT_M = 50;
    private static final double METERS_PER_DEGREE = 111_195;

    private static final Set<String> RESTRICTED_ACCESS = Set.of("private", "no", "customers");
    private static final Set<String> OUT_OF_SERVICE = Set.of("broken", "closed", "out_of_order");

    // Reads the Overpass response, dropping whatever is no use to someone who is thirsty: non-drinking water, restricted
    // access, broken fountains. A "remark" means the server stopped halfway: better an error than an incomplete list.
    static List<Fountain> parse(String json) throws JSONException {
        JSONObject response = new JSONObject(json);
        if (response.has("remark")) {
            throw new JSONException("incomplete response: " + response.getString("remark"));
        }
        JSONArray elements = response.getJSONArray("elements");
        List<Fountain> all = new ArrayList<>(elements.length());
        for (int i = 0; i < elements.length(); i++) {
            JSONObject e = elements.getJSONObject(i);
            JSONObject tags = e.getJSONObject("tags");
            if (tags.optString("drinking_water").equals("no")
                    || RESTRICTED_ACCESS.contains(tags.optString("access"))
                    || OUT_OF_SERVICE.contains(tags.optString("operational_status"))
                    || tags.optString("disused").equals("yes")) {
                continue;
            }
            JSONObject where = e.has("center") ? e.getJSONObject("center") : e;
            all.add(new Fountain(e.getString("type") + "/" + e.getLong("id"), where.getDouble("lat"), where.getDouble("lon"), toMap(tags)));
        }
        return all;
    }

    private static Map<String, String> toMap(JSONObject tags) {
        Map<String, String> m = new HashMap<>();
        for (Iterator<String> i = tags.keys(); i.hasNext(); ) {
            String key = i.next();
            m.put(key, tags.optString(key));
        }
        return m;
    }

    // All of them except those reported as unusable.
    static List<Fountain> without(List<Fountain> all, Set<String> excluded) {
        return all.stream().filter(f -> !excluded.contains(f.osmId)).collect(Collectors.toList());
    }

    // The nearest ones, closest first, at most "count" of them.
    static List<Nearby> nearest(List<Fountain> all, double lat, double lon, int count) {
        List<Nearby> sorted = new ArrayList<>(all.size());
        for (Fountain f : all) {
            sorted.add(new Nearby(f, f.metersFrom(lat, lon)));
        }
        sorted.sort(Comparator.comparingDouble(Nearby::meters));
        List<Nearby> chosen = new ArrayList<>(count);
        for (Nearby n : sorted) {
            if (chosen.size() == count) {
                break;
            }
            if (chosen.stream().noneMatch(c ->
                    c.fountain.metersFrom(n.fountain.lat, n.fountain.lon) < SAME_SPOT_M)) {
                chosen.add(n);
            }
        }
        return chosen;
    }

    // Straight-line distance. Over a few tens of kilometres the Earth can be treated as flat.
    double metersFrom(double fromLat, double fromLon) {
        return METERS_PER_DEGREE * Math.hypot(lat - fromLat, (lon - fromLon) * Math.cos(Math.toRadians(fromLat)));
    }
}
